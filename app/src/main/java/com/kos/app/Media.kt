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
import androidx.compose.runtime.withFrameNanos
import kotlin.math.hypot
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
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
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
)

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

/** Disco: radio del agujero central y de la zona sin imprimir, en fracción del radio. */
private class Disc(val hole: Float, val hub: Float, val shell: Boolean = false)

private fun Rect.part(l: Float, t: Float, r: Float, b: Float) = Rect(left + width * l, top + height * t, left + width * r, top + height * b)
private fun Rect.part(f: Rect) = part(f.left, f.top, f.right, f.bottom)

private fun rounded(r: Rect, tl: Float, tr: Float = tl, br: Float = tl, bl: Float = br) = Path().apply {
    addRoundRect(RoundRect(r, CornerRadius(tl), CornerRadius(tr), CornerRadius(br), CornerRadius(bl)))
}

private fun minus(base: Path, cut: Path) = Path.combine(PathOperation.Difference, base, cut)

private val Shade = Color.Black.copy(alpha = 0.34f)
private val Shine = Color.White.copy(alpha = 0.13f)

/** Cuerpo de plástico: sombra, volumen de arriba abajo y aristas. */
private fun DrawScope.plastic(path: Path, color: Color, b: Rect) {
    drawIntoCanvas { canvas ->
        val paint = Paint().apply { this.color = color }
        paint.asFrameworkPaint().setShadowLayer(b.height * 0.045f, 0f, b.height * 0.03f, Color.Black.copy(alpha = 0.62f).toArgb())
        canvas.drawPath(path, paint)
    }
    drawPath(path, Brush.verticalGradient(listOf(lerp(color, Color.White, 0.08f), color, lerp(color, Color.Black, 0.18f)), b.top, b.bottom))
    clipPath(path) {
        // Luz en la arista de arriba y penumbra en la de abajo.
        drawPath(path, Color.White.copy(alpha = 0.14f), style = Stroke(b.width * 0.012f))
        drawRect(
            Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.30f)), b.bottom - b.height * 0.10f, b.bottom),
            topLeft = Offset(b.left, b.bottom - b.height * 0.10f), size = Size(b.width, b.height * 0.10f),
        )
    }
    drawPath(path, Color.Black.copy(alpha = 0.70f), style = Stroke(b.width * 0.004f))
}

/** Hueco rebajado en el plástico. */
private fun DrawScope.well(area: Rect, radius: Float, depth: Float = 0.26f) {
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

private val GAME_BOY = Cartridge(
    // Medidas del original: 57,5 × 65 × 7,5 mm.
    deep = 0.115f, aspect = 0.883f, color = Color(0xFFA9A499), label = Rect(0.13f, 0.295f, 0.878f, 0.873f), radius = 0.022f,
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

/** Cartucho de Mega Drive; [stripe] añade la franja de color de los de 32X. */
private fun megaDrive(stripe: Color?) = Cartridge(
    // La etiqueta ocupa casi todo el frente y sube hasta el canto de arriba.
    deep = 0.16f, aspect = 1.53f, color = Color(0xFF1C1C1E), label = Rect(0.185f, 0.022f, 0.83f, 0.895f), radius = 0.012f,
    outline = { b ->
        // Hombros redondos, pie algo más estrecho y la muesca del lateral izquierdo.
        val body = plus(
            rounded(b.part(0f, 0f, 1f, 0.965f), b.width * 0.03f, b.width * 0.03f, b.width * 0.012f),
            rounded(b.part(0.012f, 0.90f, 0.988f, 1f), b.width * 0.02f),
        )
        minus(body, Path().apply { addRect(b.part(-0.01f, 0.548f, 0.042f, 0.615f)) })
    },
    details = { b, _ ->
        // Los dos costados, que en el original se curvan hacia atrás.
        drawRect(Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.07f), Color.Transparent), b.left, b.left + b.width * 0.17f), b.topLeft, Size(b.width * 0.17f, b.height))
        drawRect(
            Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.07f)), b.right - b.width * 0.155f, b.right),
            Offset(b.right - b.width * 0.155f, b.top), Size(b.width * 0.155f, b.height),
        )
        seam(b, 0.955f)
        if (stripe != null) drawRect(stripe, Offset(b.left, b.top + b.height * 0.925f), Size(b.width, b.height * 0.022f))
    },
)

private fun naomi(color: Color) = Cartridge(
    aspect = 1.25f, color = color, label = Rect(0.17f, 0.09f, 0.83f, 0.67f), radius = 0.012f,
    outline = { b -> rounded(b, b.width * 0.03f) },
    details = { b, _ ->
        ridgesH(b.part(0.08f, 0.755f, 0.92f, 0.925f), 5)
        for (x in listOf(0.065f, 0.935f)) for (y in listOf(0.075f, 0.68f)) screw(Offset(b.left + b.width * x, b.top + b.height * y), b.width * 0.018f)
    },
)

/** Cartucho azul de CPS-2; también el de la carpeta «cps», que los trae todos mezclados. */
private val CPS2 = Cartridge(
    aspect = 1.30f, color = Color(0xFF2B57A6), label = Rect(0.065f, 0.085f, 0.845f, 0.675f), radius = 0.012f,
    outline = { b -> rounded(b, b.width * 0.035f) },
    details = { b, _ ->
        // Rejilla de ventilación a la derecha y el zócalo con sus tornillos.
        ridgesH(b.part(0.885f, 0.10f, 0.95f, 0.66f), 9)
        drawRect(Color.Black.copy(alpha = 0.16f), Offset(b.left, b.top + b.height * 0.76f), Size(b.width, b.height * 0.24f))
        seam(b, 0.76f)
        well(b.part(0.36f, 0.83f, 0.64f, 0.92f), b.height * 0.04f, depth = 0.22f)
        for (x in listOf(0.07f, 0.93f)) screw(Offset(b.left + b.width * x, b.top + b.height * 0.875f), b.width * 0.018f)
    },
)

/** Cartuchos apaisados que, si no se elige otra cosa, se muestran de pie para que la carátula quepa entera. */
private val UPRIGHT = setOf("megadrive", "sega32x", "cps", "cps1", "cps2", "cps3", "naomi", "naomi2", "atomiswave")

private val CARTRIDGES = mapOf(
    "gb" to GAME_BOY,
    "gbc" to Cartridge(GAME_BOY.aspect, Color(0xFF2A2B30), GAME_BOY.label, GAME_BOY.radius, GAME_BOY.outline, GAME_BOY.details, mark = GAME_BOY.mark, deep = GAME_BOY.deep),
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
        deep = 0.13f, aspect = 0.90f, color = Color(0xFFA9AAAD), label = Rect(0.215f, 0.04f, 0.955f, 0.80f), radius = 0.01f,
        outline = { b -> rounded(b, b.width * 0.015f) },
        details = { b, _ ->
            // Columna de estrías a la izquierda y el rebaje de abajo con la flecha.
            ridgesH(b.part(0.04f, 0.045f, 0.175f, 0.80f), 18)
            well(b.part(0.04f, 0.835f, 0.96f, 0.955f), b.width * 0.01f, depth = 0.14f)
            arrow(b.part(0.46f, 0.865f, 0.54f, 0.925f))
        },
    ),
    "snes" to Cartridge(
        deep = 0.16f, aspect = 1.30f, color = Color(0xFFADADB0), label = Rect(0.075f, 0.06f, 0.925f, 0.505f), radius = 0.035f,
        outline = { b -> rounded(b, b.width * 0.02f) },
        details = { b, _ ->
            // Ranuras de agarre arriba, en cada columna.
            ridgesH(b.part(0.008f, 0.09f, 0.05f, 0.32f), 4)
            ridgesH(b.part(0.95f, 0.09f, 0.992f, 0.32f), 4)
            // Juntas de las columnas, bajo la etiqueta.
            for (x in listOf(0.165f, 0.835f)) {
                val at = b.left + b.width * x
                drawLine(Shade, Offset(at, b.top + b.height * 0.53f), Offset(at, b.bottom), b.width * 0.006f)
                drawLine(Shine, Offset(at + b.width * 0.006f, b.top + b.height * 0.53f), Offset(at + b.width * 0.006f, b.bottom), b.width * 0.004f)
            }
            // Rebaje del cierre, con el escalón del centro, y los dos tornillos.
            well(b.part(0.255f, 0.645f, 0.745f, 0.725f), b.height * 0.035f, depth = 0.22f)
            well(b.part(0.41f, 0.655f, 0.59f, 0.715f), b.height * 0.01f, depth = 0.18f)
            for (x in listOf(0.075f, 0.925f)) screw(Offset(b.left + b.width * x, b.top + b.height * 0.905f), b.width * 0.016f)
        },
    ),
    "n64" to Cartridge(
        deep = 0.155f, aspect = 1.50f, color = Color(0xFF909296), label = Rect(0.10f, 0.19f, 0.90f, 0.70f), radius = 0.05f,
        outline = { b ->
            // Lomo curvo arriba y dos pies abajo.
            val body = Path().apply {
                moveTo(b.left, b.bottom); lineTo(b.left, b.top + b.height * 0.20f)
                cubicTo(b.left, b.top - b.height * 0.03f, b.right, b.top - b.height * 0.03f, b.right, b.top + b.height * 0.20f)
                lineTo(b.right, b.bottom); close()
            }
            minus(body, rounded(b.part(0.20f, 0.955f, 0.80f, 1.05f), b.width * 0.012f))
        },
        details = { b, _ -> ridgesH(b.part(0.16f, 0.78f, 0.84f, 0.90f), 3) },
    ),
    "nds" to Cartridge(
        deep = 0.11f, aspect = 0.94f, color = Color(0xFF3A3B3F), label = Rect(0.105f, 0.115f, 0.895f, 0.835f), radius = 0.03f,
        outline = { b ->
            // Escalón de arriba a la derecha y las dos esquinas de abajo en chaflán.
            val c = b.width * 0.05f
            val body = Path().apply {
                moveTo(b.left + c * 0.6f, b.top); lineTo(b.right - c * 0.6f, b.top); lineTo(b.right, b.top + c * 0.6f)
                lineTo(b.right, b.bottom - c); lineTo(b.right - c, b.bottom); lineTo(b.left + c, b.bottom)
                lineTo(b.left, b.bottom - c); lineTo(b.left, b.top + c * 0.6f); close()
            }
            minus(body, Path().apply { addRect(b.part(0.80f, -0.01f, 1.01f, 0.035f)) })
        },
        details = { b, _ ->
            seam(b, 0.875f, 0.10f, 0.90f)
            arrow(b.part(0.465f, 0.905f, 0.535f, 0.955f))
        },
    ),
    "megadrive" to megaDrive(null),
    "sega32x" to megaDrive(Color(0xFFE2B93B)),
    "mastersystem" to Cartridge(
        aspect = 1.45f, color = Color(0xFF18181A), label = Rect(0.085f, 0.36f, 0.915f, 0.93f), radius = 0.012f,
        title = Rect(0.07f, 0.115f, 0.93f, 0.285f), crop = true,
        outline = { b -> rounded(b, b.width * 0.02f) },
        details = { b, _ ->
            // Franja roja cuadriculada, donde va escrito el título.
            val strip = b.part(0.035f, 0.10f, 0.965f, 0.30f)
            drawRect(Color(0xFFC4161C), strip.topLeft, strip.size)
            val line = Color.Black.copy(alpha = 0.16f)
            for (i in 1 until 26) {
                val x = strip.left + strip.width * i / 26
                drawLine(line, Offset(x, strip.top), Offset(x, strip.bottom), b.width * 0.002f)
            }
            for (i in 1 until 4) {
                val y = strip.top + strip.height * i / 4
                drawLine(line, Offset(strip.left, y), Offset(strip.right, y), b.width * 0.002f)
            }
            seam(b, 0.085f)
            seam(b, 0.31f)
        },
    ),
    "gamegear" to Cartridge(
        aspect = 0.95f, color = Color(0xFF27282B), label = Rect(0.135f, 0.205f, 0.865f, 0.745f), radius = 0.035f,
        outline = { b -> rounded(b, b.width * 0.035f, b.width * 0.035f, b.width * 0.05f) },
        details = { b, _ ->
            // Visera de arriba, que sobresale sobre el hueco de la etiqueta.
            drawRect(Color.White.copy(alpha = 0.06f), b.topLeft, Size(b.width, b.height * 0.105f))
            seam(b, 0.105f)
            // Hueco de la etiqueta: ancho en los hombros y más estrecho hacia abajo.
            well(b.part(0.055f, 0.14f, 0.945f, 0.37f), b.width * 0.035f, depth = 0.22f)
            well(b.part(0.105f, 0.14f, 0.895f, 0.775f), b.width * 0.045f, depth = 0.22f)
            // Placa ovalada del rótulo.
            val plate = b.part(0.31f, 0.815f, 0.71f, 0.925f)
            well(plate, plate.height / 2, depth = 0.3f)
            drawRoundRect(Shine, plate.topLeft, plate.size, CornerRadius(plate.height / 2), style = Stroke(b.width * 0.006f))
        },
    ),
    "tg16" to Cartridge(
        deep = 0.035f, aspect = 0.64f, color = Color(0xFF18181B), label = Rect(0.06f, 0.33f, 0.94f, 0.955f), radius = 0.04f,
        outline = { b -> rounded(b, b.width * 0.035f) },
        details = { b, _ ->
            // Tarjeta fina: banda brillante arriba con la fila de contactos dorados.
            drawRect(Color.White.copy(alpha = 0.05f), b.topLeft, Size(b.width, b.height * 0.30f))
            val contacts = b.part(0.08f, 0.03f, 0.92f, 0.09f)
            val gap = contacts.width / 22
            for (i in 0 until 22) {
                drawRect(Color(0xFFC9A545), Offset(contacts.left + gap * i + gap * 0.2f, contacts.top), Size(gap * 0.6f, contacts.height))
            }
        },
    ),
    "ngpc" to Cartridge(
        aspect = 0.90f, color = Color(0xFF4B4C53), label = Rect(0.09f, 0.215f, 0.91f, 0.755f), radius = 0.02f,
        // Cabeza estriada, algo más ancha que el cuerpo.
        outline = { b -> plus(rounded(b.part(0f, 0f, 1f, 0.17f), b.width * 0.03f), rounded(b.part(0.03f, 0.13f, 0.97f, 1f), b.width * 0.03f)) },
        details = { b, _ ->
            ridgesH(b.part(0.05f, 0.03f, 0.95f, 0.14f), 4)
            well(b.part(0.09f, 0.815f, 0.38f, 0.925f), b.width * 0.015f, depth = 0.16f)
            well(b.part(0.62f, 0.815f, 0.91f, 0.925f), b.width * 0.015f, depth = 0.16f)
            arrow(b.part(0.455f, 0.83f, 0.545f, 0.91f))
        },
    ),
    "neogeo" to Cartridge(
        deep = 0.18f, aspect = 1.36f, color = Color(0xFF151517), label = Rect(0.255f, 0.015f, 0.745f, 0.635f), radius = 0.01f,
        outline = { b ->
            // Hombros en chaflán: la etiqueta sube por el centro hasta el canto.
            Path().apply {
                val c = b.height * 0.10f
                moveTo(b.left + b.width * 0.07f, b.top); lineTo(b.right - b.width * 0.07f, b.top); lineTo(b.right, b.top + c)
                lineTo(b.right, b.bottom); lineTo(b.left, b.bottom); lineTo(b.left, b.top + c); close()
            }
        },
        details = { b, _ ->
            ridgesH(b.part(0.03f, 0.73f, 0.97f, 0.95f), 5)
            for (x in listOf(0.155f, 0.845f)) {
                val at = b.left + b.width * x
                drawLine(Shade, Offset(at, b.top + b.height * 0.10f), Offset(at, b.top + b.height * 0.69f), b.width * 0.006f)
            }
        },
    ),
    "cps" to CPS2,
    "cps2" to CPS2,
    "cps1" to Cartridge(
        // CPS-1 no tenía cartucho: es la placa, con la pegatina del juego y el conector de abajo.
        aspect = 1.34f, color = Color(0xFF1E6B3C), label = Rect(0.165f, 0.07f, 0.835f, 0.70f), radius = 0.012f,
        outline = { b -> plus(rounded(b.part(0f, 0f, 1f, 0.875f), b.width * 0.012f), Path().apply { addRect(b.part(0.13f, 0.85f, 0.87f, 1f)) }) },
        details = { b, _ ->
            // Pistas del circuito.
            val trace = Color(0xFF7BD08F).copy(alpha = 0.22f)
            for (i in 0 until 9) {
                val y = b.top + b.height * (0.74f + 0.012f * i)
                drawLine(trace, Offset(b.left + b.width * 0.05f, y), Offset(b.right - b.width * 0.05f, y), b.height * 0.004f)
            }
            // Integrados, con sus patillas, a los dos lados de la pegatina.
            for (x in listOf(0.045f, 0.865f)) for (y in listOf(0.10f, 0.31f, 0.52f)) {
                val chip = b.part(x, y, x + 0.085f, y + 0.16f)
                for (k in 0 until 6) {
                    val py = chip.top + chip.height * (0.1f + 0.16f * k)
                    drawLine(Color(0xFFC9CCD1), Offset(chip.left - b.width * 0.008f, py), Offset(chip.right + b.width * 0.008f, py), b.height * 0.006f)
                }
                drawRect(Color(0xFF16171A), chip.topLeft, chip.size)
                drawCircle(Color.White.copy(alpha = 0.18f), b.width * 0.006f, Offset(chip.left + chip.width * 0.5f, chip.top + chip.height * 0.1f))
            }
            // Peine dorado del conector.
            val edge = b.part(0.15f, 0.89f, 0.85f, 1f)
            val gap = edge.width / 28
            for (i in 0 until 28) drawRect(Color(0xFFD1A83F), Offset(edge.left + gap * i + gap * 0.2f, edge.top), Size(gap * 0.6f, edge.height))
            for (x in listOf(0.03f, 0.97f)) for (y in listOf(0.05f, 0.80f)) {
                drawCircle(Color(0xFFD1A83F), b.width * 0.016f, Offset(b.left + b.width * x, b.top + b.height * y))
                drawCircle(Color.Black.copy(alpha = 0.7f), b.width * 0.009f, Offset(b.left + b.width * x, b.top + b.height * y))
            }
        },
    ),
    "cps3" to Cartridge(
        // Cartucho de seguridad gris.
        aspect = 1.22f, color = Color(0xFF8B9097), label = Rect(0.075f, 0.09f, 0.925f, 0.70f), radius = 0.012f,
        outline = { b -> rounded(b, b.width * 0.025f) },
        details = { b, _ ->
            ridgesH(b.part(0.08f, 0.79f, 0.92f, 0.93f), 4)
            for (x in listOf(0.035f, 0.965f)) for (y in listOf(0.05f, 0.95f)) screw(Offset(b.left + b.width * x, b.top + b.height * y), b.width * 0.014f)
        },
    ),
    "naomi" to naomi(Color(0xFFB8B5AD)),
    "naomi2" to naomi(Color(0xFF6E7076)),
    "atomiswave" to Cartridge(
        aspect = 1.08f, color = Color(0xFFE4E4E7), label = Rect(0.11f, 0.11f, 0.89f, 0.68f), radius = 0.03f,
        outline = { b -> rounded(b, b.width * 0.06f, b.width * 0.06f, b.width * 0.025f) },
        details = { b, accent ->
            drawRect(accent, Offset(b.left, b.top + b.height * 0.755f), Size(b.width, b.height * 0.03f))
            well(b.part(0.32f, 0.84f, 0.68f, 0.93f), b.height * 0.04f, depth = 0.14f)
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
        details = { b, accent ->
            // Marquesina iluminada con el color del sistema.
            val marquee = b.part(0.06f, 0.025f, 0.94f, 0.20f)
            drawRoundRect(
                Brush.verticalGradient(listOf(lerp(accent, Color.White, 0.30f), accent, lerp(accent, Color.Black, 0.45f)), marquee.top, marquee.bottom),
                marquee.topLeft, marquee.size, CornerRadius(b.width * 0.018f),
            )
            drawRoundRect(Color.Black.copy(alpha = 0.5f), marquee.topLeft, marquee.size, CornerRadius(b.width * 0.018f), style = Stroke(b.width * 0.006f))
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
)

/** Los mismos cartuchos ya girados, según se van pidiendo. */
private val TURNED = HashMap<String, Cartridge>()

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
        crop = flat.crop, deep = flat.deep,
    )
}

private val DISCS = mapOf(
    "psx" to Disc(0.125f, 0.33f), "ps2" to Disc(0.125f, 0.33f), "dreamcast" to Disc(0.125f, 0.33f),
    "wii" to Disc(0.125f, 0.33f), "gc" to Disc(0.19f, 0.42f), "psp" to Disc(0.11f, 0.30f, shell = true),
)

/** Si el sistema tiene soporte dibujado. */
/** Recorte de la carátula elegido por sistema; sin elegir manda el del cartucho. */
internal val MediaCrop = mutableStateMapOf<String, Boolean>()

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

/** Giro del soporte elegido, en grados: se muestra de frente, y el canto asoma al mecerse. */
internal const val TILT = 0f

/** Cabeceo del soporte elegido: se ve un poco desde arriba, como sobre una mesa. */
internal const val PITCH = 6f

/** Cuánto se mece el soporte recién elegido, en segundos, y cuánto tarda en quedarse quieto al final. */
private const val SWAY_SECONDS = 7f
private const val SWAY_FADE = 2.5f

/** Dónde está en su ventana el soporte elegido: de ahí sale al abrir el juego. */
internal class Spot {
    var at: LayoutCoordinates? = null

    /** Cómo está girado en ese momento, para seguir desde ahí. */
    var yaw = 0f
    var pitch = 0f
}

internal val LocalSpot = compositionLocalOf<Spot?> { null }

/**
 * El juego en su cartucho o disco. Si hay una imagen real del soporte, se muestra esa en el mismo hueco.
 * El elegido ([chosen]) apunta dónde está y, con [tilt], se ladea; al abrirlo ([launch]) se aparta: lo anima [Insert].
 */
@Composable
internal fun MediaCover(
    def: SystemDef, game: Game, accent: Color, size: Dp, loader: ImageLoader,
    launch: Boolean = false, video: Clip? = null, chosen: Boolean = false, tilt: Boolean = false,
) {
    val spot = LocalSpot.current
    val at = remember { arrayOfNulls<LayoutCoordinates>(1) }
    if (chosen) SideEffect { at[0]?.let { spot?.at = it } }
    val disc = spins(def)
    val lean by animateFloatAsState(if (tilt) 1f else 0f, tween(220), label = "tilt")
    // El elegido se mece despacio, y la luz se mueve sobre él.
    var sway by remember { mutableFloatStateOf(0f) }
    var nod by remember { mutableFloatStateOf(0f) }
    // Con el dedo se le da la vuelta (el disco gira sobre sí mismo); al soltarlo vuelve a su sitio.
    val hand = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val yaw = { if (disc) sway * 0.7f * lean else (TILT + sway) * lean + hand.value }
    val pitch = { ((if (disc) PITCH * 1.6f else PITCH) + nod) * lean }
    LaunchedEffect(tilt, game) {
        hand.snapTo(0f)
        if (!tilt) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) {
            val t = (withFrameNanos { it } - start) / 1e9f
            // Se mece unos segundos al elegirlo y se va quedando quieto: parado no gasta nada, y una
            // animación sin fin tenía la consola dibujando a 60 fps todo el rato.
            val still = ((SWAY_SECONDS - t) / SWAY_FADE).coerceIn(0f, 1f)
            sway = 9f * sin(t * 0.85f) * still
            nod = 2.2f * sin(t * 0.6f + 1f) * still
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
            .onGloballyPositioned { at[0] = it; if (chosen) spot?.at = it }
            .pointerInput(tilt) {
                if (!tilt) return@pointerInput
                detectHorizontalDragGestures(onDragEnd = settle, onDragCancel = settle) { change, by ->
                    change.consume()
                    scope.launch { hand.snapTo(hand.value + by / this@pointerInput.size.width * 240f) }
                }
            }
            .graphicsLayer { alpha = if (launch) 0f else 1f },
    ) {
        // El reflejo del disco no gira con él, y se desplaza un poco al mecerse.
        Solid(def, game, accent, size, loader, video, thick = lean != 0f && !disc, roll = { if (disc) hand.value else 0f }, glint = { sway * 2.5f * lean }, pitch = pitch, turn = yaw)
    }
}

/**
 * El soporte con grosor: tras la cara van copias teñidas del color de la carcasa, desplazadas según
 * el giro, que hacen de canto y de dorso. Sin [thick] es solo la cara.
 */
@Composable
internal fun Solid(
    def: SystemDef, game: Game, accent: Color, size: Dp, loader: ImageLoader, video: Clip?, thick: Boolean,
    roll: () -> Float = { 0f }, glint: () -> Float = { 0f }, pitch: () -> Float = { 0f }, turn: () -> Float,
) {
    // El cartucho dibujado por código tiene contorno: con él se le hace el dorso y se le da luz.
    val cart = CARTRIDGES[def.id]?.takeIf { game.media == null }?.let { if (standsUpright(def)) TURNED.getOrPut(def.id) { it.turned() } else it }
    val depth = with(LocalDensity.current) { size.toPx() } * 0.97f * (cart?.deep ?: 0.075f)
    fun Modifier.face(z: Float, shown: (Float) -> Boolean = { true }): Modifier = graphicsLayer {
        val angle = turn()
        val rad = Math.toRadians(angle.toDouble())
        val nod = Math.toRadians(pitch().toDouble())
        rotationY = angle
        rotationX = -pitch()
        rotationZ = roll()
        cameraDistance = 14f * density
        translationX = z * depth * sin(rad).toFloat()
        translationY = z * depth * (sin(nod) * cos(rad)).toFloat()
        alpha = if (shown(cos(rad).toFloat())) 1f else 0f
    }
    // Canto, dorso y lo que sobresale se pintan una sola vez en imágenes: al mecerse solo se mueven.
    val density = LocalDensity.current
    val px = with(density) { size.roundToPx() }
    val baked = if (thick && cart != null) remember(cart, px) { baked(cart, px, density) } else null
    fun Modifier.image(img: ImageBitmap) = size(size).drawBehind { drawImage(img) }
    Box {
        if (thick) {
            if (baked != null) {
                for (i in 0..EDGE) Box(Modifier.face(-0.5f + i.toFloat() / EDGE).image(baked.wall))
                Box(Modifier.face(-0.5f) { it < 0f }.image(baked.back))
            } else {
                val shell = Plain
                for (i in 0..EDGE / 2) Box(Modifier.face(-0.5f + i * 2f / EDGE)) { Shape(def, game, accent, size, loader, lerp(shell, Color.Black, 0.5f - 0.25f * i * 2 / EDGE)) }
                Box(Modifier.face(-0.5f) { it < 0f }) { Shape(def, game, accent, size, loader, lerp(shell, Color.Black, 0.12f)) }
            }
        }
        Box(Modifier.face(0.5f) { it >= 0f }) {
            // La cara lleva sombras difuminadas, caras de recalcular: se pinta una vez en su propia capa.
            Box(Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
                MediaBody(def, game, accent, size, loader, video) { roll() - glint() }
            }
            if (baked != null) Sheen(baked.wall, size, turn)
        }
        // Lo que sobresale del frente: rebanadas algo menores cada vez.
        if (baked != null && cart != null) {
            baked.lifts.forEachIndexed { n, img -> Box(Modifier.face(0.5f + cart.rise * (n + 1) / RISE) { it >= 0f }.image(img)) }
        }
    }
}

/**
 * Las piezas del cartucho con grosor, ya pintadas para un tamaño. Dibujar siluetas con degradados
 * en cada fotograma tenía ocupado un núcleo entero mientras el cartucho se mecía; así se pintan una
 * vez y luego solo se mueven. Se guardan las últimas, para no repintar al pasar de un juego a otro.
 */
private class Baked(val wall: ImageBitmap, val lifts: List<ImageBitmap>, val back: ImageBitmap)

private val BAKED = LinkedHashMap<Pair<Cartridge, Int>, Baked>()

private fun baked(cart: Cartridge, px: Int, density: Density): Baked {
    BAKED[cart to px]?.let { return it }
    fun bake(draw: DrawScope.() -> Unit): ImageBitmap {
        val img = ImageBitmap(px, px)
        CanvasDrawScope().draw(density, LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(img), Size(px.toFloat(), px.toFloat()), draw)
        return img
    }
    val made = Baked(
        wall = bake { wall(cart) },
        lifts = if (cart.raised == null) emptyList() else (1..RISE).map { step -> bake { lift(cart, step) } },
        back = bake { back(cart) },
    )
    if (BAKED.size >= 3) BAKED.remove(BAKED.keys.first())
    BAKED[cart to px] = made
    return made
}

/**
 * La luz sobre la cara según lo girada que esté: se oscurece al ponerse de canto y un brillo la
 * cruza. Son rectángulos que se mueven, recortados con la silueta ya pintada ([mask]).
 */
@Composable
private fun Sheen(mask: ImageBitmap, size: Dp, turn: () -> Float) {
    Box(Modifier.size(size).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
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
private fun DrawScope.wall(cart: Cartridge) {
    run {
        val b = body(cart)
        // La luz se calcula para la postura de reposo y no cambia: así la rebanada se pinta una sola
        // vez y al mecerse solo se mueve su capa.
        val a = Math.toRadians(TILT.toDouble())
        val p = Math.toRadians(PITCH.toDouble())
        val y = (LIGHT_Y * cos(p) - LIGHT_Z * sin(p)).toFloat()
        val z = (LIGHT_Y * sin(p) + LIGHT_Z * cos(p)).toFloat()
        val x = (LIGHT_X * cos(a) - z * sin(a)).toFloat()
        val reach = hypot(x, y).coerceAtLeast(0.001f)
        val along = Offset(x / reach, y / reach) * (hypot(b.width, b.height) * 0.46f)
        val base = cart.color
        val lit = lerp(base, Color.White, 0.04f + 0.12f * reach)
        drawPath(
            cart.outline(b),
            Brush.linearGradient(
                0f to lerp(base, Color.Black, 0.66f), 0.5f to lerp(base, Color.Black, 0.34f), 0.86f to lit,
                0.95f to lerp(lit, Color.White, 0.16f * reach), 1f to lit,
                start = b.center - along, end = b.center + along,
            ),
        )
    }
}

/** Una rebanada ([step], de 1 a [RISE]) de la parte que sobresale: plástico liso, con la luz de arriba. */
private fun DrawScope.lift(cart: Cartridge, step: Int) {
    val b = body(cart)
    val path = cart.raised!!(b, (step - 1f) / (RISE - 1))
    drawPath(path, Brush.verticalGradient(listOf(lerp(cart.color, Color.White, 0.24f), lerp(cart.color, Color.Black, 0.10f)), b.top, b.top + b.height * 0.10f))
}

/** Rebanadas de lo que sobresale del frente. */
private const val RISE = 4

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
        plastic(path, lerp(cart.color, Color.Black, 0.16f), b)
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

/** La silueta de un soporte sin contorno conocido (la imagen real o el disco con carcasa), teñida de un color. */
@Composable
private fun Shape(def: SystemDef, game: Game, accent: Color, size: Dp, loader: ImageLoader, color: Color) {
    Box(
        Modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent { drawContent(); drawRect(color, blendMode = BlendMode.SrcAtop) },
    ) { MediaBody(def, game, accent, size, loader, null) }
}

/** Color del canto cuando no se sabe el de la carcasa. */
private val Plain = Color(0xFF555A63)

/** El soporte del sistema es un disco suelto, que gira al abrir el juego; los demás encajan como un cartucho. */
fun spins(def: SystemDef): Boolean = DISCS[def.id]?.shell == false

/** Lo que dura la animación de abrir un juego ([Insert]): el disco necesita tiempo para coger velocidad. */
fun launchMillis(def: SystemDef, game: Game): Long =
    if (game.media == null && !hasMedia(def)) 170 else if (spins(def)) 2300 else 1600

@Composable
internal fun MediaBody(def: SystemDef, game: Game, accent: Color, size: Dp, loader: ImageLoader, video: Clip?, spin: () -> Float = { 0f }) {
    val real = game.media
    if (real != null) {
        // La imagen real del soporte no tiene hueco para el vídeo: le cede el sitio.
        Swap(video, size) {
            AsyncImage(model = real, imageLoader = loader, contentDescription = game.title, contentScale = ContentScale.Fit, modifier = Modifier.size(size))
        }
        return
    }
    DISCS[def.id]?.let { return DiscCover(it, game, accent, size, loader, video, spin) }
    val flat = CARTRIDGES[def.id] ?: return
    val cart = if (standsUpright(def)) TURNED.getOrPut(def.id) { flat.turned() } else flat
    val box = size * 0.97f
    val w = if (cart.aspect >= 1f) box else box * cart.aspect
    val h = if (cart.aspect >= 1f) box / cart.aspect else box
    val left = (size - w) / 2
    val top = (size - h) / 2
    Box(Modifier.size(size)) {
        Canvas(Modifier.fillMaxSize()) {
            val b = Rect(left.toPx(), top.toPx(), (left + w).toPx(), (top + h).toPx())
            val path = cart.outline(b)
            plastic(path, cart.color, b)
            clipPath(path) { cart.details(this, b, accent) }
            well(b.part(cart.label).inflate(b.width * 0.012f), b.width * (cart.radius + 0.012f), depth = 0.5f)
        }
        Art(
            game, accent, loader, crop = cropsMedia(def), video = video,
            modifier = Modifier
                .offset(left + w * cart.label.left, top + h * cart.label.top)
                .size(w * cart.label.width, h * cart.label.height)
                .clip(RoundedCornerShape(w * cart.radius)),
        )
        cart.mark?.let { m ->
            val line = (h * m.height).value
            Box(Modifier.offset(left + w * m.left, top + h * m.top).size(w * m.width, h * m.height), contentAlignment = Alignment.Center) {
                BasicText(
                    def.name.uppercase(), maxLines = 1, softWrap = false,
                    style = text(10, FontWeight.Black, Color.Black.copy(alpha = 0.42f), TextAlign.Center).copy(
                        fontSize = (line * 0.74f).sp, letterSpacing = (line * 0.02f).sp, fontStyle = FontStyle.Italic,
                        shadow = Shadow(Color.White.copy(alpha = 0.22f), Offset(0f, 1.5f), 0f),
                    ),
                )
            }
        }
        cart.title?.let { t ->
            val line = (h * t.height).value
            Box(Modifier.offset(left + w * t.left, top + h * t.top).size(w * t.width, h * t.height), contentAlignment = Alignment.Center) {
                BasicText(
                    game.title.uppercase(), maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = text(15, FontWeight.Black, Color.White, TextAlign.Center).copy(
                        fontSize = (line * 0.33f).sp, lineHeight = (line * 0.40f).sp,
                        shadow = Shadow(Color.Black.copy(alpha = 0.7f), Offset(0f, 1.5f), 4f),
                    ),
                )
            }
        }
        Canvas(Modifier.fillMaxSize()) {
            // Brillo del papel de la etiqueta.
            val b = Rect(left.toPx(), top.toPx(), (left + w).toPx(), (top + h).toPx())
            val label = b.part(cart.label)
            val corner = CornerRadius(b.width * cart.radius)
            drawRoundRect(
                Brush.linearGradient(
                    0f to Color.White.copy(alpha = 0.10f), 0.38f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.10f),
                    start = label.topLeft, end = label.bottomRight,
                ),
                label.topLeft, label.size, corner,
            )
            drawRoundRect(Color.Black.copy(alpha = 0.45f), label.topLeft, label.size, corner, style = Stroke(b.width * 0.004f))
        }
    }
}

@Composable
private fun DiscCover(disc: Disc, game: Game, accent: Color, size: Dp, loader: ImageLoader, video: Clip?, spin: () -> Float) {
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
            } else {
                drawIntoCanvas { canvas ->
                    val paint = Paint().apply { color = Color.Black }
                    paint.asFrameworkPaint().setShadowLayer(radius * 0.09f, 0f, radius * 0.05f, Color.Black.copy(alpha = 0.7f).toArgb())
                    canvas.drawCircle(center, radius * 0.99f, paint)
                }
            }
        }
        Art(
            game, accent, loader, crop = true, video = video,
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
private fun Art(game: Game, accent: Color, loader: ImageLoader, crop: Boolean, modifier: Modifier, video: Clip? = null) {
    Box(modifier.background(Brush.verticalGradient(listOf(lerp(accent, Color.Black, 0.35f), lerp(accent, Color.Black, 0.8f)))), contentAlignment = Alignment.Center) {
        val cover = game.cover
        if (cover == null) {
            BasicText(
                game.title, modifier = Modifier.padding(8.dp),
                style = text(15, FontWeight.Bold, align = TextAlign.Center), maxLines = 4, overflow = TextOverflow.Ellipsis,
            )
        } else Label(cover, game, loader, crop)
        // El vídeo ocupa el sitio de la carátula, sobre fondo negro si no lo llena.
        if (video != null) {
            var shown by remember(video) { mutableStateOf(false) }
            val dark by animateFloatAsState(if (shown) 1f else 0f, tween(450), label = "behind")
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dark)))
            Video(video.file, video.quiet, if (crop) Fit.Fill else Fit.Auto) { shown = true }
        }
    }
}

/** La carátula se aparta, fundiéndose, cuando el vídeo ya pinta; el vídeo sale entero en su sitio. */
@Composable
internal fun Swap(video: Clip?, size: Dp, content: @Composable () -> Unit) {
    var shown by remember(video) { mutableStateOf(false) }
    val fade by animateFloatAsState(if (shown && video != null) 0f else 1f, tween(450), label = "swap")
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Box(Modifier.graphicsLayer { alpha = fade }) { content() }
        if (video != null) Video(video.file, video.quiet) { shown = true }
    }
}

@Composable
private fun Label(cover: java.io.File, game: Game, loader: ImageLoader, crop: Boolean) {
    if (!crop) {
        // El difuminado es de Android 12; antes queda la misma copia, solo oscurecida.
        val soft = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(12.dp) else Modifier
        AsyncImage(
            model = cover, imageLoader = loader, contentDescription = null, contentScale = ContentScale.Crop,
            alpha = 0.5f, modifier = Modifier.fillMaxSize().then(soft),
        )
    }
    AsyncImage(
        model = cover, imageLoader = loader, contentDescription = game.title,
        contentScale = if (crop) ContentScale.Crop else ContentScale.Fit, modifier = Modifier.fillMaxSize(),
    )
}
