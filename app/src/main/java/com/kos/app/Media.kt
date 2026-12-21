package com.kos.app

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlin.math.hypot
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.produceState
import kotlin.math.roundToInt
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.geometry.center
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.min
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage

/**
 * Soporte físico de cada sistema dibujado por código: el mismo cartucho o disco para todos sus
 * juegos, con la carátula de cada uno en la etiqueta. Son formas propias inspiradas en los
 * originales, sin logotipos ni textos de marca.
 */
private class Cartridge(
    /** Ancho / alto del cuerpo. */
    val aspect: Float,
    val color: Color,
    /** Etiqueta, en fracciones del cuerpo; [radius] en fracción de su ancho. */
    val label: Rect,
    val radius: Float,
    val outline: (Rect) -> Path,
    /** Relieves del plástico; recibe el cuerpo y el color del sistema. */
    val details: DrawScope.(Rect, Color) -> Unit,
    /** Hueco donde va escrito el título del juego (la marquesina de la recreativa). */
    val title: Rect? = null,
    /**
     * Dónde va la pegatina real cuando en el original no está en [label] (la franja roja entera de
     * Master System): con la etiqueta real bajada y nada elegido a mano, va ahí, tapando la franja
     * dibujada, y el hueco grande queda apagado.
     */
    val realOnTitle: Rect? = null,
    /** La carátula llena la etiqueta, aunque se recorte. */
    val crop: Boolean = false,
    /** Hueco donde va grabado en el plástico el nombre de la consola. */
    val mark: Rect? = null,
    /** Grosor del original, en fracción de su lado más largo. */
    val deep: Float = 0.13f,
    /** Parte del frente que sobresale hacia delante, a cada altura (de 0, su base, a 1), y cuánto, en fracción del grosor. */
    val raised: ((Rect, Float) -> Path)? = null,
    val rise: Float = 0.3f,
    /** Relieves del dorso, si no es el genérico. */
    val back: (DrawScope.(Rect) -> Unit)? = null,
    /**
     * Cantos del frente redondeados: radio de cada lado (izquierda, arriba, derecha, abajo), en
     * fracción del lado más largo. El dorso queda plano, con la arista viva.
     */
    val bevel: Rect? = null,
    /** Acabado del plástico de la carcasa. */
    val finish: Finish = Finish.Plain,
    /** Esquina de abajo a la izquierda de la etiqueta cortada en chaflán: tamaño, en fracción del ancho del cuerpo. */
    val cut: Float = 0f,
    /** La cara de lo que sobresale lleva los relieves del frente (las estrías de la cabeza), no plástico liso. */
    val liftDetails: Boolean = false,
    /** Calcado de la foto real: su luz va en [details], sin el volumen, el marco de etiqueta ni el brillo de los demás. */
    val exact: Boolean = false,
    /** [details] pinta con el color del sistema que recibe: sin esto lo ignora y la carcasa es la misma con cualquier acento. */
    val tinted: Boolean = false,
) {
    /** El mismo cartucho con la carcasa de otro color. */
    fun dyed(color: Color, finish: Finish) = Cartridge(aspect, color, label, radius, outline, details, title, realOnTitle, crop, mark, deep, raised, rise, back, bevel, finish, cut, liftDetails, exact, tinted)

    /** Radio mayor de los cantos redondeados. */
    val round: Float get() = bevel?.let { maxOf(it.left, it.top, it.right, it.bottom) } ?: 0f

    /** El cuerpo a una profundidad [t] bajo el frente (fracción del lado más largo): se encoge según la curva del canto. */
    fun inset(b: Rect, t: Float): Rect {
        val v = bevel ?: return b
        val long = maxOf(b.width, b.height)
        fun side(r: Float) = if (r <= 0f || t >= r) 0f else (r - kotlin.math.sqrt(2f * r * t - t * t)) * long
        return Rect(b.left + side(v.left), b.top + side(v.top), b.right - side(v.right), b.bottom - side(v.bottom))
    }
}

/** Acabado del plástico: liso, con purpurina, translúcido o las dos cosas. */
internal enum class Finish(val glitter: Boolean, val clear: Boolean, private val text: S) {
    Plain(false, false, S.FINISH_PLAIN), Glitter(true, false, S.FINISH_GLITTER), Clear(false, true, S.FINISH_CLEAR), ClearGlitter(true, true, S.FINISH_CLEAR_GLITTER);

    val label: String get() = text.s
}

/** Puntos de la purpurina: de cada cuatro números, los dos primeros son su posición en el cuerpo. Siempre los mismos. */
private val SPECKS: FloatArray = java.util.Random(7).let { dice -> FloatArray(3200 * 4) { dice.nextFloat() } }

/**
 * Lo que el acabado añade al plástico liso de [path]. Translúcido: el grosor de la pared junto al
 * borde y más brillo; sin sombras de lo de dentro, que sobre el rótulo y la etiqueta parecían manchas. Con purpurina: motas claras y oscuras repartidas por la carcasa.
 */
private fun DrawScope.finish(cart: Cartridge, path: Path, b: Rect) {
    val finish = cart.finish
    if (finish == Finish.Plain) return
    clipPath(path) {
        if (finish.clear) {
            // La pared se ve de canto junto al borde: más clara y, por dentro, una línea de sombra.
            drawPath(path, Color.White.copy(alpha = 0.30f), style = Stroke(b.width * 0.030f))
            drawPath(path, lerp(cart.color, Color.Black, 0.5f).copy(alpha = 0.55f), style = Stroke(b.width * 0.008f))
            drawRect(
                Brush.linearGradient(
                    0f to Color.White.copy(alpha = 0.22f), 0.35f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.12f),
                    start = b.topLeft, end = b.bottomRight,
                ),
                b.topLeft, b.size,
            )
        }
        if (finish.glitter) {
            // Cuatro tandas de puntos (dos claras y dos oscuras), cada una en una sola orden de dibujo.
            val unit = minOf(b.width, b.height)
            for (kind in 0 until 4) {
                val dots = ArrayList<Offset>(SPECKS.size / 16)
                for (n in kind until SPECKS.size / 4 step 4) dots += Offset(b.left + b.width * SPECKS[n * 4], b.top + b.height * SPECKS[n * 4 + 1])
                drawPoints(
                    dots, PointMode.Points,
                    when (kind) { 0 -> Color.White.copy(alpha = 0.42f); 1 -> Color.White.copy(alpha = 0.22f); 2 -> Color.Black.copy(alpha = 0.22f); else -> Color.Black.copy(alpha = 0.12f) },
                    strokeWidth = unit * (if (kind % 2 == 0) 0.0048f else 0.0068f), cap = StrokeCap.Round,
                )
            }
        }
    }
}

/** Franja de arriba del cartucho de Game Boy Advance, con las orejas; el lomo se comba un poco en el centro. */
private fun gbaEars(b: Rect) = Path().apply {
    fun x(f: Float) = b.left + b.width * f
    fun y(f: Float) = b.top + b.height * f
    val r = b.width * 0.024f
    moveTo(x(0f), y(0.03f) + r)
    quadraticTo(x(0f), y(0.03f), x(0f) + r, y(0.03f))
    lineTo(x(0.09f), y(0.03f))
    cubicTo(x(0.22f), y(0.03f), x(0.30f), y(0f), x(0.5f), y(0f))
    cubicTo(x(0.70f), y(0f), x(0.78f), y(0.03f), x(0.91f), y(0.03f))
    lineTo(x(1f) - r, y(0.03f))
    quadraticTo(x(1f), y(0.03f), x(1f), y(0.03f) + r)
    lineTo(x(1f), y(0.165f)); lineTo(x(0.985f), y(0.19f))
    lineTo(x(0.015f), y(0.19f)); lineTo(x(0f), y(0.165f)); close()
}

/**
 * El arco del lomo, lo único que sobresale del frente: una media luna pegada al borde de arriba,
 * en punta en cada oreja y gruesa en el centro. Es un lomo redondeado, así que a más [level] la
 * rebanada se encoge por dentro y un poco por fuera.
 */
/** Cabeza de la Neo Geo Pocket, que abulta sobre la tarjeta: arriba se redondea según sobresale. */
private fun ngpHead(b: Rect, level: Float): Path {
    val drop = 0.02f * level * level
    return rounded(b.part(0.004f * level, drop, 1f - 0.004f * level, 0.158f), b.width * 0.045f, b.width * 0.045f, 0f, 0f)
}

private fun gbaArch(b: Rect, level: Float): Path {
    fun x(f: Float) = b.left + b.width * f
    fun y(f: Float) = b.top + b.height * f
    val from = 0.045f + 0.075f * level
    val ends = 0.036f + 0.004f * level
    val middle = 0.096f - 0.042f * level
    val under = Path().apply {
        moveTo(x(from), y(-0.05f)); lineTo(x(1f - from), y(-0.05f)); lineTo(x(1f - from), y(ends))
        cubicTo(x(0.80f), y(middle), x(0.66f), y(middle), x(0.5f), y(middle))
        cubicTo(x(0.34f), y(middle), x(0.20f), y(middle), x(from), y(ends))
        close()
    }
    val edge = gbaEars(b).apply { translate(Offset(0f, b.height * 0.014f * level)) }
    return Path.combine(PathOperation.Intersect, edge, under)
}

/**
 * Silueta del cartucho de Nintendo 64: costados rectos, lomo de arriba en arco suave (los costados
 * quedan un 6,5 % más bajos que el centro) con las esquinas redondas, y abajo recto.
 */
/** Tarjeta de DS vista de frente: cantos rectos y la esquina de abajo a la izquierda redonda. */
private fun ndsOutline(b: Rect) = Path().apply {
    fun x(f: Float) = b.left + b.width * f
    fun y(f: Float) = b.top + b.height * f
    val r = b.width * 0.018f
    val round = b.width * 0.065f
    moveTo(x(0f) + r, y(0f))
    lineTo(x(1f) - r, y(0f))
    quadraticTo(x(1f), y(0f), x(1f), y(0f) + r)
    lineTo(x(1f), y(1f) - r * 0.5f)
    quadraticTo(x(1f), y(1f), x(1f) - r * 0.5f, y(1f))
    lineTo(x(0f) + round, y(1f))
    quadraticTo(x(0f), y(1f), x(0f), y(1f) - round)
    lineTo(x(0f), y(0f) + r)
    quadraticTo(x(0f), y(0f), x(0f) + r, y(0f))
    close()
}

private fun n64Outline(b: Rect) = Path().apply {
    fun x(f: Float) = b.left + b.width * f
    fun y(f: Float) = b.top + b.height * f
    val r = b.width * 0.035f
    val low = b.width * 0.012f
    moveTo(x(0f) + low, y(1f))
    quadraticTo(x(0f), y(1f), x(0f), y(1f) - low)
    lineTo(x(0f), y(0.065f) + r)
    quadraticTo(x(0f), y(0.065f), x(0f) + r, y(0.058f))
    cubicTo(x(0.30f), y(-0.012f), x(0.70f), y(-0.012f), x(1f) - r, y(0.058f))
    quadraticTo(x(1f), y(0.065f), x(1f), y(0.065f) + r)
    lineTo(x(1f), y(1f) - low)
    quadraticTo(x(1f), y(1f), x(1f) - low, y(1f))
    close()
}

/**
 * Silueta del cartucho de NES: de y 0,81 hacia abajo, la parte que entra en la consola, algo más
 * estrecha; arriba, dos muescas pequeñas en el canto.
 */
private fun nesOutline(b: Rect): Path {
    val r = b.width * 0.012f
    val body = plus(rounded(b.part(0f, 0f, 1f, 0.815f), r, r, 0f), rounded(b.part(0.062f, 0.80f, 0.938f, 1f), 0f, 0f, r))
    val notch = b.height * 0.006f
    val cuts = Path().apply {
        addRect(Rect(b.left + b.width * 0.10f, b.top - 1f, b.left + b.width * 0.15f, b.top + notch))
        addRect(Rect(b.left + b.width * 0.885f, b.top - 1f, b.left + b.width * 0.92f, b.top + notch))
    }
    return minus(body, cuts)
}

/** Disco: radio del agujero central y de la zona sin imprimir, en fracción del radio. */
private class Disc(val hole: Float, val hub: Float, val shell: Boolean = false)

private fun Rect.part(l: Float, t: Float, r: Float, b: Float) = Rect(left + width * l, top + height * t, left + width * r, top + height * b)
private fun Rect.part(f: Rect) = part(f.left, f.top, f.right, f.bottom)

private fun rounded(r: Rect, tl: Float, tr: Float = tl, br: Float = tl, bl: Float = br) = Path().apply {
    addRoundRect(RoundRect(r, CornerRadius(tl), CornerRadius(tr), CornerRadius(br), CornerRadius(bl)))
}

private fun minus(base: Path, cut: Path) = Path.combine(PathOperation.Difference, base, cut)

private val Shade = Color.Black.copy(alpha = 0.34f)
private val Shine: Color get() = Color.White.copy(alpha = (0.13f * gloss.get()).coerceAtMost(0.5f))

/**
 * Cuánto se avivan las luces (cantos, ranuras, relieves) en la carcasa que se está pintando: en plástico
 * oscuro las sombras no se ven y, sin más luz, un cartucho negro quedaba como una mancha. Va por hilo
 * porque las carcasas también se pintan fuera del hilo de la interfaz.
 */
private val gloss: ThreadLocal<Float> = ThreadLocal.withInitial { 1f }

/** Pinta [draw] con las luces que pide el plástico [color]. */
private inline fun <T> glossed(color: Color, draw: () -> T): T {
    val l = color.luminance()
    gloss.set(if (l < 0.04f) 2.6f else if (l < 0.10f) 1.8f else 1f)
    try { return draw() } finally { gloss.set(1f) }
}

/** Cuerpo de plástico: sombra, volumen de arriba abajo y aristas. */
private fun DrawScope.plastic(path: Path, color: Color, b: Rect) {
    drawIntoCanvas { canvas ->
        val paint = Paint().apply { this.color = color }
        paint.asFrameworkPaint().setShadowLayer(b.height * 0.045f, 0f, b.height * 0.03f, Color.Black.copy(alpha = 0.62f).toArgb())
        canvas.drawPath(path, paint)
    }
    val g = gloss.get()
    drawPath(path, Brush.verticalGradient(listOf(lerp(color, Color.White, 0.08f * g), color, lerp(color, Color.Black, 0.18f)), b.top, b.bottom))
    clipPath(path) {
        // Luz en la arista de arriba y penumbra en la de abajo.
        drawPath(path, Color.White.copy(alpha = (0.14f * g).coerceAtMost(0.45f)), style = Stroke(b.width * 0.012f))
        drawRect(
            Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.30f)), b.bottom - b.height * 0.10f, b.bottom),
            topLeft = Offset(b.left, b.bottom - b.height * 0.10f), size = Size(b.width, b.height * 0.10f),
        )
    }
    drawPath(path, Color.Black.copy(alpha = 0.70f), style = Stroke(b.width * 0.004f))
}

/** Rectángulo de esquinas redondas; con [cut], la de abajo a la izquierda cortada en chaflán. */
private fun cutRect(r: Rect, radius: Float, cut: Float) = Path().apply {
    if (cut <= 0f) { addRoundRect(RoundRect(r, CornerRadius(radius))); return@apply }
    moveTo(r.left + radius, r.top)
    lineTo(r.right - radius, r.top)
    quadraticTo(r.right, r.top, r.right, r.top + radius)
    lineTo(r.right, r.bottom - radius)
    quadraticTo(r.right, r.bottom, r.right - radius, r.bottom)
    lineTo(r.left + cut, r.bottom)
    lineTo(r.left, r.bottom - cut)
    lineTo(r.left, r.top + radius)
    quadraticTo(r.left, r.top, r.left + radius, r.top)
    close()
}

/** Hueco rebajado en el plástico; con [cut], la esquina de abajo a la izquierda en chaflán. */
private fun DrawScope.well(area: Rect, radius: Float, depth: Float = 0.26f, cut: Float = 0f) {
    if (cut > 0f) {
        val path = cutRect(area, radius, cut)
        drawPath(path, Color.Black.copy(alpha = depth))
        drawPath(path, Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent), area.top, area.top + area.height * 0.10f))
        drawPath(path, Shine, style = Stroke(area.width * 0.006f))
        return
    }
    val corner = CornerRadius(radius)
    drawRoundRect(Color.Black.copy(alpha = depth), area.topLeft, area.size, corner)
    drawRoundRect(
        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent), area.top, area.top + area.height * 0.10f),
        area.topLeft, area.size, corner,
    )
    drawRoundRect(Shine, area.topLeft, area.size, corner, style = Stroke(area.width * 0.006f))
}

/** Estrías horizontales de agarre. */
private fun DrawScope.ridgesH(area: Rect, count: Int) {
    val gap = area.height / count
    val thick = gap * 0.34f
    for (i in 0 until count) {
        val y = area.top + gap * (i + 0.5f)
        drawLine(Shade, Offset(area.left, y), Offset(area.right, y), thick)
        drawLine(Shine, Offset(area.left, y + thick), Offset(area.right, y + thick), thick * 0.6f)
    }
}

/** Silueta del cartucho de Neo Geo: el cuerpo y, arriba, el saliente de la etiqueta con hombros suaves. */
private fun neoGeoShape(b: Rect): Path {
    fun x(f: Float) = b.left + b.width * f
    fun y(f: Float) = b.top + b.height * f
    val hump = Path().apply {
        moveTo(x(0.17f), y(0.08f)); lineTo(x(0.17f), y(0.032f))
        cubicTo(x(0.215f), y(0.032f), x(0.22f), y(0f), x(0.25f), y(0f))
        lineTo(x(0.751f), y(0f))
        cubicTo(x(0.781f), y(0f), x(0.786f), y(0.032f), x(0.83f), y(0.032f))
        lineTo(x(0.83f), y(0.08f)); close()
    }
    return plus(rounded(b.part(0f, 0.032f, 1f, 1f), b.width * 0.022f, b.width * 0.022f, b.width * 0.014f), hump)
}

/** Estrías verticales de agarre. */
private fun DrawScope.ridgesV(area: Rect, count: Int) {
    val gap = area.width / count
    val thick = gap * 0.34f
    for (i in 0 until count) {
        val x = area.left + gap * (i + 0.5f)
        drawLine(Shade, Offset(x, area.top), Offset(x, area.bottom), thick)
        drawLine(Shine, Offset(x + thick, area.top), Offset(x + thick, area.bottom), thick * 0.6f)
    }
}

/** Flecha de inserción grabada. */
private fun DrawScope.arrow(area: Rect, down: Boolean = true) {
    val path = Path().apply {
        if (down) { moveTo(area.left, area.top); lineTo(area.right, area.top); lineTo(area.center.x, area.bottom) }
        else { moveTo(area.left, area.bottom); lineTo(area.right, area.bottom); lineTo(area.center.x, area.top) }
        close()
    }
    drawPath(path, Shade)
    drawPath(path, Shine, style = Stroke(area.width * 0.05f))
}

private fun plus(a: Path, b: Path) = Path.combine(PathOperation.Union, a, b)

/** Tono de lado a lado (o de arriba abajo) medido en la foto: en cada punto, luz si es positivo y sombra si es negativo. */
private fun tones(vararg at: Pair<Float, Float>): Array<Pair<Float, Color>> =
    Array(at.size) { at[it].first to if (at[it].second >= 0f) Color.White.copy(alpha = at[it].second) else Color.Black.copy(alpha = -at[it].second) }

/** El frente del cartucho europeo de Super Nintendo, calcado de su foto: medidas y tonos tomados sobre ella. */
private fun DrawScope.superNesFace(b: Rect) {
    fun at(x: Float, y: Float) = Offset(b.left + b.width * x, b.top + b.height * y)
    val u = b.width / 590f
    // El canto de arriba coge luz y los costados se curvan hacia atrás.
    b.part(0f, 0f, 1f, 0.045f).let { drawRect(Brush.verticalGradient(*tones(0f to 0.10f, 0.12f to 0.45f, 0.6f to 0.28f, 1f to 0f), startY = it.top, endY = it.bottom), it.topLeft, it.size) }
    val curve = tones(0f to -0.36f, 0.12f to -0.34f, 0.32f to -0.25f, 0.44f to -0.14f, 0.7f to -0.06f, 1f to 0f)
    b.part(0f, 0.02f, 0.142f, 1f).let { drawRect(Brush.horizontalGradient(*curve, startX = it.left, endX = it.right), it.topLeft, it.size) }
    b.part(0.858f, 0.02f, 1f, 1f).let { drawRect(Brush.horizontalGradient(*curve, startX = it.right, endX = it.left), it.topLeft, it.size) }
    // Cada muesca: sombra arriba y luz abajo.
    for (n in 0 until 5) for ((l, r) in listOf(0f to 0.024f, 0.976f to 1f)) {
        val top = 0.071f + n * 0.0468f
        val nick = Rect(if (l == 0f) at(-0.02f, 0f).x else at(l, 0f).x, at(0f, top).y, if (l == 0f) at(r, 0f).x else at(1.02f, 0f).x, at(0f, top + 0.025f).y)
        drawRoundRect(
            Brush.verticalGradient(*tones(0f to -0.42f, 0.24f to -0.30f, 0.42f to -0.04f, 0.78f to 0.04f, 0.88f to 0.22f, 1f to 0.16f), startY = nick.top, endY = nick.bottom),
            nick.topLeft, nick.size, CornerRadius(3.5f * u),
        )
    }
    // Juntas de las columnas: dos surcos finos.
    for (x in listOf(0.143f, 0.852f)) {
        drawLine(Color.White.copy(alpha = 0.14f), at(x, 0f), at(x, 1f), u)
        drawLine(Color.Black.copy(alpha = 0.08f), at(x, 0f) + Offset(1.5f * u, 0f), at(x, 1f) + Offset(1.5f * u, 0f), 2f * u)
        drawLine(Color.White.copy(alpha = 0.19f), at(x, 0f) + Offset(4f * u, 0f), at(x, 1f) + Offset(4f * u, 0f), u)
        drawLine(Color.Black.copy(alpha = 0.26f), at(x, 0f) + Offset(5f * u, 0f), at(x, 1f) + Offset(5f * u, 0f), 1.2f * u)
    }
    // Filo de luz bajo la etiqueta.
    val label = b.part(0.0695f, 0.049f, 0.9305f, 0.480f).inflate(1.2f * u)
    drawRoundRect(Color.White.copy(alpha = 0.28f), label.topLeft, label.size, CornerRadius(13f * u))
    // La boca del cierre: en sombra por arriba y con luz en el labio de abajo; dentro, la ranura con sus estrías.
    val mouth = b.part(0.197f, 0.590f, 0.810f, 0.716f)
    drawRoundRect(
        Brush.verticalGradient(*tones(0f to -0.12f, 0.12f to -0.19f, 0.3f to -0.19f, 0.5f to -0.06f, 0.72f to 0.40f, 0.8f to 0.54f, 0.93f to 0.44f, 1f to 0f), startY = mouth.top, endY = mouth.bottom),
        mouth.topLeft, mouth.size, CornerRadius(mouth.height / 2),
    )
    val slot = b.part(0.215f, 0.620f, 0.790f, 0.679f)
    drawRoundRect(Color(0xFF7C777C), slot.topLeft, slot.size, CornerRadius(slot.height / 2))
    clipPath(Path().apply { addRoundRect(RoundRect(slot, CornerRadius(slot.height / 2))) }) {
        drawLine(Color.Black.copy(alpha = 0.14f), Offset(slot.left, slot.top + u), Offset(slot.right, slot.top + u), 3f * u)
        for (y in listOf(0.17f, 0.42f, 0.62f, 0.85f)) (slot.top + slot.height * y).let { drawLine(Color.White.copy(alpha = 0.17f), Offset(slot.left, it), Offset(slot.right, it), 2f * u) }
        val middle = b.part(0.397f, 0.620f, 0.603f, 0.679f)
        drawRect(Color.Black.copy(alpha = 0.07f), middle.topLeft, middle.size)
        for (x in listOf(middle.left, middle.right)) drawLine(Color.Black.copy(alpha = 0.14f), Offset(x, slot.top), Offset(x, slot.bottom), 2f * u)
    }
    // Tornillos de seguridad, con su hueco de tres puntas.
    for (x in listOf(0.0465f, 0.9535f)) {
        val o = at(x, 0.928f)
        drawCircle(Color.Black.copy(alpha = 0.18f), 14f * u, o)
        drawCircle(Color.Black.copy(alpha = 0.34f), 11.5f * u, o)
        drawCircle(Color.Black.copy(alpha = 0.40f), 11f * u, o, style = Stroke(1.6f * u))
        drawCircle(Color.White.copy(alpha = 0.10f), 7.5f * u, o, style = Stroke(1.4f * u))
        val tip = Path().apply { moveTo(o.x, o.y - 2f * u); lineTo(o.x + 4f * u, o.y + 4.5f * u); lineTo(o.x - 4f * u, o.y + 4.5f * u); close() }
        drawPath(tip, Color.White.copy(alpha = 0.42f))
    }
    drawLine(Color.Black.copy(alpha = 0.20f), at(0.01f, 1f), at(0.99f, 1f), 5f * u)
}

/** El frente del cartucho de Mega Drive, calcado de su foto: negro liso, con un reflejo en cada columna. */
private fun DrawScope.megaDriveFace(b: Rect) {
    fun at(x: Float, y: Float) = Offset(b.left + b.width * x, b.top + b.height * y)
    val u = b.width / 589f
    val shine = tones(0f to 0.24f, 0.05f to 0.12f, 0.10f to 0.14f, 0.17f to 0.05f, 0.24f to 0.03f, 0.30f to 0.12f, 0.36f to 0.26f, 0.43f to 0.35f, 0.50f to 0.30f, 0.58f to 0.15f, 0.66f to 0.05f, 0.75f to 0f, 1f to 0f)
    b.part(0f, 0f, 0.156f, 1f).let { drawRect(Brush.horizontalGradient(*shine, startX = it.left, endX = it.right), it.topLeft, it.size) }
    b.part(0.845f, 0f, 1f, 1f).let { drawRect(Brush.horizontalGradient(*shine, startX = it.right, endX = it.left), it.topLeft, it.size) }
    // La curva de arriba coge luz solo en las columnas: en el centro la etiqueta llega al canto.
    for ((l, r) in listOf(0f to 0.144f, 0.856f to 1f)) b.part(l, 0f, r, 0.07f).let {
        drawRect(Brush.verticalGradient(*tones(0f to 0.36f, 0.3f to 0.26f, 0.7f to 0.06f, 1f to 0f), startY = it.top, endY = it.bottom), it.topLeft, it.size)
    }
    // Escalón de cada columna con el hueco de la etiqueta, y el borde de este por abajo.
    for (x in listOf(0.151f, 0.850f)) drawLine(Color.White.copy(alpha = 0.10f), at(x, 0f), at(x, 0.886f), 3f * u)
    drawLine(Color.White.copy(alpha = 0.09f), at(0.151f, 0.884f), at(0.850f, 0.884f), 2f * u)
    drawLine(Color.White.copy(alpha = 0.07f), at(0.02f, 0.985f), at(0.98f, 0.985f), 2f * u)
}

/** Tornillo de cabeza hundida. */
private fun DrawScope.screw(at: Offset, radius: Float) {
    drawCircle(Color.Black.copy(alpha = 0.45f), radius, at)
    drawCircle(Shine, radius, at, style = Stroke(radius * 0.25f))
    drawLine(Color.Black.copy(alpha = 0.5f), Offset(at.x - radius * 0.55f, at.y), Offset(at.x + radius * 0.55f, at.y), radius * 0.3f)
}

/** Línea de junta o escalón del molde. */
private fun DrawScope.seam(b: Rect, y: Float, from: Float = 0f, to: Float = 1f) {
    val at = b.top + b.height * y
    drawLine(Shade, Offset(b.left + b.width * from, at), Offset(b.left + b.width * to, at), b.height * 0.008f)
    drawLine(Shine, Offset(b.left + b.width * from, at + b.height * 0.008f), Offset(b.left + b.width * to, at + b.height * 0.008f), b.height * 0.005f)
}

/** Antracita de los cartuchos corrientes de Game Boy Color (los «negros», que Nintendo llama antracita). */
// Casi negro, como el original; sus relieves se ven porque en plástico oscuro las luces se avivan ([gloss]).
private val ANTHRACITE = Color(0xFF34363B)

private val GAME_BOY = Cartridge(
    // Medidas del original: 57,5 × 65 × 7,5 mm.
    deep = 0.115f, aspect = 0.883f, color = Color(0xFF8B8E8E), label = Rect(0.13f, 0.295f, 0.878f, 0.873f), radius = 0.022f,
    mark = Rect(0.16f, 0.118f, 0.83f, 0.205f),
    // La esquina de arriba a la derecha lleva la muesca que traba el cartucho en la consola, y de
    // media altura hacia abajo el cuerpo es un pelo más estrecho.
    outline = { b ->
        plus(
            plus(
                rounded(b.part(0f, 0f, 0.912f, 0.30f), b.width * 0.022f, b.width * 0.008f, 0f),
                rounded(b.part(0f, 0.05f, 1f, 0.412f), 0f, b.width * 0.012f, b.width * 0.006f),
            ),
            rounded(b.part(0.011f, 0.30f, 0.989f, 1f), 0f, 0f, b.width * 0.028f),
        )
    },
    details = { b, _ ->
        fun at(x: Float, y: Float) = Offset(b.left + b.width * x, b.top + b.height * y)
        // Hueco ovalado del rótulo, liso y brillante, con el nombre de la consola grabado.
        val pill = b.part(0.112f, 0.047f, 0.879f, 0.247f)
        well(pill, pill.height / 2, depth = 0.10f)
        drawRoundRect(
            Brush.verticalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.14f)), pill.center.y, pill.bottom),
            pill.topLeft, pill.size, CornerRadius(pill.height / 2),
        )
        // Estrías de agarre a cada lado del rótulo.
        ridgesH(b.part(0.008f, 0.084f, 0.104f, 0.214f), 5)
        ridgesH(b.part(0.888f, 0.084f, 0.992f, 0.214f), 5)
        // Escalón donde el cuerpo se estrecha.
        for ((from, to) in listOf(0f to 0.011f, 0.989f to 1f)) drawLine(Shade, at(from, 0.412f), at(to, 0.412f), b.height * 0.005f)
        // Flecha rebajada: recta arriba y en punta hacia abajo.
        val r = b.width * 0.012f
        val arrow = Path().apply {
            moveTo(at(0.431f, 0.90f).x + r, at(0.431f, 0.90f).y)
            lineTo(at(0.581f, 0.90f).x - r, at(0.581f, 0.90f).y)
            quadraticTo(at(0.581f, 0.90f).x, at(0.581f, 0.90f).y, at(0.581f, 0.90f).x, at(0.581f, 0.90f).y + r)
            lineTo(at(0.581f, 0.922f).x, at(0.581f, 0.922f).y)
            lineTo(at(0.506f, 0.972f).x, at(0.506f, 0.972f).y)
            lineTo(at(0.431f, 0.922f).x, at(0.431f, 0.922f).y)
            lineTo(at(0.431f, 0.90f).x, at(0.431f, 0.90f).y + r)
            quadraticTo(at(0.431f, 0.90f).x, at(0.431f, 0.90f).y, at(0.431f, 0.90f).x + r, at(0.431f, 0.90f).y)
            close()
        }
        drawPath(arrow, Color.Black.copy(alpha = 0.20f))
        drawPath(arrow, Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.38f), Color.Transparent), at(0f, 0.90f).y, at(0f, 0.93f).y))
        drawPath(arrow, Shine, style = Stroke(b.width * 0.004f))
    },
)

/**
 * Cartucho de Mega Drive. Los de 32X ([x32]) tienen la misma carcasa con otro frente: la etiqueta
 * no llega arriba sino que va en un hueco con el fondo en U, y debajo lleva seis ranuras.
 */
private fun megaDrive(x32: Boolean) = Cartridge(
    // El de 32X, unos 126 × 78 mm y 20 de grueso; el de Mega Drive, medido sobre las fotos de ScreenScraper
    // para que no se note qué juegos tienen foto y cuáles van dibujados. La etiqueta sube hasta el canto de arriba,
    // entre dos columnas que se curvan hacia atrás; por debajo, un labio algo más estrecho: la otra mitad.
    deep = 0.16f, aspect = if (x32) 1.62f else 1.495f, color = Color(if (x32) 0xFF1C1C1E else 0xFF0B0B0C),
    label = if (x32) Rect(0.163f, 0.085f, 0.855f, 0.70f) else Rect(0.156f, 0.008f, 0.845f, 0.871f), radius = if (x32) 0.016f else 0.01f,
    // Las columnas tienen sección en D: el canto del frente se redondea casi todo el grueso.
    bevel = if (x32) Rect(0.11f, 0.025f, 0.11f, 0.006f) else null, exact = !x32,
    outline = { b ->
        val lip = rounded(b.part(0.03f, 0.90f, 0.97f, 1f), b.width * 0.02f)
        if (x32) {
            // La parte de abajo es algo más ancha y la separa de las columnas una hendidura en cada costado.
            val top = rounded(b.part(0.006f, 0f, 0.994f, 0.885f), b.width * 0.045f, b.width * 0.045f, b.width * 0.006f)
            val foot = rounded(b.part(0f, 0.893f, 1f, 0.958f), b.width * 0.008f, b.width * 0.008f, b.width * 0.03f)
            val neck = Path().apply { addRect(b.part(0.016f, 0.87f, 0.984f, 0.91f)) }
            plus(plus(plus(top, foot), neck), lip)
        } else rounded(b, b.width * 0.04f, b.width * 0.04f, b.width * 0.018f)
    },
    details = if (!x32) { b, _ -> megaDriveFace(b) } else { b, _ ->
        fun at(x: Float, y: Float) = Offset(b.left + b.width * x, b.top + b.height * y)
        // Las dos columnas, más oscuras hacia fuera porque se curvan hacia atrás.
        val left = b.part(0f, 0f, 0.158f, 1f)
        drawRect(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.30f), Color.Transparent), left.left, left.right), left.topLeft, left.size)
        val right = b.part(0.842f, 0f, 1f, 1f)
        drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.30f)), right.left, right.right), right.topLeft, right.size)
        // Brillo donde cada columna empieza a curvarse.
        for ((from, to) in listOf(0.02f to 0.12f, 0.88f to 0.98f)) {
            val band = b.part(from, 0f, to, 0.958f)
            drawRect(
                Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.07f), Color.Transparent), band.left, band.right),
                band.topLeft, band.size,
            )
        }
        if (x32) {
            // En cada costado, la junta de la columna.
            for (x in listOf(0.092f, 0.908f)) {
                drawLine(Shade, at(x, 0.015f), at(x, 0.885f), b.width * 0.004f)
                drawLine(Shine, at(x + 0.004f, 0.015f), at(x + 0.004f, 0.885f), b.width * 0.0025f)
            }
            // La hendidura entre las columnas y la parte de abajo.
            for ((l, r) in listOf(0f to 0.092f, 0.908f to 1f)) {
                drawLine(Shade, at(l, 0.889f), at(r, 0.889f), b.height * 0.008f)
                drawLine(Shine, at(l, 0.897f), at(r, 0.897f), b.height * 0.004f)
            }
            // El hueco de la etiqueta con el fondo en U, y las seis ranuras.
            val pocket = Path().apply {
                val r = b.width * 0.02f
                moveTo(at(0.14f, 0.06f).x + r, at(0f, 0.06f).y)
                lineTo(at(0.877f, 0f).x - r, at(0f, 0.06f).y)
                quadraticTo(at(0.877f, 0f).x, at(0f, 0.06f).y, at(0.877f, 0f).x, at(0f, 0.06f).y + r)
                // El fondo es un arco suave que baja hacia el centro, con las esquinas redondas.
                lineTo(at(0.877f, 0.70f).x, at(0f, 0.70f).y)
                quadraticTo(at(0.877f, 0.73f).x, at(0f, 0.73f).y, at(0.84f, 0.735f).x, at(0f, 0.735f).y)
                cubicTo(at(0.66f, 0.842f).x, at(0f, 0.842f).y, at(0.357f, 0.842f).x, at(0f, 0.842f).y, at(0.177f, 0.735f).x, at(0f, 0.735f).y)
                quadraticTo(at(0.14f, 0.73f).x, at(0f, 0.73f).y, at(0.14f, 0.70f).x, at(0f, 0.70f).y)
                lineTo(at(0.14f, 0f).x, at(0f, 0.06f).y + r)
                quadraticTo(at(0.14f, 0f).x, at(0f, 0.06f).y, at(0.14f, 0f).x + r, at(0f, 0.06f).y)
                close()
            }
            drawPath(pocket, Color.Black.copy(alpha = 0.22f))
            // El borde del hueco es un escalón: sombra y, justo fuera, la arista con luz.
            drawPath(pocket, Shade, style = Stroke(b.width * 0.007f))
            translate(0f, b.height * 0.008f) { drawPath(pocket, Shine, style = Stroke(b.width * 0.004f)) }
            for (x in listOf(0.257f, 0.358f, 0.459f, 0.560f, 0.661f, 0.760f)) {
                drawLine(Color.Black.copy(alpha = 0.75f), at(x, 0.905f), at(x, 0.938f), b.width * 0.006f)
                drawLine(Shine, at(x + 0.004f, 0.905f), at(x + 0.004f, 0.938f), b.width * 0.002f)
            }
        }
        // Junta con la mitad de detrás y, entre las dos, el canto de la placa.
        seam(b, 0.958f, 0.03f, 0.97f)
        drawLine(Color(0xFF8A6A2E).copy(alpha = 0.55f), at(0.17f, 0.968f), at(0.83f, 0.968f), b.height * 0.006f)
    },
    back = { b ->
        // El dorso se ve en espejo: se dibuja con las medidas tomadas mirándolo por detrás.
        fun x(f: Float) = b.left + b.width * (1f - f)
        fun y(f: Float) = b.top + b.height * f
        fun at(fx: Float, fy: Float) = Offset(x(fx), y(fy))
        fun box(l: Float, t: Float, r: Float, bt: Float) = Rect(x(r), y(t), x(l), y(bt))
        // Hombros: de media altura abajo, los costados quedan rebajados (las guías de la ranura).
        for ((l, r) in listOf(0f to 0.063f, 0.937f to 1f)) {
            val rail = box(l, 0.45f, r, 1f)
            drawRect(Color.Black.copy(alpha = 0.30f), rail.topLeft, rail.size)
            drawLine(Shade, Offset(rail.left, rail.top), Offset(rail.right, rail.top), b.height * 0.008f)
        }
        for (f in listOf(0.063f, 0.937f)) {
            drawLine(Shine, at(f, 0.45f), at(f, 1f), b.width * 0.004f)
            drawLine(Shade, at(f + if (f < 0.5f) 0.004f else -0.004f, 0.45f), at(f + if (f < 0.5f) 0.004f else -0.004f, 1f), b.width * 0.003f)
        }
        // La acanaladura larga de arriba.
        val groove = box(0.14f, 0.17f, 0.86f, 0.29f)
        well(groove, groove.height / 2, depth = 0.40f)
        // Recuadro del rótulo grabado (sin letras) con dos renglones.
        val plate = box(0.37f, 0.38f, 0.63f, 0.57f)
        drawRoundRect(Shade, plate.topLeft, plate.size, CornerRadius(b.width * 0.008f), style = Stroke(b.width * 0.004f))
        drawLine(Shade, at(0.40f, 0.44f), at(0.60f, 0.44f), b.height * 0.055f)
        drawLine(Shade, at(0.42f, 0.53f), at(0.58f, 0.53f), b.height * 0.016f)
        // Los dos tornillos.
        for (f in listOf(0.19f, 0.81f)) screw(at(f, 0.52f), b.width * 0.016f)
        // Panel de avisos rebajado, con renglones en relieve en dos columnas.
        val panel = box(0.143f, 0.60f, 0.857f, 0.935f)
        well(panel, b.width * 0.012f, depth = 0.07f)
        for (i in 0 until 6) {
            val fy = 0.665f + i * 0.042f
            drawLine(Shade, at(0.18f, fy), at(if (i == 5) 0.32f else 0.40f, fy), b.height * 0.012f)
            drawLine(Shade, at(0.47f, fy), at(if (i == 2) 0.56f else 0.80f, fy), b.height * 0.012f)
        }
        drawLine(Shade, at(0.445f, 0.64f), at(0.445f, 0.90f), b.width * 0.002f)
    },
)

private val NAOMI = Cartridge(
    // Cartucho de Naomi: placa apaisada con un disco en relieve que asoma por arriba y por abajo.
    // La etiqueta es el doble de alta que la original, para que quepan la carátula o el vídeo.
    deep = 0.09f, aspect = 2.1f, color = Color(0xFFDCD5C3), label = Rect(0.18f, 0.205f, 0.82f, 0.795f), radius = 0.008f,
    outline = { b ->
        val r = b.height * 0.53f
        plus(
            rounded(b.part(0f, 0.035f, 1f, 0.985f), b.width * 0.018f),
            Path().apply { addOval(Rect(Offset(b.center.x, b.top + b.height * 0.525f), r)) },
        )
    },
    details = { b, _ ->
        fun at(fx: Float, fy: Float) = Offset(b.left + b.width * fx, b.top + b.height * fy)
        // Marco interior, el disco en relieve y la cuña clara del costado izquierdo.
        val frame = b.part(0.02f, 0.055f, 0.98f, 0.965f)
        drawRoundRect(Shade, frame.topLeft, frame.size, CornerRadius(b.width * 0.012f), style = Stroke(b.width * 0.003f))
        val disc = Rect(Offset(b.center.x, b.top + b.height * 0.525f), b.height * 0.53f)
        drawOval(Color.White.copy(alpha = 0.05f), disc.topLeft, disc.size)
        drawOval(Shade.copy(alpha = 0.18f), disc.topLeft, disc.size, style = Stroke(b.width * 0.002f))
        val key = Path().apply {
            moveTo(at(0f, 0.395f).x, at(0f, 0.395f).y); lineTo(at(0.06f, 0.51f).x, at(0.06f, 0.51f).y)
            lineTo(at(0f, 0.625f).x, at(0f, 0.625f).y); close()
        }
        drawPath(key, Color.White.copy(alpha = 0.18f))
        // Tetones cuadrados arriba y abajo.
        for (fx in listOf(0.255f, 0.38f, 0.505f, 0.633f, 0.757f)) for (fy in listOf(0.122f, 0.81f)) {
            val tab = b.part(fx - 0.0165f, fy, fx + 0.0165f, fy + 0.068f)
            drawRect(Color.White.copy(alpha = 0.06f), tab.topLeft, tab.size)
            drawRect(Shade.copy(alpha = 0.2f), tab.topLeft, tab.size, style = Stroke(b.width * 0.0015f))
        }
        // Rejillas de agujeros a los lados de la etiqueta.
        for (fx in listOf(0.145f, 0.161f, 0.839f, 0.855f)) for (i in 0 until 9) {
            drawCircle(Color.Black.copy(alpha = 0.85f), b.width * 0.0055f, at(fx, 0.26f + i * 0.06f))
        }
        for (fx in listOf(0.06f, 0.94f)) for (fy in listOf(0.105f, 0.915f)) screw(at(fx, fy), b.width * 0.014f)
    },
)

/** Caja de la placa B de CPS-2 (la azul) y, con la misma forma, la de CPS-1 en verde. */
private fun cpsBox(color: Color) = Cartridge(
    // Caja de la placa B, de pie: arriba la pegatina del juego y la del número de serie;
    // abajo las rejillas en los costados inclinados y el escalón con el rótulo grabado.
    deep = 0.16f, aspect = 0.68f, color = color, label = Rect(0.15f, 0.12f, 0.545f, 0.50f), radius = 0.008f, crop = true,
    outline = { b -> rounded(b, b.width * 0.09f, b.width * 0.11f, b.width * 0.035f) },
    details = { b, _ ->
        fun at(fx: Float, fy: Float) = Offset(b.left + b.width * fx, b.top + b.height * fy)
        // Agujero del tornillo y las muescas del canto de arriba.
        drawCircle(Color.Black.copy(alpha = 0.55f), b.width * 0.018f, at(0.19f, 0.03f))
        drawCircle(Shine, b.width * 0.018f, at(0.19f, 0.03f), style = Stroke(b.width * 0.004f))
        for ((l, r) in listOf(0.03f to 0.10f, 0.90f to 0.97f)) drawLine(Shade, at(l, 0.075f), at(r, 0.075f), b.height * 0.004f)
        // Pegatina del número de serie, con su chapita encima.
        val serial = b.part(0.605f, 0.39f, 0.855f, 0.495f)
        drawRect(Color(0xFFEDEDEA), serial.topLeft, serial.size)
        val ink = Color(0xFF3A3A40)
        drawLine(ink, at(0.68f, 0.405f), at(0.78f, 0.405f), b.height * 0.006f)
        drawLine(ink, at(0.63f, 0.425f), at(0.80f, 0.425f), b.height * 0.008f)
        drawLine(ink.copy(alpha = 0.6f), at(0.63f, 0.443f), at(0.84f, 0.443f), b.height * 0.005f)
        drawLine(ink.copy(alpha = 0.4f), at(0.70f, 0.459f), at(0.80f, 0.459f), b.height * 0.004f)
        drawLine(ink, at(0.76f, 0.478f), at(0.84f, 0.478f), b.height * 0.008f)
        val badge = b.part(0.63f, 0.362f, 0.73f, 0.382f)
        drawRoundRect(Color(0xFF8C95B8), badge.topLeft, badge.size, CornerRadius(badge.height / 2))
        // Abajo: costados inclinados con las rejillas, la meseta del centro y el escalón.
        for (left in listOf(true, false)) {
            fun x(f: Float) = if (left) f else 1f - f
            val side = Path().apply {
                moveTo(at(x(0f), 0.595f).x, at(0f, 0.595f).y); lineTo(at(x(0.215f), 0.595f).x, at(0f, 0.595f).y)
                lineTo(at(x(0.05f), 0.80f).x, at(0f, 0.80f).y); lineTo(at(x(0f), 0.80f).x, at(0f, 0.80f).y); close()
            }
            drawPath(side, Color.Black.copy(alpha = 0.16f))
            drawLine(Shine, at(x(0.215f), 0.595f), at(x(0.05f), 0.80f), b.width * 0.004f)
            for (i in 0 until 8) {
                val fy = 0.612f + i * 0.0145f
                val inner = 0.215f - (fy - 0.595f) / 0.205f * 0.165f - 0.012f
                drawLine(Color.Black.copy(alpha = 0.5f), at(x(0.02f), fy), at(x(inner), fy), b.height * 0.006f)
            }
        }
        drawLine(Color.Black.copy(alpha = 0.4f), at(0f, 0.802f), at(1f, 0.802f), b.height * 0.008f)
        drawLine(Shine, at(0f, 0.812f), at(1f, 0.812f), b.height * 0.003f)
        // Rótulo grabado en el plástico (sin letras).
        drawLine(Color.White.copy(alpha = 0.07f), at(0.33f, 0.885f), at(0.67f, 0.885f), b.height * 0.035f, cap = StrokeCap.Round)
        drawLine(Shade, at(0.33f, 0.903f), at(0.67f, 0.903f), b.height * 0.005f, cap = StrokeCap.Round)
    },
)

private val CPS2 = cpsBox(Color(0xFF2638A8))

/** Cartuchos apaisados que, si no se elige otra cosa, se muestran de pie para que la carátula quepa entera. */
private val UPRIGHT = setOf("megadrive", "sega32x", "cps3", "naomi", "naomi2")

private fun switchCard(two: Boolean) = Cartridge(
        // Medidas del original: 21 × 31 mm y 3,3 de grueso. Etiqueta en un hueco rebajado: franja
        // roja arriba con el emblema y el nombre del juego, la carátula en la parte blanca y una banda negra debajo.
        // La de Switch 2 tiene la misma forma, el plástico rojo, la franja más alta y el emblema con el 2 en el centro.
        deep = 0.106f, aspect = 0.68f, color = if (two) Color(0xFFD3161E) else Color(0xFF2B2C30),
        label = Rect(0.07f, if (two) 0.33f else 0.28f, 0.946f, 0.77f), radius = 0.0f, crop = true,
        title = if (two) null else Rect(0.29f, 0.10f, 0.93f, 0.266f),
        outline = { b -> rounded(b, b.width * 0.085f) },
        details = { b, _ ->
            well(b.part(0.04f, 0.055f, 0.96f, 0.885f), b.width * 0.035f, depth = 0.22f)
            // La ranura de arriba, a la derecha del centro.
            val slot = b.part(0.36f, 0.026f, 0.70f, 0.052f)
            drawRoundRect(Color.Black.copy(alpha = 0.40f), slot.topLeft, slot.size, CornerRadius(slot.height / 2))
            drawLine(Shine, Offset(slot.left, slot.bottom), Offset(slot.right, slot.bottom), b.height * 0.004f)
            // Franja roja de la etiqueta con el emblema de los dos mandos; el nombre del juego va al lado.
            val red = b.part(0.07f, 0.084f, 0.946f, if (two) 0.332f else 0.282f)
            drawRoundRect(Color(0xFFE60012), red.topLeft, red.size, CornerRadius(b.width * 0.012f))
            val icon = if (two) b.part(0.40f, 0.16f, 0.505f, 0.257f) else b.part(0.15f, 0.135f, 0.255f, 0.232f)
            val half = Size(icon.width * 0.46f, icon.height)
            drawRoundRect(Color.White, icon.topLeft, half, CornerRadius(half.width * 0.6f), style = Stroke(icon.width * 0.09f))
            drawRoundRect(Color.White, Offset(icon.right - half.width, icon.top), half, CornerRadius(half.width * 0.6f))
            drawCircle(Color.White, icon.width * 0.07f, Offset(icon.left + half.width * 0.5f, icon.top + icon.height * 0.32f))
            drawCircle(Color(0xFFE60012), icon.width * 0.07f, Offset(icon.right - half.width * 0.5f, icon.top + icon.height * 0.62f))
            if (two) {
                // El 2 junto al emblema, a su altura.
                val d = Rect(icon.right + b.width * 0.02f, icon.top, icon.right + b.width * 0.095f, icon.bottom)
                val stroke = d.width * 0.24f
                val two2 = Path().apply {
                    moveTo(d.left + d.width * 0.12f, d.top + d.height * 0.30f)
                    cubicTo(d.left + d.width * 0.12f, d.top + d.height * 0.02f, d.left + d.width * 0.88f, d.top + d.height * 0.02f, d.left + d.width * 0.86f, d.top + d.height * 0.32f)
                    cubicTo(d.left + d.width * 0.84f, d.top + d.height * 0.55f, d.left + d.width * 0.32f, d.top + d.height * 0.68f, d.left + d.width * 0.10f, d.bottom - stroke / 2)
                    lineTo(d.right - d.width * 0.04f, d.bottom - stroke / 2)
                }
                drawPath(two2, Color.White, style = Stroke(stroke, join = StrokeJoin.Round))
            }
            // La banda negra bajo la etiqueta.
            val band = b.part(0.07f, 0.77f, 0.946f, 0.872f)
            drawRect(Color(0xFF121214), band.topLeft, band.size)
            arrow(b.part(0.505f, 0.915f, 0.555f, 0.955f))
        },
        back = { b ->
            // El dorso se ve en espejo: se dibuja con las medidas tomadas mirándolo por detrás.
            fun x(f: Float) = b.left + b.width * (1f - f)
            fun y(f: Float) = b.top + b.height * f
            // Número de serie (una raya, sin letras) y el emblema grabado, casi invisible.
            drawLine(Color.White.copy(alpha = 0.35f), Offset(x(0.13f), y(0.37f)), Offset(x(0.55f), y(0.37f)), b.height * 0.022f)
            drawCircle(Color.White.copy(alpha = 0.05f), b.width * 0.16f, Offset(x(0.72f), y(0.30f)), style = Stroke(b.width * 0.008f))
            // Ventana de los contactos: cinco calles con su pastilla verde y las pistas de cobre, separadas por costillas.
            val win = Rect(x(0.88f), y(0.44f), x(0.06f), y(0.93f))
            drawRect(Color.Black.copy(alpha = 0.55f), win.topLeft, win.size)
            val lanes = 5
            val step = win.width / lanes
            for (i in 0 until lanes) {
                val l = win.left + step * i + step * 0.16f
                val r = win.left + step * (i + 1) - step * 0.16f
                drawRect(Color(0xFF8A5A2B), Offset(l, win.top + win.height * 0.14f), Size(r - l, win.height * 0.80f))
                drawLine(Color(0xFFD9A35A), Offset(l + (r - l) * 0.3f, win.top + win.height * 0.2f), Offset(l + (r - l) * 0.3f, win.bottom - win.height * 0.08f), (r - l) * 0.12f)
                drawLine(Color(0xFFD9A35A), Offset(l + (r - l) * 0.7f, win.top + win.height * 0.2f), Offset(l + (r - l) * 0.7f, win.bottom - win.height * 0.08f), (r - l) * 0.12f)
                drawRect(Color(0xFF5FCF6E), Offset(l, win.top + win.height * 0.02f), Size(r - l, win.height * 0.17f))
                drawRect(Color.White.copy(alpha = 0.25f), Offset(l, win.top + win.height * 0.02f), Size(r - l, win.height * 0.04f))
            }
            for (i in 0..lanes) {
                val at = win.left + step * i
                drawLine(lerp(if (two) Color(0xFFD3161E) else Color(0xFF2B2C30), Color.Black, 0.2f), Offset(at, win.top), Offset(at, win.bottom), step * 0.30f)
                drawLine(Shine, Offset(at - step * 0.15f, win.top), Offset(at - step * 0.15f, win.bottom), step * 0.05f)
            }
        },
    )

private val CARTRIDGES = mapOf(
    "gb" to GAME_BOY,
    "gbc" to Cartridge(GAME_BOY.aspect, ANTHRACITE, GAME_BOY.label, GAME_BOY.radius, GAME_BOY.outline, GAME_BOY.details, mark = GAME_BOY.mark, deep = GAME_BOY.deep),
    "gba" to Cartridge(
        // Medidas del original: 57 × 34,5 mm; 5,5 mm de grueso, y 8 en lo alto del arco.
        deep = 0.097f, aspect = 1.66f, color = Color(0xFF45474A), label = Rect(0.135f, 0.215f, 0.865f, 0.865f), radius = 0.02f,
        mark = Rect(0.27f, 0.102f, 0.73f, 0.178f),
        // Arriba, la franja de las orejas, que hace tope en la consola; debajo, el cuerpo algo más estrecho.
        outline = { b -> plus(gbaEars(b), rounded(b.part(0.024f, 0.10f, 0.976f, 1f), 0f, 0f, b.width * 0.03f)) },
        raised = ::gbaArch, rise = 0.45f,
        details = { b, _ ->
            fun at(x: Float, y: Float) = Offset(b.left + b.width * x, b.top + b.height * y)
            // El arco y la sombra que deja sobre la franja del rótulo.
            val arch = gbaArch(b, 0f)
            clipPath(gbaEars(b)) {
                drawPath(Path().apply { addPath(arch, Offset(0f, b.height * 0.022f)) }, Color.Black.copy(alpha = 0.34f))
            }
            drawPath(arch, lerp(Color(0xFF45474A), Color.White, 0.10f))
            drawPath(arch, Color.White.copy(alpha = 0.16f), style = Stroke(b.height * 0.006f))
            // Escalón de las orejas con el cuerpo.
            for ((from, to) in listOf(0f to 0.024f, 0.976f to 1f)) drawLine(Shade, at(from, 0.19f), at(to, 0.19f), b.height * 0.008f)
            // Abajo, la flecha rebajada que marca por dónde entra: un triángulo ancho y entero.
            val arrow = Path().apply {
                moveTo(at(0.40f, 0.908f).x, at(0.40f, 0.908f).y); lineTo(at(0.60f, 0.908f).x, at(0.60f, 0.908f).y)
                lineTo(at(0.5f, 0.978f).x, at(0.5f, 0.978f).y); close()
            }
            drawPath(arrow, Color.Black.copy(alpha = 0.42f))
            drawPath(arrow, Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.40f), Color.Transparent), at(0f, 0.908f).y, at(0f, 0.95f).y))
            drawPath(arrow, Color.White.copy(alpha = 0.22f), style = Stroke(b.width * 0.004f))
        },
        back = { b ->
            fun at(x: Float, y: Float) = Offset(b.left + b.width * x, b.top + b.height * y)
            // Juntas del molde a los lados de la placa.
            for (x in listOf(0.25f, 0.71f)) {
                drawLine(Shade, at(x, 0.03f), at(x, 0.66f), b.width * 0.004f)
                drawLine(Shine, at(x + 0.004f, 0.03f), at(x + 0.004f, 0.66f), b.width * 0.002f)
            }
            // Placa rebajada con las líneas grabadas del modelo, entre los dos tornillos.
            well(b.part(0.31f, 0.16f, 0.69f, 0.52f), b.width * 0.012f, depth = 0.10f)
            val oval = b.part(0.385f, 0.205f, 0.615f, 0.30f)
            drawRoundRect(Shine, oval.topLeft, oval.size, CornerRadius(oval.height / 2), style = Stroke(b.width * 0.004f))
            drawLine(Color.White.copy(alpha = 0.16f), at(0.335f, 0.385f), at(0.665f, 0.385f), b.height * 0.028f)
            drawLine(Color.White.copy(alpha = 0.16f), at(0.335f, 0.455f), at(0.665f, 0.455f), b.height * 0.022f)
            screw(at(0.49f, 0.085f), b.width * 0.017f)
            screw(at(0.49f, 0.60f), b.width * 0.014f)
            // Abajo, el escalón más delgado bajo el que van los contactos.
            val step = b.part(0.055f, 0.665f, 0.945f, 1f)
            drawRect(Color.Black.copy(alpha = 0.20f), step.topLeft, step.size)
            drawRect(
                Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.40f), Color.Transparent), step.top, step.top + b.height * 0.05f),
                step.topLeft, Size(step.width, b.height * 0.05f),
            )
            for (n in 0 until 26) drawCircle(Shine, b.width * 0.0045f, at(0.14f + 0.68f * n / 25f, 0.90f), style = Stroke(b.width * 0.0015f))
        },
    ),
    "nes" to Cartridge(
        // Medidas del original: 120 × 133 mm y unos 19 mm de grueso. La etiqueta sale del canto de
        // arriba, por donde dobla hacia el dorso.
        deep = 0.143f, aspect = 0.902f, color = Color(0xFF848484), label = Rect(0.405f, 0.012f, 0.86f, 0.672f), radius = 0.012f,
        outline = ::nesOutline,
        details = { b, _ ->
            fun at(x: Float, y: Float) = Offset(b.left + b.width * x, b.top + b.height * y)
            // Canal rehundido de la izquierda: arriba un tramo liso más hondo, las estrías y abajo un tope liso.
            val channel = b.part(0.16f, 0f, 0.375f, 1f)
            drawRect(Color.Black.copy(alpha = 0.07f), channel.topLeft, channel.size)
            val top = b.part(0.16f, 0f, 0.375f, 0.13f)
            drawRect(Color.Black.copy(alpha = 0.12f), top.topLeft, top.size)
            drawRect(
                Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.30f), Color.Transparent), top.top, top.top + b.height * 0.03f),
                top.topLeft, Size(top.width, b.height * 0.03f),
            )
            drawLine(Shine, at(0.16f, 0.13f), at(0.375f, 0.13f), b.height * 0.004f)
            ridgesH(b.part(0.168f, 0.135f, 0.367f, 0.89f), 28)
            val foot = b.part(0.172f, 0.902f, 0.363f, 0.985f)
            drawRoundRect(Shine, foot.topLeft, foot.size, CornerRadius(b.width * 0.012f), style = Stroke(b.width * 0.004f))
            // Juntas del molde: los dos bordes del canal y la banda lisa de la derecha.
            for (x in listOf(0.157f, 0.378f, 0.875f)) {
                drawLine(Shade, at(x, 0f), at(x, 1f), b.width * 0.005f)
                drawLine(Shine, at(x + 0.005f, 0f), at(x + 0.005f, 1f), b.width * 0.003f)
            }
            // Triángulo rehundido bajo la etiqueta, centrado en el cartucho.
            val arrow = Path().apply {
                moveTo(at(0.455f, 0.735f).x, at(0.455f, 0.735f).y); lineTo(at(0.545f, 0.735f).x, at(0.545f, 0.735f).y)
                lineTo(at(0.5f, 0.81f).x, at(0.5f, 0.81f).y); close()
            }
            drawPath(arrow, Color.Black.copy(alpha = 0.18f))
            drawPath(arrow, Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.30f), Color.Transparent), at(0f, 0.735f).y, at(0f, 0.765f).y))
            drawPath(arrow, Shine, style = Stroke(b.width * 0.004f))
        },
        back = { b ->
            // El dorso se ve en espejo: lo que en el original queda a la derecha se dibuja a la izquierda.
            fun at(x: Float, y: Float) = Offset(b.left + b.width * (1f - x), b.top + b.height * y)
            fun part(l: Float, t: Float, r: Float, bottom: Float) = b.part(1f - r, t, 1f - l, bottom)
            // Marco liso a los lados y arriba.
            for (x in listOf(0.04f, 0.96f)) {
                drawLine(Shade, at(x, 0.04f), at(x, 0.81f), b.width * 0.004f)
                drawLine(Shine, at(x - 0.004f, 0.04f), at(x - 0.004f, 0.81f), b.width * 0.0025f)
            }
            drawLine(Shade, at(0.04f, 0.04f), at(0.628f, 0.04f), b.height * 0.004f)
            drawLine(Shine, at(0.04f, 0.044f), at(0.628f, 0.044f), b.height * 0.0025f)
            // Arriba a la derecha asoma el canal de agarre del frente, con cuatro estrías.
            val grip = part(0.628f, 0f, 0.843f, 0.131f)
            well(grip, b.width * 0.006f, depth = 0.16f)
            ridgesH(part(0.636f, 0.012f, 0.835f, 0.126f), 4)
            // Tres tornillos: uno en medio y dos donde el cuerpo se estrecha.
            screw(at(0.50f, 0.44f), b.width * 0.018f)
            for (x in listOf(0.058f, 0.942f)) screw(at(x, 0.755f), b.width * 0.018f)
            // Placa de advertencia, con renglones grabados en vez de texto: el título subrayado y
            // los avisos alineados a la izquierda.
            val plate = part(0.164f, 0.485f, 0.836f, 0.72f)
            well(plate, b.width * 0.008f, depth = 0.12f)
            val ink = Color.White.copy(alpha = 0.16f)
            drawLine(ink, at(0.42f, 0.515f), at(0.58f, 0.515f), b.height * 0.018f)
            drawLine(ink, at(0.38f, 0.54f), at(0.62f, 0.54f), b.height * 0.004f)
            for ((y, end) in listOf(0.567f to 0.80f, 0.601f to 0.59f, 0.635f to 0.77f, 0.661f to 0.72f)) {
                drawLine(ink, at(0.21f, y), at(end, y), b.height * 0.010f)
            }
            drawLine(ink, at(0.40f, 0.693f), at(0.60f, 0.693f), b.height * 0.010f)
            // Abajo, la placa del fabricante, con dos renglones tenues.
            val foot = part(0.289f, 0.80f, 0.714f, 0.92f)
            well(foot, b.width * 0.006f, depth = 0.08f)
            val faint = Color.White.copy(alpha = 0.10f)
            drawLine(faint, at(0.37f, 0.837f), at(0.52f, 0.837f), b.height * 0.014f)
            drawLine(faint, at(0.33f, 0.885f), at(0.69f, 0.885f), b.height * 0.008f)
        },
    ),
    "snes" to Cartridge(
        // El europeo y japonés, medido y con el gris de las fotos de ScreenScraper: así no se nota qué
        // juegos tienen foto y cuáles van dibujados.
        deep = 0.138f, aspect = 1.453f, color = Color(0xFFA59EA5), label = Rect(0.0695f, 0.049f, 0.9305f, 0.480f), radius = 0.02f,
        exact = true,
        // Con las cinco muescas de agarre en cada costado.
        outline = { b ->
            var body = rounded(b, b.width * 0.028f, b.width * 0.028f, b.width * 0.014f)
            for (n in 0 until 5) for (x in listOf(-0.005f, 0.995f)) {
                val y = 0.071f + n * 0.0468f
                body = minus(body, rounded(b.part(x, y, x + 0.010f, y + 0.023f), b.width * 0.003f))
            }
            body
        },
        details = { b, _ -> superNesFace(b) },
        back = { b ->
            // El dorso se ve en espejo: se dibuja con las medidas tomadas mirándolo por detrás.
            fun at(x: Float, y: Float) = Offset(b.left + b.width * (1f - x), b.top + b.height * y)
            fun part(l: Float, t: Float, r: Float, bottom: Float) = b.part(1f - r, t, 1f - l, bottom)
            // Panel central entre las dos columnas, con estrías finas; encima, la placa y la pegatina, lisas.
            val panel = part(0.20f, 0f, 0.80f, 1f)
            val plate = part(0.35f, 0.125f, 0.64f, 0.345f)
            val sticker = part(0.235f, 0.55f, 0.755f, 0.92f)
            val smooth = plus(rounded(plate, b.width * 0.02f), rounded(sticker, b.width * 0.008f))
            clipPath(minus(Path().apply { addRect(panel) }, smooth)) {
                for (n in 0 until 46) {
                    val y = (n + 0.5f) / 46f
                    drawLine(Color.Black.copy(alpha = 0.12f), at(0.20f, y), at(0.80f, y), b.height * 0.006f)
                }
            }
            for (x in listOf(0.20f, 0.80f)) {
                drawLine(Shade, at(x, 0f), at(x, 1f), b.width * 0.005f)
                drawLine(Shine, at(x, 0f) + Offset(b.width * 0.005f, 0f), at(x, 1f) + Offset(b.width * 0.005f, 0f), b.width * 0.003f)
            }
            // Las ranuras del costado, que también asoman por detrás.
            ridgesH(part(0.045f, 0.16f, 0.075f, 0.31f), 5)
            ridgesH(part(0.925f, 0.16f, 0.955f, 0.31f), 5)
            // Placa de arriba: un óvalo vacío y un renglón.
            well(plate, b.width * 0.02f, depth = 0.08f)
            val oval = part(0.40f, 0.165f, 0.59f, 0.245f)
            drawRoundRect(Shine, oval.topLeft, oval.size, CornerRadius(oval.height / 2), style = Stroke(b.width * 0.004f))
            val ink = Color.White.copy(alpha = 0.16f)
            drawLine(ink, at(0.41f, 0.29f), at(0.58f, 0.29f), b.height * 0.010f)
            // Pegatina de advertencia hacia los contactos: renglones en vez de texto, alineados a la izquierda.
            well(sticker, b.width * 0.008f, depth = 0.10f)
            drawLine(ink, at(0.27f, 0.60f), at(0.42f, 0.60f), b.height * 0.026f)
            for ((y, end) in listOf(0.665f to 0.66f, 0.715f to 0.69f, 0.765f to 0.71f, 0.815f to 0.64f)) {
                drawLine(ink, at(0.29f, y), at(end, y), b.height * 0.013f)
            }
            drawLine(ink, at(0.27f, 0.875f), at(0.50f, 0.875f), b.height * 0.011f)
            // Los agujeros de los tornillos, abajo en cada columna.
            for (x in listOf(0.10f, 0.90f)) {
                val hole = at(x, 0.90f)
                drawCircle(Color.Black.copy(alpha = 0.40f), b.width * 0.011f, hole)
                drawCircle(Shine, b.width * 0.011f, hole, style = Stroke(b.width * 0.003f))
            }
        },
    ),
    "n64" to Cartridge(
        // Medidas del original: 116 × 76 mm y 18 de grueso. El lomo de arriba es un arco suave y las
        // alas de los costados se curvan hacia atrás: por delante, cantos laterales muy redondos.
        deep = 0.155f, aspect = 1.50f, color = Color(0xFF9C9DA1), label = Rect(0.252f, 0.088f, 0.748f, 0.915f), radius = 0.05f,
        bevel = Rect(0.050f, 0.016f, 0.050f, 0.008f),
        outline = ::n64Outline,
        details = { b, _ ->
            fun at(x: Float, y: Float) = Offset(b.left + b.width * x, b.top + b.height * y)
            // Las alas, que se van hacia atrás: más oscuras cuanto más afuera.
            val left = b.part(0f, 0f, 0.195f, 1f)
            drawRect(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.20f), Color.Transparent), left.left, left.right), left.topLeft, left.size)
            val right = b.part(0.805f, 0f, 1f, 1f)
            drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.20f)), right.left, right.right), right.topLeft, right.size)
            // Juntas del panel central con cada ala, de arriba abajo.
            for (x in listOf(0.195f, 0.805f)) {
                drawLine(Shade, at(x, 0f), at(x, 1f), b.width * 0.005f)
                drawLine(Shine, at(x + 0.005f, 0f), at(x + 0.005f, 1f), b.width * 0.003f)
            }
            // Abajo en cada ala, el escalón de la guía: una esquina rebajada en L.
            for ((from, to) in listOf(0f to 0.062f, 0.938f to 1f)) {
                val step = b.part(from, 0.735f, to, 1f)
                drawRect(Color.Black.copy(alpha = 0.10f), step.topLeft, step.size)
                val edge = if (from == 0f) 0.062f else 0.938f
                drawLine(Shade, at(edge, 0.735f), at(edge, 1f), b.width * 0.004f)
                drawLine(Shade, at(from, 0.735f), at(to, 0.735f), b.height * 0.006f)
                drawLine(Shine, at(from, 0.741f), at(to, 0.741f), b.height * 0.004f)
            }
        },
        back = { b ->
            // El dorso se ve en espejo: se dibuja con las medidas tomadas mirándolo por detrás.
            fun at(x: Float, y: Float) = Offset(b.left + b.width * (1f - x), b.top + b.height * y)
            // Juntas del molde desde el lomo hasta la pegatina, y las del hueco de los contactos.
            for (x in listOf(0.233f, 0.767f)) {
                drawLine(Shade, at(x, 0.02f), at(x, 0.26f), b.width * 0.004f)
                drawLine(Shine, at(x + 0.004f, 0.02f), at(x + 0.004f, 0.26f), b.width * 0.0025f)
            }
            for (x in listOf(0.20f, 0.80f)) {
                drawLine(Shade, at(x, 0.76f), at(x, 1f), b.width * 0.004f)
                drawLine(Shine, at(x + 0.004f, 0.76f), at(x + 0.004f, 1f), b.width * 0.0025f)
            }
            // Arriba, el óvalo grabado (sin letras) entre los dos tornillos.
            val oval = b.part(0.387f, 0.085f, 0.613f, 0.175f)
            drawRoundRect(Shade, oval.topLeft, oval.size, CornerRadius(oval.height / 2), style = Stroke(b.width * 0.006f))
            drawRoundRect(Shine, oval.topLeft + Offset(0f, b.height * 0.006f), oval.size, CornerRadius(oval.height / 2), style = Stroke(b.width * 0.003f))
            for (x in listOf(0.235f, 0.765f)) screw(at(x, 0.11f), b.width * 0.016f)
            // Pegatina de advertencia gris oscuro, con renglones en vez de texto.
            val sticker = b.part(0.16f, 0.27f, 0.84f, 0.755f)
            well(sticker.inflate(b.width * 0.006f), b.width * 0.016f, depth = 0.10f)
            drawRoundRect(Color(0xFF55575D), sticker.topLeft, sticker.size, CornerRadius(b.width * 0.012f))
            val ink = Color.White.copy(alpha = 0.30f)
            drawLine(ink, at(0.20f, 0.33f), at(0.34f, 0.33f), b.height * 0.032f)
            drawLine(ink, at(0.43f, 0.31f), at(0.60f, 0.31f), b.height * 0.010f)
            drawLine(ink, at(0.43f, 0.345f), at(0.58f, 0.345f), b.height * 0.010f)
            drawLine(ink, at(0.70f, 0.31f), at(0.80f, 0.31f), b.height * 0.012f)
            for ((y, end) in listOf(0.42f to 0.66f, 0.45f to 0.70f, 0.48f to 0.78f, 0.53f to 0.68f, 0.56f to 0.80f, 0.59f to 0.74f, 0.645f to 0.62f, 0.675f to 0.70f, 0.705f to 0.58f)) {
                drawLine(Color.White.copy(alpha = 0.20f), at(0.20f, y), at(end, y), b.height * 0.008f)
            }
            // Abajo, el hueco de los contactos entre los dos pies, con el borde dorado de la placa.
            val slot = b.part(0.20f, 0.83f, 0.80f, 1f)
            drawRect(Color.Black.copy(alpha = 0.22f), slot.topLeft, slot.size)
            drawRect(
                Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.40f), Color.Transparent), slot.top, slot.top + b.height * 0.04f),
                slot.topLeft, Size(slot.width, b.height * 0.04f),
            )
            val gold = b.part(0.235f, 0.955f, 0.765f, 0.99f)
            drawRect(Color(0xFFB8913E), gold.topLeft, gold.size)
            drawRect(Color.Black.copy(alpha = 0.25f), gold.topLeft, Size(gold.width, gold.height * 0.35f))
            // Los pies: un rebaje en cada uno, con su muesca.
            for ((l, r) in listOf(0.07f to 0.165f, 0.835f to 0.93f)) {
                well(b.part(l, 0.82f, r, 0.955f), b.width * 0.006f, depth = 0.14f)
                well(b.part(l + 0.02f, 0.92f, r - 0.02f, 0.955f), b.width * 0.003f, depth = 0.20f)
            }
        },
    ),
    "switch" to switchCard(two = false),
    "switch2" to switchCard(two = true),
    "nds" to Cartridge(
        // Medidas del original: 33 × 35 mm y 3,8 de grueso. Etiqueta centrada en un
        // marco rebajado; cantos rectos y la esquina de abajo a la izquierda redonda. La muesca, solo detrás.
        deep = 0.11f, aspect = 0.94f, color = Color(0xFF3A3B3F), label = Rect(0.09f, 0.049f, 0.91f, 0.856f), radius = 0.02f, cut = 0.055f,
        outline = ::ndsOutline,
        details = { b, _ ->
            // Marco rebajado de la etiqueta, con el mismo margen alrededor.
            well(b.part(0.07f, 0.03f, 0.93f, 0.875f), b.width * 0.022f, depth = 0.10f, cut = b.width * 0.068f)
            // Junta de las dos mitades a lo largo del canto izquierdo, que acaba en un escalón sobre la esquina redonda.
            val seamX = b.left + b.width * 0.016f
            drawLine(Shade, Offset(seamX, b.top + b.height * 0.012f), Offset(seamX, b.top + b.height * 0.93f), b.width * 0.006f)
            drawLine(Shine, Offset(seamX + b.width * 0.006f, b.top + b.height * 0.012f), Offset(seamX + b.width * 0.006f, b.top + b.height * 0.93f), b.width * 0.003f)
            drawLine(Shade, Offset(b.left, b.top + b.height * 0.93f), Offset(seamX, b.top + b.height * 0.93f), b.height * 0.006f)
            arrow(b.part(0.475f, 0.905f, 0.525f, 0.935f))
        },
        back = { b ->
            // El dorso se ve en espejo: se dibuja con las medidas tomadas mirándolo por detrás.
            fun x(f: Float) = b.left + b.width * (1f - f)
            fun y(f: Float) = b.top + b.height * f
            fun box(l: Float, t: Float, r: Float, bt: Float) = Rect(x(r), y(t), x(l), y(bt))
            // Panel rebajado de arriba, con el óvalo grabado (sin letras) y dos renglones en relieve.
            well(box(0.077f, 0.061f, 0.89f, 0.61f), b.width * 0.03f, depth = 0.08f)
            val oval = box(0.26f, 0.205f, 0.72f, 0.30f)
            drawRoundRect(Shade, oval.topLeft, oval.size, CornerRadius(oval.height / 2), style = Stroke(b.width * 0.010f))
            drawRoundRect(Shine, oval.topLeft + Offset(0f, b.height * 0.008f), oval.size, CornerRadius(oval.height / 2), style = Stroke(b.width * 0.004f))
            drawLine(Shade, Offset(x(0.17f), y(0.375f)), Offset(x(0.82f), y(0.375f)), b.height * 0.028f)
            drawLine(Color.Black.copy(alpha = 0.45f), Offset(x(0.24f), y(0.445f)), Offset(x(0.74f), y(0.445f)), b.height * 0.022f)
            // La muesca del costado, abierta al canto, y el escalón que deja debajo.
            val notch = box(0.962f, 0.515f, 1f, 0.625f)
            drawRect(Color.Black.copy(alpha = 0.55f), notch.topLeft, notch.size)
            drawLine(Shine, Offset(notch.left, notch.top), Offset(notch.left, notch.bottom), b.width * 0.004f)
            drawLine(Shade, Offset(x(0.975f), y(0.625f)), Offset(x(0.975f), y(0.96f)), b.width * 0.006f)
            // Ventana de los contactos: tira verde, dieciséis pistas doradas y las costillas hasta el borde.
            val win = box(0.07f, 0.706f, 0.86f, 1f)
            drawRect(Color.Black.copy(alpha = 0.55f), win.topLeft, win.size)
            val pads = 16
            val step = win.width / pads
            for (i in 0 until pads) {
                val l = win.left + step * i + step * 0.22f
                val r = win.left + step * (i + 1) - step * 0.08f
                drawRect(Color(0xFF2E8C55), Offset(l, y(0.72f)), Size(r - l, b.height * 0.028f))
                drawRect(Color(0xFFB07A2E), Offset(l, y(0.748f)), Size(r - l, b.height * 0.167f))
                drawRect(Color(0xFF9AA5A0), Offset(l, y(0.915f)), Size(r - l, b.height * 0.035f))
            }
            for (i in 0..pads) {
                val at = win.left + step * i + step * 0.07f
                drawLine(lerp(Color(0xFF3A3B3F), Color.Black, 0.25f), Offset(at, win.top), Offset(at, win.bottom), step * 0.22f)
                drawLine(Shine, Offset(at - step * 0.08f, win.top), Offset(at - step * 0.08f, win.bottom), step * 0.05f)
            }
            drawRect(
                Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.5f), Color.Transparent), win.top, win.top + b.height * 0.025f),
                win.topLeft, Size(win.width, b.height * 0.025f),
            )
        },
    ),
    "megadrive" to megaDrive(false),
    "sega32x" to megaDrive(true),
    "mastersystem" to Cartridge(
        // Medidas del original: unos 133 × 86 mm. Arriba, la franja roja cuadriculada con el título;
        // debajo, tres estrías de lado a lado y la mitad de abajo, algo más estrecha, con la etiqueta.
        aspect = 1.557f, color = Color(0xFF16181B), label = Rect(0.06f, 0.37f, 0.94f, 0.93f), radius = 0.012f,
        title = Rect(0.07f, 0.03f, 0.93f, 0.205f), crop = true, realOnTitle = Rect(0.022f, 0.017f, 0.978f, 0.218f),
        outline = { b ->
            plus(
                rounded(b.part(0f, 0f, 1f, 0.34f), b.width * 0.008f, b.width * 0.008f, 0f),
                rounded(b.part(0.007f, 0.32f, 0.993f, 1f), 0f, 0f, b.width * 0.014f),
            )
        },
        details = { b, _ ->
            // Franja roja cuadriculada, donde va escrito el título.
            val strip = b.part(0.022f, 0.017f, 0.978f, 0.218f)
            drawRect(Color(0xFFC4161C), strip.topLeft, strip.size)
            val line = Color.Black.copy(alpha = 0.55f)
            for (i in 1 until 36) {
                val x = strip.left + strip.width * i / 36
                drawLine(line, Offset(x, strip.top), Offset(x, strip.bottom), b.width * 0.0018f)
            }
            for (i in 1 until 5) {
                val y = strip.top + strip.height * i / 5
                drawLine(line, Offset(strip.left, y), Offset(strip.right, y), b.width * 0.0018f)
            }
            drawRect(Color.Black.copy(alpha = 0.5f), strip.topLeft, strip.size, style = Stroke(b.width * 0.003f))
            // Tres estrías de lado a lado y la junta con la mitad de abajo.
            for (y in listOf(0.256f, 0.281f, 0.306f)) seam(b, y)
            seam(b, 0.335f, 0.007f, 0.993f)
        },
        back = { b ->
            // El dorso se ve en espejo: se dibuja con las medidas tomadas mirándolo por detrás.
            fun x(f: Float) = b.left + b.width * (1f - f)
            fun y(f: Float) = b.top + b.height * f
            fun at(fx: Float, fy: Float) = Offset(x(fx), y(fy))
            fun box(l: Float, t: Float, r: Float, bt: Float) = Rect(x(r), y(t), x(l), y(bt))
            // La tapa de detrás, más estrecha: a los lados quedan las guías, con las estrías.
            for ((l, r) in listOf(0f to 0.072f, 0.94f to 1f)) {
                val rail = box(l, 0.12f, r, 1f)
                drawRect(Color.Black.copy(alpha = 0.30f), rail.topLeft, rail.size)
                for (fy in listOf(0.26f, 0.285f, 0.31f)) drawLine(Shade, at(l, fy), at(r, fy), b.height * 0.008f)
            }
            for (f in listOf(0.072f, 0.94f)) drawLine(Shine, at(f, 0.12f), at(f, 1f), b.width * 0.004f)
            drawLine(Shade, at(0f, 0.12f), at(1f, 0.12f), b.height * 0.008f)
            // Rótulos grabados (sin letras) y la pegatina oscura con renglones.
            drawLine(Shade, at(0.42f, 0.235f), at(0.58f, 0.235f), b.height * 0.05f)
            drawLine(Shade, at(0.69f, 0.235f), at(0.90f, 0.235f), b.height * 0.022f)
            val sticker = box(0.18f, 0.32f, 0.82f, 0.68f)
            drawRect(Color(0xFF2A2E31), sticker.topLeft, sticker.size)
            drawRect(Color.White.copy(alpha = 0.10f), sticker.topLeft, sticker.size, style = Stroke(b.width * 0.003f))
            val ink = Color.White.copy(alpha = 0.55f)
            drawLine(ink, at(0.39f, 0.38f), at(0.61f, 0.38f), b.height * 0.03f)
            drawLine(ink, at(0.31f, 0.44f), at(0.69f, 0.44f), b.height * 0.026f)
            drawLine(ink, at(0.29f, 0.465f), at(0.71f, 0.465f), b.height * 0.004f)
            drawLine(ink, at(0.45f, 0.50f), at(0.55f, 0.50f), b.height * 0.018f)
            for ((fy, end) in listOf(0.54f to 0.74f, 0.575f to 0.72f, 0.61f to 0.75f, 0.645f to 0.60f)) {
                drawLine(Color.White.copy(alpha = 0.40f), at(0.26f, fy), at(end, fy), b.height * 0.014f)
            }
            for (f in listOf(0.13f, 0.87f)) screw(at(f, 0.50f), b.width * 0.018f)
        },
    ),
    "gamegear" to Cartridge(
        aspect = 0.986f, color = Color(0xFF2A2D31), label = Rect(0.098f, 0.185f, 0.902f, 0.78f), radius = 0.035f,
        // Cabeza algo más ancha que el cuerpo: sobresale un pelo por los lados hasta el escalón.
        outline = { b -> plus(rounded(b.part(0f, 0f, 1f, 0.415f), b.width * 0.04f, b.width * 0.04f, 0f, 0f), rounded(b.part(0.006f, 0.40f, 0.994f, 1f), 0f, 0f, b.width * 0.03f, b.width * 0.03f)) },
        details = { b, _ ->
            fun at(fx: Float, fy: Float) = Offset(b.left + b.width * fx, b.top + b.height * fy)
            // Cabeza en relieve, de canto a canto, que acaba en un escalón a los lados.
            drawPath(rounded(b.part(0f, 0f, 1f, 0.415f), b.width * 0.04f, b.width * 0.04f, 0f, 0f), Color.White.copy(alpha = 0.035f))
            for (f in listOf(0f to 0.10f, 0.90f to 1f)) {
                drawLine(Shade, at(f.first, 0.418f), at(f.second, 0.418f), b.height * 0.012f)
                drawLine(Shine, at(f.first, 0.409f), at(f.second, 0.409f), b.height * 0.004f)
            }
            // Rejilla de puntos en el canto de arriba.
            for (i in 0 until 12) drawCircle(Shade, b.width * 0.0035f, at(0.39f + 0.0209f * i, 0.012f))
            // Hueco de la etiqueta.
            well(b.part(0.082f, 0.172f, 0.918f, 0.80f), b.width * 0.05f, depth = 0.24f)
            // Visera en U, en relieve, que abraza la parte de arriba de la etiqueta.
            val outer = rounded(b.part(0.045f, 0.093f, 0.955f, 0.415f), b.width * 0.14f, b.width * 0.14f, 0f, 0f)
            val inner = rounded(b.part(0.098f, 0.172f, 0.902f, 0.50f), b.width * 0.075f, b.width * 0.075f, 0f, 0f)
            val visor = minus(outer, inner)
            drawPath(visor, Color.White.copy(alpha = 0.045f))
            drawPath(outer, Shine, style = Stroke(b.width * 0.006f))
            drawPath(inner, Shade, style = Stroke(b.width * 0.012f))
            // Dos ranuras en la visera.
            for (fy in listOf(0.118f, 0.146f)) {
                drawLine(Color.Black.copy(alpha = 0.5f), at(0.26f, fy), at(0.745f, fy), b.height * 0.017f, cap = StrokeCap.Round)
                drawLine(Shine, at(0.26f, fy + 0.011f), at(0.745f, fy + 0.011f), b.height * 0.004f, cap = StrokeCap.Round)
            }
            // Placa ovalada del rótulo, hundida, con el rótulo en relieve (sin letras).
            val plate = b.part(0.305f, 0.84f, 0.705f, 0.935f)
            well(plate, plate.height / 2, depth = 0.3f)
            drawRoundRect(Shine, plate.topLeft, plate.size, CornerRadius(plate.height / 2), style = Stroke(b.width * 0.005f))
            drawLine(Color.White.copy(alpha = 0.07f), at(0.405f, 0.888f), at(0.605f, 0.888f), b.height * 0.036f, cap = StrokeCap.Round)
            drawLine(Shade, at(0.405f, 0.909f), at(0.605f, 0.909f), b.height * 0.006f, cap = StrokeCap.Round)
        },
    ),
    "tg16" to Cartridge(
        deep = 0.035f, aspect = 0.631f, color = Color(0xFFDCD9CF), label = Rect(0.04f, 0.417f, 0.96f, 0.908f), radius = 0.012f,
        outline = { b -> rounded(b, b.width * 0.035f) },
        details = { b, _ ->
            fun at(fx: Float, fy: Float) = Offset(b.left + b.width * fx, b.top + b.height * fy)
            // Tarjeta fina de metal claro: cuadro negro arriba con la fila de contactos dorados dentro.
            val panel = b.part(0.035f, 0.019f, 0.965f, 0.398f)
            drawRect(Color(0xFF141416), panel.topLeft, panel.size)
            drawRect(Shade, panel.topLeft, panel.size, style = Stroke(b.width * 0.006f))
            val contacts = b.part(0.055f, 0.026f, 0.945f, 0.072f)
            drawRect(Color(0xFF6B5320), contacts.topLeft, contacts.size)
            val n = 38
            val gap = contacts.width / n
            for (i in 0 until n) {
                drawRect(Color(0xFFD7B455), Offset(contacts.left + gap * i + gap * 0.18f, contacts.top), Size(gap * 0.64f, contacts.height))
            }
            // Pestaña en trapecio de abajo, en relieve, con sus rayas.
            val tab = Path().apply {
                moveTo(at(0.36f, 0.99f).x, at(0.36f, 0.99f).y); lineTo(at(0.41f, 0.937f).x, at(0.41f, 0.937f).y)
                lineTo(at(0.59f, 0.937f).x, at(0.59f, 0.937f).y); lineTo(at(0.64f, 0.99f).x, at(0.64f, 0.99f).y); close()
            }
            drawPath(tab, Color.White.copy(alpha = 0.25f))
            drawPath(tab, Shade, style = Stroke(b.width * 0.005f))
            for (fy in listOf(0.955f, 0.97f)) drawLine(Shade, at(0.40f, fy), at(0.60f, fy), b.height * 0.002f)
        },
    ),
    "ngpc" to Cartridge(
        aspect = 1.188f, color = Color(0xFF55575C), label = Rect(0.107f, 0.194f, 0.911f, 0.697f), radius = 0.017f,
        // Tarjeta fina: solo la cabeza estriada abulta, con el canto de arriba redondeado.
        deep = 0.075f, raised = ::ngpHead, rise = 0.6f, liftDetails = true,
        outline = { b -> rounded(b, b.width * 0.045f, b.width * 0.045f, b.width * 0.02f) },
        details = { b, _ ->
            fun at(fx: Float, fy: Float) = Offset(b.left + b.width * fx, b.top + b.height * fy)
            // Cabeza en relieve: bloque estriado entre dos postes lisos, con su escalón sobre el cuerpo.
            drawRect(
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Transparent, Color.Black.copy(alpha = 0.10f)), b.top, b.top + b.height * 0.155f),
                b.topLeft, Size(b.width, b.height * 0.155f),
            )
            ridgesH(b.part(0.085f, 0.025f, 0.915f, 0.14f), 6)
            for (f in listOf(0.078f, 0.922f)) {
                drawLine(Shade, at(f, 0.01f), at(f, 0.155f), b.width * 0.006f)
                drawLine(Shine, at(f + 0.006f, 0.01f), at(f + 0.006f, 0.155f), b.width * 0.002f)
            }
            drawLine(Color.Black.copy(alpha = 0.45f), at(0f, 0.158f), at(1f, 0.158f), b.height * 0.012f)
            drawLine(Shine, at(0f, 0.169f), at(1f, 0.169f), b.height * 0.003f)
            // Hueco de la etiqueta.
            well(b.part(0.095f, 0.18f, 0.923f, 0.712f), b.width * 0.022f, depth = 0.18f)
            // Junta del pie.
            drawLine(Color.Black.copy(alpha = 0.5f), at(0f, 0.748f), at(1f, 0.748f), b.height * 0.010f)
            drawLine(Shine, at(0f, 0.759f), at(1f, 0.759f), b.height * 0.003f)
            // Placas en relieve del pie (sin letras) y la flecha hacia abajo.
            for (plate in listOf(b.part(0.08f, 0.84f, 0.35f, 0.955f), b.part(0.645f, 0.84f, 0.92f, 0.955f))) {
                drawRoundRect(Color.White.copy(alpha = 0.04f), plate.topLeft, plate.size, CornerRadius(b.width * 0.008f))
                drawRoundRect(Shade, plate.topLeft, plate.size, CornerRadius(b.width * 0.008f), style = Stroke(b.width * 0.006f))
                drawLine(Shine, Offset(plate.left, plate.top), Offset(plate.right, plate.top), b.height * 0.003f)
            }
            drawLine(Color.White.copy(alpha = 0.07f), at(0.12f, 0.897f), at(0.31f, 0.897f), b.height * 0.05f, cap = StrokeCap.Round)
            drawLine(Color.White.copy(alpha = 0.06f), at(0.68f, 0.912f), at(0.885f, 0.912f), b.height * 0.02f, cap = StrokeCap.Round)
            val tip = Path().apply {
                moveTo(at(0.427f, 0.845f).x, at(0.427f, 0.845f).y); lineTo(at(0.573f, 0.845f).x, at(0.573f, 0.845f).y)
                lineTo(at(0.5f, 0.94f).x, at(0.5f, 0.94f).y); close()
            }
            drawPath(tip, Color.Black.copy(alpha = 0.28f))
            drawPath(tip, Shine, style = Stroke(b.width * 0.004f))
        },
    ),
    "neogeo" to Cartridge(
        // Calcado de las fotos de ScreenScraper, que usan todas la misma carcasa: mismas medidas, mismo negro mate
        // (más claro a la izquierda) y sin brillo de plástico, para que no se note qué juegos tienen foto.
        deep = 0.18f, aspect = 1.384f, color = Color(0xFF1D1D1D), label = Rect(0.270f, 0.005f, 0.7315f, 0.419f), radius = 0.006f,
        exact = true,
        outline = { b -> neoGeoShape(b) },
        details = { b, _ ->
            fun at(fx: Float, fy: Float) = Offset(b.left + b.width * fx, b.top + b.height * fy)
            clipPath(neoGeoShape(b)) {
                // La luz de la foto: de gris oscuro a la izquierda a casi negro a la derecha.
                drawRect(
                    Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.06f), Color.Transparent, Color.Black.copy(alpha = 0.5f)), b.left, b.right),
                    b.topLeft, b.size,
                )
                // Banda estriada de abajo, hasta el canto, en cuatro tramos.
                val band = b.part(0f, 0.795f, 1f, 1f)
                drawRect(Color.Black.copy(alpha = 0.28f), band.topLeft, band.size)
                val gap = band.height / 7
                for (n in 0 until 7) {
                    val y = band.top + gap * (n + 0.3f)
                    drawLine(Color.White.copy(alpha = 0.10f), Offset(b.left, y), Offset(b.right, y), gap * 0.3f)
                    drawLine(Color.Black.copy(alpha = 0.45f), Offset(b.left, y + gap * 0.4f), Offset(b.right, y + gap * 0.4f), gap * 0.3f)
                }
                for (f in listOf(0.127f, 0.5f, 0.873f)) {
                    drawLine(Color.Black.copy(alpha = 0.5f), at(f, 0.795f), at(f, 1f), b.width * 0.006f)
                    drawLine(Color.White.copy(alpha = 0.07f), at(f + 0.005f, 0.795f), at(f + 0.005f, 1f), b.width * 0.002f)
                }
            }
        },
    ),
    "cps" to CPS2,
    "cps2" to CPS2,
    "cps1" to cpsBox(Color(0xFF14B877)),
    "cps3" to Cartridge(
        // Cartucho negro de CPS-3: la pegatina casi de lado a lado, estrías de agarre en los costados
        // y, abajo, la lengüeta del conector algo más estrecha.
        deep = 0.12f, aspect = 2.04f, color = Color(0xFF1E1F22), label = Rect(0.095f, 0.14f, 0.92f, 0.88f), radius = 0.008f, crop = true,
        outline = { b -> plus(rounded(b.part(0f, 0f, 1f, 0.968f), b.width * 0.028f, b.width * 0.028f, b.width * 0.012f), Path().apply { addRect(b.part(0.163f, 0.95f, 0.86f, 1f)) }) },
        details = { b, _ ->
            fun at(fx: Float, fy: Float) = Offset(b.left + b.width * fx, b.top + b.height * fy)
            for (l in listOf(0.012f, 0.958f)) ridgesH(b.part(l, 0.19f, l + 0.03f, 0.40f), 4)
            // Franja de abajo y la lengüeta del conector, en sombra.
            drawLine(Shade, at(0.02f, 0.935f), at(0.98f, 0.935f), b.height * 0.006f)
            drawRect(Color.Black.copy(alpha = 0.35f), b.part(0.163f, 0.968f, 0.86f, 1f).topLeft, b.part(0.163f, 0.968f, 0.86f, 1f).size)
        },
        back = { b ->
            // El dorso se ve en espejo: lo que en el original queda a la derecha se dibuja a la izquierda.
            fun at(x: Float, y: Float) = Offset(b.left + b.width * (1f - x), b.top + b.height * y)
            fun box(l: Float, t: Float, r: Float, bottom: Float) = b.part(1f - r, t, 1f - l, bottom)
            // Asa redondeada arriba, en relieve.
            val grip = box(0.11f, 0.04f, 0.89f, 0.35f)
            drawRoundRect(Color.White.copy(alpha = 0.05f), grip.topLeft, grip.size, CornerRadius(grip.height / 2))
            drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Transparent, Color.Black.copy(alpha = 0.25f)), grip.top, grip.bottom), grip.topLeft, grip.size, CornerRadius(grip.height / 2))
            drawRoundRect(Shade, grip.topLeft, grip.size, CornerRadius(grip.height / 2), style = Stroke(b.width * 0.004f))
            for (l in listOf(0.012f, 0.958f)) ridgesH(box(l, 0.10f, l + 0.03f, 0.28f), 4)
            // Pegatina de aviso: franja de cabecera más intensa y renglones.
            val sticker = box(0.10f, 0.40f, 0.93f, 0.72f)
            drawRect(Color(0xFFF3E27A), sticker.topLeft, sticker.size)
            val head = box(0.10f, 0.40f, 0.93f, 0.475f)
            drawRect(Color(0xFFE9B92C), head.topLeft, head.size)
            drawLine(Color.White.copy(alpha = 0.85f), at(0.12f, 0.437f), at(0.24f, 0.437f), b.height * 0.03f)
            val ink = Color(0xFFB58A1C)
            for ((fy, end) in listOf(0.52f to 0.60f, 0.56f to 0.74f, 0.60f to 0.52f, 0.64f to 0.80f, 0.68f to 0.78f)) {
                drawCircle(ink, b.height * 0.008f, at(0.125f, fy))
                drawLine(ink, at(0.14f, fy), at(end, fy), b.height * 0.012f)
            }
            // Riel de abajo y los dos tornillos.
            val rail = box(0.09f, 0.77f, 0.93f, 0.92f)
            drawRect(Color.Black.copy(alpha = 0.3f), rail.topLeft, rail.size)
            drawLine(Shine, Offset(rail.left, rail.top), Offset(rail.right, rail.top), b.height * 0.004f)
            for (x in listOf(0.04f, 0.955f)) screw(at(x, 0.86f), b.width * 0.014f)
        },
    ),
    // Naomi 2 usa el mismo cartucho.
    "naomi" to NAOMI,
    "naomi2" to NAOMI,
    "atomiswave" to Cartridge(
        // Caja roja casi cuadrada: la pegatina ocupa casi todo el frente dentro de un marco, con una
        // muesca en el canto de arriba y otra abajo, donde asoma la lengüeta de la tapa.
        deep = 0.12f, aspect = 1.077f, color = Color(0xFFD8262C), label = Rect(0.075f, 0.065f, 0.93f, 0.93f), radius = 0.01f, crop = true,
        outline = { b ->
            val body = rounded(b, b.width * 0.022f)
            val notch = Path().apply { addRect(b.part(0.60f, -0.01f, 0.80f, 0.022f)) }
            val foot = Path().apply { addRect(b.part(0.60f, 0.975f, 0.80f, 1.01f)) }
            minus(minus(body, notch), foot)
        },
        details = { b, _ ->
            fun at(fx: Float, fy: Float) = Offset(b.left + b.width * fx, b.top + b.height * fy)
            // Marco de la pegatina, un pelo por fuera de ella.
            val frame = b.part(0.052f, 0.045f, 0.952f, 0.952f)
            drawRoundRect(Shade, frame.topLeft, frame.size, CornerRadius(b.width * 0.016f), style = Stroke(b.width * 0.006f))
            drawRoundRect(Shine, Offset(frame.left - b.width * 0.004f, frame.top - b.width * 0.004f), frame.size, CornerRadius(b.width * 0.016f), style = Stroke(b.width * 0.003f))
            // Escalones de las muescas.
            for (fy in listOf(0.022f, 0.975f)) {
                drawLine(Shade, at(0.60f, fy), at(0.80f, fy), b.height * 0.006f)
                for (fx in listOf(0.60f, 0.80f)) drawLine(Shade, at(fx, if (fy < 0.5f) 0f else 0.975f), at(fx, if (fy < 0.5f) 0.022f else 1f), b.width * 0.004f)
            }
        },
    ),
    "arcade" to Cartridge(
        // Bartop: marquesina con el título, pantalla con la imagen y el panel de mandos.
        aspect = 0.92f, color = Color(0xFF22242A), label = Rect(0.135f, 0.255f, 0.865f, 0.775f), radius = 0.025f, crop = true,
        title = Rect(0.09f, 0.04f, 0.91f, 0.185f),
        outline = { b ->
            val panel = Path().apply {
                moveTo(b.left + b.width * 0.06f, b.top + b.height * 0.80f); lineTo(b.right - b.width * 0.06f, b.top + b.height * 0.80f)
                lineTo(b.right, b.top + b.height * 0.875f); lineTo(b.right, b.bottom - b.width * 0.02f)
                quadraticBezierTo(b.right, b.bottom, b.right - b.width * 0.02f, b.bottom); lineTo(b.left + b.width * 0.02f, b.bottom)
                quadraticBezierTo(b.left, b.bottom, b.left, b.bottom - b.width * 0.02f); lineTo(b.left, b.top + b.height * 0.875f); close()
            }
            plus(plus(rounded(b.part(0.02f, 0f, 0.98f, 0.225f), b.width * 0.03f), rounded(b.part(0.06f, 0.19f, 0.94f, 0.83f), b.width * 0.01f)), panel)
        },
        tinted = true,
        details = { b, accent ->
            // Marquesina iluminada con el color del sistema.
            val marquee = b.part(0.06f, 0.025f, 0.94f, 0.20f)
            drawRoundRect(
                Brush.verticalGradient(listOf(lerp(accent, Color.White, 0.30f), accent, lerp(accent, Color.Black, 0.45f)), marquee.top, marquee.bottom),
                marquee.topLeft, marquee.size, CornerRadius(b.width * 0.018f),
            )
            drawRoundRect(Color.Black.copy(alpha = 0.5f), marquee.topLeft, marquee.size, CornerRadius(b.width * 0.018f), style = Stroke(b.width * 0.006f))
            // Rejilla del altavoz entre la marquesina y la pantalla.
            for (i in 0 until 14) {
                drawCircle(Color.Black.copy(alpha = 0.55f), b.width * 0.0065f, Offset(b.left + b.width * (0.305f + i * 0.03f), b.top + b.height * 0.236f))
            }
            // Bisel de la pantalla, más oscuro que el mueble.
            val bezel = b.part(0.105f, 0.243f, 0.895f, 0.79f)
            drawRoundRect(Color.Black.copy(alpha = 0.45f), bezel.topLeft, bezel.size, CornerRadius(b.width * 0.03f))
            drawRoundRect(Shine, bezel.topLeft, bezel.size, CornerRadius(b.width * 0.03f), style = Stroke(b.width * 0.004f))
            // Perfiles de color en los cantos del mueble.
            drawRect(accent, Offset(b.left + b.width * 0.06f, b.top + b.height * 0.225f), Size(b.width * 0.02f, b.height * 0.575f))
            drawRect(accent, Offset(b.right - b.width * 0.08f, b.top + b.height * 0.225f), Size(b.width * 0.02f, b.height * 0.575f))
            // Panel: palanca a la izquierda y tres botones.
            drawRect(Color.White.copy(alpha = 0.05f), Offset(b.left, b.top + b.height * 0.80f), Size(b.width, b.height * 0.075f))
            seam(b, 0.875f)
            val panelY = b.top + b.height * 0.885f
            val ball = b.width * 0.038f
            val stick = b.left + b.width * 0.27f
            drawOval(Color.Black.copy(alpha = 0.5f), Offset(stick - ball * 1.1f, panelY - ball * 0.3f), Size(ball * 2.2f, ball * 0.9f))
            drawLine(Color(0xFF9A9CA3), Offset(stick, panelY + ball * 0.1f), Offset(stick, panelY - ball * 1.3f), ball * 0.45f)
            drawCircle(Color(0xFFD5232F), ball, Offset(stick, panelY - ball * 1.6f))
            drawCircle(Color.White.copy(alpha = 0.35f), ball * 0.3f, Offset(stick - ball * 0.3f, panelY - ball * 1.9f))
            listOf(Color(0xFFE9C434), Color(0xFF2F9BE0), Color(0xFF39B86B)).forEachIndexed { i, color ->
                val at = Offset(b.left + b.width * (0.54f + 0.11f * i), panelY - ball * 0.2f)
                drawOval(Color.Black.copy(alpha = 0.5f), Offset(at.x - ball * 1.05f, at.y - ball * 0.5f), Size(ball * 2.1f, ball * 1.25f))
                drawOval(color, Offset(at.x - ball * 0.85f, at.y - ball * 0.6f), Size(ball * 1.7f, ball * 0.95f))
                drawOval(Color.White.copy(alpha = 0.3f), Offset(at.x - ball * 0.5f, at.y - ball * 0.5f), Size(ball * 0.7f, ball * 0.3f))
            }
            // Botones de empezar (1P y 2P).
            for (fx in listOf(0.855f, 0.905f)) {
                val at = Offset(b.left + b.width * fx, b.top + b.height * 0.842f)
                drawOval(Color.Black.copy(alpha = 0.5f), Offset(at.x - ball * 0.5f, at.y - ball * 0.25f), Size(ball * 1.0f, ball * 0.6f))
                drawOval(Color(0xFFEDEDED), Offset(at.x - ball * 0.4f, at.y - ball * 0.3f), Size(ball * 0.8f, ball * 0.45f))
            }
            // Ranuras de las monedas, con su luz roja, en el frontal de abajo.
            for (fx in listOf(0.40f, 0.54f)) {
                val slot = b.part(fx, 0.925f, fx + 0.06f, 0.975f)
                drawRoundRect(Color(0xFF3A3C42), slot.topLeft, slot.size, CornerRadius(b.width * 0.006f))
                drawRect(Color(0xFFE0322F), Offset(slot.left + slot.width * 0.2f, slot.top + slot.height * 0.25f), Size(slot.width * 0.6f, slot.height * 0.18f))
                drawLine(Color.Black, Offset(slot.center.x, slot.top + slot.height * 0.55f), Offset(slot.center.x, slot.bottom - slot.height * 0.12f), b.width * 0.004f)
            }
        },
    ),
    "pico8" to Cartridge(
        aspect = 0.78f, color = Color(0xFFC2C3C7), label = Rect(0.10f, 0.075f, 0.90f, 0.70f), radius = 0.012f,
        outline = { b ->
            val cut = Path().apply {
                moveTo(b.left - 1f, b.top - 1f); lineTo(b.left + b.width * 0.10f, b.top - 1f); lineTo(b.left - 1f, b.top + b.width * 0.10f); close()
            }
            minus(rounded(b, b.width * 0.03f), cut)
        },
        details = { b, _ ->
            // Renglones del título y la paleta de la consola.
            drawRect(Color(0xFF5F574F), Offset(b.left + b.width * 0.10f, b.top + b.height * 0.765f), Size(b.width * 0.52f, b.height * 0.03f))
            drawRect(Color(0xFF83769C), Offset(b.left + b.width * 0.10f, b.top + b.height * 0.83f), Size(b.width * 0.36f, b.height * 0.03f))
            listOf(0xFFFF004D, 0xFFFFA300, 0xFFFFEC27, 0xFF00E436, 0xFF29ADFF).forEachIndexed { i, color ->
                drawRect(Color(color), Offset(b.left + b.width * (0.10f + 0.07f * i), b.top + b.height * 0.895f), Size(b.width * 0.055f, b.height * 0.042f))
            }
        },
    ),
).let { it + ("n3ds" to it.getValue("nds").dyed(Color(0xFFC6C8CB), Finish.Plain)) } // La 3DS: el mismo cartucho de DS, en gris claro.

/** Los mismos cartuchos ya girados, según se van pidiendo. */
private val TURNED = HashMap<String, Cartridge>()

/**
 * Cartuchos que salieron con la carcasa de otro color: sistemas, palabras del nombre del archivo
 * (en minúsculas y sin acentos) y color. [without] descarta ediciones que salieron con la corriente.
 */
private class Shell(val systems: Set<String>, words: String, val color: Color, without: String? = null, val finish: Finish = Finish.Plain) {
    val words = Regex("\\b($words)\\b")
    val without = without?.let { Regex("\\b($it)\\b") }
}

private val GB_IDS = setOf("gb", "gbc")
private val GBA_ID = setOf("gba")
private val BLACK_SHELL = Color(0xFF2A2B30)
private val CLEAR_SHELL = Color(0xFFC6CBCD)
private val WHITE_SHELL = Color(0xFFE4E4E0)
private val YELLOW_SHELL = Color(0xFFE2C024)

// El orden importa: gana la primera regla que encaja.
private val SHELLS = listOf(
    // Game Boy: en Japón los tres Pokémon salieron en gris.
    Shell(GB_IDS, "pokemon.*(red|roj[ao]|rouge|rote|rossa)", Color(0xFFCE161B), without = "japan"),
    Shell(GB_IDS, "pokemon.*(blue|azul|bleue?|blaue|blu)", Color(0xFF2748C6), without = "japan"),
    Shell(GB_IDS, "pokemon.*(yellow|amarill[ao]|jaune|gelbe|gialla)", Color(0xFFE3BE1E), without = "japan"),
    Shell(GB_IDS, "donkey kong land", Color(0xFFEBAA44)),
    Shell(GB_IDS, "game de hakken.*tamagotchi 2", YELLOW_SHELL),
    Shell(GB_IDS, "game de hakken.*osucchi", Color(0xFF8CC8E8)),
    Shell(GB_IDS, "game de hakken.*tamagotchi", WHITE_SHELL),
    Shell(GB_IDS, "purikura pocket", WHITE_SHELL),
    Shell(GB_IDS, "daikaijuu? monogatari.*miracle of the zone", BLACK_SHELL),
    // Game Boy Color: Oro y Plata eran de dos colores en Japón; se usa el del frente.
    Shell(GB_IDS, "pokemon.*(gold|oro|or|goldene)", Color(0xFF2B3A67), without = "usa|europe|spain|france|germany|italy|world"),
    Shell(GB_IDS, "pokemon.*(silver|plata|argent|silberne|argento)", Color(0xFF4A4C52), without = "usa|europe|spain|france|germany|italy|world"),
    Shell(GB_IDS, "pokemon.*(gold|oro|or|goldene)", Color(0xFFA9853B), finish = Finish.Glitter),
    Shell(GB_IDS, "pokemon.*(silver|plata|argent|silberne|argento)", Color(0xFFA3A09E), finish = Finish.Glitter),
    Shell(GB_IDS, "pokemon.*(crystal|cristal|kristall|cristallo)", Color(0xFF55A3C6), finish = Finish.ClearGlitter),
    Shell(GB_IDS, "kirby.*tilt|koro koro kirby", Color(0xFFE98BB0), finish = Finish.Clear),
    Shell(GB_IDS, "command master", Color(0xFF2FA7A0), finish = Finish.Clear),
    Shell(GB_IDS, "mobile golf|mobile trainer", Color(0xFF4C7FD0), finish = Finish.Clear),
    Shell(GB_IDS, "pocket family gb ?2", Color(0xFF4E9A4B)),
    // Game Boy Advance.
    Shell(GBA_ID, "pokemon.*(fire ?red|rojo fuego|rouge feu|feuerrot|rosso fuoco)", Color(0xFFD53A1E), finish = Finish.Clear),
    Shell(GBA_ID, "pokemon.*(leaf ?green|verde hoja|vert feuille|blattgrun|verde foglia)", Color(0xFF4FAF3A), finish = Finish.Clear),
    Shell(GBA_ID, "pokemon.*(ruby|rubis?|rubin|rubino)", Color(0xFFC0241F), finish = Finish.Clear),
    Shell(GBA_ID, "pokemon.*(sapphire|zafiro|saphir|zaffiro)", Color(0xFF2B3FB5), finish = Finish.Clear),
    Shell(GBA_ID, "pokemon.*(emerald|esmeralda|emeraude|smaragd|smeraldo)", Color(0xFF109A3A), finish = Finish.Clear),
    Shell(GBA_ID, "rockman exe 4.*red sun", Color(0xFFC62828)),
    Shell(GBA_ID, "rockman exe 4.*blue moon", Color(0xFF2350B0)),
    Shell(GBA_ID, "rockman exe 5.*colonel", Color(0xFF2FA7A0)),
    Shell(GBA_ID, "boktai|bokura no taiyou", CLEAR_SHELL, finish = Finish.Clear),
    Shell(GBA_ID, "yoshi.*(universal gravitation|topsy|banyuu inryoku)", Color(0xFF5DB04A)),
    Shell(GBA_ID, "drill dozer|screw breaker", Color(0xFF7A5A3C)),
    Shell(GBA_ID, "mawaru made in wario", WHITE_SHELL),
    Shell(GBA_ID, "hikaru no go 3", Color(0xFF7B4FA8)),
    Shell(GBA_ID, "bit generations|prince of tennis 2004|tennis no ouji-?sama 2004", BLACK_SHELL),
    // Famicom Mini: los del tercer volumen (del 21 al 30), amarillos; los demás, rojo oscuro.
    Shell(GBA_ID, "famicom mini.*(2[1-9]|30)", Color(0xFFE0B62A)),
    Shell(GBA_ID, "famicom mini", Color(0xFF9E2A2B)),
    Shell(GBA_ID, "classic nes series", Color(0xFF8A8C90)),
    Shell(GBA_ID, "game boy advance video", Color(0xFFB5B7BA)),
    Shell(setOf("nes"), "legend of zelda|zelda ii|adventure of link", Color(0xFFC4A341)),
    Shell(setOf("n64"), "ocarina of time|majora", Color(0xFFC4A341)),
    Shell(setOf("n64"), "donkey kong 64", YELLOW_SHELL),
)

/** Colores de carcasa que se pueden elegir a mano para un juego, con los tonos de las carcasas de [SHELLS]. */
internal enum class ShellColor(private val text: S, val color: Color) {
    LightGray(S.COLOR_LIGHT_GRAY, Color(0xFFB5B7BA)),
    Gray(S.COLOR_GRAY, Color(0xFF8A8C90)),
    DarkGray(S.COLOR_DARK_GRAY, Color(0xFF4A4C52)),
    Black(S.COLOR_BLACK, BLACK_SHELL),
    White(S.COLOR_WHITE, WHITE_SHELL),
    Red(S.COLOR_RED, Color(0xFFCE161B)),
    Blue(S.COLOR_BLUE, Color(0xFF2748C6)),
    Yellow(S.COLOR_YELLOW, YELLOW_SHELL),
    Green(S.COLOR_GREEN, Color(0xFF4FAF3A)),
    Orange(S.COLOR_ORANGE, Color(0xFFE0762A)),
    Purple(S.COLOR_PURPLE, Color(0xFF7B4FA8)),
    Pink(S.COLOR_PINK, Color(0xFFE98BB0)),
    Turquoise(S.COLOR_TURQUOISE, Color(0xFF2FA7A0)),
    Gold(S.COLOR_GOLD, Color(0xFFA9853B)),
    Silver(S.COLOR_SILVER, Color(0xFFA3A09E)),
    Clear(S.COLOR_CLEAR, CLEAR_SHELL);

    val label: String get() = text.s
}

/** Carcasa elegida a mano para un juego: en cada campo, null es automático. */
internal data class Custom(val color: ShellColor? = null, val finish: Finish? = null, val label: java.io.File? = null) {
    /** Cómo se guarda en las preferencias: color|acabado|ruta de la etiqueta. */
    fun encode(): String = "${color?.name.orEmpty()}|${finish?.name.orEmpty()}|${label?.path.orEmpty()}"

    companion object {
        fun decode(text: String): Custom {
            val parts = text.split("|", limit = 3)
            return Custom(
                ShellColor.entries.firstOrNull { it.name == parts.getOrNull(0) },
                Finish.entries.firstOrNull { it.name == parts.getOrNull(1) },
                // Si la imagen ya no está, vuelve la carátula.
                parts.getOrNull(2)?.takeIf { it.isNotEmpty() }?.let { java.io.File(it) }?.takeIf { it.isFile },
            )
        }
    }
}

/** Carcasas elegidas a mano, por [customKey]. Se cargan al arrancar y las leen las dos pantallas. */
internal val Customs = mutableStateMapOf<String, Custom>()

/** Clave de un juego en [Customs] (y, con el prefijo «shell_», en las preferencias). */
internal fun customKey(def: SystemDef, game: Game): String = "${def.id}/${game.file.name}"

/**
 * Imagen que lleva el cartucho del juego en la etiqueta: la elegida para él; si no, la de la carpeta
 * elegida para su sistema; si no, la etiqueta real bajada por K'Os y, si no hay, la carátula. Con
 * «Carátula» elegida para el sistema, siempre la carátula.
 */
private fun labelOf(def: SystemDef, game: Game): java.io.File? {
    Customs[customKey(def, game)]?.label?.let { return it }
    if (Labels.chosen[def.id] == COVERS_CHOICE) return game.cover
    return Labels.images[def.id]?.get(game.file.nameWithoutExtension)
        ?: CartLabels.images[CartLabels.key((game.home ?: def).id, game)].takeIf { (game.home ?: def).id !in MEDIA_IS_CABINET }
        ?: game.cover
}

/** El cartucho del sistema tiene hueco para el título (marquesina o logo). */
internal fun hasTitleSlot(def: SystemDef): Boolean = CARTRIDGES[def.id]?.title != null

/** Región entre paréntesis, como la escriben las colecciones No-Intro. */
private val NO_INTRO = Regex("\\((usa|europe|japan|world|spain|france|germany|italy|australia|korea)")

private val DYED = HashMap<String, Cartridge>()

/** Color de carcasa de cada juego por su nombre, por ruta; null es la corriente de su sistema. */
private val NAMED = HashMap<String, Dye?>()

/** Color de carcasa leído de la cabecera de la ROM, por ruta. */
private val READ = mutableStateMapOf<String, Dye>()

/** Color y acabado de una carcasa. */
private class Dye(val color: Color, val finish: Finish)
private val shellReads = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO)

/**
 * Color de la carcasa con la que salió ese juego, si no fue la corriente de su sistema. Primero
 * por nombre; en Game Boy Color, si no, por la cabecera de la ROM, que se lee aparte: hasta
 * entonces sale la corriente.
 */
private fun shell(id: String, game: Game): Dye? {
    val key = game.file.path
    READ[key]?.let { return it }
    if (key in NAMED) return NAMED[key]
    val plain = java.text.Normalizer.normalize(game.file.name.lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
    val named = SHELLS.firstOrNull { id in it.systems && it.words.containsMatchIn(plain) && it.without?.containsMatchIn(plain) != true }?.let { Dye(it.color, it.finish) }
        // Game Boy Color sin regla propia: las colecciones No-Intro marcan «GB Compatible» los juegos que
        // también van en la clásica (cartucho negro); los demás, con su región entre paréntesis, son solo
        // de Color (transparente). Sirve para los comprimidos en 7z, cuya cabecera no se lee.
        ?: if (id != "gbc") null
        else if ("gb compatible" in plain) Dye(ANTHRACITE, Finish.Plain)
        else if (NO_INTRO.containsMatchIn(plain)) Dye(CLEAR_SHELL, Finish.Clear)
        else null
    NAMED[key] = named
    if (id == "gbc" && SHELLS.none { id in it.systems && it.words.containsMatchIn(plain) }) shellReads.launch { gbcShell(game.file)?.let { READ[key] = it } }
    return named
}

/** Llena [into] desde [from] y dice cuánto ha leído. */
private fun fill(from: java.io.InputStream, into: ByteArray): Int {
    var got = 0
    while (got < into.size) {
        val read = from.read(into, got, into.size - got)
        if (read < 0) break
        got += read
    }
    return got
}

/**
 * La cabecera de una ROM de Game Boy dice en 0x143 si el juego es solo de Game Boy Color (salía en
 * cartucho transparente) o también va en la clásica (negro). Se lee suelta o dentro de un zip.
 */
private fun gbcShell(file: java.io.File): Dye? = try {
    val head = ByteArray(0x144)
    val got = if (file.extension.equals("zip", true)) {
        java.util.zip.ZipFile(file).use { zip ->
            val entry = zip.entries().asSequence().firstOrNull { !it.isDirectory } ?: return null
            zip.getInputStream(entry).use { fill(it, head) }
        }
    } else if (file.extension.lowercase() in setOf("gbc", "gb", "sgb", "cgb")) {
        file.inputStream().use { fill(it, head) }
    } else 0
    if (got < head.size) null else when (head[0x143].toInt() and 0xFF) {
        0xC0 -> Dye(CLEAR_SHELL, Finish.Clear)
        0x80 -> Dye(ANTHRACITE, Finish.Plain)
        else -> null
    }
} catch (e: Exception) {
    null
}

/**
 * El cartucho dibujado de ese juego: el de su sistema, tumbado o de pie, con el color de su carcasa.
 * Lo elegido a mano ([Customs]) manda, campo a campo, sobre lo deducido por [shell].
 */
private fun cartridge(def: SystemDef, game: Game, up: Boolean = standsUpright(def)): Cartridge? {
    val flat = CARTRIDGES[def.id] ?: return null
    val base = if (up) TURNED.getOrPut(def.id) { flat.turned() } else flat
    val custom = Customs[customKey(def, game)]
    val dye = shell(def.id, game)
    val color = custom?.color?.color ?: dye?.color
    val finish = custom?.finish ?: dye?.finish
    if (color == null && finish == null) return base
    val c = color ?: base.color
    val f = finish ?: base.finish
    return DYED.getOrPut("${def.id}/$up/${c.toArgb()}/$f") { base.dyed(c, f) }
}

/** El mismo cartucho girado un cuarto de vuelta, con la luz y la etiqueta derechas. */
private fun Cartridge.turned(): Cartridge {
    val flat = this
    return Cartridge(
        aspect = 1f / flat.aspect, color = flat.color,
        label = Rect(1f - flat.label.bottom, flat.label.left, 1f - flat.label.top, flat.label.right),
        radius = flat.radius * flat.aspect,
        outline = { b ->
            flat.outline(Rect(0f, 0f, b.height, b.width)).apply {
                transform(Matrix().apply { translate(b.right, b.top); rotateZ(90f) })
            }
        },
        details = { b, accent ->
            withTransform({ translate(b.right, b.top); rotate(90f, Offset.Zero) }) {
                flat.details(this, Rect(0f, 0f, b.height, b.width), accent)
            }
        },
        crop = flat.crop, deep = flat.deep, exact = flat.exact, tinted = flat.tinted,
        bevel = flat.bevel?.let { Rect(it.bottom, it.left, it.top, it.right) },
        // El dorso ya viene en espejo de izquierda a derecha; de pie el espejo va de arriba abajo, así que se gira al revés.
        back = flat.back?.let { back ->
            { b ->
                withTransform({ translate(b.left, b.bottom); rotate(-90f, Offset.Zero) }) {
                    back(this, Rect(0f, 0f, b.height, b.width))
                }
            }
        },
    )
}

private val DISCS = mapOf(
    "psx" to Disc(0.125f, 0.33f), "ps2" to Disc(0.125f, 0.33f), "dreamcast" to Disc(0.125f, 0.33f),
    "wii" to Disc(0.125f, 0.33f), "gc" to Disc(0.19f, 0.42f), "psp" to Disc(0.11f, 0.30f, shell = true),
)

/** Si el sistema tiene soporte dibujado. */
/** Recorte de la carátula elegido por sistema; sin elegir manda el del cartucho. */
internal val MediaCrop = mutableStateMapOf<String, Boolean>()

/**
 * La foto real del cartucho o disco del juego. Con otra imagen elegida para su sistema no hay foto: lo elegido
 * manda y va en el cartucho dibujado, que es el que tiene etiqueta que cambiar.
 */
internal fun photoOf(def: SystemDef, game: Game): java.io.File? =
    game.media?.takeIf { Labels.chosen[def.id] == null || !hasMedia(def) }

/** Si el sistema usa cartucho, que es donde se puede recortar la carátula. */
fun hasCartridge(def: SystemDef): Boolean = def.id in CARTRIDGES

/** Si la carátula del cartucho llena la etiqueta, aunque se recorte. */
fun cropsMedia(def: SystemDef): Boolean = MediaCrop[def.id] ?: CARTRIDGES[def.id]?.crop ?: false

/** Orientación elegida por sistema: de pie o como el original. */
internal val MediaUpright = mutableStateMapOf<String, Boolean>()

/** Si el cartucho del sistema es apaisado y, por tanto, se puede poner de pie. */
fun canTurn(def: SystemDef): Boolean = (CARTRIDGES[def.id]?.aspect ?: 0f) > 1f

/** Si el cartucho apaisado del sistema se muestra de pie. */
fun standsUpright(def: SystemDef): Boolean = canTurn(def) && (MediaUpright[def.id] ?: (def.id in UPRIGHT))

fun hasMedia(def: SystemDef): Boolean = def.id in CARTRIDGES || def.id in DISCS

/** Cartuchos alargados que se agrandan un poco para que ocupen más o menos lo mismo que los cuadrados. */
private val GROWS = setOf("snes", "mastersystem", "megadrive", "sega32x", "tg16", "neogeo", "cps3", "naomi", "naomi2")

/**
 * Cuánto se agranda el soporte del juego sobre su hueco cuadrado: los cartuchos de [GROWS], según lo
 * alargados que son, hasta igualar la superficie de uno casi cuadrado (como mucho un 25 %).
 */
internal fun mediaGrow(def: SystemDef, game: Game): Float {
    if (def.id !in GROWS) return 1f
    // La foto crece igual que el dibujado, para que todos los del sistema midan lo mismo.
    val aspect = (if (photoOf(def, game) != null) CARTRIDGES[def.id] else cartridge(def, game))?.aspect ?: return 1f
    // El cartucho ocupa algo más en la foto (0,983 del ancho) que el dibujado en su cuadro (0,97).
    return kotlin.math.sqrt(0.80f / min(aspect, 1f / aspect)).coerceIn(1f, 1.25f) * if (photoOf(def, game) != null) 0.97f / 0.983f else 1f
}

/** Giro del soporte elegido, en grados: se muestra de frente, y el canto asoma al mecerse. */
internal const val TILT = 0f

/** Cabeceo del soporte elegido: se ve un poco desde arriba, como sobre una mesa. */
internal const val PITCH = 6f

/** Cuánto se mece el soporte recién elegido, en segundos, y cuánto tarda en quedarse quieto al final. */
internal const val SWAY_SECONDS = 7f
internal const val SWAY_FADE = 2.5f

/** Dónde está en su ventana el soporte elegido: de ahí sale al abrir el juego. */
internal class Spot {
    var at: LayoutCoordinates? = null

    /** Cómo está girado en ese momento, para seguir desde ahí. */
    var yaw = 0f
    var pitch = 0f

    /** El tamaño al que está pintado en la lista: con poca memoria, [Insert] reutiliza esas imágenes. */
    var drawn: Dp? = null
}

internal val LocalSpot = compositionLocalOf<Spot?> { null }

/**
 * El juego en su cartucho o disco. Si hay una imagen real del soporte, se muestra esa en el mismo hueco.
 * El elegido ([chosen]) apunta dónde está y, con [tilt], se ladea (según el efecto 3D: se mece, coge
 * grosor y se queda quieto, o es solo la cara); al abrirlo ([launch]) se aparta: lo anima [Insert].
 */
@Composable
internal fun MediaCover(
    def: SystemDef, game: Game, accent: Color, size: Dp, loader: ImageLoader,
    launch: Boolean = false, video: Clip? = null, chosen: Boolean = false, tilt: Boolean = false,
) {
    val spot = LocalSpot.current
    val at = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val disc = spins(def)
    val solid = Fx.depth != Amount.Off
    val sways = Fx.depth == Amount.Full
    // No se ladea ni coge grosor hasta que la selección se para: al pasar juegos deprisa no se prepara nada.
    var held by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    // Los cartuchos alargados se dibujan algo mayores que su hueco, centrados en él.
    val drawn = size * mediaGrow(def, game)
    if (chosen) SideEffect { at[0]?.let { spot?.at = it }; spot?.drawn = drawn }
    val px = with(density) { drawn.roundToPx() }
    // Por su archivo: que le llegue una imagen mientras se ve no lo endereza.
    LaunchedEffect(tilt, game.file, solid) {
        held = false
        if (tilt && solid) {
            kotlinx.coroutines.delay(SETTLE_MILLIS)
            // Antes de ladearse tiene ya pintado su grosor: si no, los primeros fotogramas eran la cara
            // plana inclinándose sola, y el canto aparecía después.
            if (!disc) modelOf(def, game)?.let { cart -> withContext(Dispatchers.Default) { baked(cart, px, density) } }
            held = true
        }
    }
    // Entra despacio, para enlazar con el vaivén; al dejarlo vuelve rápido.
    val lean = animateFloatAsState(if (tilt && held) 1f else 0f, tween(if (tilt && held) 420 else 220), label = "tilt")
    // Aquí solo importa si está ladeado: leer el valor recomponía el cartucho entero en cada fotograma.
    val leaning by remember(lean) { derivedStateOf { lean.value != 0f } }
    // El elegido se mece despacio, y la luz se mueve sobre él.
    var sway by remember { mutableFloatStateOf(0f) }
    var nod by remember { mutableFloatStateOf(0f) }
    // Con el dedo se le da la vuelta (el disco gira sobre sí mismo); al soltarlo vuelve a su sitio.
    val hand = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val yaw = { if (disc) sway * 0.7f * lean.value else (TILT + sway) * lean.value + hand.value }
    // El cartucho no se inclina hacia abajo al elegirlo: el canto de arriba solo asoma con el vaivén.
    val pitch = { ((if (disc) PITCH * 1.6f else 0f) + nod) * lean.value }
    LaunchedEffect(tilt, game.file, sways, solid) {
        hand.snapTo(0f)
        if (!sways) {
            // Quieto: ni balanceo ni bucle de fotogramas.
            sway = 0f
            nod = 0f
            if (chosen) spot?.let { it.yaw = 0f; it.pitch = 0f }
            // Aun quieto, el disco está inclinado y el dedo gira el cartucho: se apunta solo cuando cambia.
            if (chosen && tilt && solid) snapshotFlow { yaw() to pitch() }.collect { (y, p) -> spot?.yaw = y; spot?.pitch = p }
            return@LaunchedEffect
        }
        if (!tilt) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) {
            val t = (withFrameNanos { it } - start) / 1e9f
            // Se mece unos segundos al elegirlo y se va quedando quieto: parado no gasta nada, y una
            // animación sin fin tenía la consola dibujando a 60 fps todo el rato.
            val still = ((SWAY_SECONDS - t) / SWAY_FADE).coerceIn(0f, 1f)
            sway = 9f * sin(t * 0.85f) * still
            nod = 2.2f * sin(t * 0.6f + (if (disc) 1f else 0f)) * still
            if (chosen) spot?.let { it.yaw = yaw(); it.pitch = pitch() }
            if (still == 0f) break
        }
    }
    val settle: () -> Unit = {
        scope.launch {
            hand.animateTo((hand.value / 360f).roundToInt() * 360f, spring(dampingRatio = 0.62f, stiffness = 140f))
            hand.snapTo(0f)
        }
    }
    Box(
        Modifier
            .size(size)
            .onGloballyPositioned { at[0] = it; if (chosen) spot?.at = it }
            .pointerInput(tilt, solid) {
                if (!tilt || !solid) return@pointerInput
                detectHorizontalDragGestures(onDragEnd = settle, onDragCancel = settle) { change, by ->
                    change.consume()
                    scope.launch { hand.snapTo(hand.value + by / this@pointerInput.size.width * 240f) }
                }
            }
            .graphicsLayer { alpha = if (launch && Fx.motion != Amount.Off) 0f else 1f },
        contentAlignment = Alignment.Center,
    ) {
        // El reflejo del disco no gira con él, y se desplaza un poco al mecerse.
        Box(Modifier.requiredSize(drawn)) {
            Solid(def, game, accent, drawn, loader, video, thick = leaning && !disc && solid, roll = { if (disc) hand.value else 0f }, glint = { sway * 2.5f * lean.value }, pitch = pitch, glow = { lean.value }, turn = yaw)
        }
    }
}

/** El cartucho dibujado que da grosor y dorso al del juego; con foto, tumbado como ella. Null si es un disco. */
private fun modelOf(def: SystemDef, game: Game): Cartridge? =
    if (def.id in DISCS) null else if (photoOf(def, game) == null) cartridge(def, game) else cartridge(def, game, up = false)

/**
 * El soporte con grosor: tras la cara van copias teñidas del color de la carcasa, desplazadas según
 * el giro, que hacen de canto y de dorso. Sin [thick] es solo la cara.
 */
@Composable
internal fun Solid(
    def: SystemDef, game: Game, accent: Color, size: Dp, loader: ImageLoader, video: Clip?, thick: Boolean,
    roll: () -> Float = { 0f }, glint: () -> Float = { 0f }, pitch: () -> Float = { 0f },
    /** Cuánta luz lleva encima, de 0 a 1: se apaga a la vez que el cartucho se endereza, para que no se oscurezca de golpe al dejar de ser el elegido. */
    glow: () -> Float = { 1f },
    turn: () -> Float,
) {
    // El cartucho dibujado por código tiene contorno: con él se le hace el dorso y se le da luz.
    // Una foto solo trae el frente: el grosor, su color y el dorso son los del cartucho dibujado.
    val wanted = modelOf(def, game)
    val photo = photoOf(def, game)
    // Canto, dorso y lo que sobresale se pintan una sola vez en imágenes: al mecerse solo se mueven.
    val density = LocalDensity.current
    val px = with(density) { size.roundToPx() }
    // Se pintan fuera del hilo de la interfaz (en una consola modesta son décimas de segundo): hasta que están, el
    // cartucho sigue plano. Si al mismo juego se le cambia el color, el acabado o la postura, sigue entero el de antes
    // (cara, canto y dorso) hasta que el nuevo está pintado: si no, llevaba un rato el canto del otro.
    val done = remember(def.id, game.file, photo, px) { mutableStateOf(wanted?.takeIf { thick }?.let { cart -> bakedAlready(cart, px)?.let { cart to it } }) }
    if (thick && wanted != null) {
        if (done.value?.first !== wanted) LaunchedEffect(done, wanted) { done.value = wanted to (bakedAlready(wanted, px) ?: withContext(Dispatchers.Default) { baked(wanted, px, density) }) }
    } else if (done.value != null) SideEffect { done.value = null }
    val ready = done.value?.takeIf { thick && wanted != null }
    val baked = ready?.second
    val model = ready?.first ?: wanted
    val cart = model.takeIf { photo == null }
    val depth = with(LocalDensity.current) { size.toPx() } * 0.97f * (model?.deep ?: 0.075f)
    fun Modifier.face(z: Float, shown: (Float) -> Boolean = { true }): Modifier = graphicsLayer {
        val angle = turn()
        val rad = Math.toRadians(angle.toDouble())
        val nod = Math.toRadians(pitch().toDouble())
        rotationY = angle
        rotationX = -pitch()
        rotationZ = roll()
        cameraDistance = 14f * this.density
        translationX = z * depth * sin(rad).toFloat()
        translationY = z * depth * (sin(nod) * cos(rad)).toFloat()
        alpha = if (shown(cos(rad).toFloat())) 1f else 0f
    }
    fun Modifier.image(img: ImageBitmap) = size(size).drawBehind { drawImage(img) }
    Box {
        if (thick && (model == null || baked != null)) {
            if (baked != null && cart != null) {
                // Con el canto del frente redondeado, la pared recta acaba antes y siguen rebanadas cada vez menores.
                val curve = cart.round / cart.deep
                for (i in 0..EDGE) Box(Modifier.face(-0.5f + (1f - curve) * i / EDGE).image(baked.wall))
                Box(Modifier.face(-0.5f) { it < 0f }.image(baked.back))
                baked.rims.forEachIndexed { n, img -> Box(Modifier.face(0.5f - curve * rimDepth(RIM - 1 - n)) { it >= 0f }.image(img)) }
            } else {
                for (i in 0..EDGE / 2) Box(Modifier.face(-0.5f + i * 2f / EDGE)) {
                    Shape(def, game, accent, size, loader, if (model != null) null else lerp(Plain, Color.Black, 0.5f - 0.25f * i * 2 / EDGE), model)
                }
                Box(Modifier.face(-0.5f) { it < 0f }) {
                    val real = photoOf(def, game)
                    if (baked != null && model != null && real != null) PhotoBack(real, model, baked.back, size, loader)
                    else Shape(def, game, accent, size, loader, lerp(Plain, Color.Black, 0.12f), null)
                }
            }
        }
        Box(Modifier.face(0.5f) { it >= 0f }) {
            // La cara lleva sombras difuminadas, caras de recalcular: se pinta una vez en su propia capa.
            Box(
                Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.then(
                    // La cara plana no llega al borde cuando los cantos son redondos.
                    if (baked != null && cart?.bevel != null) Modifier.drawWithCache {
                        var flat: Path? = null
                        onDrawWithContent {
                            val edge = flat ?: cart.outline(cart.inset(body(cart), 0f)).also { flat = it }
                            clipPath(edge) { this@onDrawWithContent.drawContent() }
                        }
                    } else Modifier,
                ),
            ) {
                MediaBody(def, game, accent, size, loader, video, cart) { roll() - glint() }
            }
            // Los calcados de la foto van sin él, como la foto.
            if (baked != null && cart != null && !cart.exact) Sheen(baked.front ?: baked.wall, size, glow, turn)
        }
        // Lo que sobresale del frente: rebanadas algo menores cada vez.
        if (baked != null && cart != null) {
            // Con una cabeza que abulta mucho, entre rebanada y rebanada van copias de las ya pintadas, para
            // que de lado sea maciza y no se vean láminas; la última copia de cada tramo es la que lleva los relieves.
            val fill = if (cart.liftDetails) LIFT_FILL else 1
            baked.lifts.forEachIndexed { n, img ->
                for (k in 1..fill) {
                    val pic = if (k < fill && n == baked.lifts.lastIndex && n > 0) baked.lifts[n - 1] else img
                    Box(Modifier.face(0.5f + cart.rise * (n + k / fill.toFloat()) / RISE) { it >= 0f }.image(pic))
                }
            }
        }
    }
}

/**
 * Las piezas del cartucho con grosor, ya pintadas para un tamaño. Dibujar siluetas con degradados
 * en cada fotograma tenía ocupado un núcleo entero mientras el cartucho se mecía; así se pintan una
 * vez y luego solo se mueven. Se guardan las últimas, para no repintar al pasar de un juego a otro.
 */
private class Baked(val wall: ImageBitmap, val lifts: List<ImageBitmap>, val back: ImageBitmap, val rims: List<ImageBitmap>, val front: ImageBitmap?)

private val BAKED = LinkedHashMap<Pair<Cartridge, Int>, Baked>()

/** Suelta los cartuchos ya pintados (caras y piezas con grosor); los que siguen en pantalla se conservan solos. En el hilo de la interfaz. */
internal fun trimCarts() {
    FACES.clear()
    synchronized(BAKED) { BAKED.clear() }
}

/** Las piezas de ese cartucho, si ya están pintadas. */
private fun bakedAlready(cart: Cartridge, px: Int): Baked? = synchronized(BAKED) { BAKED[cart to px] }

private fun baked(cart: Cartridge, px: Int, density: Density): Baked {
    bakedAlready(cart, px)?.let { return it }
    fun bake(draw: DrawScope.() -> Unit): ImageBitmap {
        val img = ImageBitmap(px, px)
        CanvasDrawScope().draw(density, LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(img), Size(px.toFloat(), px.toFloat()), draw)
        return onGpu(img)
    }
    val made = glossed(cart.color) { Baked(
        wall = bake { wall(cart) },
        lifts = if (cart.raised == null) emptyList() else (1..RISE).map { step -> bake { lift(cart, step) } },
        back = bake { back(cart) },
        // Del fondo de la curva hacia el frente.
        rims = if (cart.bevel == null) emptyList() else (RIM - 1 downTo 1).map { step -> bake { rim(cart, step) } },
        front = if (cart.bevel == null) null else bake { drawPath(cart.outline(cart.inset(body(cart), 0f)), Color.White) },
    ) }
    synchronized(BAKED) {
        // Con poca memoria, solo el elegido y el anterior: al abrir el juego se reutiliza el de la lista.
        if (BAKED.size >= if (LowMemory) 2 else 3) BAKED.remove(BAKED.keys.first())
        BAKED[cart to px] = made
    }
    return made
}

/**
 * Con poca memoria ([LowMemory]), la imagen ya pintada pasa a la memoria de la GPU: si no, estaba dos veces, en
 * píxeles y en textura. Si no se puede, sigue la de siempre. Solo para imágenes recién pintadas que
 * nadie más tiene, porque la original se suelta; y nunca para pintar encima otras imágenes.
 */
private fun onGpu(img: ImageBitmap): ImageBitmap {
    if (!LowMemory) return img
    val soft = img.asAndroidBitmap()
    val gpu = runCatching { soft.copy(android.graphics.Bitmap.Config.HARDWARE, false) }.getOrNull() ?: return img
    soft.recycle()
    return gpu.asImageBitmap()
}

/**
 * La luz sobre la cara según lo girada que esté: se oscurece al ponerse de canto y un brillo la
 * cruza. Son rectángulos que se mueven, recortados con la silueta ya pintada ([mask]).
 */
@Composable
private fun Sheen(mask: ImageBitmap, size: Dp, glow: () -> Float, turn: () -> Float) {
    Box(Modifier.size(size).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen; alpha = glow() }) {
        Box(
            Modifier.matchParentSize()
                .graphicsLayer { alpha = (1f - abs(cos(Math.toRadians(turn().toDouble()))).toFloat()) * 0.6f }
                .drawBehind { drawRect(Color.Black) },
        )
        Box(
            Modifier.matchParentSize()
                .graphicsLayer { translationX = -sin(Math.toRadians(turn().toDouble())).toFloat() * this.size.width * 1.7f }
                .drawBehind {
                    val half = this.size.width * 0.42f
                    val c = this.size.center
                    drawRect(
                        Brush.linearGradient(
                            listOf(Color.Transparent, Color.White.copy(alpha = 0.04f), Color.White.copy(alpha = 0.11f), Color.White.copy(alpha = 0.04f), Color.Transparent),
                            start = Offset(c.x - half, c.y), end = Offset(c.x + half, c.y),
                        ),
                        Offset(c.x - half, 0f), Size(half * 2, this.size.height),
                    )
                },
        )
        Box(Modifier.matchParentSize().drawBehind { drawImage(mask, blendMode = BlendMode.DstIn) })
    }
}

/** De dónde viene la luz: de arriba a la izquierda y algo de frente. */
private const val LIGHT_X = -0.42f
private const val LIGHT_Y = -0.62f
private const val LIGHT_Z = 0.66f

/**
 * Una rebanada del canto. Solo se le ve el borde, así que se pinta con un degradado en la dirección
 * de la luz llevada al cartucho girado: el lado que la mira brilla y el contrario queda en sombra.
 */
private fun DrawScope.wall(cart: Cartridge) = body(cart).let { b -> drawPath(cart.outline(b), edge(cart.color, b)) }

/** La luz de la pared de un cartucho de ese color que ocupa [b]. */
private fun edge(base: Color, b: Rect): Brush {
    // La luz se calcula para la postura de reposo y no cambia: así la rebanada se pinta una sola
    // vez y al mecerse solo se mueve su capa.
    val a = Math.toRadians(TILT.toDouble())
    val p = Math.toRadians(PITCH.toDouble())
    val y = (LIGHT_Y * cos(p) - LIGHT_Z * sin(p)).toFloat()
    val z = (LIGHT_Y * sin(p) + LIGHT_Z * cos(p)).toFloat()
    val x = (LIGHT_X * cos(a) - z * sin(a)).toFloat()
    val reach = hypot(x, y).coerceAtLeast(0.001f)
    val along = Offset(x / reach, y / reach) * (hypot(b.width, b.height) * 0.46f)
    val lit = lerp(base, Color.White, 0.04f + 0.12f * reach)
    return Brush.linearGradient(
        0f to lerp(base, Color.Black, 0.66f), 0.5f to lerp(base, Color.Black, 0.34f), 0.86f to lit,
        0.95f to lerp(lit, Color.White, 0.16f * reach), 1f to lit,
        start = b.center - along, end = b.center + along,
    )
}

/** Una rebanada ([step], de 1 a [RISE]) de la parte que sobresale: plástico liso, con la luz de arriba. */
private fun DrawScope.lift(cart: Cartridge, step: Int) {
    val b = body(cart)
    val path = cart.raised!!(b, (step - 1f) / (RISE - 1))
    drawPath(path, Brush.verticalGradient(listOf(lerp(cart.color, Color.White, 0.24f), lerp(cart.color, Color.Black, 0.10f)), b.top, b.top + b.height * 0.10f))
    if (cart.liftDetails && step == RISE) clipPath(path) { cart.details(this, b, cart.color) }
}

/** Rebanadas del canto redondeado del frente. */
private const val RIM = 6

/** Profundidad bajo el frente de la rebanada [step] del canto redondeado, de 0 (el frente) a 1 (donde empieza la pared recta). */
private fun rimDepth(step: Int): Float = (step.toFloat() / RIM).let { it * it }

/**
 * Una rebanada del canto redondeado del frente. De ella solo se ve un anillo, que mira cada vez más
 * de frente: la luz pasa del tono de la pared al de la cara. Lleva los relieves, que siguen por la curva.
 */
private fun DrawScope.rim(cart: Cartridge, step: Int) {
    val whole = body(cart)
    val depth = rimDepth(step)
    val path = cart.outline(cart.inset(whole, cart.round * depth))
    val ahead = 1f - depth
    val aside = kotlin.math.sqrt(1f - ahead * ahead)
    fun tone(light: Float) = if (light >= LIGHT_Z) lerp(cart.color, Color.White, ((light - LIGHT_Z) * 0.6f).coerceAtMost(0.3f))
    else lerp(cart.color, Color.Black, ((LIGHT_Z - light) * 0.5f).coerceAtMost(0.7f))
    val reach = hypot(LIGHT_X, LIGHT_Y)
    val along = Offset(LIGHT_X / reach, LIGHT_Y / reach) * (hypot(whole.width, whole.height) * 0.46f)
    drawPath(
        path,
        Brush.linearGradient(
            listOf(tone(ahead * LIGHT_Z - aside * reach), tone(ahead * LIGHT_Z), tone(ahead * LIGHT_Z + aside * reach)),
            start = whole.center - along, end = whole.center + along,
        ),
    )
    clipPath(path) { cart.details(this, whole, cart.color) }
}

/** Rebanadas de lo que sobresale del frente. */
private const val RISE = 4

/** Copias por rebanada de lo que sobresale cuando abulta mucho (la cabeza de la Neo Geo Pocket). */
private const val LIFT_FILL = 4

/** Rebanadas con las que se hace el canto. */
private const val EDGE = 8

/** El cuerpo del cartucho dentro de su hueco cuadrado. */
private fun DrawScope.body(cart: Cartridge): Rect {
    val box = size.width * 0.97f
    val w = if (cart.aspect >= 1f) box else box * cart.aspect
    val h = if (cart.aspect >= 1f) box / cart.aspect else box
    return Rect(Offset((size.width - w) / 2, (size.height - h) / 2), Size(w, h))
}

/** El dorso del cartucho: el mismo plástico con su rebaje, la pegatina del fabricante, el tornillo y el agarre. */
private fun DrawScope.back(cart: Cartridge) {
    run {
        val b = body(cart)
        val path = cart.outline(b)
        // Un negro calcado de la foto se aclara: sus relieves, si no, quedaban como líneas sueltas.
        plastic(path, if (cart.exact && cart.color.luminance() < 0.02f) lerp(cart.color, Color.White, 0.09f) else lerp(cart.color, Color.Black, 0.16f), b)
        finish(cart, path, b)
        val own = cart.back
        if (own != null) clipPath(path) { own(b) } else clipPath(path) {
            well(b.part(0.10f, 0.26f, 0.90f, 0.80f), b.width * 0.03f)
            screw(Offset(b.center.x, b.top + b.height * 0.15f), b.width * 0.034f)
            val tag = b.part(0.30f, 0.40f, 0.70f, 0.56f)
            drawRoundRect(Color(0xFFE4E1D6), tag.topLeft, tag.size, CornerRadius(b.width * 0.012f))
            for (line in 1..3) {
                val y = tag.top + tag.height * line / 4
                drawLine(Color.Black.copy(alpha = 0.35f), Offset(tag.left + tag.width * 0.12f, y), Offset(tag.right - tag.width * (0.12f + 0.12f * line), y), tag.height * 0.05f)
            }
            ridgesH(b.part(0.22f, 0.86f, 0.78f, 0.94f), 3)
        }
    }
}

/** El dorso de un cartucho con foto: el del dibujado ([back]), ajustado al hueco y la silueta de la foto. */
@Composable
private fun PhotoBack(real: java.io.File, model: Cartridge, back: ImageBitmap, size: Dp, loader: ImageLoader) {
    var aspect by remember(real) { mutableStateOf<Float?>(null) }
    AsyncImage(
        model = real, imageLoader = loader, contentDescription = null, contentScale = ContentScale.Fit,
        onSuccess = { it.painter.intrinsicSize.let { s -> if (s.isSpecified && s.height > 0f) aspect = s.width / s.height } },
        modifier = Modifier.size(size).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
            drawContent()
            drawRect(lerp(model.color, Color.Black, 0.16f), blendMode = BlendMode.SrcAtop)
            val a = aspect ?: return@drawWithContent
            val from = body(model)
            val w = if (a >= 1f) this.size.width else this.size.width * a
            // Un pelo mayor que la foto, para que el dorso llegue a todo su contorno.
            scale(w * 0.99f / from.width, w / a * 0.99f / from.height) { drawImage(back, blendMode = BlendMode.SrcAtop) }
        },
    )
}

/** La silueta de un soporte sin contorno conocido (la imagen real o el disco con carcasa), teñida de un color o con la luz del canto de [model]. */
@Composable
private fun Shape(def: SystemDef, game: Game, accent: Color, size: Dp, loader: ImageLoader, color: Color?, model: Cartridge?) {
    Box(
        Modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                if (model != null) drawRect(edge(model.color, body(model)), blendMode = BlendMode.SrcAtop)
                else if (color != null) drawRect(color, blendMode = BlendMode.SrcAtop)
            },
    ) { MediaBody(def, game, accent, size, loader, null) }
}

/** Color del canto cuando no se sabe el de la carcasa. */
private val Plain = Color(0xFF555A63)

/** El soporte del sistema es un disco suelto, que gira al abrir el juego; los demás encajan como un cartucho. */
fun spins(def: SystemDef): Boolean = DISCS[def.id]?.shell == false

/**
 * La marca en relieve del plástico, como en el original: «Nintendo GAME BOY™» (Game Boy y Color) o
 * «GAME BOY ADVANCE», del mismo plástico que el resto, solo con el canto de arriba con luz y la sombra
 * que echa abajo. Ocupa el ancho del hueco, como en el cartucho de verdad. Va en la carcasa ya pintada.
 */
private fun DrawScope.engrave(measurer: androidx.compose.ui.text.TextMeasurer, advance: Boolean, r: Rect, plastic: Color) {
    // En plástico oscuro la luz del canto se tiene que notar más para que el relieve se lea.
    val dark = plastic.luminance() < 0.12f
    fun layout(size: Float): androidx.compose.ui.text.TextLayoutResult {
        val text = androidx.compose.ui.text.buildAnnotatedString {
            val upright = androidx.compose.ui.text.SpanStyle(fontStyle = FontStyle.Normal, fontWeight = FontWeight.Bold)
            if (advance) {
                append("GAME BOY")
                withStyle(upright.copy(fontSize = (size * 0.62f).toSp(), letterSpacing = (size * 0.16f).toSp())) { append("  ADVANCE") }
            } else {
                withStyle(upright.copy(fontSize = (size * 0.86f).toSp(), letterSpacing = (size * 0.015f).toSp())) { append("Nintendo ") }
                append("GAME BOY")
                withStyle(upright.copy(fontSize = (size * 0.30f).toSp())) { append("TM") }
            }
        }
        val style = androidx.compose.ui.text.TextStyle(
            fontSize = size.toSp(), fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic, letterSpacing = (-size * 0.03f).toSp(),
        )
        return measurer.measure(text, style, maxLines = 1, softWrap = false, density = this)
    }
    val first = layout(r.height * 0.6f)
    val fit = minOf(r.width * 0.94f / first.size.width, r.height * 0.95f / first.size.height)
    val text = layout(r.height * 0.6f * fit)
    val at = Offset(r.center.x - text.size.width / 2f, r.center.y - text.size.height / 2f)
    val d = text.size.height * 0.045f
    val area = r.inflate(d * 4f)
    // Luz en el canto de arriba de cada letra: la letra en claro menos la misma letra corrida abajo.
    drawContext.canvas.saveLayer(area, Paint())
    drawText(text, Color.White.copy(alpha = if (dark) 0.75f else 0.55f), at)
    drawText(text, Color.Black, at + Offset(d * 0.6f, d), blendMode = BlendMode.DstOut)
    drawContext.canvas.restore()
    // Sombra que echa abajo: la letra en oscuro corrida, menos la letra en su sitio.
    drawContext.canvas.saveLayer(area, Paint())
    drawText(text, Color.Black.copy(alpha = 0.38f), at + Offset(d * 0.6f, d))
    drawText(text, Color.Black, at, blendMode = BlendMode.DstOut)
    drawContext.canvas.restore()
    // El perfil fino de cada letra, que en el plástico se ve aunque la luz no le dé.
    drawText(text, Color.Black.copy(alpha = 0.20f), at, drawStyle = Stroke(d * 0.45f))
}

/** Carcasas ya pintadas, por cartucho, tamaño y color de acento (solo si lo usa): las últimas usadas. Solo se tocan al componer. */
private data class FaceKey(val cart: Cartridge, val px: Int, val accent: Int, val plain: Boolean)

/** [FaceKey.plain]: sin el hueco de la etiqueta, plástico liso (Master System con la etiqueta real arriba). */
private val FACES = object : LinkedHashMap<FaceKey, ImageBitmap>(16, 0.75f, true) {
    // Con poca memoria guarda menos: las que están en pantalla las retiene cada una igualmente.
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<FaceKey, ImageBitmap>?) = size > if (LowMemory) 4 else 12
}

/** Lo que dura la animación de abrir un juego ([Insert]): el disco necesita tiempo para coger velocidad. */
fun launchMillis(def: SystemDef, game: Game): Long =
    motion(if (photoOf(def, game) == null && !hasMedia(def)) IRIS_MILLIS + 30 else if (spins(def)) 2300 else 1600)

/** Parte del alto de su cuadrado que ocupa el soporte del juego, de 0 a 1: el cartucho apaisado deja hueco arriba y abajo. */
internal fun mediaHeight(def: SystemDef, game: Game): Float {
    if (photoOf(def, game) != null || def.id in DISCS) return 1f
    val aspect = cartridge(def, game)?.aspect ?: return 1f
    return if (aspect > 1f) 1f / aspect else 1f
}

@Composable
private fun MediaBody(
    def: SystemDef, game: Game, accent: Color, size: Dp, loader: ImageLoader, video: Clip?,
    /** El cartucho dibujado que toca, si no es ya el del juego: [Solid] cambia a la vez la cara y el canto. */
    body: Cartridge? = null,
    spin: () -> Float = { 0f },
) {
    val real = steadyPhoto(photoOf(def, game), game.file, with(LocalDensity.current) { size.roundToPx() })
    // Foto de un cartucho de Game Boy: el vídeo va en su ventana, como en el dibujado, y no tapa el cartucho.
    if (real != null && def.id in PHOTO_WINDOW) return PhotoCart(real, game, size, loader, video, cropsMedia(def)) {
        // Foto que no sirve (no carga o no es un cartucho): el cartucho dibujado, con el vídeo en su ventana.
        MediaBody(def, game.copy(media = null), accent, size, loader, video, spin = spin)
    }
    // Foto de cualquier otro cartucho: el vídeo va donde iba en el cartucho dibujado, misma ventana y tamaño.
    // Las fotos salen siempre tumbadas, aunque el dibujado del sistema vaya de pie.
    val drawnCart = if (real != null && def.id !in DISCS) CARTRIDGES[def.id] else null
    if (real != null && drawnCart != null) return PhotoOverCart(real, def, game, size, loader, video, drawnCart, cropsMedia(def))
    if (real != null) {
        // La imagen real del soporte no tiene hueco para el vídeo: le cede el sitio.
        Swap(video, size) {
            AsyncImage(model = real, imageLoader = loader, contentDescription = game.title, contentScale = ContentScale.Fit, modifier = Modifier.size(size))
        }
        return
    }
    DISCS[def.id]?.let { return DiscCover(def, it, game, accent, size, loader, video, spin) }
    val cart = body ?: cartridge(def, game) ?: return
    val box = size * 0.97f
    val w = if (cart.aspect >= 1f) box else box * cart.aspect
    val h = if (cart.aspect >= 1f) box / cart.aspect else box
    val left = (size - w) / 2
    val top = (size - h) / 2
    // La carcasa es igual en todos los juegos con el mismo cartucho: se pinta una vez en una imagen y
    // cada juego que entra en pantalla solo la copia, en vez de volver a dibujar plástico, relieves y purpurina.
    val density = LocalDensity.current
    val px = with(density) { size.roundToPx() }
    // Master System: la etiqueta real (una tira) va en la franja de arriba, y abajo queda el plástico liso, como el original.
    val chosenLabel = labelOf(def, game)
    val realTop = cart.realOnTitle != null && chosenLabel != null && chosenLabel == CartLabels.images[CartLabels.key((game.home ?: def).id, game)]
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    // El acento llega animado al cambiar de sistema: solo entra en la clave si la carcasa lo pinta, para
    // no repintarla en cada fotograma de la transición cuando da igual.
    // Con un acento fijo, la marquesina sigue siendo la del sistema: el acento es de la interfaz, no del cartucho.
    val lit = if (pinnedAccent() != null) systemColor(def) else accent
    val tint = if (cart.tinted) lit.toArgb() else 0
    val face = remember(cart, px, tint, realTop) {
        FACES.getOrPut(FaceKey(cart, px, tint, realTop)) {
            onGpu(ImageBitmap(px, px).also { img ->
                CanvasDrawScope().draw(density, LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(img), Size(px.toFloat(), px.toFloat())) {
                    val b = Rect(left.toPx(), top.toPx(), (left + w).toPx(), (top + h).toPx())
                    val path = cart.outline(b)
                    glossed(cart.color) {
                    if (cart.exact) drawPath(path, cart.color) else plastic(path, cart.color, b)
                    finish(cart, path, b)
                    clipPath(path) { cart.details(this, b, lit) }
                    if (!realTop && !cart.exact) well(b.part(cart.label).inflate(b.width * 0.012f), b.width * (cart.radius + 0.012f), depth = 0.5f, cut = if (cart.cut > 0f) b.width * (cart.cut + 0.005f) else 0f)
                    cart.mark?.let { engrave(measurer, def.id == "gba", b.part(it), cart.color) }
                    }
                }
            })
        }
    }
    Box(Modifier.size(size)) {
        Canvas(Modifier.fillMaxSize()) { drawImage(face) }
        // Con el plástico liso no hay ventana: solo aparece para el vídeo.
        if (!realTop || video != null) Art(
            game, accent, loader, crop = cropsMedia(def) || realTop, video = video, cover = if (realTop) null else chosenLabel, blank = realTop,
            modifier = Modifier
                .offset(left + w * cart.label.left, top + h * cart.label.top)
                .size(w * cart.label.width, h * cart.label.height)
                .clip(
                    if (cart.cut > 0f) {
                        val radius = with(density) { (w * cart.radius).toPx() }
                        val cut = with(density) { (w * cart.cut).toPx() }
                        GenericShape { size, _ -> addPath(cutRect(Rect(Offset.Zero, size), radius, cut)) }
                    } else RoundedCornerShape(w * cart.radius),
                ),
        )
        cart.title?.let { t ->
            val line = (h * t.height).value
            // La imagen de marquesina de ES-DE, si la hay; si no, el nombre del juego.
            val context = LocalContext.current
            val marquee by produceState(knownMarquee(game)?.orElse(null), game.file.path) {
                if (knownMarquee(game) == null) value = withContext(Dispatchers.IO) { marqueeOf(context, def, game) }
            }
            // La etiqueta real ocupa la franja entera; la marquesina o el título, su hueco.
            val r = cart.realOnTitle?.takeIf { realTop } ?: t
            Box(Modifier.offset(left + w * r.left, top + h * r.top).size(w * r.width, h * r.height), contentAlignment = Alignment.Center) {
                // La etiqueta real, si va aquí; si no, la marquesina de ES-DE o el logo que haya bajado K'Os.
                val image = if (realTop) chosenLabel else marquee ?: CartLabels.logos[CartLabels.key((game.home ?: def).id, game)]
                // Si ya se leía el título, sigue debajo hasta que la imagen que le llega está cargada.
                val titled = remember(game.file) { booleanArrayOf(false) }
                var loaded by remember(image) { mutableStateOf(false) }
                if (image != null) AsyncImage(
                    model = image, imageLoader = loader, contentDescription = game.title, contentScale = if (realTop) ContentScale.Crop else ContentScale.Fit,
                    onSuccess = { loaded = true; titled[0] = false },
                    modifier = Modifier.fillMaxSize(),
                )
                if (image == null) titled[0] = true
                if (image == null || titled[0] && !loaded) BasicText(
                    game.title.uppercase(), maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = text(15, FontWeight.Black, Color.White, TextAlign.Center).copy(
                        fontSize = (line * 0.33f).sp, lineHeight = (line * 0.40f).sp,
                        shadow = Shadow(Color.Black.copy(alpha = 0.7f), Offset(0f, 1.5f), 4f),
                    ),
                )
            }
        }
        if (!realTop && !cart.exact) Canvas(Modifier.fillMaxSize()) {
            // Brillo del papel de la etiqueta.
            val b = Rect(left.toPx(), top.toPx(), (left + w).toPx(), (top + h).toPx())
            val label = b.part(cart.label)
            val paper = cutRect(label, b.width * cart.radius, b.width * cart.cut)
            drawPath(
                paper,
                Brush.linearGradient(
                    0f to Color.White.copy(alpha = 0.10f), 0.38f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.10f),
                    start = label.topLeft, end = label.bottomRight,
                ),
            )
            drawPath(paper, Color.Black.copy(alpha = 0.45f), style = Stroke(b.width * 0.004f))
        }
    }
}

@Composable
private fun DiscCover(def: SystemDef, disc: Disc, game: Game, accent: Color, size: Dp, loader: ImageLoader, video: Clip?, spin: () -> Float) {
    val diameter = size * if (disc.shell) 0.80f else 0.93f
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = diameter.toPx() / 2
            if (disc.shell) {
                // Carcasa del disco pequeño: plástico claro con la ventana redonda.
                val side = this.size.width * 0.93f
                val b = Rect(center.x - side / 2, center.y - side / 2, center.x + side / 2, center.y + side / 2)
                val shell = rounded(b, side * 0.11f, side * 0.11f, side * 0.20f)
                plastic(shell, Color(0xFFDCDDE2), b)
                ridgesH(b.part(0.30f, 0.945f, 0.70f, 0.985f), 2)
                drawCircle(Color.Black.copy(alpha = 0.55f), radius * 1.03f, center)
            } else if (Fx.shadows != Amount.Off) {
                drawIntoCanvas { canvas ->
                    val paint = Paint().apply { color = Color.Black }
                    paint.asFrameworkPaint().setShadowLayer(radius * 0.09f, 0f, radius * 0.05f, Color.Black.copy(alpha = 0.7f).toArgb())
                    canvas.drawCircle(center, radius * 0.99f, paint)
                }
            }
        }
        Art(
            game, accent, loader, crop = true, video = video, cover = labelOf(def, game),
            modifier = Modifier.size(diameter).clip(
                GenericShape { area, _ ->
                    fillType = PathFillType.EvenOdd
                    addOval(Rect(Offset.Zero, area))
                    addOval(Rect(Offset(area.width / 2, area.height / 2), area.width / 2 * disc.hub))
                },
            ),
        )
        Canvas(Modifier.size(diameter)) {
            val radius = this.size.width / 2
            val hub = radius * disc.hub
            val hole = radius * disc.hole
            // Corona transparente del centro, con sus anillos, y el agujero libre.
            drawCircle(Color(0xFFC9CDD6).copy(alpha = 0.34f), (hub + hole) / 2, center, style = Stroke(hub - hole))
            drawCircle(Color.Black.copy(alpha = 0.45f), hub, center, style = Stroke(radius * 0.012f))
            drawCircle(Color.White.copy(alpha = 0.30f), hole + (hub - hole) * 0.55f, center, style = Stroke(radius * 0.022f))
            drawCircle(Color.Black.copy(alpha = 0.55f), hole, center, style = Stroke(radius * 0.014f))
            drawCircle(Color.White.copy(alpha = 0.32f), radius * 0.992f, center, style = Stroke(radius * 0.014f))
            drawCircle(Color.Black.copy(alpha = 0.55f), radius, center, style = Stroke(radius * 0.006f))
        }
        // Reflejos en abanico, con su irisación: la luz no gira con el disco, así que se quedan donde están.
        Canvas(Modifier.size(diameter).graphicsLayer { rotationZ = -spin() }) {
            val radius = this.size.width / 2
            val hub = radius * disc.hub
            val glare = Brush.sweepGradient(
                0.00f to Color.Transparent, 0.035f to Color(0xFF7FE9FF).copy(alpha = 0.16f), 0.07f to Color.White.copy(alpha = 0.40f),
                0.105f to Color(0xFFFFC27F).copy(alpha = 0.16f), 0.15f to Color.Transparent,
                0.50f to Color.Transparent, 0.535f to Color(0xFFFF8FD8).copy(alpha = 0.12f), 0.57f to Color.White.copy(alpha = 0.26f),
                0.605f to Color(0xFF9DFF9A).copy(alpha = 0.12f), 0.65f to Color.Transparent,
                1.00f to Color.Transparent,
                center = center,
            )
            drawCircle(glare, (radius + hub) / 2, center, style = Stroke(radius - hub))
        }
    }
}

/**
 * Carátula dentro de la etiqueta. Entera y centrada sobre una copia difuminada de sí misma, para
 * que una caja vertical no se recorte en una etiqueta apaisada; en los discos llena el círculo.
 */
@Composable
private fun Art(game: Game, accent: Color, loader: ImageLoader, crop: Boolean, modifier: Modifier, video: Clip? = null, cover: java.io.File? = game.cover, blank: Boolean = false) {
    // [blank]: hueco apagado, como una pantalla sin encender; el vídeo sí sale.
    val back = if (blank) Brush.verticalGradient(listOf(Color(0xFF1A1C20), Color(0xFF060708))) else Brush.verticalGradient(listOf(lerp(accent, Color.Black, 0.35f), lerp(accent, Color.Black, 0.8f)))
    Box(modifier.background(back), contentAlignment = Alignment.Center) {
        if (blank) Unit
        else if (cover == null) {
            BasicText(
                game.title, modifier = Modifier.padding(8.dp),
                style = text(15, FontWeight.Bold, Color.White, TextAlign.Center), maxLines = 4, overflow = TextOverflow.Ellipsis,
            )
        } else Label(cover, game, loader, crop)
        // El vídeo ocupa el sitio de la carátula, sobre fondo negro si no lo llena.
        if (video != null) {
            var shown by remember(video.file) { mutableStateOf(false) }
            val dark by animateFloatAsState(if (shown) 1f else 0f, tween(450), label = "behind")
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dark)))
            Video(video.file, video.quiet, if (crop) Fit.Fill else Fit.Auto) { shown = true }
        }
    }
}

/** Sistemas cuya foto de cartucho (la de ScreenScraper) tiene la etiqueta donde la del cartucho dibujado. */
private val PHOTO_WINDOW = setOf("gb", "gbc")

/**
 * Los dos moldes de esas fotos, por su proporción (ancho / alto), con la pegatina medida sobre ellas
 * (de 0 a 1 del ancho y el alto de la foto): el gris de Game Boy (600 × 678) y el transparente de
 * Game Boy Color (600 × 701), que la lleva más abajo.
 */
private val PHOTO_MOLDS = listOf(
    600f / 678f to Rect(0.145f, 0.300f, 0.858f, 0.857f),
    600f / 701f to Rect(0.157f, 0.357f, 0.870f, 0.904f),
)

/**
 * La foto del cartucho con el vídeo en el sitio de la etiqueta. La ventana se mide sobre la foto tal como
 * queda en pantalla, así que crece y mengua con el cartucho. Si la foto no carga o no tiene la forma
 * justa del cartucho (otra cosa, o con márgenes), queda [drawn]: el cartucho dibujado.
 */
@Composable
private fun PhotoCart(real: java.io.File, game: Game, size: Dp, loader: ImageLoader, video: Clip?, crop: Boolean, drawn: @Composable () -> Unit) {
    var natural by remember(real) { mutableStateOf<Size?>(null) }
    var failed by remember(real) { mutableStateOf(false) }
    val aspect = natural?.let { it.width / it.height }
    // El molde más parecido; si ninguno se le parece (otra foto, o con márgenes), no es de los nuestros.
    val mold = aspect?.takeIf { it.isFinite() }?.let { a -> PHOTO_MOLDS.minBy { abs(a / it.first - 1f) } }
    val window = mold?.takeIf { abs(aspect / it.first - 1f) < 0.02f }?.second
    if (failed || (aspect != null && window == null)) return drawn()
    Box(Modifier.size(size)) {
        AsyncImage(
            model = real, imageLoader = loader, contentDescription = game.title, contentScale = ContentScale.Fit,
            onSuccess = {
                val s = it.painter.intrinsicSize
                if (s.isSpecified && s.width > 0f && s.height > 0f) natural = s else failed = true
            },
            onError = { failed = true },
            modifier = Modifier.size(size),
        )
        if (video != null && aspect != null && window != null) {
            // Donde queda la foto dentro del cuadrado (encajada y centrada), y en ella la ventana.
            val w = if (aspect >= 1f) size else size * aspect
            val h = if (aspect >= 1f) size / aspect else size
            val left = (size - w) / 2 + w * window.left
            val top = (size - h) / 2 + h * window.top
            var shown by remember(video.file) { mutableStateOf(false) }
            val dark by animateFloatAsState(if (shown) 1f else 0f, tween(450), label = "window")
            Box(
                Modifier.offset(left, top).size(w * window.width, h * window.height)
                    .clip(RoundedCornerShape(w * 0.02f)).background(Color.Black.copy(alpha = dark)),
            ) { Video(video.file, video.quiet, if (crop) Fit.Fill else Fit.Auto) { shown = true } }
        }
    }
}

/** La etiqueta en los moldes de foto de otros sistemas, por la proporción de la foto y en fracciones de ella. */
private val PHOTO_LABELS = mapOf(
    // Europeo y japonés, y americano.
    "snes" to listOf(600f / 420f to Rect(0.075f, 0.067f, 0.922f, 0.483f), 600f / 390f to Rect(0.212f, 0.026f, 0.788f, 0.423f)),
    // El de Sega y los de Electronic Arts, Accolade y Codemasters.
    "megadrive" to listOf(
        600f / 407f to Rect(0.162f, 0.022f, 0.838f, 0.857f), 700f / 632f to Rect(0.227f, 0.019f, 0.877f, 0.799f),
        682f / 624f to Rect(0.150f, 0.020f, 0.852f, 0.763f), 763f / 600f to Rect(0.175f, 0.055f, 0.847f, 0.860f),
    ),
)

/**
 * La foto de un cartucho con el vídeo en el mismo sitio y tamaño que en el cartucho dibujado del sistema
 * (su ventana de la etiqueta), medido en el mismo cuadro: crece y mengua con el cartucho y no lo tapa.
 */
@Composable
private fun PhotoOverCart(real: java.io.File, def: SystemDef, game: Game, size: Dp, loader: ImageLoader, video: Clip?, cart: Cartridge, crop: Boolean) {
    var aspect by remember(real) { mutableStateOf<Float?>(null) }
    Box(Modifier.size(size)) {
        AsyncImage(
            model = real, imageLoader = loader, contentDescription = game.title, contentScale = ContentScale.Fit, modifier = Modifier.size(size),
            onSuccess = { it.painter.intrinsicSize.let { s -> if (s.isSpecified && s.height > 0f) aspect = s.width / s.height } },
        )
        if (video != null) {
            // Con un molde conocido, su etiqueta medida; si no, la del cartucho dibujado.
            val known = aspect?.let { a -> PHOTO_LABELS[def.id]?.firstOrNull { abs(a / it.first - 1f) < 0.01f } }
            val ratio = known?.first ?: cart.aspect
            val label = known?.second ?: cart.label
            val box = if (known != null) size else size * 0.97f
            val w = if (ratio >= 1f) box else box * ratio
            val h = if (ratio >= 1f) box / ratio else box
            var shown by remember(video.file) { mutableStateOf(false) }
            val dark by animateFloatAsState(if (shown) 1f else 0f, tween(450), label = "cartWindow")
            Box(
                Modifier.offset((size - w) / 2 + w * label.left, (size - h) / 2 + h * label.top)
                    .size(w * label.width, h * label.height)
                    .clip(RoundedCornerShape(w * cart.radius)).background(Color.Black.copy(alpha = dark)),
            ) { Video(video.file, video.quiet, if (crop) Fit.Fill else Fit.Auto) { shown = true } }
        }
    }
}

/**
 * La carátula se aparta, fundiéndose, cuando el vídeo ya pinta; el vídeo sale entero en su sitio. Con [dim] no se va:
 * se oscurece detrás, para que en el frente de una caja no quede un agujero donde el vídeo no llega. A [content] le
 * toca ponerse el modificador que recibe.
 */
@Composable
internal fun Swap(video: Clip?, size: Dp, dim: Boolean = false, content: @Composable (Modifier) -> Unit) {
    var shown by remember(video?.file) { mutableStateOf(false) }
    // De cada vídeo, la suya: al quitarlo la carátula ya está entera. Fundiéndose desde cero dejaba un hueco.
    val fade = remember(video?.file) { Animatable(1f) }
    if (shown && video != null) LaunchedEffect(video.file) { fade.animateTo(0f, tween(450)) }
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        if (dim) content(Modifier.drawWithContent { drawContent(); drawRect(Color.Black, alpha = 0.8f * (1f - fade.value)) })
        else Box(Modifier.graphicsLayer { alpha = fade.value }) { content(Modifier) }
        if (video != null) Video(video.file, video.quiet) { shown = true }
    }
}

/** Entera; y si su forma es casi la del hueco (hasta un 5 %), llenándolo, sin una rendija a los lados. */
private val NearlyFit = object : ContentScale {
    override fun computeScaleFactor(srcSize: Size, dstSize: Size): androidx.compose.ui.layout.ScaleFactor {
        val x = dstSize.width / srcSize.width
        val y = dstSize.height / srcSize.height
        return if (abs(x / y - 1f) < 0.05f) androidx.compose.ui.layout.ScaleFactor(x, y) else min(x, y).let { androidx.compose.ui.layout.ScaleFactor(it, it) }
    }
}

@Composable
private fun Label(cover: java.io.File, game: Game, loader: ImageLoader, crop: Boolean) {
    if (!crop) {
        // El difuminado es de Android 12; antes, o con el efecto apagado, queda la misma copia, solo oscurecida:
        // cada cartucho a la vista suma una capa difuminada más para la GPU.
        val soft = if (Fx.blur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(12.dp) else Modifier
        AsyncImage(
            model = gameImage(cover, game), imageLoader = loader, contentDescription = null, contentScale = ContentScale.Crop,
            alpha = 0.5f, modifier = Modifier.fillMaxSize().then(soft),
        )
    }
    AsyncImage(
        model = gameImage(cover, game), imageLoader = loader, contentDescription = game.title,
        contentScale = if (crop) ContentScale.Crop else NearlyFit, modifier = Modifier.fillMaxSize(), onSuccess = { keepSeen(game, it) },
    )
}
