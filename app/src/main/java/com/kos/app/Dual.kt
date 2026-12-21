package com.kos.app

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.view.Display
import android.view.KeyEvent
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import android.accessibilityservice.AccessibilityServiceInfo
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlin.math.min

/**
 * Consolas de dos pantallas (AYN Thor y similares): una enseña la lista y la otra, el escaparate
 * con el juego elegido en grande. Las dos actividades pintan el mismo estado y cualquiera de las
 * dos puede hacer cada papel, así que intercambiarlas no mueve ventanas de pantalla.
 */
object Dual {
    var main: MainActivity? = null
    var second by mutableStateOf<SecondActivity?>(null)

    /** Hay otra pantalla encendida donde dibujar. */
    var available by mutableStateOf(false)

    /** Lado, en píxeles, del hueco de la consola en el escaparate: a ese tamaño se dejan leídas las cajas. 0 si aún no se ha visto. */
    var artSide = 0

    /** 0: sin usar; 1: escaparate en la otra pantalla; 2: lista en la otra pantalla. */
    var mode by mutableStateOf(1)

    /** Pantalla, por su posición en [displays], donde se abren los juegos de cada sistema. */
    val gameScreen = mutableStateMapOf<String, Int>()

    /** El juego que se abre va, por esta vez, a la pantalla contraria a la de su sistema (A mantenida). */
    var other = false

    /** Posición de la pantalla donde se abriría ahora un juego de ese sistema: 0 es la principal. */
    fun screenOf(def: SystemDef, other: Boolean = this.other): Int = (gameScreen[def.id] ?: 0).let { if (other) 1 - it.coerceIn(0, 1) else it }

    /** Pantalla del juego en marcha, o null con una sola pantalla. */
    var gameDisplay: Int? = null

    /** Pantalla del juego mientras está en marcha: la otra descansa. */
    var playing by mutableStateOf<Int?>(null)

    /** Cambia con cada botón o toque: la pantalla en reposo vuelve a encenderse. */
    var wake by mutableStateOf(0)

    /** Segundos sin tocar nada para que, descargando, las pantallas pasen a negro sin que la consola se duerma; 0, nunca. */
    var saver by mutableStateOf(20)

    /** En negro ya, pedido a mano en los ajustes, se descargue o no. */
    var black by mutableStateOf(false)

    /** Las pantallas están en negro por [saver]: el primer botón solo las despierta. */
    var dozing = false

    /** Los vídeos de los juegos se reproducen solos en el sitio de la carátula. */
    var videos by mutableStateOf(true)

    /** Los vídeos que saltan solos suenan; a pantalla completa (X) suenan siempre. Con música puesta, nunca. */
    var videoSound by mutableStateOf(true)

    /** Tamaño del cartucho o disco en el escaparate: 0 pequeño, 1 intermedio, 2 grande. */
    var stageSize by mutableStateOf(2)

    /** Qué enseña el escaparate, aparte de la lista: carátula plana, caja en 3D o cartucho o disco. */
    var stageCovers by mutableStateOf(Covers.Media)

    /** Tamaño de los juegos de la lista cuando va en la segunda pantalla: 0 pequeño, 1 intermedio, 2 grande. */
    var listSize by mutableStateOf(2)

    /** El escaparate enseña el cartucho o disco, con su animación al abrir. */
    val stageMedia: Boolean get() = stageCovers == Covers.Media

    /** Tamaño de los juegos de la lista en la pantalla principal, también en consolas de una sola. */
    var gamesSize by mutableStateOf(2)

    /** Escala de la lista: cada pantalla tiene su propio tamaño. */
    val listScale: Float get() = LIST_SCALES[(if (listOnSecond) listSize else gamesSize).coerceIn(0, 2)]
    private val LIST_SCALES = floatArrayOf(0.72f, 0.86f, 1f)

    /** Segundos que espera el vídeo con la selección quieta antes de salir. */
    var videoDelay by mutableStateOf(2)

    /** El sistema no dejó abrir la segunda ventana en la otra pantalla: no se insiste. */
    var refused = false

    /** La segunda ventana ha llegado a abrirse en la otra pantalla alguna vez. */
    var placed = false
    /** La consola se durmió: la ventana de la otra pantalla, que se cierra al suspender, se deshace también al volver. */
    var slept = false

    /** Avisa cuando una pantalla se enciende, se apaga o cambia: al volver de la suspensión se reabre la segunda ventana. */
    fun watch(activity: MainActivity) {
        val manager = activity.getSystemService(DisplayManager::class.java)
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = changed()
            override fun onDisplayRemoved(displayId: Int) = changed()
            override fun onDisplayChanged(displayId: Int) = changed()
            private fun changed() {
                val current = main
                if (current !== activity) return manager.unregisterDisplayListener(this)
                if (current.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) current.displaysChanged()
            }
        }
        manager.registerDisplayListener(listener, android.os.Handler(android.os.Looper.getMainLooper()))
    }

    val listOnSecond: Boolean get() = mode == 2 && second != null

    fun displays(context: Context): List<Display> =
        context.getSystemService(DisplayManager::class.java).displays
            .filter { it.state != Display.STATE_OFF && it.flags and Display.FLAG_PRIVATE == 0 }
            .sortedBy { it.displayId }

    /** «1 · 1920×1080»: así se distinguen sin saber cuál está arriba en cada consola. */
    fun label(context: Context, def: SystemDef): String {
        val all = displays(context)
        val index = (gameScreen[def.id] ?: 0).coerceIn(0, (all.size - 1).coerceAtLeast(0))
        val size = android.graphics.Point()
        @Suppress("DEPRECATION")
        (all.getOrNull(index) ?: return "${index + 1}").getRealSize(size)
        return "${index + 1}  ·  ${size.x}×${size.y}"
    }

    /** Abre o cierra la segunda ventana según haya otra pantalla y lo elegido en ajustes. */
    fun sync(activity: MainActivity) {
        val other = displays(activity).firstOrNull { it.displayId != activity.displayId }
        available = other != null
        if (other == null || mode == 0) {
            second?.finish()
            return
        }
        if (second != null || refused) return
        runCatching {
            activity.startActivity(
                Intent(activity, SecondActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
                on(other.displayId),
            )
        }.onFailure { refused = true }
    }

    private fun on(display: Int): Bundle = ActivityOptions.makeBasic().setLaunchDisplayId(display).toBundle()

    /** Pantalla donde se abren los juegos de ese sistema, o null si solo hay una. */
    fun target(context: Context, def: SystemDef): Display? {
        val all = displays(context)
        return if (all.size < 2) null else all.getOrElse(screenOf(def)) { all[0] }
    }

    /** Dónde abrir un juego de ese sistema; sin segunda pantalla, donde diga Android. */
    fun gameOptions(context: Context, def: SystemDef): Bundle? {
        val target = target(context, def)?.displayId
        gameDisplay = target
        return target?.let { on(it) }
    }

    /** Para volver a traer al emulador ya abierto sin cambiarlo de pantalla. */
    fun sameScreen(): Bundle? = gameDisplay?.let { on(it) }

    /** La ventana de K'Os que tapa al juego: la que comparte pantalla con él. */
    fun home(app: Context): Intent {
        val onSecond = second?.let { it.displayId == gameDisplay } == true
        return Intent(app, if (onSecond) SecondActivity::class.java else MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}

@Suppress("DEPRECATION")
internal val ComponentActivity.displayId: Int get() = windowManager.defaultDisplay.displayId

/** Ventana de la otra pantalla. No tiene estado propio: pinta el de [MainActivity] y le pasa los botones. */
class SecondActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val main = Dual.main
        if (main == null || main.displayId == displayId) {
            // Solo cuenta como negativa del sistema si nunca llegó a abrirse en la otra pantalla; al
            // suspender la consola, Android la trae a la principal y aquí se cierra hasta que vuelva.
            Dual.refused = main != null && !Dual.placed
            finish()
            return
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        Dual.second = this
        Dual.placed = true
        val display = displayId
        var woke = 0L
        if (Dual.slept) {
            // Si la principal aún la está esperando, se adelanta la hora común y van las dos a la vez;
            // si ya empezó, esta se deshace por su cuenta.
            val soon = android.os.SystemClock.uptimeMillis() + WAKE_MS
            if (soon < main.ui.wake) main.ui.wake = soon else woke = soon
        }
        Dual.slept = false
        setContent { Rested(display) { if (Dual.mode == 2) KosApp(main.ui) else Stage(main.ui); Viewer(main.ui, display); Wake(maxOf(main.ui.wake, woke)) } }
    }

    override fun onResume() {
        super.onResume()
        Dual.main?.returned(displayId)
    }

    override fun onPause() {
        Dual.main?.covered(displayId)
        super.onPause()
    }

    override fun onDestroy() {
        if (Dual.second === this) Dual.second = null
        super.onDestroy()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean = Dual.main?.key(event) ?: super.dispatchKeyEvent(event)

    override fun dispatchTouchEvent(event: android.view.MotionEvent): Boolean = Dual.main?.touch(event) == true || super.dispatchTouchEvent(event)
}

/**
 * Con un juego en la otra pantalla, esta se atenúa a los pocos segundos y a los diez queda en
 * negro, que en una OLED es apagada; deja también de dibujar. Un botón o un toque la despiertan.
 */
@Composable
fun Rested(display: Int, content: @Composable () -> Unit) {
    val idle = Dual.playing.let { it != null && it != display }
    var level by remember { mutableStateOf(0) }
    val worker = remember { Dual.main?.scrapeWorker }
    val saving by remember { derivedStateOf { Dual.saver > 0 && (worker?.total ?: 0) > 0 } }
    val seen = remember { intArrayOf(Dual.wake) }
    LaunchedEffect(idle, saving, Dual.wake, Dual.black) {
        val woken = Dual.wake != seen[0]
        seen[0] = Dual.wake
        // En negro por la descarga, sigue así aunque termine, hasta que se toque algo: no se enciende sola.
        if (!woken && !idle && Dual.dozing && level == 2) return@LaunchedEffect
        if (Dual.black) {
            level = 2
            Dual.dozing = true
            return@LaunchedEffect
        }
        level = 0
        Dual.dozing = false
        if (!idle && !saving) return@LaunchedEffect
        delay(if (idle) 4000L else Dual.saver * 1000L)
        level = 1
        delay(6000)
        level = 2
        if (!idle) Dual.dozing = true
    }
    // Descargando no se duerme, que la pararía; con poca batería y sin enchufar, sí.
    val view = androidx.compose.ui.platform.LocalView.current
    LaunchedEffect(saving) {
        while (saving) {
            view.keepScreenOn = enoughPower(view.context)
            delay(120_000)
        }
        view.keepScreenOn = false
    }
    val dark by animateFloatAsState(if (level == 0) 0f else if (level == 1) 0.72f else 1f, tween(900), label = "rest")
    // Si ningún servicio de accesibilidad puede leer la pantalla, la interfaz no publica su árbol: con uno
    // cualquiera activo (el del menú en el juego, o el asistente que algunas consolas traen de fábrica, que
    // solo miran qué app está delante), Compose lo recorría entero varias veces por segundo al pasar juegos.
    val context = LocalContext.current
    val reader = remember {
        val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { it.capabilities and AccessibilityServiceInfo.CAPABILITY_CAN_RETRIEVE_WINDOW_CONTENT != 0 }.also { Reader.on = it }
    }
    Box(Modifier.fillMaxSize().background(Color.Black).then(if (reader) Modifier else Modifier.clearAndSetSemantics { })) {
        if (dark < 1f) content()
        if (dark > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dark)))
        if (!idle && level == 2 && display == Display.DEFAULT_DISPLAY) Progress(worker)
        if (idle || level > 0) Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { Dual.black = false; Dual.wake++ } })
    }
}

/** Por dónde va la descarga, muy tenue y cambiando de sitio cada medio minuto para no marcar la pantalla. */
@Composable
private fun Progress(worker: ScrapeWorker?) {
    if (worker == null || worker.total == 0) return
    var turn by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); turn++ } }
    val x = ((turn * 37 + 20) % 100) / 100f
    val y = ((turn * 61 + 45) % 100) / 100f
    Box(Modifier.fillMaxSize().padding(40.dp), contentAlignment = androidx.compose.ui.BiasAlignment(x * 2 - 1, y * 2 - 1)) {
        androidx.compose.foundation.text.BasicText(S.SCRAPE_RUNNING.s(worker.done, worker.total), style = text(TextSize.Small, color = Color(0xFF4A4A4A)))
    }
}

/** Enchufada o con más del 15 % de batería. */
private fun enoughPower(context: Context): Boolean {
    val battery = context.getSystemService(android.os.BatteryManager::class.java)
    return battery.isCharging || battery.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY) > 15
}

/** Cómo ocupa el vídeo su hueco: entero, llenándolo, lo que menos estropee, o solo una de sus dos mitades. */
enum class Fit { Inside, Fill, Auto, Top, Bottom }

/** Vídeo que toca en el hueco de la carátula, y si va sin sonido. */
data class Clip(val file: java.io.File, val quiet: Boolean)

/** Reproductores que esperan a los demás para empezar a la vez (las dos mitades de un vídeo de DS). */
private val waiting = ArrayList<android.media.MediaPlayer>()

/** Sin bucle ([FxSet.videos]), el vídeo de vista previa que ya se ha visto entero: no se repite y vuelve la carátula. */
private var playedOut by mutableStateOf<java.io.File?>(null)

/** Vídeos puestos ahora mismo: marcan el ritmo de los fotogramas, y [FrameWatch] no debe tomarlo por lentitud. */
internal val videosOn = java.util.concurrent.atomic.AtomicInteger()

/**
 * Vídeo del juego en bucle dentro de su hueco. Es invisible hasta que pinta su primer fotograma y
 * entonces se funde sobre lo que haya debajo: no se ve el hueco vacío mientras carga.
 * Con [together] > 1 espera a que estén listos tantos reproductores para arrancar sincronizados.
 * Con [once] (según el nivel visual, salvo en el visor) se ve una vez y avisa a [clipOf] para que vuelva la carátula.
 */
@Composable
internal fun Video(file: java.io.File, quiet: Boolean, fit: Fit = Fit.Inside, together: Int = 1, once: Boolean = Fx.videos != Amount.Full, onShown: () -> Unit = {}) {
    DisposableEffect(Unit) {
        videosOn.incrementAndGet()
        onDispose { videosOn.decrementAndGet() }
    }
    var aspect by remember(file) { mutableStateOf(4f / 3f) }
    var visible by remember(file) { mutableStateOf(false) }
    val alpha by animateFloatAsState(if (visible) 1f else 0f, tween(450), label = "video")
    // Al prepararse puede haber cambiado desde que se creó, y en marcha se aplica al momento.
    val mute by rememberUpdatedState(quiet)
    val single by rememberUpdatedState(once)
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds(), contentAlignment = Alignment.Center) {
        val sw = constraints.maxWidth.toFloat()
        val sh = constraints.maxHeight.toFloat()
        val half = fit == Fit.Top || fit == Fit.Bottom
        // Lo que tiene que caber en el hueco: el vídeo, o media altura suya.
        val shape = if (half) aspect * 2 else aspect
        val slot = sw / sh
        val fill = fit == Fit.Fill || (fit == Fit.Auto && min(shape / slot, slot / shape) > 0.7f)
        val byWidth = (shape > slot) != fill
        val w = if (byWidth) sw else sh * shape
        val part = if (byWidth) sw / shape else sh
        val h = if (half) part * 2 else part
        val shift = if (fit == Fit.Top) part / 2 else if (fit == Fit.Bottom) -part / 2 else 0f
        val density = LocalDensity.current
        // De una mitad solo se ve su parte: el resto del hueco queda en negro, sin asomar la otra mitad.
        val frame = with(density) { if (half) Modifier.requiredSize(w.toDp(), part.toDp()).clipToBounds() else Modifier }
        Box(frame, contentAlignment = Alignment.Center) {
        AndroidView(
            modifier = with(density) { Modifier.offset(y = shift.toDp()).requiredSize(w.toDp(), h.toDp()) },
            factory = { context ->
                val player = android.media.MediaPlayer()
                android.view.TextureView(context).apply {
                    tag = player
                    this.alpha = 0f
                    surfaceTextureListener = object : android.view.TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(texture: android.graphics.SurfaceTexture, width: Int, height: Int) {
                            runCatching {
                                player.setSurface(android.view.Surface(texture))
                                player.setDataSource(file.path)
                                player.isLooping = !once
                                // Una vez visto vuelve la carátula: en bucle tenía la tele pintando sin parar.
                                player.setOnCompletionListener { if (single) playedOut = file }
                                if (mute) player.setVolume(0f, 0f)
                                player.setOnPreparedListener {
                                    if (it.videoWidth > 0 && it.videoHeight > 0) aspect = it.videoWidth.toFloat() / it.videoHeight
                                    waiting += it
                                    if (waiting.size >= together) {
                                        waiting.forEach { ready -> runCatching { ready.start() } }
                                        waiting.clear()
                                    }
                                }
                                player.setOnInfoListener { _, what, _ ->
                                    if (what == android.media.MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                                        visible = true
                                        onShown()
                                    }
                                    false
                                }
                                player.setOnErrorListener { _, _, _ -> true }
                                player.prepareAsync()
                            }
                        }

                        override fun onSurfaceTextureSizeChanged(texture: android.graphics.SurfaceTexture, width: Int, height: Int) = Unit
                        override fun onSurfaceTextureUpdated(texture: android.graphics.SurfaceTexture) = Unit
                        override fun onSurfaceTextureDestroyed(texture: android.graphics.SurfaceTexture): Boolean {
                            waiting -= player
                            runCatching { player.release() }
                            return true
                        }
                    }
                }
            },
            update = {
                it.alpha = alpha
                val volume = if (quiet) 0f else 1f
                (it.tag as? android.media.MediaPlayer)?.let { player -> runCatching { player.setVolume(volume, volume); player.isLooping = !once } }
            },
            onRelease = {
                (it.tag as? android.media.MediaPlayer)?.let { player ->
                    waiting -= player
                    runCatching { player.release() }
                }
            },
        )
        }
    }
}

/**
 * El vídeo del juego elegido, a los segundos elegidos en ajustes de quedarse quieta la selección: antes se ve su
 * carátula, cartucho o disco. Null mientras no toca.
 */
@Composable
internal fun clipOf(ui: UiState, game: Game, on: Boolean): Clip? {
    // Con la ficha (X) abierta encima, el vídeo de detrás se para.
    val video = game.video.takeIf { on && Dual.videos && !ui.resting && ui.viewer == null && ui.details == null }
    // Por su archivo: si le llega una carátula mientras se ve, el vídeo sigue.
    var ready by remember(game.file) { mutableStateOf(false) }
    LaunchedEffect(game.file, video, Dual.videoDelay) {
        ready = false
        if (video != null) {
            // Al volver a elegirlo se puede ver otra vez.
            if (playedOut == video) playedOut = null
            delay(Dual.videoDelay * 1000L)
            ready = true
        }
    }
    return if (ready && video != null && playedOut != video) Clip(video, ui.music.playing || !Dual.videoSound) else null
}

/**
 * Visor a pantalla completa del vídeo del juego (o de su carátula si no tiene). Con dos pantallas
 * sale en la principal; un vídeo vertical de dos pantallas, como los de DS, se reparte: la mitad
 * de arriba en la pantalla de arriba y la de abajo en la otra.
 */
@Composable
fun Viewer(ui: UiState, display: Int) {
    val game = ui.viewer ?: return
    val two = Dual.second != null
    val first = !two || display == Display.DEFAULT_DISPLAY
    val video = game.video
    val split = two && video != null && ui.viewerSplit
    if (!first && !split) return
    Box(Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) { detectTapGestures { ui.viewer = null } }, contentAlignment = Alignment.Center) {
        when {
            video != null && split -> Video(video, quiet = !first || ui.music.playing, fit = if (first) Fit.Top else Fit.Bottom, together = 2, once = false)
            video != null -> Video(video, quiet = ui.music.playing, once = false)
            game.cover != null -> coil.compose.AsyncImage(
                model = game.cover, imageLoader = imageLoader(androidx.compose.ui.platform.LocalContext.current), contentDescription = game.title,
                contentScale = androidx.compose.ui.layout.ContentScale.Fit, modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** Lo que tarda el escaparate en cambiar de cartucho cuando la selección se queda quieta. */
internal const val SETTLE_MILLIS = 140L

/** Escaparate: el juego elegido con su cartucho o disco en grande, o el sistema si aún no se ha entrado. */
@Composable
fun Stage(ui: UiState) {
    val system = ui.current
    val accent = ui.face?.let { colorOf(it) } ?: Muted
    BoxWithConstraints(Modifier.fillMaxSize().then(backdrop(ui.face))) {
        if (system == null || ui.intro) return@BoxWithConstraints
        val scale = min(constraints.maxHeight / 540f, constraints.maxWidth / 620f)
        val wide = constraints.maxWidth / scale
        val spot = remember { Spot().also { Curtain.stage = it } }
        CompositionLocalProvider(LocalDensity provides Density(scale, LocalDensity.current.fontScale), LocalSpot provides spot, LocalLogos provides { ui.arts[artKey(CardStyle.Logo, it)] }) {
            val launch = ui.launching || Dual.playing != null
            Column(
                Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = if (ui.screen == Screen.Games) 14.dp else 22.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val recent = ui.recentGame.takeIf { ui.screen == Screen.Recent }
                if (recent != null) {
                    // En los recientes la lista lleva la foto; aquí, el cartucho o la carátula del juego.
                    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        val home = recent.home ?: system.def
                        val side = min(maxWidth.value, maxHeight.value / if (Dual.stageMedia) mediaHeight(home, recent) else 1f).coerceAtMost(390f).dp
                        Cover(recent, accent, side, media = home.takeIf { Dual.stageMedia }, chosen = true, tilt = true, box = home.takeIf { Dual.stageCovers.boxed }, look = Dual.stageCovers)
                    }
                    BasicText(recent.title, style = text(TextSize.Title, FontWeight.Bold, align = TextAlign.Center), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    return@Column
                }
                if (ui.screen != Screen.Games) {
                    // Lo que no enseñan ya las tarjetas: la consola, o su mando si las tarjetas son de consolas.
                    // En Realista las portátiles ya son la consola: se enseña esa misma imagen en grande, no su dibujo plano.
                    val first = when { ui.cards == CardStyle.Real && isHandheld(system.def) -> CardStyle.Real; ui.cards == CardStyle.Console -> CardStyle.Controller; else -> CardStyle.Console }
                    val style = listOf(first, CardStyle.Console, CardStyle.Controller).firstOrNull { ui.arts[artKey(it, system.def)] != null }
                    // Con las tarjetas realistas, la portátil que tiene caja enseña la caja: la consola ya está arriba.
                    val box = ui.arts[boxKey(system.def)].takeIf { ui.cards == CardStyle.Real }
                    if (style != null) {
                        // Imagen quieta: aura ceñida que levita, con pop y brillo al cambiar (se para sola unos segundos tras la última pulsación).
                        val id = system.def.id
                        val halo = vfxFocus(true, accent, floatDp = 6f, glowScale = 0.55f, key = id).then(vfxShine(true, key = id))
                        SystemArt(box ?: ui.arts.getValue(artKey(style, system.def)), system.def, if (box != null) CardStyle.Real else style, Modifier.weight(1f).size(min(wide - 56f, 400f).dp).onSizeChanged { Dual.artSide = minOf(it.width, it.height) }.then(halo))
                        Spacer(Modifier.height(10.dp))
                    }
                    BasicText(system.def.name, style = text(if (style != null) 28 else 40, FontWeight.Bold, align = TextAlign.Center), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(Space.S2))
                    BasicText(countOf(ui, system), style = text(TextSize.Head, color = Muted, align = TextAlign.Center))
                    return@Column
                }
                val games = ui.games(system)
                val index = ui.indexOf(system)
                // Un filtro puede dejar la lista sin juegos: el escaparate se queda con el fondo.
                val game = games.getOrNull(index) ?: return@Column
                GamesHeader(system.def.name.uppercase(), "${index + 1} / ${games.size}", "", accent)
                Spacer(Modifier.height(Space.S2))
                // Al pasar juegos deprisa el cartucho espera a que la selección pare: montarlo, con su etiqueta
                // y su vaivén, en cada paso hacía ir a tirones la lista de la otra pantalla. Al abrir no espera.
                var settled by remember(system.def.id) { mutableStateOf(game) }
                LaunchedEffect(game) { delay(SETTLE_MILLIS); settled = game }
                val shown = if (launch) game else settled
                // En grande el soporte llena el hueco que dejan los textos: a lo ancho si es apaisado y a lo alto si no.
                // Su vídeo sale donde la carátula a los dos segundos de quedarse quieta la selección.
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val home = shown.home ?: system.def
                    val big = min(maxWidth.value, maxHeight.value / if (Dual.stageMedia) mediaHeight(home, shown) else 1f)
                    val small = min(390f, wide - 56f)
                    val side = when (Dual.stageSize) { 0 -> small; 1 -> (small + big) / 2; else -> big }.dp
                    // Sin aura de fondo (teñía toda la pantalla): solo un brillo al cambiar de cartucho, sin transformar (Insert lee su posición).
                    Box(Modifier.wrapContentSize(unbounded = true).then(vfxShine(!launch, key = shown.file))) {
                        // El escaparate tiene su propio ajuste: cartucho o disco, caja en 3D o carátula plana.
                        Cover(
                            shown, accent, side, media = home.takeIf { Dual.stageMedia }, launch = launch, video = clipOf(ui, shown, !launch),
                            chosen = true, tilt = true, box = home.takeIf { Dual.stageCovers.boxed }, look = Dual.stageCovers,
                        )
                    }
                }
                Spacer(Modifier.height(Space.S2))
                BasicText(
                    favTitle(game.title, ui.isFavorite(system, game)),
                    style = text(TextSize.Title, FontWeight.Bold, align = TextAlign.Center), maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            if (ui.screen == Screen.Games) {
                ui.games(system).getOrNull(ui.indexOf(system))?.takeIf { Dual.stageMedia && (it.media != null || hasMedia(it.home ?: system.def)) }?.let {
                    Insert(it.home ?: system.def, it, accent, spot, launch, tilted = true, under = Curtain.up)
                }
            }
        }
    }
}
