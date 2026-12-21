package com.kos.app

import android.app.Activity
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.opengl.GLSurfaceView
import android.os.Handler
import android.os.Looper
import android.view.Surface
import android.view.SurfaceHolder
import com.swordfish.libretrodroid.GLRetroView
import kotlin.math.abs
import kotlin.math.roundToInt

/** Lo que pueden separarse los Hz de los fotogramas del juego y seguir siendo «uno a uno»: 59,7 y 60,1 van a 60. */
private const val SAME_RATE = 0.015f

/**
 * De los [rates] de la pantalla, el que mejor casa con un juego de [fps]: uno igual si lo hay; si no, el más cercano
 * a un múltiplo exacto y, a igual distancia, el de menos repeticiones. Null si no hay de dónde elegir. Los de ahora
 * ([now]), si ya van uno a uno, se quedan: pasar de 60 a 59,94 apagaría la imagen de una tele para nada.
 */
internal fun pickRate(rates: List<Float>, fps: Float, now: Float? = null): Float? {
    if (!fps.isFinite() || fps <= 0f) return null
    fun times(rate: Float) = (rate / fps).roundToInt().coerceAtLeast(1)
    fun error(rate: Float) = (times(rate) * fps).let { abs(rate - it) / it }
    val valid = rates.filter { it.isFinite() && it > 0f }
    val same = valid.filter { times(it) == 1 && error(it) <= SAME_RATE }
    return same.firstOrNull { it == now }
        ?: same.minByOrNull(::error)
        ?: valid.minWithOrNull(compareBy({ (error(it) * 1000).roundToInt() }, ::times))
}

/**
 * Refrescos de una pantalla de [hz] que dura cada fotograma de un juego de [fps]: 2 en una de 120 con uno de 60. 1 si van
 * uno a uno o si no casan con un múltiplo exacto (50 en 120), que se queda con el temporizador del motor.
 */
internal fun refreshesPerFrame(hz: Float, fps: Float): Int {
    if (!hz.isFinite() || !fps.isFinite() || hz <= 0f || fps <= 0f) return 1
    val times = (hz / fps).roundToInt()
    return if (times in 2..4 && abs(hz / times - fps) / fps <= SAME_RATE) times else 1
}

/**
 * Pide a la pantalla los Hz del juego y le cuenta al motor los que hay de verdad. Se repite cada vez que la superficie
 * se crea o cambia, porque la petición va con ella.
 */
internal class ScreenRate(private val activity: Activity, private val view: GLRetroView, private val tv: Boolean) : SurfaceHolder.Callback, DisplayManager.DisplayListener {
    private val manager = activity.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private var watching = false

    /** Con «No tocar», la pantalla se queda como la tenga Android. */
    var auto = true
        set(value) { field = value; apply() }

    /** Si el juego corre. Parado, el hilo de dibujo solo atiende lo que se le encargue. */
    var running = true
        set(value) {
            field = value
            view.renderMode = if (value) GLSurfaceView.RENDERMODE_CONTINUOUSLY else GLSurfaceView.RENDERMODE_WHEN_DIRTY
        }

    init { view.holder.addCallback(this) }

    @Suppress("DEPRECATION")
    private val display get() = view.display ?: activity.windowManager.defaultDisplay

    fun start() {
        if (watching) return
        watching = true
        manager.registerDisplayListener(this, Handler(Looper.getMainLooper()))
        report()
    }

    fun stop() {
        if (!watching) return
        watching = false
        manager.unregisterDisplayListener(this)
    }

    private fun report() {
        val hz = display.refreshRate
        // En una de 120 Hz el motor emula un refresco sí y otro no, y dibuja en todos.
        view.setScreenRefreshRate(hz, refreshesPerFrame(hz, view.contentFps))
    }

    fun apply() {
        val fps = view.contentFps
        if (fps <= 0f) return
        report()
        val now = display.mode
        // Solo modos de la misma resolución: cambiarla apaga la imagen un momento y reescala todo.
        val modes = display.supportedModes.filter { it.physicalWidth == now.physicalWidth && it.physicalHeight == now.physicalHeight }
        val mode = if (auto) pickRate(modes.map { it.refreshRate }, fps, now.refreshRate)?.let { rate -> modes.first { it.refreshRate == rate } } else null
        if (Build.VERSION.SDK_INT < 30) {
            // Aquí no se puede pedir que sea sin salto: solo en una tele.
            val id = mode?.modeId?.takeIf { tv } ?: 0
            val window = activity.window
            if (window.attributes.preferredDisplayModeId != id) window.attributes = window.attributes.apply { preferredDisplayModeId = id }
            return
        }
        val surface = view.holder.surface?.takeIf { it.isValid } ?: return
        val rate = mode?.refreshRate ?: 0f
        val fit = if (mode == null) Surface.FRAME_RATE_COMPATIBILITY_DEFAULT else Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE
        runCatching {
            if (Build.VERSION.SDK_INT >= 31) {
                // Con parpadeo solo en una tele y si en sus ajustes se permite siempre.
                val always = tv && manager.matchContentFrameRateUserPreference == DisplayManager.MATCH_CONTENT_FRAMERATE_ALWAYS
                surface.setFrameRate(rate, fit, if (always) Surface.CHANGE_FRAME_RATE_ALWAYS else Surface.CHANGE_FRAME_RATE_ONLY_IF_SEAMLESS)
            } else surface.setFrameRate(rate, fit)
        }
    }

    override fun surfaceCreated(holder: SurfaceHolder) = Unit
    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = apply()
    override fun surfaceDestroyed(holder: SurfaceHolder) = Unit

    override fun onDisplayAdded(displayId: Int) = Unit
    override fun onDisplayRemoved(displayId: Int) = Unit
    override fun onDisplayChanged(displayId: Int) { if (displayId == display.displayId) report() }
}
