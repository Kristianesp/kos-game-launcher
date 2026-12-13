package com.kos.app

import android.content.Context
import android.view.KeyEvent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Point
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

/** Filtro de imagen que K'Os configura en RetroArch. */
enum class Filter(val shader: String?) {
    None(null), Crt("crt"), Lcd("lcd");

    val label: String get() = if (this == None) S.FILTER_NONE.s else name.uppercase()
}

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
private val FILTER_ONLY = setOf("arcade", "cps")

private const val MARK = "# kos"

/** Índices de «Relación de aspecto» en RetroArch. */
private const val ASPECT_CUSTOM = 23
private const val ASPECT_FULL = 24
private val RETROARCH get() = File(Environment.getExternalStorageDirectory(), "RetroArch")
private val ASSETS get() = File(RETROARCH, "kos")

/** Carpeta de configuración de RetroArch para el núcleo activo; null si el sistema usa otro emulador. */
private fun folderOf(def: SystemDef): String? = (def.active as? Launch.RetroArch)?.let { CORE_NAMES[it.core] }

/** Filtros que se pueden elegir para el sistema. Los de 3D quedan fuera: les cuesta rendimiento. */
fun filtersFor(def: SystemDef): List<Filter> =
    if (folderOf(def) != null && (def.id in GEOMETRY || def.id in FILTER_ONLY)) Filter.entries else listOf(Filter.None)

fun framesFor(def: SystemDef): List<Frame> = when {
    folderOf(def) == null -> listOf(Frame.Original)
    def.id in GEOMETRY -> Frame.entries
    def.id in FILTER_ONLY -> listOf(Frame.Original, Frame.Integer, Frame.Stretch)
    else -> listOf(Frame.Original, Frame.Stretch)
}

private fun ours(file: File) = !file.exists() || file.useLines { it.firstOrNull() == MARK }

/**
 * Escribe en RetroArch la configuración de imagen para la carpeta de juegos [folder]. Usa los
 * archivos «por carpeta de contenido», que mandan sobre los del núcleo sin modificarlos.
 * Devuelve un aviso si no ha podido aplicarla.
 */
/**
 * Atajos que RetroArch atiende por sí mismo con el mando de Android (los números son códigos de
 * tecla): SELECT + R1 guarda el estado, SELECT + L1 lo carga y SELECT + X abre el menú rápido de
 * RetroArch. SELECT + START abre el menú de K'Os; si ese menú no está activado ([nativeExit]),
 * RetroArch se cierra él mismo con esa combinación. El guardado de la partida se vuelca cada pocos
 * segundos para que cerrar desde el menú no pierda nada.
 */
private fun hotkeys(nativeExit: Boolean): List<String> = listOf(
    "input_enable_hotkey_btn = \"${KeyEvent.KEYCODE_BUTTON_SELECT}\"",
    "input_save_state_btn = \"${KeyEvent.KEYCODE_BUTTON_R1}\"",
    "input_load_state_btn = \"${KeyEvent.KEYCODE_BUTTON_L1}\"",
    "input_menu_toggle_btn = \"${KeyEvent.KEYCODE_BUTTON_X}\"",
    "autosave_interval = \"3\"",
) + if (nativeExit) listOf("input_exit_emulator_btn = \"${KeyEvent.KEYCODE_BUTTON_START}\"", "quit_press_twice = \"false\"") else emptyList()

fun applyLook(context: Context, def: SystemDef, filter: Filter, frame: Frame, folder: String, oled: Boolean = false, nativeExit: Boolean = false): String? {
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
        val lines = mutableListOf(MARK, "input_overlay_enable = \"${frame == Frame.Bezel}\"")
        lines += hotkeys(nativeExit)
        if (filter != Filter.None) {
            lines += "video_shader_enable = \"true\""
            lines += "video_smooth = \"false\""
        }
        val geometry = GEOMETRY[def.id]
        when {
            frame == Frame.Original -> Unit
            frame == Frame.Stretch -> {
                lines += "video_scale_integer = \"false\""
                lines += "aspect_ratio_index = \"$ASPECT_FULL\""
            }
            geometry == null -> lines += "video_scale_integer = \"true\""
            else -> {
                val screen = screenSize(context)
                val view = viewport(geometry, screen)
                lines += "video_scale_integer = \"false\""
                lines += "aspect_ratio_index = \"$ASPECT_CUSTOM\""
                // RetroArch suma este desplazamiento a la posición ya centrada.
                lines += "video_viewport_bias_x = \"0.500000\""
                lines += "video_viewport_bias_y = \"0.500000\""
                lines += "custom_viewport_x = \"0\""
                lines += "custom_viewport_y = \"0\""
                lines += "custom_viewport_width = \"${view.width().toInt()}\""
                lines += "custom_viewport_height = \"${view.height().toInt()}\""
                if (frame == Frame.Bezel) {
                    val name = "${def.id}-${filter.shader ?: "plain"}" + if (oled) "-oled" else ""
                    val image = File(ASSETS, "$name.png")
                    drawBezel(def, filter, screen, view, image, oled)
                    val overlay = File(ASSETS, "$name.cfg")
                    overlay.writeText("overlays = 1\noverlay0_overlay = \"${image.name}\"\noverlay0_full_screen = true\noverlay0_descs = 0\n")
                    lines += "input_overlay = \"${overlay.path}\""
                    lines += "input_overlay_opacity = \"1.000000\""
                    lines += "input_overlay_hide_when_gamepad_connected = \"false\""
                    lines += "input_overlay_auto_scale = \"false\""
                    lines += "input_overlay_auto_rotate = \"false\""
                    lines += "input_overlay_scale_landscape = \"1.000000\""
                    lines += "input_overlay_aspect_adjust_landscape = \"0.000000\""
                    lines += "input_overlay_x_offset_landscape = \"0.000000\""
                    lines += "input_overlay_y_offset_landscape = \"0.000000\""
                }
            }
        }
        override.writeText(lines.joinToString("\n", postfix = "\n"))

        val shader = filter.shader
        for ((language, preset) in presets) {
            if (shader == null) {
                preset.delete()
                continue
            }
            val source = File(ASSETS, "$shader.$language")
            source.writeText(shaderSource(filter, language))
            preset.writeText(
                "$MARK\nshaders = \"1\"\nshader0 = \"${source.path}\"\n" +
                    "filter_linear0 = \"${filter == Filter.Crt}\"\nscale_type0 = \"viewport\"\n",
            )
        }
        null
    }.getOrElse { "No he podido escribir la configuración de imagen en RetroArch" }
}

private fun screenSize(context: Context): Point {
    val size = Point()
    @Suppress("DEPRECATION")
    context.getSystemService(WindowManager::class.java).defaultDisplay.getRealSize(size)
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

/**
 * Marco a pantalla completa con un hueco transparente del tamaño exacto de la imagen.
 * Con [oled] es negro puro, sin rótulo y con una línea muy tenue: en esas pantallas el negro
 * apaga los píxeles y un marco fijo con color acabaría marcándose.
 */
private fun drawBezel(def: SystemDef, filter: Filter, screen: Point, view: RectF, target: File, oled: Boolean) {
    val bitmap = Bitmap.createBitmap(screen.x, screen.y, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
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
    target.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    bitmap.recycle()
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

/** Líneas de barrido y máscara suave en una sola pasada y una sola lectura de textura. */
private const val CRT_BODY = """
void main() {
    vec2 texel = uv * TEX_SIZE;
    float scale = OUT_SIZE.x / IN_SIZE.x;
    // Bilineal nítido en horizontal: solo mezcla en el borde entre dos píxeles.
    float fx = fract(texel.x) - 0.5;
    float region = 0.5 - 0.5 / scale;
    float x = floor(texel.x) + 0.5 + (fx - clamp(fx, -region, region)) * scale;
    float line = fract(texel.y);
    vec3 color = SAMPLE(vec2(x, floor(texel.y) + 0.5) / TEX_SIZE).rgb;
    float lum = dot(color, vec3(0.299, 0.587, 0.114));
    float d = abs(line - 0.5) * 2.0;
    float beam = 1.0 - 0.62 * d * d * (1.0 - 0.4 * lum);
    float m = mod(gl_FragCoord.x, 3.0);
    vec3 mask = vec3(0.93);
    if (m < 1.0) mask.r = 1.07; else if (m < 2.0) mask.g = 1.07; else mask.b = 1.07;
    OUT_COLOR = vec4(color * beam * mask * 1.22, 1.0);
}
"""

/** Rejilla de píxeles de pantalla LCD: una línea oscura de un píxel entre celdas. */
private const val LCD_BODY = """
void main() {
    vec2 texel = uv * TEX_SIZE;
    vec2 cell = fract(texel);
    vec2 edge = IN_SIZE / OUT_SIZE;
    vec3 color = SAMPLE((floor(texel) + 0.5) / TEX_SIZE).rgb;
    float grid = step(edge.x, cell.x) * step(edge.y, cell.y);
    OUT_COLOR = vec4(color * mix(0.70, 1.0, grid) * 1.10, 1.0);
}
"""

/** El mismo filtro en los dos lenguajes de RetroArch; solo cambia la cabecera. */
private fun shaderSource(filter: Filter, language: String): String {
    val body = if (filter == Filter.Crt) CRT_BODY else LCD_BODY
    return if (language == "glsl") "// K'Os: ${filter.name}$GLSL_HEAD$body#endif\n" else "$SLANG_HEAD$body"
}
