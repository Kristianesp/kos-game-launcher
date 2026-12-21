package com.kos.app

import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.content.Context
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.Point
import android.os.Environment
import android.view.WindowManager
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.min

/** Juego abierto desde K'Os: lo comparten el lanzador, el servicio de botones y el menú. */
object Session {
    var system: SystemDef? = null
    var game: Game? = null

    /** Paquete del emulador que se abrió. */
    var pkg: String? = null

    /** Hay un juego abierto y K'Os no ha vuelto a estar delante. */
    var inGame = false
    var launcherVisible = false

    /** Última app que se puso delante, según el servicio. */
    var foreground: String? = null

    /** Emuladores que ya se han abierto desde K'Os y pueden seguir detrás con su juego. */
    val opened = HashSet<String>()

    /** Ventanas, además de su pantalla, que ha enseñado el emulador desde que se le mandó abrir el juego: por su clase. */
    val boxes = HashSet<String>()
    var menu: MenuActivity? = null

    /** Al volver al lanzador: emulador que hay que cerrar y si después se reabre el juego. */
    var closing: String? = null
    var relaunch = false

    /** Se volvió al lanzador sin cerrar RetroArch, que puede seguir abierto detrás con su juego. */
    var suspended = false

    /** Emuladores que se dejaron detrás sin cerrar, quizá con una partida sin guardar: no se cierran para hacer sitio. */
    val left = HashSet<String>()

    /** Se deja el juego abierto, si lo hay y no se está cerrando, para volver a K'Os o abrir otro. */
    fun leave() {
        if (inGame && closing == null) pkg?.let { left += it }
    }

    /** Cuándo se abrió el juego, para distinguir lo que RetroArch haya escrito después. */
    var startedAt = 0L

    var service: GameKeys? = null

    /** Imagen con la que está corriendo el juego, para saber qué ha cambiado en el menú. */
    var filter = Filter.None
    var frame = Frame.Original

    /** El juego corre acelerado. Cada arranque empieza a velocidad normal. */
    var turbo = false

    /** Se está guardando la partida para reiniciar: el combo no debe abrir otro menú. */
    var busy = false

    /** El próximo arranque debe cargar el estado automático que dejó [keepState]. */
    var resume = false

    /** El próximo arranque es desde el principio, aunque haya dónde seguir: se ha pedido reiniciar. */
    var fresh = false

    /** Este proceso ya ha visto o recuperado el menú: si falta después, lo ha quitado la persona. */
    var keysChecked = false
}

fun gameKeysEnabled(context: Context): Boolean =
    Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        .split(':').any { it.startsWith(context.packageName + "/") }

/** Es una tele (Android TV o Google TV). */
fun isTelevision(context: Context): Boolean =
    context.getSystemService(android.app.UiModeManager::class.java)?.currentModeType == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION ||
        context.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK)

/** La lista de servicios de accesibilidad de Android con [service] añadido, sin quitar los demás. */
fun withService(enabled: String?, service: String): String =
    (enabled.orEmpty().split(':').filter { it.isNotBlank() && it != "null" } + service).distinct().joinToString(":")

/**
 * Activa el menú sin pasar por los ajustes de Android. Solo con el permiso que se concede por ADB; sin él
 * no hace nada. Es la única vía en consolas cuya pantalla de accesibilidad no enseña las apps instaladas.
 */
fun enableGameKeys(context: Context): Boolean {
    if (context.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return false
    return runCatching {
        val resolver = context.contentResolver
        val service = android.content.ComponentName(context, GameKeys::class.java).flattenToString()
        val enabled = Settings.Secure.getString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        Settings.Secure.putString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, withService(enabled, service))
        Settings.Secure.putInt(resolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
        gameKeysEnabled(context)
    }.getOrDefault(false)
}

/** Si el proceso anterior acabó con un cierre forzado, que es cuando Android desactiva el servicio. */
fun wasForceStopped(context: Context): Boolean =
    android.os.Build.VERSION.SDK_INT >= 30 && runCatching {
        context.getSystemService(android.app.ActivityManager::class.java)
            .getHistoricalProcessExitReasons(context.packageName, 0, 1)
            .firstOrNull()?.reason == android.app.ApplicationExitInfo.REASON_USER_REQUESTED
    }.getOrDefault(false)

/** Vuelve al lanzador cerrando el juego; si se pide, el lanzador lo reabre, con [fresh] desde el principio. */
fun exitGame(context: Context, relaunch: Boolean = false, fresh: Boolean = false) {
    if (Session.closing != null) return
    Session.closing = Session.pkg
    Session.relaunch = relaunch
    Session.fresh = fresh
    val app = context.applicationContext
    val def = Session.system
    val game = Session.game
    if (def?.active !is Launch.RetroArch) {
        app.startActivity(Dual.home(app))
        Session.menu?.finish()
        return
    }
    // RetroArch solo se deja cerrar estando delante: primero se quita el menú y luego se le cierra.
    Session.menu?.finish()
    scope.launch {
        delay(RETROARCH_FRONT_MS)
        closeRetroArch(app, def, game)
        app.startActivity(Dual.home(app))
    }
}

/**
 * Cierra el RetroArch que está delante, abierto con [game]. Se le pide que salga él, con
 * dos toques en su zona: así guarda antes la partida. Si no puede ser, se le cierra desde fuera.
 */
suspend fun closeRetroArch(context: Context, def: SystemDef?, game: Game?) {
    val service = Session.service
    // Los toques del servicio solo van a la pantalla principal.
    val main = (Dual.gameDisplay ?: android.view.Display.DEFAULT_DISPLAY) == android.view.Display.DEFAULT_DISPLAY
    if (service != null && main && def != null && game != null && withContext(Dispatchers.IO) { hasTouchZones(def, game) }) {
        val before = withContext(Dispatchers.IO) { closedAt(game) }
        repeat(EXIT_TRIES) {
            service.tap(TOUCH_EXIT, twice = true)
            // La nota de lo jugado es lo último que escribe, ya con la partida guardada.
            repeat(EXIT_WAIT_MS / 50) {
                delay(50)
                if (withContext(Dispatchers.IO) { closedAt(game) } != before) return delay(RETROARCH_GONE_MS)
            }
        }
    }
    quitRetroArch(context)
    delay(RETROARCH_QUIT_MS)
}

private val scope = MainScope()

/**
 * RetroArch cerró el juego por su cuenta (con su combinación de salir, sin el menú de K'Os): al
 * hacerlo anota lo jugado en «playlists/logs», y esa nota es posterior a cuando se abrió. Si en
 * cambio se le dejó detrás con el botón de inicio, no hay nota y sigue abierto.
 */
fun closedItself(): Boolean = Session.game?.let { closedAt(it) >= Session.startedAt } == true

/** Cuándo cerró RetroArch ese juego por última vez; 0 si no consta. */
internal fun closedAt(game: Game): Long {
    val name = game.file.nameWithoutExtension + ".lrtl"
    val logs = File(Environment.getExternalStorageDirectory(), "RetroArch/playlists/logs")
    return logs.listFiles { file -> file.isDirectory }.orEmpty().maxOfOrNull { File(it, name).lastModified() } ?: 0L
}

private val STATES get() = File(Environment.getExternalStorageDirectory(), "RetroArch/states")
private val SAVES get() = File(Environment.getExternalStorageDirectory(), "RetroArch/saves")

/**
 * El estado automático de [game] es más viejo que su guardado: se jugó después sin que RetroArch llegara a cerrarse
 * bien (la consola se apagó, Android lo quitó de la memoria). Cargarlo haría perder lo guardado dentro del juego.
 */
fun staleState(def: SystemDef, game: Game): Boolean {
    val name = game.file.nameWithoutExtension
    val core = (def.active as? Launch.RetroArch)?.let { coreFolder(it.core) }
    fun dirs(root: File) = listOfNotNull(root, core?.let { File(root, it) })
    val state = dirs(STATES).maxOf { File(it, "$name.state.auto").lastModified() }
    val saved = dirs(SAVES).maxOf { dir -> SAVE_TYPES.maxOf { File(dir, "$name.$it").lastModified() } }
    return isStale(state, saved)
}

/** Foto que RetroArch dejó con el estado automático, la más nueva; sin el estado no vale. */
internal fun snapFile(def: SystemDef, game: Game): File? {
    val core = (def.active as? Launch.RetroArch ?: return null).let { coreFolder(it.core) }
    val name = game.file.nameWithoutExtension + ".state.auto"
    return listOfNotNull(STATES, core?.let { File(STATES, it) })
        .filter { File(it, name).exists() }.map { File(it, "$name.png") }.filter { it.length() > BLANK_BYTES }.maxByOrNull { it.lastModified() }
}

/** Una foto de un solo color (un fundido a negro) ocupa menos que esto: es mejor enseñar la carátula. */
private const val BLANK_BYTES = 600L

/** Al cerrarse, RetroArch escribe el guardado justo después del estado: esa diferencia no cuenta. Sin estado es 0. */
internal fun isStale(state: Long, saved: Long): Boolean = state > 0 && saved > state + 10_000

private val SAVE_TYPES = listOf("srm", "sav", "mcr", "mcd", "eep", "sra", "fla")

/** Dónde puede guardar RetroArch el estado del juego: en su carpeta de estados o en la del núcleo. */
private fun stateFiles(game: Game): List<File> {
    val name = game.file.nameWithoutExtension + ".state"
    return listOf(File(STATES, name)) + STATES.listFiles { file -> file.isDirectory }.orEmpty().map { File(it, name) }
}

private fun stamp(file: File) = file.lastModified() to file.length()

/** Toca por orden zonas de la capa invisible de RetroArch, una vez quitado el menú de encima. */
private fun touch(spots: List<Pair<Float, Float>>) {
    Session.menu?.finish()
    val handler = Handler(Looper.getMainLooper())
    spots.forEachIndexed { index, spot ->
        handler.postDelayed({ Session.service?.tap(spot) }, RETROARCH_FRONT_MS + index * NEXT_TAP_MS)
    }
}

/**
 * Guarda la partida para que sobreviva al reinicio: pide a RetroArch un guardado rápido, lo pasa a
 * su estado «automático» (el que carga solo al abrir) y deja la ranura del jugador como estaba.
 * Devuelve el archivo automático, o null si RetroArch no llegó a guardar.
 */
private suspend fun keepState(game: Game, service: GameKeys): File? = withContext(Dispatchers.IO) {
    val files = stateFiles(game)
    val before = files.associateWith(::stamp)
    val backups = files.filter { it.exists() }.associateWith { File(it.path + BACKUP) }
    try {
        backups.forEach { (file, backup) -> file.copyTo(backup, overwrite = true) }
        withContext(Dispatchers.Main) { Session.menu?.finish() }
        delay(RETROARCH_FRONT_MS)
        service.tap(TOUCH_SAVE)
        var saved: File? = null
        for (attempt in 1..30) {
            delay(100)
            saved = files.firstOrNull { it.length() > 0 && stamp(it) != before[it] } ?: continue
            break
        }
        val state = saved ?: return@withContext null
        // Se espera a que RetroArch termine de escribirlo.
        var size = -1L
        while (size != state.length()) { size = state.length(); delay(120) }
        val auto = File(state.path + ".auto")
        if (auto.exists()) auto.copyTo(File(auto.path + BACKUP), overwrite = true)
        state.copyTo(auto, overwrite = true)
        backups[state]?.copyTo(state, overwrite = true) ?: state.delete()
        // Si la ranura estaba vacía, tampoco debe quedar la foto de este guardado.
        if (!state.exists()) File(state.path + ".png").delete()
        auto
    } finally {
        backups.values.forEach { it.delete() }
    }
}

/** Retira el estado automático de [keepState] si sigue siendo el nuestro y repone el que hubiera. */
fun cleanKeptState(context: Context) {
    val prefs = context.getSharedPreferences("kos", Context.MODE_PRIVATE)
    val saved = prefs.getString("kept_state", null)?.split('|') ?: return
    prefs.edit().remove("kept_state").apply()
    runCatching {
        val auto = File(saved[0])
        val backup = File(auto.path + BACKUP)
        if (auto.exists() && auto.lastModified().toString() == saved[1]) auto.delete()
        if (backup.exists() && !auto.exists()) backup.renameTo(auto) else backup.delete()
    }
}

/** Reabre el juego con la imagen nueva; en RetroArch, donde estaba, si se pudo guardar la partida. */
fun applyChanges(context: Context) {
    val game = Session.game
    val service = Session.service
    if (Session.system?.active !is Launch.RetroArch || game == null || service == null) return exitGame(context, relaunch = true)
    if (Session.busy || Session.closing != null) return
    Session.busy = true
    val app = context.applicationContext
    scope.launch {
        // Si queda un estado automático nuestro de un cambio anterior, no debe tomarse por uno del jugador.
        withContext(Dispatchers.IO) { cleanKeptState(app) }
        val auto = runCatching { keepState(game, service) }.getOrNull()
        if (auto != null) {
            app.getSharedPreferences("kos", Context.MODE_PRIVATE).edit().putString("kept_state", "${auto.path}|${auto.lastModified()}").apply()
            Session.resume = true
        }
        Session.busy = false
        exitGame(app, relaunch = true)
    }
}

/**
 * Servicio de accesibilidad: es la única forma de que una app normal vea los botones mientras un
 * emulador independiente está delante. Solo mira SELECT y START, nunca se queda con la pulsación y no lee la pantalla.
 */
class GameKeys : AccessibilityService() {
    private val held = HashSet<Int>()
    private val handler = Handler(Looper.getMainLooper())

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg != "com.android.systemui") Session.foreground = pkg
        // Un cuadro o su ventana en la otra pantalla; la clase puede venir ofuscada, pero son distintas.
        val name = event.className?.toString() ?: return
        playing(pkg, name)
        if (pkg == Session.pkg && !name.endsWith("Activity") && !name.startsWith("android.widget.") && !name.startsWith("android.view.")) Session.boxes += name
    }

    /**
     * El tiempo jugado se para con otra app delante y sigue al volver el juego. Solo cuentan las pantallas: un teclado o un
     * cuadro no tapan el juego. Con dos pantallas no se sabe en cuál se ha abierto la otra app, y no se para.
     */
    private fun playing(pkg: String, name: String) {
        val game = Session.pkg ?: return
        if (!Session.inGame || Dual.available || pkg == "com.android.systemui") return
        if (pkg == game) PlayClock.of(this).back()
        else if (pkg != packageName && runCatching { packageManager.getActivityInfo(android.content.ComponentName(pkg, name), 0) }.isSuccess) PlayClock.of(this).away()
    }

    override fun onInterrupt() = Unit

    override fun onServiceConnected() {
        Session.service = this
        // Sin agrupar: de dos ventanas seguidas solo llegaría la última, y se perdería la pregunta del emulador.
        serviceInfo = serviceInfo?.apply { notificationTimeout = 0 }
    }

    override fun onDestroy() {
        if (Session.service === this) Session.service = null
        Curtain.drop()
        super.onDestroy()
    }

    /** Toque en un punto dado en fracción de pantalla; solo se usa sobre la capa invisible de RetroArch. */
    fun tap(spot: Pair<Float, Float>, twice: Boolean = false): Boolean {
        val size = Point()
        @Suppress("DEPRECATION")
        getSystemService(WindowManager::class.java).defaultDisplay.getRealSize(size)
        val x = size.x * spot.first
        val y = size.y * spot.second
        val path = Path().apply { moveTo(x, y); lineTo(x, y) }
        val gesture = GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, TAP_MS))
        if (twice) gesture.addStroke(GestureDescription.StrokeDescription(path, TAP_MS * 2, TAP_MS))
        return dispatchGesture(gesture.build(), null, null)
    }

    /** Pulsa el botón de aceptar de un cuadro de Android de una línea, centrado: va abajo a la derecha. */
    fun accept(): Boolean {
        val size = Point()
        @Suppress("DEPRECATION")
        getSystemService(WindowManager::class.java).defaultDisplay.getRealSize(size)
        val dp = resources.displayMetrics.density
        return tap((size.x * 0.825f - 68 * dp) / size.x to (size.y * 0.5f + 49 * dp) / size.y)
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        if (code != KeyEvent.KEYCODE_BUTTON_SELECT && code != KeyEvent.KEYCODE_BUTTON_START) return false
        if (event.action == KeyEvent.ACTION_UP) {
            held -= code
        } else if (event.action == KeyEvent.ACTION_DOWN && held.add(code) && held.size == 2) {
            combo()
        }
        return false
    }

    /** Los dos botones a la vez abren el menú; si se siguen manteniendo, se sale del juego sin más. */
    private fun combo() {
        val pkg = Session.pkg ?: return
        val front = Session.foreground
        if (!Session.inGame || Session.launcherVisible || Session.menu != null || Session.closing != null || Session.busy) return
        // El motor integrado ve él mismo los botones y sale con ellos.
        if (Session.system?.active is Launch.Builtin) return
        if (front != null && front != pkg && front != packageName) return
        startActivity(Intent(this, MenuActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        handler.postDelayed({ if (held.size == 2 && Session.inGame && !Session.launcherVisible) exitGame(this) }, HOLD_TO_EXIT_MS)
    }

    private companion object {
        const val HOLD_TO_EXIT_MS = 1200L
        const val TAP_MS = 80L
    }
}

/** Tapa del todo un momento la app de debajo, en negro, para que pase por la parada y siga como al volver a ella. */
class NudgeActivity : android.app.Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.postDelayed({ finish() }, NUDGE_MS)
    }
}

internal const val NUDGE_MS = 500L

private const val RETROARCH_FRONT_MS = 400L
private const val RETROARCH_QUIT_MS = 500L

/** Lo que se espera a que RetroArch guarde y salga; si el toque se perdió, se repite. */
private const val EXIT_WAIT_MS = 1500
private const val EXIT_TRIES = 2
private const val RETROARCH_GONE_MS = 100L

/** Entre dos toques seguidos: uno nuevo cancela el que aún no ha terminado. */
private const val NEXT_TAP_MS = 250L
private const val BACKUP = ".kos"

private enum class MenuRow { Continue, Save, Load, Turbo, Filter, Framing, Restart, Exit }

/** Fila del menú en el juego ya escrita: su nombre y, si se cambia con ← →, su valor. */
internal class MenuLine(val name: String, val value: String? = null, val arrows: Boolean = true)

/** Ancho del menú en el juego. */
internal val MENU_WIDTH = 430.dp

/** Velo sobre el juego y escala del menú según la pantalla; con muchas filas, algo más pequeño. */
@androidx.compose.runtime.Composable
internal fun MenuScreen(rows: Int, width: Dp = MENU_WIDTH, content: @androidx.compose.runtime.Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.66f)), contentAlignment = Alignment.Center) {
        val scale = min(constraints.maxHeight / (if (rows > 7) 600f else 540f), constraints.maxWidth / (width.value + 190f))
        CompositionLocalProvider(LocalDensity provides Density(scale, LocalDensity.current.fontScale)) { content() }
    }
}

/** Panel del menú en el juego: título, filas con la elegida resaltada, nota opcional y leyendas. */
@androidx.compose.runtime.Composable
internal fun MenuPanel(title: String, accent: Color, lines: List<MenuLine>, selected: Int, note: String?, hints: List<String>, width: Dp = MENU_WIDTH) {
    // Panel oscuro de siempre; con el tema claro, claro (su texto es oscuro) y en Pop, el del tema.
    val panel = if (skin.light || skin.vivid) Panel else Color(0xFF1B1D24)
    // Entrada finita (200 ms): escala 0.94 a 1 y opacidad 0 a 1; sin transiciones no hay capa.
    val moves = Fx.motion != Amount.Off
    val enter = remember { Animatable(if (moves) 0f else 1f) }
    if (moves) LaunchedEffect(Unit) { enter.animateTo(1f, pace(200)) }
    val entrance = if (moves) Modifier.graphicsLayer {
        val t = enter.value
        alpha = t
        scaleX = 0.94f + 0.06f * t
        scaleY = 0.94f + 0.06f * t
    } else Modifier
    val shape = RoundedCornerShape(Radius.Panel)
    Column(
        Modifier.then(entrance).width(width).clip(shape)
            .background(panel)
            .background(Brush.verticalGradient(listOf(lerp(panel, accent, wash(0.16f, accent)), panel)))
            .border(1.dp, (if (skin.light) Color.Black else Color.White).copy(alpha = 0.10f), shape)
            .padding(horizontal = 26.dp, vertical = Space.S6),
    ) {
        BasicText(
            title.uppercase(),
            style = text(TextSize.Body, FontWeight.Bold, Muted).copy(letterSpacing = 3.sp), maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(Space.S4))
        lines.forEachIndexed { index, line ->
            val active = index == selected
            val value = line.value
            Row(
                Modifier
                    .fillMaxWidth()
                    .spoken(active, name = { listOfNotNull(line.name, value).joinToString(", ") })
                    .selectedRow(active, panel, accent, RoundedCornerShape(Radius.Row))
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(line.name, style = text(TextSize.Head, FontWeight.Bold), modifier = Modifier.weight(1f))
                if (value != null) BasicText(
                    if (active && line.arrows) "‹  $value  ›" else value,
                    style = text(TextSize.Row, color = if (active) Paper else Muted),
                    modifier = Modifier.padding(start = Space.S3).widthIn(max = width * 0.5f).valuePulse(active, value, TransformOrigin(1f, 0.5f)),
                )
            }
        }
        if (note != null) {
            Spacer(Modifier.height(Space.S2))
            BasicText(note, style = text(TextSize.Small, color = Muted), modifier = Modifier.padding(horizontal = 14.dp))
        }
        Spacer(Modifier.height(18.dp))
        hints.forEach { Hints(it, accent = accent) }
    }
}

/** Menú translúcido sobre el juego. Al abrirse, el emulador queda en pausa por perder el foco. */
class MenuActivity : ComponentActivity() {
    private val prefs by lazy { getSharedPreferences("kos", MODE_PRIVATE) }
    private var rows by mutableStateOf(listOf(MenuRow.Continue, MenuRow.Exit))
    private var selected by mutableStateOf(0)
    private var filter by mutableStateOf(Filter.None)
    private var frame by mutableStateOf(Frame.Original)
    private var turbo by mutableStateOf(Session.turbo)

    /** La imagen elegida no es la que está en pantalla; [live] si se puede cambiar sin reabrir el juego. */
    private val changed get() = filter != Session.filter || frame != Session.frame
    private val live get() = Session.service != null && Session.system?.let { canLive(it, frame, Session.frame) } == true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Session.menu = this
        androidx.core.view.WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        if (I18n.choice == null) I18n.choice = Lang.entries.getOrNull(prefs.getInt("lang", -1))
        loadFx(this, prefs)
        // El tema, por si el proceso se ha recreado mientras se jugaba.
        // Con el lanzador vivo ya están puestos, y puede haber un fondo a medio elegir en la otra pantalla.
        if (Dual.main == null) loadSkin(prefs)
        val def = Session.system
        if (def != null && Session.game != null) {
            filter = Filter.entries.getOrElse(prefs.getInt("filter_${def.id}", 0)) { Filter.None }.takeIf { it in filtersFor(def) } ?: Filter.None
            frame = Frame.entries.getOrElse(prefs.getInt("frame_${def.id}", 0)) { Frame.Original }.takeIf { it in framesFor(def) } ?: Frame.Original
            val states = def.active is Launch.RetroArch && Session.service != null
            rows = listOfNotNull(
                MenuRow.Continue,
                MenuRow.Save.takeIf { states },
                MenuRow.Load.takeIf { states },
                MenuRow.Turbo.takeIf { states },
                MenuRow.Filter.takeIf { filtersFor(def).size > 1 },
                MenuRow.Framing.takeIf { framesFor(def).size > 1 },
                MenuRow.Restart,
                MenuRow.Exit,
            )
        }
        setContent { MenuScreen(rows.size) { Panel() } }
    }

    override fun onDestroy() {
        if (Session.menu === this) Session.menu = null
        super.onDestroy()
    }

    @androidx.compose.runtime.Composable
    private fun Panel() {
        val accent = Session.system?.let { colorOf(it) } ?: Muted
        val lines = rows.map { row ->
            val name = when (row) {
                MenuRow.Continue -> S.MENU_CONTINUE.s
                MenuRow.Save -> S.MENU_SAVE.s
                MenuRow.Load -> S.MENU_LOAD.s
                MenuRow.Turbo -> "Turbo"
                MenuRow.Filter -> S.FILTER.s
                MenuRow.Framing -> S.FRAMING.s
                MenuRow.Restart -> if (changed && !live) S.MENU_APPLY.s else S.MENU_RESTART.s
                MenuRow.Exit -> S.MENU_EXIT.s
            }
            val value = when (row) {
                MenuRow.Turbo -> "×${if (turbo) TURBO_SPEED else 1}"
                MenuRow.Filter -> filter.label
                MenuRow.Framing -> frame.label
                else -> null
            }
            MenuLine(name, value)
        }
        MenuPanel(
            title = Session.game?.title ?: "K'Os",
            accent = accent,
            lines = lines,
            selected = selected,
            note = if (changed) (if (live) S.MENU_LIVE else S.MENU_CHANGES).s else null,
            hints = listOfNotNull(S.HINTS_STATES.s.takeIf { Session.system?.active is Launch.RetroArch }, S.HINTS_MENU.s),
        )
    }

    private fun <T> step(options: List<T>, current: T, delta: Int): T = options[(options.indexOf(current) + delta + options.size) % options.size]

    private fun change(delta: Int) {
        val def = Session.system ?: return
        when (rows[selected]) {
            MenuRow.Turbo -> turbo = !turbo
            MenuRow.Filter -> {
                filter = step(filtersFor(def), filter, delta)
                prefs.edit().putInt("filter_${def.id}", filter.ordinal).apply()
            }
            MenuRow.Framing -> {
                frame = step(framesFor(def), frame, delta)
                prefs.edit().putInt("frame_${def.id}", frame.ordinal).apply()
            }
            else -> return
        }
    }

    /** Vuelve al juego; si la imagen cambió y se puede, RetroArch la carga al momento. */
    private fun back() {
        val def = Session.system
        val folder = Session.game?.file?.parentFile?.name
        if (changed && live && def != null && folder != null && prepareLive(this, def, filter, frame, folder)) {
            Session.filter = filter
            Session.frame = frame
            leave(TOUCH_SHADER)
        } else {
            leave()
        }
    }

    /** Quita el menú y toca esas zonas; antes, la del turbo si se ha cambiado. */
    private fun leave(vararg spots: Pair<Float, Float>) {
        val switch = turbo != Session.turbo
        Session.turbo = turbo
        touch(listOfNotNull(TOUCH_TURBO.takeIf { switch }) + spots)
    }

    private fun accept() {
        when (rows[selected]) {
            MenuRow.Continue -> back()
            MenuRow.Filter, MenuRow.Framing -> change(1)
            MenuRow.Turbo -> { turbo = !turbo; back() }
            MenuRow.Save -> leave(TOUCH_SAVE)
            MenuRow.Load -> leave(TOUCH_LOAD)
            MenuRow.Restart -> if (changed && !live) applyChanges(this) else exitGame(this, relaunch = true, fresh = true)
            MenuRow.Exit -> exitGame(this)
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        if (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN) return super.dispatchKeyEvent(event)
        if (event.action != KeyEvent.ACTION_DOWN) return true
        if (event.repeatCount == 0) pressCap(code)?.let { Press.cap = it; Press.count++ }
        when (code) {
            KeyEvent.KEYCODE_DPAD_UP -> selected = (selected - 1).coerceAtLeast(0)
            KeyEvent.KEYCODE_DPAD_DOWN -> selected = (selected + 1).coerceAtMost(rows.lastIndex)
            KeyEvent.KEYCODE_DPAD_LEFT -> if (event.repeatCount == 0) change(-1)
            KeyEvent.KEYCODE_DPAD_RIGHT -> if (event.repeatCount == 0) change(1)
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> if (event.repeatCount == 0) accept()
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> if (event.repeatCount == 0) back()
        }
        return true
    }
}
