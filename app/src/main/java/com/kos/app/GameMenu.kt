package com.kos.app

import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
        app.startActivity(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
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
        if (!Session.inGame || Session.launcherVisible || Session.menu != null || Session.closing != null) return
        if (front != null && front != pkg && front != packageName) return
        startActivity(Intent(this, MenuActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        handler.postDelayed({ if (held.size == 2 && Session.inGame && !Session.launcherVisible) exitGame(this) }, HOLD_TO_EXIT_MS)
    }

    private companion object {
        const val HOLD_TO_EXIT_MS = 1200L
    }
}

private const val RETROARCH_FRONT_MS = 400L
private const val RETROARCH_QUIT_MS = 500L

private enum class MenuRow { Continue, Filter, Framing, Restart, Exit }

/** Menú translúcido sobre el juego. Al abrirse, el emulador queda en pausa por perder el foco. */
class MenuActivity : ComponentActivity() {
    private val prefs by lazy { getSharedPreferences("kos", MODE_PRIVATE) }
    private var rows by mutableStateOf(listOf(MenuRow.Continue, MenuRow.Exit))
    private var selected by mutableStateOf(0)
    private var filter by mutableStateOf(Filter.None)
    private var frame by mutableStateOf(Frame.Original)
    private var changed by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Session.menu = this
        androidx.core.view.WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        if (I18n.choice == null) I18n.choice = Lang.entries.getOrNull(prefs.getInt("lang", -1))
        val def = Session.system
        if (def != null && Session.game != null) {
            filter = Filter.entries.getOrElse(prefs.getInt("filter_${def.id}", 0)) { Filter.None }.takeIf { it in filtersFor(def) } ?: Filter.None
            frame = Frame.entries.getOrElse(prefs.getInt("frame_${def.id}", 0)) { Frame.Original }.takeIf { it in framesFor(def) } ?: Frame.Original
            rows = listOfNotNull(
                MenuRow.Continue,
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
        Column(
            Modifier.width(430.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xFF1B1D24)).padding(horizontal = 26.dp, vertical = 24.dp),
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
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) lerp(Color(0xFF1B1D24), accent, 0.45f) else Color.Transparent)
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val name = when (row) {
                        MenuRow.Continue -> S.MENU_CONTINUE.s
                        MenuRow.Filter -> S.FILTER.s
                        MenuRow.Framing -> S.FRAMING.s
                        MenuRow.Restart -> if (changed) S.MENU_APPLY.s else S.MENU_RESTART.s
                        MenuRow.Exit -> S.MENU_EXIT.s
                    }
                    BasicText(name, style = text(17, FontWeight.Bold), modifier = Modifier.weight(1f))
                    if (value != null) BasicText(if (active) "‹  $value  ›" else value, style = text(16, color = if (active) Paper else Muted))
                }
            }
            if (changed) {
                Spacer(Modifier.height(8.dp))
                BasicText(S.MENU_CHANGES.s, style = text(12, color = Muted), modifier = Modifier.padding(horizontal = 14.dp))
            }
            Spacer(Modifier.height(18.dp))
            if (Session.system?.active is Launch.RetroArch) Hints(S.HINTS_STATES.s)
            Hints(S.HINTS_MENU.s)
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
        changed = true
    }

    private fun accept() {
        when (rows[selected]) {
            MenuRow.Continue -> finish()
            MenuRow.Filter, MenuRow.Framing -> change(1)
            MenuRow.Restart -> exitGame(this, relaunch = true)
            MenuRow.Exit -> exitGame(this)
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        if (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN) return super.dispatchKeyEvent(event)
        if (event.action != KeyEvent.ACTION_DOWN) return true
        when (code) {
            KeyEvent.KEYCODE_DPAD_UP -> selected = (selected - 1).coerceAtLeast(0)
            KeyEvent.KEYCODE_DPAD_DOWN -> selected = (selected + 1).coerceAtMost(rows.lastIndex)
            KeyEvent.KEYCODE_DPAD_LEFT -> if (event.repeatCount == 0) change(-1)
            KeyEvent.KEYCODE_DPAD_RIGHT -> if (event.repeatCount == 0) change(1)
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> if (event.repeatCount == 0) accept()
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> if (event.repeatCount == 0) finish()
        }
        return true
    }
}
