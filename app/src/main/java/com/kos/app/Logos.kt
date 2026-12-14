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
private val HANDHELDS = setOf("gb", "gbc", "gba", "nds", "gamegear", "psp", "ngpc", "pico8")

/** Placas de recreativa: comparten la palanca y los botones de «arcade». */
private val BOARDS = setOf("cps", "cps1", "cps2", "cps3", "naomi", "naomi2", "atomiswave")

/** De dónde sale el arte de ese sistema: todo del mismo estilo a color, con la consola en las portátiles. */
fun CardStyle.sourcesFor(def: SystemDef): List<String> =
    if (this == CardStyle.Controller && def.id in HANDHELDS) CardStyle.Console.sources else sources

/** Slate dibuja los mandos de pie; se giran para verlos como se cogen. El de Wii sí va de pie. */
fun turned(def: SystemDef, style: CardStyle): Boolean = style == CardStyle.Controller && !def.own && def.id !in HANDHELDS && def.id != "wii" && drawn(def, style) == null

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
        // Los dibujos propios no se mezclan con lo que hubiera bajado una versión anterior.
        if (drawn(def, style) != null) return File(context.getExternalFilesDir("logos"), "${def.id}-$art-$DRAWN.svg").takeIf { it.exists() }
        listOf("svg", "png").map { File(context.getExternalFilesDir("logos"), "${def.id}-$art.$it") }.firstOrNull { it.exists() }
    }

/** Arte del sistema para [style]: el ya descargado o, si falta, recién bajado. null si no lo hay. */
suspend fun downloadArt(context: Context, def: SystemDef, style: CardStyle): File? =
    withContext(Dispatchers.IO) {
        val art = style.art ?: return@withContext null
        artFile(context, def, style)?.let { return@withContext it }
        val folder = context.getExternalFilesDir("logos") ?: return@withContext null
        folder.mkdirs()
        drawn(def, style)?.let { svg ->
            return@withContext runCatching { File(folder, "${def.id}-$art-$DRAWN.svg").also { it.writeText(svg) } }.getOrNull()
        }
        style.sourcesFor(def).firstNotNullOfOrNull { source ->
            runCatching {
                val name = FOLDER_NAMES[source.substringBefore("/%s")]?.get(def.id) ?: def.id
                // Con la extensión real, para que cada imagen se abra con su decodificador.
                File(folder, "${def.id}-$art.${source.substringAfterLast('.')}").takeIf { fetch(source.format(name), it) }
            }.getOrNull()
        }
    }

/** Versión de los dibujos propios: al cambiarlos, los ya guardados dejan de valer. */
private const val DRAWN = "kos1"

/** Recreativas: no hay un mando ni una consola que las represente, así que su arte lo dibuja la app. */
private val CABINETS = BOARDS + "arcade"

/**
 * Arte que dibuja la propia app, en el estilo plano del resto y con el color del sistema: los temas
 * no lo traen o lo traen en foto. Las recreativas, un mando de palanca o un mueble; PICO-8, que no
 * existe como aparato, una portátil imaginaria. null si el sistema tiene arte de verdad.
 */
fun drawn(def: SystemDef, style: CardStyle): String? = when {
    style != CardStyle.Controller && style != CardStyle.Console -> null
    def.id == "pico8" -> handheldArt(def.color)
    def.id !in CABINETS -> null
    style == CardStyle.Controller -> stickArt(def.color)
    else -> cabinetArt(def.color)
}

/** El color aclarado hacia el blanco ([by] negativo) u oscurecido hacia el negro. */
private fun tone(color: Long, by: Float): String {
    val parts = listOf(color shr 16 and 0xFF, color shr 8 and 0xFF, color and 0xFF).map { it.toInt() }
    return parts.joinToString("", "#") { c -> "%02x".format(if (by < 0) (c + (255 - c) * -by).toInt() else (c * (1 - by)).toInt()) }
}

private const val SVG = "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 %d %d\">"
private fun glint(x: Int, y: Int, rx: Float, ry: Float, alpha: Float) =
    "<ellipse cx=\"$x\" cy=\"$y\" rx=\"$rx\" ry=\"$ry\" fill=\"#fff\" opacity=\"$alpha\" transform=\"rotate(-28 $x $y)\"/>"

/** Mando de recreativa visto desde arriba: caja clara, palanca de bola y seis botones del color del sistema. */
private fun stickArt(color: Long): String {
    val main = tone(color, 0f)
    val deep = tone(color, 0.32f)
    val out = StringBuilder(SVG.format(420, 290))
    out.append("<rect x=\"8\" y=\"34\" width=\"404\" height=\"248\" rx=\"30\" fill=\"#7d818c\"/>")
    out.append("<rect x=\"8\" y=\"8\" width=\"404\" height=\"252\" rx=\"30\" fill=\"#c3c6ce\"/>")
    out.append("<rect x=\"24\" y=\"24\" width=\"372\" height=\"220\" rx=\"18\" fill=\"#d9dbe1\"/>")
    out.append("<rect x=\"24\" y=\"24\" width=\"372\" height=\"10\" rx=\"5\" fill=\"#e9eaee\"/>")
    out.append("<circle cx=\"112\" cy=\"142\" r=\"52\" fill=\"#2b2d34\"/><circle cx=\"112\" cy=\"142\" r=\"38\" fill=\"#18191d\"/>")
    out.append("<ellipse cx=\"118\" cy=\"156\" rx=\"30\" ry=\"16\" fill=\"#000\" opacity=\".35\"/>")
    out.append("<rect x=\"100\" y=\"112\" width=\"16\" height=\"36\" rx=\"8\" fill=\"#8e929c\"/>")
    out.append("<circle cx=\"106\" cy=\"112\" r=\"36\" fill=\"$main\" stroke=\"$deep\" stroke-width=\"5\"/>")
    out.append(glint(94, 98, 13f, 8f, 0.45f))
    for ((x, y) in listOf(222 to 104, 286 to 84, 350 to 90, 214 to 176, 278 to 156, 342 to 162)) {
        out.append("<circle cx=\"$x\" cy=\"${y + 3}\" r=\"29\" fill=\"#2b2d34\"/><circle cx=\"$x\" cy=\"$y\" r=\"24\" fill=\"$deep\"/><circle cx=\"$x\" cy=\"$y\" r=\"18\" fill=\"$main\"/>")
        out.append(glint(x - 6, y - 8, 8f, 4.5f, 0.4f))
    }
    out.append("<rect x=\"292\" y=\"212\" width=\"34\" height=\"12\" rx=\"6\" fill=\"#7d818c\"/><rect x=\"340\" y=\"212\" width=\"34\" height=\"12\" rx=\"6\" fill=\"#7d818c\"/>")
    return out.append("</svg>").toString()
}

/** Dibujo de puntos en la pantalla del mueble: una figura cualquiera, de ningún juego. */
private val SPRITE = listOf(3 to 1, 4 to 1, 2 to 2, 3 to 2, 4 to 2, 5 to 2, 1 to 3, 2 to 3, 4 to 3, 5 to 3, 6 to 3, 1 to 4, 2 to 4, 3 to 4, 4 to 4, 5 to 4, 6 to 4, 2 to 5, 5 to 5, 1 to 6, 6 to 6)

/** Mueble de recreativa de frente: rótulo y costados del color del sistema, pantalla, mandos y monedero. */
private fun cabinetArt(color: Long): String {
    val main = tone(color, 0f)
    val light = tone(color, -0.4f)
    val deep = tone(color, 0.35f)
    val out = StringBuilder(SVG.format(300, 430))
    out.append("<path d=\"M34 28 Q34 12 50 12 H250 Q266 12 266 28 V236 L282 262 V300 H266 V404 Q266 418 252 418 H48 Q34 418 34 404 V300 H18 V262 L34 236 Z\" fill=\"$deep\"/>")
    out.append("<rect x=\"48\" y=\"12\" width=\"204\" height=\"406\" fill=\"#2b2d34\"/>")
    out.append("<rect x=\"48\" y=\"12\" width=\"204\" height=\"62\" fill=\"$main\"/><rect x=\"62\" y=\"26\" width=\"176\" height=\"34\" rx=\"8\" fill=\"$light\"/>")
    out.append("<rect x=\"84\" y=\"37\" width=\"132\" height=\"12\" rx=\"6\" fill=\"$main\"/>")
    out.append("<rect x=\"58\" y=\"86\" width=\"184\" height=\"146\" rx=\"8\" fill=\"#18191d\"/><rect x=\"72\" y=\"98\" width=\"156\" height=\"122\" rx=\"6\" fill=\"#1d2b53\"/>")
    for ((x, y) in SPRITE) out.append("<rect x=\"${100 + x * 10}\" y=\"${104 + y * 10}\" width=\"10\" height=\"10\" fill=\"$light\"/>")
    out.append("<rect x=\"84\" y=\"196\" width=\"10\" height=\"10\" fill=\"#fff1e8\"/><rect x=\"206\" y=\"196\" width=\"10\" height=\"10\" fill=\"#fff1e8\"/>")
    out.append("<rect x=\"92\" y=\"204\" width=\"116\" height=\"6\" fill=\"#fff1e8\" opacity=\".5\"/>")
    out.append("<path d=\"M34 236 H266 L282 262 V300 H18 V262 Z\" fill=\"#484c58\"/><path d=\"M34 236 H266 L282 262 H18 Z\" fill=\"#565a67\"/>")
    out.append("<ellipse cx=\"92\" cy=\"262\" rx=\"20\" ry=\"9\" fill=\"#18191d\"/><rect x=\"88\" y=\"240\" width=\"8\" height=\"22\" rx=\"4\" fill=\"#8e929c\"/>")
    out.append("<circle cx=\"92\" cy=\"238\" r=\"13\" fill=\"$main\"/><circle cx=\"88\" cy=\"234\" r=\"4\" fill=\"#fff\" opacity=\".45\"/>")
    for ((x, y) in listOf(160 to 254, 190 to 248, 220 to 254)) {
        out.append("<ellipse cx=\"$x\" cy=\"${y + 3}\" rx=\"12\" ry=\"7\" fill=\"$deep\"/><ellipse cx=\"$x\" cy=\"$y\" rx=\"12\" ry=\"7\" fill=\"$main\"/>")
    }
    out.append("<rect x=\"18\" y=\"286\" width=\"264\" height=\"14\" fill=\"#3a3d47\"/>")
    out.append("<rect x=\"110\" y=\"318\" width=\"80\" height=\"66\" rx=\"8\" fill=\"#18191d\"/>")
    for (x in listOf(124, 156)) {
        out.append("<rect x=\"$x\" y=\"332\" width=\"20\" height=\"34\" rx=\"4\" fill=\"$main\"/><rect x=\"${x + 7}\" y=\"340\" width=\"6\" height=\"16\" rx=\"3\" fill=\"#18191d\"/>")
    }
    out.append("<rect x=\"48\" y=\"404\" width=\"204\" height=\"14\" fill=\"#18191d\"/>")
    return out.append("</svg>").toString()
}

/** Lo que enseña la pantalla de la portátil: un corazón de puntos, fila a fila. */
private val HEART = listOf("........", ".rr..rr.", "rrrrrrrw", "rrrrrrrr", ".rrrrrr.", "..rrrr..", "...rr...", "gggggggg")
private val DOTS = mapOf('r' to "#ff004d", 'w' to "#fff1e8", 'g' to "#00e436")

/** Portátil imaginaria para PICO-8: cuerpo del color del sistema, cruceta, dos botones y pantalla cuadrada. */
private fun handheldArt(color: Long): String {
    val main = tone(color, 0f)
    val light = tone(color, -0.35f)
    val deep = tone(color, 0.3f)
    val out = StringBuilder(SVG.format(440, 270))
    out.append("<rect x=\"8\" y=\"26\" width=\"424\" height=\"236\" rx=\"46\" fill=\"$deep\"/><rect x=\"8\" y=\"8\" width=\"424\" height=\"236\" rx=\"46\" fill=\"$main\"/>")
    out.append("<rect x=\"26\" y=\"20\" width=\"388\" height=\"12\" rx=\"6\" fill=\"$light\" opacity=\".6\"/>")
    out.append("<rect x=\"124\" y=\"28\" width=\"192\" height=\"196\" rx=\"16\" fill=\"#1d1d25\"/><rect x=\"140\" y=\"46\" width=\"160\" height=\"160\" rx=\"4\" fill=\"#1d2b53\"/>")
    HEART.forEachIndexed { y, row ->
        row.forEachIndexed { x, dot -> DOTS[dot]?.let { out.append("<rect x=\"${140 + x * 20}\" y=\"${46 + y * 20}\" width=\"20\" height=\"20\" fill=\"$it\"/>") } }
    }
    out.append("<rect x=\"140\" y=\"46\" width=\"20\" height=\"20\" fill=\"#ffec27\"/><rect x=\"280\" y=\"66\" width=\"20\" height=\"20\" fill=\"#29adff\"/>")
    out.append("<rect x=\"56\" y=\"96\" width=\"22\" height=\"66\" rx=\"5\" fill=\"#1d1d25\"/><rect x=\"34\" y=\"118\" width=\"66\" height=\"22\" rx=\"5\" fill=\"#1d1d25\"/>")
    for ((x, y) in listOf(356 to 150, 396 to 112)) {
        out.append("<circle cx=\"$x\" cy=\"${y + 3}\" r=\"21\" fill=\"$deep\"/><circle cx=\"$x\" cy=\"$y\" r=\"18\" fill=\"#1d1d25\"/>")
        out.append(glint(x - 5, y - 6, 6f, 3.5f, 0.3f))
    }
    out.append("<rect x=\"346\" y=\"200\" width=\"26\" height=\"9\" rx=\"4.5\" fill=\"$deep\"/><rect x=\"380\" y=\"200\" width=\"26\" height=\"9\" rx=\"4.5\" fill=\"$deep\"/>")
    for (slot in 0 until 4) out.append("<rect x=\"${42 + slot * 12}\" y=\"196\" width=\"5\" height=\"22\" rx=\"2.5\" fill=\"$deep\"/>")
    return out.append("</svg>").toString()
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
