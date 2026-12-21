package com.kos.app

import android.content.Context
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.min

/**
 * Telón al abrir un juego: la animación del cartucho va en una ventana por encima de todo, y el
 * emulador arranca debajo desde el primer instante en vez de esperar a que acabe. Se levanta cuando el
 * cartucho ha entrado y el emulador ya está delante. Con dos pantallas hay uno en cada una, porque los
 * emuladores de consolas de dos pantallas dibujan en ambas. Solo con el servicio de K'Os activo, que es
 * quien puede poner ventanas sobre otra app; sin él, la animación va antes del emulador, como siempre.
 */
internal object Curtain {
    /** Dónde está el cartucho elegido, en la lista y en el escaparate, para salir de ahí. */
    var spot: Spot? = null
    var stage: Spot? = null

    /** Está echado: las ventanas de K'Os, que quedan debajo, no repiten la animación. */
    var up = false
        private set

    /** Lo que va en una pantalla; [content] avisa al acabar su animación. */
    /** Con [tiles], al levantarse se deshace despacio en baldosas, como al despertar, en vez de fundirse. */
    class Sheet(val display: Int, val tiles: Boolean = false, val content: @Composable (done: () -> Unit) -> Unit) {
        internal val drawn = CompletableDeferred<Unit>()
        internal val done = CompletableDeferred<Unit>()
        internal val owner = Owner()
        internal var view: ComposeView? = null
        internal var manager: WindowManager? = null
        internal var lifted = false
    }

    private var sheets = emptyList<Sheet>()
    private var lifting by mutableStateOf(false)
    private var emulator: String? = null
    private var loads = 0L
    private var startedAt = 0L
    private val handler = Handler(Looper.getMainLooper())
    private val expire = Runnable { drop() }

    /** Lo echa en cada pantalla de [parts]. Vuelve cuando ya se ve, o false si no se puede. */
    suspend fun raise(service: Context?, parts: List<Sheet>): Boolean {
        if (service == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Fx.motion == Amount.Off) return false
        drop()
        sheets = parts
        // Pase lo que pase, no se queda echado sobre el juego.
        handler.postDelayed(expire, EXPIRE_MS)
        val raised = runCatching { parts.forEach { hang(service, it) } }.isSuccess
        if (!raised || withTimeoutOrNull(DRAW_MS) { parts.forEach { it.drawn.await() } } == null) {
            drop()
            return false
        }
        up = sheets.isNotEmpty()
        return up
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun hang(service: Context, sheet: Sheet) {
        val screen = service.getSystemService(DisplayManager::class.java).getDisplay(sheet.display)
        val type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        val context = service.createDisplayContext(screen).createWindowContext(type, null)
        val cloth = ComposeView(context).apply {
            setViewTreeLifecycleOwner(sheet.owner)
            setViewTreeSavedStateRegistryOwner(sheet.owner)
            setContent { Cloth(sheet) }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            fitInsetsTypes = 0
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        val windows = context.getSystemService(WindowManager::class.java)
        windows.addView(cloth, params)
        sheet.view = cloth
        sheet.manager = windows
    }

    /** El emulador [pkg] ya se ha mandado abrir: el telón se levanta cuando esté delante y pasen [loads] ms, su pantalla de carga. */
    fun started(pkg: String, loads: Long = 0L) {
        emulator = pkg
        this.loads = loads
        // Lo que se supiera de antes no vale: pudo ser el juego anterior, que se acaba de cerrar.
        Session.foreground = null
        startedAt = SystemClock.uptimeMillis()
        handler.removeCallbacks(expire)
        handler.postDelayed(expire, EXPIRE_MS)
    }

    /** Que aguante otros [millis] ms: el emulador aún está cambiando de juego. */
    fun hold(millis: Long) {
        if (emulator != null) loads = SystemClock.uptimeMillis() - startedAt + millis
    }

    /** Lo quita sin más. */
    fun drop() {
        handler.removeCallbacks(expire)
        up = false
        lifting = false
        emulator = null
        val old = sheets
        sheets = emptyList()
        for (sheet in old) {
            sheet.view?.let { view -> runCatching { sheet.manager?.removeViewImmediate(view) } }
            sheet.owner.end()
        }
    }

    /** El servicio avisa de que esa app está delante; si no llegara el aviso, basta lo que suele tardar. */
    private fun ready(): Boolean {
        if (emulator == null) return false
        val time = SystemClock.uptimeMillis() - startedAt
        return time > maxOf(USUAL_MS, loads) || time > maxOf(LOAD_MS, loads) && Session.foreground == emulator
    }

    @Composable
    private fun Cloth(sheet: Sheet) {
        val alpha = remember { Animatable(1f) }
        val out = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            repeat(2) { withFrameNanos { } }
            sheet.drawn.complete(Unit)
            // Uno decide por todos, para que las dos pantallas se levanten a la vez.
            if (sheet !== sheets.firstOrNull()) return@LaunchedEffect
            sheets.forEach { it.done.await() }
            while (!ready()) delay(16)
            lifting = true
        }
        LaunchedEffect(lifting) {
            if (!lifting) return@LaunchedEffect
            if (sheet.tiles) out.animateTo(1f, tween(motion(TILES_MS), easing = androidx.compose.animation.core.LinearEasing)) else alpha.animateTo(0f, tween(motion(FADE_MS)))
            if (sheets.all { it === sheet || it.lifted }) drop() else sheet.lifted = true
        }
        // La misma escala que [KosApp]: el cartucho sale justo de donde estaba.
        BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha.value }) {
            val scale = min(constraints.maxHeight / 540f, constraints.maxWidth / 620f)
            if (sheet.tiles && lifting) androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) { if (out.value < 1f) curtain(out.value) }
            else CompositionLocalProvider(LocalDensity provides Density(scale, LocalDensity.current.fontScale)) { sheet.content { sheet.done.complete(Unit) } }
        }
    }

    /** Ciclo de vida de una ventana sin actividad: lo que Compose necesita para dibujar en ella. */
    internal class Owner : SavedStateRegistryOwner {
        private val registry = LifecycleRegistry(this)
        private val saved = SavedStateRegistryController.create(this)
        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry

        init {
            saved.performRestore(null)
            registry.currentState = Lifecycle.State.RESUMED
        }

        fun end() {
            registry.currentState = Lifecycle.State.DESTROYED
        }
    }

    private const val DRAW_MS = 400L
    /** El aviso llega con la ventana aún vacía: lo que tarda en cargar el juego detrás. */
    private const val LOAD_MS = 750L
    private const val USUAL_MS = 1100L
    private const val FADE_MS = 180
    private const val TILES_MS = 1000
    private const val EXPIRE_MS = 7000L
}
