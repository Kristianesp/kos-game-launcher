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
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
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
    TextStyle(color = color, fontSize = textSize(size, fontPick.scale, Tv.on).sp, fontWeight = weight, fontFamily = fontPick.family, fontSynthesis = fontPick.synthesis, textAlign = align)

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
        animationSpec = pace(280),
        label = "accent",
    )
    val spot = remember { Spot().also { Curtain.spot = it } }
    Box(Modifier.fillMaxSize().then(backdrop(ui.face))) {
        CompositionLocalProvider(LocalSpot provides spot, LocalLogos provides { ui.arts[artKey(CardStyle.Logo, it)] }) {
        when {
            !ui.hasAccess -> Notice(S.NEED_ACCESS.s, (if (allFilesAccess) S.NEED_ACCESS_HOW else S.NEED_ACCESS_HOW_OLD).s)
            ui.loading -> Notice(S.SEARCHING_GAMES.s, "")
            ui.systems.isEmpty() -> Notice(S.NO_GAMES.s, S.NO_GAMES_HOW.s)
            // Sin transiciones, la pantalla cambia sin más.
            Fx.motion == Amount.Off -> ScreenOf(ui, ui.screen, accent)
            else -> AnimatedContent(
                targetState = ui.screen,
                transitionSpec = {
                    val into = targetState != Screen.Systems
                    (fadeIn(pace(140)) + scaleIn(pace(170), initialScale = if (into) 0.9f else 1.1f)) togetherWith
                        (fadeOut(pace(100)) + scaleOut(pace(140), targetScale = if (into) 1.12f else 0.9f))
                },
                label = "screen",
            ) { screen -> ScreenOf(ui, screen, accent) }
        }
        if (ui.screen == Screen.Games) JumpMark(ui)
        StatusBar(Modifier.align(Alignment.TopCenter).fillMaxWidth().safe(22.dp, Margin.Bar, Dp.Infinity).padding(start = Margin.Side, end = 22.dp, top = Margin.Bar), Muted, ui.clock, ui.battery)
        if (ui.screen != Screen.Music) ui.music.now?.let { NowPlaying(it, ui.music.playing) }
        // Al abrir un juego, su cartucho o disco entra en la ranura; con escaparate, lo hace allí.
        val system = ui.current
        val chosen = system?.takeIf { ui.screen == Screen.Games }?.let { ui.games(it).getOrNull(ui.indexOf(it)) }
        // En una colección, cada juego con el soporte de su sistema.
        val home = chosen?.home ?: system?.def
        if (home != null && chosen != null && ui.covers == Covers.Media && Dual.second == null && (chosen.media != null || hasMedia(home))) {
            Insert(home, chosen, accent, spot, ui.launching, tilted = ui.view != ViewMode.Cube, under = Curtain.up)
        } else {
            // Sin cartucho que entre aquí, la pantalla se cierra en círculo igual, para que el emulador no
            // aparezca de golpe; con escaparate, cuando el cartucho de la otra pantalla ya ha caído.
            val wait = if (Dual.second != null && Dual.stageMedia && home != null && chosen != null) launchMillis(home, chosen) - motion(IRIS_MILLIS) else 0L
            Iris(ui.launching, wait.coerceAtLeast(0L))
        }
        // Sin sistemas (biblioteca vacía) también se abren los ajustes: los que no son de uno.
        if (ui.settingsOpen) Settings(ui, ui.tuned, accent)
        if (ui.settingsOpen && ui.paintOpen) PaintPanel(ui, accent)
        if (ui.cartOpen) CartPanel(ui, accent)
        if (ui.shelfOpen) ui.current?.let { ShelfPanel(ui, it, accent) }
        if (ui.screen == Screen.Games) ui.details?.let { if (it.app == null) DetailsPanel(ui, it, accent); if (ui.more != null) MorePanel(ui, it, accent) }
        if (ui.screen == Screen.Games && ui.filterRow != null) ui.current?.let { FilterPanel(ui, it, accent) }
        ui.picker?.let { PickerPanel(it, accent, ui.press) }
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
}

@Composable
private fun ScreenOf(ui: UiState, screen: Screen, accent: Color) = when (screen) {
    Screen.Systems -> SystemsScreen(ui)
    Screen.Games -> ui.current?.let { GamesScreen(ui, it, accent) } ?: Unit
    Screen.Recent -> RecentScreen(ui)
    Screen.Music -> MusicScreen(ui.music, accent, ui.legend, ui.press)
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

/** Fondo de la pantalla: degradado del color del sistema hacia el negro, con iluminación de estudio salvo con el efecto apagado. */
@Composable
internal fun backdrop(def: SystemDef?): Modifier {
    if (backdropPick == Backdrop.Custom) return paintedBackdrop()
    val fixed = backdropPick.takeIf { it != Backdrop.Console }?.let { Color(it.top) to Color(it.bottom) }
    val look = fixed ?: def?.let { BACKDROPS[it.id] }
    // En Pop, las dos puntas vivas de la paleta; sin sistema, el fondo liso del tema.
    val pop = if (skin.vivid) fixed ?: def?.let { popColors(it) } ?: (Ink to Ink) else null
    val primary = pop?.first ?: look?.first ?: def?.color?.let { Color(it) } ?: Muted
    val secondary = pop?.second ?: look?.second ?: def?.color?.let { Color(it) } ?: Muted
    val top by animateColorAsState(primary, pace(280), label = "top")
    val touch by animateColorAsState(secondary.copy(alpha = 0.45f), pace(280), label = "touch")
    val vfx = Fx.backdrop != Amount.Off
    // En un aparato justo cada degradado a pantalla completa cuesta media docena de milisegundos de gráfica, y
    // son cuatro por fotograma mientras cambia el color. Se pintan en pequeño y se estiran: son tan suaves
    // que no se nota, y pasan a ser una sola imagen.
    val small = if (Fx.backdrop == Amount.Full) null else remember { SmallBackdrop() }
    return Modifier
        .background(Ink)
        .drawBehind {
            if (small == null) { paintBackdrop(top, touch, vfx); return@drawBehind }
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
        animateColorAsState(color, pace(280), label = "corner")
    }
    val brush = remember { CornerBrush() }
    return Modifier.drawBehind { drawRect(brush.of(corners.map { it.value }, size)) }
}

@Composable
private fun Notice(title: String, body: String) {
    Column(
        Modifier.fillMaxSize().safe(40.dp, 40.dp).padding(40.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(title, style = text(26, FontWeight.Bold, align = TextAlign.Center))
        Spacer(Modifier.height(Space.S3))
        BasicText(body, style = text(TextSize.Row, color = Muted, align = TextAlign.Center))
    }
}

@Composable
private fun BoxScope.Toast(message: String) {
    BasicText(
        message,
        modifier = Modifier
            .align(Alignment.TopCenter)
            .safe(Margin.Side, 72.dp, Dp.Infinity)
            .padding(top = 72.dp, start = Margin.Side, end = Margin.Side)
            .zIndex(1f)
            .clip(RoundedCornerShape(Radius.Row))
            .background(Groove)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        style = text(TextSize.Row, align = TextAlign.Center),
    )
}

/**
 * Respiración finita de los efectos, solo con los brillos completos: late ~8 s tras cada pulsación ([Dual.wake]) y vuelve a 0.5, en reposo
 * (0 fotogramas). Se lee solo al dibujar.
 */
@Composable
private fun rememberBreath(): Animatable<Float, AnimationVector1D> {
    val phase = remember { Animatable(0.5f) }
    LaunchedEffect(Unit) {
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
 * con muelle) y, con [glowScale] > 0, aura propia del elemento. Con los brillos suaves no late: queda el
 * "pop" y el destello. Con ellos apagados, o sin [active], devuelve [Modifier] sin crear animaciones ni capas.
 */
@Composable
internal fun vfxFocus(active: Boolean, color: Color, floatDp: Float = 6f, glowScale: Float = 0f, key: Any? = null): Modifier {
    if (!active || Fx.glow == Amount.Off) return Modifier
    // Sin levitación ni aura no hay nada que respire: ni se crea la animación ni se lee cada fotograma.
    val phase = if (Fx.glow == Amount.Full && (floatDp > 0f || glowScale > 0f)) rememberBreath() else null
    val pop = remember { Animatable(1f) }
    LaunchedEffect(active, key) {
        pop.snapTo(0.9f)
        pop.animateTo(1f, spring(dampingRatio = 0.48f, stiffness = 320f))
    }
    val flare = if (glowScale > 0f) rememberFlare(key) else null
    val glow = if (flare == null) Modifier else Modifier.drawBehind {
        drawAura(color, min(size.maxDimension * glowScale, 200.dp.toPx()), phase?.value ?: 0.5f, flare.value)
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
 * puede pasar del tamaño de la carátula sin cortarse. Vale en todos los temas (OLED incluido); con los
 * brillos suaves solo destella al cambiar; sin ellos o sin [active], nada.
 */
@Composable
internal fun vfxStage(color: Color, radius: Dp, active: Boolean = true, key: Any? = null): Modifier {
    if (!active || Fx.glow == Amount.Off) return Modifier
    val flare = rememberFlare(key)
    if (Fx.glow == Amount.Some) return Modifier.drawBehind {
        // Se apaga del todo: en reposo no deja nada que mezclar con el fondo.
        val a = 0.55f * flare.value
        if (a > 0f) drawCircle(Brush.radialGradient(0f to color.copy(alpha = a), 0.5f to color.copy(alpha = a * 0.4f), 1f to Color.Transparent, center = center, radius = radius.toPx()), radius.toPx(), center)
    }
    val phase = rememberBreath()
    return Modifier.drawBehind { drawAura(color, radius.toPx(), phase.value, flare.value) }
}

/**
 * Barrido de luz diagonal que cruza el elemento una sola vez al pasar a estar elegido o cambiar [key] (750 ms, tras
 * [delayMs]) y se apaga. Solo ilumina los píxeles dibujados (SrcAtop sobre capa aparte mientras corre). Solo con
 * los brillos completos y con [active].
 */
@Composable
internal fun vfxShine(active: Boolean, key: Any? = null, delayMs: Int = 120): Modifier {
    if (!active || Fx.glow != Amount.Full) return Modifier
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
 * Fila o pestaña elegida: degradado horizontal del acento, barra indicadora a la izquierda y, con brillos,
 * un halo exterior estático (sin animación). Sin elegir solo recorta y pinta [idle]. [radius] es el de [shape].
 */
@Composable
internal fun Modifier.selectedRow(
    on: Boolean, panel: Color, accent: Color, shape: Shape,
    radius: Dp = Radius.Row, indicator: Boolean = true, idle: Color = Color.Transparent,
): Modifier {
    if (!on) return if (idle == Color.Transparent) clip(shape) else clip(shape).background(idle)
    val glow = if (Fx.glow != Amount.Off) Modifier.drawBehind {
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
 * No pulsa al componer por primera vez ni al pasar a estar elegida. Sin brillos no añade capa.
 */
@Composable
internal fun Modifier.valuePulse(selected: Boolean, value: String, origin: TransformOrigin): Modifier {
    if (Fx.glow == Amount.Off) return this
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

    /** SELECT mantenida en la música: la leyenda enseña el resto de los botones. */
    var more by mutableStateOf(false)
}

/** El marco de los cuadros: velo sobre la pantalla y, en medio, un panel teñido del acento de hasta [width]. [side] y [top]: el aire que deja alrededor. */
@Composable
internal fun ModalFrame(
    accent: Color, width: Dp, side: Dp = 18.dp, top: Dp = 18.dp, grow: Modifier = Modifier.fillMaxWidth(), tint: Float = 0.16f,
    inside: PaddingValues = PaddingValues(Space.S5), align: Alignment.Horizontal = Alignment.Start, content: @Composable ColumnScope.() -> Unit,
) {
    val panel = Panel
    val shape = RoundedCornerShape(Radius.Panel)
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)).safe(side, top), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(horizontal = side, vertical = top).widthIn(max = width).then(grow).clip(shape)
                .background(panel).background(Brush.verticalGradient(listOf(lerp(panel, accent, wash(tint, accent)), panel)))
                .border(1.dp, Paper.copy(alpha = 0.10f), shape).padding(inside),
            horizontalAlignment = align, content = content,
        )
    }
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
    val vfx = Fx.glow != Amount.Off
    // Con el mando de la tele en la mano, cualquier leyenda habla de sus teclas y calla las que no tiene.
    val told = if (Press.remote) remoteHints(hints, S.HINT_KEY_BACK.s, S.HINT_KEY_MENU.s, S.HINT_KEY_HOLD.s) else hints
    // Cada ayuda es «BOTÓN  acción»: el botón se dibuja como una tecla física con relieve y la acción al lado.
    Row(modifier.padding(bottom = Margin.Hints).fitWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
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
            ) { BasicText(shown, style = text(TextSize.Tiny, FontWeight.Bold, textColor), maxLines = 1) }
            Spacer(Modifier.width(6.dp))
            BasicText(hint.substringAfter("  ", ""), style = text(TextSize.Small, color = if (primary) Paper.copy(alpha = 0.9f) else Muted), maxLines = 1)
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
    ) { BasicText(cap, style = text(TextSize.Tiny, FontWeight.Bold, textColor), maxLines = 1) }
}

/** Lo que puede asomar del carrusel, por arriba y por abajo, la sombra de una tarjeta de sistema. */
private val CARD_BLEED = 96.dp

private const val FLOW_ANGLE = 52f
private const val FLOW_GAP = 0.45f

/**
 * Carrusel centrado en [selected]. Solo compone los elementos cercanos y los coloca con
 * transformaciones, así que desplazarse por miles de juegos cuesta lo mismo que por diez.
 */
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
    val dim = Fx.glow != Amount.Off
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
    val shape = RoundedCornerShape(Radius.Key)
    Box(Modifier.size((w * k).dp, (h * k).dp).clip(shape).background(Ink).border(1.dp, Paper.copy(alpha = 0.30f), shape)) {
        CompositionLocalProvider(LocalDensity provides Density(density.density * k, density.fontScale)) {
            Box(Modifier.fillMaxSize().then(backdrop(ui.face))) {
                SystemsScreen(ui)
                StatusBar(Modifier.align(Alignment.TopCenter).fillMaxWidth().safe(22.dp, Margin.Bar, Dp.Infinity).padding(start = Margin.Side, end = 22.dp, top = Margin.Bar), Muted, ui.clock, ui.battery)
            }
        }
    }
}

@Composable
private fun SystemsScreen(ui: UiState) {
    val system = ui.current ?: return
    // Las tarjetas llegan a los bordes de lado a lado; el margen seguro de la tele es para los textos.
    Column(Modifier.fillMaxSize().safe(Dp.Infinity, Margin.Bar, Margin.Hints), horizontalAlignment = Alignment.CenterHorizontally) {
        // Franja de la barra de estado (hora a un lado, batería al otro): en medio, la cuenta de juegos,
        // como texto discreto y espaciado, igual que la cabecera de la lista de juegos.
        val count = countOf(ui, system)
        // La cuenta puede ir en la franja de color de cada tarjeta; sin franja (cuadrícula, dibujo suelto) va abajo.
        val inCard = ui.countPlace == 2 && ui.systemsLayout == SystemsLayout.Carousel && !(ui.cards.dark && !ui.cardBack)
        val below = ui.countPlace != 0 && !inCard
        Box(Modifier.fillMaxWidth().height(44.dp), contentAlignment = Alignment.Center) {
            if (ui.countPlace == 0) BasicText(count.uppercase(), style = text(TextSize.Body, FontWeight.Bold, Muted).copy(letterSpacing = 2.4.sp), maxLines = 1)
        }
        Spacer(Modifier.height(18.dp))
        // El nombre arriba, pegado a las tarjetas. Es el logo del sistema cuando lo hay y la tarjeta
        // no lo enseña ya; si no, el texto.
        val logo = (if (system.def.own) nameArt(ui, system.def) else ui.arts[artKey(CardStyle.Logo, system.def)]).takeIf { ui.cards != CardStyle.Logo && ui.cards != CardStyle.Tile }
        // Sin recuadro, el dibujo deja aire en su hueco: el nombre baja a buscarlo.
        val loose = ui.cards.dark && !ui.cardBack
        // El carrusel encoge las tarjetas hacia su centro: el nombre se acerca lo mismo.
        val closer = if (ui.systemsLayout == SystemsLayout.Carousel) 160.dp * (1f - SYSTEM_SCALES[ui.systemsSize.coerceIn(0, 2)]) else 0.dp
        // A elegir: más arriba deja sitio a tarjetas grandes en pantallas bajas; más abajo lo pega a ellas.
        val lift = when (ui.logoHeight) { 0 -> (-30).dp; 2 -> 14.dp; else -> 0.dp }
        Box(Modifier.height(56.dp).offset(y = (if (loose) 9.dp else 3.dp) + closer + lift), contentAlignment = Alignment.Center) {
            if (logo != null) SystemLogo(logo, system.def.name, owner = system.def.id)
            // La tarjeta de logo ya dice el nombre: no se repite encima. Sin logo que enseñar, sí.
            else if (ui.cards != CardStyle.Logo || system.def.own || ui.arts[artKey(CardStyle.Logo, system.def)] == null) BasicText(system.def.name, style = text(TextSize.Title, FontWeight.Bold, align = TextAlign.Center))
        }
        val k = SYSTEM_SCALES[ui.systemsSize.coerceIn(0, 2)]
        // El logo grande sobresale de su franja: la cuadrícula empieza algo más abajo para no pisarlo.
        if (ui.systemsLayout == SystemsLayout.Grid) SystemsGrid(ui, Modifier.fillMaxWidth().weight(1f).padding(top = 30.dp, bottom = 4.dp))
        else Carousel(
            count = ui.systems.size,
            selected = ui.systemIndex,
            vertical = false,
            spacing = 250.dp * k,
            bleed = if (Fx.shadows == Amount.Off) 0.dp else CARD_BLEED,
            // El aura va detrás del centro del carrusel, antes de su recorte: nunca se corta.
            modifier = Modifier.fillMaxWidth().weight(1f).then(vfxStage(colorOf(system.def), 200.dp * k, key = ui.systemIndex)),
        ) { index ->
            // Más pequeños: la misma tarjeta a escala, sin rehacer su dibujo.
            Box(Modifier.touchSystem(ui, index).graphicsLayer { scaleX = k; scaleY = k }) {
                val def = ui.systems[index].def
                SystemCard(ui.systems[index], faceOf(ui, def, ::cardArtSide), index == ui.systemIndex, if (inCard) countOf(ui, ui.systems[index]) else null)
            }
        }
        Box(Modifier.fillMaxWidth().height(34.dp), contentAlignment = Alignment.Center) {
            if (below) BasicText(count.uppercase(), style = text(TextSize.Body, FontWeight.Bold, Muted).copy(letterSpacing = 2.4.sp), maxLines = 1)
        }
        Hints(systemsHints(system.def, Press.remote).s, Modifier.safe(Margin.Side), ui.legend, colorOf(system.def))
    }
}

/** La tarjeta del sistema [index] con el dedo o con un lector de pantalla: un toque la elige y otro entra. */
@Composable
private fun Modifier.touchSystem(ui: UiState, index: Int): Modifier = touchable(
    index == ui.systemIndex, name = { ui.systems.getOrNull(index)?.let { "${it.def.name}, ${countOf(ui, it)}" }.orEmpty() },
    pick = { if (ui.listFree) ui.systemIndex = index }, open = { if (ui.listFree) ui.press(android.view.KeyEvent.KEYCODE_BUTTON_A) },
)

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
                        .size(tile).touchSystem(ui, index),
                ) {
                    val def = ui.systems[index].def
                    SystemTile(ui.systems[index], faceOf(ui, def) { style, _ -> tile * (1f - 2f * tileInset(style)) }, ui.arts[artKey(CardStyle.Logo, def)], tile, index == ui.systemIndex)
                }
            }
        }
    }
}

/** Lo que enseña la tarjeta de un sistema. [known]: ya se sabe si tiene arte; si no, [art] aún puede llegar. */
internal data class Face(val style: CardStyle, val art: java.io.File?, val back: Boolean, val known: Boolean)

/**
 * La tarjeta de [def] según los ajustes. Al cambiar de estilo, de recuadro o de modelo sigue entera la de antes hasta que
 * la imagen nueva está descargada y leída: cambian a la vez la tarjeta y su dibujo. [side]: el hueco del dibujo en cada una.
 */
@Composable
internal fun faceOf(ui: UiState, def: SystemDef, side: (CardStyle, Boolean) -> Dp): Face {
    val style = ui.cards
    val key = artKey(style, def)
    val art = if (style == CardStyle.Text) null else ui.arts[key]
    val wanted = Face(style, art, ui.cardBack, style == CardStyle.Text || art != null || def.own || ui.fetching == 0 || key in ui.artless)
    var shown by remember(def.id) { mutableStateOf(wanted) }
    if (shown == wanted) return wanted
    if (wanted.art == null) {
        // Sin saber aún si lo hay, sigue lo de antes; sabiendo que no, su tarjeta de texto.
        if (!wanted.known) return shown
        SideEffect { shown = wanted }
        return wanted
    }
    val context = LocalContext.current
    val px = with(LocalDensity.current) { side(style, wanted.back).roundToPx() }
    LaunchedEffect(wanted, px) {
        warmArt(context, wanted.art, px, tinted = style == CardStyle.Tile)
        shown = wanted
    }
    return shown
}

/** El logo con el nombre de un sistema propio: al cambiar de idioma sigue el de antes hasta tener el nuevo, o saber que no lo hay. */
@Composable
private fun nameArt(ui: UiState, def: SystemDef): java.io.File? {
    val last = remember(def.id) { arrayOfNulls<java.io.File>(1) }
    val key = nameKey(def)
    ui.arts[key]?.let { last[0] = it; return it }
    return last[0].takeIf { ui.fetching > 0 && key !in ui.artless }
}

/** El hueco del dibujo en la tarjeta del carrusel. */
private fun cardArtSide(style: CardStyle, back: Boolean): Dp = if (style == CardStyle.Tile) 190.dp else if (style.dark && !back) 254.dp else 220.dp

/** Margen del dibujo en una baldosa de la cuadrícula, en fracción de su lado. */
private fun tileInset(style: CardStyle): Float = if (style == CardStyle.Tile) 0.16f else 0.12f

/** Sombra de un elemento según el ajuste: todas, solo la de lo elegido ([chosen]) o ninguna. */
internal fun Modifier.shade(chosen: Boolean, elevation: Dp, shape: Shape): Modifier =
    if (Fx.shadows == Amount.Full || chosen && Fx.shadows == Amount.Some) shadow(elevation, shape) else this

/**
 * La sombra de una tarjeta del carrusel, en su propio nodo y detrás de ella. Fuera de la capa de la tarjeta, que la
 * recortaba a sus límites y la dejaba con un borde recto; y solo la parte que asoma: las vecinas van atenuadas y, por
 * debajo de una tarjeta translúcida, se veía como un recuadro descuadrado.
 */
@Composable
private fun BoxScope.CardShadow(chosen: Boolean, shape: Shape) {
    if (Fx.shadows == Amount.Off || !chosen && Fx.shadows != Amount.Full) return
    Spacer(
        Modifier.matchParentSize()
            .drawWithCache {
                val card = androidx.compose.ui.graphics.Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
                onDrawWithContent { clipPath(card, androidx.compose.ui.graphics.ClipOp.Difference) { this@onDrawWithContent.drawContent() } }
            }
            .graphicsLayer {
                shadowElevation = 24.dp.toPx()
                this.shape = shape
                // La de las vecinas, atenuada como ellas: el carrusel no llega a las sombras.
                alpha = if (chosen || Fx.glow == Amount.Off) 1f else 0.55f
            }
            // Un nodo que no pinta nada no echa sombra; este punto queda tapado por el recorte.
            .drawBehind { drawRect(Color.Black, center, Size(1f, 1f)) },
    )
}

/**
 * La tarjeta en su propia capa, de su mismo tamaño: el carrusel atenúa las vecinas trazo a trazo y, sin ella, se
 * transparentaría una parte sobre otra. Con los brillos suaves solo la elegida: siete capas pesaban al mover el carrusel.
 */
private fun Modifier.grouped(chosen: Boolean): Modifier =
    if (Fx.glow == Amount.Full || chosen && Fx.glow == Amount.Some) graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen } else this

/** Una baldosa: panel claro redondeado con el dibujo del sistema; la elegida crece un poco y se enmarca en su color. */
@Composable
private fun SystemTile(system: GameSystem, shown: Face, logo: java.io.File?, size: Dp, chosen: Boolean) {
    val style = shown.style
    val art = shown.art
    val color = systemColor(system.def)
    // Baldosa de color: más redonda, como los iconos de los ajustes.
    val tiled = style == CardStyle.Tile
    val shape = RoundedCornerShape(size * if (tiled) 0.24f else 0.16f)
    // Sin brillos crece de golpe, sin rebote, y las demás no llevan capa.
    val full = if (chosen) 1.08f else 1f
    val grow = if (Fx.glow == Amount.Off) null else animateFloatAsState(full, spring(dampingRatio = 0.6f, stiffness = 600f), label = "tile")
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
            .then(if (grow == null && !chosen) Modifier else Modifier.graphicsLayer { val s = grow?.value ?: full; scaleX = s; scaleY = s })
            .shade(chosen, if (chosen) 18.dp else 6.dp, shape)
            .clip(shape)
            .background(face)
            .border(if (chosen) 4.dp else 1.dp, rim, shape)
            // El barrido de luz, sobre la baldosa ya medida: no la agranda.
            .then(shine),
        contentAlignment = Alignment.Center,
    ) {
        if (tiled) { if (picture != null || shown.known) TileMark(system.def, picture, inkOn(popColors(system.def).first), size, Modifier.padding(size * tileInset(style)).fillMaxSize()) }
        else if (picture != null) SystemArt(picture, system.def, pictureStyle, Modifier.padding(size * tileInset(style)).fillMaxSize())
        else if (shown.known) BasicText(
            system.def.short,
            style = text(TextSize.Tiny, FontWeight.Black, Color.White, TextAlign.Center)
                .copy(fontSize = (size.value * (if (system.def.short.length > 3) 0.22f else 0.30f) * fontPick.scale).sp),
            maxLines = 1,
        )
    }
}

@Composable
private fun SystemCard(system: GameSystem, face: Face, chosen: Boolean = false, count: String? = null) {
    val style = face.style
    val art = face.art
    val color = systemColor(system.def)
    val shape = RoundedCornerShape(28.dp)
    val lit = chosen && Fx.glow != Amount.Off
    val rim = Brush.verticalGradient(listOf(Color.White.copy(alpha = if (lit) 0.45f else 0.24f), color.copy(alpha = if (lit) 0.65f else 0.38f)))
    // El aura es la del carrusel (vfxStage); cada tarjeta solo levita, hace "pop" y recibe un barrido de luz.
    val focus = vfxFocus(chosen, color, floatDp = 6f, glowScale = 0f)
    val shine = vfxShine(chosen)
    // Mandos y consolas pueden ir sueltos, sin recuadro: el dibujo solo, algo mayor, en el mismo hueco.
    // El nombre ya lo dice el título de debajo. Los logos necesitan su fondo claro y lo conservan.
    if (style == CardStyle.Tile) {
        // Baldosa de color: un cuadrado redondeado de su color con el logo en blanco; la cuenta, si va dentro, debajo.
        val ink = inkOn(popColors(system.def).first)
        val square = RoundedCornerShape(64.dp)
        Box(Modifier.size(270.dp).then(focus)) {
            if (chosen) CardShadow(true, square)
            Box(
                Modifier
                    .fillMaxSize()
                    .grouped(chosen)
                    .then(shine)
                    .clip(square)
                    .background(tileFace(system.def))
                    .border(if (chosen) 3.dp else 1.dp, Color.White.copy(alpha = if (chosen) 0.7f else 0.2f), square),
            ) {
                if (art != null || face.known) TileMark(system.def, art, ink, 270.dp, Modifier.align(Alignment.Center).padding(horizontal = 40.dp).padding(bottom = if (count != null) 24.dp else 0.dp).fillMaxSize())
                if (count != null) BasicText(
                    count.uppercase(),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 22.dp),
                    style = text(TextSize.Small, FontWeight.Bold, ink.copy(alpha = 0.85f)).copy(letterSpacing = 1.6.sp),
                    maxLines = 1,
                )
            }
        }
        return
    }
    // Mientras se busca su arte, la tarjeta sin dibujo: la de texto solo si se sabe que no lo hay.
    val drawn = art != null || !face.known
    if (drawn && style.dark && !face.back) {
        Box(Modifier.size(width = 270.dp, height = 320.dp).then(focus).grouped(chosen).then(shine), contentAlignment = Alignment.Center) {
            if (art != null) SystemArt(art, system.def, style, Modifier.size(cardArtSide(style, false)))
        }
        return
    }
    if (drawn) {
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
        Box(Modifier.size(width = 270.dp, height = 320.dp).then(focus)) {
            CardShadow(chosen, shape)
            Box(
                Modifier
                    .fillMaxSize()
                    .grouped(chosen)
                    .then(shine)
                    .clip(shape)
                    .background(cardBrush)
                    .border(1.dp, rim, shape),
            ) {
                if (art != null) SystemArt(art, system.def, style, Modifier.align(Alignment.Center).padding(horizontal = 24.dp).padding(bottom = 32.dp).size(cardArtSide(style, true)))
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(42.dp).background(barBrush)) {
                    Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.28f)))
                    // Con la cuenta dentro: el nombre cede sitio y la cuenta nunca se corta.
                    Row(Modifier.align(Alignment.Center).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        BasicText(
                            system.def.name.uppercase(),
                            modifier = Modifier.weight(1f, fill = false),
                            style = text(TextSize.Small, FontWeight.Bold, Color.White).copy(letterSpacing = 1.6.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (count != null) BasicText(
                            " · " + count.uppercase(),
                            style = text(TextSize.Small, FontWeight.Bold, Color.White.copy(alpha = 0.82f)).copy(letterSpacing = 1.2.sp),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        return
    }
    Box(Modifier.size(width = 270.dp, height = 320.dp).then(focus)) {
        CardShadow(chosen, shape)
        Box(
            Modifier
                .fillMaxSize()
                .grouped(chosen)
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
                style = text(TextSize.Small, FontWeight.Bold, Color.White.copy(alpha = 0.85f)).copy(letterSpacing = 1.6.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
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
            style = text(TextSize.Tiny, FontWeight.Black, ink, TextAlign.Center).copy(fontSize = (side.value * (if (def.short.length > 3) 0.22f else 0.30f) * fontPick.scale).sp),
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

/** El dibujo de un sistema ya leído y sin márgenes: sus píxeles y su proporción, que cambian siempre a la vez. */
internal class Drawing(val image: ImageBitmap) { val aspect = image.width.toFloat() / image.height }

/** Proporción de cada dibujo ya leído, por ruta: al volver a él, su hueco mide lo suyo aunque los píxeles ya no estén. */
private val ASPECTS = java.util.concurrent.ConcurrentHashMap<String, Float>()

/** Los dibujos se leen a un lado múltiplo de este, hasta [ART_MAX]: los huecos parecidos comparten el mismo sin gastar memoria de más. */
private const val ART_STEP = 64
private const val ART_MAX = 1024

/** Cómo se lee un dibujo. [tall]: alto máximo respecto al ancho; [tinted]: se va a teñir, y se mide si queda en una mancha. */
private class ArtSpec(val art: java.io.File, px: Int, val tall: Float, val tinted: Boolean) {
    val side = ((px + ART_STEP - 1) / ART_STEP * ART_STEP).coerceIn(ART_STEP, ART_MAX)
    val key = "art:${art.path}:${art.lastModified()}:$side:$tall:$tinted"
}

/** El dibujo, si ya está en memoria: sale en el primer fotograma. */
private fun artInMemory(context: Context, spec: ArtSpec): Drawing? =
    imageLoader(context).memoryCache?.get(MemoryCache.Key(spec.key))?.bitmap?.let { Drawing(it.asImageBitmap()) }

private suspend fun readArt(context: Context, spec: ArtSpec): Drawing? {
    val request = coil.request.ImageRequest.Builder(context).data(spec.art).memoryCacheKey(spec.key)
        .size(spec.side, (spec.side * spec.tall).roundToInt()).precision(coil.size.Precision.INEXACT)
        .transformations(listOfNotNull(Trim, if (spec.tinted) Coverage(spec.art.path) else null, if (LowMemory) Gpu else null)).allowHardware(false).build()
    val bitmap = (imageLoader(context).execute(request).drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap ?: return null
    return Drawing(bitmap.asImageBitmap()).also { ASPECTS[spec.art.path] = it.aspect }
}

/** Deja [art] leído para un hueco de [px] de lado ([SystemArt]). */
internal suspend fun warmArt(context: Context, art: java.io.File, px: Int, tinted: Boolean = false) {
    val spec = ArtSpec(art, px, 1f, tinted)
    if (artInMemory(context, spec) == null) readArt(context, spec)
}

/** Lo leído de un dibujo: null mientras tanto, o si [failed]. */
private class Read(val drawing: Drawing?, val failed: Boolean)

@Composable
private fun rememberArt(art: java.io.File, px: Int, tall: Float = 1f, tinted: Boolean = false): Read {
    val context = LocalContext.current
    val spec = remember(art, px, tall, tinted) { ArtSpec(art, px, tall, tinted) }
    var read by remember(spec) { mutableStateOf(Read(artInMemory(context, spec), false)) }
    if (read.drawing == null && !read.failed) LaunchedEffect(spec) { read = readArt(context, spec).let { Read(it, it == null) } }
    return read
}

/**
 * El logo del sistema, suelto sobre el fondo. Están dibujados para fondo claro, con letras oscuras: en los
 * temas oscuros llevan un filo blanco alrededor, la misma silueta pintada en blanco un poco hacia cada lado.
 * Si cambia el logo del mismo sistema ([owner]), sigue el de antes, con su tamaño, hasta que el nuevo está leído.
 */
@Composable
internal fun SystemLogo(art: java.io.File, name: String, scale: Float = 1f, owner: String = name) {
    val last = remember(owner) { arrayOfNulls<Drawing>(1) }
    val read = rememberArt(art, with(LocalDensity.current) { (330f * scale).dp.roundToPx() }, tall = 1f / 3f)
    if (read.drawing != null || read.failed) last[0] = read.drawing
    val drawing = last[0]
    // Todos ocupan parecido: los alargados mandan por ancho y los de dos líneas (NES, SNES) crecen en alto.
    val aspect = drawing?.aspect ?: ASPECTS[art.path] ?: 6.6f
    var w = min(330f, 128f * kotlin.math.sqrt(aspect))
    var h = w / aspect
    if (h > 80f) {
        h = 80f
        w = h * aspect
    }
    // Sin sombras, el filo se pinta con la mitad de vueltas.
    val turns = if (Fx.shadows == Amount.Off) 4 else 8
    // Todos centrados a la misma altura: los altos crecen por igual hacia arriba y hacia abajo.
    Box(Modifier.wrapContentHeight(Alignment.CenterVertically, unbounded = true).size((w * scale).dp, (h * scale).dp), contentAlignment = Alignment.Center) {
        if (drawing == null) return@Box
        if (!skin.light) androidx.compose.foundation.Image(
            drawing.image, contentDescription = null, contentScale = ContentScale.Fit,
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(Color.White),
            modifier = Modifier.fillMaxSize().drawWithContent {
                val rim = 1.5.dp.toPx()
                for (turn in 0 until turns) {
                    val at = turn * 2 * Math.PI / turns
                    translate((kotlin.math.cos(at) * rim).toFloat(), (kotlin.math.sin(at) * rim).toFloat()) { this@drawWithContent.drawContent() }
                }
            },
        )
        androidx.compose.foundation.Image(drawing.image, contentDescription = name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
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
 * Con poca memoria ([LowMemory]), el dibujo ya recortado y medido pasa a la memoria de la GPU: en píxeles estaba dos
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
 * Al cambiar la imagen del mismo sistema (otro modelo, otro estilo) sigue la de antes, con su tamaño, hasta que la
 * nueva está leída; al pasar a otro sistema, no.
 */
@Composable
internal fun SystemArt(art: java.io.File, def: SystemDef, style: CardStyle, modifier: Modifier, tint: Color? = null, solid: ((Boolean) -> Unit)? = null) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val side = min(maxWidth.value, maxHeight.value)
        // Teñido de un color, además se mide si queda en una mancha; [solid] lo cuenta al cargar.
        val read = rememberArt(art, minOf(constraints.maxWidth, constraints.maxHeight), tinted = tint != null)
        if (solid != null) LaunchedEffect(read) { if (read.drawing != null) solid(SOLID[art.path] == true) else if (read.failed) solid(true) }
        val last = remember(def.id) { arrayOfNulls<Pair<Drawing, CardStyle>>(1) }
        if (read.drawing != null || read.failed) last[0] = read.drawing?.let { it to style }
        val (drawing, worn) = last[0] ?: return@BoxWithConstraints
        val aspect = drawing.aspect
        var w = min(side, ART_WEIGHT * side * kotlin.math.sqrt(aspect))
        var h = w / aspect
        if (h > side) {
            h = side
            w = h * aspect
        }
        val turn = turned(def, worn)
        if (worn.dark && Fx.shadows != Amount.Off) {
            // Sombra de contacto bajo el dibujo real, no bajo el hueco: el mando o la consola quedan posados.
            // Elipse suave: un círculo con degradado estirado a lo ancho, sin bordes duros.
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
        androidx.compose.foundation.Image(
            drawing.image,
            contentDescription = def.name,
            contentScale = ContentScale.Fit,
            colorFilter = tint?.let { androidx.compose.ui.graphics.ColorFilter.tint(it) },
            modifier = Modifier.size(w.dp, h.dp).graphicsLayer { rotationZ = if (turn) -90f else 0f },
        )
    }
}

/**
 * La última imagen enseñada de cada juego, por su ruta. Al cambiarle la carátula, la etiqueta, la «Imagen» o la vista,
 * ocupa el sitio de la nueva mientras se lee, en vez de un hueco. No la retiene: solo vale si sigue en memoria.
 */
private val SEEN = object : LinkedHashMap<String, java.lang.ref.WeakReference<android.graphics.drawable.Drawable>>(16, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, java.lang.ref.WeakReference<android.graphics.drawable.Drawable>>?) = size > 32
}

/** Petición de una imagen de [game] que no deja hueco al cambiar; [keepSeen] apunta la que ha cargado. En el hilo de la interfaz. */
@Composable
internal fun gameImage(file: java.io.File, game: Game): coil.request.ImageRequest {
    val context = LocalContext.current
    return remember(file, game.file) { coil.request.ImageRequest.Builder(context).data(file).placeholder(SEEN[game.file.path]?.get()).build() }
}

internal fun keepSeen(game: Game, state: coil.compose.AsyncImagePainter.State.Success) {
    SEEN[game.file.path] = java.lang.ref.WeakReference(state.result.drawable)
}

/** Imágenes que no se han podido leer (un archivo roto o que ya no está), por ruta: su juego enseña la tarjeta de los que no tienen carátula. */
private val FAILED = mutableStateMapOf<String, Boolean>()

internal fun imageMissing(file: java.io.File) = file.path in FAILED

internal fun imageFailed(file: java.io.File) { FAILED[file.path] = true }

/** Se vuelven a intentar: al leer otra vez la biblioteca o al soltar la memoria, que también puede ser la causa. */
internal fun forgetFailed() = FAILED.clear()

/** El logo de un sistema, si ya está descargado, para las tarjetas de los juegos sin carátula. */
internal val LocalLogos = staticCompositionLocalOf<(SystemDef) -> java.io.File?> { { null } }

/** Lo que se ve de un juego sin carátula: el color de su sistema, su logo (o el nombre corto) y el título. [side]: el alto de la tarjeta. */
@Composable
internal fun MissingFace(def: SystemDef?, game: Game, accent: Color, side: Dp, modifier: Modifier) {
    val color = def?.let { systemColor(it) } ?: accent
    val top = lerp(color, Color.Black, 0.25f)
    Column(
        modifier.background(Brush.verticalGradient(listOf(top, lerp(color, Color.Black, 0.7f)))).padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (def != null) TileMark(def, LocalLogos.current(def), inkOn(top), side * 0.5f, Modifier.fillMaxWidth().height(side * 0.24f))
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            BasicText(game.title, style = text(TextSize.Head, FontWeight.Bold, Color.White, TextAlign.Center), maxLines = 5, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Deja [file] leída para un hueco de [px], para que al ponerla salga ya en el primer fotograma. */
private suspend fun warmImage(context: Context, file: java.io.File, px: Int) {
    imageLoader(context).execute(coil.request.ImageRequest.Builder(context).data(file).size(px).precision(coil.size.Precision.INEXACT).build())
}

/** La foto del soporte de un juego. Si le llega o se le cambia mientras se ve ([owner]), sigue lo de antes hasta que está leída. */
@Composable
internal fun steadyPhoto(photo: java.io.File?, owner: java.io.File, px: Int): java.io.File? {
    var shown by remember(owner) { mutableStateOf(photo) }
    if (photo == shown) return photo
    if (photo == null) {
        SideEffect { shown = null }
        return null
    }
    val context = LocalContext.current
    LaunchedEffect(photo, px) { warmImage(context, photo, px); shown = photo }
    return shown
}

/** [game], pero si le llega otra carátula o foto mientras se ve (del scraper), sigue el de antes hasta que está leída. */
@Composable
private fun steadyGame(game: Game, size: Dp): Game {
    var shown by remember(game.file) { mutableStateOf(game) }
    val old = shown
    if (old == game) return game
    val new = listOfNotNull(game.cover.takeIf { it != old.cover }, game.media.takeIf { it != old.media })
    if (new.isEmpty()) {
        SideEffect { shown = game }
        return game
    }
    val context = LocalContext.current
    val px = with(LocalDensity.current) { size.roundToPx() }
    LaunchedEffect(game, px) {
        for (file in new) warmImage(context, file, px)
        shown = game
    }
    // Lo demás (el vídeo, el título) no tiene que esperar.
    return game.copy(cover = old.cover, media = old.media)
}

private var loader: ImageLoader? = null

/**
 * Si con el aviso de memoria [level] de Android se sueltan las imágenes: siempre que falte memoria y, con K'Os ya tapado, si
 * hay un juego en marcha ([inGame]) o el aparato va justo ([low]).
 */
internal fun dropsImages(level: Int, inGame: Boolean, low: Boolean): Boolean =
    level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW && (low || inGame || level < android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)

/** Suelta las imágenes guardadas en memoria; al volver a hacer falta se leen otra vez del disco. Las que siguen en pantalla no se borran: las conserva quien las pinta. */
internal fun trimImages() {
    forgetFailed()
    loader?.memoryCache?.clear()
    SEEN.clear()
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

/** Aviso con una pregunta de sí o no, sobre todo lo demás. */
@Composable
private fun AskPanel(title: String, body: String, hints: String, accent: Color) {
    ModalFrame(accent, 520.dp, Space.S6, Space.S6, grow = Modifier, tint = 0f, inside = PaddingValues(horizontal = 28.dp, vertical = Space.S6), align = Alignment.CenterHorizontally) {
        BasicText(title.uppercase(), style = text(TextSize.Body, FontWeight.Bold, Muted).copy(letterSpacing = 3.sp))
        Spacer(Modifier.height(14.dp))
        BasicText(body, style = text(TextSize.Head, align = TextAlign.Center))
        Spacer(Modifier.height(Space.S5))
        Hints(hints, Modifier.padding(bottom = 0.dp), accent = accent)
    }
}

/**
 * Cuadro del cartucho de un juego (Y mantenida en la lista): su color, acabado y etiqueta, con el
 * cartucho al lado para ver cada cambio al momento.
 */
@Composable
private fun CartPanel(ui: UiState, accent: Color) {
    val (system, game) = ui.cartGame() ?: return
    val custom = Customs[customKey(system.def, game)]
    val rows = listOf(
        Triple(S.SHELL_COLOR, custom?.color?.label ?: S.AUTOMATIC.s, S.HELP_SHELL_COLOR),
        Triple(S.SHELL_FINISH, custom?.finish?.label ?: S.AUTOMATIC.s, S.HELP_SHELL_FINISH),
        Triple(S.SHELL_LABEL, labelName(custom?.label), S.HELP_SHELL_LABEL),
        Triple(S.SHELL_PICK, S.SHELL_PICK_GO.s, S.HELP_SHELL_PICK),
        Triple(S.SHELL_RESET, if (ui.settingsArmed == 20) S.CONFIRM_AGAIN.s else S.SHELL_RESET_GO.s, S.HELP_SHELL_RESET),
    )
    val at = CART_ROWS.indexOf(ui.cartRow).coerceAtLeast(0)
    val panel = Panel
    ModalFrame(accent, 760.dp) {
        BasicText(
            "${S.TAB_CART.s.uppercase()}  ·  ${game.title.uppercase()}",
            style = text(TextSize.Body, FontWeight.Bold, Muted).copy(letterSpacing = 4.sp), maxLines = 1, overflow = TextOverflow.Ellipsis,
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
                            .touchable(selected, name = { "${name.s}, $value" }, pick = { if (ui.picker == null) { ui.cartRow = CART_ROWS[index]; ui.settingsArmed = -1 } }) { if (ui.picker == null) ui.press(android.view.KeyEvent.KEYCODE_BUTTON_A) }
                            .selectedRow(selected, panel, accent, RoundedCornerShape(Radius.Row))
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        BasicText(name.s, style = text(TextSize.Small, FontWeight.Bold, if (selected) Paper else Muted), maxLines = 1)
                        BasicText(
                            if (selected && CART_ROWS[index] in CART_VALUES) "‹  $value  ›" else value,
                            modifier = Modifier.valuePulse(selected, value, TransformOrigin(0f, 0.5f)),
                            style = text(TextSize.Row, FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(Space.S2))
        BasicText(rows[at].third.s, modifier = Modifier.fillMaxWidth().height(38.dp), style = text(TextSize.Body, color = Muted), maxLines = 2, overflow = TextOverflow.Ellipsis)
        // Lo que solo hace algo no dice las flechas.
        Hints(S.HINTS_SETTINGS.s.split("     ").let { base -> if (ui.cartRow in CART_VALUES) base else listOf(base[0], S.HINT_ACCEPT.s, base[2]) }.joinToString("     "), accent = accent)
    }
}

@Composable
private fun GamesScreen(ui: UiState, system: GameSystem, accent: Color) {
    val games = ui.games(system)
    val index = ui.indexOf(system)
    val filtered = ui.filterOf(system)?.label(S.FILTER_UNPLAYED.s)
    val sortLabel = ui.sort.label.uppercase()
    val game = games.getOrNull(index)
    if (game == null) {
        // Solo un filtro puede dejar la lista sin juegos: Atrás lo quita.
        Column(Modifier.fillMaxSize().safe(Dp.Infinity, Margin.Bar, Margin.Hints), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(Margin.Header))
            GamesHeader(system.def.name.uppercase(), "0", sortLabel, accent)
            if (filtered != null) FilterBadge(filtered, accent, Modifier.padding(top = 6.dp))
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { BasicText(S.FILTER_EMPTY.s, style = text(20, FontWeight.Bold, align = TextAlign.Center)) }
            Hints("B  " + S.FILTER_CLEAR.s, Modifier.safe(Margin.Side), ui.legend, accent)
        }
        return
    }
    val title = favTitle(game.title, ui.isFavorite(system, game))
    val hints = when {
        // El mando de la tele no tiene X: la ficha (o «Más», en una app) se abre con la flecha que la lista no usa.
        Press.remote -> (if (game.app != null) S.HINTS_APPS_TV else S.HINTS_GAMES_TV).s.let { if (ui.view == ViewMode.Column) it.replace("↓", "→") else it }
        game.app != null -> S.HINTS_APPS.s
        else -> S.HINTS_GAMES.s
    }.let { all ->
        // Con dos pantallas, «Jugar» dice en cuál se abrirá: ▲ principal, ▼ la otra.
        if (!Dual.available) all
        else all.substringBefore("     ") + (if (Dual.screenOf(system.def, other = false) == 0) " ▲" else " ▼") + "     " + all.substringAfter("     ")
    }
    // En una colección, cada juego con el soporte y la caja de su propio sistema.
    fun mediaOf(g: Game) = (g.home ?: system.def).takeIf { ui.covers == Covers.Media }
    val media = mediaOf(game)
    // Con escaparate en la otra pantalla, el vídeo sale allí; con una sola, aquí, en la carátula elegida.
    val clip = clipOf(ui, game, Dual.second == null && !ui.launching)
    // Al abrir, la carátula crece; el cartucho o el disco tienen su propia animación.
    val zoom by animateFloatAsState(if (ui.launching && media == null) 1.35f else 1f, pace(160), label = "launch")
    // Con escaparate en la otra pantalla, la animación de abrir es allí y aquí el cartucho se queda.
    val going = ui.launching && Dual.second == null
    // La lista tiene un tamaño en la pantalla principal y otro en la segunda.
    val k = Dual.listScale

    if (ui.view == ViewMode.Column) {
        Column(Modifier.fillMaxSize().safe(Dp.Infinity, Margin.Bar, Margin.Hints)) {
            Spacer(Modifier.height(Margin.Header))
            GamesHeader(system.def.name.uppercase(), "${index + 1} / ${games.size}", sortLabel, accent, Modifier.fillMaxWidth())
            if (filtered != null) FilterBadge(filtered, accent, Modifier.fillMaxWidth().padding(top = 6.dp))
            Row(Modifier.fillMaxWidth().weight(1f).safe(Margin.Side), verticalAlignment = Alignment.CenterVertically) {
                // El aura va detrás del centro del carrusel (no se recorta); cada carátula solo levita.
                Carousel(games.size, index, vertical = true, spacing = 185.dp * k, modifier = Modifier.width(270.dp * k).fillMaxHeight().then(vfxStage(accent, 190.dp * k, !ui.launching, key = index)), zoom = zoom) {
                    // Con soporte (cartucho o disco) solo el barrido: su animación propia manda y Insert lee su posición.
                    val lift = if (ui.covers == Covers.Media) Modifier else vfxFocus(it == index, accent, floatDp = 6f, key = index)
                    Box(Modifier.touchGame(ui, system, games, it, index).then(lift).then(vfxShine(it == index, index)), contentAlignment = Alignment.Center) {
                        Cover(games[it], accent, 200.dp * k, media = mediaOf(games[it]), launch = going && it == index, video = clip.takeIf { _ -> it == index }, chosen = it == index, tilt = it == index, box = games[it].home ?: system.def, look = ui.covers)
                    }
                }
                BasicText(title, modifier = Modifier.padding(end = Margin.Side), style = text(TextSize.Title, FontWeight.Bold), maxLines = 5, overflow = TextOverflow.Ellipsis)
            }
            Hints(hints, Modifier.fillMaxWidth().safe(Margin.Side), ui.legend, accent = accent)
        }
    } else {
        val cube = ui.view == ViewMode.Cube
        val flow = !cube && ui.covers == Covers.Flow
        Column(Modifier.fillMaxSize().safe(Dp.Infinity, Margin.Bar, Margin.Hints), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(Margin.Header))
            GamesHeader(system.def.name.uppercase(), "${index + 1} / ${games.size}", sortLabel, accent)
            if (filtered != null) FilterBadge(filtered, accent, Modifier.padding(top = 6.dp))
            Carousel(
                games.size, index, vertical = false,
                spacing = if (cube) 320.dp * k else if (flow) 150.dp * k * cartonSpread(system.def) else 240.dp * k,
                // El aura va detrás del centro del carrusel, antes de su recorte: asoma alrededor de la carátula elegida.
                modifier = Modifier.fillMaxWidth().weight(1f).then(vfxStage(accent, 260.dp * k, !ui.launching, key = index)).graphicsLayer { scaleX = if (cube) zoom else 1f; scaleY = scaleX },
                cube = cube, flow = flow, zoom = zoom, selfTurn = flow && hasCarton(system.def),
            ) {
                val chosen = it == index
                val home = games[it].home ?: system.def
                // Solo levita el elegido; en el suelo del flow (reflejo), quieto.
                val lift = if (flow) 0f else 6f
                // Con soporte (cartucho o disco) o en cubo solo el barrido, sin pop: su animación propia/la bisagra manda y Insert lee su posición.
                val pop = if (cube || ui.covers == Covers.Media) Modifier else vfxFocus(chosen, accent, floatDp = lift, key = index)
                Box(Modifier.touchGame(ui, system, games, it, index).then(pop).then(vfxShine(chosen, index)), contentAlignment = Alignment.Center) {
                    if (cube) CubeFace(games[it], accent, k, mediaOf(games[it]), going && chosen, clip.takeIf { chosen }, chosen, ui.covers, home)
                    else if (flow) Cover(games[it], accent, 250.dp * k, reflect = true, tilt = chosen, box = home)
                    else Cover(games[it], accent, 300.dp * k, media = mediaOf(games[it]), launch = going && chosen, video = clip.takeIf { chosen }, chosen = chosen, tilt = chosen, box = home, look = ui.covers)
                }
            }
            BasicText(
                title,
                modifier = Modifier.safe(32.dp).padding(horizontal = 32.dp).height(64.dp),
                style = text(22, FontWeight.Bold, align = TextAlign.Center),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(Space.S5))
            Hints(hints, Modifier.safe(Margin.Side), ui.legend, accent)
        }
    }
}

/** El juego [index] de la lista con el dedo o con un lector de pantalla: un toque lo elige y otro lo abre. */
@Composable
private fun Modifier.touchGame(ui: UiState, system: GameSystem, games: List<Game>, index: Int, chosen: Int): Modifier = touchable(
    index == chosen, name = { games.getOrNull(index)?.let { if (ui.isFavorite(system, it)) "${it.title}, ${S.MORE_FAVORITE.s}" else it.title }.orEmpty() },
    pick = { if (ui.listFree) ui.gameIndex[system.def.id] = index }, open = { if (ui.listFree) ui.press(android.view.KeyEvent.KEYCODE_BUTTON_A) },
)

/** Cabecera de la lista de juegos: sistema, posición en cápsula y orden. */
@Composable
internal fun GamesHeader(name: String, position: String, sort: String, accent: Color, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        BasicText(name, style = text(TextSize.Body, FontWeight.Bold, Muted).copy(letterSpacing = 3.sp), maxLines = 1)
        Spacer(Modifier.width(Space.S3))
        BasicText(
            position,
            modifier = Modifier.clip(RoundedCornerShape(50)).background(accent.copy(alpha = 0.25f)).padding(horizontal = 10.dp, vertical = 2.dp),
            style = text(TextSize.Body, FontWeight.Bold, Paper),
            maxLines = 1,
        )
        if (sort.isNotBlank()) {
            Spacer(Modifier.width(Space.S3))
            BasicText(sort, style = text(TextSize.Body, color = Muted).copy(letterSpacing = 3.sp), maxLines = 1)
        }
    }
}

/**
 * Cuadro de una colección o sistema propio (Y): nombre, sus juegos o apps, color, borrar y los ajustes de K'Os.
 * Borrar pide pulsar A dos veces y solo quita la colección: los juegos y las apps se quedan.
 */
@Composable
private fun ShelfPanel(ui: UiState, system: GameSystem, accent: Color) {
    val shelf = Shelves.of(system.def.id)
    val apps = shelf?.apps == true
    val panel = Panel
    ModalFrame(accent, 560.dp) {
        BasicText(system.def.name.uppercase(), style = text(TextSize.Body, FontWeight.Bold, Muted).copy(letterSpacing = 4.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(Space.S3))
        for (row in shelfRows(system.def.id)) {
            val selected = row == ui.shelfRow
            val (name, value) = when (row) {
                0 -> S.SHELF_NAME.s to (shelf?.name ?: "")
                1 -> (if (apps) S.SHELF_APPS.s else S.SHELF_GAMES.s) to "${system.games.size}  ·  ${S.SHELF_EDIT_GO.s}"
                2 -> S.SHELF_COLOR.s to ""
                GENERAL_ROW -> S.KOS_SETTINGS.s to S.KOS_SETTINGS_GO.s
                else -> S.SHELF_DELETE.s to if (ui.shelfArmed) S.SHELF_DELETE_SURE.s else S.SHELF_DELETE_SAFE.s
            }
            Row(
                Modifier.fillMaxWidth()
                    .touchable(selected, name = { "$name, $value" }, pick = { if (ui.picker == null) { ui.shelfRow = row; ui.shelfArmed = false } }) { if (ui.picker == null) ui.press(android.view.KeyEvent.KEYCODE_BUTTON_A) }
                    .selectedRow(selected, panel, accent, RoundedCornerShape(Radius.Row))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(name, style = text(TextSize.Head, FontWeight.Bold), maxLines = 1)
                Spacer(Modifier.width(Space.S4).weight(1f))
                if (row == 2) {
                    if (selected) BasicText("‹  ", style = text(TextSize.Row, color = Paper))
                    Box(Modifier.size(22.dp).clip(RoundedCornerShape(Radius.Row)).background(Color(system.def.color)))
                    if (selected) BasicText("  ›", style = text(TextSize.Row, color = Paper))
                } else BasicText(
                    value, style = text(TextSize.Row, color = if (selected) Paper else Muted, align = TextAlign.End),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        // Favoritos no tiene color que cambiar.
        Hints(S.HINTS_SHELF_PANEL.s.split("     ").filter { shelf != null || !it.startsWith("←") }.joinToString("     "), Modifier.fillMaxWidth(), accent = accent)
    }
}

/**
 * Ficha del juego (X): su imagen, el título, los datos de ES-DE que tenga y la descripción, que baja y sube
 * con la cruceta. Sin datos, un aviso de cómo conseguirlos en vez de una ficha vacía.
 */
@Composable
private fun DetailsPanel(ui: UiState, game: Game, accent: Color) {
    val info = ui.detailsInfo
    // Sin vídeo ni carátula, X no tiene nada que enseñar a pantalla completa: no se ofrece.
    val hints = S.HINTS_DETAILS.s.let { all -> if (game.video != null || game.cover != null) all else all.split("     ").filterNot { it.startsWith("X ") }.joinToString("     ") }
    val facts = listOfNotNull(
        info?.year?.let { S.INFO_YEAR.s to it },
        info?.genre?.let { S.INFO_GENRE.s to it },
        info?.developer?.let { S.INFO_DEVELOPER.s to it },
        info?.publisher?.let { S.INFO_PUBLISHER.s to it },
        info?.players?.let { S.INFO_PLAYERS.s to it },
        info?.stars?.let { S.INFO_RATING.s to starText(it) },
        ui.current?.let { ui.times[ui.key(it, game)] }?.let { playText(it) }?.let { S.INFO_PLAYED.s to it },
    )
    ModalFrame(accent, 760.dp, top = 34.dp, grow = Modifier.fillMaxSize()) {
        Row(Modifier.weight(1f).fillMaxWidth()) {
            Box(Modifier.width(180.dp), contentAlignment = Alignment.TopCenter) { Cover(game, accent, 180.dp, owner = ui.detailsDef) }
            Spacer(Modifier.width(Space.S5))
            Column(Modifier.weight(1f).fillMaxHeight()) {
                BasicText((ui.detailsDef?.name ?: "").uppercase(), style = text(TextSize.Small, FontWeight.Bold, Muted).copy(letterSpacing = 3.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(Space.S1))
                BasicText(game.title, style = text(21, FontWeight.Bold), maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(10.dp))
                for ((name, value) in facts) Row(Modifier.padding(vertical = 1.dp)) {
                    BasicText(name, modifier = Modifier.width(112.dp), style = text(TextSize.Body, color = Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BasicText(value, style = text(TextSize.Body, FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (facts.isNotEmpty()) Spacer(Modifier.height(10.dp))
                val desc = info?.desc ?: S.INFO_NONE.s.takeIf { info == null }
                if (desc != null) Box(Modifier.weight(1f).fillMaxWidth()) {
                    BasicText(
                        desc,
                        // Solo la cruceta mueve el texto (desde MainActivity); el dedo no.
                        modifier = Modifier.fillMaxWidth().verticalScroll(ui.detailsScroll, enabled = false),
                        style = text(TextSize.Row, color = if (info == null) Muted else Paper.copy(alpha = 0.9f)),
                    )
                    if (ui.detailsScroll.canScrollForward) MoreBelow()
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Hints(hints, Modifier.fillMaxWidth(), accent = accent)
    }
}

/** Teclado de K'Os con la lista de juegos o apps al lado: se escribe con la cruceta y A, y se marca con A. */
@Composable
private fun PickerPanel(picker: Picker, accent: Color, press: (Int) -> Unit) {
    val panel = Panel
    Box(Modifier.fillMaxSize().background(panel).background(Brush.verticalGradient(listOf(lerp(panel, accent, wash(0.16f, accent)), panel))))
    Column(Modifier.fillMaxSize().safe(30.dp, 26.dp, Margin.Hints).padding(horizontal = 30.dp).padding(top = 26.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText(picker.title.uppercase(), modifier = Modifier.weight(1f), style = text(TextSize.Body, FontWeight.Bold, Muted).copy(letterSpacing = 4.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (picker.listed && !picker.single) BasicText(S.PICK_CHOSEN.s(picker.chosen.size), style = text(TextSize.Body, FontWeight.Bold, Muted))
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
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.Row)).background(Color.Black.copy(alpha = 0.28f)).padding(horizontal = 14.dp, vertical = 10.dp),
                    style = text(TextSize.Head, FontWeight.Bold, if (empty && picker.listed) Muted else Paper), maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(Space.S3))
                Keyboard(picker, accent, wide, tall, press)
            }
            if (picker.listed) {
                Spacer(Modifier.width(Space.S5))
                PickList(picker, accent, Modifier.weight(1f).fillMaxHeight(), press)
            }
        }
        }
        Hints(if (picker.mode == Pick.SsPassword) S.HINTS_ACCOUNT.s.split("     ").filterNot { it.startsWith("X ") }.joinToString("     ") + "     SELECT  " + S.HINT_SHOW.s else if (picker.account) S.HINTS_ACCOUNT.s else if (picker.single) S.HINTS_PICK_ONE.s else if (picker.listed) S.HINTS_PICK_LIST.s else S.HINTS_PICK_NAME.s, Modifier.fillMaxWidth(), accent = accent)
    }
}

@Composable
private fun Keyboard(picker: Picker, accent: Color, wide: Dp, tall: Dp, press: (Int) -> Unit) {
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
        val glow = if (on && Fx.glow != Amount.Off) Modifier.drawBehind {
            val g = 3.dp.toPx()
            drawRoundRect(accent.copy(alpha = 0.18f), Offset(-g, -g), Size(size.width + 2 * g, size.height + 2 * g), CornerRadius(8.dp.toPx() + g))
        } else Modifier
        Box(
            // Con el dedo la tecla se escribe al primer toque, como en cualquier teclado.
            Modifier.size(width = width, height = tall)
                .touchable(true, name = { label }, pick = {}) { picker.inList = false; picker.key = index; press(android.view.KeyEvent.KEYCODE_BUTTON_A) }.then(glow)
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
private fun PickList(picker: Picker, accent: Color, modifier: Modifier, press: (Int) -> Unit) {
    val panel = Panel
    val items = picker.results()
    val context = LocalContext.current
    val apps = picker.mode == Pick.Apps || picker.mode == Pick.Emulator
    Column(modifier) {
        if (items.isEmpty()) {
            BasicText(S.PICK_NONE.s, modifier = Modifier.padding(14.dp), style = text(TextSize.Row, color = Muted))
            return@Column
        }
        val start = (picker.row - PICK_ROWS / 2).coerceIn(0, (items.size - PICK_ROWS).coerceAtLeast(0))
        for (index in start until (start + PICK_ROWS).coerceAtMost(items.size)) {
            val item = items[index]
            val selected = picker.inList && index == picker.row
            val on = item.id in picker.chosen
            Row(
                Modifier.fillMaxWidth().height(46.dp)
                    .touchable(
                        selected, if (picker.single) Role.Button else Role.Checkbox, { "${item.title}, ${item.detail}" + if (on) ", ✓" else "" },
                        pick = { picker.inList = true; picker.row = index },
                    ) { press(android.view.KeyEvent.KEYCODE_BUTTON_A) }
                    .selectedRow(selected, panel, accent, RoundedCornerShape(10.dp), radius = 10.dp)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // En la búsqueda para jugar se elige uno y se salta a él: sin casilla que marcar.
                if (picker.mode != Pick.Play) {
                    Box(
                        Modifier.size(20.dp).keycap(if (on) accent else Color.Black.copy(alpha = 0.3f), if (on) Color.White.copy(alpha = 0.45f) else Paper.copy(alpha = 0.24f), 6.dp),
                        contentAlignment = Alignment.Center,
                    ) { if (on) BasicText("✓", style = text(TextSize.Small, FontWeight.Bold, Color.White)) }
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
                    BasicText(item.title, style = text(TextSize.Row, FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BasicText(item.detail, style = text(TextSize.Small, color = Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Cara del cubo: fondo opaco para que la cara vecina no se transparente al girar. */
@Composable
private fun CubeFace(game: Game, accent: Color, k: Float, media: SystemDef?, launch: Boolean, video: Clip?, chosen: Boolean, look: Covers, home: SystemDef) {
    // El cartucho o el disco van sueltos, sin el recuadro de la cara.
    val loose = media != null && (game.media != null || hasMedia(media))
    Box(
        Modifier
            .size(320.dp * k)
            .then(if (loose) Modifier else Modifier.background(Brush.verticalGradient(listOf(lerp(Ink, accent, 0.3f), lerp(Ink, accent, 0.08f)))))
            .padding(14.dp * k),
        contentAlignment = Alignment.Center,
    ) { Cover(game, accent, 292.dp * k, media = media, launch = launch, video = video, chosen = chosen, look = look, owner = home) }
}

/**
 * Carátula del juego, o la tarjeta de los que no la tienen ([MissingFace]). Con [media], su cartucho o disco;
 * con un [look] de carpeta, esa imagen.
 */
@Composable
internal fun Cover(
    now: Game, accent: Color, size: Dp, reflect: Boolean = false, media: SystemDef? = null,
    launch: Boolean = false, video: Clip? = null, chosen: Boolean = false, tilt: Boolean = false, box: SystemDef? = null,
    look: Covers = Covers.Flat,
    /** El sistema del juego, si no lo dicen ya [box] ni [media]: con él se hace la tarjeta de los que no tienen carátula. */
    owner: SystemDef? = null,
) {
    // Una carátula que no se puede leer es como no tenerla; mientras carga queda su hueco, sin nada que parpadee.
    val game = steadyGame(now, size).let { game -> if (game.cover != null && imageMissing(game.cover)) game.copy(cover = null) else game }
    val home = owner ?: box ?: media ?: game.home
    if (media != null && (game.media != null || hasMedia(media))) {
        MediaCover(media, game, accent, size, imageLoader(LocalContext.current), launch, video, chosen, tilt)
        return
    }
    // Otra imagen elegida (caja 3D, captura, marquesina…): tal cual es, sin caja de cartón. Si el juego no la tiene, su carátula.
    Pictures.of(look, game)?.takeIf { !imageMissing(it) }?.let { picture ->
        Cover(game.copy(cover = picture), accent, size, video = video, chosen = chosen, owner = home)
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
            Box(Modifier.graphicsLayer { rotationY = angle(); cameraDistance = 10f * density }) { Cover(game, accent, size, reflect, media, launch, video, chosen, tilt, owner = home) }
            return
        }
    }
    if (reflect && game.cover != null) {
        val loader = imageLoader(LocalContext.current)
        Column {
            AsyncImage(
                model = gameImage(game.cover, game), imageLoader = loader, contentDescription = game.title,
                contentScale = ContentScale.Fit, alignment = Alignment.BottomCenter, modifier = Modifier.size(size), onSuccess = { keepSeen(game, it) }, onError = { imageFailed(game.cover) },
            )
            // Reflejo: la misma imagen boca abajo, que se desvanece en su propia capa.
            // Sin él queda su hueco, para que la carátula no cambie de sitio.
            if (!Fx.reflections) Spacer(Modifier.size(width = size, height = size * 0.3f)) else Box(
                Modifier.size(width = size, height = size * 0.3f).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.clipToBounds().drawWithContent {
                    drawContent()
                    drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.38f), Color.Transparent)), blendMode = BlendMode.DstIn)
                },
            ) {
                AsyncImage(
                    model = gameImage(game.cover, game), imageLoader = loader, contentDescription = null,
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
                model = gameImage(game.cover, game),
                imageLoader = imageLoader(LocalContext.current),
                contentDescription = game.title,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
                onSuccess = { keepSeen(game, it) },
                onError = { imageFailed(game.cover) },
            )
        } else MissingFace(
            home, game, accent, size,
            Modifier.size(width = size * 0.74f, height = size).shade(chosen, 18.dp, RoundedCornerShape(10.dp)).clip(RoundedCornerShape(10.dp)),
        )
    }
}

/** Aviso discreto de la canción que suena mientras se navega por los juegos. */
@Composable
private fun BoxScope.NowPlaying(track: Track, playing: Boolean) {
    val shape = RoundedCornerShape(50)
    // Cápsula como las de la barra de estado: su centro vertical coincide con el de ellas (12 dp arriba + 4 dp de relleno).
    BasicText(
        (if (playing) "♪  " else "Ⅱ  ") + track.title,
        modifier = Modifier.align(Alignment.TopCenter).safe(Dp.Infinity, 14.dp, Dp.Infinity).padding(top = 14.dp).widthIn(max = 250.dp)
            .background(Panel.copy(alpha = 0.65f), shape)
            .border(1.dp, Paper.copy(alpha = 0.08f), shape)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        style = text(TextSize.Small, color = Muted, align = TextAlign.Center),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Filas de la lista de canciones que caben a la altura del panel de la carátula. */
private const val TRACK_ROWS = 7

@Composable
private fun MusicScreen(music: MusicPlayer, accent: Color, legend: Boolean, press: (Int) -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safe(26.dp, Margin.Bar, Margin.Hints), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(Margin.Header))
            val count = if (music.tracks.isEmpty()) "" else "   ${music.selected + 1} / ${music.tracks.size}"
            BasicText(S.MUSIC.s + count, style = text(TextSize.Body, FontWeight.Bold, Muted).copy(letterSpacing = 3.sp))
            when {
                !music.scanned -> Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    BasicText(S.SEARCHING_MUSIC.s, style = text(20, FontWeight.Bold))
                }
                music.tracks.isEmpty() -> Column(Modifier.weight(1f).padding(40.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    BasicText(S.NO_MUSIC.s, style = text(TextSize.Title, FontWeight.Bold))
                    Spacer(Modifier.height(10.dp))
                    BasicText(S.NO_MUSIC_HOW.s, style = text(TextSize.Row, color = Muted, align = TextAlign.Center))
                }
                else -> Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    // La lista empieza a la altura de la carátula y mide lo mismo que el panel.
                    Row(Modifier.widthIn(max = 880.dp).fillMaxWidth().padding(horizontal = 26.dp), verticalAlignment = Alignment.Top) {
                        NowPlayingPanel(music, accent, Modifier.width(236.dp))
                        Spacer(Modifier.width(22.dp))
                        TrackList(music, accent, Modifier.weight(1f), press)
                    }
                }
            }
            // Manteniendo SELECT, los demás botones. El mando de la tele no la tiene: en su lugar, cómo pasar de canción.
            val hints = if (Press.more) S.HINTS_MUSIC_MORE.s else if (Press.remote) S.HINTS_MUSIC.s + "     " + S.HINTS_MUSIC_MORE.s.substringBefore("     ") else S.HINTS_MUSIC.s
            Hints(hints, visible = legend, accent = accent)
        }
        if (music.eqOpen) EqPanel(music, accent)
    }
}

/** Lista alineada arriba: solo se desplaza cuando la selección sale de las filas visibles. */
@Composable
private fun TrackList(music: MusicPlayer, accent: Color, modifier: Modifier, press: (Int) -> Unit) {
    val window = remember { IntArray(1) }
    val last = (music.tracks.size - TRACK_ROWS).coerceAtLeast(0)
    window[0] = window[0].coerceIn((music.selected - TRACK_ROWS + 1).coerceAtLeast(0), music.selected).coerceIn(0, last)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        for (index in window[0] until minOf(window[0] + TRACK_ROWS, music.tracks.size)) {
            key(index) {
                val touch = Modifier.touchable(
                    index == music.selected, name = { music.tracks.getOrNull(index)?.title.orEmpty() },
                    pick = { if (!music.eqOpen) music.selected = index },
                ) { if (!music.eqOpen) press(android.view.KeyEvent.KEYCODE_BUTTON_A) }
                TrackRow(music.tracks[index], index == music.selected, index == music.current, music.playing, accent, touch)
            }
        }
    }
}

private fun hz(frequency: Int): String = if (frequency < 1000) "$frequency" else "%.1fk".format(java.util.Locale.ROOT, frequency / 1000f).replace(".0k", "k")

/** Ecualizador: preajuste arriba y una barra vertical por banda. */
@Composable
private fun BoxScope.EqPanel(music: MusicPlayer, accent: Color) {
    val gains = music.gains
    val bright = lerp(accent, Color.White, 0.35f)
    val shape = RoundedCornerShape(Radius.Panel)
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
        BasicText(S.EQUALIZER.s, style = text(TextSize.Body, FontWeight.Bold, Muted).copy(letterSpacing = 4.sp))
        Spacer(Modifier.height(Space.S3))
        BasicText("‹   ${music.preset.label}   ›", style = text(20, FontWeight.Bold))
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            for (band in EQ_BANDS.indices) {
                val selected = band == music.eqBand
                val gain = gains[band]
                Column(
                    Modifier
                        .width(66.dp)
                        .adjustable(selected, { "${hz(EQ_BANDS[band])} Hz, ${if (gain > 0) "+$gain" else "$gain"}" }, pick = { music.eqBand = band }, vertical = true) { music.nudge(it) }
                        .selectedRow(selected, Panel, accent, RoundedCornerShape(Radius.Row), indicator = false)
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    BasicText(if (gain > 0) "+$gain" else "$gain", style = text(TextSize.Body, FontWeight.Bold, if (selected) Paper else Muted))
                    Spacer(Modifier.height(Space.S2))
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
                    Spacer(Modifier.height(Space.S2))
                    BasicText(hz(EQ_BANDS[band]), style = text(TextSize.Small, color = Muted))
                }
            }
        }
        Spacer(Modifier.height(Space.S4))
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
                .shade(true, 18.dp, RoundedCornerShape(Radius.Group))
                .clip(RoundedCornerShape(Radius.Group))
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
        BasicText(info?.title ?: track.title, style = text(TextSize.Head, FontWeight.Bold, align = TextAlign.Center), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(Space.S1))
        BasicText(
            listOfNotNull(info?.artist, info?.album ?: track.album.takeIf { it.isNotEmpty() }).joinToString("  ·  ").ifEmpty { " " },
            style = text(TextSize.Body, color = Muted, align = TextAlign.Center), maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(Space.S3))
        Progress(music, accent)
        Spacer(Modifier.height(10.dp))
        Transport(music.playing, music.shuffle, lerp(accent, Color.White, 0.45f))
    }
}

@Composable
private fun TrackRow(track: Track, selected: Boolean, current: Boolean, playing: Boolean, accent: Color, touch: Modifier) {
    Row(
        touch
            .fillMaxWidth()
            .height(44.dp)
            .selectedRow(selected, Panel, accent, RoundedCornerShape(Radius.Row), idle = Panel)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(if (!current) "" else if (playing) "♪" else "Ⅱ", style = text(TextSize.Row, FontWeight.Bold), modifier = Modifier.width(24.dp))
        BasicText(track.title, style = text(TextSize.Row, if (current) FontWeight.Bold else FontWeight.Normal), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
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
    Spacer(Modifier.height(Space.S1))
    Row(Modifier.fillMaxWidth()) {
        BasicText(clock(position), style = text(TextSize.Small, color = Muted), modifier = Modifier.weight(1f))
        BasicText(if (duration > 0) clock(duration) else "–:––", style = text(TextSize.Small, color = Muted))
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
