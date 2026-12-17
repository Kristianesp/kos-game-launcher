package com.kos.app

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicInteger

/** Repositorios de carátulas de libretro en GitHub: uno por sistema, con "_" en vez de espacios. */
private const val THUMBNAILS = "https://raw.githubusercontent.com/libretro-thumbnails"
private const val MAX_COVER_BYTES = 6L * 1024 * 1024

/** Nombre de cada sistema en el repositorio de carátulas de libretro. */
private val LIBRETRO_NAMES = mapOf(
    "gb" to "Nintendo - Game Boy",
    "gbc" to "Nintendo - Game Boy Color",
    "gba" to "Nintendo - Game Boy Advance",
    "nes" to "Nintendo - Nintendo Entertainment System",
    "snes" to "Nintendo - Super Nintendo Entertainment System",
    "nds" to "Nintendo - Nintendo DS",
    "n3ds" to "Nintendo - Nintendo 3DS",
    "n64" to "Nintendo - Nintendo 64",
    "psp" to "Sony - PlayStation Portable",
    "gc" to "Nintendo - GameCube",
    "wii" to "Nintendo - Wii",
    "mastersystem" to "Sega - Master System - Mark III",
    "megadrive" to "Sega - Mega Drive - Genesis",
    "gamegear" to "Sega - Game Gear",
    "sega32x" to "Sega - 32X",
    "dreamcast" to "Sega - Dreamcast",
    "psx" to "Sony - PlayStation",
    "ps2" to "Sony - PlayStation 2",
    "tg16" to "NEC - PC Engine - TurboGrafx 16",
    "ngpc" to "SNK - Neo Geo Pocket Color",
    "neogeo" to "SNK - Neo Geo",
    "arcade" to "FBNeo - Arcade Games",
    "cps" to "FBNeo - Arcade Games",
    "cps1" to "FBNeo - Arcade Games",
    "cps2" to "FBNeo - Arcade Games",
    "cps3" to "FBNeo - Arcade Games",
    "naomi" to "Sega - Naomi",
    "naomi2" to "Sega - Naomi 2",
    "atomiswave" to "Atomiswave",
)

private val REGIONS = listOf("USA", "Europe", "World", "USA, Europe", "Japan", "Spain")
private val FORBIDDEN = Regex("""[&*/:`<>?\\|"]""")

/** Carpeta propia donde se guardan las carátulas descargadas de un sistema. */
fun scrapedCoversDir(context: Context, systemId: String): File =
    File(context.getExternalFilesDir("covers"), systemId)

fun canScrape(system: SystemDef): Boolean = system.id in LIBRETRO_NAMES || screenScraperCovers(system)

/**
 * Descarga de libretro las carátulas de [games]. Prueba el nombre del archivo tal cual y,
 * si no existe, el título limpio con las regiones más comunes. Las que sigan faltando se piden
 * a ScreenScraper, de una en una, si hay una cuenta configurada. Devuelve cuántas ha encontrado
 * y, si ScreenScraper ha cortado, el motivo.
 */
suspend fun scrapeCovers(context: Context, system: SystemDef, games: List<Game>, onProgress: (Int) -> Unit): Pair<Int, String?> {
    val remote = LIBRETRO_NAMES[system.id]
    val account = screenScraperAccount(context)?.takeIf { screenScraperCovers(system) }
    val pending = java.util.concurrent.ConcurrentLinkedQueue<Game>()
    val dir = scrapedCoversDir(context, system.id).apply { mkdirs() }
    val done = AtomicInteger()
    val found = AtomicInteger()
    val limit = Semaphore(4)

    coroutineScope {
        games.map { game ->
            async(Dispatchers.IO) {
                limit.withPermit {
                    val base = game.file.nameWithoutExtension
                    val names = (listOf(base, game.title) + REGIONS.map { "${game.title} ($it)" }).distinct()
                    val target = File(dir, "$base.png")
                    when {
                        remote != null && names.any { download(remote, it, target) } -> found.incrementAndGet()
                        account != null -> pending += game
                    }
                }
                if (account == null || game !in pending) {
                    val count = done.incrementAndGet()
                    withContext(Dispatchers.Main) { onProgress(count) }
                }
            }
        }.awaitAll()
    }
    var stopped: String? = null
    if (account != null) {
        withContext(Dispatchers.IO) {
            for (game in pending) {
                val target = File(dir, "${game.file.nameWithoutExtension}.png")
                when (val result = screenScraperCover(account, system, game, target)) {
                    ScrapeResult.Found -> found.incrementAndGet()
                    ScrapeResult.Missing, ScrapeResult.Offline -> Unit
                    is ScrapeResult.Stop -> { stopped = result.reason; break }
                }
                val count = done.incrementAndGet()
                withContext(Dispatchers.Main) { onProgress(count) }
            }
        }
    }
    return found.get() to stopped
}

/** Nombre del sistema en los repositorios de imágenes de libretro, si lo tiene. */
internal fun libretroName(systemId: String): String? = LIBRETRO_NAMES[systemId]

/** Baja de libretro la imagen [name] de la carpeta [folder] (Named_Boxarts, Named_Logos…) del sistema [system]. */
internal fun download(system: String, name: String, target: File, folder: String = "Named_Boxarts"): Boolean {
    val file = name.replace(FORBIDDEN, "_")
    val repo = system.replace(' ', '_')
    val url = URL("$THUMBNAILS/${Uri.encode(repo)}/master/$folder/${Uri.encode(file)}.png")
    val connection = url.openConnection() as HttpURLConnection
    return try {
        connection.connectTimeout = 8000
        connection.readTimeout = 15000
        val isImage = connection.responseCode == 200 && connection.contentType?.startsWith("image/") == true
        if (!isImage || connection.contentLengthLong > MAX_COVER_BYTES) return false
        val part = File(target.parentFile, target.name + ".part")
        val complete = connection.inputStream.use { input ->
            part.outputStream().use { output ->
                val buffer = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > MAX_COVER_BYTES) break
                    output.write(buffer, 0, read)
                }
                total in 1..MAX_COVER_BYTES
            }
        }
        if (complete) part.renameTo(target) else { part.delete(); false }
    } catch (e: Exception) {
        false
    } finally {
        connection.disconnect()
    }
}
