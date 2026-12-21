package com.kos.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.geometry.isSpecified
import kotlin.math.abs
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntSize
import coil.compose.AsyncImagePainter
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

// Medidas de la caja occidental de cada sistema, en milímetros (ancho × alto × lomo).
private fun carton(wide: Float, tall: Float, deep: Float) = Carton(wide / tall, deep / maxOf(wide, tall))

// Cartón cuadrado de las portátiles de Nintendo.
private val GAME_BOY_BOX = carton(127f, 127f, 22f)

// Caja de DVD: GameCube, Wii y PlayStation 2.
private val DVD_BOX = carton(135f, 190f, 15f)

// Caja de CD.
private val JEWEL_BOX = carton(142f, 125f, 10f)

// Recreativas: no tuvieron caja; una de cartón del tamaño de las de consola.
private val ARCADE_BOX = carton(135f, 185f, 22f)

private val CARTONS = mapOf(
    "gb" to GAME_BOY_BOX, "gbc" to GAME_BOY_BOX, "gba" to GAME_BOY_BOX,
    "nes" to carton(127f, 178f, 22f),
    // Super Nintendo y Nintendo 64: cartón apaisado.
    "snes" to carton(178f, 127f, 25f), "n64" to carton(178f, 127f, 30f),
    "nds" to carton(137f, 125f, 15f), "n3ds" to carton(137f, 125f, 15f),
    "gc" to DVD_BOX, "wii" to DVD_BOX, "ps2" to DVD_BOX,
    "switch" to carton(105f, 170f, 11f),
    "switch2" to carton(105f, 170f, 11f),
    // Estuches de plástico de Sega.
    "mastersystem" to carton(125f, 180f, 24f), "megadrive" to carton(130f, 180f, 28f),
    "gamegear" to carton(125f, 180f, 22f), "sega32x" to carton(130f, 180f, 25f),
    "dreamcast" to JEWEL_BOX, "psx" to JEWEL_BOX, "tg16" to JEWEL_BOX,
    "psp" to carton(100f, 170f, 14f),
    "ngpc" to carton(105f, 125f, 20f), "neogeo" to carton(190f, 254f, 38f),
    // Sin caja de tienda: una genérica, para que no se queden planos junto a los demás.
    "arcade" to ARCADE_BOX, "cps" to ARCADE_BOX, "cps1" to ARCADE_BOX, "cps2" to ARCADE_BOX, "cps3" to ARCADE_BOX,
    "naomi" to ARCADE_BOX, "naomi2" to ARCADE_BOX, "atomiswave" to ARCADE_BOX,
    "pico8" to carton(127f, 127f, 15f),
)

/** Las cajas apaisadas se hacen más anchas que el hueco, para que no queden pequeñas junto a las demás. */
private const val WIDE_ASPECT = 1.2f
private const val WIDE_FLOW = 1.15f

/** Lo que hay que separar las carátulas de ese sistema en el carrusel en perspectiva, respecto a lo normal. */
fun cartonSpread(def: SystemDef): Float = if ((CARTONS[def.id]?.aspect ?: 1f) > WIDE_ASPECT) WIDE_FLOW else 1f

/** Cuánto puede apartarse la proporción de una carátula de la de la caja antes de dejar de estirarla. */
private const val CARTON_FIT = 0.2f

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

/** Franjas en que se pinta el reflejo de una caja, cada una más tenue que la de encima. */
private const val MIRROR_BANDS = 14

/** En el carrusel en perspectiva, lo que está girada cada carátula: la caja gira sus propias caras. */
internal val LocalFlowAngle = compositionLocalOf<(() -> Float)?> { null }

private val ALWAYS: (Float) -> Boolean = { true }
private val FRONT: (Float) -> Boolean = { it >= 0f }
private val BEHIND: (Float) -> Boolean = { it < 0f }

/**
 * Una cara de la caja, a [z] de su centro y girada lo que diga [turn]. Apoyada en el suelo ([flowing])
 * gira sobre su base, que es donde empieza el reflejo: [up] dice si es la caja o el reflejo.
 */
private fun Modifier.cartonFace(
    turn: () -> Float, flowing: Boolean, pitch: Float, depth: Float, z: Float, up: Boolean = true, shown: (Float) -> Boolean = ALWAYS,
): Modifier = graphicsLayer {
    val angle = turn()
    val rad = Math.toRadians(angle.toDouble())
    val nod = Math.toRadians(pitch.toDouble())
    if (flowing) transformOrigin = TransformOrigin(0.5f, if (up) 1f else 0f)
    rotationY = angle
    rotationX = -pitch
    cameraDistance = (if (flowing) 16f else 14f) * density
    translationX = z * depth * sin(rad).toFloat()
    translationY = z * depth * (sin(nod) * cos(rad)).toFloat()
    alpha = if (shown(cos(rad).toFloat())) 1f else 0f
}

/** En perspectiva la caja va arriba y el reflejo debajo; suelta, centrada en su hueco. */
private fun BoxScope.cartonPlace(flowing: Boolean, size: Dp, h: Dp): Modifier =
    if (flowing) Modifier.align(Alignment.TopCenter).offset(y = size - h) else Modifier.align(Alignment.Center)

/**
 * El lomo y los cantos: rebanadas de cartón liso tras la cara. Van aparte para que no se rehagan ni se
 * repinten cuando a la caja le cambia otra cosa (la eligen, le llega la imagen): al pasar de juego eso
 * ocurría en varias cajas a la vez, y eran ocho capas por caja.
 */
@Composable
private fun BoxScope.CartonEdges(
    turn: () -> Float, turned: State<Int>, edge: State<Color>, flowing: Boolean, pitch: Float, depth: Float, size: Dp, w: Dp, h: Dp, mirror: Float,
) {
    for (n in 0 until CARTON_EDGE) {
        Box(
            cartonPlace(flowing, size, h).cartonFace(turn, flowing, pitch, depth, -0.5f + n.toFloat() / CARTON_EDGE).size(w, h).drawBehind {
                // Cartón liso, más claro hacia la cara. De cada rebanada solo asoma una franja por un lado:
                // el degradado va en esa franja, y así bastan pocas capas para un canto sin escalones de color.
                // El color se lee al pintar: cuando llega el de la carátula, basta repintar.
                val tint = edge.value
                fun tone(at: Float) = lerp(lerp(tint, Color.Black, 0.62f), lerp(tint, Color.Black, 0.12f), at)
                val far = tone(n.toFloat() / CARTON_EDGE)
                val near = tone((n + 1f) / CARTON_EDGE)
                val band = depth / CARTON_EDGE * 0.8f
                // Solo se pinta el marco: el centro lo tapan siempre la cara o el dorso, y rellenarlo
                // en cada rebanada de cada caja era lo que más le costaba a la GPU.
                val strip = depth / CARTON_EDGE * 2f
                drawRect(near, size = Size(strip, this.size.height))
                drawRect(near, Offset(this.size.width - strip, 0f), Size(strip, this.size.height))
                if (pitch != 0f) {
                    drawRect(near, Offset(strip, 0f), Size(this.size.width - strip * 2, strip))
                    drawRect(near, Offset(strip, this.size.height - strip), Size(this.size.width - strip * 2, strip))
                }
                drawRect(Brush.horizontalGradient(listOf(far, near), 0f, band), size = Size(band, this.size.height))
                drawRect(Brush.horizontalGradient(listOf(near, far), this.size.width - band, this.size.width), Offset(this.size.width - band, 0f), Size(band, this.size.height))
                // El lomo también se refleja en el suelo, por el lado que se ve: sin él, al reflejo le faltaba el canto.
                val side = turned.value
                if (flowing && Fx.reflections && side != 0) {
                    val wide = depth / CARTON_EDGE
                    drawRect(
                        Brush.verticalGradient(listOf(near.copy(alpha = 0.38f), near.copy(alpha = 0f)), this.size.height, this.size.height + mirror),
                        Offset(if (side > 0) 0f else this.size.width - wide, this.size.height), Size(wide, mirror),
                    )
                }
            },
        )
    }
}

/**
 * Reflejo: la misma carátula boca abajo, que se desvanece hacia el suelo. Se pinta en franjas, cada una
 * algo más tenue: sin capa aparte (que en cada caja costaba fluidez) ni taparla con el color del fondo
 * (que dejaba una losa oscura bajo las cajas). Aparte, como los cantos, para no repintarlo sin motivo.
 */
@Composable
private fun BoxScope.CartonMirror(painter: AsyncImagePainter, turn: () -> Float, depth: Float, size: Dp, w: Dp, h: Dp) {
    Box(
        Modifier.align(Alignment.TopCenter).offset(y = size).cartonFace(turn, true, 0f, depth, 0.5f, up = false, shown = FRONT)
            .size(w, size * 0.3f).drawBehind {
                // La imagen ya cargada, tal cual: pedirle transparencia al pintor de Coil le hace anotar
                // un estado en pleno dibujo, y eso obligaba a repintar sin parar.
                val loaded = (painter.state as? AsyncImagePainter.State.Success)?.result?.drawable
                val image = (loaded as? android.graphics.drawable.BitmapDrawable)?.bitmap?.asImageBitmap() ?: return@drawBehind
                val tall = h.toPx()
                val whole = IntSize(this.size.width.roundToInt(), tall.roundToInt())
                val step = this.size.height / MIRROR_BANDS
                for (n in 0 until MIRROR_BANDS) {
                    withTransform({
                        clipRect(0f, n * step, this.size.width, (n + 1) * step)
                        scale(1f, -1f, Offset(0f, tall / 2))
                    }) { drawImage(image, dstSize = whole, alpha = 0.38f * (1f - (n + 0.5f) / MIRROR_BANDS)) }
                }
            },
    )
}

/**
 * La carátula del juego como su caja de cartón, con grosor: el lomo y los cantos son rebanadas de
 * cartón liso tras la cara, desplazadas según el giro.
 * Sale recta y quieta; la elegida ([tilt]) se deja girar con el dedo. Con el efecto 3D apagado es solo la cara.
 * En el carrusel en perspectiva ([flow]) se apoya en el suelo, con su reflejo, y gira lo que él diga.
 */
@Composable
internal fun CartonCover(def: SystemDef, game: Game, size: Dp, video: Clip?, tilt: Boolean, flow: (() -> Float)? = null) {
    val carton = CARTONS.getValue(def.id)
    val cover = game.cover ?: return
    val painter = rememberAsyncImagePainter(
        model = gameImage(cover, game), imageLoader = imageLoader(LocalContext.current),
        onState = {
            if (it is AsyncImagePainter.State.Success) keepSeen(game, it) else if (it is AsyncImagePainter.State.Error) imageFailed(cover)
        },
    )
    // El canto toma el color principal de la carátula: se calcula una vez por imagen, fuera del hilo de dibujo.
    // Ya calculado, no hace falta ni la corrutina: al pasar juegos se crea una caja por paso.
    val edge = remember(cover) { mutableStateOf(EDGES[cover.path] ?: PLAIN_EDGE) }
    if (EDGES[cover.path] == null) LaunchedEffect(cover) {
        edge.value = withContext(Dispatchers.IO) { mainColor(cover) }.also { EDGES[cover.path] = it }
    }
    val hand = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    // Al dejar de ser la elegida vuelve a su sitio; solo hay algo que deshacer si la han girado con el dedo.
    val solid = Fx.depth != Amount.Off
    DisposableEffect(tilt, game.file, solid) { onDispose { if (hand.value != 0f || hand.isRunning) scope.launch { hand.snapTo(0f) } } }
    val settle: () -> Unit = {
        scope.launch {
            hand.animateTo((hand.value / 360f).roundToInt() * 360f, spring(dampingRatio = 0.62f, stiffness = 140f))
            hand.snapTo(0f)
        }
    }
    // La cara tiene la proporción de la caja del sistema y la carátula se ajusta a ella. Si la imagen es
    // de otra forma (otra región, una carátula apaisada), manda la suya: estirarla la deformaría.
    // Derivada: al llegar la imagen la caja solo se rehace si de verdad cambia de forma.
    val aspect by remember(painter, carton) {
        derivedStateOf {
            val real = painter.intrinsicSize.takeIf { it.isSpecified && it.width > 0f && it.height > 0f }?.let { it.width / it.height }
            if (real != null && abs(real / carton.aspect - 1f) > CARTON_FIT) real else carton.aspect
        }
    }
    val wide = aspect > WIDE_ASPECT
    val flowing = flow != null
    val side = if (flowing) size * (if (wide) WIDE_FLOW else 1f) else size * (if (wide) 0.94f else 0.86f)
    val w = if (aspect >= 1f) side else side * aspect
    val h = if (aspect >= 1f) side / aspect else side
    val depth = if (solid) with(LocalDensity.current) { side.toPx() } * carton.deep else 0f
    val pitch = if (flowing) 0f else CARTON_PITCH
    val turn = remember(flow, hand) { { (flow?.invoke() ?: 0f) + hand.value } }
    // Hacia qué lado enseña el lomo: solo cambia al cruzar de frente, así que leerlo al dibujar no repinta en cada fotograma.
    val turned = remember(turn) { derivedStateOf { turn().let { if (it > 0.5f) 1 else if (it < -0.5f) -1 else 0 } } }
    val mirror = with(LocalDensity.current) { size.toPx() } * 0.3f
    Box(
        // En perspectiva baja un poco: con el reflejo debajo quedaba pegada arriba.
        Modifier.offset(y = if (flowing) size * 0.12f else 0.dp).size(if (w > size) w else size, if (flowing) size * 1.3f else size).pointerInput(tilt, solid) {
            if (!tilt || !solid) return@pointerInput
            detectHorizontalDragGestures(onDragEnd = settle, onDragCancel = settle) { change, by ->
                change.consume()
                scope.launch { hand.snapTo(hand.value + by / this@pointerInput.size.width * 240f) }
            }
        },
    ) {
        // De frente no se ve el grosor: las rebanadas solo existen mientras está girada.
        if (solid && (flowing || tilt)) {
            CartonEdges(turn, turned, edge, flowing, pitch, depth, size, w, h, mirror)
            // El dorso: cartón liso con el recuadro del texto. Solo se llega a ver girando la caja con el dedo.
            if (tilt) Box(
                cartonPlace(flowing, size, h).cartonFace(turn, flowing, pitch, depth, -0.5f, shown = BEHIND).size(w, h).drawBehind {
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
            cartonPlace(flowing, size, h).cartonFace(turn, flowing, pitch, depth, 0.5f, shown = FRONT).size(w, h).drawWithContent {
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
            Swap(video, if (w < h) w else h, dim = true) { veil -> Image(painter, game.title, contentScale = ContentScale.FillBounds, modifier = Modifier.requiredSize(w, h).then(veil)) }
        }
        if (flowing && Fx.reflections) CartonMirror(painter, turn, depth, size, w, h)
    }
}
