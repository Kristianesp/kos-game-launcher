package com.kos.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Marcadores de una receta: al abrir cada juego, K'Os pone en su lugar lo que dicen. */
object Mark {
    /** Ruta absoluta del juego, como la recibe RetroArch. */
    const val ROM = "{rom}"
    /** URI de documento del juego dentro de la carpeta a la que se dio acceso (SAF). */
    const val SAF = "{romsaf}"
    /** URI content:// del propio K'Os para ese juego, cedida solo para leerlo. */
    const val PROVIDER = "{romprovider}"
    const val NAME = "{name}"
    const val BASE = "{basename}"
    const val DIR = "{romdir}"
    const val PKG = "{pkg}"
    val ALL = setOf(ROM, SAF, PROVIDER, NAME, BASE, DIR, PKG)
}

/** Nombres de los marcadores en otros lanzadores (ES-DE, Daijishō, Pegasus, Beacon) que significan lo mismo. */
private val ALIASES = mapOf(
    "%ROM%" to Mark.ROM, "%ROMSAF%" to Mark.SAF, "%ROMPROVIDER%" to Mark.PROVIDER, "%BASENAME%" to Mark.BASE,
    "%FILENAME%" to Mark.NAME, "%GAMEDIR%" to Mark.DIR, "%ANDROIDPACKAGE%" to Mark.PKG,
    "%INTERNALDATA%" to "/data/user/0", "%EXTERNALDATA%" to "/storage/emulated/0",
    // file:// no se puede dar a otra app: la URI del juego es la de documento, como la de Daijishō.
    "{file.path}" to Mark.ROM, "{file_path}" to Mark.ROM, "{file.uri}" to Mark.SAF, "{file_uri}" to Mark.SAF,
    "{file.name}" to Mark.NAME, "{file.basename}" to Mark.BASE, "{file.dir}" to Mark.DIR,
)

private val ESDE_VAR = Regex("""%[A-Z][A-Z0-9_]*%""")
private val CURLY = Regex("""\{[A-Za-z0-9_.]+\}""")
private val PACKAGE = Regex("""[A-Za-z0-9_.]+""")
private val ACTIVITY = Regex("""[A-Za-z0-9_.$]*""")
private val CORE = Regex("""[A-Za-z0-9_]+""")

enum class ExtraType { Text, Bool, Int, Long, Uri, Texts }

/** Extra del intent. [items]: los valores de una lista de textos. */
data class RecipeExtra(val key: String, val type: ExtraType, val value: String, val items: List<String> = emptyList())

/**
 * Cómo se abre un juego en un emulador cualquiera, sin cambiar K'Os: la pantalla, la acción, dónde va el juego
 * ([data] y [extras], con marcadores de [Mark]) y si se le vacía la tarea. [activity] vacía: la elige Android por
 * el paquete. [core] sin paquete: un núcleo de RetroArch. [systems]: ids de los sistemas donde se ofrece.
 */
data class Recipe(
    val id: String,
    val name: String,
    val pkg: String,
    val activity: String = "",
    val action: String? = null,
    val data: String? = null,
    val mime: String? = null,
    val categories: List<String> = emptyList(),
    val extras: List<RecipeExtra> = emptyList(),
    val clearTask: Boolean = true,
    val clearTop: Boolean = false,
    val noHistory: Boolean = false,
    val systems: List<String> = emptyList(),
    val core: String? = null,
) {
    fun uses(mark: String): Boolean = (listOfNotNull(data) + extras.flatMap { it.items + it.value }).any { mark in it }

    /** Lo que hace, en una línea corta, para reconocerla en una lista. */
    val summary: String get() = listOfNotNull(
        action?.substringAfterLast('.'), activity.ifEmpty { null }?.substringAfterLast('.')?.let { ".$it" }, data,
        extras.joinToString(" ") { "${it.key}=${it.items.joinToString(",").ifEmpty { it.value }}" }.ifEmpty { null },
    ).joinToString("  ·  ")
}

/** Resultado de leer una receta: buena, con algo que K'Os no sabe hacer, o sin paquete. */
sealed interface Parsed {
    data class Ok(val recipe: Recipe) : Parsed
    data class Unsupported(val token: String) : Parsed
    data object NoPackage : Parsed
}

private class Unknown(val token: String) : Exception()

/** Valor con los nombres de otros lanzadores pasados a los de K'Os; lo que no conoce lo rechaza. */
private fun marks(value: String): String {
    val out = ALIASES.entries.fold(value) { text, (from, to) -> text.replace(from, to) }
    ESDE_VAR.find(out)?.let { throw Unknown(it.value) }
    CURLY.findAll(out).firstOrNull { it.value !in Mark.ALL }?.let { throw Unknown(it.value) }
    return out
}

/** Palabras de una orden; las comillas juntan una con espacios. */
internal fun words(line: String): List<String> {
    val out = ArrayList<String>()
    val word = StringBuilder()
    var quote: Char? = null
    var quoted = false
    for (c in line) when {
        quote != null -> if (c == quote) quote = null else word.append(c)
        c == '"' || c == '\'' -> { quote = c; quoted = true }
        c.isWhitespace() -> if (word.isNotEmpty() || quoted) { out += word.toString(); word.clear(); quoted = false }
        else -> word.append(c)
    }
    if (word.isNotEmpty() || quoted) out += word.toString()
    return out
}

/** Lista separada por comas; «\,» es una coma dentro de un valor. */
private fun items(value: String): List<String> = value.split(Regex("""(?<!\\),""")).map { it.replace("\\,", ",") }

private fun extra(key: String, type: ExtraType, raw: String, token: String): RecipeExtra {
    if (key.isEmpty()) throw Unknown(token)
    return when (type) {
        ExtraType.Bool -> RecipeExtra(key, type, when (raw.lowercase()) { "true", "1" -> "true"; "false", "0" -> "false"; else -> throw Unknown(token) })
        ExtraType.Int -> RecipeExtra(key, type, raw.toIntOrNull()?.toString() ?: throw Unknown(token))
        ExtraType.Long -> RecipeExtra(key, type, raw.toLongOrNull()?.toString() ?: throw Unknown(token))
        ExtraType.Texts -> items(raw).map(::marks).let { RecipeExtra(key, type, it.joinToString(","), it) }
        else -> RecipeExtra(key, type, marks(raw))
    }
}

/** Sin acción y con juego en los datos, se abre para verlo (VIEW), que es lo que esperan casi todos. */
private fun finish(recipe: Recipe): Parsed {
    val done = if (recipe.action == null && recipe.data != null) recipe.copy(action = "android.intent.action.VIEW") else recipe
    if (done.pkg.isEmpty() && done.core == null) return Parsed.NoPackage
    if (done.pkg.isNotEmpty() && !PACKAGE.matches(done.pkg)) return Parsed.Unsupported(done.pkg)
    if (!ACTIVITY.matches(done.activity)) return Parsed.Unsupported(done.activity)
    if (done.core != null && !CORE.matches(done.core)) return Parsed.Unsupported(done.core)
    // Con targetSdk 34 Android no deja dar file:// a otra app (falla al abrir): se avisa al leerla, no al jugar.
    if ((listOfNotNull(done.data) + done.extras.filter { it.type == ExtraType.Uri }.map { it.value }).any { it.trim().startsWith("file:", true) }) return Parsed.Unsupported("file://")
    return Parsed.Ok(done)
}

/**
 * Lee una orden de las que se publican para otros lanzadores y la vuelve receta sobre [base] (nombre, sistemas,
 * paquete). Entiende las dos formas: la de «am start» (-n -a -d -t -c -e --es --ez --ei --el --eu --esa y
 * --activity-clear-task/-top/--activity-no-history), con {file.path} o {file.uri}; y la de ES-DE (%ACTION%=,
 * %DATA%=, %CATEGORY%=, %MIMETYPE%=, %EXTRA_x%=, %EXTRABOOL_x%=, %EXTRAINTEGER_x%=, %EXTRAARRAY_x%=,
 * %ACTIVITY_CLEAR_TASK%…) con %ROM%, %ROMSAF% o %ROMPROVIDER%. La tarea solo se vacía si la orden lo pide.
 */
fun parseCommand(command: String, base: Recipe): Parsed = try {
    var r = base.copy(action = null, data = null, mime = null, categories = emptyList(), extras = emptyList(), clearTask = false, clearTop = false, noHistory = false)
    val all = words(command)
    var at = if (all.firstOrNull() == "am") 1 else 0
    if (all.getOrNull(at) == "start") at++
    fun next(token: String): String = all.getOrNull(at++) ?: throw Unknown(token)
    fun add(e: RecipeExtra) { r = r.copy(extras = r.extras + e) }
    while (at < all.size) {
        val token = all[at++]
        if (token.startsWith("%")) {
            // ES-DE: %NOMBRE% o %NOMBRE%=valor.
            val end = token.indexOf('%', 1)
            if (end < 0) throw Unknown(token)
            val name = token.substring(1, end)
            val rest = token.substring(end + 1)
            if (rest.isNotEmpty() && !rest.startsWith("=")) throw Unknown(token)
            val value = rest.removePrefix("=")
            fun valued(): String = value.ifEmpty { throw Unknown(token) }
            when {
                // El emulador lo dicen «package» y «activity» de la receta.
                name.startsWith("EMULATOR_") -> Unit
                name == "ACTION" -> r = r.copy(action = valued())
                name == "CATEGORY" -> r = r.copy(categories = r.categories + valued())
                name == "MIMETYPE" -> r = r.copy(mime = valued())
                name == "DATA" -> r = r.copy(data = marks(valued()))
                name.startsWith("EXTRABOOL_") -> add(extra(name.removePrefix("EXTRABOOL_"), ExtraType.Bool, valued(), token))
                name.startsWith("EXTRAINTEGER_") -> add(extra(name.removePrefix("EXTRAINTEGER_"), ExtraType.Int, valued(), token))
                name.startsWith("EXTRAARRAY_") -> add(extra(name.removePrefix("EXTRAARRAY_"), ExtraType.Texts, valued(), token))
                name.startsWith("EXTRA_") -> add(extra(name.removePrefix("EXTRA_"), ExtraType.Text, value, token))
                name == "ACTIVITY_CLEAR_TASK" -> r = r.copy(clearTask = true)
                name == "ACTIVITY_CLEAR_TOP" -> r = r.copy(clearTop = true)
                name == "ACTIVITY_NO_HISTORY" -> r = r.copy(noHistory = true)
                else -> throw Unknown("%$name%")
            }
        } else when (token) {
            "--user" -> next(token)
            "-W", "--grant-read-uri-permission" -> Unit
            "-n" -> next(token).let { r = r.copy(pkg = it.substringBefore('/'), activity = if ('/' in it) it.substringAfter('/') else "") }
            "-a" -> r = r.copy(action = next(token))
            "-d" -> r = r.copy(data = marks(next(token)))
            "-t" -> r = r.copy(mime = next(token))
            "-c" -> r = r.copy(categories = r.categories + next(token))
            "-e", "--es" -> add(extra(next(token), ExtraType.Text, next(token), token))
            "--ez" -> add(extra(next(token), ExtraType.Bool, next(token), token))
            "--ei" -> add(extra(next(token), ExtraType.Int, next(token), token))
            "--el" -> add(extra(next(token), ExtraType.Long, next(token), token))
            "--eu" -> add(extra(next(token), ExtraType.Uri, next(token), token))
            "--esa" -> add(extra(next(token), ExtraType.Texts, next(token), token))
            "--activity-clear-task" -> r = r.copy(clearTask = true)
            "--activity-clear-top" -> r = r.copy(clearTop = true)
            "--activity-no-history" -> r = r.copy(noHistory = true)
            else -> throw Unknown(token)
        }
    }
    finish(r)
} catch (e: Unknown) {
    Parsed.Unsupported(e.token)
}

/** Valores de los marcadores que salen de la ruta del juego; las URI las pone quien abre el juego. */
fun markValues(path: String, pkg: String): Map<String, String> {
    val name = path.substringAfterLast('/')
    return mapOf(Mark.ROM to path, Mark.NAME to name, Mark.BASE to name.substringBeforeLast('.'), Mark.DIR to path.substringBeforeLast('/'), Mark.PKG to pkg)
}

/** [template] con cada marcador cambiado por su valor. */
fun fill(template: String, values: Map<String, String>): String = values.entries.fold(template) { text, (mark, value) -> text.replace(mark, value) }

/** Prefijo de las recetas hechas con el mando: «pad.<sistema>.<paquete>», una por app y sistema. */
const val PAD = "pad."

fun padId(systemId: String, pkg: String) = "$PAD$systemId.$pkg"

// ---- emulators.json ----

/** Archivo de recetas del usuario, en Android/data/com.kos.app/files: se puede editar y compartir. */
fun recipesFile(context: Context): File? = context.getExternalFilesDir(null)?.let { File(it, "emulators.json") }

/** Recetas leídas y, si algo falló, el aviso para el usuario. */
class RecipeLoad(val recipes: List<Recipe>, val problem: String?)

private fun JSONObject.text(key: String): String = if (isNull(key)) "" else optString(key)

private fun JSONObject.texts(key: String): List<String> = optJSONArray(key)?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()

/** Sin «id», la identifica su nombre. */
private fun idOf(o: JSONObject): String = o.text("id").ifBlank { o.text("name").ifBlank { o.text("package") } }

/** Una entrada del archivo. Con «command» manda la orden; si no, los campos sueltos. */
internal fun recipeOf(o: JSONObject): Parsed = try {
    val pkg = o.text("package").trim()
    val systems = o.texts("systems").ifEmpty { listOfNotNull(o.text("system").ifBlank { null }) }
    val base = Recipe(idOf(o), o.text("name").ifBlank { pkg.ifBlank { o.text("core") } }, pkg, o.text("activity").trim(), systems = systems, core = o.text("core").ifBlank { null })
    val command = o.text("command")
    if (command.isNotBlank()) parseCommand(command, base)
    else {
        val extras = o.optJSONObject("extras")?.let { e ->
            e.keys().asSequence().toList().map { key ->
                when (val value = e.get(key)) {
                    is Boolean -> extra(key, ExtraType.Bool, value.toString(), key)
                    is Int -> extra(key, ExtraType.Int, value.toString(), key)
                    is Long -> extra(key, ExtraType.Long, value.toString(), key)
                    is JSONArray -> RecipeExtra(key, ExtraType.Texts, "", (0 until value.length()).map { marks(value.optString(it)) }).let { it.copy(value = it.items.joinToString(",")) }
                    else -> extra(key, ExtraType.Text, value.toString(), key)
                }
            }
        }.orEmpty()
        finish(
            base.copy(
                action = o.text("action").ifBlank { null }, data = o.text("data").ifBlank { null }?.let(::marks), mime = o.text("mime").ifBlank { null },
                categories = o.texts("categories"), extras = extras,
                clearTask = o.optBoolean("clearTask", true), clearTop = o.optBoolean("clearTop", false), noHistory = o.optBoolean("noHistory", false),
            ),
        )
    }
} catch (e: Unknown) {
    Parsed.Unsupported(e.token)
}

/**
 * Lee las recetas. Un archivo que no se entiende no se pisa nunca: se aparta con otro nombre y se avisa; una entrada
 * que no se entiende se salta y se avisa, sin tocar el archivo. Fuera del hilo de la interfaz.
 */
fun loadRecipes(file: File): RecipeLoad {
    if (!file.isFile) return RecipeLoad(emptyList(), null)
    val list = runCatching { JSONObject(file.readText()).let { if (it.has("emulators")) it.getJSONArray("emulators") else JSONArray() } }.getOrElse {
        val aside = File(file.parentFile, "emulators-broken-${System.currentTimeMillis()}.json")
        return RecipeLoad(emptyList(), S.RECIPES_BROKEN.s(if (file.renameTo(aside)) aside.name else file.name))
    }
    val recipes = ArrayList<Recipe>()
    var problem: String? = null
    for (index in 0 until list.length()) {
        val o = list.optJSONObject(index) ?: continue
        val name = o.text("name").ifBlank { "#${index + 1}" }
        when (val parsed = recipeOf(o)) {
            is Parsed.Ok -> if (recipes.none { it.id == parsed.recipe.id }) recipes += parsed.recipe
            is Parsed.Unsupported -> problem = problem ?: S.RECIPE_LEFT_OUT.s(name, S.RECIPE_UNSUPPORTED.s(parsed.token))
            Parsed.NoPackage -> problem = problem ?: S.RECIPE_LEFT_OUT.s(name, S.RECIPE_NO_PACKAGE.s)
        }
    }
    return RecipeLoad(recipes, problem)
}

/** La receta como entrada del archivo, con los campos sueltos. */
private fun recipeJson(r: Recipe): JSONObject = JSONObject().apply {
    put("id", r.id)
    put("name", r.name)
    put("systems", JSONArray(r.systems))
    put("package", r.pkg)
    if (r.activity.isNotEmpty()) put("activity", r.activity)
    r.action?.let { put("action", it) }
    r.data?.let { put("data", it) }
    r.mime?.let { put("mime", it) }
    if (r.categories.isNotEmpty()) put("categories", JSONArray(r.categories))
    if (r.extras.isNotEmpty()) put("extras", JSONObject().apply {
        for (e in r.extras) put(e.key, when (e.type) {
            ExtraType.Bool -> e.value == "true"
            ExtraType.Int -> e.value.toInt()
            ExtraType.Long -> e.value.toLong()
            ExtraType.Texts -> JSONArray(e.items)
            else -> e.value
        })
    })
    put("clearTask", r.clearTask)
    if (r.clearTop) put("clearTop", true)
    if (r.noHistory) put("noHistory", true)
}

// org.json escribe «\/»: se deja la barra sola, que el archivo es para leerlo y editarlo a mano.
private fun pretty(root: JSONObject): String = root.toString(2).replace(Regex("""(?<!\\)((?:\\\\)*)\\/"""), "$1/")

/**
 * Cambia la lista del archivo sin tocar lo demás (entradas que no entiende, claves propias) y lo escribe de una
 * vez: primero a un temporal y luego en su sitio. false, sin escribir nada, si el archivo no se entiende.
 * Escribirlo pierde los comentarios y el formato propios: si el archivo los tiene, antes se guarda tal cual en
 * emulators.json.bak.
 */
private fun editRecipes(file: File, change: (JSONArray) -> Unit): Boolean = runCatching {
    val original = if (file.isFile) file.readText() else null
    val root = original?.let(::JSONObject) ?: JSONObject().put("version", 1)
    if (original != null && original.trimEnd() != pretty(root)) File(file.parentFile, file.name + ".bak").writeText(original)
    val list = if (root.has("emulators")) root.getJSONArray("emulators") else JSONArray().also { root.put("emulators", it) }
    change(list)
    val text = pretty(root)
    val temp = File(file.parentFile, file.name + ".tmp")
    temp.writeText(text + "\n")
    if (!temp.renameTo(file)) { temp.delete(); error("rename") }
}.isSuccess

private fun JSONArray.indexOfId(id: String): Int? = (0 until length()).firstOrNull { optJSONObject(it)?.let(::idOf) == id }

/** Guarda [recipe]: sustituye la de su mismo id o la añade al final. Fuera del hilo de la interfaz. */
fun saveRecipe(file: File, recipe: Recipe): Boolean = editRecipes(file) { list ->
    val at = list.indexOfId(recipe.id)
    if (at != null) list.put(at, recipeJson(recipe)) else list.put(recipeJson(recipe))
}

/** Quita la receta [id]. Fuera del hilo de la interfaz. */
fun removeRecipe(file: File, id: String): Boolean = editRecipes(file) { list -> list.indexOfId(id)?.let { list.remove(it) } }

/** Ofrece también en [system] la receta [id] del usuario. Fuera del hilo de la interfaz. */
fun addRecipeSystem(file: File, id: String, system: String): Boolean = editRecipes(file) { list ->
    val o = list.indexOfId(id)?.let { list.getJSONObject(it) } ?: error("gone")
    val systems = o.texts("systems").ifEmpty { listOfNotNull(o.text("system").ifBlank { null }) }
    if (system !in systems) {
        o.remove("system")
        o.put("systems", JSONArray(systems + system))
    }
}
