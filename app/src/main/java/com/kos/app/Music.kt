package com.kos.app

import android.content.Context
import android.media.AudioAttributes
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.audiofx.Equalizer
import androidx.compose.runtime.mutableStateListOf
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

/** Etiquetas y carátula de una canción; lo que falte en el archivo queda en null. */
class TrackInfo(val title: String?, val artist: String?, val album: String?, val art: Bitmap?)

private val FOLDER_ART = listOf("cover", "folder", "front", "album")

/** Lee las etiquetas y la carátula incrustada; si no hay, usa la imagen de la carpeta del disco. */
fun readTrackInfo(file: File): TrackInfo {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(file.path)
        fun tag(key: Int) = retriever.extractMetadata(key)?.trim()?.takeIf { it.isNotEmpty() }
        TrackInfo(
            tag(MediaMetadataRetriever.METADATA_KEY_TITLE),
            tag(MediaMetadataRetriever.METADATA_KEY_ARTIST) ?: tag(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST),
            tag(MediaMetadataRetriever.METADATA_KEY_ALBUM),
            retriever.embeddedPicture?.let { decodeArt { options -> BitmapFactory.decodeByteArray(it, 0, it.size, options) } } ?: folderArt(file),
        )
    } catch (e: Exception) {
        TrackInfo(null, null, null, folderArt(file))
    } finally {
        runCatching { retriever.release() }
    }
}

private fun folderArt(file: File): Bitmap? {
    val image = file.parentFile?.listFiles { f ->
        f.isFile && f.nameWithoutExtension.lowercase() in FOLDER_ART && f.extension.lowercase() in setOf("jpg", "jpeg", "png", "webp")
    }?.firstOrNull() ?: return null
    return decodeArt { options -> BitmapFactory.decodeFile(image.path, options) }
}

/** Decodifica reducida a unos 500 px de lado: de sobra para la pantalla y poca memoria. */
private fun decodeArt(decode: (BitmapFactory.Options) -> Bitmap?): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    decode(bounds)
    var sample = 1
    while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 500) sample *= 2
    decode(BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.RGB_565 })
}.getOrNull()

/** Frecuencias (Hz) de las bandas que se muestran y ganancia máxima (dB) de cada una. */
val EQ_BANDS = listOf(60, 230, 910, 3600, 14000)
const val EQ_MAX = 12

/** Ajustes del ecualizador: ganancia en dB de cada banda de [EQ_BANDS]. «Manual» usa las del usuario. */
enum class EqPreset(private val text: S?, val gains: List<Int>) {
    Flat(S.EQ_FLAT, listOf(0, 0, 0, 0, 0)),
    Bass(S.EQ_BASS, listOf(7, 4, 0, 0, 0)),
    Treble(S.EQ_TREBLE, listOf(0, 0, 0, 4, 7)),
    Rock(null, listOf(5, 2, -2, 3, 5)),
    Pop(null, listOf(-1, 2, 4, 2, -1)),
    Jazz(null, listOf(3, 1, -1, 2, 4)),
    Electronic(S.EQ_ELECTRONIC, listOf(6, 3, 0, 2, 5)),
    Vocal(S.EQ_VOCAL, listOf(-3, 0, 4, 3, 0)),
    Manual(S.EQ_MANUAL, emptyList());

    val label: String get() = text?.s ?: name
}

/** Reproductor de fondo: suena mientras se navega por K'Os y se calla al abrir un juego. */
class MusicPlayer {
    var tracks by mutableStateOf<List<Track>>(emptyList())
    var scanned by mutableStateOf(false)
    var selected by mutableStateOf(0)
    var current by mutableStateOf(-1)
    var playing by mutableStateOf(false)
    var shuffle by mutableStateOf(false)

    var preset by mutableStateOf(EqPreset.Flat)
    val manual = mutableStateListOf(0, 0, 0, 0, 0)
    var eqOpen by mutableStateOf(false)
    var eqBand by mutableStateOf(0)

    private var player: MediaPlayer? = null
    private var equalizer: Equalizer? = null
    private var interrupted = false

    /** El reproductor ya admite órdenes: mientras se prepara, pausarlo o preguntarle la duración es un error. */
    private var prepared = false

    /** Canción en pausa sin reproductor ([unload]): por dónde iba y cuánto dura, en ms. */
    private var heldAt = 0
    private var heldFor = 0

    /** Aviso de un archivo que no se puede reproducir, sabido ya con la canción elegida. */
    var onProblem: (String) -> Unit = {}

    val now: Track? get() = tracks.getOrNull(current)

    /** Milisegundos reproducidos y duración de la canción que suena. */
    fun position(): Int = if (prepared) runCatching { player?.currentPosition ?: 0 }.getOrDefault(0) else heldAt

    fun duration(): Int = (if (prepared) runCatching { player?.duration ?: 0 }.getOrDefault(0) else heldFor).coerceAtLeast(0)

    /** Ganancia (dB) de cada banda con el ajuste elegido. */
    val gains: List<Int> get() = if (preset == EqPreset.Manual) manual else preset.gains

    fun cyclePreset(delta: Int) {
        val all = EqPreset.entries
        preset = all[(preset.ordinal + delta + all.size) % all.size]
        applyEq()
    }

    /** Sube o baja la banda elegida; desde un preajuste, pasa a «Manual» partiendo de su curva. */
    fun nudge(delta: Int) {
        if (preset != EqPreset.Manual) {
            preset.gains.forEachIndexed { band, gain -> manual[band] = gain }
            preset = EqPreset.Manual
        }
        manual[eqBand] = (manual[eqBand] + delta).coerceIn(-EQ_MAX, EQ_MAX)
        applyEq()
    }

    /** Ganancia para una frecuencia cualquiera, interpolando entre las bandas mostradas. */
    private fun gainAt(hz: Float): Float {
        val gains = gains
        if (hz <= EQ_BANDS.first()) return gains.first().toFloat()
        if (hz >= EQ_BANDS.last()) return gains.last().toFloat()
        val upper = EQ_BANDS.indexOfFirst { it >= hz }
        val t = kotlin.math.ln(hz / EQ_BANDS[upper - 1]) / kotlin.math.ln(EQ_BANDS[upper].toFloat() / EQ_BANDS[upper - 1])
        return gains[upper - 1] + (gains[upper] - gains[upper - 1]) * t
    }

    /** Lleva el ajuste al ecualizador del sistema; si el dispositivo no tiene, la música suena igual. */
    fun applyEq() {
        val media = player?.takeIf { prepared } ?: return
        runCatching {
            val eq = equalizer ?: Equalizer(0, media.audioSessionId).also { equalizer = it }
            val range = eq.bandLevelRange
            for (band in 0 until eq.numberOfBands) {
                val level = (gainAt(eq.getCenterFreq(band.toShort()) / 1000f) * 100).toInt()
                eq.setBandLevel(band.toShort(), level.coerceIn(range[0].toInt(), range[1].toInt()).toShort())
            }
            eq.enabled = gains.any { it != 0 }
        }
    }

    fun move(delta: Int) {
        if (tracks.isNotEmpty()) selected = (selected + delta).coerceIn(0, tracks.lastIndex)
    }

    /** A sobre la canción que suena la pausa o la reanuda; sobre otra, la empieza. */
    fun activate(): String? {
        if (selected != current) return play(selected)
        val media = player ?: return play(selected, heldAt)
        // Si aún se prepara, sonará o no al terminar, según quede [playing].
        if (prepared) { if (playing) media.pause() else media.start() }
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

    /**
     * Empieza la canción [index], desde el milisegundo [from]. Se prepara sin parar la interfaz; si mientras se elige otra,
     * lo que llegue de esta ya no cuenta. Devuelve un aviso si el archivo no se puede abrir; si falla después, [onProblem].
     */
    private fun play(index: Int, from: Int = 0): String? {
        val track = tracks.getOrNull(index) ?: return null
        val length = heldFor
        release()
        heldAt = from
        heldFor = if (from > 0) length else 0
        return runCatching {
            player = MediaPlayer()
            player?.apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                setDataSource(track.file.path)
                setOnCompletionListener { if (it === player) skip(1) }
                setOnPreparedListener {
                    if (it !== player) return@setOnPreparedListener
                    prepared = true
                    if (from > 0) it.seekTo(from)
                    applyEq()
                    if (playing) it.start()
                }
                setOnErrorListener { failed, _, _ ->
                    // Ya sonando, Android la da por terminada y se pasa a la siguiente.
                    if (failed !== player || prepared) return@setOnErrorListener failed !== player
                    release()
                    onProblem(S.CANT_PLAY.s(track.title))
                    true
                }
                prepareAsync()
            }
            current = index
            playing = true
            null
        }.getOrElse {
            release()
            S.CANT_PLAY.s(track.title)
        }
    }

    /** Al salir de K'Os (por ejemplo, al abrir un juego). */
    fun interrupt() {
        if (!playing) return
        if (prepared) player?.pause()
        playing = false
        interrupted = true
    }

    /** Al volver a K'Os: sigue donde estaba si se calló solo. */
    fun resume() {
        if (!interrupted) return
        interrupted = false
        if (prepared) player?.start()
        playing = player != null
    }

    /** Suelta el reproductor si no suena, sin olvidar la canción ni por dónde iba: al reanudarla se vuelve a preparar. */
    fun unload() {
        if (playing || interrupted || player == null) return
        val (at, length) = position() to duration()
        close()
        heldAt = at
        heldFor = length
    }

    fun release() {
        close()
        heldAt = 0
        heldFor = 0
        playing = false
        current = -1
    }

    private fun close() {
        runCatching { equalizer?.release() }
        equalizer = null
        player?.release()
        player = null
        prepared = false
    }
}
