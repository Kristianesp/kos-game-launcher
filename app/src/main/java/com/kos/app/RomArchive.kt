package com.kos.app

import org.apache.commons.compress.archivers.sevenz.SevenZFile
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipFile

/*
 * ROMs comprimidos (.zip, .7z) para los núcleos integrados: LibretroDroid le pasa el archivo tal cual al núcleo y
 * estos no saben abrirlo, así que se descomprime antes el ROM que lleva dentro. Sin nada de Android, para probarlo.
 */

/** Núcleos de recreativas: el .zip es el juego (un romset) y lo quieren tal cual. */
internal val ARCADE_CORES = setOf("fbneo", "fbalpha2012", "mame", "mame2003", "mame2003_plus", "mame2010")

/** Extensiones que acepta cada núcleo integrado (las de su ficha de libretro), para elegir dentro de un archivo con varios. */
internal val CORE_EXTENSIONS: Map<String, Set<String>> = mapOf(
    "mgba" to setOf("gba", "gb", "gbc", "sgb"),
    "gambatte" to setOf("gb", "gbc", "dmg", "sgb"),
    "fceumm" to setOf("nes", "fds", "unf", "unif"),
    "snes9x" to setOf("smc", "sfc", "swc", "fig", "bs", "st"),
    "genesis_plus_gx" to setOf("mdx", "md", "smd", "gen", "bin", "cue", "iso", "chd", "bms", "sms", "gg", "sg", "68k", "sgd", "m3u"),
    "swanstation" to setOf("bin", "cue", "img", "pbp", "m3u", "ccd", "chd", "iso", "exe", "ecm", "mds", "psf"),
    "pcsx_rearmed" to setOf("bin", "cue", "img", "mdf", "pbp", "toc", "cbn", "m3u", "ccd", "chd", "iso", "exe"),
    "mednafen_pce_fast" to setOf("pce", "cue", "ccd", "chd", "toc", "m3u"),
)

/** Tope de lo descomprimido: más que cualquier cartucho; un disco de PlayStation entero no cabe. */
internal const val MAX_UNPACKED = 256L * 1024 * 1024

/** Memoria máxima que puede pedir un .7z para descomprimirse (diccionario LZMA), en KiB. */
private const val MAX_7Z_MEMORY_KIB = 128 * 1024

/** Por qué no se pudo sacar el ROM. */
internal enum class ArchiveProblem { NoGame, TooBig, Broken }

internal class RomArchiveException(val problem: ArchiveProblem, cause: Throwable? = null) : IOException(problem.name, cause)

/** Si el archivo es un .zip o .7z. */
internal fun isArchive(file: File): Boolean = file.extension.lowercase() in setOf("zip", "7z")

/** Si hay que descomprimirlo antes de dárselo a [core]: los de recreativas reciben el .zip tal cual. */
internal fun needsUnpacking(core: String, rom: File): Boolean = isArchive(rom) && core !in ARCADE_CORES

/** Nombre del archivo de una entrada, sin su ruta (que puede traer «..» o venir con barras de Windows). */
internal fun entryBaseName(entry: String): String = entry.replace('\\', '/').substringAfterLast('/')

/** Lo que mete el Finder del Mac en los .zip (__MACOSX, «._nombre») no es el juego. */
private fun isJunk(entry: String): Boolean {
    val path = entry.replace('\\', '/')
    val base = entryBaseName(path)
    return path.startsWith("__MACOSX/") || base.startsWith("._") || base.isBlank() || base == "." || base == ".."
}

/**
 * La entrada que es el ROM, entre las de archivo (no carpetas) [entries]: si hay una sola, esa; si hay varias, la
 * única con una extensión de [accepted]. Si no hay ninguna o hay más de una que valga, null: no se adivina.
 */
internal fun chooseEntry(entries: List<String>, accepted: Set<String>?): String? {
    val files = entries.filterNot(::isJunk)
    files.singleOrNull()?.let { return it }
    if (accepted == null) return null
    val chosen = files.filter { entryBaseName(it).substringAfterLast('.', "").lowercase() in accepted }.singleOrNull()
    // Una hoja de CD sola no es el juego: sus pistas van en otras entradas y aquí solo se saca una.
    return chosen?.takeUnless { entryBaseName(it).substringAfterLast('.', "").lowercase() in CD_SHEETS }
}

/** Hojas de CD: nombran otros archivos (las pistas), así que no valen descomprimidas ellas solas. */
private val CD_SHEETS = setOf("cue", "ccd", "toc", "m3u", "gdi")

/**
 * Dónde se descomprime: con el nombre del archivo original y la extensión de la entrada (el núcleo la mira), así
 * lo que el núcleo nombre por el juego sigue siendo el original. De la entrada solo se toman letras y números.
 */
internal fun unpackedName(archive: File, entry: String): String {
    val ext = entryBaseName(entry).substringAfterLast('.', "").filter { it.isLetterOrDigit() }.take(8)
    return if (ext.isEmpty()) archive.nameWithoutExtension else "${archive.nameWithoutExtension}.$ext"
}

/** Copia como mucho [limit] bytes, contando los que se escriben de verdad (el tamaño anunciado puede mentir). */
internal fun copyLimited(input: InputStream, out: OutputStream, limit: Long): Long {
    val buffer = ByteArray(64 * 1024)
    var total = 0L
    while (true) {
        val n = input.read(buffer)
        if (n < 0) return total
        total += n
        if (total > limit) throw RomArchiveException(ArchiveProblem.TooBig)
        out.write(buffer, 0, n)
    }
}

/** Escribe la entrada en un .part y lo pone en su sitio al acabar; si falla, no queda nada a medias. */
private fun writeEntry(input: InputStream, target: File, limit: Long) {
    val part = File(target.parentFile, target.name + ".part")
    try {
        FileOutputStream(part).use { copyLimited(input, it, limit) }
        target.delete()
        if (!part.renameTo(target)) throw IOException("rename")
    } catch (e: Throwable) {
        part.delete()
        throw e
    }
}

/**
 * Saca de [archive] el ROM para un núcleo que acepta [accepted] y lo deja en [dir]. Falla con [RomArchiveException]:
 * sin un ROM claro, demasiado grande o un archivo dañado (o cifrado, o con un método que no se sabe abrir).
 */
internal fun unpackRom(archive: File, accepted: Set<String>?, dir: File, limit: Long = MAX_UNPACKED): File {
    dir.mkdirs()
    try {
        return if (archive.extension.equals("7z", ignoreCase = true)) unpack7z(archive, accepted, dir, limit)
        else unpackZip(archive, accepted, dir, limit)
    } catch (e: RomArchiveException) {
        throw e
    } catch (e: Exception) {
        // Zip dañado, nombres ilegibles, 7z cifrado o con un método desconocido, sin espacio…
        throw RomArchiveException(ArchiveProblem.Broken, e)
    }
}

/**
 * Los .zip de Windows guardan los nombres en la página de códigos del sistema y Java, que espera UTF-8, se niega
 * a leerlos. El nombre solo hace falta para la extensión: se reintenta con Latin-1, que acepta cualquier byte.
 */
private fun unpackZip(archive: File, accepted: Set<String>?, dir: File, limit: Long): File =
    try {
        ZipFile(archive).use { unpackZip(it, archive, accepted, dir, limit) }
    } catch (e: RomArchiveException) {
        throw e
    } catch (e: Exception) {
        ZipFile(archive, Charsets.ISO_8859_1).use { unpackZip(it, archive, accepted, dir, limit) }
    }

private fun unpackZip(zip: ZipFile, archive: File, accepted: Set<String>?, dir: File, limit: Long): File {
    val entries = zip.entries().asSequence().filterNot { it.isDirectory }.toList()
    val name = chooseEntry(entries.map { it.name }, accepted) ?: throw RomArchiveException(ArchiveProblem.NoGame)
    val entry = entries.first { it.name == name }
    if (entry.size > limit) throw RomArchiveException(ArchiveProblem.TooBig)
    val target = File(dir, unpackedName(archive, name))
    zip.getInputStream(entry).use { writeEntry(it, target, limit) }
    return target
}

private fun unpack7z(archive: File, accepted: Set<String>?, dir: File, limit: Long): File =
    SevenZFile.builder().setFile(archive).setMaxMemoryLimitKiB(MAX_7Z_MEMORY_KIB).get().use { z ->
        val entries = z.entries.filter { !it.isDirectory && it.hasStream() }
        val name = chooseEntry(entries.map { it.name }, accepted) ?: throw RomArchiveException(ArchiveProblem.NoGame)
        val entry = entries.first { it.name == name }
        if (entry.size > limit) throw RomArchiveException(ArchiveProblem.TooBig)
        // En un .7z sólido hay que descomprimir todo lo que va delante de la entrada: también tiene tope.
        val before = z.entries.takeWhile { it !== entry }.sumOf { it.size.coerceAtLeast(0) }
        if (before > limit * 2) throw RomArchiveException(ArchiveProblem.TooBig)
        val target = File(dir, unpackedName(archive, name))
        z.getInputStream(entry).use { writeEntry(it, target, limit) }
        target
    }

/**
 * El ROM de [archive] para [core], descomprimido en [dir]. Solo se guarda el último: si es el mismo archivo y no ha
 * cambiado (tamaño y fecha), se reutiliza; si no, se borra lo anterior y se descomprime. La marca va junto a [dir].
 */
internal fun unpackedRom(archive: File, core: String, dir: File, limit: Long = MAX_UNPACKED): File = synchronized(UNPACKING) {
    // De una en una: si la actividad se recrea a media extracción, la segunda espera y reutiliza lo de la primera.
    val stamp = File(dir.parentFile, dir.name + ".stamp")
    val key = listOf(archive.absolutePath, archive.length(), archive.lastModified(), core).joinToString("\n")
    val saved = runCatching { stamp.readText() }.getOrNull()
    if (saved != null && saved.substringBeforeLast('\n') == key) {
        val previous = File(dir, saved.substringAfterLast('\n'))
        if (previous.isFile && previous.parentFile == dir) return@synchronized previous
    }
    stamp.delete()
    dir.listFiles()?.forEach { it.deleteRecursively() }
    val rom = unpackRom(archive, CORE_EXTENSIONS[core], dir, limit)
    runCatching { stamp.writeText(key + "\n" + rom.name) }
    rom
}

private val UNPACKING = Any()
