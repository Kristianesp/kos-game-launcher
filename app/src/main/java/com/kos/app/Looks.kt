package com.kos.app

import android.content.Context
import android.content.SharedPreferences
import android.view.KeyEvent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Point
import android.graphics.PointF
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Environment
import android.view.WindowManager
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Filtros de imagen, los mismos con RetroArch y con el motor integrado, en el orden en que se ofrecen. Se guarda el
 * ordinal: los nuevos van siempre al final. [fixed] es un nombre propio que no se traduce.
 */
enum class Filter(private val text: S?, private val fixed: String? = null) {
    None(S.FILTER_NONE), Crt(null), Lcd(null), Sharp(S.FILTER_SHARP), Smooth(S.FILTER_SMOOTH), Lines(S.FILTER_LINES),
    ZFast(null, "zFast CRT"), CrtPi(null, "CRT-Pi"), Easymode(null, "CRT EasyMode"), Grid(S.FILTER_GRID),
    Tube(S.FILTER_TUBE);

    val label: String get() = text?.s ?: fixed ?: name.uppercase()
}

/** Donde el juego integrado, que va en su propio proceso, deja el filtro que se eligió en su menú. */
private fun filterNote(context: Context, id: String) = File(context.filesDir, "filter/$id")

/** Apunta para el lanzador el filtro elegido con un juego integrado: las preferencias no se comparten entre procesos. */
internal fun noteFilter(context: Context, id: String, filter: Filter) {
    if (SYSTEMS.none { it.id == id }) return
    runCatching { filterNote(context, id).run { parentFile?.mkdirs(); writeText("${filter.ordinal}") } }
}

/** El filtro guardado para [def], sea cual sea el emulador; antes recoge la nota de [noteFilter], si la hay. */
internal fun savedFilter(context: Context, prefs: SharedPreferences, def: SystemDef): Filter {
    val key = "filter_${def.id}"
    val note = filterNote(context, def.id)
    if (note.isFile) {
        runCatching { note.readText().trim().toInt() }.getOrNull()?.takeIf { it in Filter.entries.indices }?.let { prefs.edit().putInt(key, it).apply() }
        note.delete()
    }
    return Filter.entries.getOrElse(prefs.getInt(key, 0)) { Filter.None }
}

/**
 * Una sola vez: hasta RC9 el motor integrado guardaba su filtro aparte. Donde se juega con él, manda el suyo ([old], o
 * ninguno); donde se juega con RetroArch, se queda el que hubiera ([now]).
 */
internal fun joinedFilter(builtin: Boolean, old: Int?, now: Int?): Int? = if (builtin) old ?: now?.let { 0 } else now

internal fun filtersJoined(prefs: SharedPreferences): Boolean = prefs.getBoolean(JOINED, false)

/** Pide saber ya con qué se juega: [Emulators.missing] y las recetas, leídos. */
internal fun joinFilters(context: Context, prefs: SharedPreferences) {
    if (filtersJoined(prefs)) return
    val old = context.getSharedPreferences("emu_options", Context.MODE_PRIVATE)
    val edit = prefs.edit().putBoolean(JOINED, true)
    for (def in SYSTEMS) {
        val key = "filter_${def.id}"
        val shade = old.getInt("@shader_${def.id}", -1).takeIf { it >= 0 }
        joinedFilter(def.active is Launch.Builtin, shade, prefs.getInt(key, -1).takeIf { it >= 0 })?.let { edit.putInt(key, it) }
    }
    edit.apply()
}

private const val JOINED = "filters_joined"

/** Cómo se encaja la imagen del juego en la pantalla. */
enum class Frame(private val text: S) {
    Original(S.FRAME_ORIGINAL),
    Integer(S.FRAME_INTEGER),
    Bezel(S.FRAME_BEZEL),
    Stretch(S.FRAME_STRETCH);

    val label: String get() = text.s
}

/** Resolución nativa del sistema. Sin [aspect] los píxeles son cuadrados. */
private class Geometry(val width: Int, val lines: Int, val aspect: Float? = null)

private val GEOMETRY = mapOf(
    "gb" to Geometry(160, 144), "gbc" to Geometry(160, 144), "gba" to Geometry(240, 160),
    "gamegear" to Geometry(160, 144), "ngpc" to Geometry(160, 152),
    "nes" to Geometry(256, 240, 4f / 3f), "snes" to Geometry(256, 224, 4f / 3f),
    "mastersystem" to Geometry(256, 192, 4f / 3f), "megadrive" to Geometry(320, 224, 4f / 3f),
    "sega32x" to Geometry(320, 224, 4f / 3f), "tg16" to Geometry(256, 240, 4f / 3f),
    "neogeo" to Geometry(320, 224, 4f / 3f),
)

/** Sistemas con resoluciones variadas: admiten filtro pero no un marco de tamaño fijo. */
private val FILTER_ONLY = setOf("arcade", "cps", "cps1", "cps2", "cps3")

/** Sistemas en 3D que iban en una tele: solo los filtros que son una imagen fija, que no les cuestan rendimiento. */
private val COVER_ONLY = setOf("n64", "psx", "dreamcast", "naomi", "naomi2", "atomiswave")

private const val MARK = "# kos"

/** Índices de «Relación de aspecto» en RetroArch. */
private const val ASPECT_TV = 0
private const val ASPECT_FULL = 24
private val RETROARCH get() = File(Environment.getExternalStorageDirectory(), "RetroArch")
private val ASSETS get() = File(RETROARCH, "kos")

/** Carpeta de configuración de RetroArch para el núcleo activo; null si el sistema usa otro emulador. */
private fun folderOf(def: SystemDef): String? = (def.active as? Launch.RetroArch)?.let { coreFolder(it.core) }

/** Filtros que se pueden elegir para el sistema con el emulador que tiene puesto. */
fun filtersFor(def: SystemDef): List<Filter> = when {
    def.active is Launch.Builtin -> Filter.entries
    folderOf(def) == null -> listOf(Filter.None)
    def.id in GEOMETRY || def.id in FILTER_ONLY -> Filter.entries
    def.id in COVER_ONLY -> Filter.entries.filter { it == Filter.None || it in COVER_FILTERS }
    else -> listOf(Filter.None)
}

/**
 * Si RetroArch lleva [filter] como capa. En recreativas no se sabe si el juego va tumbado o de pie: las líneas y la rejilla
 * tapan la pantalla entera (en lo negro no se ven), pero el tubo, que tiene bordes, lo pinta un shader.
 */
internal fun covered(def: SystemDef, filter: Filter): Boolean = filter in COVER_FILTERS && !(filter == Filter.Tube && def.id in FILTER_ONLY)

/**
 * Sistemas en los que RetroArch puede adelantarse un fotograma a los botones («preemptive frames»): solo repite
 * trabajo cuando se pulsa algo, así que apenas gasta. En los de 3D guardar el estado en cada fotograma sí cuesta.
 */
private fun canPreempt(def: SystemDef) = def.id in GEOMETRY || def.id in FILTER_ONLY

/** Proporción con la que se ve en pantalla una imagen de [width] × [height] píxeles de ese sistema. */
fun shownAspect(def: SystemDef, width: Int, height: Int): Float {
    GEOMETRY[def.id]?.let { return it.aspect ?: (it.width.toFloat() / it.lines) }
    // Las recreativas iban en un televisor, de pie o tumbado.
    if (def.id in FILTER_ONLY) return if (width >= height) 4f / 3f else 3f / 4f
    return (width.toFloat() / height).coerceIn(0.5f, 2.4f)
}

fun framesFor(def: SystemDef): List<Frame> = when {
    folderOf(def) == null -> listOf(Frame.Original)
    def.id in GEOMETRY -> Frame.entries
    def.id in FILTER_ONLY -> listOf(Frame.Original, Frame.Integer, Frame.Stretch)
    else -> listOf(Frame.Original, Frame.Stretch)
}

private fun ours(file: File) = !file.exists() || file.useLines { it.firstOrNull() == MARK }

/**
 * Atajos que RetroArch atiende por sí mismo con el mando de Android (los números son códigos de
 * tecla): SELECT + R1 guarda el estado, SELECT + L1 lo carga y SELECT + X abre el menú rápido de
 * RetroArch. SELECT + START abre el menú de K'Os; si ese menú no está activado ([nativeExit]),
 * esa combinación abre el de RetroArch, que no necesita permisos, y SELECT + X cierra el juego. El guardado de la partida se vuelca cada pocos
 * segundos para que cerrar desde el menú no pierda nada.
 */
private fun hotkeys(nativeExit: Boolean): List<String> = listOf(
    "input_enable_hotkey_btn = \"${KeyEvent.KEYCODE_BUTTON_SELECT}\"",
    "input_save_state_btn = \"${KeyEvent.KEYCODE_BUTTON_R1}\"",
    "input_load_state_btn = \"${KeyEvent.KEYCODE_BUTTON_L1}\"",
    "input_menu_toggle_btn = \"${if (nativeExit) KeyEvent.KEYCODE_BUTTON_START else KeyEvent.KEYCODE_BUTTON_X}\"",
    "autosave_interval = \"3\"",
) + if (nativeExit) listOf("input_exit_emulator_btn = \"${KeyEvent.KEYCODE_BUTTON_X}\"", "quit_press_twice = \"false\"") else listOf("quit_press_twice = \"true\"")

/**
 * Centro, en fracción de pantalla, de las zonas táctiles: guardar estado, cargarlo, cargar el siguiente shader, poner o quitar el turbo y salir.
 * Las de la derecha van más adentro: en el borde, el panel lateral de la Retroid se queda el toque.
 */
val TOUCH_SAVE = 0.02f to 0.02f
val TOUCH_LOAD = 0.955f to 0.02f
val TOUCH_SHADER = 0.02f to 0.98f
val TOUCH_TURBO = 0.955f to 0.98f
val TOUCH_EXIT = 0.06f to 0.98f

/** Veces la velocidad normal con el turbo: sin tope, en las consolas sencillas no se podría ni jugar. */
const val TURBO_SPEED = 4

/**
 * Zonas táctiles invisibles en las esquinas. Android no deja enviar botones a otra app, pero el
 * servicio de accesibilidad sí puede tocar la pantalla: así el menú de K'Os guarda y carga el
 * estado, cambia la imagen en vivo, pone el turbo y cierra RetroArch. Son diminutas para que no se pulsen
 * sin querer, y la de salir pide dos toques seguidos.
 */
private fun touchZones(): String = "overlay0_full_screen = true\noverlay0_normalized = true\noverlay0_descs = 5\n" +
    "overlay0_desc0 = \"save_state,${TOUCH_SAVE.first},${TOUCH_SAVE.second},rect,0.012,0.012\"\n" +
    "overlay0_desc1 = \"load_state,${TOUCH_LOAD.first},${TOUCH_LOAD.second},rect,0.012,0.012\"\n" +
    "overlay0_desc2 = \"shader_next,${TOUCH_SHADER.first},${TOUCH_SHADER.second},rect,0.012,0.012\"\n" +
    "overlay0_desc3 = \"toggle_fast_forward,${TOUCH_TURBO.first},${TOUCH_TURBO.second},rect,0.012,0.012\"\n" +
    "overlay0_desc4 = \"exit_emulator,${TOUCH_EXIT.first},${TOUCH_EXIT.second},rect,0.012,0.012\"\n"

/** La configuración de la carpeta de ese juego es de K'Os, así que RetroArch lleva las zonas táctiles. */
fun hasTouchZones(def: SystemDef, game: Game): Boolean = runCatching {
    val override = File(RETROARCH, "config/${folderOf(def)}/${game.file.parentFile?.name}.cfg")
    override.exists() && ours(override)
}.getOrDefault(false)

/** Carpeta con los presets que RetroArch carga en vivo con su acción «siguiente shader». */
private val LIVE get() = File(ASSETS, "live")

/**
 * Parte de la pantalla, centrada, que ocupa la imagen con ese encuadre. Cuando K'Os conoce la
 * geometría del sistema, RetroArch dibuja a pantalla completa y es el shader quien encaja la
 * imagen: así el encuadre se cambia en vivo igual que el filtro. null si lo decide RetroArch.
 */
internal fun fraction(context: Context, def: SystemDef, frame: Frame): PointF? {
    val geometry = GEOMETRY[def.id] ?: return null
    if (frame == Frame.Stretch) return PointF(1f, 1f)
    val screen = screenSize(context, def)
    val view = if (frame == Frame.Original) fit(geometry, screen) else viewport(geometry, screen)
    return PointF(view.width() / screen.x, view.height() / screen.y)
}

/** Forma de la pantalla en la que se juega a ese sistema: ancho entre alto. */
internal fun screenAspect(context: Context, def: SystemDef): Float = screenSize(context, def).let { it.x.toFloat() / it.y }

/** Mayor rectángulo centrado con la proporción original del sistema. */
private fun fit(geometry: Geometry, screen: Point): RectF {
    val aspect = geometry.aspect ?: (geometry.width.toFloat() / geometry.lines)
    val width = min(screen.x.toFloat(), screen.y * aspect)
    val height = width / aspect
    return RectF((screen.x - width) / 2f, (screen.y - height) / 2f, (screen.x + width) / 2f, (screen.y + height) / 2f)
}

/** Escribe en [targets] (por lenguaje de shader) el preset con ese filtro y ese encuadre. */
private fun writePresets(targets: Map<String, File>, filter: Filter, fraction: PointF?) {
    val part = fraction ?: PointF(1f, 1f)
    val tag = "${filter.name.lowercase()}-${(part.x * 10000).roundToInt()}x${(part.y * 10000).roundToInt()}"
    for ((language, preset) in targets) {
        val source = File(ASSETS, "$tag.$language")
        source.writeText(shaderSource(filter, language, part))
        // Sin filtro no se fija el suavizado: manda el que tenga el usuario en RetroArch.
        val smooth = if (bodyOf(filter) == NONE_BODY && filter != Filter.Smooth) "" else "filter_linear0 = \"${filter != Filter.Lcd}\"\n"
        preset.writeText("$MARK\nshaders = \"1\"\nshader0 = \"${source.path}\"\n${smooth}scale_type0 = \"viewport\"\n")
    }
}

/** Lo que hace el shader: nada, si del filtro ya se encarga la capa. */
private fun shadeOf(def: SystemDef, filter: Filter) = if (covered(def, filter)) Filter.None else filter

/** Si el cambio se puede hacer en vivo: el marco y los filtros que son una imagen van en una capa que RetroArch solo carga al abrir. */
fun canLive(def: SystemDef, filter: Filter, filterBefore: Filter, frame: Frame, before: Frame): Boolean = when {
    folderOf(def) == null -> false
    filter == filterBefore && frame == before -> true
    covered(def, filter) || covered(def, filterBefore) -> false
    else -> frame == before || (def.id in GEOMETRY && frame != Frame.Bezel && before != Frame.Bezel)
}

/**
 * Deja el aspecto pedido en los presets en vivo; después basta tocar [TOUCH_SHADER] para que
 * RetroArch lo cargue. Todos los presets de la carpeta llevan lo mismo, así que da igual por cuál
 * vaya. Devuelve false si no se pudo escribir o la configuración de esa carpeta no es de K'Os.
 */
fun prepareLive(context: Context, def: SystemDef, filter: Filter, frame: Frame, folder: String): Boolean = runCatching {
    val override = File(RETROARCH, "config/${folderOf(def) ?: return false}/$folder.cfg")
    if (!override.exists() || !ours(override)) return false
    LIVE.mkdirs()
    for (name in listOf("a", "b")) {
        writePresets(listOf("glsl", "slang").associateWith { File(LIVE, "$name.${it}p") }, shadeOf(def, filter), fraction(context, def, frame))
    }
    true
}.getOrDefault(false)

/**
 * Respuesta y ritmo de RetroArch. [performance] (el modo rendimiento) manda sobre [quick] («Botones más rápidos», solo donde
 * se puede): reparte el trabajo y deja más margen de sonido, a cambio de algo de retardo. Sin ninguno no se escribe nada.
 */
internal fun paceLines(quick: Boolean, performance: Boolean): List<String> = when {
    performance -> listOf(
        "video_threaded = \"true\"", "audio_latency = \"96\"", "rewind_enable = \"false\"", "video_frame_delay = \"0\"",
        "run_ahead_enabled = \"false\"", "preemptive_frames_enable = \"false\"",
    )
    quick -> listOf("preemptive_frames_enable = \"true\"", "run_ahead_enabled = \"false\"", "run_ahead_frames = \"1\"")
    else -> emptyList()
}

/**
 * Escribe en RetroArch la configuración de imagen para la carpeta de juegos [folder]. Usa los
 * archivos «por carpeta de contenido», que mandan sobre los del núcleo sin modificarlos.
 * Devuelve un aviso si no ha podido aplicarla.
 * [resume]: al abrir, RetroArch carga el estado automático que haya, el de la última vez o el que K'Os dejó
 * al reiniciar el juego. [keep]: lo guarda al cerrarse. [quick]: responde antes a los botones ([canPreempt]). [performance]: el modo rendimiento ([paceLines]).
 */
fun applyLook(
    context: Context, def: SystemDef, filter: Filter, frame: Frame, folder: String,
    oled: Boolean = false, nativeExit: Boolean = false, resume: Boolean = false, keep: Boolean = false, quick: Boolean = false, performance: Boolean = false,
): String? {
    val config = File(RETROARCH, "config/${folderOf(def) ?: return null}")
    val override = File(config, "$folder.cfg")
    // Un preset por controlador de vídeo: RetroArch carga .glslp con OpenGL y .slangp con Vulkan.
    val presets = listOf("glsl", "slang").associateWith { File(config, "$folder.${it}p") }
    if (!ours(override) || presets.values.any { !ours(it) }) {
        val untouched = filter == Filter.None && frame == Frame.Original
        return if (untouched) null else S.OWN_CONFIG.s(folder)
    }
    return runCatching {
        config.mkdirs()
        ASSETS.mkdirs()
        val lines = mutableListOf(MARK, "input_overlay_enable = \"true\"")
        lines += hotkeys(nativeExit)
        // Sin carteles de RetroArch: ni al abrir, ni al guardar o cargar.
        lines += "video_font_enable = \"false\""
        // Al cerrar el juego anota lo jugado: por esa nota sabe K'Os que RetroArch se cerró y no sigue detrás.
        lines += "content_runtime_log = \"true\""
        lines += "fastforward_ratio = \"$TURBO_SPEED.000000\""
        if (keep || resume) lines += "savestate_auto_load = \"$resume\""
        if (keep) {
            lines += "savestate_auto_save = \"true\""
            // Con cada estado, la foto del momento: es la que enseñan los recientes.
            lines += "savestate_thumbnail_enable = \"true\""
        }
        lines += paceLines(quick && canPreempt(def), performance)
        lines += "video_shader_dir = \"${LIVE.path}\""
        var overlay = File(ASSETS, "touch.cfg")
        var opacity = "0.000000"
        overlay.writeText("overlays = 1\n" + touchZones())
        val part = fraction(context, def, frame)
        val screen = screenSize(context, def)
        val cover = filter.takeIf { covered(def, it) }?.let { coverOf(it, lcdOf(def.id)) }
        cover?.area = coverArea(def, frame, screen)
        val shaded = filter != Filter.None && cover == null || part != null
        if (shaded) lines += "video_shader_enable = \"true\""
        when {
            part != null -> {
                // Pantalla completa: la imagen la encaja el shader.
                lines += "video_scale_integer = \"false\""
                lines += "aspect_ratio_index = \"$ASPECT_FULL\""
            }
            frame == Frame.Stretch -> {
                lines += "video_scale_integer = \"false\""
                lines += "aspect_ratio_index = \"$ASPECT_FULL\""
            }
            frame != Frame.Original -> lines += "video_scale_integer = \"true\""
            // La capa va medida para una tele: que el núcleo no decida otra forma.
            cover != null && def.id in COVER_ONLY -> lines += "aspect_ratio_index = \"$ASPECT_TV\""
        }
        val bezel = frame == Frame.Bezel && part != null
        if (bezel || cover != null) {
            val name = "${def.id}-${if (filter == Filter.None) "plain" else filter.name.lowercase()}" + (if (bezel) "-bezel" else "") + if (oled && bezel) "-oled" else ""
            val image = File(ASSETS, "$name.png")
            drawLayer(screen, image, cover) { if (bezel) drawBezel(it, def, filter, screen, viewport(GEOMETRY.getValue(def.id), screen), oled) }
            overlay = File(ASSETS, "$name.cfg")
            opacity = "1.000000"
            overlay.writeText("overlays = 1\noverlay0_overlay = \"${image.name}\"\n" + touchZones())
        }
        lines += "input_overlay = \"${overlay.path}\""
        lines += "input_overlay_opacity = \"$opacity\""
        lines += "input_overlay_hide_when_gamepad_connected = \"false\""
        lines += "input_overlay_auto_scale = \"false\""
        lines += "input_overlay_auto_rotate = \"false\""
        lines += "input_overlay_scale_landscape = \"1.000000\""
        lines += "input_overlay_aspect_adjust_landscape = \"0.000000\""
        lines += "input_overlay_x_offset_landscape = \"0.000000\""
        lines += "input_overlay_y_offset_landscape = \"0.000000\""
        override.writeText(lines.joinToString("\n", postfix = "\n"))

        if (shaded) writePresets(presets, shadeOf(def, filter), part) else presets.values.forEach { it.delete() }
        prepareLive(context, def, filter, frame, folder)
        null
    }.getOrElse { "No he podido escribir la configuración de imagen en RetroArch" }
}

private fun screenSize(context: Context, def: SystemDef): Point {
    val size = Point()
    // Con dos pantallas, la del juego: cada una tiene su tamaño. Se lee el físico porque getRealSize da a veces el de la
    // pantalla donde está la última ventana de K'Os.
    Dual.target(context, def)?.mode?.let { size.set(it.physicalWidth, it.physicalHeight) }
        ?: @Suppress("DEPRECATION") context.getSystemService(WindowManager::class.java).defaultDisplay.getRealSize(size)
    return Point(max(size.x, size.y), min(size.x, size.y))
}

/**
 * Mayor rectángulo centrado en el que cada línea del sistema ocupa un número entero de píxeles,
 * que es lo que hace que las líneas del filtro salgan todas iguales. Si el siguiente tamaño se
 * sale menos de un 6 % por los lados, se usa estrechándolo al ancho de la pantalla.
 */
private fun viewport(geometry: Geometry, screen: Point): RectF {
    val aspect = geometry.aspect ?: (geometry.width.toFloat() / geometry.lines)
    val scale = min(screen.y / geometry.lines, (screen.x * 1.06f / (geometry.lines * aspect)).toInt()).coerceAtLeast(1)
    val height = geometry.lines * scale
    val wanted = if (geometry.aspect == null) geometry.width * scale else (height * aspect / 2f).roundToInt() * 2
    val width = min(wanted, screen.x)
    val left = (screen.x - width) / 2
    val top = (screen.y - height) / 2
    return RectF(left.toFloat(), top.toFloat(), (left + width).toFloat(), (top + height).toFloat())
}

/** Píxeles de la pantalla del sistema si es una portátil: los suyos, no los de una tele. */
internal fun lcdOf(system: String?): Pair<Int, Int>? = GEOMETRY[system]?.takeIf { it.aspect == null }?.let { it.width to it.lines }

/** Dónde cae la imagen del juego en la pantalla: es lo que tapa la capa del filtro. */
private fun coverArea(def: SystemDef, frame: Frame, screen: Point): Area {
    val whole = Area(0, 0, screen.x, screen.y)
    val geometry = GEOMETRY[def.id]
    return when {
        frame == Frame.Stretch || def.id in FILTER_ONLY -> whole
        geometry == null -> fitIn(whole, 4f / 3f)
        else -> (if (frame == Frame.Original) fit(geometry, screen) else viewport(geometry, screen))
            .let { Area(it.left.roundToInt(), it.top.roundToInt(), it.width().roundToInt(), it.height().roundToInt()) }
    }
}

/** Guarda en [target] la capa que RetroArch pone sobre el juego: el marco ([around]) y, encima, el filtro. */
private fun drawLayer(screen: Point, target: File, cover: Cover?, around: (Canvas) -> Unit) {
    val bitmap = Bitmap.createBitmap(screen.x, screen.y, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    around(canvas)
    cover?.draw(canvas)
    target.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    bitmap.recycle()
}

/**
 * Marco a pantalla completa con un hueco transparente del tamaño exacto de la imagen.
 * Con [oled] es negro puro, sin rótulo y con una línea muy tenue: en esas pantallas el negro
 * apaga los píxeles y un marco fijo con color acabaría marcándose.
 */
private fun drawBezel(canvas: Canvas, def: SystemDef, filter: Filter, screen: Point, view: RectF, oled: Boolean) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val accent = def.color.toInt()
    fun blend(a: Int, b: Int, t: Float): Int {
        fun ch(shift: Int) = (((a shr shift and 0xFF) * (1 - t) + (b shr shift and 0xFF) * t).roundToInt() and 0xFF) shl shift
        return (0xFF shl 24) or ch(16) or ch(8) or ch(0)
    }
    val dark = if (oled) 0xFF000000.toInt() else 0xFF0B0C10.toInt()
    if (!oled) paint.shader = LinearGradient(
        0f, 0f, 0f, screen.y.toFloat(),
        blend(dark, accent, if (filter == Filter.Lcd) 0.30f else 0.12f), dark, Shader.TileMode.CLAMP,
    )
    paint.color = dark
    canvas.drawRect(0f, 0f, screen.x.toFloat(), screen.y.toFloat(), paint)
    paint.shader = null

    val radius = if (filter == Filter.Crt) 14f else 4f
    // Bisel: un borde oscuro y una línea del color del sistema alrededor del hueco.
    val bevel = RectF(view).apply { inset(-10f, -10f) }
    paint.color = if (oled) dark else 0xFF050608.toInt()
    canvas.drawRoundRect(bevel, radius + 10f, radius + 10f, paint)
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 2f
    paint.color = blend(dark, accent, if (oled) 0.16f else 0.65f)
    canvas.drawRoundRect(bevel, radius + 10f, radius + 10f, paint)
    paint.style = Paint.Style.FILL

    val room = screen.y - bevel.bottom
    if (room >= 44f && !oled) {
        paint.color = blend(dark, 0xFFFFFFFF.toInt(), 0.42f)
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        paint.textSize = 20f
        paint.letterSpacing = 0.35f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(def.name.uppercase(), screen.x / 2f, bevel.bottom + room / 2f + 7f, paint)
    }

    paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    canvas.drawRoundRect(view, radius, radius, paint)
}

private const val GLSL_HEAD = """
#if defined(VERTEX)
attribute vec4 VertexCoord;
attribute vec4 TexCoord;
varying vec2 uv;
uniform mat4 MVPMatrix;
void main() {
    gl_Position = MVPMatrix * VertexCoord;
    uv = TexCoord.xy;
}
#elif defined(FRAGMENT)
#ifdef GL_ES
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
#endif
uniform sampler2D Texture;
uniform vec2 TextureSize;
uniform vec2 InputSize;
uniform vec2 OutputSize;
varying vec2 uv;
#define TEX_SIZE TextureSize
#define IN_SIZE InputSize
#define OUT_SIZE OutputSize
#define SAMPLE(c) texture2D(Texture, c)
#define OUT_COLOR gl_FragColor
"""

private const val SLANG_HEAD = """#version 450
layout(push_constant) uniform Push {
    vec4 SourceSize;
    vec4 OriginalSize;
    vec4 OutputSize;
    uint FrameCount;
} params;
layout(std140, set = 0, binding = 0) uniform UBO { mat4 MVP; } global;

#pragma stage vertex
layout(location = 0) in vec4 Position;
layout(location = 1) in vec2 TexCoord;
layout(location = 0) out vec2 uv;
void main() {
    gl_Position = global.MVP * Position;
    uv = TexCoord;
}

#pragma stage fragment
layout(location = 0) in vec2 uv;
layout(location = 0) out vec4 FragColor;
layout(set = 0, binding = 2) uniform sampler2D Source;
#define TEX_SIZE params.SourceSize.xy
#define IN_SIZE params.SourceSize.xy
#define OUT_SIZE params.OutputSize.xy
#define SAMPLE(c) texture(Source, c)
#define OUT_COLOR FragColor
"""

/**
 * Encaja la imagen en la parte central FRAC de la pantalla y deja el resto en negro. Se mide con
 * la coordenada de textura, no con la del píxel, para no depender de hacia dónde crece el eje Y.
 */
private const val FRAME = """
    vec2 rel = (uv * TEX_SIZE / IN_SIZE - 0.5) / FRAC + 0.5;
    if (rel.x < 0.0 || rel.x > 1.0 || rel.y < 0.0 || rel.y > 1.0) { OUT_COLOR = vec4(0.0, 0.0, 0.0, 1.0); return; }
    vec2 texel = rel * IN_SIZE;
    vec2 size = OUT_SIZE * FRAC;"""

/** Sin filtro: solo encaja la imagen. */
private const val NONE_BODY = """
void main() {$FRAME
    OUT_COLOR = vec4(SAMPLE(texel / TEX_SIZE).rgb, 1.0);
}
"""

/**
 * Líneas de barrido y máscara suave en una sola pasada y una sola lectura de textura. Cada píxel
 * lleva la media del haz en lo que ocupa, no su valor en el centro: así las líneas salen parejas
 * aunque no quepan en un número entero de píxeles (640 de alto para 224 líneas, por ejemplo).
 */
private const val CRT_BODY = """
float beamSum(float y) {
    float t = fract(y) - 0.5;
    return floor(y) / 3.0 + 4.0 / 3.0 * t * t * t;
}
void main() {$FRAME
    vec2 scale = max(size / IN_SIZE, vec2(1.0));
    // Bilineal nítido: solo mezcla en el borde entre dos píxeles.
    vec2 f = fract(texel) - 0.5;
    vec2 region = 0.5 - 0.5 / scale;
    vec2 point = floor(texel) + 0.5 + (f - clamp(f, -region, region)) * scale;
    vec3 color = SAMPLE(point / TEX_SIZE).rgb;
    float lum = dot(color, vec3(0.299, 0.587, 0.114));
    // Con dos píxeles por línea el haz se corre un cuarto: centrado, los dos brillarían igual y no habría líneas.
    float y = fract(texel.y) + (scale.y < 2.5 ? 0.25 : 0.0);
    float gap = (beamSum(y + 0.5 / scale.y) - beamSum(y - 0.5 / scale.y)) * scale.y;
    float beam = 1.0 - 0.62 * gap * (1.0 - 0.4 * lum);
    float m = mod(gl_FragCoord.x, 3.0);
    vec3 mask = vec3(0.93);
    if (m < 1.0) mask.r = 1.07; else if (m < 2.0) mask.g = 1.07; else mask.b = 1.07;
    OUT_COLOR = vec4(color * beam * mask * 1.22, 1.0);
}
"""

/** Rejilla de píxeles de pantalla LCD: una línea oscura de un píxel entre celdas. */
private const val LCD_BODY = """
void main() {$FRAME
    vec2 cell = fract(texel);
    vec2 edge = IN_SIZE / size;
    vec3 color = SAMPLE((floor(texel) + 0.5) / TEX_SIZE).rgb;
    float grid = step(edge.x, cell.x) * step(edge.y, cell.y);
    OUT_COLOR = vec4(color * mix(0.70, 1.0, grid) * 1.10, 1.0);
}
"""

/** Bilineal nítido: solo mezcla en el borde entre dos píxeles. */
private const val SHARP_BODY = """
void main() {$FRAME
    vec2 scale = max(size / IN_SIZE, vec2(1.0));
    vec2 f = fract(texel) - 0.5;
    vec2 region = 0.5 - 0.5 / scale;
    vec2 point = floor(texel) + 0.5 + (f - clamp(f, -region, region)) * scale;
    OUT_COLOR = vec4(SAMPLE(point / TEX_SIZE).rgb, 1.0);
}
"""

/** Las líneas de un tubo: las del juego o, si trae más de 300 (los de alta resolución), las de una consola de entonces. */
private const val TUBE_GRID = """
    float div = IN_SIZE.y > 300.0 ? max(2.0, floor(IN_SIZE.y / 240.0 + 0.5)) : 1.0;
    vec2 grid = vec2(IN_SIZE.x, IN_SIZE.y / div);
    vec2 coords = rel * 1.0001;"""

/** Lee la textura en un punto de la imagen, de 0 a 1. */
private const val PICK = """
#define PICK(c) SAMPLE((c) * IN_SIZE / TEX_SIZE).rgb
"""

/** Tubo CRT para recreativas, donde no puede ser una capa ([covered]): el dibujo de [TubeCover] en una pasada. */
private const val TUBE_BODY = """
void main() {$FRAME
    vec3 color = SAMPLE(texel / TEX_SIZE).rgb;
    float gap = 0.5 + 0.5 * cos(6.2831853 * rel.y * 240.0);
    color *= 1.0 - (8.0 + 118.0 * gap) / 255.0;
    float m = mod(gl_FragCoord.x, 3.0);
    vec3 glow = m < 1.0 ? vec3(1.0, 0.0, 0.0) : (m < 2.0 ? vec3(0.0, 1.0, 0.0) : vec3(0.0, 0.0, 1.0));
    color = mix(color, glow, 0.11);
    vec2 side = abs(rel - 0.5) * 2.0;
    color *= 1.0 - 0.12 * smoothstep(0.7, 1.42, length(side));
    // Esquinas redondas, medidas en puntos de la pantalla.
    float r = 0.05 * size.y;
    vec2 corner = max(side * size * 0.5 - size * 0.5 + r, 0.0);
    color *= 1.0 - smoothstep(r - 1.5, r, length(corner));
    OUT_COLOR = vec4(color, 1.0);
}
"""

/** zfast-crt, de Greg Hogan (SoltanGris42), GPLv2 o posterior; el mismo que lleva el motor integrado (engine/). */
private const val ZFAST_BODY = PICK + """
void main() {$FRAME$TUBE_GRID
    vec2 p = coords * grid;
    vec2 i = floor(p) + 0.50;
    vec2 f = p - i;
    p = (i + 4.0 * f * f * f) / grid;
    p.x = mix(p.x, coords.x, 0.30);
    float Y = f.y * f.y;
    float YY = Y * Y;
    float mask = fract(gl_FragCoord.x * -0.3333) <= 0.33333 ? 0.75 : 1.0;
    vec3 color = PICK(p);
    float low = 1.25 - 6.0 * (Y - 2.05 * YY);
    float high = 1.0 - 8.0 * (YY - 2.8 * YY * Y);
    OUT_COLOR = vec4(color * mix(low * mask, high, dot(color, vec3(0.26664))), 1.0);
}
"""

/** crt-pi, de davej, GPLv2 o posterior; el mismo que lleva el motor integrado (engine/). */
private const val CRTPI_BODY = PICK + """
float weight(float d) { return max(1.0 - d * d * 6.0, 0.12); }
void main() {$FRAME$TUBE_GRID
    vec2 p = coords * grid;
    float row = floor(p.y) + 0.5;
    float dy = p.y - row;
    float width = 1.0 / (3.0 * max(size.y / grid.y, 1.0));
    float beam = (weight(dy) + weight(dy - width) + weight(dy + width)) * 0.3333333;
    float bend = dy * dy * dy * dy * 8.0 / grid.y * sign(dy);
    vec3 color = pow(PICK(vec2(coords.x, row / grid.y + bend)), vec3(2.4));
    color = pow(color * beam * 1.5, vec3(1.0 / 2.2));
    float m = fract(gl_FragCoord.x * 1.0001 * 0.3333333);
    vec3 mask = vec3(0.70);
    if (m < 0.3333333) mask.r = 1.0; else if (m < 0.6666666) mask.g = 1.0; else mask.b = 1.0;
    OUT_COLOR = vec4(color * mask, 1.0);
}
"""

/** crt-easymode, de EasyMode, GPL; el mismo que lleva el motor integrado (engine/). */
private const val EASYMODE_BODY = PICK + """
vec3 dilated(vec3 c) { return c * c; }
float bent(float x, float sharp) {
    float s = step(0.5, x);
    float curve = 0.5 - sqrt(max(0.25 - (x - s) * (x - s), 0.0)) * sign(0.5 - x);
    return mix(x, curve, sharp);
}
void main() {$FRAME$TUBE_GRID
    vec2 dx = vec2(1.0 / grid.x, 0.0);
    vec2 dy = vec2(0.0, 1.0 / grid.y);
    vec2 p = coords * grid - 0.5;
    vec2 at = (floor(p) + 0.5) / grid;
    vec2 d = fract(p);
    float cx = bent(d.x, 0.5);
    vec3 up = mix(dilated(PICK(at)), dilated(PICK(at + dx)), cx);
    vec3 down = mix(dilated(PICK(at + dy)), dilated(PICK(at + dx + dy)), cx);
    vec3 color = mix(up, down, bent(d.y, 1.0));
    float luma = dot(vec3(0.2126, 0.7152, 0.0722), color);
    float bright = clamp((max(color.r, max(color.g, color.b)) + luma) / 2.0, 0.35, 0.65);
    float beam = 1.0 - pow(cos(fract(coords.y * grid.y) * 6.2831853) * 0.5 + 0.5, 1.5);
    float m = mod(floor(gl_FragCoord.x), 3.0);
    vec3 mask = vec3(0.7);
    if (m < 0.5) mask.r = 1.0; else if (m < 1.5) mask.g = 1.0; else mask.b = 1.0;
    color = mix(color * beam, color, bright) * mask;
    OUT_COLOR = vec4(pow(color, vec3(1.0 / 1.8)) * 1.2, 1.0);
}
"""

/** El shader de cada filtro. Las líneas y la rejilla son siempre una capa; el tubo, casi siempre ([covered]). */
private fun bodyOf(filter: Filter): String = when (filter) {
    Filter.None, Filter.Smooth, Filter.Lines, Filter.Grid -> NONE_BODY
    Filter.Crt -> CRT_BODY
    Filter.Lcd -> LCD_BODY
    Filter.Sharp -> SHARP_BODY
    Filter.ZFast -> ZFAST_BODY
    Filter.CrtPi -> CRTPI_BODY
    Filter.Easymode -> EASYMODE_BODY
    Filter.Tube -> TUBE_BODY
}

/** El mismo filtro en los dos lenguajes de RetroArch; solo cambia la cabecera. */
private fun shaderSource(filter: Filter, language: String, part: PointF): String {
    val body = bodyOf(filter)
    val frac = "\n#define FRAC vec2(%.6f, %.6f)\n".format(java.util.Locale.US, part.x, part.y)
    return if (language == "glsl") "// K'Os: ${filter.name}$GLSL_HEAD$frac$body#endif\n" else "$SLANG_HEAD$frac$body"
}
