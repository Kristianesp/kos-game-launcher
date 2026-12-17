package com.kos.app

import android.content.Context
import java.io.File
import java.io.InputStream
import java.util.zip.CRC32
import java.util.zip.ZipFile

/**
 * Suma CRC32 de cada ROM, la que usan las listas No-Intro y ScreenScraper para reconocer un juego
 * aunque el archivo esté renombrado. Se calcula una vez y se guarda por ruta, tamaño y fecha.
 * Solo para cartuchos pequeños: las imágenes de disco o de varias decenas de megas se reconocen por nombre.
 */
object RomHash {
    /** Mayor ROM que se suma entera; por encima, solo cuenta el nombre. */
    private const val MAX_BYTES = 64L * 1024 * 1024
    private const val FILE = "romhash.tsv"

    /** CRC del archivo entero y, si tiene cabecera de copiadora o de iNES, el de la ROM sin ella. */
    data class Sums(val crc: String, val bare: String?)

    private var cache: HashMap<String, Pair<String, Sums?>>? = null

    private fun stamp(file: File) = "${file.length()}:${file.lastModified()}"

    private fun load(context: Context): HashMap<String, Pair<String, Sums?>> = cache ?: HashMap<String, Pair<String, Sums?>>().also { map ->
        runCatching {
            File(context.filesDir, FILE).forEachLine { line ->
                val p = line.split('\t')
                if (p.size >= 4) map[p[0]] = p[1] to p[2].takeIf { it.isNotEmpty() }?.let { Sums(it, p[3].ifEmpty { null }) }
            }
        }
        cache = map
    }

    /** Sumas de [file], o null si no se puede o no merece la pena. Lee el disco: fuera del hilo de la interfaz. */
    @Synchronized
    fun of(context: Context, file: File): Sums? {
        val map = load(context)
        val stamp = stamp(file)
        map[file.path]?.let { (was, sums) -> if (was == stamp) return sums }
        val sums = runCatching { compute(file) }.getOrNull()
        map[file.path] = stamp to sums
        runCatching { File(context.filesDir, FILE).appendText("${file.path}\t$stamp\t${sums?.crc.orEmpty()}\t${sums?.bare.orEmpty()}\n") }
        return sums
    }

    private fun compute(file: File): Sums? = when (file.extension.lowercase()) {
        "zip" -> ZipFile(file).use { zip ->
            // La ROM es la entrada más grande; el zip ya trae su CRC, pero sin cabecera hay que leerla.
            val entry = zip.entries().asSequence().filter { !it.isDirectory }.maxByOrNull { it.size } ?: return null
            if (entry.size > MAX_BYTES || entry.crc < 0) return null
            val crc = hex(entry.crc)
            Sums(crc, if (headerSize(entry.size, null) == 0 && !mayHaveINes(entry.name)) null else zip.getInputStream(entry).use { bare(it, entry.size) })
        }
        "7z", "rar", "iso", "cue", "bin", "chd", "cso", "rvz", "gcz", "wbfs", "nsp", "xci", "m3u", "pbp" -> null
        else -> if (file.length() > MAX_BYTES) null else {
            val crc = CRC32()
            file.inputStream().buffered(64 * 1024).use { stream -> read(stream) { b, n -> crc.update(b, 0, n) } }
            Sums(hex(crc.value), file.inputStream().buffered(64 * 1024).use { bare(it, file.length()) })
        }
    }

    private fun mayHaveINes(name: String) = name.lowercase().endsWith(".nes")

    /** Bytes de cabecera que hay que saltar: 16 de iNES o 512 de copiadora. */
    private fun headerSize(size: Long, first: ByteArray?): Int = when {
        first != null && first.size >= 4 && first[0] == 'N'.code.toByte() && first[1] == 'E'.code.toByte() && first[2] == 'S'.code.toByte() && first[3] == 0x1A.toByte() -> 16
        size % 0x2000 == 512L -> 512
        else -> 0
    }

    /** CRC sin la cabecera, si la tiene. */
    private fun bare(stream: InputStream, size: Long): String? {
        val first = ByteArray(16)
        var got = 0
        while (got < 16) { val n = stream.read(first, got, 16 - got); if (n < 0) break; got += n }
        val skip = headerSize(size, first.copyOf(got))
        if (skip == 0) return null
        val crc = CRC32()
        if (skip < got) crc.update(first, skip, got - skip) else {
            var left = (skip - got).toLong()
            while (left > 0) { val n = stream.skip(left); if (n <= 0) { if (stream.read() < 0) return null else left-- } else left -= n }
        }
        read(stream) { b, n -> crc.update(b, 0, n) }
        return hex(crc.value)
    }

    private inline fun read(stream: InputStream, each: (ByteArray, Int) -> Unit) {
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val n = stream.read(buffer)
            if (n < 0) break
            each(buffer, n)
        }
    }

    private fun hex(value: Long) = "%08X".format(value and 0xFFFFFFFFL)
}
