package com.kos.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.TransformOrigin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.launch

/** Caja de cartón de los juegos de un sistema: ancho / alto de la cara y grosor, en fracción del lado mayor. */
private class Carton(val aspect: Float, val deep: Float)

// Game Boy y Game Boy Color (edición occidental): 127 × 127 mm de cara y 22 de lomo.
private val GAME_BOY_BOX = Carton(aspect = 1f, deep = 0.173f)

private val CARTONS = mapOf("gb" to GAME_BOY_BOX, "gbc" to GAME_BOY_BOX)

/** Hay caja modelada para ese sistema. */
fun hasCarton(def: SystemDef): Boolean = def.id in CARTONS

private const val CARTON_PITCH = 5f

/** Color del canto mientras no se sabe el de la carátula, o si no se puede leer. */
private val PLAIN_EDGE = Color(0xFF62656E)

/** Color principal de cada carátula ya calculado, por ruta. */
private val EDGES = java.util.concurrent.ConcurrentHashMap<String, Color>()

/**
 * Color principal de una imagen: se lee muy reducida, se agrupan sus píxeles por tono parecido y se
 * devuelve la media del grupo con más peso, contando más los colores vivos que los grises.
 */
private fun mainColor(file: java.io.File): Color {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 32) sample *= 2
    val small = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return PLAIN_EDGE
    val weight = FloatArray(512)
    val sums = Array(512) { FloatArray(3) }
    val pixels = IntArray(small.width * small.height)
    small.getPixels(pixels, 0, small.width, 0, 0, small.width, small.height)
    small.recycle()
    for (pixel in pixels) {
        val r = pixel shr 16 and 0xFF
        val g = pixel shr 8 and 0xFF
        val b = pixel and 0xFF
        val high = maxOf(r, g, b)
        val vivid = if (high == 0) 0f else (high - minOf(r, g, b)) / high.toFloat()
        val by = 0.12f + vivid * (high / 255f)
        val group = (r shr 5 shl 6) or (g shr 5 shl 3) or (b shr 5)
        weight[group] += by
        sums[group][0] += r * by; sums[group][1] += g * by; sums[group][2] += b * by
    }
    val best = weight.indices.maxByOrNull { weight[it] } ?: return PLAIN_EDGE
    if (weight[best] <= 0f) return PLAIN_EDGE
    return Color(sums[best][0] / weight[best] / 255f, sums[best][1] / weight[best] / 255f, sums[best][2] / weight[best] / 255f)
}

/** Rebanadas con las que se hace el lomo. */
private const val CARTON_EDGE = 8

/** En el carrusel en perspectiva, lo que está girada cada carátula: la caja gira sus propias caras. */
internal val LocalFlowAngle = compositionLocalOf<(() -> Float)?> { null }

/**
 * La carátula del juego como su caja de cartón, con grosor: el lomo y los cantos son rebanadas de
 * cartón liso tras la cara, desplazadas según el giro.
 * Sale recta y quieta; la elegida ([tilt]) se deja girar con el dedo.
 * En el carrusel en perspectiva ([flow]) se apoya en el suelo, con su reflejo, y gira lo que él diga.
 */
@Composable
internal fun CartonCover(def: SystemDef, game: Game, size: Dp, video: Clip?, tilt: Boolean, flow: (() -> Float)? = null) {
    val carton = CARTONS.getValue(def.id)
    val cover = game.cover ?: return
    val painter = rememberAsyncImagePainter(model = cover, imageLoader = imageLoader(LocalContext.current))
    // El canto toma el color principal de la carátula: se calcula una vez por imagen, fuera del hilo de dibujo.
    val edge by produceState(EDGES[cover.path] ?: PLAIN_EDGE, cover) {
        value = EDGES[cover.path] ?: withContext(Dispatchers.IO) { mainColor(cover) }.also { EDGES[cover.path] = it }
    }
    val hand = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(tilt, game) { hand.snapTo(0f) }
    val settle: () -> Unit = {
        scope.launch {
            hand.animateTo((hand.value / 360f).roundToInt() * 360f, spring(dampingRatio = 0.62f, stiffness = 140f))
            hand.snapTo(0f)
        }
    }
    val side = if (flow != null) size else size * 0.86f
    val w = if (carton.aspect >= 1f) side else side * carton.aspect
    val h = if (carton.aspect >= 1f) side / carton.aspect else side
    val depth = with(LocalDensity.current) { side.toPx() } * carton.deep
    val pitch = if (flow != null) 0f else CARTON_PITCH
    // Apoyada en el suelo gira sobre su base, que es donde empieza el reflejo: [up] dice si es la caja o el reflejo.
    fun Modifier.face(z: Float, up: Boolean = true, shown: (Float) -> Boolean = { true }): Modifier = graphicsLayer {
        val angle = (flow?.invoke() ?: 0f) + hand.value
        val rad = Math.toRadians(angle.toDouble())
        val nod = Math.toRadians(pitch.toDouble())
        if (flow != null) transformOrigin = TransformOrigin(0.5f, if (up) 1f else 0f)
        rotationY = angle
        rotationX = -pitch
        cameraDistance = (if (flow != null) 16f else 14f) * density
        translationX = z * depth * sin(rad).toFloat()
        translationY = z * depth * (sin(nod) * cos(rad)).toFloat()
        alpha = if (shown(cos(rad).toFloat())) 1f else 0f
    }
    // En perspectiva la caja va arriba y el reflejo debajo; suelta, centrada en su hueco.
    fun BoxScope.place(): Modifier = if (flow != null) Modifier.align(Alignment.TopCenter).offset(y = size - h) else Modifier.align(Alignment.Center)
    Box(
        // En perspectiva baja un poco: con el reflejo debajo quedaba pegada arriba.
        Modifier.offset(y = if (flow != null) size * 0.12f else 0.dp).size(size, if (flow != null) size * 1.3f else size).pointerInput(tilt) {
            if (!tilt) return@pointerInput
            detectHorizontalDragGestures(onDragEnd = settle, onDragCancel = settle) { change, by ->
                change.consume()
                scope.launch { hand.snapTo(hand.value + by / this@pointerInput.size.width * 240f) }
            }
        },
    ) {
        // De frente no se ve el grosor: las rebanadas solo existen mientras está girada.
        if (flow != null || tilt) {
            for (n in 0 until CARTON_EDGE) {
                // Cartón liso, más claro hacia la cara. De cada rebanada solo asoma una franja por un lado:
                // el degradado va en esa franja, y así bastan pocas capas para un canto sin escalones de color.
                fun tone(at: Float) = lerp(lerp(edge, Color.Black, 0.62f), lerp(edge, Color.Black, 0.12f), at)
                val far = tone(n.toFloat() / CARTON_EDGE)
                val near = tone((n + 1f) / CARTON_EDGE)
                Box(
                    place().face(-0.5f + n.toFloat() / CARTON_EDGE).size(w, h).drawBehind {
                        val band = depth / CARTON_EDGE * 0.8f
                        drawRect(near)
                        drawRect(Brush.horizontalGradient(listOf(far, near), 0f, band), size = Size(band, this.size.height))
                        drawRect(Brush.horizontalGradient(listOf(near, far), this.size.width - band, this.size.width), Offset(this.size.width - band, 0f), Size(band, this.size.height))
                    },
                )
            }
            // El dorso: cartón liso con el recuadro del texto. Solo se llega a ver girando la caja con el dedo.
            if (tilt) Box(
                place().face(-0.5f) { it < 0f }.size(w, h).drawBehind {
                    drawRect(Brush.verticalGradient(listOf(Color(0xFF3A3C42), Color(0xFF24262B))))
                    val pad = this.size.width * 0.09f
                    drawRect(Color.White.copy(alpha = 0.06f), Offset(pad, pad), Size(this.size.width - pad * 2, this.size.height * 0.42f))
                    for (line in 0 until 5) {
                        val y = this.size.height * (0.60f + 0.055f * line)
                        drawLine(Color.White.copy(alpha = 0.14f), Offset(pad, y), Offset(this.size.width - pad * (1f + 0.6f * (line % 3)), y), this.size.height * 0.014f)
                    }
                },
            )
        }
        Box(
            place().face(0.5f) { it >= 0f }.size(w, h).drawWithContent {
                drawContent()
                // El pliegue del lomo, el satinado del cartón y el borde.
                val fold = this.size.width * 0.035f
                drawRect(Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.Transparent), 0f, fold), size = Size(fold, this.size.height))
                drawRect(
                    Brush.linearGradient(
                        0f to Color.White.copy(alpha = 0.07f), 0.4f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.10f),
                        start = Offset.Zero, end = Offset(this.size.width, this.size.height),
                    ),
                )
                drawRect(Color.Black.copy(alpha = 0.35f), style = Stroke(this.size.width * 0.004f))
            },
            contentAlignment = Alignment.Center,
        ) {
            Swap(video, w) { Image(painter, game.title, contentScale = ContentScale.FillBounds, modifier = Modifier.size(w, h)) }
        }
        if (flow != null) {
            // Reflejo: la misma carátula boca abajo, fundida con el fondo.
            Box(
                Modifier.align(Alignment.TopCenter).offset(y = size).face(0.5f, up = false) { it >= 0f }
                    .size(w, size * 0.3f).clipToBounds().drawWithContent {
                        drawContent()
                        drawRect(Brush.verticalGradient(listOf(Ink.copy(alpha = 0.62f), Ink)))
                    },
            ) {
                Image(
                    painter, null, contentScale = ContentScale.FillBounds,
                    modifier = Modifier.wrapContentHeight(Alignment.Top, unbounded = true).size(w, h).graphicsLayer { scaleY = -1f },
                )
            }
        }
    }
}
