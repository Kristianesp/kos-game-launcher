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
import androidx.compose.animation.core.tween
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
    var menu: MenuActivity? = null

    /** Al volver al lanzador: emulador que hay que cerrar y si después se reabre el juego. */
    var closing: String? = null
    var relaunch = false

    /** Se volvió al lanzador sin cerrar RetroArch, que puede seguir abierto detrás con su juego. */
    var suspended = false

    /** Cuándo se abrió el juego, para distinguir lo que RetroArch haya escrito después. */
    var startedAt = 0L

    var service: GameKeys? = null

    /** Imagen con la que está corriendo el juego, para saber qué ha cambiado en el menú. */
    var filter = Filter.None
    var frame = Frame.Original

    /** Se está guardando la partida para reiniciar: el combo no debe abrir otro menú. */
    var busy = false

    /** El próximo arranque debe cargar el estado automático que dejó [keepState]. */
    var resume = false
}

fun gameKeysEnabled(context: Context): Boolean =
    Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        .split(':').any { it.startsWith(context.packageName + "/") }

/** Vuelve al lanzador cerrando el juego; si se pide, el lanzador lo reabre. */
fun exitGame(context: Context, relaunch: Boolean = false) {
    if (Session.closing != null) return
    Session.closing = Session.pkg
    Session.relaunch = relaunch
    val app = context.applicationContext
    val home = Runnable {
        app.startActivity(Dual.home(app))
        Session.menu?.finish()
    }
    if (Session.system?.active !is Launch.RetroArch) return home.run()
    // RetroArch solo se deja cerrar estando delante: primero se quita el menú y luego se le cierra.
    val handler = Handler(Looper.getMainLooper())
    Session.menu?.finish()
    handler.postDelayed({
        quitRetroArch(app)
        handler.postDelayed(home, RETROARCH_QUIT_MS)
    }, RETROARCH_FRONT_MS)
}

private val scope = MainScope()

/**
 * RetroArch cerró el juego por su cuenta (con su combinación de salir, sin el menú de K'Os): al
 * hacerlo anota lo jugado en «playlists/logs», y esa nota es posterior a cuando se abrió. Si en
 * cambio se le dejó detrás con el botón de inicio, no hay nota y sigue abierto.
 */
fun closedItself(): Boolean {
    val name = (Session.game ?: return false).file.nameWithoutExtension + ".lrtl"
    val logs = File(Environment.getExternalStorageDirectory(), "RetroArch/playlists/logs")
    return logs.listFiles { file -> file.isDirectory }.orEmpty().any { File(it, name).lastModified() >= Session.startedAt - 2000 }
}
private val STATES get() = File(Environment.getExternalStorageDirectory(), "RetroArch/states")

/** Dónde puede guardar RetroArch el estado del juego: en su carpeta de estados o en la del núcleo. */
private fun stateFiles(game: Game): List<File> {
    val name = game.file.nameWithoutExtension + ".state"
    return listOf(File(STATES, name)) + STATES.listFiles { file -> file.isDirectory }.orEmpty().map { File(it, name) }
}

private fun stamp(file: File) = file.lastModified() to file.length()

/** Toca una zona de la capa invisible de RetroArch, una vez quitado el menú de encima. */
private fun touch(spot: Pair<Float, Float>) {
    Session.menu?.finish()
    Handler(Looper.getMainLooper()).postDelayed({ Session.service?.tap(spot) }, RETROARCH_FRONT_MS)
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
    }

    override fun onInterrupt() = Unit

    override fun onServiceConnected() {
        Session.service = this
    }

    override fun onDestroy() {
        if (Session.service === this) Session.service = null
        super.onDestroy()
    }

    /** Toque en un punto dado en fracción de pantalla; solo se usa sobre la capa invisible de RetroArch. */
    fun tap(spot: Pair<Float, Float>): Boolean {
        val size = Point()
        @Suppress("DEPRECATION")
        getSystemService(WindowManager::class.java).defaultDisplay.getRealSize(size)
        val x = size.x * spot.first
        val y = size.y * spot.second
        val path = Path().apply { moveTo(x, y); lineTo(x, y) }
        val gesture = GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, TAP_MS)).build()
        return dispatchGesture(gesture, null, null)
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
        if (front != null && front != pkg && front != packageName) return
        startActivity(Intent(this, MenuActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        handler.postDelayed({ if (held.size == 2 && Session.inGame && !Session.launcherVisible) exitGame(this) }, HOLD_TO_EXIT_MS)
    }

    private companion object {
        const val HOLD_TO_EXIT_MS = 1200L
        const val TAP_MS = 80L
    }
}

private const val RETROARCH_FRONT_MS = 400L
private const val RETROARCH_QUIT_MS = 500L
private const val BACKUP = ".kos"

private enum class MenuRow { Continue, Save, Load, Filter, Framing, Restart, Exit }

/** Menú translúcido sobre el juego. Al abrirse, el emulador queda en pausa por perder el foco. */
class MenuActivity : ComponentActivity() {
    private val prefs by lazy { getSharedPreferences("kos", MODE_PRIVATE) }
    private var rows by mutableStateOf(listOf(MenuRow.Continue, MenuRow.Exit))
    private var selected by mutableStateOf(0)
    private var filter by mutableStateOf(Filter.None)
    private var frame by mutableStateOf(Frame.Original)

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
        VisualEffects = prefs.getBoolean("vfx", true)
        val def = Session.system
        if (def != null && Session.game != null) {
            filter = Filter.entries.getOrElse(prefs.getInt("filter_${def.id}", 0)) { Filter.None }.takeIf { it in filtersFor(def) } ?: Filter.None
            frame = Frame.entries.getOrElse(prefs.getInt("frame_${def.id}", 0)) { Frame.Original }.takeIf { it in framesFor(def) } ?: Frame.Original
            val states = def.active is Launch.RetroArch && Session.service != null
            rows = listOfNotNull(
                MenuRow.Continue,
                MenuRow.Save.takeIf { states },
                MenuRow.Load.takeIf { states },
                MenuRow.Filter.takeIf { filtersFor(def).size > 1 },
                MenuRow.Framing.takeIf { framesFor(def).size > 1 },
                MenuRow.Restart,
                MenuRow.Exit,
            )
        }
        setContent {
            BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.66f)), contentAlignment = Alignment.Center) {
                val scale = min(constraints.maxHeight / 540f, constraints.maxWidth / 620f)
                CompositionLocalProvider(LocalDensity provides Density(scale, LocalDensity.current.fontScale)) { Panel() }
            }
        }
    }

    override fun onDestroy() {
        if (Session.menu === this) Session.menu = null
        super.onDestroy()
    }

    @androidx.compose.runtime.Composable
    private fun Panel() {
        val accent = Session.system?.let { Color(it.color) } ?: Muted
        val panel = Color(0xFF1B1D24)
        // Entrada finita (200 ms): escala 0.94 a 1 y opacidad 0 a 1; sin efectos no hay capa.
        val enter = remember { Animatable(if (VisualEffects) 0f else 1f) }
        if (VisualEffects) LaunchedEffect(Unit) { enter.animateTo(1f, tween(200)) }
        val entrance = if (VisualEffects) Modifier.graphicsLayer {
            val t = enter.value
            alpha = t
            scaleX = 0.94f + 0.06f * t
            scaleY = 0.94f + 0.06f * t
        } else Modifier
        val shape = RoundedCornerShape(22.dp)
        Column(
            Modifier.then(entrance).width(430.dp).clip(shape)
                .background(panel)
                .background(Brush.verticalGradient(listOf(lerp(panel, accent, 0.16f), panel)))
                .border(1.dp, Color.White.copy(alpha = 0.10f), shape)
                .padding(horizontal = 26.dp, vertical = 24.dp),
        ) {
            BasicText(
                (Session.game?.title ?: "K'Os").uppercase(),
                style = text(13, FontWeight.Bold, Muted).copy(letterSpacing = 3.sp), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(16.dp))
            rows.forEachIndexed { index, row ->
                val active = index == selected
                val value = when (row) {
                    MenuRow.Filter -> filter.label
                    MenuRow.Framing -> frame.label
                    else -> null
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .selectedRow(active, panel, accent, RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val name = when (row) {
                        MenuRow.Continue -> S.MENU_CONTINUE.s
                        MenuRow.Save -> S.MENU_SAVE.s
                        MenuRow.Load -> S.MENU_LOAD.s
                        MenuRow.Filter -> S.FILTER.s
                        MenuRow.Framing -> S.FRAMING.s
                        MenuRow.Restart -> if (changed && !live) S.MENU_APPLY.s else S.MENU_RESTART.s
                        MenuRow.Exit -> S.MENU_EXIT.s
                    }
                    BasicText(name, style = text(17, FontWeight.Bold), modifier = Modifier.weight(1f))
                    if (value != null) BasicText(
                        if (active) "‹  $value  ›" else value,
                        style = text(16, color = if (active) Paper else Muted),
                        modifier = Modifier.valuePulse(active, value, TransformOrigin(1f, 0.5f)),
                    )
                }
            }
            if (changed) {
                Spacer(Modifier.height(8.dp))
                BasicText((if (live) S.MENU_LIVE else S.MENU_CHANGES).s, style = text(12, color = Muted), modifier = Modifier.padding(horizontal = 14.dp))
            }
            Spacer(Modifier.height(18.dp))
            if (Session.system?.active is Launch.RetroArch) Hints(S.HINTS_STATES.s, accent = accent)
            Hints(S.HINTS_MENU.s, accent = accent)
        }
    }

    private fun <T> step(options: List<T>, current: T, delta: Int): T = options[(options.indexOf(current) + delta + options.size) % options.size]

    private fun change(delta: Int) {
        val def = Session.system ?: return
        when (rows[selected]) {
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
            touch(TOUCH_SHADER)
        } else {
            finish()
        }
    }

    private fun accept() {
        when (rows[selected]) {
            MenuRow.Continue -> back()
            MenuRow.Filter, MenuRow.Framing -> change(1)
            MenuRow.Save -> touch(TOUCH_SAVE)
            MenuRow.Load -> touch(TOUCH_LOAD)
            MenuRow.Restart -> if (changed && !live) applyChanges(this) else exitGame(this, relaunch = true)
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
