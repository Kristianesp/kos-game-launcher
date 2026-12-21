package com.kos.app

import android.content.Context
import android.net.Uri
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Listas No-Intro de libretro-database: de cada volcado conocido, su CRC32 y su nombre canónico, que
 * es el que usan libretro y ES-DE para las imágenes. Se bajan al dispositivo cuando hacen falta, se
 * renuevan cada semana y, sin red, vale la copia vieja. Nunca van dentro de la app.
 */
object NoIntroDat {
    private const val BASE = "https://raw.githubusercontent.com/libretro/libretro-database/master/metadat/no-intro/"
    private const val MAX_BYTES = 8L * 1024 * 1024
    private const val WEEK = 7L * 24 * 60 * 60 * 1000

    /** Lista de cada sistema que la tiene, con el nombre del archivo en libretro-database. */
    private val DATS = mapOf(
        "gb" to "Nintendo - Game Boy", "gbc" to "Nintendo - Game Boy Color", "gba" to "Nintendo - Game Boy Advance",
        "nes" to "Nintendo - Nintendo Entertainment System", "snes" to "Nintendo - Super Nintendo Entertainment System",
        "n64" to "Nintendo - Nintendo 64", "nds" to "Nintendo - Nintendo DS", "n3ds" to "Nintendo - Nintendo 3DS",
        "megadrive" to "Sega - Mega Drive - Genesis", "mastersystem" to "Sega - Master System - Mark III",
        "gamegear" to "Sega - Game Gear", "sega32x" to "Sega - 32X", "ngpc" to "SNK - Neo Geo Pocket Color",
        "tg16" to "NEC - PC Engine - TurboGrafx 16",
    )

    /** Volcados de un sistema: CRC32 en mayúsculas -> nombre, y todos los nombres. */
    class Dat(val byCrc: Map<String, String>, val names: Set<String>) {
        /** Nombres por clave de título, para emparejar por nombre sin recorrer la lista entera. */
        private val byKey: Map<String, List<String>> by lazy { names.groupBy { LabelMatch.titleKey(it) } }

        /** Nombre de la lista que corresponde a [fileName], o null; ver [LabelMatch.best]. */
        fun best(fileName: String): String? {
            val base = fileName.substringBeforeLast('.')
            names.firstOrNull { it.equals(base, ignoreCase = true) }?.let { return it }
            return LabelMatch.best(fileName, byKey[LabelMatch.titleKey(base)].orEmpty())
        }
    }

    /**
     * Listas ya leídas. En la tele solo las 2 últimas usadas: la pasada va sistema por sistema, así que
     * no se acumulan todas en memoria hasta el final; como mucho se relee una si se alternan sistemas.
     * Fuera de la tele no se suelta ninguna hasta [release], como siempre (releer podría volver a bajarla).
     */
    private val loaded = object : LinkedHashMap<String, Dat>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Dat>?) = LowMemory && size > MAX_LOADED
    }
    private const val MAX_LOADED = 2

    /** Último intento fallido de bajar la lista de cada sistema: no se repite en cada juego. */
    private val failedAt = HashMap<String, Long>()
    private const val RETRY_MS = 10L * 60 * 1000

    /** Suelta las listas leídas: al acabar una búsqueda no hace falta tenerlas en memoria. */
    @Synchronized
    fun release() = loaded.clear()

    fun covers(systemId: String) = systemId in DATS

    /** Lista del sistema, bajándola si falta o es de hace más de una semana. Usa la red: fuera del hilo de la interfaz. */
    @Synchronized
    fun of(context: Context, systemId: String): Dat? {
        loaded[systemId]?.let { return it }
        val name = DATS[systemId] ?: return null
        val file = File(context.cacheDir, "dat/$systemId.dat")
        val now = System.currentTimeMillis()
        val stale = !file.isFile || now - file.lastModified() > WEEK
        if (stale && now - (failedAt[systemId] ?: 0L) > RETRY_MS) {
            download(name, file)
            if (!file.isFile || now - file.lastModified() > WEEK) failedAt[systemId] = now
        }
        val dat = if (file.isFile) runCatching { parse(file) }.getOrNull() else null
        // Sin lista (sin red la primera vez) se vuelve a intentar en la próxima pasada.
        if (dat != null) loaded[systemId] = dat
        return dat
    }

    private fun download(name: String, target: File) {
        target.parentFile?.mkdirs()
        val connection = URL(BASE + Uri.encode("$name.dat")).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10000
            connection.readTimeout = 30000
            if (connection.responseCode != 200 || connection.contentLengthLong > MAX_BYTES) return
            val part = File(target.path + ".part")
            var total = 0L
            connection.inputStream.use { input ->
                part.outputStream().use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        total += n
                        if (total > MAX_BYTES) break
                        output.write(buffer, 0, n)
                    }
                }
            }
            // Solo vale si es de verdad una lista clrmamepro completa.
            val ok = total in 1..MAX_BYTES && part.bufferedReader().use { it.readLine()?.trimStart()?.startsWith("clrmamepro (") == true }
            if (ok) part.renameTo(target) else part.delete()
        } catch (e: Exception) {
            Unit
        } finally {
            connection.disconnect()
        }
    }

    private val GAME_NAME = Regex("^\\s*name \"(.*)\"\\s*$")
    private val ROM_CRC = Regex("\\scrc ([0-9A-Fa-f]{8})\\s")

    /** Lee los bloques «game ( name "…" … rom ( … crc XXXXXXXX … ) )». */
    internal fun parse(file: File): Dat {
        val byCrc = HashMap<String, String>()
        val names = LinkedHashSet<String>()
        var current: String? = null
        var inGame = false
        file.forEachLine { line ->
            when {
                line.startsWith("game (") -> { current = null; inGame = true }
                line.startsWith("clrmamepro (") -> inGame = false
                inGame && current == null && GAME_NAME.matches(line) -> current = GAME_NAME.find(line)!!.groupValues[1].also { names += it }
                line.trimStart().startsWith("rom (") -> {
                    val crc = ROM_CRC.find(line)?.groupValues?.get(1)?.uppercase()
                    val game = current
                    if (crc != null && game != null) byCrc.putIfAbsent(crc, game)
                }
            }
        }
        return Dat(byCrc, names)
    }
}
