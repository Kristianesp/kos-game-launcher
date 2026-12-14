package com.kos.app

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.withFrameNanos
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
)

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
    drawPath(path, Brush.verticalGradient(listOf(lerp(color, Color.White, 0.16f), color, lerp(color, Color.Black, 0.22f)), b.top, b.bottom))
    clipPath(path) {
        // Luz en la arista de arriba y penumbra en la de abajo.
        drawPath(path, Color.White.copy(alpha = 0.30f), style = Stroke(b.width * 0.014f))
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
    aspect = 0.88f, color = Color(0xFFB5B6B9), label = Rect(0.095f, 0.205f, 0.905f, 0.845f), radius = 0.03f,
    // La esquina de arriba a la derecha lleva la muesca que traba el cartucho en la consola.
    outline = { b -> minus(rounded(b, b.width * 0.04f), Path().apply { addRect(b.part(0.895f, -0.01f, 1.01f, 0.055f)) }) },
    details = { b, _ ->
        // Banda rebajada del rótulo, con las estrías de agarre a su derecha.
        well(b.part(0.075f, 0.04f, 0.80f, 0.15f), b.height * 0.055f, depth = 0.16f)
        ridgesV(b.part(0.64f, 0.06f, 0.77f, 0.13f), 4)
        arrow(b.part(0.45f, 0.885f, 0.55f, 0.945f))
    },
)

/** Cartucho de Mega Drive; [stripe] añade la franja de color de los de 32X. */
private fun megaDrive(stripe: Color?) = Cartridge(
    // La etiqueta ocupa casi todo el frente y sube hasta el canto de arriba.
    aspect = 1.53f, color = Color(0xFF1C1C1E), label = Rect(0.185f, 0.022f, 0.83f, 0.895f), radius = 0.012f,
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
    "gbc" to Cartridge(GAME_BOY.aspect, Color(0xFF2A2B30), GAME_BOY.label, GAME_BOY.radius, GAME_BOY.outline, GAME_BOY.details),
    "gba" to Cartridge(
        aspect = 1.42f, color = Color(0xFF606266), label = Rect(0.10f, 0.25f, 0.90f, 0.82f), radius = 0.022f,
        mark = Rect(0.24f, 0.07f, 0.76f, 0.17f),
        // Una sola pieza de hombros redondos; abajo, el pie algo más estrecho que entra en la consola.
        outline = { b ->
            plus(
                rounded(b.part(0f, 0f, 1f, 0.895f), b.width * 0.04f, b.width * 0.04f, b.width * 0.012f),
                rounded(b.part(0.03f, 0.84f, 0.97f, 1f), b.width * 0.02f),
            )
        },
        details = { b, _ ->
            // Cabecera rebajada en trapecio, donde va grabado el nombre de la consola.
            val head = Path().apply {
                moveTo(b.left + b.width * 0.15f, b.top + b.height * 0.045f); lineTo(b.left + b.width * 0.85f, b.top + b.height * 0.045f)
                lineTo(b.left + b.width * 0.80f, b.top + b.height * 0.195f); lineTo(b.left + b.width * 0.20f, b.top + b.height * 0.195f); close()
            }
            drawPath(head, Color.Black.copy(alpha = 0.16f))
            drawPath(head, Shade, style = Stroke(b.width * 0.004f))
            // Costados, que caen hacia atrás, y el escalón del pie.
            for (x in listOf(0.055f, 0.945f)) {
                val at = b.left + b.width * x
                drawLine(Shade, Offset(at, b.top + b.height * 0.24f), Offset(at, b.top + b.height * 0.87f), b.width * 0.005f)
            }
            seam(b, 0.895f)
            arrow(b.part(0.468f, 0.845f, 0.532f, 0.888f))
        },
    ),
    "nes" to Cartridge(
        aspect = 0.90f, color = Color(0xFFA9AAAD), label = Rect(0.215f, 0.04f, 0.955f, 0.80f), radius = 0.01f,
        outline = { b -> rounded(b, b.width * 0.015f) },
        details = { b, _ ->
            // Columna de estrías a la izquierda y el rebaje de abajo con la flecha.
            ridgesH(b.part(0.04f, 0.045f, 0.175f, 0.80f), 18)
            well(b.part(0.04f, 0.835f, 0.96f, 0.955f), b.width * 0.01f, depth = 0.14f)
            arrow(b.part(0.46f, 0.865f, 0.54f, 0.925f))
        },
    ),
    "snes" to Cartridge(
        aspect = 1.30f, color = Color(0xFFADADB0), label = Rect(0.075f, 0.06f, 0.925f, 0.505f), radius = 0.035f,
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
        aspect = 1.50f, color = Color(0xFF909296), label = Rect(0.10f, 0.19f, 0.90f, 0.70f), radius = 0.05f,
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
        aspect = 0.94f, color = Color(0xFF3A3B3F), label = Rect(0.105f, 0.115f, 0.895f, 0.835f), radius = 0.03f,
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
        aspect = 0.64f, color = Color(0xFF18181B), label = Rect(0.06f, 0.33f, 0.94f, 0.955f), radius = 0.04f,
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
        aspect = 1.36f, color = Color(0xFF151517), label = Rect(0.255f, 0.015f, 0.745f, 0.635f), radius = 0.01f,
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
        crop = flat.crop,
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

/** El juego en su cartucho o disco. Si hay una imagen real del soporte, se muestra esa en el mismo hueco. */
@Composable
internal fun MediaCover(def: SystemDef, game: Game, accent: Color, size: Dp, loader: ImageLoader, launch: Boolean = false, video: Clip? = null) {
    if (spins(def)) {
        // El disco coge velocidad, como al cerrar la tapa de la consola, y al soltarlo termina la vuelta.
        val angle = remember { Animatable(0f) }
        LaunchedEffect(launch) {
            if (!launch) {
                if (angle.value != 0f) angle.animateTo(360f, tween(700, easing = LinearOutSlowInEasing))
                angle.snapTo(0f)
                return@LaunchedEffect
            }
            var speed = 0f
            var last = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                val dt = (now - last) / 1e9f
                last = now
                speed = min(speed + SPIN_UP * dt, SPIN_MAX)
                angle.snapTo((angle.value + speed * dt) % 360f)
            }
        }
        Box(Modifier.graphicsLayer { rotationZ = angle.value }) { MediaBody(def, game, accent, size, loader, video) }
        return
    }
    // El cartucho se levanta y baja hasta hacer tope, como al encajarlo en la ranura: acaba a su altura.
    val lift = remember { Animatable(0f) }
    LaunchedEffect(launch) {
        if (!launch) return@LaunchedEffect lift.snapTo(0f)
        lift.animateTo(1f, tween(230, easing = FastOutSlowInEasing))
        lift.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = 420f))
    }
    Box(Modifier.graphicsLayer { translationY = -lift.value * this.size.height * 0.09f }) {
        MediaBody(def, game, accent, size, loader, video)
    }
}

/** Grados por segundo a los que gira el disco y lo que tarda en alcanzarlos. */
private const val SPIN_MAX = 1080f
private const val SPIN_UP = 520f

/** El soporte del sistema es un disco suelto, que gira al abrir el juego; los demás encajan como un cartucho. */
fun spins(def: SystemDef): Boolean = DISCS[def.id]?.shell == false

/** Lo que dura la animación de abrir un juego: el disco necesita tiempo para coger velocidad. */
fun launchMillis(def: SystemDef): Long = if (spins(def)) 3000 else 560

@Composable
private fun MediaBody(def: SystemDef, game: Game, accent: Color, size: Dp, loader: ImageLoader, video: Clip?) {
    val real = game.media
    if (real != null) {
        // La imagen real del soporte no tiene hueco para el vídeo: le cede el sitio.
        Swap(video, size) {
            AsyncImage(model = real, imageLoader = loader, contentDescription = game.title, contentScale = ContentScale.Fit, modifier = Modifier.size(size))
        }
        return
    }
    DISCS[def.id]?.let { return DiscCover(it, game, accent, size, loader, video) }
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
                        fontSize = (line * 0.50f).sp, letterSpacing = (line * 0.05f).sp,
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
                    0f to Color.White.copy(alpha = 0.20f), 0.38f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.12f),
                    start = label.topLeft, end = label.bottomRight,
                ),
                label.topLeft, label.size, corner,
            )
            drawRoundRect(Color.Black.copy(alpha = 0.45f), label.topLeft, label.size, corner, style = Stroke(b.width * 0.004f))
        }
    }
}

@Composable
private fun DiscCover(disc: Disc, game: Game, accent: Color, size: Dp, loader: ImageLoader, video: Clip?) {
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
            // Reflejos en abanico, como la luz sobre un disco.
            val glare = Brush.sweepGradient(
                0.00f to Color.Transparent, 0.07f to Color.White.copy(alpha = 0.26f), 0.14f to Color.Transparent,
                0.50f to Color.Transparent, 0.57f to Color.White.copy(alpha = 0.18f), 0.64f to Color.Transparent,
                1.00f to Color.Transparent,
                center = center,
            )
            drawCircle(glare, (radius + hub) / 2, center, style = Stroke(radius - hub))
            drawCircle(Color.White.copy(alpha = 0.32f), radius * 0.992f, center, style = Stroke(radius * 0.014f))
            drawCircle(Color.Black.copy(alpha = 0.55f), radius, center, style = Stroke(radius * 0.006f))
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
