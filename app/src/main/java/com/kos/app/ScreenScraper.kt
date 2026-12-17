package com.kos.app

import android.content.Context
import android.net.Uri
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Properties
import org.json.JSONObject

/**
 * Credenciales de ScreenScraper. Cada usuario pone su cuenta (ssid y sspassword) en
 * «screenscraper.properties», en la carpeta de datos de la app. La ID de programa (devid y
 * devpassword) va dentro de K'Os, metida al compilar desde fuera del repositorio; si el archivo
 * trae otra, manda la del archivo. Nada de esto está en el código.
 */
class ScreenScraperAccount(val devId: String, val devPassword: String, val user: String, val password: String)

fun screenScraperAccount(context: Context): ScreenScraperAccount? {
    val file = File(context.getExternalFilesDir(null), "screenscraper.properties")
    if (!file.isFile) return null
    val values = Properties().apply { runCatching { file.inputStream().use { load(it) } } }
    fun value(key: String) = values.getProperty(key)?.trim().orEmpty()
    val ownDev = value("devid").isNotEmpty() && value("devpassword").isNotEmpty()
    val account = ScreenScraperAccount(
        if (ownDev) value("devid") else BuildConfig.SS_DEV_ID,
        if (ownDev) value("devpassword") else BuildConfig.SS_DEV_PASSWORD,
        value("ssid"), value("sspassword"),
    )
    return account.takeIf { it.devId.isNotEmpty() && it.devPassword.isNotEmpty() && it.user.isNotEmpty() && it.password.isNotEmpty() }
}

/** Identificador de cada sistema en ScreenScraper. */
private val SYSTEM_IDS = mapOf(
    "megadrive" to 1, "mastersystem" to 2, "nes" to 3, "snes" to 4, "gb" to 9, "gbc" to 10, "gba" to 12,
    "gc" to 13, "n64" to 14, "nds" to 15, "n3ds" to 17, "switch" to 225, "psp" to 61, "wii" to 16, "sega32x" to 19, "gamegear" to 21, "dreamcast" to 23,
    "tg16" to 31, "atomiswave" to 53, "naomi" to 56, "psx" to 57, "ps2" to 58, "arcade" to 75,
    "cps" to 75, "cps1" to 6, "cps2" to 7, "cps3" to 8, "ngpc" to 82, "neogeo" to 142, "naomi2" to 230, "pico8" to 234,
)

private val REGION_ORDER = listOf("ss", "sp", "eu", "wor", "us", "jp")
private const val MAX_BYTES = 6 * 1024 * 1024

fun screenScraperCovers(def: SystemDef): Boolean = def.id in SYSTEM_IDS

sealed interface ScrapeResult {
    data object Found : ScrapeResult
    data object Missing : ScrapeResult

    /** No hay red o no responde: se prueba otro día, sin darlo por perdido. */
    data object Offline : ScrapeResult

    /** La cuenta no vale o se ha agotado el cupo del día: no tiene sentido seguir preguntando. */
    data class Stop(val reason: String) : ScrapeResult
}

/** Busca el juego por nombre de archivo y tamaño y guarda su carátula frontal en [target]. */
fun screenScraperCover(account: ScreenScraperAccount, def: SystemDef, game: Game, target: File): ScrapeResult =
    screenScraperMedia(account, def, game, null, listOf("box-2D")) { image, _ ->
        val part = File(target.path + ".part")
        part.writeBytes(image)
        part.renameTo(target)
    }

/**
 * Pide a ScreenScraper el juego, por su CRC32 si se sabe y por nombre y tamaño del archivo, y pasa a
 * [save] la primera imagen de [types] que tenga (en ese orden de preferencia, y dentro de cada tipo la
 * región preferida) junto con su extensión. [save] dice si la ha guardado.
 */
fun screenScraperMedia(
    account: ScreenScraperAccount, def: SystemDef, game: Game, crc: String?, types: List<String>,
    save: (ByteArray, String) -> Boolean,
): ScrapeResult {
    val (result, json) = screenScraperGame(account, def, game, crc)
    if (json == null) return result
    val url = runCatching { mediaUrl(json, types) }.getOrNull() ?: return ScrapeResult.Missing
    val (image, ext) = screenScraperImage(url) ?: return ScrapeResult.Offline
    if (ext == null) return ScrapeResult.Missing
    return if (save(image, ext)) ScrapeResult.Found else ScrapeResult.Missing
}

/** Ficha del juego en ScreenScraper, o el motivo de no tenerla. Usa la red: fuera del hilo de la interfaz. */
fun screenScraperGame(account: ScreenScraperAccount, def: SystemDef, game: Game, crc: String?): Pair<ScrapeResult, JSONObject?> {
    val system = SYSTEM_IDS[def.id] ?: return ScrapeResult.Missing to null
    val query = Uri.parse("https://api.screenscraper.fr/api2/jeuInfos.php").buildUpon()
        .appendQueryParameter("devid", account.devId)
        .appendQueryParameter("devpassword", account.devPassword)
        .appendQueryParameter("softname", "KOsGameLauncher")
        .appendQueryParameter("output", "json")
        .appendQueryParameter("ssid", account.user)
        .appendQueryParameter("sspassword", account.password)
        .appendQueryParameter("systemeid", system.toString())
        .appendQueryParameter("romtype", "rom")
        .apply { if (crc != null) appendQueryParameter("crc", crc) }
        .appendQueryParameter("romnom", game.file.name)
        .appendQueryParameter("romtaille", game.file.length().toString())
        .build().toString()

    val (code, body) = runCatching { get(query) }.getOrElse { return ScrapeResult.Offline to null }
    return when (code) {
        200 -> runCatching { JSONObject(String(body)) }.getOrNull()?.let { ScrapeResult.Found to it } ?: (ScrapeResult.Missing to null)
        401, 403 -> ScrapeResult.Stop(S.SS_REJECTED.s) to null
        423, 426, 429, 430, 431 -> ScrapeResult.Stop(S.SS_QUOTA.s) to null
        else -> ScrapeResult.Missing to null
    }
}

/** Baja una imagen de ScreenScraper: sus bytes y su extensión (null si no es imagen), o null sin red. */
fun screenScraperImage(url: String): Pair<ByteArray, String?>? {
    val (code, image) = runCatching { get(url) }.getOrElse { return null }
    return image to imageType(image).takeIf { code == 200 }
}

/** «png» o «jpg» según los primeros bytes, o null si no es una imagen. */
internal fun imageType(bytes: ByteArray): String? = when {
    bytes.size > 8 && bytes[0] == 0x89.toByte() && bytes[1] == 'P'.code.toByte() -> "png"
    bytes.size > 8 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() -> "jpg"
    else -> null
}

/** Dirección de la mejor imagen: el primer tipo de [types] que haya y, de ese tipo, la región preferida. */
internal fun mediaUrl(json: JSONObject, types: List<String>): String? {
    val medias = json.getJSONObject("response").getJSONObject("jeu").optJSONArray("medias") ?: return null
    val all = (0 until medias.length()).map { medias.getJSONObject(it) }
    for (type in types) {
        val best = all.filter { it.optString("type") == type }
            .minByOrNull { REGION_ORDER.indexOf(it.optString("region")).let { at -> if (at < 0) REGION_ORDER.size else at } }
            ?.optString("url")?.takeIf { it.startsWith("https://") }
        if (best != null) return best
    }
    return null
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
