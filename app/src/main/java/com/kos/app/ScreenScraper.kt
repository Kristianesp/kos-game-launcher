package com.kos.app

import android.content.Context
import android.net.Uri
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Properties
import org.json.JSONObject

/**
 * Credenciales de ScreenScraper. Cada usuario pone su cuenta (ssid y sspassword) en los ajustes, que la
 * guardan en «screenscraper.properties», en la carpeta de datos de la app; también vale escribirlo a mano. La ID de programa (devid y
 * devpassword) va dentro de K'Os, metida al compilar desde fuera del repositorio; si el archivo
 * trae otra, manda la del archivo. Nada de esto está en el código.
 */
class ScreenScraperAccount(val devId: String, val devPassword: String, val user: String, val password: String)

fun screenScraperAccount(context: Context): ScreenScraperAccount? {
    if (!accountFile(context).isFile) return null
    return readAccount(context).takeIf { it.devId.isNotEmpty() && it.devPassword.isNotEmpty() && it.user.isNotEmpty() && it.password.isNotEmpty() }
}

private fun accountFile(context: Context) = File(context.getExternalFilesDir(null), "screenscraper.properties")

/** Lo que haya en el archivo, aunque falten datos. */
fun readAccount(context: Context): ScreenScraperAccount {
    val values = Properties().apply { runCatching { accountFile(context).inputStream().use { load(it) } } }
    fun value(key: String) = values.getProperty(key)?.trim().orEmpty()
    val ownDev = value("devid").isNotEmpty() && value("devpassword").isNotEmpty()
    return ScreenScraperAccount(
        if (ownDev) value("devid") else BuildConfig.SS_DEV_ID,
        if (ownDev) value("devpassword") else BuildConfig.SS_DEV_PASSWORD,
        value("ssid"), value("sspassword"),
    )
}

/** Guarda la cuenta (con [user] vacío, la quita) sin tocar lo demás del archivo. Devuelve si ha podido. */
fun saveAccount(context: Context, user: String, password: String): Boolean = runCatching {
    val file = accountFile(context)
    val old = if (file.isFile) file.readText(Charsets.ISO_8859_1) else ""
    val part = File(file.path + ".part")
    part.writeText(accountText(old, user, password), Charsets.ISO_8859_1)
    part.renameTo(file).also { if (!it) part.delete() }
}.getOrDefault(false)

private val ACCOUNT_LINE = Regex("^\\s*(ssid|sspassword)\\s*([=:\\s].*)?$")

/** El archivo [old] con la cuenta nueva: cambia sus dos líneas y deja las demás (devid, comentarios) como están. */
internal fun accountText(old: String, user: String, password: String): String {
    val kept = old.lines().filterNot { ACCOUNT_LINE.matches(it) }.dropLastWhile { it.isBlank() }
    val mine = if (user.isEmpty()) emptyList() else listOf("ssid=" + escaped(user), "sspassword=" + escaped(password))
    return (kept + mine).joinToString("\n", postfix = "\n")
}

/** Valor tal como lo lee [Properties]: la barra se dobla y lo que no es ASCII va como \\uXXXX. */
private fun escaped(value: String): String = buildString {
    for (c in value) when {
        c == '\\' -> append("\\\\")
        c in ' '..'~' -> append(c)
        else -> append("\\u").append(c.code.toString(16).padStart(4, '0'))
    }
}

/** Pregunta a ScreenScraper si la cuenta vale: true o false, o null si no se ha podido saber. Usa la red. */
fun checkAccount(account: ScreenScraperAccount): Boolean? {
    if (account.devId.isEmpty() || account.devPassword.isEmpty()) return null
    val (result, response) = ssQuery(account, "ssuserInfos.php", emptyList())
    return when {
        response != null -> response.optJSONObject("ssuser")?.optString("id").orEmpty().isNotEmpty()
        result is ScrapeResult.Stop && result.reason == S.SS_REJECTED.s -> false
        else -> null
    }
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

/** Pregunta a la API [endpoint] con la cuenta y [params]; devuelve el objeto «response» o el motivo de no tenerlo. */
private fun ssQuery(account: ScreenScraperAccount, endpoint: String, params: List<Pair<String, String>>): Pair<ScrapeResult, JSONObject?> {
    val query = Uri.parse("https://api.screenscraper.fr/api2/$endpoint").buildUpon()
        .appendQueryParameter("devid", account.devId)
        .appendQueryParameter("devpassword", account.devPassword)
        .appendQueryParameter("softname", "KOsGameLauncher")
        .appendQueryParameter("output", "json")
        .appendQueryParameter("ssid", account.user)
        .appendQueryParameter("sspassword", account.password)
        .apply { for ((k, v) in params) appendQueryParameter(k, v) }
        .build().toString()
    val (code, body) = runCatching { get(query) }.getOrElse { return ScrapeResult.Offline to null }
    return when (code) {
        200 -> runCatching { JSONObject(String(body)).getJSONObject("response") }.getOrNull()?.let { ScrapeResult.Found to it } ?: (ScrapeResult.Missing to null)
        401, 403 -> ScrapeResult.Stop(S.SS_REJECTED.s) to null
        423, 426, 429, 430, 431 -> ScrapeResult.Stop(S.SS_QUOTA.s) to null
        else -> ScrapeResult.Missing to null
    }
}

/**
 * Ficha del juego («jeu») en ScreenScraper, o el motivo de no tenerla: por [gameId] si se eligió a
 * mano; si no, por su CRC32 si se sabe y por nombre y tamaño del archivo. Usa la red: fuera del hilo de la interfaz.
 */
fun screenScraperGame(account: ScreenScraperAccount, def: SystemDef, game: Game, crc: String?, gameId: String? = null): Pair<ScrapeResult, JSONObject?> {
    val system = SYSTEM_IDS[def.id] ?: return ScrapeResult.Missing to null
    val params = if (gameId != null) listOf("gameid" to gameId, "systemeid" to system.toString())
    else listOfNotNull(
        "systemeid" to system.toString(), "romtype" to "rom", crc?.let { "crc" to it },
        "romnom" to game.file.name, "romtaille" to game.file.length().toString(),
    )
    val (result, response) = ssQuery(account, "jeuInfos.php", params)
    val jeu = response?.optJSONObject("jeu")?.takeIf { it.optString("id").isNotEmpty() } ?: return (if (response != null) ScrapeResult.Missing else result) to null
    return ScrapeResult.Found to jeu
}

/** Un juego de los resultados de buscar por título. */
class SsGame(val id: String, val name: String, val detail: String)

/** Busca por título en el sistema de [def]: hasta 30 juegos, o el motivo de no tenerlos. Usa la red. */
fun screenScraperSearch(account: ScreenScraperAccount, def: SystemDef, text: String): Pair<ScrapeResult, List<SsGame>> {
    val system = SYSTEM_IDS[def.id] ?: return ScrapeResult.Missing to emptyList()
    val (result, response) = ssQuery(account, "jeuRecherche.php", listOf("systemeid" to system.toString(), "recherche" to text))
    val list = response?.optJSONArray("jeux") ?: return result to emptyList()
    val games = (0 until list.length()).mapNotNull { list.optJSONObject(it) }.mapNotNull { jeu ->
        val id = jeu.optString("id").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        val name = regional(jeu.optJSONArray("noms")) ?: return@mapNotNull null
        val year = regional(jeu.optJSONArray("dates"))?.take(4)
        val publisher = jeu.optJSONObject("editeur")?.optString("text")?.takeIf { it.isNotEmpty() }
        SsGame(id, name, listOfNotNull(year, publisher).joinToString("  ·  "))
    }
    return (if (games.isEmpty()) ScrapeResult.Missing else ScrapeResult.Found) to games
}

/** Texto de la región preferida de una lista [{region, text}]. */
private fun regional(items: org.json.JSONArray?): String? {
    if (items == null) return null
    val all = (0 until items.length()).mapNotNull { items.optJSONObject(it) }
    return all.minByOrNull { regionRank(it.optString("region")) }?.optString("text")?.takeIf { it.isNotEmpty() }
}

/** Baja una imagen de ScreenScraper: sus bytes y su extensión (null si no es imagen), o null sin red. */
fun screenScraperImage(url: String): Pair<ByteArray, String?>? {
    val (code, image) = runCatching { get(url) }.getOrElse { return null }
    return image to imageType(image).takeIf { code == 200 }
}

/**
 * Baja [url] (imagen o vídeo) a [dir]/[base].<extensión real> por un .part, sin pasar de [maxBytes].
 * Devuelve el archivo, null si no vale, o lanza IOException sin red. No pisa nada: [dir] no debe tenerlo ya.
 */
fun screenScraperFile(url: String, dir: File, base: String, maxBytes: Long): File? {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout = 10000
    connection.readTimeout = 30000
    try {
        if (connection.responseCode != 200 || connection.contentLengthLong > maxBytes) return null
        dir.mkdirs()
        val part = File(dir, "$base.part")
        var head = ByteArray(0)
        var total = 0L
        connection.inputStream.use { input ->
            part.outputStream().use { out ->
                val buffer = ByteArray(32 * 1024)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    if (head.size < 16) head += buffer.copyOf(minOf(n, 16 - head.size))
                    total += n
                    if (total > maxBytes) break
                    out.write(buffer, 0, n)
                }
            }
        }
        val ext = imageType(head + ByteArray(8)) ?: if (head.size >= 8 && String(head, 4, 4, Charsets.ISO_8859_1) == "ftyp") "mp4" else null
        if (total !in 1..maxBytes || ext == null) { part.delete(); return null }
        val target = File(dir, "$base.$ext")
        if (target.exists() || !part.renameTo(target)) { part.delete(); return null }
        return target
    } finally {
        connection.disconnect()
    }
}

/** «png» o «jpg» según los primeros bytes, o null si no es una imagen. */
internal fun imageType(bytes: ByteArray): String? = when {
    bytes.size > 8 && bytes[0] == 0x89.toByte() && bytes[1] == 'P'.code.toByte() -> "png"
    bytes.size > 8 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() -> "jpg"
    else -> null
}

/** Región preferida en ajustes primero; después el orden de siempre. */
private fun regionRank(region: String): Int {
    val order = (listOfNotNull(ScrapeSettings.region.ss) + REGION_ORDER).distinct()
    return order.indexOf(region).let { if (it < 0) order.size else it }
}

/** Dirección del mejor medio de la ficha [jeu]: el primer tipo de [types] que haya y, de ese tipo, la región preferida. */
internal fun mediaUrl(jeu: JSONObject, types: List<String>): String? {
    val medias = jeu.optJSONArray("medias") ?: return null
    val all = (0 until medias.length()).map { medias.getJSONObject(it) }
    for (type in types) {
        val best = all.filter { it.optString("type") == type }
            .minByOrNull { regionRank(it.optString("region")) }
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
