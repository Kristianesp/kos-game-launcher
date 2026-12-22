package com.kos.app

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.graphics.drawable.toBitmap
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.Normalizer

/**
 * Estante: una colección de juegos de varios sistemas o un sistema propio hecho de apps de Android
 * (ports, herramientas…). Sale al principio de la lista de sistemas. [items] son claves de juego
 * («sistema/archivo») o paquetes de apps.
 */
data class Shelf(val id: String, val name: String, val apps: Boolean, val items: List<String>, val color: Long)

/** La colección de favoritos: la arman sola los juegos marcados con SELECT. */
const val FAVORITES = "kos-favorites"

/** Cuántos juegos guarda la lista de recientes (SELECT). */
const val RECENT_COUNT = 10

/** El reproductor de música, que va como un sistema más al final de la lista. */
const val MUSIC = "kos-music"

/** Colores que se van dando a los estantes nuevos; se cambian en su cuadro. */
val SHELF_COLORS = listOf(0xFFE0A526, 0xFF3FA7D6, 0xFF4CB87A, 0xFFE0584A, 0xFF9C6ADE, 0xFFEE8A3C, 0xFF2BB3A6, 0xFFD6589C)

object Shelves {
    var list by mutableStateOf<List<Shelf>>(emptyList())

    fun of(id: String): Shelf? = list.firstOrNull { it.id == id }

    fun load(prefs: SharedPreferences) {
        list = runCatching {
            val array = JSONArray(prefs.getString("shelves", "[]"))
            (0 until array.length()).map { index ->
                val o = array.getJSONObject(index)
                val items = o.getJSONArray("items")
                Shelf(o.getString("id"), o.getString("name"), o.getBoolean("apps"), (0 until items.length()).map { items.getString(it) }, o.getLong("color"))
            }
        }.getOrDefault(emptyList())
    }

    fun save(prefs: SharedPreferences) {
        val array = JSONArray()
        for (shelf in list) {
            array.put(
                JSONObject().put("id", shelf.id).put("name", shelf.name).put("apps", shelf.apps)
                    .put("items", JSONArray(shelf.items)).put("color", shelf.color),
            )
        }
        prefs.edit().putString("shelves", array.toString()).apply()
    }

    /** Sustituye el estante de su mismo id, o lo añade al final. */
    fun put(shelf: Shelf) {
        list = if (list.any { it.id == shelf.id }) list.map { if (it.id == shelf.id) shelf else it } else list + shelf
    }
}

val SystemDef.own: Boolean get() = launch is Launch.Own

fun shelfDef(shelf: Shelf) = SystemDef(shelf.id, shelf.name, if (shelf.apps) "APP" else "COL", shelf.color, Launch.Own)

/** Los [RECENT_COUNT] últimos juegos de [played] (clave de juego -> cuándo) que siguen en [systems]. */
fun recentGames(played: Map<String, Long>, systems: List<GameSystem>): List<Game> =
    shelfGames(played.keys, systems).distinctBy { it.file }.sortedByDescending { played["${it.home?.id}/${it.file.name}"] ?: 0L }.take(RECENT_COUNT)

fun musicDef() = SystemDef(MUSIC, S.MUSIC_CARD.s, "♪", SHELF_COLORS[3], Launch.Own)

fun favoritesDef() = SystemDef(FAVORITES, S.FAVORITES.s, "★", SHELF_COLORS[0], Launch.Own)

/** Un juego y su posición en la biblioteca. */
class Indexed(val at: Int, val game: Game)

/** Los juegos de [systems] con alguna de las claves [keys], por su clave (el mismo archivo puede estar en dos memorias), con su sistema de verdad apuntado. */
fun indexGames(keys: Set<String>, systems: List<GameSystem>): Map<String, List<Indexed>> {
    if (keys.isEmpty()) return emptyMap()
    val found = HashMap<String, ArrayList<Indexed>>()
    var at = 0
    for (system in systems) for (game in system.games) {
        val key = "${system.def.id}/${game.file.name}"
        if (key in keys) found.getOrPut(key) { ArrayList(1) } += Indexed(at, game.copy(home = system.def))
        at++
    }
    return found
}

/** Juegos de las claves [keys], sacados de [index]. En orden alfabético; con el mismo título, en el de la biblioteca. */
fun shelfGames(keys: Collection<String>, index: Map<String, List<Indexed>>): List<Game> =
    keys.toSet().flatMap { index[it].orEmpty() }.sortedBy { it.at }.map { it.game }.sortedBy { it.title.lowercase() }

/** Juegos de las claves [keys], buscados en [systems]. */
fun shelfGames(keys: Collection<String>, systems: List<GameSystem>): List<Game> = shelfGames(keys, indexGames(keys.toHashSet(), systems))

/**
 * La lista de sistemas: favoritos, colecciones y sistemas propios delante; luego los de [library] sin los de [hidden] y,
 * al final, la música. [apps]: los juegos ya montados de cada sistema de apps.
 */
fun assembleSystems(library: List<GameSystem>, hidden: Set<String>, favorites: Set<String>, shelves: List<Shelf>, apps: Map<String, GameSystem>): List<GameSystem> {
    val made = shelves.filter { it.apps }.associate { it.id to GameSystem(shelfDef(it), apps[it.id]?.games.orEmpty()) }
    // Los sistemas ocultos no salen, ni sus juegos en favoritos y colecciones; sus archivos siguen ahí.
    val found = library.filter { it.def.id !in hidden }
    val index = indexGames(favorites + shelves.filter { !it.apps }.flatMap { it.items }, found + made.values)
    val built = shelves.map { made[it.id] ?: GameSystem(shelfDef(it), shelfGames(it.items, index)) }
    val own = listOfNotNull(shelfGames(favorites, index).takeIf { it.isNotEmpty() }?.let { GameSystem(favoritesDef(), it) }) + built
    return own + found + listOf(GameSystem(musicDef(), emptyList())).filter { own.isNotEmpty() || library.isNotEmpty() }
}

/** Apps que el usuario abre a mano, en consola o en tele, sin K'Os: las que se pueden cerrar si quedan detrás. */
fun backgroundApps(context: Context): Set<String> {
    val pm = context.packageManager
    return listOf(Intent.CATEGORY_LAUNCHER, Intent.CATEGORY_LEANBACK_LAUNCHER)
        .flatMap { runCatching { pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(it), 0) }.getOrDefault(emptyList()) }
        .map { it.activityInfo.packageName }
        .filterTo(mutableSetOf()) { it != context.packageName }
}

/** App que se puede abrir desde el lanzador. */
data class AppInfo(val pkg: String, val label: String)

/** Apps con icono en el lanzador de Android, sin K'Os. Mira el sistema: fuera del hilo de la interfaz. */
fun launchableApps(context: Context): List<AppInfo> {
    val pm = context.packageManager
    return pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        .map { AppInfo(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
        .filter { it.pkg != context.packageName }
        .distinctBy { it.pkg }
        .sortedBy { it.label.lowercase() }
}

/** Nombre de la app instalada, o null si ya no está. */
fun appLabel(context: Context, pkg: String): String? = runCatching {
    val pm = context.packageManager
    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
}.getOrNull()

private fun appsDir(context: Context): File = File(context.getExternalFilesDir(null), "apps").apply { mkdirs() }

private fun ownImages(context: Context, pkg: String): List<File> =
    appsDir(context).listFiles { f -> f.name.startsWith("$pkg-own-") && f.extension.lowercase() in IMAGES }.orEmpty().toList()

/** Imagen elegida a mano para la app, si la hay. */
fun ownAppImage(context: Context, pkg: String): File? = ownImages(context, pkg).maxByOrNull { it.lastModified() }

/**
 * Guarda [from] como imagen propia de la app y devuelve el archivo. Cada una lleva la hora en el nombre
 * para que no se vea la anterior, guardada en memoria con el mismo nombre. Escribe en disco: fuera del hilo de la interfaz.
 */
fun saveAppImage(context: Context, pkg: String, from: java.io.InputStream, ext: String): File {
    for (old in ownImages(context, pkg)) old.delete()
    val target = File(appsDir(context), "$pkg-own-${System.currentTimeMillis()}.${ext.takeIf { it in IMAGES } ?: "png"}")
    target.outputStream().use { from.copyTo(it) }
    return target
}

/** Carátula de una app: su icono en grande, sobre transparente. Se pinta una vez y se guarda. Fuera del hilo de la interfaz. */
fun appCover(context: Context, pkg: String): File? {
    val file = File(appsDir(context), "$pkg-icon-kos2.png")
    if (file.isFile) return file
    return runCatching {
        val icon = context.packageManager.getApplicationIcon(pkg).toBitmap(512, 512)
        file.outputStream().use { icon.compress(Bitmap.CompressFormat.PNG, 100, it) }
        file
    }.getOrNull()
}

/** Juegos de un sistema de apps: cada app instalada, con su imagen propia o la carátula de K'Os. Fuera del hilo de la interfaz. */
fun appGames(context: Context, shelf: Shelf): List<Game> = shelf.items.mapNotNull { pkg ->
    val label = appLabel(context, pkg) ?: return@mapNotNull null
    Game(File("/kos-apps/$pkg"), label, ownAppImage(context, pkg) ?: appCover(context, pkg), app = pkg)
}.sortedBy { it.title.lowercase() }

/** Dibujo propio de la tarjeta del estante, en el estilo plano de las demás. Lo escribe una vez. */
fun shelfArt(context: Context, def: SystemDef, apps: Boolean): File? = runCatching {
    val kind = when { def.id == FAVORITES -> "star"; def.id == MUSIC -> "player"; apps -> "apps"; else -> "stack" }
    val file = File(appsDir(context), "shelf-$kind-${(def.color and 0xFFFFFF).toString(16)}-kos1.svg")
    if (!file.isFile) file.writeText(
        when (kind) {
            "star" -> starArt(def.color)
            "player" -> playerArt(def.color)
            "apps" -> tilesArt(def.color)
            else -> stackArt(def.color)
        },
    )
    file
}.getOrNull()

private fun hex(color: Long, by: Float): String {
    val parts = listOf(color shr 16 and 0xFF, color shr 8 and 0xFF, color and 0xFF).map { it.toInt() }
    return parts.joinToString("", "#") { c -> "%02x".format(if (by < 0) (c + (255 - c) * -by).toInt() else (c * (1 - by)).toInt()) }
}

private const val SVG_OPEN = "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 %d %d\">"

/** Estrella gruesa con su canto y un brillo. */
private fun starArt(color: Long): String {
    val main = hex(color, 0f)
    val deep = hex(color, 0.35f)
    val light = hex(color, -0.45f)
    fun star(cx: Float, cy: Float, outer: Float, inner: Float) = (0 until 10).joinToString(" ") { i ->
        val r = if (i % 2 == 0) outer else inner
        val a = Math.toRadians(-90.0 + i * 36.0)
        "%.1f,%.1f".format(java.util.Locale.ROOT, cx + r * Math.cos(a), cy + r * Math.sin(a))
    }
    val out = StringBuilder(SVG_OPEN.format(300, 300))
    out.append("<polygon points=\"${star(150f, 164f, 138f, 62f)}\" fill=\"$deep\" stroke=\"$deep\" stroke-width=\"18\" stroke-linejoin=\"round\"/>")
    out.append("<polygon points=\"${star(150f, 152f, 136f, 60f)}\" fill=\"$main\" stroke=\"$main\" stroke-width=\"16\" stroke-linejoin=\"round\"/>")
    out.append("<polygon points=\"${star(150f, 152f, 92f, 40f)}\" fill=\"$light\" opacity=\".35\"/>")
    out.append("<ellipse cx=\"112\" cy=\"98\" rx=\"22\" ry=\"10\" fill=\"#fff\" opacity=\".45\" transform=\"rotate(-34 112 98)\"/>")
    return out.append("</svg>").toString()
}

/** Reproductor de música de bolsillo: pantalla con una nota y rueda de botones. */
private fun playerArt(color: Long): String {
    val main = hex(color, 0f)
    val deep = hex(color, 0.35f)
    val light = hex(color, -0.8f)
    val out = StringBuilder(SVG_OPEN.format(240, 320))
    out.append("<rect x=\"24\" y=\"16\" width=\"192\" height=\"300\" rx=\"34\" fill=\"$deep\"/>")
    out.append("<rect x=\"24\" y=\"4\" width=\"192\" height=\"300\" rx=\"34\" fill=\"$main\"/>")
    out.append("<rect x=\"46\" y=\"28\" width=\"148\" height=\"108\" rx=\"12\" fill=\"#15171c\"/>")
    out.append("<path d=\"M 104 104 L 104 58 L 142 50 L 142 96\" fill=\"none\" stroke=\"$light\" stroke-width=\"8\" stroke-linejoin=\"round\" stroke-linecap=\"round\"/>")
    out.append("<ellipse cx=\"93\" cy=\"105\" rx=\"14\" ry=\"11\" fill=\"$light\"/><ellipse cx=\"131\" cy=\"97\" rx=\"14\" ry=\"11\" fill=\"$light\"/>")
    out.append("<circle cx=\"120\" cy=\"218\" r=\"62\" fill=\"$light\"/><circle cx=\"120\" cy=\"218\" r=\"23\" fill=\"$main\"/>")
    for (x in listOf(78, 162)) out.append("<path d=\"M ${if (x < 120) x + 6 else x - 6} 209 L ${if (x < 120) x - 7 else x + 7} 218 L ${if (x < 120) x + 6 else x - 6} 227 Z\" fill=\"$deep\" stroke=\"$deep\" stroke-width=\"4\" stroke-linejoin=\"round\"/>")
    out.append("<path d=\"M 114 168 L 114 184 L 128 176 Z\" fill=\"$deep\" stroke=\"$deep\" stroke-width=\"4\" stroke-linejoin=\"round\"/>")
    out.append("<path d=\"M 115 253 L 115 267 M 125 253 L 125 267\" stroke=\"$deep\" stroke-width=\"5\" stroke-linecap=\"round\"/>")
    return out.append("</svg>").toString()
}

/** Tres cajas de juego abiertas en abanico. */
private fun stackArt(color: Long): String {
    val out = StringBuilder(SVG_OPEN.format(340, 300))
    for ((angle, by) in listOf(-14f to 0.45f, 14f to 0.3f, 0f to 0f)) {
        val main = hex(color, by)
        val deep = hex(color, by + 0.25f)
        val light = hex(color, by - 0.5f)
        out.append("<g transform=\"rotate($angle 170 286)\">")
        out.append("<rect x=\"98\" y=\"52\" width=\"150\" height=\"214\" rx=\"14\" fill=\"$deep\"/>")
        out.append("<rect x=\"92\" y=\"44\" width=\"150\" height=\"214\" rx=\"14\" fill=\"$main\"/>")
        out.append("<rect x=\"92\" y=\"44\" width=\"22\" height=\"214\" rx=\"10\" fill=\"$deep\" opacity=\".6\"/>")
        out.append("<rect x=\"124\" y=\"62\" width=\"104\" height=\"124\" rx=\"8\" fill=\"$light\"/>")
        out.append("<rect x=\"124\" y=\"200\" width=\"80\" height=\"12\" rx=\"6\" fill=\"$light\" opacity=\".7\"/>")
        out.append("<rect x=\"124\" y=\"222\" width=\"52\" height=\"12\" rx=\"6\" fill=\"$light\" opacity=\".5\"/>")
        out.append("</g>")
    }
    return out.append("</svg>").toString()
}

/** Pantalla con una rejilla de iconos de app. */
private fun tilesArt(color: Long): String {
    val out = StringBuilder(SVG_OPEN.format(300, 300))
    out.append("<rect x=\"14\" y=\"22\" width=\"272\" height=\"272\" rx=\"46\" fill=\"#1d1f25\"/>")
    out.append("<rect x=\"14\" y=\"14\" width=\"272\" height=\"272\" rx=\"46\" fill=\"#2b2d34\"/>")
    val tones = listOf(0f, -0.45f, 0.3f, -0.45f, 0f, -0.75f, 0.3f, -0.75f, 0f)
    for (index in 0 until 9) {
        val x = 40 + (index % 3) * 78
        val y = 40 + (index / 3) * 78
        val fill = if (index == 4) "#f1efe9" else hex(color, tones[index])
        out.append("<rect x=\"$x\" y=\"${y + 4}\" width=\"64\" height=\"64\" rx=\"18\" fill=\"#000\" opacity=\".3\"/>")
        out.append("<rect x=\"$x\" y=\"$y\" width=\"64\" height=\"64\" rx=\"18\" fill=\"$fill\"/>")
    }
    out.append("<circle cx=\"150\" cy=\"150\" r=\"14\" fill=\"${hex(color, 0f)}\"/>")
    return out.append("</svg>").toString()
}

/** Filas del cuadro del estante: 0 nombre, 1 juegos o apps, 2 color, 3 borrar y [GENERAL_ROW], los ajustes de K'Os. Favoritos solo elige juegos. */
fun shelfRows(id: String): List<Int> = (if (id == FAVORITES) listOf(1) else listOf(0, 1, 2, 3)) + GENERAL_ROW

/** Qué se escribe o elige en el [Picker]. */
enum class Pick { NewGames, NewApps, Rename, Games, Apps, Emulator, ScrapeTitle, ScrapeResult, Template, Hidden, HiddenGames, Play, SsUser, SsPassword }

/** Fila del selector: [id] es la clave del juego o el paquete de la app. */
data class PickItem(val id: String, val title: String, val detail: String)

/** Teclado de K'Os: cuatro filas de diez y, debajo, espacio, borrar y aceptar. */
const val KEY_ROWS = "1234567890QWERTYUIOPASDFGHJKLÑZXCVBNM-'."
/** Al escribir una cuenta: los símbolos, en el mismo sitio que las letras. */
const val KEY_SYMBOLS = "@._-+!?#$%&*/\\=:;,'\"()[]{}<>|~^` ñçáéíóú"
/** En una cuenta, la tecla de espacio pasa de minúsculas a mayúsculas y a símbolos. */
const val KEY_SPACE = 40
const val KEY_DELETE = 41
const val KEY_OK = 42

/** Marcas de acento que deja la descomposición: se compila una vez, no en cada llamada. */
private val MARKS = Regex("\\p{M}+")

/** Minúsculas y sin acentos, para buscar sin que importe cómo se escriba. */
fun plain(text: String): String = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(MARKS, "")

/**
 * Teclado con la lista de juegos o apps al lado, para el mando. [items] ya vienen ordenados (los
 * elegidos primero); al escribir se filtran. [single]: elegir uno cierra el selector. [plains]: los títulos
 * de [items] ya pasados por [plain], si se tienen de antes (la búsqueda de juegos los guarda por biblioteca).
 */
class Picker(val mode: Pick, val target: String?, val title: String, val items: List<PickItem>, chosen: Set<String>, text: String = "", plains: List<String>? = null) {
    var text by mutableStateOf(text)
    var key by mutableStateOf(10)
    var inList by mutableStateOf(false)
    var row by mutableStateOf(0)
    var chosen by mutableStateOf(chosen)
    /** Usuario o contraseña: cada letra se escribe tal cual, sin mayúsculas automáticas. */
    val account: Boolean get() = mode == Pick.SsUser || mode == Pick.SsPassword
    /** Teclas de una cuenta: 0 minúsculas, 1 mayúsculas, 2 símbolos. */
    var layer by mutableStateOf(0)
    /** La contraseña va tapada salvo que se pida verla. */
    var shown by mutableStateOf(false)
    val listed: Boolean get() = mode != Pick.NewGames && mode != Pick.NewApps && mode != Pick.Rename && mode != Pick.ScrapeTitle && !account
    val single: Boolean get() = mode == Pick.Emulator || mode == Pick.ScrapeResult || mode == Pick.Template || mode == Pick.Play

    // Cada título se normaliza una vez por selector, no en cada tecla.
    private val titles: List<String> by lazy { plains ?: items.map { plain(it.title) } }

    private var cachedText: String? = null
    private var cached: List<PickItem> = emptyList()

    fun results(): List<PickItem> {
        if (cachedText != text) {
            val words = plain(text).split(' ').filter { it.isNotEmpty() }
            cached = if (words.isEmpty()) items else items.filterIndexed { i, _ -> titles[i].let { t -> words.all { it in t } } }
            cachedText = text
        }
        return cached
    }

    /** Carácter que escribe la tecla [index], como se ve en ella: en los nombres, mayúscula al empezar palabra. */
    fun keyAt(index: Int): Char = when {
        account && layer == 2 -> KEY_SYMBOLS[index]
        if (account) layer == 1 else text.isEmpty() || text.endsWith(' ') -> KEY_ROWS[index].uppercaseChar()
        else -> KEY_ROWS[index].lowercaseChar()
    }

    /** Lo escrito, como se enseña: de una contraseña tapada solo se ve la última letra. */
    fun display(): String = if (mode != Pick.SsPassword || shown || text.isEmpty()) text else "•".repeat(text.length - 1) + text.last()

    fun type(index: Int) {
        if (text.length >= if (account) 64 else 40) return
        text += keyAt(index)
        row = 0
    }

    fun space() { if (account) layer = (layer + 1) % 3 else if (text.isNotEmpty() && !text.endsWith(' ')) text += " "; row = 0 }
    fun delete() { text = text.dropLast(1); row = 0 }

    /** Mueve el cursor del teclado; devuelve false si se sale por la derecha (hacia la lista). */
    fun moveKey(dx: Int, dy: Int): Boolean {
        if (key >= KEY_SPACE) {
            val special = key - KEY_SPACE
            when {
                dy < 0 -> key = 30 + special * 3 + 1
                dx < 0 -> key = KEY_SPACE + (special - 1).coerceAtLeast(0)
                dx > 0 -> if (special == 2) return false else key = KEY_SPACE + special + 1
            }
            return true
        }
        val r = key / 10
        val c = key % 10
        when {
            dy > 0 -> key = if (r == 3) KEY_SPACE + (c * 3 / 10) else key + 10
            dy < 0 -> if (r > 0) key -= 10
            dx < 0 -> if (c > 0) key -= 1
            dx > 0 -> if (c == 9) return false else key += 1
        }
        return true
    }
}
