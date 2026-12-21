package com.kos.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.ContextCompat
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Nombre, dentro de filesDir, del tiempo jugado a cada juego. */
internal const val PLAY_TIME_FILE = "playtime.txt"

/** Lo más que cuenta una sesión: un juego olvidado abierto toda la noche no suma días. */
const val MAX_SESSION_MS = 12 * 3_600_000L

/** Partida en marcha del juego [key]: el arranque de Android ([boot]) y el reloj (sin contar el sueño del aparato) al abrirlo. */
data class PlaySession(val key: String, val boot: Int, val start: Long)

/** Lo que hay en el archivo: milisegundos por juego y, si se quedó a medias, la partida en marcha. */
data class PlayLog(val times: Map<String, Long> = emptyMap(), val open: PlaySession? = null)

/** Una línea por juego («ms|clave») y, si hay partida en marcha, otra que empieza por «>». */
fun encodePlay(log: PlayLog): String = buildString {
    log.open?.let { append('>').append(it.boot).append('|').append(it.start).append('|').append(it.key).append('\n') }
    for ((key, ms) in log.times) append(ms).append('|').append(key).append('\n')
}

/** Lee [encodePlay]; las líneas que no se entienden se saltan. */
fun decodePlay(text: String): PlayLog {
    val times = LinkedHashMap<String, Long>()
    var open: PlaySession? = null
    for (line in text.lineSequence()) {
        if (line.startsWith('>')) {
            val parts = line.drop(1).split('|', limit = 3)
            val boot = parts[0].toIntOrNull() ?: continue
            val start = parts.getOrNull(1)?.toLongOrNull() ?: continue
            parts.getOrNull(2)?.takeIf { it.isNotEmpty() }?.let { open = PlaySession(it, boot, start) }
        } else {
            val ms = line.substringBefore('|').toLongOrNull()?.takeIf { it > 0 } ?: continue
            line.substringAfter('|', "").takeIf { it.isNotEmpty() }?.let { times[it] = ms }
        }
    }
    return PlayLog(times, open)
}

/** Lo jugado en una sesión: de [start] a [end] sin los [dark] con la pantalla apagada, y como mucho [MAX_SESSION_MS]. */
fun sessionTime(start: Long, end: Long, dark: Long): Long = (end - start - dark.coerceAtLeast(0)).coerceIn(0, MAX_SESSION_MS)

/**
 * Cierra la partida en marcha y suma lo suyo, como mucho [most]. Con el aparato reiniciado entre medias ([boot] distinto) no se
 * sabe cuánto fue: no suma.
 */
fun closePlay(log: PlayLog, boot: Int, now: Long, dark: Long, most: Long = MAX_SESSION_MS): PlayLog {
    val open = log.open ?: return log
    val played = if (open.boot == boot) sessionTime(open.start, now, dark).coerceAtMost(most) else 0L
    return PlayLog(if (played == 0L) log.times else log.times + (open.key to (log.times[open.key] ?: 0L) + played), null)
}

/** El tiempo para leer: «3 h 25 min», «8 min»; null con menos de un minuto. */
fun playText(ms: Long): String? {
    val minutes = ms / 60_000
    return when {
        minutes < 1 -> null
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0L -> "${minutes / 60} h"
        else -> "${minutes / 60} h ${minutes % 60} min"
    }
}

/**
 * Cuenta el tiempo jugado. La partida empieza en [start] y acaba en [stop], al volver al lanzador; con el menú en el juego
 * activado se para mientras hay otra app delante ([away], [back]). Queda apuntada en el archivo desde el principio: si
 * Android cierra K'Os mientras se juega, se suma al volver a abrirlo. El reloj no corre con el aparato dormido, y con
 * K'Os vivo tampoco cuentan los ratos despierto con la pantalla apagada.
 */
internal class PlayClock(private val context: Context) {
    private val file = File(context.filesDir, PLAY_TIME_FILE)
    private var log = PlayLog()
    private var dark = 0L
    private var darkSince: Long? = null
    private var screen: BroadcastReceiver? = null

    /** Hora a la que empezó a contar lo que está en marcha; 0 si venía del archivo. */
    private var since = 0L

    /** Juego con la cuenta parada porque hay otra app delante. */
    private var held: String? = null

    /** Lo que había antes de la partida, para saber si ha cambiado. */
    private var before: Map<String, Long> = emptyMap()
    private val boot: Int by lazy { runCatching { Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT) }.getOrDefault(0) }

    /** Escribir va en su propio hilo, en orden: la última versión es la que queda. */
    private val writer by lazy { java.util.concurrent.Executors.newSingleThreadExecutor() }

    val times: Map<String, Long> get() = log.times

    /** Lo que se está contando ahora: cambia con cada partida. */
    val open: PlaySession? get() = log.open

    /** Lee el archivo, uno pequeño: se puede hacer al arrancar. */
    fun load() {
        log = runCatching { if (file.isFile) decodePlay(file.readText()) else PlayLog() }.getOrDefault(PlayLog())
        before = log.times
    }

    fun start(key: String) {
        stop()
        count(key)
    }

    /** Otra app ha tapado el juego: lo jugado hasta aquí queda sumado. */
    fun away() {
        val key = log.open?.key ?: return
        close(null)
        held = key
    }

    /** El juego vuelve a estar delante tras [away]. */
    fun back() {
        val key = held ?: return
        held = null
        count(key)
    }

    private fun count(key: String) {
        since = System.currentTimeMillis()
        log = log.copy(open = PlaySession(key, boot, SystemClock.uptimeMillis()))
        save()
        watch()
    }

    /** Acaba la partida, si hay alguna; true si ha cambiado lo jugado. [ended]: la hora a la que se cerró el juego, si consta. */
    fun stop(ended: Long? = null): Boolean {
        close(ended)
        held = null
        return (log.times != before).also { before = log.times }
    }

    private fun close(ended: Long?) {
        if (log.open == null) return
        val now = SystemClock.uptimeMillis()
        // Un cierre anterior a lo que se cuenta es de otra partida.
        val most = ended?.let { it - since }?.takeIf { it >= 0 } ?: MAX_SESSION_MS
        log = closePlay(log, boot, now, dark + (darkSince?.let { now - it } ?: 0L), most)
        screen?.let { runCatching { context.unregisterReceiver(it) } }
        screen = null
        save()
    }

    private fun watch() {
        dark = 0L
        darkSince = null
        screen = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val now = SystemClock.uptimeMillis()
                if (intent.action == Intent.ACTION_SCREEN_OFF) darkSince = darkSince ?: now
                else darkSince?.let { dark += now - it; darkSince = null }
            }
        }.also {
            val filter = IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_SCREEN_ON) }
            ContextCompat.registerReceiver(context, it, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }
    }

    /** Archivo aparte y cambio de nombre, para no dejar nunca uno a medias. */
    private fun save() {
        val text = encodePlay(log)
        writer.execute {
            val tmp = File(file.path + ".tmp")
            runCatching {
                tmp.outputStream().use { out -> out.write(text.toByteArray()); out.fd.sync() }
                Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            }.onFailure { tmp.delete() }
        }
    }

    companion object {
        private var one: PlayClock? = null

        /** Uno por proceso: si la pantalla se vuelve a crear con el juego delante, la partida sigue. */
        fun of(context: Context): PlayClock = one ?: PlayClock(context.applicationContext).also { it.load(); one = it }
    }
}
