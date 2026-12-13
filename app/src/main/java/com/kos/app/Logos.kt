package com.kos.app

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val CARBON = "https://raw.githubusercontent.com/RetroPie/es-theme-carbon/master"
// Slate se toma de una réplica en GitHub: el GitLab original limita las descargas seguidas.
private const val SLATE = "https://raw.githubusercontent.com/GeekRhapsody/slate-grid-remix-es-de/main/systems"

/**
 * Qué muestra la tarjeta de cada sistema. [sources] son plantillas de URL, por orden de
 * preferencia, del arte de los temas Carbon (RetroPie) y Slate (ES-DE); «%s» es la carpeta del
 * sistema, que en ambos coincide con la de ES-DE. [dark] indica el fondo para el que está dibujado.
 */
enum class CardStyle(val label: String, val art: String?, val dark: Boolean, val sources: List<String>) {
    Text("Texto", null, false, emptyList()),
    Logo("Logo de la consola", "system", false, listOf("$CARBON/%s/art/system.svg", "$SLATE/%s/images/logo.svg")),
    Controller("Mando", "controller", true, listOf("$CARBON/%s/art/controller.svg", "$SLATE/%s/images/controller.svg")),
    // Solo la consola, sin cartucho ni disco. Recalbox separa algunas por región.
    Console(
        "Consola", "console-only", true,
        listOf("$RECALBOX/%s/data/console.svg", "$RECALBOX/%s/data/eu/console.svg", "$RECALBOX/%s/data/us/console.svg", "$RECALBOX_V9/%s/data/console.svg", "$BATOCERA/%s.png"),
    ),
}

private const val RECALBOX = "https://raw.githubusercontent.com/recalbox/recalbox-themes/master/themes/recalbox-multi"
private const val BATOCERA = "https://raw.githubusercontent.com/fabricecaruso/es-theme-carbon/master/art/consoles"

// El tema actual de Recalbox solo está en GitLab; cubre los sistemas que le faltan al antiguo.
private const val RECALBOX_V9 = "https://gitlab.com/recalbox/recalbox-themes/-/raw/master/themes/recalbox-next-v9"

/** Sistemas que cada tema de Recalbox guarda con otro nombre de carpeta. */
private val FOLDER_NAMES = mapOf(
    RECALBOX to mapOf("tg16" to "pcengine", "arcade" to "mame"),
    RECALBOX_V9 to mapOf("tg16" to "pcengine", "cps" to "auto-arcade-capcom"),
)

private const val MAX_BYTES = 3 * 1024 * 1024

/** Arte ya descargado del sistema, o null. La extensión depende de la fuente de la que vino. */
fun artFile(context: Context, def: SystemDef, style: CardStyle): File? =
    style.art?.let { art ->
        listOf("svg", "png").map { File(context.getExternalFilesDir("logos"), "${def.id}-$art.$it") }.firstOrNull { it.exists() }
    }

/**
 * Descarga el arte que falte para [style], avisando con [onEach] tras cada sistema.
 * Devuelve cuántos sistemas se quedan sin él.
 */
suspend fun downloadArt(context: Context, systems: List<SystemDef>, style: CardStyle, onEach: () -> Unit): Int =
    withContext(Dispatchers.IO) {
        systems.count { def ->
            val art = style.art ?: return@count false
            if (artFile(context, def, style) != null) return@count false
            val folder = context.getExternalFilesDir("logos") ?: return@count true
            folder.mkdirs()
            val found = style.sources.any { source ->
                runCatching {
                    val name = FOLDER_NAMES[source.substringBefore("/%s")]?.get(def.id) ?: def.id
                    // Con la extensión real, para que cada imagen se abra con su decodificador.
                    fetch(source.format(name), File(folder, "${def.id}-$art.${source.substringAfterLast('.')}"))
                }.getOrDefault(false)
            }
            if (found) onEach()
            !found
        }
    }

private fun fetch(url: String, target: File, attempt: Int = 0): Boolean {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout = 8000
    connection.setRequestProperty("User-Agent", "KOsGameLauncher")
    connection.readTimeout = 15000
    try {
        val code = connection.responseCode
        // GitLab limita las peticiones seguidas: se espera y se reintenta.
        if (code == 429 && attempt < 3) {
            connection.disconnect()
            Thread.sleep(2500L * (attempt + 1))
            return fetch(url, target, attempt + 1)
        }
        if (code != 200) return false
        val bytes = connection.inputStream.use { it.readNBytesCompat(MAX_BYTES + 1) }
        if (bytes.size > MAX_BYTES || !isImage(bytes)) return false
        val part = File(target.path + ".part")
        part.writeBytes(bytes)
        return part.renameTo(target)
    } finally {
        connection.disconnect()
    }
}

private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    while (out.size() < limit) {
        val read = read(buffer, 0, minOf(buffer.size, limit - out.size()))
        if (read < 0) break
        out.write(buffer, 0, read)
    }
    return out.toByteArray()
}

/** SVG o PNG: lo único que se acepta como arte de sistema. */
private fun isImage(bytes: ByteArray): Boolean {
    val head = String(bytes, 0, minOf(bytes.size, 2048), Charsets.ISO_8859_1)
    return head.contains("<svg") || head.startsWith("\u0089PNG")
}
