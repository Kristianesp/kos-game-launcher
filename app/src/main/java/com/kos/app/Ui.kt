package com.kos.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.min
import androidx.compose.ui.zIndex
import android.content.Context
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalContext
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import coil.memory.MemoryCache
import kotlin.math.abs
import kotlin.math.roundToInt

private val Ink = Color(0xFF0E1014)
private val Paper = Color(0xFFEDEBE6)
private val Muted = Color(0xFF9A9DA6)
private val Display = FontFamily.SansSerif

private fun text(size: Int, weight: FontWeight = FontWeight.Normal, color: Color = Paper, align: TextAlign = TextAlign.Start) =
    TextStyle(color = color, fontSize = size.sp, fontWeight = weight, fontFamily = Display, textAlign = align)

/**
 * La interfaz está dibujada para 620 × 540 dp. En otras pantallas se escala entera para que
 * siempre quepa a lo alto; en las panorámicas sobra anchura y se ven más tarjetas a los lados.
 */
@Composable
fun KosApp(ui: UiState) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Ink)) {
        val scale = min(constraints.maxHeight / 540f, constraints.maxWidth / 620f)
        CompositionLocalProvider(LocalDensity provides Density(scale, LocalDensity.current.fontScale)) { Screens(ui) }
    }
}

@Composable
private fun Screens(ui: UiState) {
    val accent by animateColorAsState(
        targetValue = ui.current?.def?.color?.let { Color(it) } ?: Muted,
        animationSpec = tween(280),
        label = "accent",
    )
    Box(
        Modifier
            .fillMaxSize()
            .background(Ink)
            .background(Brush.verticalGradient(listOf(lerp(Ink, accent, 0.42f), Ink))),
    ) {
        when {
            !ui.hasAccess -> Notice(S.NEED_ACCESS.s, S.NEED_ACCESS_HOW.s)
            ui.loading -> Notice(S.SEARCHING_GAMES.s, "")
            ui.systems.isEmpty() -> Notice(S.NO_GAMES.s, S.NO_GAMES_HOW.s)
            else -> AnimatedContent(
                targetState = ui.screen,
                transitionSpec = {
                    val into = targetState != Screen.Systems
                    (fadeIn(tween(140)) + scaleIn(tween(170), initialScale = if (into) 0.9f else 1.1f)) togetherWith
                        (fadeOut(tween(100)) + scaleOut(tween(140), targetScale = if (into) 1.12f else 0.9f))
                },
                label = "screen",
            ) { screen ->
                when (screen) {
                    Screen.Systems -> SystemsScreen(ui)
                    Screen.Games -> ui.current?.let { GamesScreen(ui, it, accent) }
                    Screen.Music -> MusicScreen(ui.music, accent, ui.legend)
                }
            }
        }
        StatusBar(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(start = 24.dp, end = 22.dp, top = 12.dp), Muted)
        if (ui.screen != Screen.Music) ui.music.now?.let { NowPlaying(it, ui.music.playing) }
        if (ui.settingsOpen) ui.current?.let { Settings(ui, it, accent) }
        ui.message?.let { Toast(it) }
    }
}

@Composable
private fun Notice(title: String, body: String) {
    Column(
        Modifier.fillMaxSize().padding(40.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(title, style = text(26, FontWeight.Bold, align = TextAlign.Center))
        Spacer(Modifier.height(12.dp))
        BasicText(body, style = text(16, color = Muted, align = TextAlign.Center))
    }
}

@Composable
private fun BoxScope.Toast(message: String) {
    BasicText(
        message,
        modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(top = 72.dp, start = 24.dp, end = 24.dp)
            .zIndex(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF2A2D36))
            .padding(horizontal = 18.dp, vertical = 12.dp),
        style = text(15, align = TextAlign.Center),
    )
}

@Composable
private fun Hints(hints: String, modifier: Modifier = Modifier, visible: Boolean = true) {
    if (!visible) {
        Spacer(modifier.height(18.dp))
        return
    }
    // Cada ayuda es «BOTÓN  acción»: el botón se dibuja como una tecla y la acción al lado.
    Row(modifier.padding(bottom = 15.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        hints.split("     ").forEachIndexed { index, hint ->
            if (index > 0) Spacer(Modifier.width(14.dp))
            Box(
                Modifier
                    .defaultMinSize(minWidth = 19.dp, minHeight = 19.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Paper.copy(alpha = 0.14f))
                    .padding(horizontal = 5.dp),
                contentAlignment = Alignment.Center,
            ) { BasicText(hint.substringBefore("  "), style = text(10, FontWeight.Bold), maxLines = 1) }
            Spacer(Modifier.width(5.dp))
            BasicText(hint.substringAfter("  ", ""), style = text(12, color = Muted), maxLines = 1)
        }
    }
}

/**
 * Carrusel centrado en [selected]. Solo compone los elementos cercanos y los coloca con
 * transformaciones, así que desplazarse por miles de juegos cuesta lo mismo que por diez.
 */
private const val FLOW_ANGLE = 52f
private const val FLOW_GAP = 0.45f

@Composable
private fun Carousel(
    count: Int,
    selected: Int,
    vertical: Boolean,
    spacing: Dp,
    modifier: Modifier = Modifier,
    cube: Boolean = false,
    flow: Boolean = false,
    zoom: Float = 1f,
    shrink: Float = 0.3f,
    item: @Composable (index: Int) -> Unit,
) {
    val position by animateFloatAsState(
        targetValue = selected.toFloat(),
        // Rápido y casi sin rebote: sigue el mando sin quedarse atrás al mantener pulsado.
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 1100f),
        label = "carousel",
    )
    val step = with(LocalDensity.current) { spacing.toPx() }
    val center = position.roundToInt()
    Box(modifier.clipToBounds(), contentAlignment = Alignment.Center) {
        for (index in (center - 3).coerceAtLeast(0)..(center + 3).coerceAtMost(count - 1)) {
            key(index) {
                Box(
                    Modifier
                        .zIndex(-abs(index - position))
                        .graphicsLayer {
                            // La transparencia se aplica al dibujar, sin capa intermedia: menos trabajo de GPU.
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                            val distance = index - position
                            val near = abs(distance).coerceAtMost(1f)
                            if (cube) {
                                // Cada carátula es una cara: gira sobre la arista que comparte con la vecina.
                                translationX = distance * step
                                transformOrigin = TransformOrigin(if (distance < 0f) 1f else 0f, 0.5f)
                                rotationY = 90f * distance.coerceIn(-1f, 1f)
                                cameraDistance = 14f * density
                                alpha = if (abs(distance) < 1f) 1f - 0.55f * near else 0f
                            } else if (flow) {
                                // Carátulas en perspectiva: la central de frente y las vecinas giradas hacia ella.
                                translationX = distance * step + FLOW_GAP * step * distance.coerceIn(-1f, 1f)
                                rotationY = FLOW_ANGLE * distance.coerceIn(-1f, 1f)
                                cameraDistance = 10f * density
                                val scale = (1f - 0.18f * near) * (1f + (zoom - 1f) * (1f - near))
                                scaleX = scale
                                scaleY = scale
                                alpha = (1.15f - 0.25f * abs(distance)).coerceIn(0f, 1f)
                            } else {
                                if (vertical) translationY = distance * step else translationX = distance * step
                                val scale = (1f - shrink * near) * (1f + (zoom - 1f) * (1f - near))
                                scaleX = scale
                                scaleY = scale
                                alpha = (1f - 0.22f * abs(distance)).coerceIn(0f, 1f)
                            }
                        },
                ) { item(index) }
            }
        }
    }
}

@Composable
private fun SystemsScreen(ui: UiState) {
    val system = ui.current ?: return
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(44.dp))
        // Franja reservada para la barra de estado: batería, hora, wifi y bluetooth.
        Spacer(Modifier.height(18.dp))
        Carousel(
            count = ui.systems.size,
            selected = ui.systemIndex,
            vertical = false,
            spacing = 250.dp,
            modifier = Modifier.fillMaxWidth().weight(1f),
        ) { index -> SystemCard(ui.systems[index], ui.cards, ui.art[ui.systems[index].def.id]) }
        BasicText(system.def.name, style = text(24, FontWeight.Bold, align = TextAlign.Center))
        Spacer(Modifier.height(6.dp))
        BasicText(S.GAMES_COUNT.s(system.games.size), style = text(15, color = Muted))
        Spacer(Modifier.height(34.dp))
        Hints(S.HINTS_SYSTEMS.s, visible = ui.legend)
    }
}

@Composable
private fun SystemCard(system: GameSystem, style: CardStyle, art: java.io.File?) {
    val color = Color(system.def.color)
    val context = LocalContext.current
    val shape = RoundedCornerShape(28.dp)
    if (art != null) {
        // Los logos están pensados para fondo claro: tarjeta clara con una franja del color del sistema.
        Box(Modifier.size(width = 270.dp, height = 320.dp).shadow(24.dp, shape).clip(shape).background(if (style.dark) Color(0xFF23262E) else Color(0xFFF1EFE9))) {
            AsyncImage(
                model = art,
                imageLoader = imageLoader(context),
                contentDescription = system.def.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 26.dp).padding(bottom = 30.dp).size(218.dp),
            )
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(42.dp).background(color)) {
                BasicText(
                    system.def.name.uppercase(),
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 14.dp),
                    style = text(12, FontWeight.Bold, Color.White).copy(letterSpacing = 1.5.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        return
    }
    Box(
        Modifier
            .size(width = 270.dp, height = 320.dp)
            .shadow(24.dp, shape)
            .clip(shape)
            .background(Brush.linearGradient(listOf(lerp(color, Color.White, 0.18f), lerp(color, Color.Black, 0.45f)))),
    ) {
        BasicText(
            system.def.short,
            modifier = Modifier.align(Alignment.Center),
            style = text(if (system.def.short.length > 3) 64 else 84, FontWeight.Black, Color.White),
        )
        BasicText(
            system.def.name.uppercase(),
            modifier = Modifier.align(Alignment.BottomStart).padding(22.dp),
            style = text(12, FontWeight.Bold, Color.White.copy(alpha = 0.8f)).copy(letterSpacing = 1.5.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private var loader: ImageLoader? = null

/**
 * Único cargador de imágenes de la app. Entiende SVG, guarda las imágenes opacas con 16 bits
 * por píxel (la mitad de memoria) y limita la caché a una fracción pequeña de la memoria.
 */
private fun imageLoader(context: Context): ImageLoader =
    loader ?: ImageLoader.Builder(context.applicationContext)
        .components { add(SvgDecoder.Factory()) }
        .allowRgb565(true)
        .crossfade(false)
        .memoryCache { MemoryCache.Builder(context.applicationContext).maxSizePercent(0.10).build() }
        .build()
        .also { loader = it }

/** Panel de ajustes: los dos primeros son del sistema seleccionado y el resto son generales. */
@Composable
private fun BoxScope.Settings(ui: UiState, system: GameSystem, accent: Color) {
    val def = system.def
    val rows = listOf(
        S.FILTER.s to (ui.filters[def.id] ?: Filter.None).label,
        S.FRAMING.s to (ui.frames[def.id] ?: Frame.Original).label,
        S.SYSTEM_CARDS.s to ui.cards.label,
        S.COVERS.s to if (ui.boxes3d) "3D" else "2D",
        S.BEZELS.s to if (ui.oled) S.BEZEL_BLACK.s else S.BEZEL_COLOR.s,
        S.LANGUAGE.s to (I18n.choice?.label ?: S.AUTOMATIC.s),
        S.GAME_ORDER.s to ui.sort.label,
        S.BUTTON_LEGEND.s to if (ui.legend) S.SHOWN.s else S.HIDDEN.s,
    )
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)))
    Column(
        Modifier
            .align(Alignment.Center)
            .width(520.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF1B1D24))
            .padding(horizontal = 26.dp, vertical = 24.dp),
    ) {
        BasicText(if (ui.settingsGeneral) S.SETTINGS.s else S.IMAGE_OF.s(def.name).uppercase(), style = text(13, FontWeight.Bold, Muted).copy(letterSpacing = 4.sp))
        Spacer(Modifier.height(16.dp))
        for (index in settingsRows(ui.settingsGeneral)) {
            val (name, value) = rows[index]
            val selected = index == ui.settingsRow
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) lerp(Color(0xFF1B1D24), accent, 0.45f) else Color.Transparent)
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(name, style = text(17, FontWeight.Bold), modifier = Modifier.weight(1f))
                BasicText(if (selected) "‹  $value  ›" else value, style = text(16, color = if (selected) Paper else Muted))
            }
        }
        Spacer(Modifier.height(18.dp))
        Hints(S.HINTS_SETTINGS.s)
    }
}

@Composable
private fun GamesScreen(ui: UiState, system: GameSystem, accent: Color) {
    val games = ui.games(system)
    val index = ui.indexOf(system)
    val game = games[index]
    val title = if (ui.isFavorite(system, game)) "★  ${game.title}" else game.title
    val header = "${system.def.name.uppercase()}   ${index + 1} / ${games.size}   ${ui.sort.label.uppercase()}"
    val hints = S.HINTS_GAMES.s
    val zoom by animateFloatAsState(if (ui.launching) 1.35f else 1f, tween(160), label = "launch")

    if (ui.view == ViewMode.Column) {
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(44.dp))
            BasicText(header, modifier = Modifier.fillMaxWidth(), style = text(13, FontWeight.Bold, Muted, TextAlign.Center).copy(letterSpacing = 3.sp))
            Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Carousel(games.size, index, vertical = true, spacing = 185.dp, modifier = Modifier.width(270.dp).fillMaxHeight(), zoom = zoom) {
                    Cover(games[it], accent, 200.dp)
                }
                BasicText(title, modifier = Modifier.padding(end = 24.dp), style = text(24, FontWeight.Bold), maxLines = 5, overflow = TextOverflow.Ellipsis)
            }
            Hints(hints, Modifier.fillMaxWidth(), ui.legend)
        }
    } else {
        val cube = ui.view == ViewMode.Cube
        val flow = !cube && ui.boxes3d
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(44.dp))
            BasicText(header, style = text(13, FontWeight.Bold, Muted).copy(letterSpacing = 3.sp))
            Carousel(
                games.size, index, vertical = false,
                spacing = if (cube) 320.dp else if (flow) 150.dp else 240.dp,
                modifier = Modifier.fillMaxWidth().weight(1f).graphicsLayer { scaleX = if (cube) zoom else 1f; scaleY = scaleX },
                cube = cube, flow = flow, zoom = zoom,
            ) {
                if (cube) CubeFace(games[it], accent) else if (flow) Cover(games[it], accent, 250.dp, reflect = true) else Cover(games[it], accent, 300.dp)
            }
            BasicText(
                title,
                modifier = Modifier.padding(horizontal = 32.dp).height(64.dp),
                style = text(22, FontWeight.Bold, align = TextAlign.Center),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(20.dp))
            Hints(hints, visible = ui.legend)
        }
    }
}

/** Cara del cubo: fondo opaco para que la cara vecina no se transparente al girar. */
@Composable
private fun CubeFace(game: Game, accent: Color) {
    Box(
        Modifier
            .size(320.dp)
            .background(Brush.verticalGradient(listOf(lerp(Ink, accent, 0.3f), lerp(Ink, accent, 0.08f))))
            .padding(14.dp),
        contentAlignment = Alignment.Center,
    ) { Cover(game, accent, 292.dp) }
}

/** Carátula del juego, o una caja con el título cuando no hay imagen. */
@Composable
private fun Cover(game: Game, accent: Color, size: Dp, reflect: Boolean = false) {
    if (reflect && game.cover != null) {
        val loader = imageLoader(LocalContext.current)
        Column {
            AsyncImage(
                model = game.cover, imageLoader = loader, contentDescription = game.title,
                contentScale = ContentScale.Fit, alignment = Alignment.BottomCenter, modifier = Modifier.size(size),
            )
            // Reflejo: la misma imagen boca abajo, fundida con el fondo. Sin capas fuera de pantalla.
            Box(
                Modifier.size(width = size, height = size * 0.3f).clipToBounds().drawWithContent {
                    drawContent()
                    drawRect(Brush.verticalGradient(listOf(Ink.copy(alpha = 0.62f), Ink)))
                },
            ) {
                AsyncImage(
                    model = game.cover, imageLoader = loader, contentDescription = null,
                    contentScale = ContentScale.Fit, alignment = Alignment.BottomCenter,
                    modifier = Modifier.wrapContentHeight(Alignment.Top, unbounded = true).size(size).graphicsLayer { scaleY = -1f },
                )
            }
        }
        return
    }
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        if (game.cover != null) {
            AsyncImage(
                model = game.cover,
                imageLoader = imageLoader(LocalContext.current),
                contentDescription = game.title,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                Modifier
                    .size(width = size * 0.74f, height = size)
                    .shadow(18.dp, RoundedCornerShape(10.dp))
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.verticalGradient(listOf(lerp(accent, Color.Black, 0.25f), lerp(accent, Color.Black, 0.7f))))
                    .padding(14.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(game.title, style = text(17, FontWeight.Bold, align = TextAlign.Center), maxLines = 6, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Aviso discreto de la canción que suena mientras se navega por los juegos. */
@Composable
private fun BoxScope.NowPlaying(track: Track, playing: Boolean) {
    BasicText(
        (if (playing) "♪  " else "Ⅱ  ") + track.title,
        modifier = Modifier.align(Alignment.TopCenter).padding(top = 13.dp).width(300.dp),
        style = text(12, color = Muted, align = TextAlign.Center),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun MusicScreen(music: MusicPlayer, accent: Color, legend: Boolean) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(44.dp))
        val count = if (music.tracks.isEmpty()) "" else "   ${music.selected + 1} / ${music.tracks.size}"
        BasicText(S.MUSIC.s + count + if (music.shuffle) "   ${S.SHUFFLE_TAG.s}" else "", style = text(13, FontWeight.Bold, Muted).copy(letterSpacing = 3.sp))
        when {
            !music.scanned -> Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                BasicText(S.SEARCHING_MUSIC.s, style = text(20, FontWeight.Bold))
            }
            music.tracks.isEmpty() -> Column(Modifier.weight(1f).padding(40.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                BasicText(S.NO_MUSIC.s, style = text(24, FontWeight.Bold))
                Spacer(Modifier.height(10.dp))
                BasicText(S.NO_MUSIC_HOW.s, style = text(15, color = Muted, align = TextAlign.Center))
            }
            else -> Carousel(music.tracks.size, music.selected, vertical = true, spacing = 62.dp, modifier = Modifier.fillMaxWidth().weight(1f), shrink = 0.12f) { index ->
                TrackRow(music.tracks[index], index == music.current, music.playing, accent)
            }
        }
        music.now?.let { ProgressBar(music, accent) }
        Spacer(Modifier.height(16.dp))
        Hints(S.HINTS_MUSIC.s, visible = legend)
    }
}

@Composable
private fun TrackRow(track: Track, current: Boolean, playing: Boolean, accent: Color) {
    Row(
        Modifier
            .width(540.dp)
            .height(54.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (current) lerp(Color(0xFF1B1D24), accent, 0.5f) else Color(0xFF1B1D24))
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(if (!current) "" else if (playing) "♪" else "Ⅱ", style = text(17, FontWeight.Bold), modifier = Modifier.width(30.dp))
        BasicText(track.title, style = text(17, FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (track.album.isNotEmpty()) {
            BasicText(track.album, style = text(13, color = Muted, align = TextAlign.End), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 12.dp).width(150.dp))
        }
    }
}

@Composable
private fun ProgressBar(music: MusicPlayer, accent: Color) {
    var progress by remember { mutableStateOf(0f) }
    LaunchedEffect(music.current, music.playing) {
        progress = music.progress()
        while (music.playing) {
            delay(500)
            progress = music.progress()
        }
    }
    Box(Modifier.width(540.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF2A2D36))) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(progress).background(lerp(accent, Color.White, 0.35f)))
    }
}
