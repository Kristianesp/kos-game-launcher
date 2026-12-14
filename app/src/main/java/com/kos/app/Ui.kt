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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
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

/** Tema del lanzador: el oscuro de siempre, uno claro y uno de negro puro para pantallas OLED. */
enum class Theme(private val text: S, val ink: Color, val paper: Color, val muted: Color, val panel: Color, val track: Color, val tint: Float) {
    Dark(S.THEME_DARK, Color(0xFF0E1014), Color(0xFFEDEBE6), Color(0xFF9A9DA6), Color(0xFF1B1D24), Color(0xFF2A2D36), 0.42f),
    Light(S.THEME_LIGHT, Color(0xFFECEBE7), Color(0xFF1A1C21), Color(0xFF5E626C), Color(0xFFE2E1DC), Color(0xFFCBCAC4), 0.34f),
    Oled(S.THEME_OLED, Color.Black, Color(0xFFEDEBE6), Color(0xFF9A9DA6), Color.Black, Color(0xFF1A1B1F), 0f);

    val label: String get() = text.s
}

/** El tema elegido. Los colores de abajo lo leen: al cambiarlo se repinta todo. */
internal var skin by mutableStateOf(Theme.Dark)

/** Fondo, texto, texto apagado, paneles y carriles vacíos, según el tema. */
internal val Ink: Color get() = skin.ink
internal val Paper: Color get() = skin.paper
internal val Muted: Color get() = skin.muted
internal val Panel: Color get() = skin.panel
internal val Groove: Color get() = skin.track
private val Display = FontFamily.SansSerif

internal fun text(size: Int, weight: FontWeight = FontWeight.Normal, color: Color = Paper, align: TextAlign = TextAlign.Start) =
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
    val spot = remember { Spot() }
    Box(Modifier.fillMaxSize().then(backdrop(ui.current?.def))) {
        CompositionLocalProvider(LocalSpot provides spot) {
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
        }
        StatusBar(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(start = 24.dp, end = 22.dp, top = 12.dp), Muted)
        if (ui.screen != Screen.Music) ui.music.now?.let { NowPlaying(it, ui.music.playing) }
        // Al abrir un juego, su cartucho o disco entra en la ranura; con escaparate, lo hace allí.
        val system = ui.current
        val chosen = system?.takeIf { ui.screen == Screen.Games }?.let { ui.games(it).getOrNull(ui.indexOf(it)) }
        // En una colección, cada juego con el soporte de su sistema.
        val home = chosen?.home ?: system?.def
        if (home != null && chosen != null && ui.covers == Covers.Media && Dual.second == null && (chosen.media != null || hasMedia(home))) {
            Insert(home, chosen, accent, spot, ui.launching, tilted = ui.view != ViewMode.Cube)
        } else {
            // Sin cartucho que entre aquí, la pantalla se cierra en círculo igual, para que el emulador no
            // aparezca de golpe; con escaparate, cuando el cartucho de la otra pantalla ya ha caído.
            val wait = if (Dual.second != null && home != null && chosen != null) launchMillis(home, chosen) - IRIS_MILLIS else 0L
            Iris(ui.launching, wait.coerceAtLeast(0L))
        }
        if (ui.settingsOpen) ui.current?.let { Settings(ui, it, accent) }
        if (ui.cartOpen) CartPanel(ui, accent)
        if (ui.shelfOpen) ui.current?.let { ShelfPanel(ui, it, accent) }
        ui.picker?.let { PickerPanel(it, accent) }
        if (ui.askKeys != 0 && !ui.intro) AskPanel(S.IN_GAME_MENU.s, if (ui.askKeys == 2) S.IN_GAME_ASK_OFF.s else S.IN_GAME_ASK.s, S.IN_GAME_ASK_HINTS.s)
        ui.message?.let { Toast(it) }
        if (ui.intro) Intro(ready = !ui.loading) { ui.intro = false }
    }
}

/** Fondo de algunos sistemas con los colores de su consola: el de arriba y un toque en la esquina de abajo. */
private val BACKDROPS = mapOf(
    // Gris de la carcasa de la Game Boy y el magenta de sus botones.
    "gb" to (Color(0xFFB9B8B0) to Color(0xFFA51E5C)),
)

/** Fondo de la pantalla: degradado del color del sistema hacia el negro, con su toque si lo tiene. */
@Composable
internal fun backdrop(def: SystemDef?): Modifier {
    val look = def?.let { BACKDROPS[it.id] }
    val top by animateColorAsState(look?.first ?: def?.color?.let { Color(it) } ?: Muted, tween(280), label = "top")
    val touch by animateColorAsState(look?.second?.copy(alpha = 0.50f) ?: Color.Transparent, tween(280), label = "touch")
    return Modifier
        .background(Ink)
        // El tema dice cuánto tiñe el color del sistema: nada en OLED, que es negro puro.
        .background(Brush.verticalGradient(listOf(lerp(Ink, top, skin.tint), Ink)))
        .drawBehind {
            if (touch.alpha > 0f && skin.tint > 0f) {
                val corner = Offset(size.width, size.height)
                drawRect(Brush.radialGradient(listOf(touch, Color.Transparent), center = corner, radius = size.minDimension * 0.8f))
            }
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
            .background(Groove)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        style = text(15, align = TextAlign.Center),
    )
}

@Composable
internal fun Hints(hints: String, modifier: Modifier = Modifier, visible: Boolean = true) {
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
    /** Con [flow], cada elemento gira sus propias caras (las cajas con grosor) en vez de girar aquí como un plano. */
    selfTurn: Boolean = false,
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
    // La posición solo se lee al dibujar: leerla al componer rehacía todos los elementos en cada fotograma del desplazamiento.
    val center by remember { derivedStateOf { position.roundToInt() } }
    Box(modifier.clipToBounds(), contentAlignment = Alignment.Center) {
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

@Composable
private fun SystemsScreen(ui: UiState) {
    val system = ui.current ?: return
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(44.dp))
        // Franja reservada para la barra de estado: batería, hora, wifi y bluetooth.
        Spacer(Modifier.height(18.dp))
        // El nombre arriba, pegado a las tarjetas, y la cuenta de juegos abajo. El nombre es el logo del
        // sistema cuando lo hay y la tarjeta no lo enseña ya; si no, el texto.
        val logo = ui.arts[artKey(CardStyle.Logo, system.def)].takeIf { ui.cards != CardStyle.Logo && !system.def.own }
        // Sin recuadro, el dibujo deja aire en su hueco: el nombre baja a buscarlo.
        val loose = ui.cards.dark && !ui.cardBack
        Box(Modifier.height(56.dp).offset(y = if (loose) 9.dp else 3.dp), contentAlignment = Alignment.Center) {
            if (logo != null) SystemLogo(logo, system.def.name)
            else BasicText(system.def.name, style = text(24, FontWeight.Bold, align = TextAlign.Center))
        }
        Carousel(
            count = ui.systems.size,
            selected = ui.systemIndex,
            vertical = false,
            spacing = 250.dp,
            modifier = Modifier.fillMaxWidth().weight(1f),
        ) { index -> SystemCard(ui.systems[index], ui.cards, ui.arts[artKey(ui.cards, ui.systems[index].def)], ui.cardBack) }
        val count = if (Shelves.of(system.def.id)?.apps == true) S.APPS_COUNT.s(system.games.size) else S.GAMES_COUNT.s(system.games.size)
        BasicText(count, modifier = Modifier.offset(y = if (loose) (-16).dp else 0.dp), style = text(18, color = Muted))
        Spacer(Modifier.height(34.dp))
        Hints(if (system.def.own) S.HINTS_SHELF.s else S.HINTS_SYSTEMS.s, visible = ui.legend)
    }
}

@Composable
private fun SystemCard(system: GameSystem, style: CardStyle, art: java.io.File?, back: Boolean) {
    val color = Color(system.def.color)
    val context = LocalContext.current
    val shape = RoundedCornerShape(28.dp)
    // Mandos y consolas pueden ir sueltos, sin recuadro: el dibujo solo, algo mayor, en el mismo hueco.
    // El nombre ya lo dice el título de debajo. Los logos necesitan su fondo claro y lo conservan.
    if (art != null && style.dark && !back) {
        Box(Modifier.size(width = 270.dp, height = 320.dp), contentAlignment = Alignment.Center) {
            SystemArt(art, system.def, style, Modifier.size(254.dp))
        }
        return
    }
    if (art != null) {
        // Los logos están pensados para fondo claro: tarjeta clara con una franja del color del sistema.
        // Consolas y mandos van a color, unos claros y otros negros: un gris medio deja ver los dos.
        val back = if (style.dark) Brush.verticalGradient(listOf(Color(0xFF6A7080), Color(0xFF3E434F))) else SolidColor(Color(0xFFF1EFE9))
        Box(Modifier.size(width = 270.dp, height = 320.dp).shadow(24.dp, shape).clip(shape).background(back)) {
            SystemArt(art, system.def, style, Modifier.align(Alignment.Center).padding(horizontal = 26.dp).padding(bottom = 30.dp).size(218.dp))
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

/**
 * El logo del sistema, suelto sobre el fondo. Están dibujados para fondo claro, con letras oscuras: en los
 * temas oscuros llevan un filo blanco alrededor, la misma silueta pintada en blanco un poco hacia cada lado.
 */
@Composable
private fun SystemLogo(art: java.io.File, name: String) {
    val context = LocalContext.current
    val request = remember(art) { coil.request.ImageRequest.Builder(context).data(art).transformations(Trim).allowHardware(false).build() }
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
    Box(Modifier.wrapContentHeight(Alignment.CenterVertically, unbounded = true).size(w.dp, h.dp), contentAlignment = Alignment.Center) {
        if (skin != Theme.Light) AsyncImage(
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

/** Parte del lado del hueco que ocupa un dibujo cuadrado; los alargados se compensan para pesar lo mismo. */
private const val ART_WEIGHT = 0.74f

/**
 * Arte de un sistema, sin sus márgenes y con la misma superficie aproximada que los demás, para
 * que una consola no se vea el doble que otra. Los mandos que el tema dibuja de pie se giran.
 */
@Composable
internal fun SystemArt(art: java.io.File, def: SystemDef, style: CardStyle, modifier: Modifier) {
    val context = LocalContext.current
    var aspect by remember(art) { mutableStateOf(1f) }
    val request = remember(art) { coil.request.ImageRequest.Builder(context).data(art).transformations(Trim).allowHardware(false).build() }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val side = min(maxWidth.value, maxHeight.value)
        var w = min(side, ART_WEIGHT * side * kotlin.math.sqrt(aspect))
        var h = w / aspect
        if (h > side) {
            h = side
            w = h * aspect
        }
        AsyncImage(
            model = request,
            imageLoader = imageLoader(context),
            contentDescription = def.name,
            contentScale = ContentScale.Fit,
            onSuccess = { state -> state.painter.intrinsicSize.let { if (it.width > 0f && it.height > 0f) aspect = it.width / it.height } },
            modifier = Modifier.size(w.dp, h.dp).graphicsLayer { rotationZ = if (turned(def, style)) -90f else 0f },
        )
    }
}

private var loader: ImageLoader? = null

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

/** Panel de ajustes: los dos primeros son del sistema seleccionado y el resto son generales. */
@Composable
private fun BoxScope.Settings(ui: UiState, system: GameSystem, accent: Color) {
    val def = system.def
    val context = LocalContext.current
    val active = def.active
    val ready = remember(active) { installed(context, active) }
    val rows = listOf(
        S.FILTER.s to (ui.filters[def.id] ?: Filter.None).label,
        S.FRAMING.s to (ui.frames[def.id] ?: Frame.Original).label,
        S.SYSTEM_CARDS.s to ui.cards.label,
        S.COVERS.s to when (ui.covers) { Covers.Flat -> "2D"; Covers.Flow -> "3D"; Covers.Media -> S.COVERS_MEDIA.s },
        S.BEZELS.s to if (ui.oled) S.BEZEL_BLACK.s else S.BEZEL_COLOR.s,
        S.LANGUAGE.s to (I18n.choice?.label ?: S.AUTOMATIC.s),
        S.GAME_ORDER.s to ui.sort.label,
        S.BUTTON_LEGEND.s to if (ui.legend) S.SHOWN.s else S.HIDDEN.s,
        S.EMULATOR.s to def.active.label + if (ready) "" else "  (${S.NOT_INSTALLED.s})",
        S.UPDATE.s to ui.updateStatus.ifEmpty { ui.update?.let { S.UPDATE_INSTALL.s(it.version) } ?: "${ui.version}  ·  ${S.UPDATE_CHECK.s}" },
        S.IN_GAME_MENU.s to if (ui.gameKeys) "SELECT + START" else S.IN_GAME_ENABLE.s,
        S.MEDIA_CROP.s to if (cropsMedia(def)) S.MEDIA_CROP_ON.s else S.MEDIA_CROP_OFF.s,
        S.MEDIA_TURN.s to if (standsUpright(def)) S.MEDIA_TURN_UP.s else S.MEDIA_TURN_FLAT.s,
        S.DUAL.s to when (Dual.mode) { 0 -> S.DUAL_OFF.s; 1 -> S.DUAL_STAGE.s; else -> S.DUAL_LIST.s },
        S.GAME_SCREEN.s to Dual.label(context, def),
        S.VIDEOS.s to if (!Dual.videos) S.VIDEOS_OFF.s else if (Dual.videoDelay == 0) S.VIDEOS_NOW.s else S.VIDEOS_AFTER.s(Dual.videoDelay),
        S.FETCH_COVERS.s to S.FETCH_COVERS_GO.s(def.name),
        // De la 17 a la 20 son las del cuadro del cartucho ([CartPanel]): aquí solo guardan el sitio.
        "" to "", "" to "", "" to "", "" to "",
        S.REFLECTION.s to if (Reflections) S.REFLECTION_ON.s else S.REFLECTION_OFF.s,
        "" to "",
        S.THEME.s to skin.label,
        S.CARD_BACK.s to if (ui.cardBack) S.CARD_BACK_ON.s else S.CARD_BACK_OFF.s,
        S.SYSTEM_LABEL.s to labelFolderName(Labels.chosen[def.id]),
        S.STAGE_SIZE.s to when (Dual.stageSize) { 0 -> S.STAGE_SMALL.s; 1 -> S.STAGE_MEDIUM.s; else -> S.STAGE_LARGE.s },
        S.SHELF_NEW.s to S.CREATE.s,
        S.SHELF_NEW_APPS.s to S.CREATE.s,
        S.EMU_APP.s to (Emulators.extra[def.id]?.label ?: S.SHELF_EDIT_GO.s),
    )
    val help = listOf(
        S.HELP_FILTER, S.HELP_FRAMING, S.HELP_CARDS, S.HELP_COVERS, S.HELP_BEZELS, S.HELP_LANGUAGE, S.HELP_ORDER, S.HELP_LEGEND,
        S.HELP_EMULATOR, S.HELP_UPDATE, S.HELP_IN_GAME, S.HELP_CROP, S.HELP_TURN, S.HELP_DUAL, S.HELP_GAME_SCREEN, S.HELP_VIDEOS, S.HELP_FETCH,
        S.HELP_SHELL_COLOR, S.HELP_SHELL_FINISH, S.HELP_SHELL_LABEL, S.HELP_SHELL_RESET, S.HELP_REFLECTION, S.HELP_SHELL_PICK, S.HELP_THEME,
        S.HELP_CARD_BACK, S.HELP_SYSTEM_LABEL, S.HELP_STAGE_SIZE, S.HELP_SHELF_NEW, S.HELP_SHELF_NEW_APPS, S.HELP_EMU_APP,
    )
    val panel = Panel
    // Pantalla completa, no un cuadro encima: caben todas las filas y se lee igual en las dos pantallas.
    Box(Modifier.fillMaxSize().background(panel).background(Brush.verticalGradient(listOf(lerp(panel, accent, 0.16f), panel))))
    Column(Modifier.align(Alignment.TopCenter).fillMaxHeight().widthIn(max = 780.dp).fillMaxWidth().padding(horizontal = 30.dp).padding(top = 24.dp)) {
        BasicText(
            if (ui.settingsGeneral) S.SETTINGS.s else "${S.SETTINGS.s}  ·  ${def.name.uppercase()}",
            style = text(13, FontWeight.Bold, Muted).copy(letterSpacing = 4.sp), maxLines = 1,
        )
        Spacer(Modifier.height(14.dp))
        if (ui.settingsGeneral) {
            // Secciones: la elegida, resaltada; se cambia con L1 y R1.
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText("L1", style = text(10, FontWeight.Bold, Muted))
                Spacer(Modifier.width(10.dp))
                Row(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = 0.28f)).padding(4.dp)) {
                    listOf(S.TAB_LOOK, S.TAB_PLAY, S.TAB_APP).forEachIndexed { page, name ->
                        val on = page == ui.settingsPage
                        BasicText(
                            name.s.uppercase(),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (on) lerp(panel, accent, 0.55f) else Color.Transparent)
                                .padding(vertical = 8.dp),
                            style = text(12, FontWeight.Bold, if (on) Paper else Muted, TextAlign.Center).copy(letterSpacing = 2.sp),
                            maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                BasicText("R1", style = text(10, FontWeight.Bold, Muted))
            }
            Spacer(Modifier.height(14.dp))
        }
        Column(Modifier.weight(1f)) {
            for (index in settingsRows(ui.settingsGeneral, def, ui.settingsPage)) {
                val (name, value) = rows[index]
                val selected = index == ui.settingsRow
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) lerp(panel, accent, 0.45f) else Color.Transparent)
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(name, style = text(17, FontWeight.Bold), maxLines = 1)
                    Spacer(Modifier.width(16.dp))
                    BasicText(
                        if (selected) "‹  $value  ›" else value,
                        modifier = Modifier.weight(1f),
                        style = text(15, color = if (selected) Paper else Muted, align = TextAlign.End),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        // Para qué sirve la opción elegida.
        BasicText(
            help[ui.settingsRow].s,
            modifier = Modifier.fillMaxWidth().height(40.dp).padding(horizontal = 14.dp),
            style = text(13, color = Muted), maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(12.dp))
        Hints(S.HINTS_SETTINGS.s + if (ui.settingsGeneral) "     L1 / R1  " + S.SECTION.s else "")
    }
}

/**
 * Cuadro del cartucho de un juego (Y mantenida en la lista): su color, acabado y etiqueta, con el
 * cartucho al lado para ver cada cambio al momento.
 */
/** Aviso con una pregunta de sí o no, sobre todo lo demás. */
@Composable
private fun AskPanel(title: String, body: String, hints: String) {
    val panel = Panel
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(24.dp).widthIn(max = 520.dp).clip(RoundedCornerShape(20.dp)).background(panel).padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BasicText(title.uppercase(), style = text(13, FontWeight.Bold, Muted).copy(letterSpacing = 3.sp))
            Spacer(Modifier.height(14.dp))
            BasicText(body, style = text(17, align = TextAlign.Center))
            Spacer(Modifier.height(20.dp))
            Hints(hints, Modifier.padding(bottom = 0.dp))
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
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(18.dp).widthIn(max = 760.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp))
                .background(panel).background(Brush.verticalGradient(listOf(lerp(panel, accent, 0.16f), panel))).padding(20.dp),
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
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .background(if (selected) lerp(panel, accent, 0.45f) else Color.Transparent)
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            BasicText(name.s, style = text(12, FontWeight.Bold, if (selected) Paper else Muted), maxLines = 1)
                            BasicText(if (selected) "‹  $value  ›" else value, style = text(16, FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            BasicText(rows[at].third.s, modifier = Modifier.fillMaxWidth().height(38.dp), style = text(13, color = Muted), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Hints(S.HINTS_SETTINGS.s)
        }
    }
}

@Composable
private fun GamesScreen(ui: UiState, system: GameSystem, accent: Color) {
    val games = ui.games(system)
    val index = ui.indexOf(system)
    val game = games[index]
    val title = if (ui.isFavorite(system, game)) "★  ${game.title}" else game.title
    val header = "${system.def.name.uppercase()}   ${index + 1} / ${games.size}   ${ui.sort.label.uppercase()}"
    // Con dos pantallas, «Jugar» dice en cuál se abrirá (▲ principal, ▼ la otra) y qué hace mantener A.
    val hints = S.HINTS_GAMES.s.let { all ->
        if (!Dual.available) return@let all
        val up = Dual.screenOf(system.def, other = false) == 0
        all.substringBefore("     ") + (if (up) " ▲" else " ▼") + "  ·  " + S.HOLD.s + (if (up) " ▼" else " ▲") + "     " + all.substringAfter("     ")
    }.let { all ->
        // Con cartucho que retocar, la leyenda dice que Y mantenida abre su cuadro.
        // Con cartucho que retocar, o una app a la que poner imagen, la leyenda dice qué abre Y mantenida.
        val held = if (game.app != null) S.APP_IMAGE.s else if (ui.cartGame() != null) S.TAB_CART.s else null
        if (held == null) all else all.substringBefore("     SELECT") + "  ·  " + S.HOLD.s + " " + held + "     SELECT" + all.substringAfter("     SELECT")
    }
    // En una colección, cada juego con el soporte y la caja de su propio sistema.
    fun mediaOf(g: Game) = (g.home ?: system.def).takeIf { ui.covers == Covers.Media }
    val media = mediaOf(game)
    // Con escaparate en la otra pantalla, el vídeo sale allí; con una sola, aquí, en la carátula elegida.
    val clip = clipOf(ui, game, Dual.second == null && !ui.launching)
    // Al abrir, la carátula crece; el cartucho o el disco tienen su propia animación.
    val zoom by animateFloatAsState(if (ui.launching && media == null) 1.35f else 1f, tween(160), label = "launch")
    // Con escaparate en la otra pantalla, la animación de abrir es allí y aquí el cartucho se queda.
    val going = ui.launching && Dual.second == null

    if (ui.view == ViewMode.Column) {
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(44.dp))
            BasicText(header, modifier = Modifier.fillMaxWidth(), style = text(13, FontWeight.Bold, Muted, TextAlign.Center).copy(letterSpacing = 3.sp))
            Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Carousel(games.size, index, vertical = true, spacing = 185.dp, modifier = Modifier.width(270.dp).fillMaxHeight(), zoom = zoom) {
                    Cover(games[it], accent, 200.dp, media = mediaOf(games[it]), launch = going && it == index, video = clip.takeIf { _ -> it == index }, chosen = it == index, tilt = it == index, box = games[it].home ?: system.def)
                }
                BasicText(title, modifier = Modifier.padding(end = 24.dp), style = text(24, FontWeight.Bold), maxLines = 5, overflow = TextOverflow.Ellipsis)
            }
            Hints(hints, Modifier.fillMaxWidth(), ui.legend)
        }
    } else {
        val cube = ui.view == ViewMode.Cube
        val flow = !cube && ui.covers == Covers.Flow
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(44.dp))
            BasicText(header, style = text(13, FontWeight.Bold, Muted).copy(letterSpacing = 3.sp))
            Carousel(
                games.size, index, vertical = false,
                spacing = if (cube) 320.dp else if (flow) 150.dp * cartonSpread(system.def) else 240.dp,
                modifier = Modifier.fillMaxWidth().weight(1f).graphicsLayer { scaleX = if (cube) zoom else 1f; scaleY = scaleX },
                cube = cube, flow = flow, zoom = zoom, selfTurn = flow && hasCarton(system.def),
            ) {
                val chosen = it == index
                val home = games[it].home ?: system.def
                if (cube) CubeFace(games[it], accent, mediaOf(games[it]), going && chosen, clip.takeIf { chosen }, chosen)
                else if (flow) Cover(games[it], accent, 250.dp, reflect = true, tilt = chosen, box = home)
                else Cover(games[it], accent, 300.dp, media = mediaOf(games[it]), launch = going && chosen, video = clip.takeIf { chosen }, chosen = chosen, tilt = chosen, box = home)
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

/**
 * Cuadro de una colección o sistema propio (Y): nombre, sus juegos o apps, color y borrar. Borrar
 * pide pulsar A dos veces y solo quita la colección: los juegos y las apps se quedan.
 */
@Composable
private fun ShelfPanel(ui: UiState, system: GameSystem, accent: Color) {
    val shelf = Shelves.of(system.def.id)
    val apps = shelf?.apps == true
    val panel = Panel
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(18.dp).widthIn(max = 560.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp))
                .background(panel).background(Brush.verticalGradient(listOf(lerp(panel, accent, 0.16f), panel))).padding(20.dp),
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
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(if (selected) lerp(panel, accent, 0.45f) else Color.Transparent)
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
            Hints(S.HINTS_SHELF_PANEL.s, Modifier.fillMaxWidth())
        }
    }
}

/** Teclado de K'Os con la lista de juegos o apps al lado: se escribe con la cruceta y A, y se marca con A. */
@Composable
private fun PickerPanel(picker: Picker, accent: Color) {
    val panel = Panel
    Box(Modifier.fillMaxSize().background(panel).background(Brush.verticalGradient(listOf(lerp(panel, accent, 0.16f), panel))))
    Column(Modifier.fillMaxSize().padding(horizontal = 30.dp).padding(top = 26.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText(picker.title.uppercase(), modifier = Modifier.weight(1f), style = text(13, FontWeight.Bold, Muted).copy(letterSpacing = 4.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (picker.listed && !picker.single) BasicText(S.PICK_CHOSEN.s(picker.chosen.size), style = text(13, FontWeight.Bold, Muted))
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Column(Modifier.width(337.dp)) {
                val empty = picker.text.isEmpty()
                BasicText(
                    if (empty && picker.listed) S.PICK_SEARCH.s else picker.text + "▏",
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = 0.28f)).padding(horizontal = 14.dp, vertical = 10.dp),
                    style = text(18, FontWeight.Bold, if (empty && picker.listed) Muted else Paper), maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(12.dp))
                Keyboard(picker, accent)
            }
            if (picker.listed) {
                Spacer(Modifier.width(20.dp))
                PickList(picker, accent, Modifier.weight(1f).fillMaxHeight())
            }
        }
        Hints(if (picker.single) S.HINTS_PICK_ONE.s else if (picker.listed) S.HINTS_PICK_LIST.s else S.HINTS_PICK_NAME.s, Modifier.fillMaxWidth())
    }
}

@Composable
private fun Keyboard(picker: Picker, accent: Color) {
    val panel = Panel
    // Las letras se ven como se van a escribir: mayúscula al empezar palabra.
    val upper = picker.text.isEmpty() || picker.text.endsWith(' ')
    @Composable
    fun Key(index: Int, label: String, width: Dp) {
        val on = !picker.inList && picker.key == index
        Box(
            Modifier.size(width = width, height = 34.dp).clip(RoundedCornerShape(8.dp))
                .background(if (on) lerp(panel, accent, 0.6f) else Color.Black.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center,
        ) { BasicText(label, style = text(15, FontWeight.Bold, if (on) Paper else Paper.copy(alpha = 0.85f)), maxLines = 1) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (r in 0 until 4) Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (c in 0 until 10) {
                val index = r * 10 + c
                val char = KEY_ROWS[index]
                Key(index, (if (upper) char.uppercaseChar() else char.lowercaseChar()).toString(), 31.dp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Key(KEY_SPACE, S.KEY_SPACE.s, 110.dp)
            Key(KEY_DELETE, "⌫", 110.dp)
            Key(KEY_OK, "OK", 111.dp)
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
                Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (selected) lerp(panel, accent, 0.45f) else Color.Transparent)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(20.dp).clip(RoundedCornerShape(10.dp)).background(if (on) accent else Color.Black.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center,
                ) { if (on) BasicText("✓", style = text(12, FontWeight.Bold, Color.White)) }
                Spacer(Modifier.width(10.dp))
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
private fun CubeFace(game: Game, accent: Color, media: SystemDef?, launch: Boolean, video: Clip?, chosen: Boolean) {
    // El cartucho o el disco van sueltos, sin el recuadro de la cara.
    val loose = media != null && (game.media != null || hasMedia(media))
    Box(
        Modifier
            .size(320.dp)
            .then(if (loose) Modifier else Modifier.background(Brush.verticalGradient(listOf(lerp(Ink, accent, 0.3f), lerp(Ink, accent, 0.08f)))))
            .padding(14.dp),
        contentAlignment = Alignment.Center,
    ) { Cover(game, accent, 292.dp, media = media, launch = launch, video = video, chosen = chosen) }
}

/** Carátula del juego, o una caja con el título cuando no hay imagen. Con [media], su cartucho o disco. */
@Composable
internal fun Cover(
    game: Game, accent: Color, size: Dp, reflect: Boolean = false, media: SystemDef? = null,
    launch: Boolean = false, video: Clip? = null, chosen: Boolean = false, tilt: Boolean = false, box: SystemDef? = null,
) {
    if (media != null && (game.media != null || hasMedia(media))) {
        MediaCover(media, game, accent, size, imageLoader(LocalContext.current), launch, video, chosen, tilt)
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
    BasicText(
        (if (playing) "♪  " else "Ⅱ  ") + track.title,
        modifier = Modifier.align(Alignment.TopCenter).padding(top = 13.dp).width(300.dp),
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
            Hints(S.HINTS_MUSIC.s, visible = legend)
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
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)))
    Column(
        Modifier
            .align(Alignment.Center)
            .width(480.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Panel)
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
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) lerp(Panel, accent, 0.45f) else Color.Transparent)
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
        Hints(S.HINTS_EQ.s)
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
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) lerp(Panel, accent, 0.5f) else Panel)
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
