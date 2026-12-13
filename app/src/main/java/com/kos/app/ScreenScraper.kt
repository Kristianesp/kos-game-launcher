package com.kos.app

import android.content.Context
import android.net.Uri
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Properties
import org.json.JSONObject

/**
 * Credenciales de ScreenScraper. Se leen de «screenscraper.properties» en la carpeta de datos de
 * la app (claves devid, devpassword, ssid y sspassword); nunca van en el código ni en el repositorio.
 */
class ScreenScraperAccount(val devId: String, val devPassword: String, val user: String, val password: String)

fun screenScraperAccount(context: Context): ScreenScraperAccount? {
    val file = File(context.getExternalFilesDir(null), "screenscraper.properties")
    if (!file.isFile) return null
    val values = Properties().apply { file.inputStream().use { load(it) } }
    fun value(key: String) = values.getProperty(key)?.trim().orEmpty()
    val account = ScreenScraperAccount(value("devid"), value("devpassword"), value("ssid"), value("sspassword"))
    return account.takeIf { it.devId.isNotEmpty() && it.devPassword.isNotEmpty() && it.user.isNotEmpty() && it.password.isNotEmpty() }
}

/** Identificador de cada sistema en ScreenScraper. */
private val SYSTEM_IDS = mapOf(
    "megadrive" to 1, "mastersystem" to 2, "nes" to 3, "snes" to 4, "gb" to 9, "gbc" to 10, "gba" to 12,
    "gc" to 13, "nds" to 15, "wii" to 16, "sega32x" to 19, "gamegear" to 21, "dreamcast" to 23,
    "tg16" to 31, "atomiswave" to 53, "naomi" to 56, "psx" to 57, "ps2" to 58, "arcade" to 75,
    "cps" to 75, "ngpc" to 82, "neogeo" to 142, "naomi2" to 230, "pico8" to 234,
)

private val REGION_ORDER = listOf("ss", "sp", "eu", "wor", "us", "jp")
private const val MAX_BYTES = 6 * 1024 * 1024

fun screenScraperCovers(def: SystemDef): Boolean = def.id in SYSTEM_IDS

sealed interface ScrapeResult {
    data object Found : ScrapeResult
    data object Missing : ScrapeResult

    /** La cuenta no vale o se ha agotado el cupo del día: no tiene sentido seguir preguntando. */
    data class Stop(val reason: String) : ScrapeResult
}

/** Busca el juego por nombre de archivo y tamaño y guarda su carátula frontal, o su caja 3D, en [target]. */
fun screenScraperCover(account: ScreenScraperAccount, def: SystemDef, game: Game, target: File, box3d: Boolean = false): ScrapeResult {
    val system = SYSTEM_IDS[def.id] ?: return ScrapeResult.Missing
    val query = Uri.parse("https://api.screenscraper.fr/api2/jeuInfos.php").buildUpon()
        .appendQueryParameter("devid", account.devId)
        .appendQueryParameter("devpassword", account.devPassword)
        .appendQueryParameter("softname", "KOsGameLauncher")
        .appendQueryParameter("output", "json")
        .appendQueryParameter("ssid", account.user)
        .appendQueryParameter("sspassword", account.password)
        .appendQueryParameter("systemeid", system.toString())
        .appendQueryParameter("romtype", "rom")
        .appendQueryParameter("romnom", game.file.name)
        .appendQueryParameter("romtaille", game.file.length().toString())
        .build().toString()

    val (code, body) = runCatching { get(query) }.getOrElse { return ScrapeResult.Missing }
    when (code) {
        200 -> Unit
        401, 403 -> return ScrapeResult.Stop("ScreenScraper rechaza las credenciales")
        423, 426, 429, 430, 431 -> return ScrapeResult.Stop("ScreenScraper ha cortado por hoy (cupo o saturación)")
        else -> return ScrapeResult.Missing
    }
    val url = runCatching { coverUrl(JSONObject(String(body)), if (box3d) "box-3D" else "box-2D") }.getOrNull() ?: return ScrapeResult.Missing
    val (mediaCode, image) = runCatching { get(url) }.getOrElse { return ScrapeResult.Missing }
    val isImage = image.size > 8 && (image[0] == 0x89.toByte() || image[0] == 0xFF.toByte())
    if (mediaCode != 200 || !isImage) return ScrapeResult.Missing
    val part = File(target.path + ".part")
    part.writeBytes(image)
    return if (part.renameTo(target)) ScrapeResult.Found else ScrapeResult.Missing
}

private fun coverUrl(json: JSONObject, type: String): String? {
    val medias = json.getJSONObject("response").getJSONObject("jeu").optJSONArray("medias") ?: return null
    val boxes = (0 until medias.length()).map { medias.getJSONObject(it) }.filter { it.optString("type") == type }
    return boxes.minByOrNull { REGION_ORDER.indexOf(it.optString("region")).let { at -> if (at < 0) REGION_ORDER.size else at } }
        ?.optString("url")?.takeIf { it.startsWith("https://") }
}

private fun get(url: String): Pair<Int, ByteArray> {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout = 10000
    connection.readTimeout = 25000
    try {
        val code = connection.responseCode
        if (code != 200) return code to ByteArray(0)
        val out = java.io.ByteArrayOutputStream()
        connection.inputStream.use { input ->
            val buffer = ByteArray(16 * 1024)
            while (out.size() <= MAX_BYTES) {
                val read = input.read(buffer)
                if (read < 0) break
                out.write(buffer, 0, read)
            }
        }
        return (if (out.size() > MAX_BYTES) 413 else 200) to out.toByteArray()
    } finally {
        connection.disconnect()
    }
}
