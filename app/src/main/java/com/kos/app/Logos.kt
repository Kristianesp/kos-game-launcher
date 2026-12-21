package com.kos.app

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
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
    ),
    // Baldosa de color con el logo en blanco encima: usa la imagen del logo (ver [artKey]).
    Tile(S.CARD_TILE, null, false, emptyList()),
    // Mando o consola en foto realista: imágenes propias de K'Os, del mismo aspecto para todos los sistemas.
    Real(S.CARD_REAL, "real2", true, listOf("$KOS/%s.webp"));

    val label: String get() = text.s
}

/** Arte realista de K'Os: se guarda en su repositorio y se baja como el de los temas. */
private const val KOS = "https://raw.githubusercontent.com/Kristianesp/kos-game-launcher/main/art/real"

/** Un modelo del sistema en el arte realista: [slug] es el sufijo de su imagen, vacío en el de serie. */
class Model(val slug: String, private val text: S?, private val fixed: String = "") {
    val label: String get() = text?.s ?: fixed
}

/** Sistemas con varios modelos entre los que elegir (ajustes del sistema). El primero es el de serie. */
val MODELS: Map<String, List<Model>> = mapOf(
    "gbc" to listOf(
        Model("", S.MODEL_TEAL), Model("lima", S.MODEL_LIME), Model("fucsia", S.MODEL_FUCHSIA), Model("rojo", S.MODEL_RED),
        Model("morado", S.MODEL_PURPLE), Model("amarillo", S.MODEL_YELLOW), Model("transparente", S.MODEL_CLEAR),
    ),
    "nds" to listOf(Model("", null, "DSi XL"), Model("blanca", null, "DS Lite")),
    "n3ds" to listOf(Model("", null, "3DS"), Model("snes", null, "New 3DS XL")),
)

/** Sistemas propios de K'Os con imagen realista; los demás (colecciones, apps) conservan su dibujo. */
val REAL_OWN = setOf(FAVORITES, MUSIC)

/** Modelo elegido de cada sistema, por su posición en [MODELS]; lo carga y lo guarda MainActivity. */
val modelPick = androidx.compose.runtime.mutableStateMapOf<String, Int>()

/** Nombre de la imagen realista del sistema: su id y, si no es el modelo de serie, el del modelo. */
fun realName(id: String, pick: Int): String =
    MODELS[id]?.getOrNull(pick)?.slug?.takeIf { it.isNotEmpty() }?.let { "$id-$it" } ?: id

/** El modelo elegido de [def]. */
internal fun pickOf(def: SystemDef): Int = modelPick[def.id] ?: 0

private fun baseName(def: SystemDef, style: CardStyle, pick: Int) = if (style == CardStyle.Real) realName(def.id, pick) else def.id

/** Portátiles: no tienen mando aparte, así que su «mando» es la propia consola. */
private val HANDHELDS = setOf("gb", "gbc", "gba", "nds", "n3ds", "switch", "gamegear", "psp", "ngpc", "pico8")

/** Si el arte de «mando» del sistema es ya la propia consola. */
fun isHandheld(def: SystemDef): Boolean = def.id in HANDHELDS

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
    RECALBOX_V9 to mapOf("tg16" to "pcengine", "cps" to "auto-arcade-capcom", "n3ds" to "3ds"),
    BATOCERA to mapOf("n3ds" to "3ds"),
)

private const val MAX_BYTES = 3 * 1024 * 1024

/** Arte ya descargado del sistema, o null. La extensión depende de la fuente de la que vino. */
fun artFile(context: Context, def: SystemDef, style: CardStyle, pick: Int = pickOf(def)): File? =
    style.art?.let { art ->
        // Los dibujos propios no se mezclan con lo que hubiera bajado una versión anterior.
        if (drawn(def, style) != null) return File(context.getExternalFilesDir("logos"), "${def.id}-$art-$DRAWN.svg").takeIf { it.exists() }
        listOf("svg", "png", "webp").map { File(context.getExternalFilesDir("logos"), "${baseName(def, style, pick)}-$art.$it") }.firstOrNull { it.exists() }
    }

/** Portátiles con la caja en que se vendía la consola: con las tarjetas realistas es lo que enseña la pantalla de abajo. */
val BOXES = setOf("gb", "gbc", "gba", "nds", "nds-blanca", "n3ds", "n3ds-snes", "gamegear", "psp", "ngpc", "switch")

/** Nombre de la caja de [def]: la del modelo [pick] si tiene la suya (DS Lite, New 3DS XL), o la del sistema. null si no hay. */
fun boxName(def: SystemDef, pick: Int = pickOf(def)): String? = realName(def.id, pick).takeIf { it in BOXES } ?: def.id.takeIf { it in BOXES }

/** Dónde va la caja de [def] en la lista de arte ya leído. */
fun boxKey(def: SystemDef): String = "Box/${def.id}"

/** Una descarga a la vez por archivo: la precarga de un modelo y su elección piden el mismo, y escribirían a la vez en él. */
private val GATES = java.util.concurrent.ConcurrentHashMap<String, kotlinx.coroutines.sync.Mutex>()
private suspend fun <T> alone(name: String, work: suspend () -> T): T = GATES.getOrPut(name) { kotlinx.coroutines.sync.Mutex() }.withLock { work() }

/**
 * La caja de la consola: la ya descargada o, si falta, recién bajada. null si el sistema no la tiene. El modelo ([pick])
 * se fija al pedirla: aquí, en otro hilo, podría ser ya otro.
 */
suspend fun downloadBox(context: Context, def: SystemDef, pick: Int = pickOf(def)): File? =
    withContext(Dispatchers.IO) {
        val name = boxName(def, pick) ?: return@withContext null
        val folder = context.getExternalFilesDir("logos") ?: return@withContext null
        val file = File(folder, "$name-box.webp")
        alone(file.name) {
            if (file.exists()) return@alone file
            folder.mkdirs()
            runCatching { file.takeIf { fetch("$KOS/box/$name.webp", it) } }.getOrNull()
        }
    }

/** Favoritos y música no tienen logo de marca: K'Os trae el suyo, con el nombre en cada idioma (el portugués lo escribe como el español). */
internal fun nameCode(): String = if (I18n.lang == Lang.Pt) Lang.Es.code else I18n.lang.code

/** Dónde va el logo con el nombre de [def], en el idioma de ahora, en la lista de arte ya leído. */
fun nameKey(def: SystemDef, code: String = nameCode()): String = "Name/${def.id}/$code"

/** El logo con el nombre ya descargado, o null. */
fun nameFile(context: Context, def: SystemDef, code: String = nameCode()): File? =
    File(context.getExternalFilesDir("logos"), "${def.id}-name-$code.webp").takeIf { def.id in REAL_OWN && it.exists() }

/** El logo con el nombre de favoritos o de música en el idioma [code]: el ya descargado o, si falta, recién bajado. */
suspend fun downloadName(context: Context, def: SystemDef, code: String = nameCode()): File? =
    withContext(Dispatchers.IO) {
        if (def.id !in REAL_OWN) return@withContext null
        nameFile(context, def, code)?.let { return@withContext it }
        val folder = context.getExternalFilesDir("logos") ?: return@withContext null
        folder.mkdirs()
        runCatching { File(folder, "${def.id}-name-$code.webp").takeIf { fetch("$KOS/name/${def.id}-$code.webp", it) } }.getOrNull()
    }

/** Arte del sistema para [style]: el ya descargado o, si falta, recién bajado. null si no lo hay. [pick]: como en [downloadBox]. */
suspend fun downloadArt(context: Context, def: SystemDef, style: CardStyle, pick: Int = pickOf(def)): File? {
    val art = style.art ?: return null
    return withContext(Dispatchers.IO) { alone("${baseName(def, style, pick)}-$art") { fetchArt(context, def, style, art, pick) } }
}

private fun fetchArt(context: Context, def: SystemDef, style: CardStyle, art: String, pick: Int): File? {
    artFile(context, def, style, pick)?.let { return it }
    val folder = context.getExternalFilesDir("logos") ?: return null
    folder.mkdirs()
    drawn(def, style)?.let { svg ->
        return runCatching { File(folder, "${def.id}-$art-$DRAWN.svg").also { it.writeText(svg) } }.getOrNull()
    }
    return style.sourcesFor(def).firstNotNullOfOrNull { source ->
        runCatching {
            val base = baseName(def, style, pick)
            val name = if (style == CardStyle.Real) base else FOLDER_NAMES[source.substringBefore("/%s")]?.get(def.id) ?: def.id
            // Con la extensión real, para que cada imagen se abra con su decodificador.
            File(folder, "$base-$art.${source.substringAfterLast('.')}").takeIf { fetch(source.format(name), it) }
        }.getOrNull()
    }
}

/** Versión de los dibujos propios: al cambiarlos, los ya guardados dejan de valer. */
private const val DRAWN = "kos2"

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

/** Mando de recreativa visto desde arriba: caja clara con bisel y volumen, palanca de bola con gradiente y seis botones del color del sistema. */
private fun stickArt(color: Long): String {
    val main = tone(color, 0f)
    val light = tone(color, -0.38f)
    val deep = tone(color, 0.36f)
    val out = StringBuilder(SVG.format(420, 290))
    out.append("<defs>")
    out.append("<linearGradient id=\"body\" x1=\"0\" y1=\"0\" x2=\"0\" y2=\"1\"><stop offset=\"0%\" stop-color=\"#eef0f5\"/><stop offset=\"100%\" stop-color=\"#c5c9d4\"/></linearGradient>")
    out.append("<linearGradient id=\"plate\" x1=\"0\" y1=\"0\" x2=\"1\" y2=\"1\"><stop offset=\"0%\" stop-color=\"#23262e\"/><stop offset=\"100%\" stop-color=\"#15171c\"/></linearGradient>")
    out.append("<radialGradient id=\"ball\" cx=\"35%\" cy=\"30%\" r=\"65%\"><stop offset=\"0%\" stop-color=\"$light\"/><stop offset=\"55%\" stop-color=\"$main\"/><stop offset=\"100%\" stop-color=\"$deep\"/></radialGradient>")
    out.append("<linearGradient id=\"btn\" x1=\"0\" y1=\"0\" x2=\"0\" y2=\"1\"><stop offset=\"0%\" stop-color=\"$light\"/><stop offset=\"35%\" stop-color=\"$main\"/><stop offset=\"100%\" stop-color=\"$deep\"/></linearGradient>")
    out.append("</defs>")
    out.append("<rect x=\"8\" y=\"34\" width=\"404\" height=\"248\" rx=\"32\" fill=\"#666b78\"/>")
    out.append("<rect x=\"8\" y=\"8\" width=\"404\" height=\"252\" rx=\"32\" fill=\"url(#body)\" stroke=\"#ffffff\" stroke-width=\"2\" stroke-opacity=\".7\"/>")
    out.append("<rect x=\"24\" y=\"22\" width=\"372\" height=\"222\" rx=\"22\" fill=\"url(#plate)\" stroke=\"#383c47\" stroke-width=\"2\"/>")
    out.append("<rect x=\"30\" y=\"26\" width=\"360\" height=\"6\" rx=\"3\" fill=\"#ffffff\" opacity=\".08\"/>")
    for ((sx, sy) in listOf(38 to 36, 382 to 36, 38 to 230, 382 to 230)) {
        out.append("<circle cx=\"$sx\" cy=\"$sy\" r=\"4\" fill=\"#454a57\"/><circle cx=\"$sx\" cy=\"$sy\" r=\"2\" fill=\"#181a20\"/>")
    }
    out.append("<circle cx=\"112\" cy=\"144\" r=\"54\" fill=\"#0f1014\"/><circle cx=\"112\" cy=\"144\" r=\"42\" fill=\"#1b1d24\" stroke=\"#2d313b\" stroke-width=\"2\"/>")
    out.append("<ellipse cx=\"120\" cy=\"158\" rx=\"32\" ry=\"17\" fill=\"#000\" opacity=\".5\"/>")
    out.append("<rect x=\"102\" y=\"112\" width=\"16\" height=\"38\" rx=\"8\" fill=\"#b8bcc6\"/><rect x=\"105\" y=\"114\" width=\"5\" height=\"32\" rx=\"2.5\" fill=\"#ffffff\" opacity=\".65\"/>")
    out.append("<circle cx=\"106\" cy=\"108\" r=\"37\" fill=\"url(#ball)\" stroke=\"$deep\" stroke-width=\"3\"/>")
    out.append(glint(94, 94, 13f, 7.5f, 0.55f))
    for ((x, y) in listOf(222 to 102, 286 to 82, 350 to 88, 214 to 174, 278 to 154, 342 to 160)) {
        out.append("<circle cx=\"$x\" cy=\"${y + 4}\" r=\"30\" fill=\"#0d0e12\"/><circle cx=\"$x\" cy=\"$y\" r=\"26\" fill=\"#2a2e38\"/>")
        out.append("<circle cx=\"$x\" cy=\"$y\" r=\"21\" fill=\"url(#btn)\"/>")
        out.append(glint(x - 6, y - 8, 8.5f, 4.5f, 0.45f))
    }
    out.append("<rect x=\"290\" y=\"212\" width=\"36\" height=\"12\" rx=\"6\" fill=\"#3a3f4d\"/><rect x=\"338\" y=\"212\" width=\"36\" height=\"12\" rx=\"6\" fill=\"#3a3f4d\"/>")
    return out.append("</svg>").toString()
}

/** Dibujo de puntos en la pantalla del mueble: una figura cualquiera, de ningún juego. */
private val SPRITE = listOf(3 to 1, 4 to 1, 2 to 2, 3 to 2, 4 to 2, 5 to 2, 1 to 3, 2 to 3, 4 to 3, 5 to 3, 6 to 3, 1 to 4, 2 to 4, 3 to 4, 4 to 4, 5 to 4, 6 to 4, 2 to 5, 5 to 5, 1 to 6, 6 to 6)

/** Mueble de recreativa de frente: rótulo iluminado y costados del color del sistema, pantalla con cristal, mandos y monedero. */
private fun cabinetArt(color: Long): String {
    val main = tone(color, 0f)
    val light = tone(color, -0.42f)
    val deep = tone(color, 0.38f)
    val out = StringBuilder(SVG.format(300, 430))
    out.append("<defs>")
    out.append("<linearGradient id=\"side\" x1=\"0\" y1=\"0\" x2=\"0\" y2=\"1\"><stop offset=\"0%\" stop-color=\"$main\"/><stop offset=\"100%\" stop-color=\"$deep\"/></linearGradient>")
    out.append("<linearGradient id=\"crt\" x1=\"0\" y1=\"0\" x2=\"1\" y2=\"1\"><stop offset=\"0%\" stop-color=\"#243566\"/><stop offset=\"100%\" stop-color=\"#131b36\"/></linearGradient>")
    out.append("</defs>")
    out.append("<path d=\"M34 28 Q34 12 50 12 H250 Q266 12 266 28 V236 L282 262 V300 H266 V404 Q266 418 252 418 H48 Q34 418 34 404 V300 H18 V262 L34 236 Z\" fill=\"url(#side)\" stroke=\"$light\" stroke-width=\"2\" stroke-opacity=\".45\"/>")
    out.append("<rect x=\"48\" y=\"12\" width=\"204\" height=\"406\" fill=\"#23262e\"/>")
    out.append("<rect x=\"48\" y=\"12\" width=\"204\" height=\"62\" fill=\"$main\"/><rect x=\"58\" y=\"22\" width=\"184\" height=\"40\" rx=\"10\" fill=\"$light\" stroke=\"#ffffff\" stroke-width=\"1.5\" stroke-opacity=\".5\"/>")
    out.append("<rect x=\"82\" y=\"36\" width=\"136\" height=\"12\" rx=\"6\" fill=\"$main\"/>")
    out.append("<rect x=\"56\" y=\"84\" width=\"188\" height=\"148\" rx=\"12\" fill=\"#14161b\" stroke=\"#353945\" stroke-width=\"2\"/><rect x=\"70\" y=\"96\" width=\"160\" height=\"124\" rx=\"8\" fill=\"url(#crt)\"/>")
    out.append("<path d=\"M74 100 H140 L102 216 H74 Z\" fill=\"#ffffff\" opacity=\".06\"/>")
    for ((x, y) in SPRITE) out.append("<rect x=\"${100 + x * 10}\" y=\"${104 + y * 10}\" width=\"10\" height=\"10\" rx=\"2\" fill=\"$light\"/>")
    out.append("<rect x=\"84\" y=\"196\" width=\"10\" height=\"10\" rx=\"2\" fill=\"#fff1e8\"/><rect x=\"206\" y=\"196\" width=\"10\" height=\"10\" rx=\"2\" fill=\"#fff1e8\"/>")
    out.append("<rect x=\"92\" y=\"204\" width=\"116\" height=\"6\" rx=\"3\" fill=\"#fff1e8\" opacity=\".55\"/>")
    out.append("<path d=\"M34 236 H266 L282 262 V300 H18 V262 Z\" fill=\"#3d414d\"/><path d=\"M34 236 H266 L282 262 H18 Z\" fill=\"#525766\"/>")
    out.append("<ellipse cx=\"92\" cy=\"262\" rx=\"20\" ry=\"9\" fill=\"#14161b\"/><rect x=\"88\" y=\"240\" width=\"8\" height=\"22\" rx=\"4\" fill=\"#b0b5c2\"/>")
    out.append("<circle cx=\"92\" cy=\"236\" r=\"14\" fill=\"$main\" stroke=\"$deep\" stroke-width=\"2\"/><circle cx=\"88\" cy=\"232\" r=\"4.5\" fill=\"#fff\" opacity=\".55\"/>")
    for ((x, y) in listOf(160 to 254, 190 to 248, 220 to 254)) {
        out.append("<ellipse cx=\"$x\" cy=\"${y + 3}\" rx=\"13\" ry=\"7.5\" fill=\"#14161b\"/><ellipse cx=\"$x\" cy=\"$y\" rx=\"12\" ry=\"7\" fill=\"$main\"/><ellipse cx=\"${x - 3}\" cy=\"${y - 2}\" rx=\"5\" ry=\"2.5\" fill=\"#fff\" opacity=\".35\"/>")
    }
    out.append("<rect x=\"18\" y=\"286\" width=\"264\" height=\"14\" fill=\"#2d3039\"/><rect x=\"18\" y=\"286\" width=\"264\" height=\"3\" fill=\"#ffffff\" opacity=\".14\"/>")
    out.append("<rect x=\"108\" y=\"316\" width=\"84\" height=\"70\" rx=\"10\" fill=\"#14161b\" stroke=\"#353945\" stroke-width=\"2\"/>")
    for (x in listOf(124, 156)) {
        out.append("<rect x=\"$x\" y=\"332\" width=\"20\" height=\"36\" rx=\"5\" fill=\"$main\" stroke=\"$deep\" stroke-width=\"1.5\"/><rect x=\"${x + 7}\" y=\"341\" width=\"6\" height=\"18\" rx=\"3\" fill=\"#14161b\"/>")
    }
    out.append("<rect x=\"48\" y=\"404\" width=\"204\" height=\"14\" fill=\"#14161b\"/>")
    return out.append("</svg>").toString()
}

/** Lo que enseña la pantalla de la portátil: un corazón de puntos, fila a fila. */
private val HEART = listOf("........", ".rr..rr.", "rrrrrrrw", "rrrrrrrr", ".rrrrrr.", "..rrrr..", "...rr...", "gggggggg")
private val DOTS = mapOf('r' to "#ff004d", 'w' to "#fff1e8", 'g' to "#00e436")

/** Portátil imaginaria para PICO-8: cuerpo del color del sistema con volumen, cruceta biselada, dos botones y pantalla cuadrada con brillo. */
private fun handheldArt(color: Long): String {
    val main = tone(color, 0f)
    val light = tone(color, -0.38f)
    val deep = tone(color, 0.34f)
    val out = StringBuilder(SVG.format(440, 270))
    out.append("<defs>")
    out.append("<linearGradient id=\"hbody\" x1=\"0\" y1=\"0\" x2=\"0\" y2=\"1\"><stop offset=\"0%\" stop-color=\"$light\"/><stop offset=\"20%\" stop-color=\"$main\"/><stop offset=\"100%\" stop-color=\"$deep\"/></linearGradient>")
    out.append("</defs>")
    out.append("<rect x=\"8\" y=\"26\" width=\"424\" height=\"236\" rx=\"48\" fill=\"$deep\"/>")
    out.append("<rect x=\"8\" y=\"8\" width=\"424\" height=\"236\" rx=\"48\" fill=\"url(#hbody)\" stroke=\"#ffffff\" stroke-width=\"2\" stroke-opacity=\".35\"/>")
    out.append("<rect x=\"28\" y=\"18\" width=\"384\" height=\"10\" rx=\"5\" fill=\"#ffffff\" opacity=\".28\"/>")
    out.append("<rect x=\"122\" y=\"26\" width=\"196\" height=\"200\" rx=\"18\" fill=\"#16171d\" stroke=\"#2e313d\" stroke-width=\"2\"/>")
    out.append("<rect x=\"140\" y=\"46\" width=\"160\" height=\"160\" rx=\"6\" fill=\"#1d2b53\"/>")
    HEART.forEachIndexed { y, row ->
        row.forEachIndexed { x, dot -> DOTS[dot]?.let { out.append("<rect x=\"${140 + x * 20}\" y=\"${46 + y * 20}\" width=\"20\" height=\"20\" fill=\"$it\"/>") } }
    }
    out.append("<rect x=\"140\" y=\"46\" width=\"20\" height=\"20\" fill=\"#ffec27\"/><rect x=\"280\" y=\"66\" width=\"20\" height=\"20\" fill=\"#29adff\"/>")
    out.append("<path d=\"M140 46 H210 L170 206 H140 Z\" fill=\"#ffffff\" opacity=\".07\"/>")
    out.append("<rect x=\"55\" y=\"95\" width=\"24\" height=\"68\" rx=\"6\" fill=\"#181920\"/><rect x=\"33\" y=\"117\" width=\"68\" height=\"24\" rx=\"6\" fill=\"#181920\"/>")
    out.append("<circle cx=\"67\" cy=\"129\" r=\"7\" fill=\"#252730\"/>")
    for ((x, y) in listOf(356 to 150, 396 to 112)) {
        out.append("<circle cx=\"$x\" cy=\"${y + 4}\" r=\"22\" fill=\"$deep\"/><circle cx=\"$x\" cy=\"$y\" r=\"19\" fill=\"#1a1b22\" stroke=\"#323542\" stroke-width=\"1.5\"/>")
        out.append(glint(x - 5, y - 6, 6.5f, 3.8f, 0.38f))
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

/** SVG, PNG o WebP: lo único que se acepta como arte de sistema. */
private fun isImage(bytes: ByteArray): Boolean {
    val head = String(bytes, 0, minOf(bytes.size, 2048), Charsets.ISO_8859_1)
    return head.contains("<svg") || head.startsWith("\u0089PNG") || (head.startsWith("RIFF") && head.regionMatches(8, "WEBP", 0, 4))
}
