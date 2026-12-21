package com.kos.app

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import com.swordfish.libretrodroid.GLRetroView
import kotlin.math.roundToInt

/** Resolución a la que pinta el motor. Se guarda el ordinal. */
internal enum class OutputSize { Auto, Full, P720 }

/** Líneas a las que se baja la salida. */
internal const val LOW_LINES = 720

/**
 * Tamaño de la superficie para una vista de [width] por [height], con la misma proporción, o null para dejar el de la
 * vista. En automático solo baja en modo rendimiento ([perf]) y con un filtro de los que cuestan ([heavy]): sin él, una
 * tele modesta pinta entera a 60, y en una pantalla grande se nota.
 */
internal fun outputSize(width: Int, height: Int, choice: OutputSize, perf: Boolean, heavy: Boolean): Pair<Int, Int>? {
    if (height <= LOW_LINES || width <= 0 || choice == OutputSize.Full || choice == OutputSize.Auto && !(perf && heavy)) return null
    return (width * LOW_LINES.toFloat() / height).roundToInt() to LOW_LINES
}

/** Latencia del sonido. Se guarda el ordinal. */
internal enum class AudioLatency { Low, Normal, High }

/** La latencia si no se ha elegido: alta en modo rendimiento cuando el aparato no promete sonido de baja latencia. */
internal fun usualLatency(perf: Boolean, lowLatency: Boolean): AudioLatency = if (perf && !lowLatency) AudioLatency.High else AudioLatency.Normal

internal fun hasLowLatency(context: Context): Boolean = context.packageManager.hasSystemFeature(PackageManager.FEATURE_AUDIO_LOW_LATENCY)

/** Fotogramas de vídeo que caben en el búfer de sonido; 0, los del motor: 4, u 8 antes de Android 8.1 ([sdk] 27). */
internal fun audioFrames(latency: AudioLatency, sdk: Int): Float = when (latency) {
    AudioLatency.Low -> if (sdk < 27) 4f else 2f
    AudioLatency.Normal -> 0f
    AudioLatency.High -> if (sdk < 27) 12f else 8f
}

/** Filtros que cuestan: el menú los marca en modo rendimiento. */
internal val HEAVY_FILTERS = setOf(EmuFilter.Smooth, EmuFilter.CrtPi, EmuFilter.Easymode)

/** Filtros CRT que se cambian por zFast cuando el aparato se calienta. */
internal val HOT_FILTERS = setOf(EmuFilter.CrtPi, EmuFilter.Easymode)

/** Opciones que aligeran cada núcleo, con las claves y los valores que declaran los que van en el APK. */
internal val PERF_PROFILES: Map<String, Map<String, String>> = mapOf(
    "pcsx_rearmed" to mapOf("pcsx_rearmed_frameskip_type" to "auto", "pcsx_rearmed_neon_enhancement_enable" to "disabled"),
    "gambatte" to mapOf("gambatte_mix_frames" to "disabled", "gambatte_gbc_color_correction" to "disabled"),
    "mgba" to mapOf("mgba_interframe_blending" to "OFF", "mgba_color_correction" to "OFF"),
)

/**
 * Lo que hay que cambiar en [core] para ir ligero, entre las [options] que declara de verdad: ni claves o valores que
 * no tenga, ni las que ha elegido la persona ([touched]).
 */
internal fun profileChanges(core: String, options: List<CoreOption>, touched: Set<String>): List<Pair<String, String>> =
    PERF_PROFILES[core].orEmpty().filter { (key, value) ->
        key !in touched && options.any { it.key == key && value in it.values && it.value != value }
    }.toList()

/** Pide un rendimiento sostenido, si el aparato lo ofrece. */
internal fun sustainPerformance(activity: Activity) {
    if (activity.getSystemService(PowerManager::class.java)?.isSustainedPerformanceModeSupported == true) activity.window.setSustainedPerformanceMode(true)
}

/** Ajusta la superficie de [view] a lo elegido. La vista mide lo mismo: solo cambia cuánto se pinta. */
internal class OutputScaler(private val view: GLRetroView, private val perf: Boolean) {
    private var now: Pair<Int, Int>? = null
    var choice = OutputSize.Auto
        set(value) { field = value; apply() }

    /** El filtro puesto es de [HEAVY_FILTERS]. */
    var heavy = false
        set(value) { field = value; apply() }

    init {
        view.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            // Cambiarla pide otra vuelta de medidas: no se puede dentro de esta.
            if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) view.post(::apply)
        }
    }

    private fun apply() {
        if (view.width <= 0 || view.height <= 0) return
        val size = outputSize(view.width, view.height, choice, perf, heavy)
        if (size == now) return
        now = size
        if (size == null) view.holder.setSizeFromLayout() else view.holder.setFixedSize(size.first, size.second)
    }
}

/** Avisa cuando el aparato se calienta de verdad (desde Android 10). */
internal class HeatWatch(private val context: Context, private val hot: () -> Unit) {
    private var listener: Any? = null

    /** Lo último que ha dicho Android: solo avisa cuando cambia. */
    var severe = false
        private set

    fun start() {
        if (Build.VERSION.SDK_INT < 29 || listener != null) return
        val power = context.getSystemService(PowerManager::class.java) ?: return
        val new = PowerManager.OnThermalStatusChangedListener {
            severe = it >= PowerManager.THERMAL_STATUS_SEVERE
            if (severe) hot()
        }
        listener = new
        runCatching { power.addThermalStatusListener(context.mainExecutor, new) }
    }

    fun stop() {
        if (Build.VERSION.SDK_INT < 29) return
        (listener as? PowerManager.OnThermalStatusChangedListener)?.let { old ->
            runCatching { context.getSystemService(PowerManager::class.java).removeThermalStatusListener(old) }
        }
        listener = null
    }
}
