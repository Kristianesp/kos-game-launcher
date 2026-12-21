package com.kos.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.min

/** Grados por segundo a los que gira el disco y lo que tarda en alcanzarlos. */
private const val SPIN_MAX = 1080f
private const val SPIN_UP = 900f

/**
 * Caída a la ranura: coge impulso hacia arriba, baja deprisa, encuentra el tope de los contactos
 * (avanza despacio) y encaja de golpe, con el chasquido.
 */
private fun plunge() = keyframes<Float> {
    durationMillis = motion(360)
    0f at 0
    -0.04f at motion(70) using FastOutSlowInEasing
    0.42f at motion(160) using LinearEasing
    0.62f at motion(290) using LinearEasing
    1f at motion(360)
}

/** Desde que empieza a caer hasta que encaja: ahí suena el chasquido (el roce va antes). */
private const val SEAT_SOUND_MILLIS = 210L

/** Con el telón echado, lo que se espera para dejar cerrada la ventana de debajo. */
private const val UNDER_MILLIS = 450L

/** Con el telón, el emulador carga mientras tanto: la animación va más ligera, lo justo para taparlo. */
private const val QUICK_MOVE = 200
private const val QUICK_TURN = 440
private const val QUICK_SPIN = 640L

/** Lo que tarda la pantalla en cerrarse en círculo al abrir un juego. */
internal const val IRIS_MILLIS = 300L

/**
 * La pantalla se cierra en círculo al abrir un juego ([launch]), tras [wait], y así queda hasta que
 * se vuelve de él, cuando se abre igual. Para las vistas en las que no hay cartucho que entre.
 */
@Composable
internal fun Iris(launch: Boolean, wait: Long = 0L) {
    if (Fx.motion == Amount.Off) return
    val iris = remember { Animatable(1f) }
    LaunchedEffect(launch) {
        if (!launch) {
            if (iris.value < 1f) iris.animateTo(1f, tween(motion(420), easing = FastOutSlowInEasing))
            return@LaunchedEffect
        }
        if (Curtain.up) {
            // El telón ya lo cierra por encima; aquí solo queda cerrado para cuando se vuelva.
            delay(UNDER_MILLIS)
            iris.snapTo(0f)
            return@LaunchedEffect
        }
        delay(wait)
        iris.animateTo(0f, tween(motion(IRIS_MILLIS).toInt(), easing = LinearOutSlowInEasing))
    }
    Canvas(Modifier.fillMaxSize()) { iris(iris.value) }
}

/** Todo en negro menos un círculo en el centro: con [open] a 1 se ve la pantalla entera y a 0, nada. */
private fun DrawScope.iris(open: Float) {
    if (open >= 1f) return
    val hole = Path().apply {
        fillType = PathFillType.EvenOdd
        addRect(Rect(0f, 0f, size.width, size.height))
        addOval(Rect(Offset(size.width / 2, size.height / 2), hypot(size.width, size.height) / 2 * open))
    }
    drawPath(hole, Color.Black)
}

/**
 * Abrir un juego: lo demás se apaga, el cartucho sale de donde estaba ([spot]), da una vuelta y cae
 * en la ranura que asoma abajo; el disco, en vez de la vuelta, coge velocidad. La pantalla se cierra
 * en círculo y así queda hasta que se vuelve del juego, cuando se abre igual.
 * Los tiempos suman lo que dice [launchMillis]. En el telón ([Curtain]), [seated] avisa de que ya ha entrado
 * y la pantalla no se cierra: debajo está el juego.
 * Sin transiciones no hay entrada ni círculo: solo el sonido del cartucho.
 */
@Composable
internal fun Insert(def: SystemDef, game: Game, accent: Color, spot: Spot, launch: Boolean, tilted: Boolean, under: Boolean = false, seated: (() -> Unit)? = null) {
    if (Fx.motion == Amount.Off) {
        val inside = remember { booleanArrayOf(false) }
        LaunchedEffect(launch) {
            if (launch) CartSounds.play(CartSounds.Kind.Insert) else if (inside[0]) CartSounds.play(CartSounds.Kind.Eject)
            inside[0] = launch
        }
        return
    }
    val veil = remember { Animatable(0f) }
    val move = remember { Animatable(0f) }
    val turn = remember { Animatable(0f) }
    val slot = remember { Animatable(0f) }
    val drop = remember { Animatable(0f) }
    val iris = remember { Animatable(1f) }
    val pitch = remember { Animatable(0f) }
    val here = remember { arrayOf(Offset.Zero) }
    val from = remember(launch) { spot.at?.takeIf { launch && it.isAttached }?.boundsInRoot() }
    // Con poca memoria ([LowMemory]), el tamaño al que el cartucho ya está pintado en la lista, para reutilizarlo.
    val listed = remember(launch) { spot.drawn?.takeIf { LowMemory && from != null } }
    val disc = spins(def)
    // Con la cara plana no da la vuelta: por detrás no hay nada.
    val solid = Fx.depth != Amount.Off
    LaunchedEffect(launch) {
        if (!launch) {
            // Se vuelve del juego: el cartucho sale de la ranura. Con el telón echado solo se está cambiando de juego.
            if (Curtain.up) return@LaunchedEffect
            if (iris.value < 1f) {
                CartSounds.play(CartSounds.Kind.Eject)
                iris.animateTo(1f, tween(motion(420), easing = FastOutSlowInEasing))
            }
            return@LaunchedEffect
        }
        if (under) {
            delay(UNDER_MILLIS)
            iris.snapTo(0f)
            return@LaunchedEffect
        }
        val quick = seated != null || Curtain.up
        veil.snapTo(0f); move.snapTo(0f); turn.snapTo(if (tilted && !disc && solid) spot.yaw else 0f); pitch.snapTo(if (tilted && solid) spot.pitch else 0f); slot.snapTo(0f); drop.snapTo(0f); iris.snapTo(1f)
        coroutineScope {
            launch { veil.animateTo(1f, tween(motion(220))) }
            move.animateTo(1f, tween(motion(if (quick) QUICK_MOVE else 280), easing = FastOutSlowInEasing))
        }
        coroutineScope {
            launch { delay(motion(if (quick) (if (disc) 300L else 60L) else if (disc) 800L else 200L)); slot.animateTo(1f, tween(motion(280), easing = LinearOutSlowInEasing)) }
            // Se pone derecho mientras da la vuelta, para entrar recto en la ranura.
            launch { pitch.animateTo(0f, tween(motion(if (quick) 360 else 520), easing = FastOutSlowInEasing)) }
            if (!disc) {
                val lap = motion(if (quick) QUICK_TURN else 640)
                if (solid) turn.animateTo(360f, tween(lap, easing = FastOutSlowInEasing)) else delay(lap.toLong())
                launch { delay(motion(SEAT_SOUND_MILLIS)); CartSounds.play(CartSounds.Kind.Insert) }
                drop.animateTo(1f, plunge())
                return@coroutineScope
            }
            val spin = launch {
                var speed = 0f
                var last = withFrameNanos { it }
                while (true) {
                    val now = withFrameNanos { it }
                    speed = min(speed + (if (quick || Fx.motion == Amount.Some) SPIN_UP * 2 else SPIN_UP) * (now - last) / 1e9f, SPIN_MAX)
                    turn.snapTo((turn.value + speed * (now - last) / 1e9f) % 360f)
                    last = now
                }
            }
            delay(motion(if (quick) QUICK_SPIN else 1300L))
            launch { delay(motion(SEAT_SOUND_MILLIS)); CartSounds.play(CartSounds.Kind.Insert) }
            drop.animateTo(1f, plunge())
            spin.cancel()
        }
        if (seated != null) seated() else iris.animateTo(0f, tween(motion(300), easing = LinearOutSlowInEasing))
    }
    BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { here[0] = it.positionInRoot() }) {
        val wide = constraints.maxWidth.toFloat()
        val tall = constraints.maxHeight.toFloat()
        val density = LocalDensity.current
        val side = min(tall * 0.66f, wide * 0.62f)
        val grow = mediaGrow(def, game)
        val bar = with(density) { 44.dp.toPx() }
        val gap = with(density) { 12.dp.toPx() }
        // Por debajo de la boca de la ranura el cartucho ya no se ve: está dentro.
        val mouth = tall - bar + gap * 1.5f
        if (launch && !under) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = veil.value }.background(Ink).then(backdrop(def)))
            Canvas(Modifier.fillMaxSize()) {
                val top = tall - bar * slot.value
                val width = side * 1.14f
                val body = Brush.verticalGradient(listOf(lerp(Ink, accent, 0.62f), lerp(Ink, accent, 0.3f)), top, tall)
                drawRoundRect(body, Offset((wide - width) / 2, top), Size(width, bar * 2), CornerRadius(gap * 1.4f))
                drawRoundRect(Color.White.copy(alpha = 0.16f), Offset((wide - width) / 2, top), Size(width, bar * 2), CornerRadius(gap * 1.4f), style = Stroke(gap / 8))
                val hole = Rect((wide - side) / 2, top + gap, (wide + side) / 2, top + gap * 2)
                drawRoundRect(Color.Black, hole.topLeft, hole.size, CornerRadius(gap / 2))
                drawRoundRect(accent.copy(alpha = 0.25f + 0.75f * drop.value.coerceIn(0f, 1f)), hole.topLeft, hole.size, CornerRadius(gap / 2), style = Stroke(gap / 6))
            }
            Box(Modifier.fillMaxSize().drawWithContent { clipRect(bottom = mouth) { this@drawWithContent.drawContent() } }) {
                Box(
                    Modifier.size(with(density) { side.toDp() }).graphicsLayer {
                        val go = move.value
                        val start = from?.let { Rect(it.topLeft - here[0], it.size) } ?: Rect(Offset(wide / 2, tall * 0.44f), side / 2)
                        // Sale del tamaño con que se veía en la lista (los cartuchos alargados, algo mayores que su hueco).
                        val first = start.width * grow / side
                        val scale = first + (1f - first) * go
                        val top = tall * 0.44f - side / 2
                        scaleX = scale
                        scaleY = scale
                        translationX = start.center.x + (wide / 2 - start.center.x) * go - side / 2
                        translationY = start.center.y - side / 2 + (top - (start.center.y - side / 2)) * go + drop.value * (mouth - top)
                        rotationZ = if (disc) turn.value else 0f
                        alpha = if (drop.value < 1f) 1f else 0f
                    },
                ) {
                    if (listed != null) {
                        // Con poca memoria, el cartucho al tamaño de la lista (sus imágenes ya pintadas) y agrandado por la capa:
                        // pintar otro juego de imágenes mayores, justo cuando arranca el juego, era memoria y tiempo de más.
                        val up = side / with(density) { listed.toPx() }
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Box(Modifier.requiredSize(listed).graphicsLayer { scaleX = up; scaleY = up }) {
                                Solid(def, game, accent, listed, imageLoader(LocalContext.current), null, thick = !disc && solid, roll = { if (disc) turn.value else 0f }, pitch = { pitch.value }) { if (disc) 0f else turn.value }
                            }
                        }
                    } else {
                        Solid(def, game, accent, with(density) { side.toDp() }, imageLoader(LocalContext.current), null, thick = !disc && solid, roll = { if (disc) turn.value else 0f }, pitch = { pitch.value }) { if (disc) 0f else turn.value }
                    }
                }
            }
        }
        Canvas(Modifier.fillMaxSize()) { iris(iris.value) }
    }
}
