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
    /** Los colores los pone el usuario: ver [Paint]. */
    Custom(S.BACK_CUSTOM),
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
fun fixedAccent(accent: AccentPick, back: Backdrop, vivid: Boolean, paint: Paint = Paint.START): Long? = when {
    accent == AccentPick.Console || accent == AccentPick.Auto && back == Backdrop.Console -> null
    accent == AccentPick.Auto -> if (back == Backdrop.Custom) paint.accent else back.accent
    vivid && accent != AccentPick.Gray -> vivid(accent.color)
    else -> accent.color
}

/** El valor más alto con el que el blanco se lee encima de ese matiz y esa saturación. */
private fun brightest(h: Float, s: Float): Float {
    var low = 0f
    var high = 1f
    repeat(10) { val mid = (low + high) / 2; if (luma(argbOf(h, s, mid)) > MAX_LUMA) high = mid else low = mid }
    return low
}

/**
 * Un color del fondo personalizado: matiz (0-359), intensidad y brillo (0-100). El brillo 100 es el más claro
 * con el que el texto blanco se lee, así que ninguna combinación deja la pantalla ilegible.
 */
data class Tone(val hue: Int, val strength: Int, val light: Int) {
    val argb: Long get() = argbOf(hue.toFloat(), strength / 100f, brightest(hue.toFloat(), strength / 100f) * light / 100f)
}

/** Mezcla de [from] hacia [to]: 0 el primero, 1 el segundo. */
private fun mix(from: Long, to: Long, t: Float): Long = listOf(16, 8, 0).fold(0xFF000000L) { out, shift ->
    val a = from shr shift and 0xFF
    val b = to shr shift and 0xFF
    out or ((a + (b - a) * t + 0.5f).toLong().coerceIn(0, 255) shl shift)
}

/** [color] sobre el fondo claro [ink], con la fuerza [tint] o la que deje leer encima el texto apagado, que ahí es oscuro. */
fun softened(ink: Long, color: Long, tint: Float): Long {
    var t = tint
    while (t > 0f && luma(mix(ink, color, t)) < 0.6) t -= 0.01f
    return mix(ink, color, t.coerceAtLeast(0f))
}

enum class PaintMode(private val text: S) {
    Solid(S.PAINT_SOLID), Two(S.PAINT_TWO), Four(S.PAINT_FOUR);

    val label: String get() = text.s

    /** Esquinas que se eligen en este modo, por su lugar en [Paint.tones]. */
    val points: List<Int> get() = when (this) { Solid -> listOf(0); Two -> listOf(0, 2); Four -> listOf(0, 1, 2, 3) }
}

/**
 * Fondo personalizado. [tones]: arriba a la izquierda, arriba a la derecha, abajo a la izquierda y abajo a la
 * derecha. Con un color o con dos (arriba y abajo) los demás se guardan, por si se vuelve a las cuatro esquinas.
 */
data class Paint(val mode: PaintMode, val tones: List<Tone>) {
    /** Los colores de las cuatro esquinas, en el orden de [tones], según el modo. */
    val corners: List<Long> = when (mode) {
        PaintMode.Solid -> List(4) { tones[0] }
        PaintMode.Two -> listOf(tones[0], tones[0], tones[2], tones[2])
        PaintMode.Four -> tones
    }.map { it.argb }

    /** Acento que le va: el primer color que no sea gris ni casi negro, con todo su brillo. */
    val accent: Long = mode.points.map { tones[it] }.let { seen -> seen.firstOrNull { it.strength >= 20 && it.light >= 20 } ?: seen.firstOrNull { it.strength >= 20 } ?: seen[0] }.copy(light = 100).argb

    fun with(point: Int, tone: Tone) = copy(tones = tones.mapIndexed { i, old -> if (i == point) tone else old })

    fun save(): String = mode.name + tones.joinToString("") { "|${it.hue},${it.strength},${it.light}" }

    companion object {
        val START = Paint(PaintMode.Four, listOf(Tone(265, 75, 90), Tone(330, 80, 95), Tone(220, 85, 85), Tone(180, 85, 90)))

        /** Lo guardado con [save], o el de partida si falta o no se entiende. */
        fun read(text: String?): Paint {
            val parts = text?.split('|') ?: return START
            val mode = PaintMode.entries.firstOrNull { it.name == parts[0] } ?: return START
            val tones = parts.drop(1).map { part ->
                val n = part.split(',').map { it.toIntOrNull() ?: return START }
                if (n.size != 3) return START
                Tone(n[0].mod(360), n[1].coerceIn(0, 100), n[2].coerceIn(0, 100))
            }
            return if (tones.size == 4) Paint(mode, tones) else START
        }
    }
}
