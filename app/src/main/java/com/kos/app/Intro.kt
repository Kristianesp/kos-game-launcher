package com.kos.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import android.os.SystemClock
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlin.math.ceil
import kotlin.math.hypot

private val Glow = Color(0xFFE8922E)
private const val ENTER_MS = 1000
private const val HOLD_MS = 350L
private const val EXIT_MS = 700

/** Filas de la rejilla en la que se deshace la pantalla al terminar. */
private const val TILE_ROWS = 9

private fun window(value: Float, from: Float, to: Float): Float = ((value - from) / (to - from)).coerceIn(0f, 1f)
private fun smooth(t: Float): Float = t * t * (3 - 2 * t)
private fun settle(t: Float): Float = 1 - (1 - t) * (1 - t) * (1 - t)

/** Llega pasándose un poco y vuelve: el «pop» del icono. */
private fun overshoot(t: Float): Float = 1 + 2.70158f * (t - 1) * (t - 1) * (t - 1) + 1.70158f * (t - 1) * (t - 1)

/** Telón negro que se deshace en baldosas desde el centro según avanza [out], de 0 a 1. */
internal fun DrawScope.curtain(out: Float) {
    if (out <= 0f) return drawRect(Color.Black)
    val cell = size.height / TILE_ROWS
    val columns = ceil(size.width / cell).toInt()
    val left = (size.width - columns * cell) / 2
    val reach = hypot(size.width / 2, size.height / 2)
    for (row in 0 until TILE_ROWS) for (column in 0 until columns) {
        val cx = left + (column + 0.5f) * cell
        val cy = (row + 0.5f) * cell
        val gone = smooth((out * 1.7f - hypot(cx - size.width / 2, cy - size.height / 2) / reach * 0.7f).coerceIn(0f, 1f))
        if (gone >= 1f) continue
        val side = if (gone == 0f) cell + 1 else cell * (1 - gone)
        drawRect(lerp(Color.Black, Glow, gone * 0.6f), Offset(cx - side / 2, cy - side / 2), Size(side, side))
    }
}

/**
 * Al despertar la consola, la pantalla se deshace en baldosas como al entrar, sin el icono.
 * [start] es el momento en que empieza a deshacerse; hasta entonces sigue en negro. Lo que se ve
 * depende solo del reloj: con dos pantallas, las dos ventanas van a la vez con el mismo [start].
 */
@Composable
fun Wake(start: Long) {
    // Sin transiciones la pantalla vuelve sin más.
    if (Fx.motion == Amount.Off) return
    fun at() = ((SystemClock.uptimeMillis() - start).toFloat() / motion(EXIT_MS).coerceAtLeast(1)).coerceIn(0f, 1f)
    val out = remember(start) { mutableFloatStateOf(at()) }
    LaunchedEffect(start) {
        while (out.floatValue < 1f) {
            withFrameNanos { }
            out.floatValue = at()
        }
    }
    Canvas(Modifier.fillMaxSize()) { if (out.floatValue < 1f) curtain(out.floatValue) }
}

/** El panel tarda un instante en encenderse: lo que se espera en negro antes de deshacer la pantalla. */
internal const val WAKE_MS = 250L

/** Lo más que espera la pantalla principal a que vuelva la ventana de la otra, para deshacerse a la vez. */
internal const val WAKE_WAIT_MS = 1200L

/**
 * Entrada de la app: el icono aparece con un destello y, cuando la biblioteca
 * ya está cargada debajo, la pantalla se deshace en píxeles desde el centro.
 */
@Composable
fun Intro(ready: Boolean, onDone: () -> Unit) {
    val enter = remember { Animatable(0f) }
    val exit = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(motion(ENTER_MS), easing = LinearEasing)) }
    LaunchedEffect(ready) {
        if (!ready) return@LaunchedEffect
        snapshotFlow { enter.value >= 1f }.first { it }
        delay(motion(HOLD_MS))
        exit.animateTo(1f, tween(motion(EXIT_MS), easing = LinearEasing))
        onDone()
    }
    val icon = ImageBitmap.imageResource(R.mipmap.ic_launcher_foreground)

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        // Telón negro: entero al principio y, al salir, cada baldosa se encoge según su distancia al centro.
        Canvas(Modifier.fillMaxSize()) { curtain(exit.value) }
        Column(
            Modifier.graphicsLayer {
                alpha = 1 - window(exit.value, 0f, 0.3f)
                val grow = 1 + exit.value * 0.25f
                scaleX = grow
                scaleY = grow
            },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Canvas(
                Modifier.size(190.dp).graphicsLayer {
                    alpha = window(enter.value, 0f, 0.25f)
                    val pop = 0.55f + 0.45f * overshoot(window(enter.value, 0f, 0.5f))
                    scaleX = pop
                    scaleY = pop
                    compositingStrategy = CompositingStrategy.Offscreen
                },
            ) {
                // El dibujo ocupa el centro del recurso; se amplía sin suavizar para que el píxel quede nítido.
                val crop = icon.width * 240 / 496
                val start = (icon.width - crop) / 2
                drawImage(
                    icon, IntOffset(start, start), IntSize(crop, crop),
                    dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.None,
                )
                // Destello que cruza el icono en diagonal, solo sobre sus píxeles.
                val sweep = window(enter.value, 0.42f, 0.85f)
                if (sweep > 0f && sweep < 1f) {
                    val x = size.width * (-0.6f + 2.2f * sweep)
                    drawRect(
                        Brush.linearGradient(
                            listOf(Color.Transparent, Color.White.copy(alpha = 0.75f), Color.Transparent),
                            start = Offset(x - size.width * 0.28f, 0f), end = Offset(x + size.width * 0.28f, size.height * 0.5f),
                        ),
                        blendMode = BlendMode.SrcAtop,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            val line = settle(window(enter.value, 0.4f, 0.85f))
            Canvas(Modifier.size(150.dp, 2.dp)) {
                val half = size.width / 2 * line
                drawRect(
                    Brush.horizontalGradient(listOf(Color.Transparent, Glow, Color.Transparent), size.width / 2 - half, size.width / 2 + half),
                    Offset(size.width / 2 - half, 0f), Size(half * 2, size.height),
                )
            }
            Spacer(Modifier.height(9.dp))
            BasicText(
                "GAME LAUNCHER",
                modifier = Modifier.graphicsLayer { val show = settle(window(enter.value, 0.5f, 1f)); alpha = show; translationY = (1 - show) * 8.dp.toPx() },
                style = TextStyle(color = Color(0xFF9A9DA6), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 6.sp),
            )
        }
    }
}
