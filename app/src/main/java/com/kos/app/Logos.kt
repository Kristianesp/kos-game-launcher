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
enum class CardStyle(private val text: S, val art: String?, val dark: Boolean, val sources: List<String>) {
    Text(S.CARD_TEXT, null, false, emptyList()),
    Logo(S.CARD_LOGO, "system", false, listOf("$CARBON/%s/art/system.svg", "$SLATE/%s/images/logo.svg")),
    // El mando real, a color; en las portátiles, la consola. Ver [sourcesFor].
    Controller(S.CARD_CONTROLLER, "mando", true, listOf("$SLATE/%s/images/controller.svg")),
    // Solo la consola, sin cartucho ni disco. Recalbox separa algunas por región.
    Console(
        S.CARD_CONSOLE, "console-only", true,
        listOf("$RECALBOX/%s/data/console.svg", "$RECALBOX/%s/data/eu/console.svg", "$RECALBOX/%s/data/us/console.svg", "$RECALBOX_V9/%s/data/console.svg", "$BATOCERA/%s.png"),
    );

    val label: String get() = text.s
}

/** Portátiles: no tienen mando aparte, así que su «mando» es la propia consola. */
private val HANDHELDS = setOf("gb", "gbc", "gba", "nds", "gamegear", "psp", "ngpc")

/** Placas de recreativa: comparten la palanca y los botones de «arcade». */
private val BOARDS = setOf("cps", "cps1", "cps2", "cps3", "naomi", "naomi2", "atomiswave")

/** De dónde sale el arte de ese sistema: todo del mismo estilo a color, con la consola en las portátiles. */
fun CardStyle.sourcesFor(def: SystemDef): List<String> =
    if (this == CardStyle.Controller && def.id in HANDHELDS) CardStyle.Console.sources else sources

/** Slate dibuja los mandos de pie; se giran para verlos como se cogen. El de Wii sí va de pie. */
fun turned(def: SystemDef, style: CardStyle): Boolean = style == CardStyle.Controller && def.id !in HANDHELDS && def.id != "wii"

private const val RECALBOX = "https://raw.githubusercontent.com/recalbox/recalbox-themes/master/themes/recalbox-multi"
private const val BATOCERA = "https://raw.githubusercontent.com/fabricecaruso/es-theme-carbon/master/art/consoles"

// El tema actual de Recalbox solo está en GitLab; cubre los sistemas que le faltan al antiguo.
private const val RECALBOX_V9 = "https://gitlab.com/recalbox/recalbox-themes/-/raw/master/themes/recalbox-next-v9"

/** Sistemas que cada tema de Recalbox guarda con otro nombre de carpeta. */
private val FOLDER_NAMES = mapOf(
    SLATE to BOARDS.associateWith { "arcade" },
    RECALBOX to mapOf("tg16" to "pcengine", "arcade" to "mame"),
    RECALBOX_V9 to mapOf("tg16" to "pcengine", "cps" to "auto-arcade-capcom"),
)

private const val MAX_BYTES = 3 * 1024 * 1024

/** Arte ya descargado del sistema, o null. La extensión depende de la fuente de la que vino. */
fun artFile(context: Context, def: SystemDef, style: CardStyle): File? =
    style.art?.let { art ->
        listOf("svg", "png").map { File(context.getExternalFilesDir("logos"), "${def.id}-$art.$it") }.firstOrNull { it.exists() }
    }

/** Arte del sistema para [style]: el ya descargado o, si falta, recién bajado. null si no lo hay. */
suspend fun downloadArt(context: Context, def: SystemDef, style: CardStyle): File? =
    withContext(Dispatchers.IO) {
        val art = style.art ?: return@withContext null
        artFile(context, def, style)?.let { return@withContext it }
        val folder = context.getExternalFilesDir("logos") ?: return@withContext null
        folder.mkdirs()
        style.sourcesFor(def).firstNotNullOfOrNull { source ->
            runCatching {
                val name = FOLDER_NAMES[source.substringBefore("/%s")]?.get(def.id) ?: def.id
                // Con la extensión real, para que cada imagen se abra con su decodificador.
                File(folder, "${def.id}-$art.${source.substringAfterLast('.')}").takeIf { fetch(source.format(name), it) }
                    ?.also { if (style == CardStyle.Controller && def.id in BOARDS) tint(it, def.color) }
            }.getOrNull()
        }
    }

/** Amarillos de la palanca y los botones de «arcade», del más claro a la sombra, y cuánto se oscurece cada uno. */
private val STICK_YELLOWS = listOf(
    "#ffe92b" to -0.25f, "#f4db00" to 0f, "#f6dc00" to 0f, "#f4d400" to 0f, "#f1d700" to 0.08f, "#6d662a" to 0.55f, "#5b550f" to 0.65f,
)

/** Cada placa de recreativa lleva la palanca y los botones de su color, para no ser todas iguales. */
private fun tint(file: File, color: Long) {
    val rgb = intArrayOf((color shr 16 and 0xFF).toInt(), (color shr 8 and 0xFF).toInt(), (color and 0xFF).toInt())
    var svg = file.readText()
    for ((yellow, dark) in STICK_YELLOWS) {
        // Negativo aclara hacia el blanco; positivo oscurece hacia el negro.
        val shade = rgb.map { c -> if (dark < 0) (c + (255 - c) * -dark).toInt() else (c * (1 - dark)).toInt() }
        svg = svg.replace(yellow, "#%02x%02x%02x".format(shade[0], shade[1], shade[2]), ignoreCase = true)
    }
    file.writeText(svg)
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
