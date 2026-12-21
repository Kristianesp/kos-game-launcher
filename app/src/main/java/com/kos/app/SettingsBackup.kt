package com.kos.app

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

// Copia de los ajustes de K'Os entre aparatos (de la consola a la tele) desde el panel web. Lo que importa es lo que NO
// viaja: solo se mueven las claves de una lista cerrada de ajustes de aspecto y comportamiento, y todo lo demás de las
// preferencias ("kos") se queda donde está. Filtrar y validar es lógica pura (se prueba en la JVM); el JSON y las
// preferencias de Android quedan en las tres funciones del final.

/** Versión del formato del archivo. */
const val BACKUP_VERSION = 1

/** Lo más que se acepta de un archivo de ajustes: los de verdad ocupan unos pocos KB. */
const val MAX_BACKUP = 256 * 1024

private const val BACKUP_FORMAT = "kos-settings"
private const val MAX_ENTRIES = 2000
private const val MAX_KEY = 64

/** Tipos de preferencia que guarda Android; [tag] es como se nombra cada uno en el archivo. */
enum class PrefType(val tag: String) {
    Flag("boolean"), Whole("int"), Big("long"), Decimal("float"), Text("string"), Items("string-set")
}

/** Tipo de un valor de las preferencias, o null si no es de los seis que guarda Android. */
fun prefTypeOf(value: Any?): PrefType? = when (value) {
    is Boolean -> PrefType.Flag
    is Int -> PrefType.Whole
    is Long -> PrefType.Big
    is Float -> PrefType.Decimal
    is String -> PrefType.Text
    is Set<*> -> PrefType.Items
    else -> null
}

/**
 * Lo que se acepta de una preferencia: su tipo y sus límites. Números: de [low] a [high]; texto: hasta [max] caracteres y,
 * si hay, con la forma [shape]; conjuntos: hasta [count] textos, cada uno con esos mismos límites de texto.
 */
class PrefRule(val type: PrefType, val low: Long = 0, val high: Long = 0, val max: Int = 0, val count: Int = 0, val shape: Regex? = null)

private val FLAG = PrefRule(PrefType.Flag)
private fun whole(low: Int, high: Int) = PrefRule(PrefType.Whole, low.toLong(), high.toLong())
private fun shaped(max: Int, shape: Regex) = PrefRule(PrefType.Text, max = max, shape = shape)
private fun shapedSet(count: Int, max: Int, shape: Regex) = PrefRule(PrefType.Items, max = max, count = count, shape = shape)

// Formas de los textos que guarda K'Os: nombres de enum, los colores del fondo propio (Paint.save), las bandas del
// ecualizador (EQ_BANDS, de -EQ_MAX a EQ_MAX) y los identificadores de sistema o estante.
private val NAME = Regex("[A-Za-z0-9]{1,32}")
private val PAINT = Regex("[A-Za-z]{1,16}(\\|-?\\d{1,4},-?\\d{1,4},-?\\d{1,4}){1,4}")
private val GAINS = Regex("-?\\d{1,3}(,-?\\d{1,3}){0,15}")
private val IDENT = Regex("[A-Za-z0-9_.-]{1,64}")

/**
 * Lista cerrada de ajustes que viajan, con su tipo y sus límites; lo que no está aquí no se exporta ni se importa.
 * Las claves por sistema, por tipo de medio o por modelo se montan con los de esta compilación.
 */
fun backupRules(
    systems: Collection<String> = SYSTEMS.map { it.id },
    models: Collection<String> = MODELS.keys,
    kinds: Collection<String> = MediaKind.entries.map { it.name },
): Map<String, PrefRule> = buildMap {
    // Interruptores: aspecto, sonido y vídeo de la interfaz, y qué busca el scraper.
    for (key in listOf(
        "oled", "legend", "show_clock", "show_battery", "pad_nintendo", "quick_keys", "keep_game", "reflections", "vfx",
        "cart_sounds", "card_back", "video_sound", "videos", "scrape_auto", "boxes3d", "fx_custom", "fx_blur", "fx_reflections",
    )) put(key, FLAG)
    // Posiciones de listas de opciones (el lector ya se las apaña con las que no existen): del 0 en adelante.
    for (key in listOf("view", "sort", "cards", "systems_layout", "covers", "theme", "eq", "stage_covers", "scrape_region")) put(key, whole(0, 63))
    // -1 es «el idioma del sistema».
    put("lang", whole(-1, 63))
    for (key in listOf("systems_size", "logo_height", "count_place", "stage_size", "list_size", "games_size")) put(key, whole(0, 2))
    // Segundos de espera del salvapantallas y posición del retardo del vídeo.
    put("saver_delay", whole(0, 600))
    put("video_delay", whole(0, 60))
    put("backdrop", shaped(32, NAME))
    put("accent", shaped(32, NAME))
    put("font", shaped(32, NAME))
    // Nivel visual y retoques de cada efecto: nombres de FxLevel y Amount.
    for (key in listOf("fx_level", "fx_backdrop", "fx_glow", "fx_depth", "fx_shadows", "fx_motion")) put(key, shaped(16, NAME))
    // Modo rendimiento: nombre de PerfMode.
    put(PERF_KEY, shaped(16, NAME))
    put("backdrop_custom", shaped(120, PAINT))
    put("eq_manual", shaped(80, GAINS))
    // Sistemas ocultos: solo identificadores, sin rutas.
    put("hidden_systems", shapedSet(256, 64, IDENT))
    for (kind in kinds) put("scrape_$kind", FLAG)
    for (id in systems) {
        put("crop_$id", FLAG)
        put("upright_$id", FLAG)
        put("filter_$id", whole(0, 63))
        put("frame_$id", whole(0, 63))
    }
    for (id in models) put("model_$id", whole(0, 31))
}

/** Las reglas de esta compilación, montadas una vez. */
val BACKUP_RULES: Map<String, PrefRule> by lazy { backupRules() }

/**
 * Claves de las preferencias que NUNCA viajan, cada una con su motivo. Pesa más que cualquier regla: aunque una clave
 * de esta lista tuviera regla o llegara en un archivo, se descarta. Ante la duda, una clave nueva se queda aquí.
 */
val EXCLUDED_KEYS: Map<String, String> = mapOf(
    "system" to "última consola abierta: estado de sesión de ese aparato",
    "hidden_games" to "juegos ocultos: pertenecen a la biblioteca de ese aparato",
    "played" to "historial de partidas jugadas: es uso, no ajuste",
    "kept_state" to "ruta absoluta de un guardado y su fecha: solo vale en ese aparato",
    "in_game_on" to "estado del permiso de accesibilidad del aparato",
    "in_game_asked" to "ya se preguntó por el permiso de accesibilidad en ese aparato",
    "fx_auto_cap" to "tope del nivel visual automático: lo que se ha medido en ese aparato",
    "dual" to "modo de doble pantalla: depende de las pantallas del aparato",
    "favorites" to "favoritos: pertenecen a la biblioteca de ese aparato y pisarían los del destino",
    "shelves" to "estantes: llevan juegos y apps de ese aparato y pisarían los del destino",
)

/** Prefijos de claves por sistema o juego que NUNCA viajan, con su motivo. */
val EXCLUDED_PREFIXES: Map<String, String> = mapOf(
    "shell_" to "cartucho personalizado: lleva la ruta absoluta de una etiqueta",
    "emu_" to "emulador elegido (también «emu_app_»): depende de las apps instaladas en ese aparato",
    "label_" to "carpeta de etiquetas: es una carpeta del almacenamiento de ese aparato",
    "spoken_" to "idioma ya aplicado a las opciones de un núcleo: estado de ese aparato",
    "game_screen_" to "pantalla en la que va cada juego: depende de las pantallas del aparato",
)

// Palabras (sueltas, entre guiones bajos) que delatan un secreto o un dato de cuenta. Hoy ninguna clave las lleva: es el
// cinturón por si algún día se guarda una en estas preferencias y alguien le pone regla por descuido.
private val SENSITIVE = setOf(
    "pin", "secret", "secrets", "token", "tokens", "password", "passwd", "pwd", "pass", "credential", "credentials", "cred",
    "ssid", "sspassword", "devid", "devpassword", "auth", "cookie", "csrf", "session", "login", "user", "account", "apikey",
)

/** Si [key] no debe viajar jamás: está en las listas de excluidas, parece un secreto o parece una ruta. */
fun isExcluded(key: String): Boolean =
    key in EXCLUDED_KEYS || EXCLUDED_PREFIXES.keys.any { key.startsWith(it) } || '/' in key || '\\' in key ||
        key.lowercase().split('_', '-', '.', ' ').any { it in SENSITIVE }

/** La regla de [key] si puede viajar: está en [rules], no es demasiado larga y no está excluida. */
fun ruleFor(key: String, rules: Map<String, PrefRule> = BACKUP_RULES): PrefRule? =
    if (key.length > MAX_KEY || isExcluded(key)) null else rules[key]

private fun textFits(rule: PrefRule, text: String): Boolean =
    text.length <= rule.max && text.none { it.isISOControl() } && (rule.shape?.matches(text) ?: true)

/** Si [value] es exactamente del tipo de [rule] y cabe en sus límites. */
fun fits(rule: PrefRule, value: Any?): Boolean = when (rule.type) {
    PrefType.Flag -> value is Boolean
    PrefType.Whole -> value is Int && value.toLong() in rule.low..rule.high
    PrefType.Big -> value is Long && value in rule.low..rule.high
    PrefType.Decimal -> value is Float && value.isFinite()
    PrefType.Text -> value is String && textFits(rule, value)
    PrefType.Items -> value is Set<*> && value.size <= rule.count && value.all { it is String && textFits(rule, it) }
}

/** Lo que se exporta de las preferencias [all]: solo claves que pueden viajar y con un valor que se volvería a aceptar, ordenadas. */
fun exportable(all: Map<String, *>, rules: Map<String, PrefRule> = BACKUP_RULES): Map<String, Any> {
    val out = LinkedHashMap<String, Any>()
    for (key in all.keys.sorted()) {
        val rule = ruleFor(key, rules) ?: continue
        val value = all[key]
        if (value != null && fits(rule, value)) out[key] = value
    }
    return out
}

/** Por qué se rechaza un archivo de ajustes; [code] es lo que ve la página. */
enum class BackupProblem(val code: String) {
    Format("format"), Version("version"), Value("value"), Empty("empty"), Size("size")
}

/** Resultado de revisar un archivo: los valores que se pueden aplicar (y cuántas claves se ignoraron) o el motivo del rechazo. */
sealed interface BackupCheck {
    class Ok(val values: Map<String, Any>, val skipped: Int) : BackupCheck
    class Bad(val why: BackupProblem) : BackupCheck
}

/**
 * Revisa lo que trae un archivo de ajustes: su [version] y sus [entries] ya leídos (un valor que no se pudo leer con el
 * tipo que decía llega como null). Las claves excluidas o desconocidas se ignoran y se cuentan; una clave conocida con un
 * valor de otro tipo o fuera de sus límites rechaza el archivo entero, sin aplicar nada a medias.
 */
fun checkBackup(version: Int?, entries: Map<String, Any?>, rules: Map<String, PrefRule> = BACKUP_RULES): BackupCheck {
    if (version != BACKUP_VERSION) return BackupCheck.Bad(BackupProblem.Version)
    if (entries.size > MAX_ENTRIES) return BackupCheck.Bad(BackupProblem.Format)
    val values = LinkedHashMap<String, Any>()
    var skipped = 0
    for ((key, value) in entries) {
        val rule = ruleFor(key, rules)
        if (rule == null) { skipped++; continue }
        if (value == null || !fits(rule, value)) return BackupCheck.Bad(BackupProblem.Value)
        // Copia propia de los conjuntos: lo revisado no cambia si quien lo entregó lo toca después.
        values[key] = if (value is Set<*>) value.filterIsInstance<String>().toSet() else value
    }
    return if (values.isEmpty()) BackupCheck.Bad(BackupProblem.Empty) else BackupCheck.Ok(values, skipped)
}

// --- JSON y preferencias de Android (esto no se prueba en la JVM de los tests) ---

/** El archivo de ajustes: cada valor con su tipo, para que al volver a leerlo un entero siga siendo entero. */
fun backupJson(values: Map<String, Any>): String {
    val prefs = JSONObject()
    for ((key, value) in values) {
        val type = prefTypeOf(value) ?: continue
        val written: Any = when (value) {
            is Float -> value.toDouble()
            is Set<*> -> JSONArray(value.filterIsInstance<String>().sorted())
            else -> value
        }
        prefs.put(key, JSONObject().put("type", type.tag).put("value", written))
    }
    return JSONObject().put("format", BACKUP_FORMAT).put("version", BACKUP_VERSION).put("prefs", prefs).toString(2)
}

/** El valor de una entrada del archivo con el tipo que declara, o null si no lo cumple. */
private fun readEntry(entry: JSONObject?): Any? {
    if (entry == null) return null
    val value = entry.opt("value")
    return when (entry.optString("type")) {
        PrefType.Flag.tag -> value as? Boolean
        PrefType.Whole.tag -> value as? Int
        PrefType.Big.tag -> when (value) { is Int -> value.toLong(); is Long -> value; else -> null }
        PrefType.Decimal.tag -> (value as? Number)?.toDouble()?.takeIf { it.isFinite() }?.toFloat()
        PrefType.Text.tag -> value as? String
        PrefType.Items.tag -> (value as? JSONArray)?.let { array ->
            if (array.length() > MAX_ENTRIES) return null
            (0 until array.length()).map { array.opt(it) as? String ?: return null }.toSet()
        }
        else -> null
    }
}

/** Lee y revisa el texto de un archivo de ajustes ([checkBackup]); cualquier fallo de formato lo rechaza. */
fun readBackup(text: String, rules: Map<String, PrefRule> = BACKUP_RULES): BackupCheck {
    if (text.length > MAX_BACKUP) return BackupCheck.Bad(BackupProblem.Size)
    return try {
        val root = JSONObject(text)
        if (root.optString("format") != BACKUP_FORMAT) return BackupCheck.Bad(BackupProblem.Format)
        val prefs = root.optJSONObject("prefs") ?: return BackupCheck.Bad(BackupProblem.Format)
        if (prefs.length() > MAX_ENTRIES) return BackupCheck.Bad(BackupProblem.Format)
        val entries = LinkedHashMap<String, Any?>()
        for (key in prefs.keys()) entries[key] = readEntry(prefs.optJSONObject(key))
        checkBackup(root.opt("version") as? Int, entries, rules)
    } catch (e: JSONException) {
        BackupCheck.Bad(BackupProblem.Format)
    }
}

/** Ajustes de efectos que sobran al importar una copia de antes de los niveles: sin ellos, al abrir se pasan «vfx» y «reflections» a los de ahora. */
fun staleFx(values: Map<String, Any>): Set<String> =
    if ("fx_level" in values || "vfx" !in values && "reflections" !in values) emptySet()
    else setOf("fx_level", "fx_custom", "fx_backdrop", "fx_glow", "fx_depth", "fx_shadows", "fx_motion", "fx_blur", "fx_reflections")

/** Escribe los [values] ya revisados en las preferencias, de una vez. Las claves que no vienen no se tocan, salvo [staleFx]. Devuelve si quedó guardado. */
fun applyBackup(prefs: SharedPreferences, values: Map<String, Any>): Boolean {
    val edit = prefs.edit()
    for (key in staleFx(values)) edit.remove(key)
    for ((key, value) in values) when (value) {
        is Boolean -> edit.putBoolean(key, value)
        is Int -> edit.putInt(key, value)
        is Long -> edit.putLong(key, value)
        is Float -> edit.putFloat(key, value)
        is String -> edit.putString(key, value)
        is Set<*> -> edit.putStringSet(key, value.filterIsInstance<String>().toSet())
    }
    return edit.commit()
}
