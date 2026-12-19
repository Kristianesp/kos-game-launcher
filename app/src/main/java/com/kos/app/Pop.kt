package com.kos.app

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/*
 * Cuentas de color del tema Pop y de las baldosas de color, sobre colores 0xAARRGGBB: sin Compose,
 * para poder probarlas. Se hacen al pintar una vez; nada de esto corre en reposo.
 */

/** Tinta oscura para escribir sobre colores claros: la del tema claro. */
const val DARK_INK = 0xFF1A1C21L
private const val WHITE = 0xFFFFFFFFL

/** Por debajo de esta saturación un color se ve gris: no sirve para un fondo alegre. */
private const val GREY = 0.3f

/** Brillo máximo de un color Pop: con él, el blanco encima se lee con contraste de 4 a 1 o más. */
private const val MAX_LUMA = 0.2

/** Matiz (0-360), saturación y valor (0-1). */
private fun hsv(argb: Long): FloatArray {
    val r = (argb shr 16 and 0xFF) / 255f
    val g = (argb shr 8 and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val high = maxOf(r, g, b)
    val d = high - minOf(r, g, b)
    val h = when {
        d == 0f -> 0f
        high == r -> 60f * (((g - b) / d) % 6f)
        high == g -> 60f * ((b - r) / d + 2f)
        else -> 60f * ((r - g) / d + 4f)
    }
    return floatArrayOf((h % 360f + 360f) % 360f, if (high == 0f) 0f else d / high, high)
}

private fun argbOf(h: Float, s: Float, v: Float): Long {
    val c = v * s
    val x = c * (1 - abs((h / 60f) % 2f - 1))
    val m = v - c
    val (r, g, b) = when ((h / 60f).toInt() % 6) {
        0 -> Triple(c, x, 0f); 1 -> Triple(x, c, 0f); 2 -> Triple(0f, c, x)
        3 -> Triple(0f, x, c); 4 -> Triple(x, 0f, c); else -> Triple(c, 0f, x)
    }
    fun channel(f: Float) = ((f + m) * 255f + 0.5f).toInt().coerceIn(0, 255).toLong()
    return 0xFF000000L or (channel(r) shl 16) or (channel(g) shl 8) or channel(b)
}

/** Luminancia relativa (WCAG): 0 el negro, 1 el blanco. */
fun luma(argb: Long): Double {
    fun linear(c: Long) = (c / 255.0).let { if (it <= 0.03928) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
    return 0.2126 * linear(argb shr 16 and 0xFF) + 0.7152 * linear(argb shr 8 and 0xFF) + 0.0722 * linear(argb and 0xFF)
}

/** Contraste entre dos colores, de 1 a 21. */
fun contrast(a: Long, b: Long): Double = (max(luma(a), luma(b)) + 0.05) / (min(luma(a), luma(b)) + 0.05)

/** Sobre este color se lee mejor la tinta oscura que el blanco. */
fun darkInkOn(argb: Long): Boolean = contrast(argb, DARK_INK) > contrast(argb, WHITE)

/**
 * El acento tiñe fuerte los paneles Pop solo si es oscuro como los colores Pop (o un paso de la transición
 * entre dos): con uno claro el texto blanco no se leería. El margen sobre [MAX_LUMA] cubre esa transición.
 */
fun washesStrong(accent: Long): Boolean = luma(accent) <= 0.3

/** Oscurece lo justo para que el blanco se lea encima. */
private fun readable(h: Float, s: Float, from: Float): Long {
    var v = from
    var color = argbOf(h, s, v)
    while (luma(color) > MAX_LUMA && v > 0.3f) {
        v -= 0.02f
        color = argbOf(h, s, v)
    }
    return color
}

/**
 * Color vivo: el primero de [candidates] que no sea gris (algunas consolas son grises de verdad),
 * saturado y con el blanco legible encima. Si todos son grises, el primero, saturado igual.
 */
fun vivid(vararg candidates: Long): Long {
    val all = candidates.map { hsv(it) }
    val (h, s, v) = all.firstOrNull { it[1] >= GREY && it[2] >= 0.25f } ?: all.first()
    return readable(h, max(s, 0.6f), v.coerceIn(0.5f, 0.9f))
}

private fun hueGap(a: Long, b: Long): Float = abs(hsv(a)[0] - hsv(b)[0]).let { min(it, 360f - it) }

/**
 * Las dos puntas del fondo Pop: el tono [primary] de la consola arriba y su acento [secondary] abajo,
 * vivos los dos; [system] es su color, el recambio de los grises. Si salen del mismo tono, la de abajo
 * gira el matiz para que el degradado se vea.
 */
fun popPair(primary: Long, secondary: Long, system: Long): Pair<Long, Long> {
    val top = vivid(primary, system, secondary)
    val bottom = vivid(secondary, system, primary).let { if (hueGap(top, it) >= 30f) it else hsv(top).let { t -> readable((t[0] + 40f) % 360f, t[1], t[2]) } }
    return top to bottom
}

/**
 * Fondo a elegir: los colores de cada consola o una pareja fija, [top] arriba y [bottom] abajo, con el acento
 * [accent] que le va. Todos dejan leer el blanco encima. Se guarda por su nombre.
 */
enum class Backdrop(private val text: S, val top: Long = 0, val bottom: Long = 0, val accent: Long = 0) {
    Console(S.PER_CONSOLE),
    Sunset(S.BACK_SUNSET, 0xFFC2410C, 0xFF9D174D, 0xFFE0562B),
    Lava(S.BACK_LAVA, 0xFFB91C1C, 0xFFB45309, 0xFFD63A2E),
    Honey(S.BACK_HONEY, 0xFFA16207, 0xFF9A3412, 0xFFC07F16),
    Lime(S.BACK_LIME, 0xFF4D7C0F, 0xFF0F766E, 0xFF6A9A22),
    Forest(S.BACK_FOREST, 0xFF15803D, 0xFF134E4A, 0xFF2A9450),
    Aurora(S.BACK_AURORA, 0xFF0F766E, 0xFF6D28D9, 0xFF1A9488),
    Ocean(S.BACK_OCEAN, 0xFF0E7490, 0xFF1E40AF, 0xFF1E8FB8),
    Midnight(S.BACK_MIDNIGHT, 0xFF1E3A8A, 0xFF0F172A, 0xFF3F6BD0),
    Galaxy(S.BACK_GALAXY, 0xFF5B21B6, 0xFF312E81, 0xFF7C4DDB),
    Neon(S.BACK_NEON, 0xFF7E22CE, 0xFF0369A1, 0xFFA045E0),
    Bubblegum(S.BACK_BUBBLEGUM, 0xFFBE185D, 0xFF7C3AED, 0xFFD6387E),
    Graphite(S.BACK_GRAPHITE, 0xFF4B5563, 0xFF1F2937, 0xFF7A8799);

    val label: String get() = text.s
}

/** Color de lo elegido, los interruptores y el aura. [Auto]: el del fondo, o el de cada consola si el fondo es suyo. */
enum class AccentPick(private val text: S, val color: Long = 0) {
    Auto(S.AUTOMATIC), Console(S.PER_CONSOLE),
    Red(S.COLOR_RED, 0xFFE0403A), Orange(S.COLOR_ORANGE, 0xFFE07A1E), Yellow(S.COLOR_YELLOW, 0xFFD9A91A), Green(S.COLOR_GREEN, 0xFF34A853),
    Turquoise(S.COLOR_TURQUOISE, 0xFF1FA79A), Blue(S.COLOR_BLUE, 0xFF2F7BEA), Purple(S.COLOR_PURPLE, 0xFF9450E0), Pink(S.COLOR_PINK, 0xFFE0488C),
    Gray(S.COLOR_GRAY, 0xFF858C99);

    val label: String get() = text.s
}

/** El acento fijo que sale de las dos elecciones, o null si lo pone cada consola. En Pop, oscurecido si el blanco no se leería encima. */
fun fixedAccent(accent: AccentPick, back: Backdrop, vivid: Boolean): Long? = when {
    accent == AccentPick.Console || accent == AccentPick.Auto && back == Backdrop.Console -> null
    accent == AccentPick.Auto -> back.accent
    vivid && accent != AccentPick.Gray -> vivid(accent.color)
    else -> accent.color
}
