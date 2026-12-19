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
