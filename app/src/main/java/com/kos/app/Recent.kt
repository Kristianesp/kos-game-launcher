package com.kos.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import java.io.File
import kotlin.math.min

/** Foto de un juego en el momento de cerrarlo, que RetroArch deja junto a su estado. [aspect]: cómo se veía en pantalla. */
class Snap(val file: File, val at: Long, val aspect: Float)

/** Dónde está en la pantalla la foto del juego elegido, para que al abrirlo crezca desde ahí. */
internal var snapSpot: Rect? = null

/** La foto de [game], o null si no la tiene (no se ha cerrado desde K'Os o va en otro emulador). Mira el disco. */
fun snapOf(game: Game): Snap? = runCatching {
    val def = game.home ?: return null
    val file = snapFile(def, game) ?: return null
    val size = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    android.graphics.BitmapFactory.decodeFile(file.path, size)
    if (size.outWidth <= 0 || size.outHeight <= 0) return null
    Snap(file, file.lastModified(), shownAspect(def, size.outWidth, size.outHeight))
}.getOrNull()

/** El archivo se llama siempre igual: la hora distingue la foto nueva de la que haya en memoria. */
@Composable
private fun snapRequest(snap: Snap): ImageRequest {
    val context = LocalContext.current
    return remember(snap.file, snap.at) { ImageRequest.Builder(context).data(snap.file).memoryCacheKey("${snap.file.path}@${snap.at}").build() }
}

private val CARD_WIDTH = 400.dp
private val CARD_HEIGHT = 300.dp

private fun cardSize(aspect: Float): DpSize {
    val height = min(CARD_HEIGHT.value, CARD_WIDTH.value / aspect)
    return DpSize((height * aspect).dp, height.dp)
}

/** Los últimos juegos (SELECT), cada uno con la foto de donde se dejó; sin foto, su carátula. */
@Composable
internal fun RecentScreen(ui: UiState) {
    val game = ui.recentGame ?: return
    val def = game.home ?: return
    val accent = colorOf(def)
    Column(Modifier.fillMaxSize().safe(Dp.Infinity, Margin.Bar, Margin.Hints), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(Margin.Header), contentAlignment = Alignment.BottomCenter) {
            GamesHeader(S.SORT_RECENT.s.uppercase(), "${ui.recentIndex + 1} / ${ui.recent.size}", def.short, accent)
        }
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            // El hueco de la del centro, sin las transformaciones del carrusel: de aquí sale la animación de abrir.
            val still = cardSize(ui.snaps[game.file.path]?.aspect ?: (4f / 3f))
            Box(Modifier.size(still).onGloballyPositioned { snapSpot = it.boundsInWindow() })
            Carousel(count = ui.recent.size, selected = ui.recentIndex, vertical = false, spacing = 400.dp, modifier = Modifier.fillMaxSize()) { index ->
                val shown = ui.recent.getOrNull(index) ?: return@Carousel
                Box(
                    Modifier.touchable(
                        index == ui.recentIndex, name = { shown.home?.let { "${shown.title}, ${it.name}" } ?: shown.title },
                        pick = { if (ui.listFree) ui.recentIndex = index },
                    ) { if (ui.listFree) ui.press(android.view.KeyEvent.KEYCODE_BUTTON_A) },
                ) { RecentCard(shown, ui.snaps[shown.file.path], index == ui.recentIndex) }
            }
        }
        BasicText(
            favTitle(game.title, "${def.id}/${game.file.name}" in ui.favorites), modifier = Modifier.safe(40.dp).padding(horizontal = 40.dp),
            style = text(TextSize.Title, FontWeight.Bold, align = TextAlign.Center), maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(26.dp))
        Hints(S.HINTS_RECENT.s, Modifier.safe(Margin.Side), ui.legend, accent)
    }
}

@Composable
private fun RecentCard(game: Game, snap: Snap?, chosen: Boolean) {
    val accent = game.home?.let { colorOf(it) } ?: Muted
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier.size(cardSize(snap?.aspect ?: (4f / 3f))).shade(chosen, if (chosen) 18.dp else 6.dp, shape).clip(shape)
            .background(lerp(Panel, accent, wash(0.18f, accent)))
            .border(if (chosen) 3.dp else 1.dp, if (chosen) lerp(accent, Color.White, 0.25f) else Paper.copy(alpha = 0.12f), shape),
        contentAlignment = Alignment.Center,
    ) {
        val loader = imageLoader(LocalContext.current)
        when {
            // Píxeles nítidos: la foto tiene la resolución de la consola.
            snap != null -> AsyncImage(
                model = snapRequest(snap), contentDescription = game.title, imageLoader = loader, modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.None,
            )
            game.cover != null && !imageMissing(game.cover) -> AsyncImage(
                model = game.cover, contentDescription = game.title, imageLoader = loader, modifier = Modifier.fillMaxSize().padding(18.dp),
                contentScale = ContentScale.Fit, onError = { imageFailed(game.cover) },
            )
            else -> MissingFace(game.home, game, accent, CARD_HEIGHT, Modifier.fillMaxSize())
        }
    }
}

/**
 * Abrir desde los recientes: la foto crece hasta ocupar en la pantalla lo mismo que el juego, que al
 * levantarse el telón sigue en ese punto. [area]: parte de la pantalla que ocupa la imagen, si se sabe.
 */
@Composable
internal fun SnapZoom(snap: Snap, area: android.graphics.PointF?, done: () -> Unit) {
    val grow = remember { Animatable(0f) }
    val from = remember { snapSpot }
    LaunchedEffect(Unit) {
        grow.animateTo(1f, tween(motion(ZOOM_MILLIS), easing = FastOutSlowInEasing))
        done()
    }
    BoxWithConstraints(Modifier.fillMaxSize().drawBehind { drawRect(Color.Black.copy(alpha = (grow.value * 4f).coerceAtMost(1f))) }, contentAlignment = Alignment.Center) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val fit = min(h, w / snap.aspect)
        val width = if (area != null) w * area.x else fit * snap.aspect
        val height = if (area != null) h * area.y else fit
        val whole = with(LocalDensity.current) { Modifier.requiredSize(width.toDp(), height.toDp()) }
        AsyncImage(
            model = snapRequest(snap), contentDescription = null, imageLoader = imageLoader(LocalContext.current),
            modifier = whole.graphicsLayer {
                val t = grow.value
                val start = from ?: return@graphicsLayer
                scaleX = start.width / width + (1f - start.width / width) * t
                scaleY = start.height / height + (1f - start.height / height) * t
                translationX = (start.center.x - w / 2f) * (1f - t)
                translationY = (start.center.y - h / 2f) * (1f - t)
            },
            contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.None,
        )
    }
}

private const val ZOOM_MILLIS = 340
