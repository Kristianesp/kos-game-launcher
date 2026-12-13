package com.estante.app

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File

data class Track(val file: File, val title: String, val album: String)

private val AUDIO = setOf("mp3", "ogg", "flac", "m4a", "opus", "wav", "aac")
private val MUSIC_FOLDERS = setOf("music", "musica", "música")

/** Canciones de las carpetas «Music» de todos los almacenamientos, ordenadas por carpeta y nombre. */
fun scanMusic(context: Context): List<Track> =
    storageRoots(context)
        .flatMap { root -> root.listFiles { file -> file.isDirectory && file.name.lowercase() in MUSIC_FOLDERS }.orEmpty().toList() }
        .flatMap { folder ->
            folder.walkTopDown().maxDepth(6)
                .filter { it.isFile && it.extension.lowercase() in AUDIO && !it.name.startsWith(".") }
                .map { Track(it, it.nameWithoutExtension, if (it.parentFile == folder) "" else it.parentFile?.name.orEmpty()) }
                .toList()
        }
        .sortedWith(compareBy({ it.album.lowercase() }, { it.title.lowercase() }))

/** Reproductor de fondo: suena mientras se navega por Estante y se calla al abrir un juego. */
class MusicPlayer {
    var tracks by mutableStateOf<List<Track>>(emptyList())
    var scanned by mutableStateOf(false)
    var selected by mutableStateOf(0)
    var current by mutableStateOf(-1)
    var playing by mutableStateOf(false)
    var shuffle by mutableStateOf(false)

    private var player: MediaPlayer? = null
    private var interrupted = false

    val now: Track? get() = tracks.getOrNull(current)

    /** Posición de la canción entre 0 y 1. */
    fun progress(): Float {
        val media = player ?: return 0f
        return runCatching { media.currentPosition.toFloat() / media.duration.coerceAtLeast(1) }.getOrDefault(0f).coerceIn(0f, 1f)
    }

    fun move(delta: Int) {
        if (tracks.isNotEmpty()) selected = (selected + delta).coerceIn(0, tracks.lastIndex)
    }

    /** A sobre la canción que suena la pausa o la reanuda; sobre otra, la empieza. */
    fun activate(): String? {
        if (selected != current) return play(selected)
        val media = player ?: return play(selected)
        if (playing) media.pause() else media.start()
        playing = !playing
        return null
    }

    fun skip(delta: Int): String? {
        if (tracks.isEmpty()) return null
        val next = if (shuffle && tracks.size > 1) {
            generateSequence { tracks.indices.random() }.first { it != current }
        } else {
            (current + delta + tracks.size) % tracks.size
        }
        selected = next
        return play(next)
    }

    /** Devuelve un aviso si el archivo no se puede reproducir. */
    private fun play(index: Int): String? {
        val track = tracks.getOrNull(index) ?: return null
        release()
        return runCatching {
            player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                setDataSource(track.file.path)
                setOnCompletionListener { skip(1) }
                prepare()
                start()
            }
            current = index
            playing = true
            null
        }.getOrElse {
            release()
            "No puedo reproducir «${track.title}»"
        }
    }

    /** Al salir de Estante (por ejemplo, al abrir un juego). */
    fun interrupt() {
        if (!playing) return
        player?.pause()
        playing = false
        interrupted = true
    }

    /** Al volver a Estante: sigue donde estaba si se calló solo. */
    fun resume() {
        if (!interrupted) return
        interrupted = false
        player?.start()
        playing = player != null
    }

    fun release() {
        player?.release()
        player = null
        playing = false
        current = -1
    }
}
