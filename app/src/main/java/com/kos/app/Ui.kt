package com.kos.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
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
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.unit.sp
import kotlin.math.min
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.IntOffset
import android.content.Context
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalContext
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import coil.memory.MemoryCache
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Tema del lanzador: el oscuro de siempre, uno claro, uno de negro puro para pantallas OLED y Pop, de
 * colores vivos. Se guarda por su número: los nuevos, al final. [light]: fondo claro y texto oscuro;
 * [pure]: negro puro; [vivid]: fondo en degradado vivo de dos colores por consola y paneles teñidos del acento.
 */
enum class Theme(
    private val text: S, val ink: Color, val paper: Color, val muted: Color, val panel: Color, val track: Color, val tint: Float,
    val light: Boolean = false, val pure: Boolean = false, val vivid: Boolean = false,
) {
    Dark(S.THEME_DARK, Color(0xFF0E1014), Color(0xFFEDEBE6), Color(0xFF9A9DA6), Color(0xFF1B1D24), Color(0xFF2A2D36), 0.42f),
    Light(S.THEME_LIGHT, Color(0xFFECEBE7), Color(0xFF1A1C21), Color(0xFF5E626C), Color(0xFFE2E1DC), Color(0xFFCBCAC4), 0.34f, light = true),
    Oled(S.THEME_OLED, Color.Black, Color(0xFFEDEBE6), Color(0xFF9A9DA6), Color.Black, Color(0xFF1A1B1F), 0f, pure = true),
    Pop(S.THEME_POP, Color(0xFF1C1338), Color.White, Color(0xFFF0ECF8), Color(0xFF261A4C), Color(0xFF4A3D7A), 1f, vivid = true);

    val label: String get() = text.s
}

/**
 * Cuánto tiñe [accent] paneles y cuadros: lo de siempre ([usual]) o, en Pop, mucho; pero no con el recambio
 * sin sistema (Muted, casi blanco), que dejaría el texto blanco sobre lavanda claro.
 */
internal fun wash(usual: Float, accent: Color): Float =
    if (skin.vivid && washesStrong(accent.toArgb().toLong() and 0xFFFFFFFFL)) 0.55f else usual

private val POP = HashMap<String, Pair<Color, Color>>()

/** Las dos puntas del fondo Pop de un sistema, de su paleta; la primera es también su color vivo. Se calculan una vez. */
internal fun popColors(def: SystemDef): Pair<Color, Color> = POP.getOrPut("${def.id}/${def.color}") {
    val look = BACKDROPS[def.id]
    fun argb(color: Color) = color.toArgb().toLong() and 0xFFFFFFFFL
    popPair(look?.first?.let(::argb) ?: def.color, look?.second?.let(::argb) ?: def.color, def.color).let { (top, bottom) -> Color(top) to Color(bottom) }
}

/** Fondo y acento elegidos en los ajustes. */
internal var backdropPick by mutableStateOf(Backdrop.Console)
internal var accentPick by mutableStateOf(AccentPick.Auto)
/** La tipografía de toda la interfaz: [text] la lee, así que al cambiarla se repinta todo. */
internal var fontPick by mutableStateOf(FontPick.System)
/** Los colores de [Backdrop.Custom]. */
internal var customPaint by mutableStateOf(Paint.START)

/** El acento elegido, o null si lo pone cada consola. */
internal fun pinnedAccent(): Color? = fixedAccent(accentPick, backdropPick, skin.vivid, customPaint)?.let { Color(it) }

/** Lee el tema y sus colores de lo guardado: el lanzador al abrirse y el menú en el juego si el proceso se ha recreado. */
internal fun loadSkin(prefs: android.content.SharedPreferences) {
    skin = Theme.entries.getOrElse(prefs.getInt("theme", 0)) { Theme.Dark }
    backdropPick = Backdrop.entries.firstOrNull { it.name == prefs.getString("backdrop", null) } ?: Backdrop.Console
    accentPick = AccentPick.entries.firstOrNull { it.name == prefs.getString("accent", null) } ?: AccentPick.Auto
    fontPick = FontPick.entries.firstOrNull { it.name == prefs.getString("font", null) } ?: FontPick.System
    customPaint = Paint.read(prefs.getString("backdrop_custom", null))
}

/** Acento de la pantalla en [def]: el elegido en los ajustes o el del sistema. */
internal fun colorOf(def: SystemDef): Color = pinnedAccent() ?: systemColor(def)

/** Color de un sistema, se elija el acento que se elija (tarjetas, marquesinas): el suyo o, en Pop, su versión viva. */
internal fun systemColor(def: SystemDef): Color = if (skin.vivid) popColors(def).first else Color(def.color)

/** Blanco, o tinta oscura sobre los colores claros. */
internal fun inkOn(color: Color): Color = if (darkInkOn(color.toArgb().toLong() and 0xFFFFFFFFL)) Color(DARK_INK) else Color.White

/** El tema elegido. Los colores de abajo lo leen: al cambiarlo se repinta todo. */
internal var skin by mutableStateOf(Theme.Dark)

/** Efectos visuales V2 (glow, flotación suave e iluminación de estudio); al apagarlo no corre ninguna animación extra. */
internal var VisualEffects by mutableStateOf(true)

/**
 * Una tele: va justa de gráfica y de memoria, y los efectos se quedan en lo que no cuesta un fotograma entero.
 * No es un ajuste: se decide al arrancar. En las consolas es siempre falso y nada cambia.
 */
internal var Lite by mutableStateOf(false)

/** Fondo, texto, texto apagado, paneles y carriles vacíos, según el tema. */
internal val Ink: Color get() = skin.ink
internal val Paper: Color get() = skin.paper
internal val Muted: Color get() = skin.muted
// En Pop con un fondo elegido, paneles y carriles salen de él: el morado del tema solo va con el de cada consola.
private val tone: Color? get() = backdropPick.takeIf { skin.vivid && it != Backdrop.Console }?.let { Color(if (it == Backdrop.Custom) customPaint.corners[2] else it.bottom) }
internal val Panel: Color get() = tone?.let { lerp(it, Color.Black, 0.45f) } ?: skin.panel
internal val Groove: Color get() = tone?.let { lerp(it, Color.White, 0.16f) } ?: skin.track

/** Estilo del texto de la interfaz, con la tipografía elegida y su factor de tamaño. */
internal fun text(size: Int, weight: FontWeight = FontWeight.Normal, color: Color = Paper, align: TextAlign = TextAlign.Start) =
    TextStyle(color = color, fontSize = (size * fontPick.scale).sp, fontWeight = weight, fontFamily = fontPick.family, fontSynthesis = fontPick.synthesis, textAlign = align)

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
        targetValue = ui.face?.let { colorOf(it) } ?: Muted,
        animationSpec = tween(280),
        label = "accent",
    )
    val spot = remember { Spot().also { Curtain.spot = it } }
    Box(Modifier.fillMaxSize().then(backdrop(ui.face))) {
        CompositionLocalProvider(LocalSpot provides spot) {
        when {
            !ui.hasAccess -> Notice(S.NEED_ACCESS.s, (if (allFilesAccess) S.NEED_ACCESS_HOW else S.NEED_ACCESS_HOW_OLD).s)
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
                    Screen.Recent -> RecentScreen(ui)
                    Screen.Music -> MusicScreen(ui.music, accent, ui.legend)
                }
            }
        }
        }
        StatusBar(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(start = 24.dp, end = 22.dp, top = 12.dp), Muted, ui.clock, ui.battery)
        if (ui.screen != Screen.Music) ui.music.now?.let { NowPlaying(it, ui.music.playing) }
        // Al abrir un juego, su cartucho o disco entra en la ranura; con escaparate, lo hace allí.
        val system = ui.current
        val chosen = system?.takeIf { ui.screen == Screen.Games }?.let { ui.games(it).getOrNull(ui.indexOf(it)) }
        // En una colección, cada juego con el soporte de su sistema.
        val home = chosen?.home ?: system?.def
        if (home != null && chosen != null && ui.shown == Covers.Media && Dual.second == null && (chosen.media != null || hasMedia(home))) {
            Insert(home, chosen, accent, spot, ui.launching, tilted = ui.view != ViewMode.Cube, under = Curtain.up)
        } else {
            // Sin cartucho que entre aquí, la pantalla se cierra en círculo igual, para que el emulador no
            // aparezca de golpe; con escaparate, cuando el cartucho de la otra pantalla ya ha caído.
            val wait = if (Dual.second != null && Dual.stageMedia && home != null && chosen != null) launchMillis(home, chosen) - IRIS_MILLIS else 0L
            Iris(ui.launching, wait.coerceAtLeast(0L))
        }
        // Sin sistemas (biblioteca vacía) también se abren los ajustes generales.
        if (ui.settingsOpen) Settings(ui, ui.current, accent)
        if (ui.settingsOpen && ui.paintOpen) PaintPanel(ui, accent)
        if (ui.cartOpen) CartPanel(ui, accent)
        if (ui.shelfOpen) ui.current?.let { ShelfPanel(ui, it, accent) }
        if (ui.screen == Screen.Games) ui.details?.let { DetailsPanel(ui, it, accent) }
        ui.picker?.let { PickerPanel(it, accent) }
        if (ui.askKeys != 0 && !ui.intro) AskPanel(S.IN_GAME_MENU.s, if (ui.askKeys == 2) S.IN_GAME_ASK_OFF.s else S.IN_GAME_ASK.s, S.IN_GAME_ASK_HINTS.s, accent)
        if (ui.askUpdate && !ui.intro) ui.update?.let { new ->
            AskPanel(S.UPDATE.s, if (ui.updating) ui.updateStatus else S.UPDATE_ASK.s(new.version), if (ui.updating) "" else S.UPDATE_ASK_HINTS.s, accent)
        }
        ui.web?.let { WebPanelScreen(it, accent) }
        ui.licenses?.let { LicensesScreen(it, accent) }
        ui.message?.let { Toast(it) }
        if (ui.intro) Intro(ready = !ui.loading) { ui.intro = false }
    }
}

/** Fondo de cada sistema con la paleta de su consola: tono primario arriba y acento secundario abajo. */
private val BACKDROPS = mapOf(
    "gb" to (Color(0xFFB9B8B0) to Color(0xFFA51E5C)),
    "gbc" to (Color(0xFF7B4FBF) to Color(0xFF00B894)),
    "gba" to (Color(0xFF4B58C8) to Color(0xFF8E94F2)),
    "nes" to (Color(0xFF9E9FA6) to Color(0xFFC8343A)),
    "snes" to (Color(0xFF9A96B8) to Color(0xFFE0485C)),
    "n64" to (Color(0xFF3A3D45) to Color(0xFF2E8B57)),
    "nds" to (Color(0xFF7A808A) to Color(0xFF3AA0D8)),
    "n3ds" to (Color(0xFFB9BCC2) to Color(0xFFD12F2F)),
    "gc" to (Color(0xFF5A4FCF) to Color(0xFF9C88FF)),
    "wii" to (Color(0xFF3AA0D8) to Color(0xFF8BE9FD)),
    "switch" to (Color(0xFFE60012) to Color(0xFF00C3E3)),
    "switch2" to (Color(0xFFD3161E) to Color(0xFF1B1B1F)),
    "mastersystem" to (Color(0xFFD0392B) to Color(0xFF2A6FD6)),
    "megadrive" to (Color(0xFF2A6FD6) to Color(0xFFD6384C)),
    "gamegear" to (Color(0xFF2E9E8F) to Color(0xFF3A76C4)),
    "sega32x" to (Color(0xFFB58A2E) to Color(0xFFD0392B)),
    "dreamcast" to (Color(0xFFE8E4DA) to Color(0xFFE0762A)),
    "psx" to (Color(0xFF9A9FA8) to Color(0xFF3A76C4)),
    "ps2" to (Color(0xFF1F3C88) to Color(0xFF00A8CC)),
    "psp" to (Color(0xFF4E5D7C) to Color(0xFF748CAB)),
    "tg16" to (Color(0xFFE08A1E) to Color(0xFFC8343A)),
    "ngpc" to (Color(0xFF3E8E5A) to Color(0xFFE08A1E)),
    "neogeo" to (Color(0xFFC9A227) to Color(0xFF2A6FD6)),
    "arcade" to (Color(0xFFD64B7A) to Color(0xFF4B58C8)),
    "cps" to (Color(0xFF3A76C4) to Color(0xFFE08A1E)),
    "cps1" to (Color(0xFF3F9B5B) to Color(0xFFE08A1E)),
    "cps2" to (Color(0xFF3A76C4) to Color(0xFF3F9B5B)),
    "cps3" to (Color(0xFF6B7380) to Color(0xFFD64B7A)),
    "naomi" to (Color(0xFFD9682B) to Color(0xFF3A76C4)),
    "naomi2" to (Color(0xFFB5532A) to Color(0xFFE08A1E)),
    "atomiswave" to (Color(0xFF8E44AD) to Color(0xFF2E9E8F)),
    "pico8" to (Color(0xFFFF77A8) to Color(0xFF29ADFF)),
)

/** Fondo de la pantalla: degradado del color del sistema hacia el negro, con iluminación de estudio cuando [VisualEffects] está activo. */
@Composable
internal fun backdrop(def: SystemDef?): Modifier {
    if (backdropPick == Backdrop.Custom) return paintedBackdrop()
    val fixed = backdropPick.takeIf { it != Backdrop.Console }?.let { Color(it.top) to Color(it.bottom) }
    val look = fixed ?: def?.let { BACKDROPS[it.id] }
    // En Pop, las dos puntas vivas de la paleta; sin sistema, el fondo liso del tema.
    val pop = if (skin.vivid) fixed ?: def?.let { popColors(it) } ?: (Ink to Ink) else null
    val primary = pop?.first ?: look?.first ?: def?.color?.let { Color(it) } ?: Muted
    val secondary = pop?.second ?: look?.second ?: def?.color?.let { Color(it) } ?: Muted
    val top by animateColorAsState(primary, tween(280), label = "top")
    val touch by animateColorAsState(secondary.copy(alpha = 0.45f), tween(280), label = "touch")
    val vfx = VisualEffects
    // En un aparato justo cada degradado a pantalla completa cuesta media docena de milisegundos de gráfica, y
    // son cuatro por fotograma mientras cambia el color. Se pintan en pequeño y se estiran: son tan suaves
    // que no se nota, y pasan a ser una sola imagen.
    val small = remember { SmallBackdrop() }
    val lite = Lite
    return Modifier
        .background(Ink)
        .drawBehind {
            if (!lite) { paintBackdrop(top, touch, vfx); return@drawBehind }
            val key = listOf(top, touch, vfx, skin)
            if (small.key != key) {
                small.key = key
                CanvasDrawScope().draw(this, layoutDirection, small.canvas, Size(small.image.width.toFloat(), small.image.height.toFloat())) {
                    drawRect(Ink)
                    paintBackdrop(top, touch, vfx)
                }
            }
            drawImage(small.image, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.Low)
        }
}

/** El fondo en pequeño ([backdrop] en un aparato justo): la imagen, su lienzo y con qué colores se pintó. */
private class SmallBackdrop {
    val image = ImageBitmap(192, 108)
    val canvas = androidx.compose.ui.graphics.Canvas(image)
    var key: Any? = null
}

/** Pinta el fondo de [backdrop] en el tamaño del lienzo: todo va en proporción a él. */
private fun DrawScope.paintBackdrop(top: Color, touch: Color, vfx: Boolean) {
    // El tema dice cuánto tiñe el color del sistema: nada en OLED, que es negro puro. El color
    // animado se lee aquí, al dibujar, para que su transición no recomponga la pantalla entera.
    // Pop va de un color vivo al otro, sin pasar por el fondo del tema.
    if (skin.vivid) drawRect(Brush.verticalGradient(listOf(top, touch.copy(alpha = 1f))))
    else drawRect(Brush.verticalGradient(listOf(lerp(Ink, top, skin.tint), Ink)))
    if (skin.tint > 0f) {
        if (touch.alpha > 0f && !skin.vivid) {
            val corner = Offset(size.width, size.height)
            drawRect(Brush.radialGradient(listOf(touch.copy(alpha = touch.alpha * skin.tint * 1.35f), Color.Transparent), center = corner, radius = size.minDimension * 0.85f))
        }
        if (vfx) {
            // Foco ambiental central de estudio detrás del elemento activo, en una sola pasada de gradiente radial.
            val stageCenter = Offset(size.width * 0.5f, size.height * 0.45f)
            val spot = size.minDimension * 0.65f
            drawCircle(
                Brush.radialGradient(listOf(top.copy(alpha = 0.24f * skin.tint), Color.Transparent), center = stageCenter, radius = spot),
                radius = spot,
                center = stageCenter,
            )
            // Viñeta perimetral suave: oscurece los bordes y centra la mirada.
            drawRect(
                Brush.radialGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = if (skin.light) 0.10f else 0.32f)),
                    center = center,
                    radius = size.maxDimension * 0.75f,
                ),
            )
        }
    }
}

/** El fondo personalizado: sus esquinas tal cual en Pop y suavizadas por el tema en los demás, sin focos ni viñeta que cambien lo elegido. */
@Composable
private fun paintedBackdrop(): Modifier {
    val ink = Ink.toArgb().toLong() and 0xFFFFFFFFL
    val corners = customPaint.corners.map {
        val color = if (skin.light) Color(softened(ink, it, skin.tint)) else lerp(Ink, Color(it), skin.tint)
        animateColorAsState(color, tween(280), label = "corner")
    }
    val brush = remember { CornerBrush() }
    return Modifier.drawBehind { drawRect(brush.of(corners.map { it.value }, size)) }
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
            .background(Groove)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        style = text(15, align = TextAlign.Center),
    )
}

/**
 * Respiración finita de los efectos: late ~8 s tras cada pulsación ([Dual.wake]) y vuelve a 0.5, en reposo
 * (0 fotogramas). Se lee solo al dibujar.
 */
@Composable
private fun rememberBreath(): Animatable<Float, AnimationVector1D> {
    val phase = remember { Animatable(0.5f) }
    // En un aparato justo no late: eran ~8 s a 60 fotogramas tras cada pulsación, repintando el aura y la tarjeta.
    val still = Lite
    LaunchedEffect(still) {
        if (still) return@LaunchedEffect
        snapshotFlow { Dual.wake }.collectLatest {
            phase.animateTo(1f, tween(2200, easing = FastOutSlowInEasing))
            phase.animateTo(0f, tween(2200, easing = FastOutSlowInEasing))
            phase.animateTo(1f, tween(2200, easing = FastOutSlowInEasing))
            phase.animateTo(0.5f, tween(1100))
        }
    }
    return phase
}

/** Destello finito: salta a 1 cuando cambia [key] y decae a 0 en ~650 ms. Se lee solo al dibujar. */
@Composable
private fun rememberFlare(key: Any?): Animatable<Float, AnimationVector1D> {
    val flare = remember { Animatable(0f) }
    LaunchedEffect(key) {
        flare.snapTo(1f)
        flare.animateTo(0f, tween(650))
    }
    return flare
}

/** Aura de dos capas centrada: floración exterior (alfa 0.16 a 0.26) y núcleo brillante (0.45 a 0.80), ambos con el destello. */
private fun DrawScope.drawAura(color: Color, radius: Float, breath: Float, flare: Float) {
    if (radius <= 0f) return
    val grow = 1f + 0.12f * flare
    val outer = radius * grow
    val a = 0.16f + 0.10f * breath
    drawCircle(
        brush = Brush.radialGradient(0f to color.copy(alpha = a), 0.5f to color.copy(alpha = a * 0.5f), 1f to Color.Transparent, center = center, radius = outer),
        radius = outer,
        center = center,
    )
    val core = radius * 0.6f * grow
    val c = (0.45f + 0.35f * breath + 0.25f * flare).coerceAtMost(1f)
    drawCircle(
        brush = Brush.radialGradient(0f to color.copy(alpha = c), 0.5f to color.copy(alpha = c * 0.5f), 1f to Color.Transparent, center = center, radius = core),
        radius = core,
        center = center,
    )
}

/**
 * Levitación con la respiración (si [floatDp] > 0), "pop" al pasar a estar elegido o cambiar [key] (escala 0.9 a 1
 * con muelle) y, con [glowScale] > 0, aura propia del elemento. Con [VisualEffects] apagado, o sin [active],
 * devuelve [Modifier] sin crear animaciones ni capas.
 */
@Composable
internal fun vfxFocus(active: Boolean, color: Color, floatDp: Float = 6f, glowScale: Float = 0f, key: Any? = null): Modifier {
    if (!active || !VisualEffects) return Modifier
    // Sin levitación ni aura no hay nada que respire: ni se crea la animación ni se lee cada fotograma.
    val phase = if (floatDp > 0f || glowScale > 0f) rememberBreath() else null
    val pop = remember { Animatable(1f) }
    LaunchedEffect(active, key) {
        pop.snapTo(0.9f)
        pop.animateTo(1f, spring(dampingRatio = 0.48f, stiffness = 320f))
    }
    val flare = if (glowScale > 0f) rememberFlare(key) else null
    val glow = if (flare == null || phase == null) Modifier else Modifier.drawBehind {
        drawAura(color, min(size.maxDimension * glowScale, 200.dp.toPx()), phase.value, flare.value)
    }
    return glow.graphicsLayer {
        if (phase != null && floatDp > 0f) translationY = (phase.value - 0.5f) * 2f * floatDp.dp.toPx()
        scaleX = pop.value
        scaleY = pop.value
    }
}

/**
 * Foco de escenario detrás del centro de un carrusel, donde siempre está el elegido: floración exterior y núcleo
 * brillante que respiran y destellan al cambiar [key]. Va en el modificador del carrusel, antes de su recorte:
 * puede pasar del tamaño de la carátula sin cortarse. Vale en todos los temas (OLED incluido); sin efectos o sin
 * [active], nada.
 */
@Composable
internal fun vfxStage(color: Color, radius: Dp, active: Boolean = true, key: Any? = null): Modifier {
    if (!active || !VisualEffects || Lite) return Modifier
    val phase = rememberBreath()
    val flare = rememberFlare(key)
    return Modifier.drawBehind { drawAura(color, radius.toPx(), phase.value, flare.value) }
}

/**
 * Barrido de luz diagonal que cruza el elemento una sola vez al pasar a estar elegido o cambiar [key] (750 ms, tras
 * [delayMs]) y se apaga. Solo ilumina los píxeles dibujados (SrcAtop sobre capa aparte mientras corre). Sin efectos
 * o sin [active], nada.
 */
@Composable
internal fun vfxShine(active: Boolean, key: Any? = null, delayMs: Int = 120): Modifier {
    if (!active || !VisualEffects) return Modifier
    val sweep = remember { Animatable(-1f) }
    LaunchedEffect(key) {
        sweep.snapTo(-1f)
        delay(delayMs.toLong())
        sweep.snapTo(0f)
        sweep.animateTo(1f, tween(750, easing = FastOutSlowInEasing))
        sweep.snapTo(-1f)
    }
    // La capa aparte recorta a los límites del nodo: se le da margen (se descuenta del tamaño medido) para que lo que
    // sobresale (cartón del flow, carátulas inclinadas) no desaparezca mientras corre el barrido.
    val bleed = 48.dp
    return Modifier
        .layout { measurable, c ->
            val b = bleed.roundToPx()
            val p = measurable.measure(c.offset(2 * b, 2 * b))
            layout((p.width - 2 * b).coerceAtLeast(0), (p.height - 2 * b).coerceAtLeast(0)) { p.place(-b, -b) }
        }
        .graphicsLayer { compositingStrategy = if (sweep.value >= 0f) CompositingStrategy.Offscreen else CompositingStrategy.Auto }
        .drawWithContent {
            drawContent()
            val t = sweep.value
            if (t >= 0f) {
                // Banda inclinada: el degradado avanza en (1, 0.6) desde antes del borde izquierdo hasta pasado el derecho.
                val band = size.width * 0.55f
                val x = -1.36f * band + (size.width + 0.6f * size.height + 1.36f * band) * t
                val none = Color.White.copy(alpha = 0f)
                drawRect(
                    brush = Brush.linearGradient(
                        0f to none, 0.5f to Color.White.copy(alpha = 0.42f), 1f to none,
                        start = Offset(x, 0f), end = Offset(x + band, 0.6f * band),
                    ),
                    blendMode = BlendMode.SrcAtop,
                )
            }
        }
        .padding(bleed)
}

/**
 * Fila o pestaña elegida: degradado horizontal del acento, barra indicadora a la izquierda y, con [VisualEffects],
 * un halo exterior estático (sin animación). Sin elegir solo recorta y pinta [idle]. [radius] es el de [shape].
 */
@Composable
internal fun Modifier.selectedRow(
    on: Boolean, panel: Color, accent: Color, shape: Shape,
    radius: Dp = 12.dp, indicator: Boolean = true, idle: Color = Color.Transparent,
): Modifier {
    if (!on) return if (idle == Color.Transparent) clip(shape) else clip(shape).background(idle)
    val glow = if (VisualEffects) Modifier.drawBehind {
        val r = radius.toPx()
        val near = 3.dp.toPx()
        val far = 6.dp.toPx()
        drawRoundRect(accent.copy(alpha = 0.06f), Offset(-far, -far), Size(size.width + 2 * far, size.height + 2 * far), CornerRadius(r + far))
        drawRoundRect(accent.copy(alpha = 0.14f), Offset(-near, -near), Size(size.width + 2 * near, size.height + 2 * near), CornerRadius(r + near))
    } else Modifier
    val bright = lerp(accent, Color.White, 0.25f)
    val bar = if (indicator) Modifier.drawBehind {
        val w = 3.dp.toPx()
        val inset = min(8.dp.toPx(), size.height / 4f)
        drawRoundRect(bright, Offset(4.dp.toPx(), inset), Size(w, size.height - 2 * inset), CornerRadius(w / 2f))
    } else Modifier
    return then(glow).clip(shape)
        .background(Brush.horizontalGradient(listOf(lerp(panel, accent, 0.55f), lerp(panel, accent, 0.20f))))
        .then(bar)
}

/**
 * Pulso finito del valor de una fila elegida: escala 0.92 a 1 en 120 ms cuando el valor cambia.
 * No pulsa al componer por primera vez ni al pasar a estar elegida. Con [VisualEffects] apagado no añade capa.
 */
@Composable
internal fun Modifier.valuePulse(selected: Boolean, value: String, origin: TransformOrigin): Modifier {
    if (!VisualEffects) return this
    val scale = remember { Animatable(1f) }
    val last = remember { arrayOf(value) }
    LaunchedEffect(value) {
        val changed = last[0] != value
        last[0] = value
        if (changed && selected) {
            scale.snapTo(0.92f)
            scale.animateTo(1f, tween(120))
        }
    }
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
        transformOrigin = origin
    }
}

/** Tecla física como las de [Hints]: sombra inferior estática de 2 dp, relleno y borde superior claro que se pierde hacia abajo. */
internal fun Modifier.keycap(fill: Color, rim: Color, radius: Dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return drawBehind { drawRoundRect(Color.Black.copy(alpha = 0.30f), topLeft = Offset(0f, 2.dp.toPx()), size = size, cornerRadius = CornerRadius(radius.toPx())) }
        .clip(shape)
        .background(fill)
        .border(1.dp, Brush.verticalGradient(listOf(rim, Color.Transparent)), shape)
}

/** Último botón pulsado (para que la tecla de [Hints] destelle) y contador de pulsaciones; los escribe MainActivity. */
internal object Press {
    var cap by mutableStateOf("")
    var count by mutableStateOf(0)

    /** En una tele, la última tecla vino del mando a distancia y no de un mando de juego: la leyenda habla de él. */
    var remote by mutableStateOf(false)
}

/**
 * Teclas del mando a distancia de la tele que abren los ajustes (hacen de START). Muchos mandos no tienen MENÚ:
 * vale cualquiera de las de menú, información o guía que traiga. Las de un mando de juego no cuentan.
 */
internal val REMOTE_SETTINGS_KEYS = setOf(
    android.view.KeyEvent.KEYCODE_MENU, android.view.KeyEvent.KEYCODE_SETTINGS, android.view.KeyEvent.KEYCODE_INFO,
    android.view.KeyEvent.KEYCODE_GUIDE, android.view.KeyEvent.KEYCODE_BOOKMARK, android.view.KeyEvent.KEYCODE_PROG_RED,
    android.view.KeyEvent.KEYCODE_TV_CONTENTS_MENU, android.view.KeyEvent.KEYCODE_TV_MEDIA_CONTEXT_MENU,
)

/** La leyenda de la pantalla de sistemas: con el mando a distancia ([remote]), la de sus teclas (OK, OK mantenido, MENÚ). */
internal fun systemsHints(def: SystemDef, remote: Boolean): S = when {
    def.id == MUSIC -> if (remote) S.HINTS_PLAYER_TV else S.HINTS_PLAYER
    def.own -> if (remote) S.HINTS_SHELF_TV else S.HINTS_SHELF
    else -> if (remote) S.HINTS_SYSTEMS_TV else S.HINTS_SYSTEMS
}

/**
 * Si [keyCode] abre los ajustes desde el mando a distancia; [fromPad] si viene de un mando de juego. Fuera de la
 * tele ([tv]) solo MENÚ, como siempre: las demás siguen siendo de Android.
 */
internal fun remoteSettingsKey(keyCode: Int, fromPad: Boolean, tv: Boolean): Boolean =
    !fromPad && (keyCode == android.view.KeyEvent.KEYCODE_MENU || tv && keyCode in REMOTE_SETTINGS_KEYS)

/** Lo que hay que mantener OK en el mando de la tele para que haga de Y; con la marca de Android, algo menos. */
internal const val LONG_OK_MS = 500L
internal const val LONG_OK_MIN_MS = 400L

/**
 * OK del mando de la tele pulsado [heldMs]: si ya cuenta como mantenido (Y). La marca de pulsación larga de Android
 * ([longPress]) sola no basta: con mandos que repiten ellos mismos llega en la primera repetición, a veces a 250 ms.
 */
internal fun okLongPress(heldMs: Long, longPress: Boolean): Boolean = heldMs >= LONG_OK_MS || longPress && heldMs >= LONG_OK_MIN_MS

/**
 * Las letras de los botones en pantalla. Android llama A al de abajo (como Xbox); en las consolas con letras
 * de Nintendo ese botón lleva una B. Solo cambia lo que se lee: cada botón sigue haciendo lo mismo.
 */
internal object Pad {
    var nintendo by mutableStateOf(false)
    private val LETTER = Regex("(?<![\\w'’])[ABXY](?![\\w'’])")

    /** [text] con las letras sueltas A/B y X/Y cruzadas si las letras son las de Nintendo. */
    fun caps(text: String): String = if (!nintendo) text else LETTER.replace(text) {
        when (it.value) { "A" -> "B"; "B" -> "A"; "X" -> "Y"; else -> "X" }
    }
}

/**
 * La leyenda [hints] dicha con las teclas del mando a distancia de la tele, que solo tiene cruceta, OK, ATRÁS y
 * MENÚ: A es OK, B es [back], START es [menu] e Y es OK mantenido ([hold]). Lo que pide un botón que el mando no
 * tiene (X, gatillos, SELECT) no se enseña. Las que ya están escritas para él (con OK) se dejan como están.
 */
internal fun remoteHints(hints: String, back: String, menu: String, hold: String): String {
    val all = hints.split("     ")
    if (all.any { it.substringBefore("  ").let { cap -> cap == "OK" || cap == back || cap == menu } }) return hints
    return all.mapNotNull { hint ->
        val cap = hint.substringBefore("  ")
        val action = hint.substringAfter("  ", "")
        when {
            cap == "A" -> "OK  $action"
            cap == "B" -> "$back  $action"
            cap == "START" -> "$menu  $action"
            cap == "Y" -> "OK  $hold: ${action.replaceFirstChar { it.lowercase() }}"
            cap.split(' ', '/', '+').filter { it.isNotEmpty() }.all { it in ARROWS } -> hint
            else -> null
        }
    }.joinToString("     ")
}

private val ARROWS = setOf("↑", "↓", "←", "→")

/** Etiqueta de tecla de la leyenda para un botón; las cuatro direcciones se reducen a «↑» y «←». Null si no hay tecla. */
internal fun pressCap(keyCode: Int): String? = when (keyCode) {
    android.view.KeyEvent.KEYCODE_BUTTON_A -> Pad.caps("A")
    android.view.KeyEvent.KEYCODE_BUTTON_B -> Pad.caps("B")
    android.view.KeyEvent.KEYCODE_BUTTON_X -> Pad.caps("X")
    android.view.KeyEvent.KEYCODE_BUTTON_Y -> Pad.caps("Y")
    android.view.KeyEvent.KEYCODE_BUTTON_SELECT -> "SELECT"
    android.view.KeyEvent.KEYCODE_BUTTON_START -> "START"
    android.view.KeyEvent.KEYCODE_BUTTON_L1 -> "L1"
    android.view.KeyEvent.KEYCODE_BUTTON_R1 -> "R1"
    android.view.KeyEvent.KEYCODE_DPAD_CENTER, android.view.KeyEvent.KEYCODE_ENTER -> "OK"
    android.view.KeyEvent.KEYCODE_DPAD_UP, android.view.KeyEvent.KEYCODE_DPAD_DOWN -> "↑"
    android.view.KeyEvent.KEYCODE_DPAD_LEFT, android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> "←"
    else -> null
}

/** Título con la estrella dorada delante si es favorito. */
internal fun favTitle(title: String, favorite: Boolean): AnnotatedString = if (favorite) buildAnnotatedString {
    withStyle(SpanStyle(color = Color(0xFFFFCA28))) { append("★") }
    append("  ")
    append(title)
} else AnnotatedString(title)

@Composable
internal fun Hints(hints: String, modifier: Modifier = Modifier, visible: Boolean = true, accent: Color? = null) {
    if (!visible) {
        Spacer(modifier.height(18.dp))
        return
    }
    val vfx = VisualEffects
    // Con el mando de la tele en la mano, cualquier leyenda habla de sus teclas y calla las que no tiene.
    val told = if (Press.remote) remoteHints(hints, S.HINT_KEY_BACK.s, S.HINT_KEY_MENU.s, S.HINT_KEY_HOLD.s) else hints
    // Cada ayuda es «BOTÓN  acción»: el botón se dibuja como una tecla física con relieve y la acción al lado.
    Row(modifier.padding(bottom = 15.dp).fitWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        told.split("     ").forEachIndexed { index, hint ->
            if (index > 0) Spacer(Modifier.width(14.dp))
            val cap = hint.substringBefore("  ")
            // La tecla A toma el acento del sistema solo con efectos y si hay acento.
            val tint = accent?.takeIf { vfx && (cap == "A" || cap.startsWith("A ")) }
            val primary = tint != null
            val textColor = if (primary && !skin.light) Color.White else Paper
            // La letra que se lee puede ser la de Nintendo; el acento sigue al botón de aceptar.
            val shown = Pad.caps(cap)
            if (vfx) HintKey(shown, tint, accent, textColor)
            else Box(
                Modifier
                    .defaultMinSize(minWidth = 21.dp, minHeight = 20.dp)
                    .keycap(Paper.copy(alpha = 0.14f), Paper.copy(alpha = 0.24f), 8.dp)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) { BasicText(shown, style = text(10, FontWeight.Bold, textColor), maxLines = 1) }
            Spacer(Modifier.width(6.dp))
            BasicText(hint.substringAfter("  ", ""), style = text(12, color = if (primary) Paper.copy(alpha = 0.9f) else Muted), maxLines = 1)
        }
    }
}

/** Si no cabe a lo ancho, se encoge entera hasta caber, con algo de margen: una leyenda larga no se corta en una pantalla estrecha. */
private fun Modifier.fitWidth(): Modifier = layout { measurable, constraints ->
    val placed = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
    val room = constraints.maxWidth - 24.dp.roundToPx()
    val k = if (constraints.hasBoundedWidth && placed.width > room) room.toFloat() / placed.width else 1f
    val width = (placed.width * k).roundToInt()
    layout(width, placed.height) { placed.placeWithLayer((width - placed.width) / 2, 0) { scaleX = k; scaleY = k } }
}

/**
 * Tecla de la leyenda con efectos: la primaria ([tint], la A) lleva halo exterior estático y relleno de acento; la que
 * coincide con el último botón pulsado destella ~320 ms (relleno hacia el acento, halo y escala 0.88 a 1).
 * El destello es finito y solo se lee al dibujar.
 */
@Composable
private fun HintKey(cap: String, tint: Color?, accent: Color?, textColor: Color) {
    val flash = remember { Animatable(0f) }
    // pressCap reduce las cuatro direcciones a «↑» y «←» y los gatillos a L1/R1: se normaliza igual.
    val tokens = remember(cap) {
        cap.split(' ', '/', '+').filter { it.isNotEmpty() }.map { when (it) { "→" -> "←"; "↓" -> "↑"; "L" -> "L1"; "R" -> "R1"; else -> it } }
    }
    val count = Press.count
    val first = remember { intArrayOf(count) }
    LaunchedEffect(count) {
        // No destella al componerse ni por pulsaciones anteriores a esta tecla.
        if (count != first[0] && Press.cap in tokens) flash.snapTo(1f)
        // Siempre decae, aunque otra pulsación haya cancelado el destello a medias: no queda nada congelado.
        if (flash.value > 0f) flash.animateTo(0f, tween(320))
    }
    val hot = accent ?: Paper
    val fill = if (tint != null) lerp(Panel, tint, 0.55f) else Paper.copy(alpha = 0.14f)
    val rim = tint?.copy(alpha = 0.7f) ?: Paper.copy(alpha = 0.24f)
    Box(
        Modifier
            .defaultMinSize(minWidth = 21.dp, minHeight = 20.dp)
            .graphicsLayer {
                val s = 0.88f + 0.12f * (1f - flash.value)
                scaleX = s
                scaleY = s
            }
            .drawBehind {
                val r = 8.dp.toPx()
                val f = flash.value
                if (tint != null) {
                    val far = 7.dp.toPx()
                    val near = 3.dp.toPx()
                    drawRoundRect(tint.copy(alpha = 0.14f), Offset(-far, -far), Size(size.width + 2 * far, size.height + 2 * far), CornerRadius(r + far))
                    drawRoundRect(tint.copy(alpha = 0.35f), Offset(-near, -near), Size(size.width + 2 * near, size.height + 2 * near), CornerRadius(r + near))
                }
                if (f > 0f) {
                    val far = 8.dp.toPx()
                    val near = 4.dp.toPx()
                    drawRoundRect(hot.copy(alpha = 0.22f * f), Offset(-far, -far), Size(size.width + 2 * far, size.height + 2 * far), CornerRadius(r + far))
                    drawRoundRect(hot.copy(alpha = 0.55f * f), Offset(-near, -near), Size(size.width + 2 * near, size.height + 2 * near), CornerRadius(r + near))
                }
            }
            .keycap(fill, rim, 8.dp)
            .drawBehind { if (flash.value > 0f) drawRect(hot.copy(alpha = 0.7f * flash.value)) }
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) { BasicText(cap, style = text(10, FontWeight.Bold, textColor), maxLines = 1) }
}

/**
 * Carrusel centrado en [selected]. Solo compone los elementos cercanos y los coloca con
 * transformaciones, así que desplazarse por miles de juegos cuesta lo mismo que por diez.
 */
/** Margen de la capa de cada tarjeta de sistema en el carrusel, para que quepa su sombra. */
private val CARD_BLEED_X = 48.dp
private val CARD_BLEED_Y = 96.dp

private const val FLOW_ANGLE = 52f
private const val FLOW_GAP = 0.45f

@Composable
internal fun Carousel(
    count: Int,
    selected: Int,
    vertical: Boolean,
    spacing: Dp,
    modifier: Modifier = Modifier,
    cube: Boolean = false,
    flow: Boolean = false,
    /** Con [flow], cada elemento gira sus propias caras (las cajas con grosor) en vez de girar aquí como un plano. */
    selfTurn: Boolean = false,
    zoom: Float = 1f,
    shrink: Float = 0.3f,
    /** Cuánto puede asomar por arriba y por abajo lo que sobresale del elemento (la sombra de la tarjeta elegida) sin cortarse en seco. */
    bleed: Dp = 0.dp,
    item: @Composable (index: Int) -> Unit,
) {
    val position by animateFloatAsState(
        targetValue = selected.toFloat(),
        // Rápido y casi sin rebote: sigue el mando sin quedarse atrás al mantener pulsado.
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 1100f),
        label = "carousel",
    )
    val step = with(LocalDensity.current) { spacing.toPx() }
    // La posición solo se lee al dibujar: leerla al componer rehacía todos los elementos en cada fotograma del desplazamiento.
    val center by remember { derivedStateOf { position.roundToInt() } }
    // Profundidad: con efectos, los no elegidos se atenúan; se lee aquí una vez y la capa solo usa el valor.
    val dim = VisualEffects
    val clip = if (bleed == 0.dp) Modifier.clipToBounds() else Modifier.drawWithContent {
        clipRect(top = -bleed.toPx(), bottom = size.height + bleed.toPx()) { this@drawWithContent.drawContent() }
    }
    Box(modifier.then(clip), contentAlignment = Alignment.Center) {
        for (index in (center - 3).coerceAtLeast(0)..(center + 3).coerceAtMost(count - 1)) {
            key(index) {
                Box(
                    Modifier
                        .zIndex(-abs(index - center).toFloat())
                        .graphicsLayer {
                            // La transparencia se aplica al dibujar, sin capa intermedia: menos trabajo de GPU.
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                            val distance = index - position
                            val near = abs(distance).coerceAtMost(1f)
                            if (dim && !cube) alpha = 1f - 0.45f * near
                            if (cube) {
                                // Cada carátula es una cara: gira sobre la arista que comparte con la vecina.
                                translationX = distance * step
                                transformOrigin = TransformOrigin(if (distance < 0f) 1f else 0f, 0.5f)
                                rotationY = 90f * distance.coerceIn(-1f, 1f)
                                cameraDistance = 14f * density
                                alpha = if (abs(distance) < 1f) 1f else 0f
                            } else if (flow) {
                                // Carátulas en perspectiva: la central de frente y las vecinas giradas hacia ella.
                                translationX = distance * step + FLOW_GAP * step * distance.coerceIn(-1f, 1f)
                                if (!selfTurn) rotationY = FLOW_ANGLE * distance.coerceIn(-1f, 1f)
                                cameraDistance = 10f * density
                                // Las cajas de más allá de la vecina siguen menguando: de ellas solo asoma el borde
                                // cercano, el más alto, y a su tamaño parecían mayores que las de delante.
                                val far = if (selfTurn) 0.13f * (abs(distance) - 1f).coerceIn(0f, 2f) else 0f
                                val scale = (1f - 0.18f * near - far) * (1f + (zoom - 1f) * (1f - near))
                                scaleX = scale
                                scaleY = scale
                            } else {
                                if (vertical) translationY = distance * step else translationX = distance * step
                                val scale = (1f - shrink * near) * (1f + (zoom - 1f) * (1f - near))
                                scaleX = scale
                                scaleY = scale
                            }
                        },
                ) {
                    if (flow && selfTurn) {
                        val angle = remember(index) { { FLOW_ANGLE * (index - position).coerceIn(-1f, 1f) } }
                        CompositionLocalProvider(LocalFlowAngle provides angle) { item(index) }
                    } else item(index)
                }
            }
        }
    }
}

/** Cuántos juegos (o apps) tiene un sistema, en singular si es uno. */
internal fun countOf(ui: UiState, system: GameSystem): String {
    if (system.def.id == MUSIC) return if (ui.music.tracks.isEmpty()) S.MUSIC_PLAYER.s else S.MUSIC_COUNT.s(ui.music.tracks.size)
    val apps = Shelves.of(system.def.id)?.apps == true
    val n = system.games.size
    return if (n == 1) (if (apps) S.APPS_ONE else S.GAMES_ONE).s else (if (apps) S.APPS_COUNT else S.GAMES_COUNT).s(n)
}

/**
 * La pantalla de sistemas en pequeño, de [width] de ancho: la misma composición a otra escala, para ver en los
 * ajustes lo que cambia una opción sin salir de ellos.
 */
@Composable
internal fun SystemsMiniature(ui: UiState, width: Dp, tall: Dp) {
    val density = LocalDensity.current
    val metrics = LocalContext.current.resources.displayMetrics
    // La pantalla entera, en las medidas de la app.
    val w = metrics.widthPixels / density.density
    val h = metrics.heightPixels / density.density
    val k = min(width.value / w, tall.value / h)
    val shape = RoundedCornerShape(8.dp)
    Box(Modifier.size((w * k).dp, (h * k).dp).clip(shape).background(Ink).border(1.dp, Paper.copy(alpha = 0.30f), shape)) {
        CompositionLocalProvider(LocalDensity provides Density(density.density * k, density.fontScale)) {
            Box(Modifier.fillMaxSize().then(backdrop(ui.face))) {
                SystemsScreen(ui)
                StatusBar(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(start = 24.dp, end = 22.dp, top = 12.dp), Muted, ui.clock, ui.battery)
            }
        }
    }
}

@Composable
private fun SystemsScreen(ui: UiState) {
    val system = ui.current ?: return
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        // Franja de la barra de estado (hora a un lado, batería al otro): en medio, la cuenta de juegos,
        // como texto discreto y espaciado, igual que la cabecera de la lista de juegos.
        val count = countOf(ui, system)
        // La cuenta puede ir en la franja de color de cada tarjeta; sin franja (cuadrícula, dibujo suelto) va abajo.
        val inCard = ui.countPlace == 2 && ui.systemsLayout == SystemsLayout.Carousel && !(ui.cards.dark && !ui.cardBack)
        val below = ui.countPlace != 0 && !inCard
        Box(Modifier.fillMaxWidth().height(44.dp), contentAlignment = Alignment.Center) {
            if (ui.countPlace == 0) BasicText(count.uppercase(), style = text(13, FontWeight.Bold, Muted).copy(letterSpacing = 2.4.sp), maxLines = 1)
        }
        Spacer(Modifier.height(18.dp))
        // El nombre arriba, pegado a las tarjetas. Es el logo del sistema cuando lo hay y la tarjeta
        // no lo enseña ya; si no, el texto.
        val logo = (if (system.def.own) ui.arts[nameKey(system.def)] else ui.arts[artKey(CardStyle.Logo, system.def)]).takeIf { ui.cards != CardStyle.Logo && ui.cards != CardStyle.Tile }
        // Sin recuadro, el dibujo deja aire en su hueco: el nombre baja a buscarlo.
        val loose = ui.cards.dark && !ui.cardBack
        // El carrusel encoge las tarjetas hacia su centro: el nombre se acerca lo mismo.
        val closer = if (ui.systemsLayout == SystemsLayout.Carousel) 160.dp * (1f - SYSTEM_SCALES[ui.systemsSize.coerceIn(0, 2)]) else 0.dp
        // A elegir: más arriba deja sitio a tarjetas grandes en pantallas bajas; más abajo lo pega a ellas.
        val lift = when (ui.logoHeight) { 0 -> (-30).dp; 2 -> 14.dp; else -> 0.dp }
        Box(Modifier.height(56.dp).offset(y = (if (loose) 9.dp else 3.dp) + closer + lift), contentAlignment = Alignment.Center) {
            if (logo != null) SystemLogo(logo, system.def.name)
            // La tarjeta de logo ya dice el nombre: no se repite encima. Sin logo que enseñar, sí.
            else if (ui.cards != CardStyle.Logo || system.def.own || ui.arts[artKey(CardStyle.Logo, system.def)] == null) BasicText(system.def.name, style = text(24, FontWeight.Bold, align = TextAlign.Center))
        }
        val k = SYSTEM_SCALES[ui.systemsSize.coerceIn(0, 2)]
        // El logo grande sobresale de su franja: la cuadrícula empieza algo más abajo para no pisarlo.
        if (ui.systemsLayout == SystemsLayout.Grid) SystemsGrid(ui, Modifier.fillMaxWidth().weight(1f).padding(top = 30.dp, bottom = 4.dp))
        else Carousel(
            count = ui.systems.size,
            selected = ui.systemIndex,
            vertical = false,
            spacing = 250.dp * k,
            bleed = if (Lite) 48.dp else 0.dp,
            // El aura va detrás del centro del carrusel, antes de su recorte: nunca se corta.
            modifier = Modifier.fillMaxWidth().weight(1f).then(vfxStage(colorOf(system.def), 200.dp * k, key = ui.systemIndex)),
        ) { index ->
            // Más pequeños: la misma tarjeta a escala, sin rehacer su dibujo. Con efectos, cada tarjeta (con su
            // sombra, que cabe en el margen) se pinta en su propia capa: el carrusel atenúa las vecinas modulando
            // el alfa de cada trazo, y la sombra de elevación, que no se pinta bajo una tarjeta opaca, asomaba
            // a través de la tarjeta translúcida como un recuadro claro descuadrado (muy visible en la tele).
            // El margen no cuenta al medir (como en vfxShine): la tarjeta conserva su tamaño y su sitio. Abajo la
            // sombra llega lejos: con menos margen se cortaba en seco.
            Box(
                Modifier
                    .layout { measurable, c ->
                        val x = CARD_BLEED_X.roundToPx()
                        val y = CARD_BLEED_Y.roundToPx()
                        val p = measurable.measure(c.offset(2 * x, 2 * y))
                        layout((p.width - 2 * x).coerceAtLeast(0), (p.height - 2 * y).coerceAtLeast(0)) { p.place(-x, -y) }
                    }
                    // En un aparato justo solo la elegida lleva sombra ([SystemCard]) y solo ella necesita la capa:
                    // siete capas a pantalla casi completa eran lo que más pesaba al mover el carrusel en la tele.
                    .graphicsLayer { scaleX = k; scaleY = k; if (VisualEffects && (!Lite || index == ui.systemIndex)) compositingStrategy = CompositingStrategy.Offscreen }
                    .padding(horizontal = CARD_BLEED_X, vertical = CARD_BLEED_Y),
            ) {
                SystemCard(ui.systems[index], ui.cards, ui.arts[artKey(ui.cards, ui.systems[index].def)], ui.cardBack, index == ui.systemIndex, if (inCard) countOf(ui, ui.systems[index]) else null)
            }
        }
        Box(Modifier.fillMaxWidth().height(34.dp), contentAlignment = Alignment.Center) {
            if (below) BasicText(count.uppercase(), style = text(13, FontWeight.Bold, Muted).copy(letterSpacing = 2.4.sp), maxLines = 1)
        }
        Hints(systemsHints(system.def, Press.remote).s, visible = ui.legend, accent = colorOf(system.def))
    }
}

/**
 * Los sistemas en cuadrícula de baldosas, por columnas de arriba abajo, que se desplaza de lado hasta la
 * columna elegida. Las filas dependen del tamaño elegido (de 2 a 4) y las baldosas llenan el alto.
 * Solo se componen las columnas que se ven.
 */
@Composable
private fun SystemsGrid(ui: UiState, modifier: Modifier) {
    val rows = systemGridRows(ui.systemsSize)
    val count = ui.systems.size
    val columns = (count + rows - 1) / rows
    // Sin recorte: la elegida crece y echa sombra; a los lados la pantalla ya corta lo que sobra.
    BoxWithConstraints(modifier) {
        val gap = 14.dp
        // Sitio de sobra arriba y abajo para que la elegida crezca sin pisar el nombre ni la cuenta;
        // sin mínimo, para que quepan siempre las filas elegidas.
        val tile = ((maxHeight - gap * (rows + 1)) / (rows + 0.16f)).coerceAtMost(210.dp)
        val pitch = tile + gap
        val total = pitch * columns + gap
        val top = (maxHeight - (pitch * rows + gap)) / 2
        // La columna elegida queda centrada mientras se pueda; en los extremos la cuadrícula se apoya en el borde.
        val chosen = ui.systemIndex / rows
        val wanted = (gap + pitch * chosen + tile / 2 - maxWidth / 2).coerceIn(0.dp, (total - maxWidth).coerceAtLeast(0.dp))
        val centered = if (total < maxWidth) (maxWidth - total) / 2 else 0.dp
        // El desplazamiento solo se lee al colocar: deslizarse no recompone las baldosas en cada fotograma.
        val scroll = animateDpAsState(wanted, spring(dampingRatio = 0.9f, stiffness = 900f), label = "grid")
        val first by remember(pitch, gap) { derivedStateOf { ((scroll.value - gap) / pitch).toInt().coerceAtLeast(0) } }
        val shown = (maxWidth / pitch).toInt() + 2
        for (column in first..minOf(columns - 1, first + shown)) for (row in 0 until rows) {
            val index = column * rows + row
            if (index >= count) break
            key(index) {
                val x = centered + gap + pitch * column
                val y = top + gap + pitch * row
                Box(
                    Modifier
                        // La elegida, encima de sus vecinas: su marco y su sombra no quedan debajo.
                        .zIndex(if (index == ui.systemIndex) 1f else 0f)
                        .offset { IntOffset((x - scroll.value).roundToPx(), y.roundToPx()) }
                        .size(tile),
                ) {
                    SystemTile(ui.systems[index], ui.cards, ui.arts[artKey(ui.cards, ui.systems[index].def)], ui.arts[artKey(CardStyle.Logo, ui.systems[index].def)], tile, index == ui.systemIndex)
                }
            }
        }
    }
}

/** Una baldosa: panel claro redondeado con el dibujo del sistema; la elegida crece un poco y se enmarca en su color. */
@Composable
private fun SystemTile(system: GameSystem, style: CardStyle, art: java.io.File?, logo: java.io.File?, size: Dp, chosen: Boolean) {
    val color = systemColor(system.def)
    // Baldosa de color: más redonda, como los iconos de los ajustes.
    val tiled = style == CardStyle.Tile
    val shape = RoundedCornerShape(size * if (tiled) 0.24f else 0.16f)
    val grow by animateFloatAsState(if (chosen) 1.08f else 1f, spring(dampingRatio = 0.6f, stiffness = 600f), label = "tile")
    val shine = vfxShine(chosen)
    // El dibujo de las tarjetas elegido en Ajustes; si no lo hay, el logo; si tampoco, el nombre corto.
    // Con tarjetas de texto, texto: el nombre corto sobre el color del sistema, como en el carrusel.
    val picture = if (style == CardStyle.Text) null else art ?: logo
    val pictureStyle = if (art != null) style else CardStyle.Logo
    // La baldosa sigue al tema: antracita teñida del sistema en el oscuro, casi negra en OLED, blanca en el
    // claro y de su color vivo en Pop. Los logos, pensados para fondo claro, conservan una placa clara en todos
    // (como en el carrusel), salvo en la baldosa de color, que los pinta en blanco.
    val lightFace = !tiled && (skin.light || (picture != null && !pictureStyle.dark))
    val face = when {
        tiled -> tileFace(system.def)
        picture == null -> Brush.linearGradient(listOf(lerp(color, Color.White, 0.18f), lerp(color, Color.Black, 0.48f)))
        lightFace -> Brush.verticalGradient(listOf(Color(0xFFFBFBFA), Color(0xFFE6E7EA)))
        skin.pure -> Brush.verticalGradient(listOf(lerp(Color(0xFF111215), color, 0.08f), Color(0xFF050506)))
        skin.vivid -> Brush.verticalGradient(listOf(lerp(color, Color.White, 0.10f), lerp(color, Color.Black, 0.40f)))
        else -> Brush.verticalGradient(listOf(lerp(Color(0xFF3A3E49), color, 0.18f), lerp(Color(0xFF1E2027), color, 0.08f)))
    }
    val rim = when {
        tiled -> Color.White.copy(alpha = if (chosen) 0.9f else 0.16f)
        chosen -> color
        lightFace -> Color.Black.copy(alpha = 0.10f)
        else -> Color.White.copy(alpha = if (skin.pure) 0.14f else 0.10f)
    }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { scaleX = grow; scaleY = grow }
            .shadow(if (chosen) 18.dp else 6.dp, shape)
            .clip(shape)
            .background(face)
            .border(if (chosen) 4.dp else 1.dp, rim, shape)
            // El barrido de luz, sobre la baldosa ya medida: no la agranda.
            .then(shine),
        contentAlignment = Alignment.Center,
    ) {
        if (tiled) TileMark(system.def, picture, inkOn(popColors(system.def).first), size, Modifier.padding(size * 0.16f).fillMaxSize())
        else if (picture != null) SystemArt(picture, system.def, pictureStyle, Modifier.padding(size * 0.12f).fillMaxSize())
        else BasicText(
            system.def.short,
            style = text(10, FontWeight.Black, Color.White, TextAlign.Center)
                .copy(fontSize = (size.value * (if (system.def.short.length > 3) 0.22f else 0.30f) * fontPick.scale).sp),
            maxLines = 1,
        )
    }
}

@Composable
private fun SystemCard(system: GameSystem, style: CardStyle, art: java.io.File?, back: Boolean, chosen: Boolean = false, count: String? = null) {
    val color = systemColor(system.def)
    val shape = RoundedCornerShape(28.dp)
    val rim = Brush.verticalGradient(listOf(Color.White.copy(alpha = if (chosen && VisualEffects) 0.45f else 0.24f), color.copy(alpha = if (chosen && VisualEffects) 0.65f else 0.38f)))
    // El aura es la del carrusel (vfxStage); cada tarjeta solo levita, hace "pop" y recibe un barrido de luz.
    val focus = vfxFocus(chosen, color, floatDp = 6f, glowScale = 0f)
    val shine = vfxShine(chosen)
    // Mandos y consolas pueden ir sueltos, sin recuadro: el dibujo solo, algo mayor, en el mismo hueco.
    // El nombre ya lo dice el título de debajo. Los logos necesitan su fondo claro y lo conservan.
    if (style == CardStyle.Tile) {
        // Baldosa de color: un cuadrado redondeado de su color con el logo en blanco; la cuenta, si va dentro, debajo.
        val ink = inkOn(popColors(system.def).first)
        val square = RoundedCornerShape(64.dp)
        Box(
            Modifier
                .size(270.dp)
                .then(focus)
                // Solo la elegida: las vecinas van atenuadas y su sombra se transparentaba como un recuadro.
                .shadow(if (chosen) 24.dp else 0.dp, square)
                .then(shine)
                .clip(square)
                .background(tileFace(system.def))
                .border(if (chosen) 3.dp else 1.dp, Color.White.copy(alpha = if (chosen) 0.7f else 0.2f), square),
        ) {
            TileMark(system.def, art, ink, 270.dp, Modifier.align(Alignment.Center).padding(horizontal = 40.dp).padding(bottom = if (count != null) 24.dp else 0.dp).fillMaxSize())
            if (count != null) BasicText(
                count.uppercase(),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 22.dp),
                style = text(12, FontWeight.Bold, ink.copy(alpha = 0.85f)).copy(letterSpacing = 1.6.sp),
                maxLines = 1,
            )
        }
        return
    }
    if (art != null && style.dark && !back) {
        Box(Modifier.size(width = 270.dp, height = 320.dp).then(focus).then(shine), contentAlignment = Alignment.Center) {
            SystemArt(art, system.def, style, Modifier.size(254.dp))
        }
        return
    }
    if (art != null) {
        // Los logos están pensados para fondo claro: tarjeta clara con una franja del color del sistema.
        // Consolas y mandos llevan un acabado anodizado oscuro teñido sutilmente con el color del sistema.
        val cardBrush = if (style.dark && skin.vivid) {
            Brush.verticalGradient(listOf(lerp(color, Color.White, 0.10f), lerp(color, Color.Black, 0.40f)))
        } else if (style.dark) {
            Brush.verticalGradient(listOf(lerp(Color(0xFF424754), color, 0.22f), lerp(Color(0xFF21242C), color, 0.10f)))
        } else {
            Brush.verticalGradient(listOf(Color(0xFFF7F6F2), Color(0xFFE8E6E0)))
        }
        val barBrush = Brush.horizontalGradient(listOf(lerp(color, Color.Black, 0.18f).copy(alpha = 0.85f), color.copy(alpha = 0.85f), lerp(color, Color.White, 0.14f).copy(alpha = 0.85f)))
        Box(
            Modifier
                .size(width = 270.dp, height = 320.dp)
                .then(focus)
                .shadow(if (chosen || !Lite) 24.dp else 0.dp, shape)
                .then(shine)
                .clip(shape)
                .background(cardBrush)
                .border(1.dp, rim, shape),
        ) {
            SystemArt(art, system.def, style, Modifier.align(Alignment.Center).padding(horizontal = 24.dp).padding(bottom = 32.dp).size(220.dp))
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(42.dp).background(barBrush)) {
                Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.28f)))
                // Con la cuenta dentro: el nombre cede sitio y la cuenta nunca se corta.
                Row(Modifier.align(Alignment.Center).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    BasicText(
                        system.def.name.uppercase(),
                        modifier = Modifier.weight(1f, fill = false),
                        style = text(12, FontWeight.Bold, Color.White).copy(letterSpacing = 1.6.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (count != null) BasicText(
                        " · " + count.uppercase(),
                        style = text(12, FontWeight.Bold, Color.White.copy(alpha = 0.82f)).copy(letterSpacing = 1.2.sp),
                        maxLines = 1,
                    )
                }
            }
        }
        return
    }
    Box(
        Modifier
            .size(width = 270.dp, height = 320.dp)
            .then(focus)
            .shadow(if (chosen || !Lite) 24.dp else 0.dp, shape)
            .then(shine)
            .clip(shape)
            .background(Brush.linearGradient(listOf(lerp(color, Color.White, 0.18f), lerp(color, Color.Black, 0.48f))))
            .border(1.dp, rim, shape),
    ) {
        BasicText(
            system.def.short,
            modifier = Modifier.align(Alignment.Center),
            style = text(if (system.def.short.length > 3) 64 else 84, FontWeight.Black, Color.White),
        )
        BasicText(
            system.def.name.uppercase(),
            modifier = Modifier.align(Alignment.BottomStart).padding(22.dp),
            style = text(12, FontWeight.Bold, Color.White.copy(alpha = 0.85f)).copy(letterSpacing = 1.6.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Cara de la baldosa de color: el degradado de los iconos de los ajustes con el color vivo del sistema. */
private fun tileFace(def: SystemDef): Brush = popColors(def).first.let { Brush.verticalGradient(listOf(lerp(it, Color.White, 0.2f), it)) }

/**
 * Lo que lleva encima una baldosa de color: el logo pintado en [ink]. Sin logo, o si teñido queda en una
 * mancha (logos de bloque, de varios colores), el nombre corto. Se mide una vez por imagen ([Coverage]).
 */
@Composable
private fun TileMark(def: SystemDef, logo: java.io.File?, ink: Color, side: Dp, modifier: Modifier) {
    // null mientras no se sabe: el logo se carga invisible para no enseñar la mancha ni un momento.
    var solid by remember(logo) { mutableStateOf(if (logo == null) true else SOLID[logo.path]) }
    Box(modifier, contentAlignment = Alignment.Center) {
        if (logo != null && solid != true) {
            SystemArt(logo, def, CardStyle.Logo, Modifier.fillMaxSize().drawWithContent { if (solid == false) drawContent() }, tint = ink) { solid = it }
        }
        if (solid == true) BasicText(
            def.short,
            style = text(10, FontWeight.Black, ink, TextAlign.Center).copy(fontSize = (side.value * (if (def.short.length > 3) 0.22f else 0.30f) * fontPick.scale).sp),
            maxLines = 1,
        )
    }
}

/** Logos que, pintados de un solo color, quedan en una mancha, por ruta. Se mide al cargarlos la primera vez. */
private val SOLID = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

/** Mide, sin cambiarla, cuánto del recuadro del logo ya recortado es opaco: si casi todo, teñido no se leería. */
private class Coverage(private val path: String) : coil.transform.Transformation {
    override val cacheKey = "coverage"

    override suspend fun transform(input: android.graphics.Bitmap, size: coil.size.Size): android.graphics.Bitmap {
        val pixels = IntArray(input.width * input.height)
        input.getPixels(pixels, 0, input.width, 0, 0, input.width, input.height)
        SOLID[path] = pixels.count { it ushr 24 > 128 } > pixels.size * 0.62f
        return input
    }
}

/**
 * El logo del sistema, suelto sobre el fondo. Están dibujados para fondo claro, con letras oscuras: en los
 * temas oscuros llevan un filo blanco alrededor, la misma silueta pintada en blanco un poco hacia cada lado.
 */
@Composable
internal fun SystemLogo(art: java.io.File, name: String, scale: Float = 1f) {
    val context = LocalContext.current
    val request = remember(art) { coil.request.ImageRequest.Builder(context).data(art).transformations(if (Lite) listOf(Trim, Gpu) else listOf(Trim)).allowHardware(false).build() }
    val loader = imageLoader(context)
    // Todos ocupan parecido: los alargados mandan por ancho y los de dos líneas (NES, SNES) crecen en alto.
    var aspect by remember(art) { mutableStateOf(6.6f) }
    var w = min(330f, 128f * kotlin.math.sqrt(aspect))
    var h = w / aspect
    if (h > 80f) {
        h = 80f
        w = h * aspect
    }
    // Todos centrados a la misma altura: los altos crecen por igual hacia arriba y hacia abajo.
    Box(Modifier.wrapContentHeight(Alignment.CenterVertically, unbounded = true).size((w * scale).dp, (h * scale).dp), contentAlignment = Alignment.Center) {
        if (!skin.light) AsyncImage(
            model = request, imageLoader = loader, contentDescription = null, contentScale = ContentScale.Fit,
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(Color.White),
            modifier = Modifier.fillMaxSize().drawWithContent {
                val rim = 1.5.dp.toPx()
                for (turn in 0 until 8) {
                    val at = turn * Math.PI / 4
                    translate((kotlin.math.cos(at) * rim).toFloat(), (kotlin.math.sin(at) * rim).toFloat()) { this@drawWithContent.drawContent() }
                }
            },
        )
        AsyncImage(
            model = request, imageLoader = loader, contentDescription = name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize(),
            onSuccess = { state -> state.painter.intrinsicSize.let { if (it.width > 0f && it.height > 0f) aspect = it.width / it.height } },
        )
    }
}

/** Recorta los márgenes transparentes: cada tema deja un hueco distinto alrededor del dibujo. */
private object Trim : coil.transform.Transformation {
    override val cacheKey = "trim"

    override suspend fun transform(input: android.graphics.Bitmap, size: coil.size.Size): android.graphics.Bitmap {
        val w = input.width
        val h = input.height
        val pixels = IntArray(w * h)
        input.getPixels(pixels, 0, w, 0, 0, w, h)
        var left = w
        var top = h
        var right = -1
        var bottom = -1
        for (y in 0 until h) for (x in 0 until w) if (pixels[y * w + x] ushr 24 > 16) {
            if (x < left) left = x
            if (x > right) right = x
            if (y < top) top = y
            if (y > bottom) bottom = y
        }
        if (right < left || (left == 0 && top == 0 && right == w - 1 && bottom == h - 1)) return input
        return android.graphics.Bitmap.createBitmap(input, left, top, right - left + 1, bottom - top + 1)
    }
}

/**
 * En la tele ([Lite]), el dibujo ya recortado y medido pasa a la memoria de la GPU: en píxeles estaba dos
 * veces, una para leerlo y otra como textura. Va el último, porque los otros pasos leen los píxeles.
 */
private object Gpu : coil.transform.Transformation {
    override val cacheKey = "gpu"

    override suspend fun transform(input: android.graphics.Bitmap, size: coil.size.Size): android.graphics.Bitmap =
        runCatching { input.copy(android.graphics.Bitmap.Config.HARDWARE, false) }.getOrNull() ?: input
}

/** Parte del lado del hueco que ocupa un dibujo cuadrado; los alargados se compensan para pesar lo mismo. */
private const val ART_WEIGHT = 0.74f

/**
 * Arte de un sistema, sin sus márgenes y con la misma superficie aproximada que los demás, para
 * que una consola no se vea el doble que otra. Los mandos que el tema dibuja de pie se giran.
 */
@Composable
internal fun SystemArt(art: java.io.File, def: SystemDef, style: CardStyle, modifier: Modifier, tint: Color? = null, solid: ((Boolean) -> Unit)? = null) {
    val context = LocalContext.current
    var aspect by remember(art) { mutableStateOf(1f) }
    // Teñido de un color, además se mide si queda en una mancha; [solid] lo cuenta al cargar.
    val request = remember(art, tint != null) {
        coil.request.ImageRequest.Builder(context).data(art).transformations(listOfNotNull(Trim, if (tint != null) Coverage(art.path) else null, if (Lite) Gpu else null)).allowHardware(false).build()
    }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val side = min(maxWidth.value, maxHeight.value)
        var w = min(side, ART_WEIGHT * side * kotlin.math.sqrt(aspect))
        var h = w / aspect
        if (h > side) {
            h = side
            w = h * aspect
        }
        if (style.dark) {
            // Sombra de contacto bajo el dibujo real, no bajo el hueco: el mando o la consola quedan posados.
            // Elipse suave: un círculo con degradado estirado a lo ancho, sin bordes duros.
            val turn = turned(def, style)
            val seenWide = if (turn) h else w
            val seenTall = if (turn) w else h
            Spacer(
                Modifier.matchParentSize().drawBehind {
                    val sw = seenWide.dp.toPx() * 0.86f
                    val sh = maxOf(sw * 0.14f, 10.dp.toPx())
                    val at = Offset(size.width / 2f, size.height / 2f + seenTall.dp.toPx() / 2f)
                    scale(sw / sh, 1f, at) {
                        drawCircle(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.36f), Color.Transparent), center = at, radius = sh / 2f), radius = sh / 2f, center = at)
                    }
                },
            )
        }
        AsyncImage(
            model = request,
            imageLoader = imageLoader(context),
            contentDescription = def.name,
            contentScale = ContentScale.Fit,
            colorFilter = tint?.let { androidx.compose.ui.graphics.ColorFilter.tint(it) },
            onSuccess = { state ->
                state.painter.intrinsicSize.let { if (it.width > 0f && it.height > 0f) aspect = it.width / it.height }
                solid?.invoke(SOLID[art.path] == true)
            },
            onError = { solid?.invoke(true) },
            modifier = Modifier.size(w.dp, h.dp).graphicsLayer { rotationZ = if (turned(def, style)) -90f else 0f },
        )
    }
}

private var loader: ImageLoader? = null

/** Suelta las imágenes guardadas en memoria; al volver a hacer falta se leen otra vez del disco. */
internal fun trimImages() {
    loader?.memoryCache?.clear()
    trimCarts()
}

/**
 * Único cargador de imágenes de la app. Entiende SVG, guarda las imágenes opacas con 16 bits
 * por píxel (la mitad de memoria) y limita la caché a una fracción pequeña de la memoria.
 */
internal fun imageLoader(context: Context): ImageLoader =
    loader ?: ImageLoader.Builder(context.applicationContext)
        .components { add(SvgDecoder.Factory()) }
        .allowRgb565(true)
        .crossfade(false)
        .memoryCache { MemoryCache.Builder(context.applicationContext).maxSizePercent(0.10).build() }
        .build()
        .also { loader = it }

/**
 * Cuadro del cartucho de un juego (Y mantenida en la lista): su color, acabado y etiqueta, con el
 * cartucho al lado para ver cada cambio al momento.
 */
/** Aviso con una pregunta de sí o no, sobre todo lo demás. */
@Composable
private fun AskPanel(title: String, body: String, hints: String, accent: Color) {
    val panel = Panel
    val shape = RoundedCornerShape(22.dp)
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(24.dp).widthIn(max = 520.dp).clip(shape).background(panel).then(if (skin.vivid) Modifier.background(Brush.verticalGradient(listOf(lerp(panel, accent, wash(0f, accent)), panel))) else Modifier).border(1.dp, Paper.copy(alpha = 0.10f), shape).padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BasicText(title.uppercase(), style = text(13, FontWeight.Bold, Muted).copy(letterSpacing = 3.sp))
            Spacer(Modifier.height(14.dp))
            BasicText(body, style = text(17, align = TextAlign.Center))
            Spacer(Modifier.height(20.dp))
            Hints(hints, Modifier.padding(bottom = 0.dp), accent = accent)
        }
    }
}

@Composable
private fun CartPanel(ui: UiState, accent: Color) {
    val (system, game) = ui.cartGame() ?: return
    val custom = Customs[customKey(system.def, game)]
    val rows = listOf(
        Triple(S.SHELL_COLOR, custom?.color?.label ?: S.AUTOMATIC.s, S.HELP_SHELL_COLOR),
        Triple(S.SHELL_FINISH, custom?.finish?.label ?: S.AUTOMATIC.s, S.HELP_SHELL_FINISH),
        Triple(S.SHELL_LABEL, labelName(custom?.label), S.HELP_SHELL_LABEL),
        Triple(S.SHELL_PICK, S.SHELL_PICK_GO.s, S.HELP_SHELL_PICK),
        Triple(S.SHELL_RESET, S.SHELL_RESET_GO.s, S.HELP_SHELL_RESET),
    )
    val at = CART_ROWS.indexOf(ui.cartRow).coerceAtLeast(0)
    val panel = Panel
    val shape = RoundedCornerShape(22.dp)
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(18.dp).widthIn(max = 760.dp).fillMaxWidth().clip(shape)
                .background(panel).background(Brush.verticalGradient(listOf(lerp(panel, accent, wash(0.16f, accent)), panel)))
                .border(1.dp, Paper.copy(alpha = 0.10f), shape).padding(20.dp),
        ) {
            BasicText(
                "${S.TAB_CART.s.uppercase()}  ·  ${game.title.uppercase()}",
                style = text(13, FontWeight.Bold, Muted).copy(letterSpacing = 4.sp), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(230.dp), contentAlignment = Alignment.Center) { Cover(game, accent, 220.dp, media = system.def, tilt = true) }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    rows.forEachIndexed { index, (name, value, _) ->
                        val selected = index == at
                        Column(
                            Modifier.fillMaxWidth()
                                .selectedRow(selected, panel, accent, RoundedCornerShape(12.dp))
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            BasicText(name.s, style = text(12, FontWeight.Bold, if (selected) Paper else Muted), maxLines = 1)
                            BasicText(
                                if (selected) "‹  $value  ›" else value,
                                modifier = Modifier.valuePulse(selected, value, TransformOrigin(0f, 0.5f)),
                                style = text(16, FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            BasicText(rows[at].third.s, modifier = Modifier.fillMaxWidth().height(38.dp), style = text(13, color = Muted), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Hints(S.HINTS_SETTINGS.s, accent = accent)
        }
    }
}

@Composable
private fun GamesScreen(ui: UiState, system: GameSystem, accent: Color) {
    val games = ui.games(system)
    val index = ui.indexOf(system)
    val game = games[index]
    val title = favTitle(game.title, ui.isFavorite(system, game))
    val sortLabel = ui.sort.label.uppercase()
    // Con dos pantallas, «Jugar» dice en cuál se abrirá (▲ principal, ▼ la otra) y qué hace mantener A.
    val hints = S.HINTS_GAMES.s.let { all ->
        if (!Dual.available) return@let all
        val up = Dual.screenOf(system.def, other = false) == 0
        all.substringBefore("     ") + (if (up) " ▲" else " ▼") + "  ·  " + S.HOLD.s + (if (up) " ▼" else " ▲") + "     " + all.substringAfter("     ")
    }.let { all ->
        // Con cartucho que retocar, la leyenda dice que Y mantenida abre su cuadro.
        // Con cartucho que retocar, o una app a la que poner imagen, la leyenda dice qué abre Y mantenida.
        val held = if (game.app != null) S.APP_IMAGE.s else if (ui.cartGame() != null) S.TAB_CART.s else null
        // X mantenida busca el juego en ScreenScraper.
        val withSearch = if (game.app != null) all else all.replaceFirst("     Y  ", "  ·  ${S.HOLD.s} ${S.SCRAPE_HOLD.s}     Y  ")
        if (held == null) withSearch else withSearch.substringBefore("     SELECT") + "  ·  " + S.HOLD.s + " " + held + "     SELECT" + withSearch.substringAfter("     SELECT")
    }
    // En una colección, cada juego con el soporte y la caja de su propio sistema.
    fun mediaOf(g: Game) = (g.home ?: system.def).takeIf { ui.shown == Covers.Media }
    val media = mediaOf(game)
    // Con escaparate en la otra pantalla, el vídeo sale allí; con una sola, aquí, en la carátula elegida.
    val clip = clipOf(ui, game, Dual.second == null && !ui.launching)
    // Al abrir, la carátula crece; el cartucho o el disco tienen su propia animación.
    val zoom by animateFloatAsState(if (ui.launching && media == null) 1.35f else 1f, tween(160), label = "launch")
    // Con escaparate en la otra pantalla, la animación de abrir es allí y aquí el cartucho se queda.
    val going = ui.launching && Dual.second == null
    // La lista tiene un tamaño en la pantalla principal y otro en la segunda.
    val k = Dual.listScale

    if (ui.view == ViewMode.Column) {
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(44.dp))
            GamesHeader(system.def.name.uppercase(), "${index + 1} / ${games.size}", sortLabel, accent, Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
                // El aura va detrás del centro del carrusel (no se recorta); cada carátula solo levita.
                Carousel(games.size, index, vertical = true, spacing = 185.dp * k, modifier = Modifier.width(270.dp * k).fillMaxHeight().then(vfxStage(accent, 190.dp * k, !ui.launching, key = index)), zoom = zoom) {
                    // Con soporte (cartucho o disco) solo el barrido: su animación propia manda y Insert lee su posición.
                    val lift = if (ui.shown == Covers.Media) Modifier else vfxFocus(it == index, accent, floatDp = 6f, key = index)
                    Box(Modifier.then(lift).then(vfxShine(it == index, index)), contentAlignment = Alignment.Center) {
                        Cover(games[it], accent, 200.dp * k, media = mediaOf(games[it]), launch = going && it == index, video = clip.takeIf { _ -> it == index }, chosen = it == index, tilt = it == index, box = games[it].home ?: system.def, look = ui.shown)
                    }
                }
                BasicText(title, modifier = Modifier.padding(end = 24.dp), style = text(24, FontWeight.Bold), maxLines = 5, overflow = TextOverflow.Ellipsis)
            }
            Hints(hints, Modifier.fillMaxWidth(), ui.legend, accent = accent)
        }
    } else {
        val cube = ui.view == ViewMode.Cube
        val flow = !cube && ui.shown == Covers.Flow
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(44.dp))
            GamesHeader(system.def.name.uppercase(), "${index + 1} / ${games.size}", sortLabel, accent)
            Carousel(
                games.size, index, vertical = false,
                spacing = if (cube) 320.dp * k else if (flow) 150.dp * k * cartonSpread(system.def) else 240.dp * k,
                // El aura va detrás del centro del carrusel, antes de su recorte: asoma alrededor de la carátula elegida.
                modifier = Modifier.fillMaxWidth().weight(1f).then(vfxStage(accent, 260.dp * k, !ui.launching, key = index)).graphicsLayer { scaleX = if (cube) zoom else 1f; scaleY = scaleX },
                cube = cube, flow = flow, zoom = zoom, selfTurn = flow && hasCarton(system.def),
            ) {
                val chosen = it == index
                val home = games[it].home ?: system.def
                // Solo levita el elegido; en el suelo del flow (reflejo) y con soporte propio, quieto.
                val lift = if (flow || ui.shown == Covers.Media) 0f else 6f
                // Con soporte (cartucho o disco) o en cubo solo el barrido, sin pop: su animación propia/la bisagra manda y Insert lee su posición.
                val pop = if (cube || ui.shown == Covers.Media) Modifier else vfxFocus(chosen, accent, floatDp = lift, key = index)
                Box(Modifier.then(pop).then(vfxShine(chosen, index)), contentAlignment = Alignment.Center) {
                    if (cube) CubeFace(games[it], accent, k, mediaOf(games[it]), going && chosen, clip.takeIf { chosen }, chosen, ui.shown)
                    else if (flow) Cover(games[it], accent, 250.dp * k, reflect = true, tilt = chosen, box = home)
                    else Cover(games[it], accent, 300.dp * k, media = mediaOf(games[it]), launch = going && chosen, video = clip.takeIf { chosen }, chosen = chosen, tilt = chosen, box = home, look = ui.shown)
                }
            }
            BasicText(
                title,
                modifier = Modifier.padding(horizontal = 32.dp).height(64.dp),
                style = text(22, FontWeight.Bold, align = TextAlign.Center),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(20.dp))
            Hints(hints, visible = ui.legend, accent = accent)
        }
    }
}

/** Cabecera de la lista de juegos: sistema, posición en cápsula y orden. */
@Composable
internal fun GamesHeader(name: String, position: String, sort: String, accent: Color, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        BasicText(name, style = text(13, FontWeight.Bold, Muted).copy(letterSpacing = 3.sp), maxLines = 1)
        Spacer(Modifier.width(12.dp))
        BasicText(
            position,
            modifier = Modifier.clip(RoundedCornerShape(50)).background(accent.copy(alpha = 0.25f)).padding(horizontal = 10.dp, vertical = 2.dp),
            style = text(13, FontWeight.Bold, Paper),
            maxLines = 1,
        )
        if (sort.isNotBlank()) {
            Spacer(Modifier.width(12.dp))
            BasicText(sort, style = text(13, color = Muted).copy(letterSpacing = 3.sp), maxLines = 1)
        }
    }
}

/**
 * Cuadro de una colección o sistema propio (Y): nombre, sus juegos o apps, color y borrar. Borrar
 * pide pulsar A dos veces y solo quita la colección: los juegos y las apps se quedan.
 */
@Composable
private fun ShelfPanel(ui: UiState, system: GameSystem, accent: Color) {
    val shelf = Shelves.of(system.def.id)
    val apps = shelf?.apps == true
    val panel = Panel
    val shape = RoundedCornerShape(22.dp)
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(18.dp).widthIn(max = 560.dp).fillMaxWidth().clip(shape)
                .background(panel).background(Brush.verticalGradient(listOf(lerp(panel, accent, wash(0.16f, accent)), panel)))
                .border(1.dp, Paper.copy(alpha = 0.10f), shape).padding(20.dp),
        ) {
            BasicText(system.def.name.uppercase(), style = text(13, FontWeight.Bold, Muted).copy(letterSpacing = 4.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(12.dp))
            for (row in shelfRows(system.def.id)) {
                val selected = row == ui.shelfRow
                val (name, value) = when (row) {
                    0 -> S.SHELF_NAME.s to (shelf?.name ?: "")
                    1 -> (if (apps) S.SHELF_APPS.s else S.SHELF_GAMES.s) to "${system.games.size}  ·  ${S.SHELF_EDIT_GO.s}"
                    2 -> S.SHELF_COLOR.s to ""
                    else -> S.SHELF_DELETE.s to if (ui.shelfArmed) S.SHELF_DELETE_SURE.s else S.SHELF_DELETE_SAFE.s
                }
                Row(
                    Modifier.fillMaxWidth()
                        .selectedRow(selected, panel, accent, RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(name, style = text(17, FontWeight.Bold), maxLines = 1)
                    Spacer(Modifier.width(16.dp).weight(1f))
                    if (row == 2) {
                        if (selected) BasicText("‹  ", style = text(15, color = Paper))
                        Box(Modifier.size(22.dp).clip(RoundedCornerShape(11.dp)).background(Color(system.def.color)))
                        if (selected) BasicText("  ›", style = text(15, color = Paper))
                    } else BasicText(
                        value, style = text(15, color = if (selected) Paper else Muted, align = TextAlign.End),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Hints(S.HINTS_SHELF_PANEL.s, Modifier.fillMaxWidth(), accent = accent)
        }
    }
}

/**
 * Ficha del juego (X): su imagen, el título, los datos de ES-DE que tenga y la descripción, que baja y sube
 * con la cruceta. Sin datos, un aviso de cómo conseguirlos en vez de una ficha vacía.
 */
@Composable
private fun DetailsPanel(ui: UiState, game: Game, accent: Color) {
    val info = ui.detailsInfo
    val panel = Panel
    val shape = RoundedCornerShape(22.dp)
    // Sin vídeo ni carátula, X no tiene nada que enseñar a pantalla completa: no se ofrece.
    val hints = S.HINTS_DETAILS.s.let { all -> if (game.video != null || game.cover != null) all else all.split("     ").filterNot { it.startsWith("X ") }.joinToString("     ") }
    val facts = listOfNotNull(
        info?.year?.let { S.INFO_YEAR.s to it },
        info?.genre?.let { S.INFO_GENRE.s to it },
        info?.developer?.let { S.INFO_DEVELOPER.s to it },
        info?.publisher?.let { S.INFO_PUBLISHER.s to it },
        info?.players?.let { S.INFO_PLAYERS.s to it },
        info?.stars?.let { S.INFO_RATING.s to starText(it) },
    )
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(horizontal = 18.dp, vertical = 34.dp).widthIn(max = 760.dp).fillMaxSize().clip(shape)
                .background(panel).background(Brush.verticalGradient(listOf(lerp(panel, accent, wash(0.16f, accent)), panel)))
                .border(1.dp, Paper.copy(alpha = 0.10f), shape).padding(20.dp),
        ) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Box(Modifier.width(180.dp), contentAlignment = Alignment.TopCenter) { Cover(game, accent, 180.dp) }
                Spacer(Modifier.width(20.dp))
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    BasicText((ui.detailsDef?.name ?: "").uppercase(), style = text(12, FontWeight.Bold, Muted).copy(letterSpacing = 3.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(4.dp))
                    BasicText(game.title, style = text(21, FontWeight.Bold), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(10.dp))
                    for ((name, value) in facts) Row(Modifier.padding(vertical = 1.dp)) {
                        BasicText(name, modifier = Modifier.width(112.dp), style = text(13, color = Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        BasicText(value, style = text(13, FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (facts.isNotEmpty()) Spacer(Modifier.height(10.dp))
                    val desc = info?.desc ?: S.INFO_NONE.s.takeIf { info == null }
                    if (desc != null) BasicText(
                        desc,
                        // Solo la cruceta mueve el texto (desde MainActivity); el dedo no.
                        modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(ui.detailsScroll, enabled = false),
                        style = text(14, color = if (info == null) Muted else Paper.copy(alpha = 0.9f)),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Hints(hints, Modifier.fillMaxWidth(), accent = accent)
        }
    }
}

/** Teclado de K'Os con la lista de juegos o apps al lado: se escribe con la cruceta y A, y se marca con A. */
@Composable
private fun PickerPanel(picker: Picker, accent: Color) {
    val panel = Panel
    Box(Modifier.fillMaxSize().background(panel).background(Brush.verticalGradient(listOf(lerp(panel, accent, wash(0.16f, accent)), panel))))
    Column(Modifier.fillMaxSize().padding(horizontal = 30.dp).padding(top = 26.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText(picker.title.uppercase(), modifier = Modifier.weight(1f), style = text(13, FontWeight.Bold, Muted).copy(letterSpacing = 4.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (picker.listed && !picker.single) BasicText(S.PICK_CHOSEN.s(picker.chosen.size), style = text(13, FontWeight.Bold, Muted))
        }
        Spacer(Modifier.height(14.dp))
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        // El teclado llena lo que haya: todo el ancho si está solo, y algo más de la mitad junto a una lista.
        val wide = if (picker.listed) (maxWidth * 0.54f).coerceIn(337.dp, 560.dp) else maxWidth.coerceAtMost(720.dp)
        val tall = ((maxHeight - 88.dp) / 5).coerceIn(34.dp, if (picker.listed) 50.dp else 60.dp)
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center) {
            Column(Modifier.width(wide)) {
                val empty = picker.text.isEmpty()
                BasicText(
                    if (empty && picker.listed) S.PICK_SEARCH.s else picker.display() + "▏",
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = 0.28f)).padding(horizontal = 14.dp, vertical = 10.dp),
                    style = text(18, FontWeight.Bold, if (empty && picker.listed) Muted else Paper), maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(12.dp))
                Keyboard(picker, accent, wide, tall)
            }
            if (picker.listed) {
                Spacer(Modifier.width(20.dp))
                PickList(picker, accent, Modifier.weight(1f).fillMaxHeight())
            }
        }
        }
        Hints(if (picker.account) S.HINTS_ACCOUNT.s + (if (picker.mode == Pick.SsPassword) "     SELECT  " + S.HINT_SHOW.s else "") else if (picker.single) S.HINTS_PICK_ONE.s else if (picker.listed) S.HINTS_PICK_LIST.s else S.HINTS_PICK_NAME.s, Modifier.fillMaxWidth(), accent = accent)
    }
}

@Composable
private fun Keyboard(picker: Picker, accent: Color, wide: Dp, tall: Dp) {
    val panel = Panel
    val gap = 4.dp
    val key = (wide - gap * 9) / 10
    val third = (wide - gap * 2) / 3
    // La letra crece con la tecla: 15 en la de siempre (34 de alto).
    val letter = (tall.value * 0.44f).toInt().coerceIn(15, 24)
    @Composable
    fun Key(index: Int, label: String, width: Dp) {
        val on = !picker.inList && picker.key == index
        // Tecla física; la elegida lleva el acento y, con efectos, un halo exterior estático.
        val glow = if (on && VisualEffects) Modifier.drawBehind {
            val g = 3.dp.toPx()
            drawRoundRect(accent.copy(alpha = 0.18f), Offset(-g, -g), Size(size.width + 2 * g, size.height + 2 * g), CornerRadius(8.dp.toPx() + g))
        } else Modifier
        Box(
            Modifier.size(width = width, height = tall).then(glow)
                .keycap(if (on) lerp(panel, accent, 0.6f) else Paper.copy(alpha = 0.12f), if (on) accent.copy(alpha = 0.7f) else Paper.copy(alpha = 0.24f), 8.dp),
            contentAlignment = Alignment.Center,
        ) { BasicText(label, style = text(letter, FontWeight.Bold, if (on) Paper else Paper.copy(alpha = 0.85f)), maxLines = 1) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        for (r in 0 until 4) Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            for (c in 0 until 10) {
                val index = r * 10 + c
                // Las letras se ven como se van a escribir.
                Key(index, picker.keyAt(index).let { if (it == ' ') "␣" else it.toString() }, key)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            Key(KEY_SPACE, if (picker.account) listOf("ABC", "#+=", "abc")[picker.layer] else S.KEY_SPACE.s, third)
            Key(KEY_DELETE, "⌫", third)
            Key(KEY_OK, "OK", third)
        }
    }
}

private const val PICK_ROWS = 7

@Composable
private fun PickList(picker: Picker, accent: Color, modifier: Modifier) {
    val panel = Panel
    val items = picker.results()
    val context = LocalContext.current
    val apps = picker.mode == Pick.Apps || picker.mode == Pick.Emulator
    Column(modifier) {
        if (items.isEmpty()) {
            BasicText(S.PICK_NONE.s, modifier = Modifier.padding(14.dp), style = text(15, color = Muted))
            return@Column
        }
        val start = (picker.row - PICK_ROWS / 2).coerceIn(0, (items.size - PICK_ROWS).coerceAtLeast(0))
        for (index in start until (start + PICK_ROWS).coerceAtMost(items.size)) {
            val item = items[index]
            val selected = picker.inList && index == picker.row
            val on = item.id in picker.chosen
            Row(
                Modifier.fillMaxWidth().height(46.dp)
                    .selectedRow(selected, panel, accent, RoundedCornerShape(10.dp), radius = 10.dp)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // En la búsqueda para jugar se elige uno y se salta a él: sin casilla que marcar.
                if (picker.mode != Pick.Play) {
                    Box(
                        Modifier.size(20.dp).keycap(if (on) accent else Color.Black.copy(alpha = 0.3f), if (on) Color.White.copy(alpha = 0.45f) else Paper.copy(alpha = 0.24f), 6.dp),
                        contentAlignment = Alignment.Center,
                    ) { if (on) BasicText("✓", style = text(12, FontWeight.Bold, Color.White)) }
                    Spacer(Modifier.width(10.dp))
                }
                if (apps) {
                    val icon = remember(item.id) {
                        runCatching { context.packageManager.getApplicationIcon(item.id).toBitmap(72, 72).asImageBitmap() }.getOrNull()
                    }
                    if (icon != null) androidx.compose.foundation.Image(icon, null, Modifier.size(30.dp))
                    Spacer(Modifier.width(10.dp))
                }
                Column(Modifier.weight(1f)) {
                    BasicText(item.title, style = text(16, FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BasicText(item.detail, style = text(11, color = Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Cara del cubo: fondo opaco para que la cara vecina no se transparente al girar. */
@Composable
private fun CubeFace(game: Game, accent: Color, k: Float, media: SystemDef?, launch: Boolean, video: Clip?, chosen: Boolean, look: Covers) {
    // El cartucho o el disco van sueltos, sin el recuadro de la cara.
    val loose = media != null && (game.media != null || hasMedia(media))
    Box(
        Modifier
            .size(320.dp * k)
            .then(if (loose) Modifier else Modifier.background(Brush.verticalGradient(listOf(lerp(Ink, accent, 0.3f), lerp(Ink, accent, 0.08f)))))
            .padding(14.dp * k),
        contentAlignment = Alignment.Center,
    ) { Cover(game, accent, 292.dp * k, media = media, launch = launch, video = video, chosen = chosen, look = look) }
}

/**
 * Carátula del juego, o una caja con el título cuando no hay imagen. Con [media], su cartucho o disco;
 * con un [look] de carpeta, esa imagen.
 */
@Composable
internal fun Cover(
    game: Game, accent: Color, size: Dp, reflect: Boolean = false, media: SystemDef? = null,
    launch: Boolean = false, video: Clip? = null, chosen: Boolean = false, tilt: Boolean = false, box: SystemDef? = null,
    look: Covers = Covers.Flat,
) {
    if (media != null && (game.media != null || hasMedia(media))) {
        MediaCover(media, game, accent, size, imageLoader(LocalContext.current), launch, video, chosen, tilt)
        return
    }
    // Otra imagen elegida (caja 3D, captura, marquesina…): tal cual es, sin caja de cartón. Si el juego no la tiene, su carátula.
    Pictures.of(look, game)?.let { picture ->
        Cover(game.copy(cover = picture), accent, size, video = video)
        return
    }
    // Con caja modelada para el sistema, la carátula es su caja de cartón.
    if (box != null && hasCarton(box)) {
        val angle = LocalFlowAngle.current
        if (game.cover != null) {
            CartonCover(box, game, size, video, tilt, angle)
            return
        }
        // Sin carátula no hay caja, pero en el carrusel en perspectiva tiene que girar igual que las demás.
        if (angle != null) {
            Box(Modifier.graphicsLayer { rotationY = angle(); cameraDistance = 10f * density }) { Cover(game, accent, size, reflect, media, launch, video, chosen, tilt) }
            return
        }
    }
    if (reflect && game.cover != null) {
        val loader = imageLoader(LocalContext.current)
        Column {
            AsyncImage(
                model = game.cover, imageLoader = loader, contentDescription = game.title,
                contentScale = ContentScale.Fit, alignment = Alignment.BottomCenter, modifier = Modifier.size(size),
            )
            // Reflejo: la misma imagen boca abajo, que se desvanece en su propia capa.
            // Sin él queda su hueco, para que la carátula no cambie de sitio.
            if (!Reflections) Spacer(Modifier.size(width = size, height = size * 0.3f)) else Box(
                Modifier.size(width = size, height = size * 0.3f).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.clipToBounds().drawWithContent {
                    drawContent()
                    drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.38f), Color.Transparent)), blendMode = BlendMode.DstIn)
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
    Swap(video, size) {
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
                BasicText(game.title, style = text(17, FontWeight.Bold, Color.White, TextAlign.Center), maxLines = 6, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Aviso discreto de la canción que suena mientras se navega por los juegos. */
@Composable
private fun BoxScope.NowPlaying(track: Track, playing: Boolean) {
    val shape = RoundedCornerShape(50)
    // Cápsula como las de la barra de estado: su centro vertical coincide con el de ellas (12 dp arriba + 4 dp de relleno).
    BasicText(
        (if (playing) "♪  " else "Ⅱ  ") + track.title,
        modifier = Modifier.align(Alignment.TopCenter).padding(top = 14.dp).widthIn(max = 250.dp)
            .background(Panel.copy(alpha = 0.65f), shape)
            .border(1.dp, Paper.copy(alpha = 0.08f), shape)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        style = text(12, color = Muted, align = TextAlign.Center),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Filas de la lista de canciones que caben a la altura del panel de la carátula. */
private const val TRACK_ROWS = 7

@Composable
private fun MusicScreen(music: MusicPlayer, accent: Color, legend: Boolean) {
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(44.dp))
            val count = if (music.tracks.isEmpty()) "" else "   ${music.selected + 1} / ${music.tracks.size}"
            BasicText(S.MUSIC.s + count, style = text(13, FontWeight.Bold, Muted).copy(letterSpacing = 3.sp))
            when {
                !music.scanned -> Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    BasicText(S.SEARCHING_MUSIC.s, style = text(20, FontWeight.Bold))
                }
                music.tracks.isEmpty() -> Column(Modifier.weight(1f).padding(40.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    BasicText(S.NO_MUSIC.s, style = text(24, FontWeight.Bold))
                    Spacer(Modifier.height(10.dp))
                    BasicText(S.NO_MUSIC_HOW.s, style = text(15, color = Muted, align = TextAlign.Center))
                }
                else -> Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    // La lista empieza a la altura de la carátula y mide lo mismo que el panel.
                    Row(Modifier.widthIn(max = 880.dp).fillMaxWidth().padding(horizontal = 26.dp), verticalAlignment = Alignment.Top) {
                        NowPlayingPanel(music, accent, Modifier.width(236.dp))
                        Spacer(Modifier.width(22.dp))
                        TrackList(music, accent, Modifier.weight(1f))
                    }
                }
            }
            Hints(S.HINTS_MUSIC.s, visible = legend, accent = accent)
        }
        if (music.eqOpen) EqPanel(music, accent)
    }
}

/** Lista alineada arriba: solo se desplaza cuando la selección sale de las filas visibles. */
@Composable
private fun TrackList(music: MusicPlayer, accent: Color, modifier: Modifier) {
    val window = remember { IntArray(1) }
    val last = (music.tracks.size - TRACK_ROWS).coerceAtLeast(0)
    window[0] = window[0].coerceIn((music.selected - TRACK_ROWS + 1).coerceAtLeast(0), music.selected).coerceIn(0, last)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        for (index in window[0] until minOf(window[0] + TRACK_ROWS, music.tracks.size)) {
            key(index) { TrackRow(music.tracks[index], index == music.selected, index == music.current, music.playing, accent) }
        }
    }
}

private fun hz(frequency: Int): String = if (frequency < 1000) "$frequency" else "%.1fk".format(java.util.Locale.ROOT, frequency / 1000f).replace(".0k", "k")

/** Ecualizador: preajuste arriba y una barra vertical por banda. */
@Composable
private fun BoxScope.EqPanel(music: MusicPlayer, accent: Color) {
    val gains = music.gains
    val bright = lerp(accent, Color.White, 0.35f)
    val shape = RoundedCornerShape(22.dp)
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)))
    Column(
        Modifier
            .align(Alignment.Center)
            .width(480.dp)
            .clip(shape)
            .background(Panel)
            .border(1.dp, Paper.copy(alpha = 0.10f), shape)
            .padding(horizontal = 26.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(S.EQUALIZER.s, style = text(13, FontWeight.Bold, Muted).copy(letterSpacing = 4.sp))
        Spacer(Modifier.height(12.dp))
        BasicText("‹   ${music.preset.label}   ›", style = text(20, FontWeight.Bold))
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            for (band in EQ_BANDS.indices) {
                val selected = band == music.eqBand
                val gain = gains[band]
                Column(
                    Modifier
                        .width(66.dp)
                        .selectedRow(selected, Panel, accent, RoundedCornerShape(12.dp), indicator = false)
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    BasicText(if (gain > 0) "+$gain" else "$gain", style = text(13, FontWeight.Bold, if (selected) Paper else Muted))
                    Spacer(Modifier.height(8.dp))
                    androidx.compose.foundation.Canvas(Modifier.width(30.dp).height(150.dp)) {
                        val cx = size.width / 2
                        val knob = 9.dp.toPx()
                        val middle = size.height / 2
                        val y = middle - gain / EQ_MAX.toFloat() * (middle - knob)
                        val cap = androidx.compose.ui.graphics.StrokeCap.Round
                        fun at(y: Float) = androidx.compose.ui.geometry.Offset(cx, y)
                        drawLine(Groove, at(knob), at(size.height - knob), 5.dp.toPx(), cap)
                        drawLine(bright, at(middle), at(y), 5.dp.toPx(), cap)
                        drawLine(Muted.copy(alpha = 0.6f), androidx.compose.ui.geometry.Offset(0f, middle), androidx.compose.ui.geometry.Offset(size.width, middle), 1.dp.toPx())
                        drawCircle(if (selected) Paper else bright, knob, at(y))
                    }
                    Spacer(Modifier.height(8.dp))
                    BasicText(hz(EQ_BANDS[band]), style = text(12, color = Muted))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Hints(S.HINTS_EQ.s, accent = accent)
    }
}

/** Carátula, título, progreso y controles de la canción que suena (o de la elegida si no suena nada). */
@Composable
private fun NowPlayingPanel(music: MusicPlayer, accent: Color, modifier: Modifier) {
    val track = music.now ?: music.tracks.getOrNull(music.selected) ?: return
    val info by androidx.compose.runtime.produceState<TrackInfo?>(null, track.file) {
        value = null
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { readTrackInfo(track.file) }
    }
    val art = remember(info) { info?.art?.asImageBitmap() }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(204.dp)
                .shadow(18.dp, RoundedCornerShape(16.dp))
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(listOf(lerp(accent, Color.White, 0.12f), lerp(accent, Color.Black, 0.6f)))),
            contentAlignment = Alignment.Center,
        ) {
            if (art != null) {
                androidx.compose.foundation.Image(art, track.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                BasicText("♪", style = text(76, FontWeight.Bold, Paper.copy(alpha = 0.85f)))
            }
        }
        Spacer(Modifier.height(14.dp))
        BasicText(info?.title ?: track.title, style = text(17, FontWeight.Bold, align = TextAlign.Center), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(3.dp))
        BasicText(
            listOfNotNull(info?.artist, info?.album ?: track.album.takeIf { it.isNotEmpty() }).joinToString("  ·  ").ifEmpty { " " },
            style = text(13, color = Muted, align = TextAlign.Center), maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(12.dp))
        Progress(music, accent)
        Spacer(Modifier.height(10.dp))
        Transport(music.playing, music.shuffle, lerp(accent, Color.White, 0.45f))
    }
}

@Composable
private fun TrackRow(track: Track, selected: Boolean, current: Boolean, playing: Boolean, accent: Color) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(44.dp)
            .selectedRow(selected, Panel, accent, RoundedCornerShape(12.dp), idle = Panel)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(if (!current) "" else if (playing) "♪" else "Ⅱ", style = text(15, FontWeight.Bold), modifier = Modifier.width(24.dp))
        BasicText(track.title, style = text(15, if (current) FontWeight.Bold else FontWeight.Normal), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
    }
}

private fun clock(ms: Int): String = "%d:%02d".format(ms / 60000, ms / 1000 % 60)

@Composable
private fun Progress(music: MusicPlayer, accent: Color) {
    var position by remember { mutableStateOf(0) }
    var duration by remember { mutableStateOf(0) }
    LaunchedEffect(music.current, music.playing) {
        do {
            position = music.position()
            duration = music.duration()
            delay(500)
        } while (music.playing)
    }
    Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Groove)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f).background(lerp(accent, Color.White, 0.35f)))
    }
    Spacer(Modifier.height(5.dp))
    Row(Modifier.fillMaxWidth()) {
        BasicText(clock(position), style = text(11, color = Muted), modifier = Modifier.weight(1f))
        BasicText(if (duration > 0) clock(duration) else "–:––", style = text(11, color = Muted))
    }
}

/** Controles dibujados: aleatorio, anterior, reproducir o pausa y siguiente. Se manejan con el mando. */
@Composable
private fun Transport(playing: Boolean, shuffle: Boolean, highlight: Color) {
    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(46.dp)) {
        val cy = size.height / 2
        val cx = size.width / 2
        val u = size.height / 46f
        fun triangle(x: Float, half: Float, right: Boolean, color: Color) {
            val path = androidx.compose.ui.graphics.Path().apply {
                val tip = if (right) x + half else x - half
                val base = if (right) x - half else x + half
                moveTo(base, cy - half * 1.1f); lineTo(tip, cy); lineTo(base, cy + half * 1.1f); close()
            }
            drawPath(path, color)
        }
        // Centro: círculo claro con el símbolo oscuro.
        drawCircle(Paper, radius = 22 * u, center = androidx.compose.ui.geometry.Offset(cx, cy))
        if (playing) {
            for (dx in listOf(-7f, 3f)) drawRect(Ink, androidx.compose.ui.geometry.Offset(cx + dx * u, cy - 9 * u), androidx.compose.ui.geometry.Size(4.5f * u, 18 * u))
        } else {
            triangle(cx + 1.5f * u, 8 * u, true, Ink)
        }
        // Anterior y siguiente: triángulo y tope.
        for (side in listOf(-1f, 1f)) {
            val x = cx + side * 58 * u
            triangle(x, 7 * u, side > 0, Paper)
            drawRect(Paper, androidx.compose.ui.geometry.Offset(x + side * 8 * u - 1.5f * u, cy - 8 * u), androidx.compose.ui.geometry.Size(3 * u, 16 * u))
        }
        // Aleatorio: dos líneas que se cruzan; se ilumina cuando está activo.
        val color = if (shuffle) highlight else Muted.copy(alpha = 0.55f)
        val sx = cx - 104 * u
        val stroke = 2.4f * u
        drawLine(color, androidx.compose.ui.geometry.Offset(sx - 9 * u, cy - 6 * u), androidx.compose.ui.geometry.Offset(sx + 9 * u, cy + 6 * u), stroke)
        drawLine(color, androidx.compose.ui.geometry.Offset(sx - 9 * u, cy + 6 * u), androidx.compose.ui.geometry.Offset(sx + 9 * u, cy - 6 * u), stroke)
        for (dy in listOf(-6f, 6f)) drawCircle(color, 3.2f * u, androidx.compose.ui.geometry.Offset(sx + 9 * u, cy + dy * u))
    }
}
