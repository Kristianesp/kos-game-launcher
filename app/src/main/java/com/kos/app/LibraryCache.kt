package com.kos.app

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Foto de la biblioteca: lo que encontró la última búsqueda, guardado en la carpeta privada de la app
 * para enseñarlo al instante en el arranque siguiente mientras se vuelve a mirar el disco. Solo vale con
 * la misma versión del formato y la misma [libraryKey]; si no, o si está dañada, no hay foto y se busca
 * como siempre. Sube la versión si cambia lo que se guarda o cómo se busca.
 */
internal const val SNAPSHOT_VERSION = 1

/** Nombre del archivo de la foto dentro de filesDir. */
const val SNAPSHOT_FILE = "library.snapshot"

/** Más sistemas o juegos que esto solo sale de un archivo dañado: se descarta sin intentar leerlo. */
private const val SNAPSHOT_MAX = 1_000_000

/** Lo que tiene que seguir igual para fiarse de la foto: las memorias donde se busca y el permiso para leerlas. */
fun libraryKey(roots: List<File>, access: Boolean): String =
    (listOf(if (access) "access" else "no-access") + roots.map { it.absolutePath }).joinToString("\n")

/** Escribe la foto: versión, clave y, por sistema, sus juegos con sus imágenes (vacío si no tiene). */
fun writeSnapshot(out: OutputStream, key: String, library: List<GameSystem>) {
    val data = DataOutputStream(out.buffered())
    data.writeInt(SNAPSHOT_VERSION)
    data.writeUTF(key)
    data.writeInt(library.size)
    for (system in library) {
        data.writeUTF(system.def.id)
        data.writeInt(system.games.size)
        for (game in system.games) {
            data.writeUTF(game.file.path)
            data.writeUTF(game.title)
            for (file in listOf(game.cover, game.media, game.video)) data.writeUTF(file?.path.orEmpty())
        }
    }
    data.flush()
}

/** Lee la foto; null si es de otra versión o de otra [key], si está dañada o si no trae nada. */
fun readSnapshot(input: InputStream, key: String): List<GameSystem>? = runCatching {
    val data = DataInputStream(input.buffered())
    if (data.readInt() != SNAPSHOT_VERSION || data.readUTF() != key) return null
    fun count() = data.readInt().also { require(it in 0..SNAPSHOT_MAX) }
    fun file() = data.readUTF().takeIf { it.isNotEmpty() }?.let(::File)
    val library = List(count()) {
        val id = data.readUTF()
        val def = SYSTEMS.first { it.id == id }
        GameSystem(def, List(count()) { Game(File(data.readUTF()), data.readUTF(), file(), file(), file()) })
    }
    // Lo que sobre detrás es que el archivo no es el que se escribió.
    require(data.read() == -1)
    library.takeIf { it.isNotEmpty() }
}.getOrNull()

/** Guarda la foto de una vez (archivo aparte y cambio de nombre), para no dejar nunca una a medias. Sin juegos, la borra. */
fun saveSnapshot(file: File, key: String, library: List<GameSystem>): Unit = synchronized(SNAPSHOT_LOCK) {
    if (library.isEmpty()) { file.delete(); return }
    val tmp = File(file.path + ".tmp")
    runCatching {
        tmp.outputStream().use { out -> writeSnapshot(out, key, library); out.fd.sync() }
        Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }.onFailure { tmp.delete() }
}

/** La foto guardada, o null si no hay, no vale o no se puede leer. */
fun loadSnapshot(file: File, key: String): List<GameSystem>? =
    runCatching { if (file.isFile) file.inputStream().use { readSnapshot(it, key) } else null }.getOrNull()

private val SNAPSHOT_LOCK = Any()

/** Nombre, dentro de cacheDir, de los títulos guardados de los gamelist.xml de ES-DE. */
internal const val GAMELIST_CACHE_FILE = "gamelists.cache"

/** Versión del formato de [GamelistCache]: súbela si cambia lo que se guarda o cómo se lee el gamelist. */
internal const val GAMELIST_CACHE_VERSION = 1

/** Títulos que guarda como mucho [GamelistCache] entre todos los archivos; los que no caben se leen cada vez. */
internal const val GAMELIST_CACHE_MAX = 50_000

/**
 * Títulos ya leídos de cada gamelist.xml de ES-DE (nombre de archivo -> título), con la fecha y el tamaño
 * del archivo. Si no ha cambiado ninguno de los dos se reutilizan, en vez de volver a analizar el XML
 * entero (con descripciones y demás) en cada arranque. [parse] lee el archivo en el mapa y dice si lo leyó
 * entero; lo leído a medias vale para esa vez, como sin caché, pero no se guarda.
 */
internal class GamelistCache(private val max: Int = GAMELIST_CACHE_MAX, private val parse: (File, MutableMap<String, String>) -> Boolean) {
    private class Entry(val modified: Long, val length: Long, val names: Map<String, String>)

    private val entries = HashMap<String, Entry>()
    private var dirty = false

    /** Títulos de [file]; vacío si ya no existe (y se olvida lo guardado de él). */
    @Synchronized
    fun names(file: File): Map<String, String> {
        if (!file.isFile) {
            if (entries.remove(file.path) != null) dirty = true
            return emptyMap()
        }
        // Se miran antes de leer: si el archivo cambia mientras se lee, la próxima vez no coinciden y se relee.
        val modified = file.lastModified()
        val length = file.length()
        entries[file.path]?.takeIf { it.modified == modified && it.length == length }?.let { return it.names }
        val names = HashMap<String, String>()
        val had = entries.remove(file.path) != null
        val fits = parse(file, names) && entries.values.sumOf { it.names.size } + names.size <= max
        if (fits) entries[file.path] = Entry(modified, length, names)
        if (had || fits) dirty = true
        return names
    }

    /** Olvida lo guardado de los archivos que no están en [paths]. */
    @Synchronized
    fun keepOnly(paths: Set<String>) {
        if (entries.keys.retainAll(paths)) dirty = true
    }

    @Synchronized
    fun write(out: OutputStream) {
        val data = DataOutputStream(out.buffered())
        data.writeInt(GAMELIST_CACHE_VERSION)
        data.writeInt(entries.size)
        for ((path, entry) in entries) {
            data.writeUTF(path)
            data.writeLong(entry.modified)
            data.writeLong(entry.length)
            data.writeInt(entry.names.size)
            for ((file, title) in entry.names) { data.writeUTF(file); data.writeUTF(title) }
        }
        data.flush()
    }

    /** Carga lo guardado; si es de otra versión o está dañado no carga nada y se relee todo, como sin caché. */
    @Synchronized
    fun read(input: InputStream) {
        val found = runCatching {
            val data = DataInputStream(input.buffered())
            require(data.readInt() == GAMELIST_CACHE_VERSION)
            fun count() = data.readInt().also { require(it in 0..SNAPSHOT_MAX) }
            val map = HashMap<String, Entry>()
            repeat(count()) {
                val path = data.readUTF()
                val modified = data.readLong()
                val length = data.readLong()
                val names = HashMap<String, String>()
                repeat(count()) { names[data.readUTF()] = data.readUTF() }
                map[path] = Entry(modified, length, names)
            }
            require(data.read() == -1)
            map
        }.getOrNull() ?: return
        entries.clear()
        entries.putAll(found)
    }

    fun load(file: File) {
        runCatching { if (file.isFile) file.inputStream().use { read(it) } }
    }

    /** Guarda de una vez (archivo aparte y cambio de nombre), solo si algo cambió desde la última vez. */
    @Synchronized
    fun save(file: File) {
        if (!dirty) return
        val tmp = File(file.path + ".tmp")
        runCatching {
            tmp.outputStream().use { out -> write(out); out.fd.sync() }
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            dirty = false
        }.onFailure { tmp.delete() }
    }
}
