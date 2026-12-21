package com.kos.app

import android.app.ActivityManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.view.FrameMetrics
import android.view.Window
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

// Efectos de la interfaz por niveles. Cada efecto tiene su propio campo en [FxSet]; el nivel los pone todos de una vez y
// «Personalizar efectos» los retoca uno a uno. Un efecto apagado no crea su capa, su animación ni su bucle.

/** Nivel visual de los ajustes. [Auto] elige según el aparato y baja solo si no llega. Se guarda por su nombre. */
enum class FxLevel { Auto, Max, Balanced, Fast }

/** Cuánto de un efecto: nada, lo que casi no cuesta o entero. Se guarda por su nombre. */
enum class Amount { Off, Some, Full }

/** Los efectos en vigor. */
data class FxSet(
    /** Fondo: entero; en pequeño y estirado; o en pequeño y sin foco ni viñeta. */
    val backdrop: Amount,
    /** Brillos: aura, latido, barrido y halos; solo lo que ocurre al elegir; o nada. */
    val glow: Amount,
    /** Cartuchos y cajas: se mecen; quietos y con grosor; o la cara plana. */
    val depth: Amount,
    /** Sombras: todas; la de lo elegido; o ninguna. */
    val shadows: Amount,
    /** Transiciones, intro, telón y entrada del cartucho: enteras, el doble de rápidas o cambio directo. */
    val motion: Amount,
    /** Vídeos de los juegos: en bucle, una vez o ninguno mientras no se pidan en su ajuste. */
    val videos: Amount,
    val blur: Boolean,
    val reflections: Boolean,
)

/** Los efectos de cada nivel; [FxLevel.Auto] no tiene los suyos. */
private val LEVELS = mapOf(
    FxLevel.Max to FxSet(Amount.Full, Amount.Full, Amount.Full, Amount.Full, Amount.Full, Amount.Full, blur = true, reflections = true),
    FxLevel.Balanced to FxSet(Amount.Some, Amount.Some, Amount.Some, Amount.Some, Amount.Some, Amount.Some, blur = false, reflections = false),
    FxLevel.Fast to FxSet(Amount.Off, Amount.Off, Amount.Off, Amount.Off, Amount.Off, Amount.Off, blur = false, reflections = false),
)

/** Memoria total, en MB, por debajo de la que un aparato va justo. */
private const val LOW_MB = 2500L

/** Nivel que toca a un aparato: si es una tele, si Android lo da por justo de memoria y cuánta tiene. */
fun autoLevel(tv: Boolean, lowRam: Boolean, totalMb: Long): FxLevel = when {
    lowRam || totalMb < LOW_MB -> FxLevel.Fast
    tv -> if (totalMb < 3500) FxLevel.Fast else FxLevel.Balanced
    totalMb < 4500 -> FxLevel.Balanced
    else -> FxLevel.Max
}

/** Los efectos de [level] ([auto] si es automático) con los retoques de [overrides], que solo cuentan con «fx_custom» encendido. */
fun fxOf(level: FxLevel, auto: FxLevel, overrides: Map<String, Any?>): FxSet {
    val base = LEVELS.getValue(if (level != FxLevel.Auto) level else if (auto != FxLevel.Auto) auto else FxLevel.Max)
    if (overrides["fx_custom"] != true) return base
    fun amount(key: String, usual: Amount) = Amount.entries.firstOrNull { it.name == overrides[key] } ?: usual
    return base.copy(
        backdrop = amount("fx_backdrop", base.backdrop), glow = amount("fx_glow", base.glow), depth = amount("fx_depth", base.depth),
        shadows = amount("fx_shadows", base.shadows), motion = amount("fx_motion", base.motion),
        blur = overrides["fx_blur"] as? Boolean ?: base.blur, reflections = overrides["fx_reflections"] as? Boolean ?: base.reflections,
    )
}

/**
 * Lo que hay que guardar la primera vez que se abre K'Os con niveles, según los dos interruptores de antes («vfx» y
 * «reflections»), que no se borran. Vacío si ya se hizo.
 */
fun migrateFx(all: Map<String, *>): Map<String, Any> = if ("fx_level" in all) emptyMap() else buildMap {
    put("fx_level", FxLevel.Auto.name)
    if (all["vfx"] == false) { put("fx_custom", true); put("fx_glow", Amount.Off.name); put("fx_backdrop", Amount.Off.name) }
    if (all["reflections"] == false) { put("fx_custom", true); put("fx_reflections", false) }
}

/** Los retoques que igualan los efectos [now]: de ahí se parte al encender «Personalizar efectos». */
fun overridesOf(now: FxSet): Map<String, Any> = mapOf(
    "fx_backdrop" to now.backdrop.name, "fx_glow" to now.glow.name, "fx_depth" to now.depth.name, "fx_shadows" to now.shadows.name,
    "fx_motion" to now.motion.name, "fx_blur" to now.blur, "fx_reflections" to now.reflections,
)

/** El tope del nivel automático guardado por [version] de K'Os, o null si es de otra: con una versión nueva se vuelve a probar. */
fun capOf(saved: String?, version: String): FxLevel? =
    saved?.takeIf { it.substringBefore('|') == version }?.let { text -> FxLevel.entries.firstOrNull { it.name == text.substringAfter('|') && it != FxLevel.Auto } }

/** Cómo se guarda el tope ([capOf]). */
fun capText(level: FxLevel, version: String): String = "$version|${level.name}"

/** Los efectos en vigor: todo lo que se pinta los lee, así que un cambio se ve al momento. */
internal var Fx by mutableStateOf(LEVELS.getValue(FxLevel.Max))

/** El nivel elegido en los ajustes. */
internal var fxLevel by mutableStateOf(FxLevel.Auto)

/** «Personalizar efectos» está encendido. */
internal var fxCustom by mutableStateOf(false)

/** El nivel que da [FxLevel.Auto] en este aparato. */
internal var fxAuto by mutableStateOf(FxLevel.Max)

/**
 * Un aparato justo de memoria (una tele, o uno con poca): guarda menos imágenes y las pasa a la GPU. No es un ajuste
 * ni decide lo que se ve, que es cosa de [Fx].
 */
internal var LowMemory by mutableStateOf(false)

/** Lo que vale [LowMemory] en este aparato: una tele, o uno con poca memoria. */
internal fun lowMemory(context: Context): Boolean {
    val manager = context.getSystemService(ActivityManager::class.java)
    val total = ActivityManager.MemoryInfo().also { manager.getMemoryInfo(it) }.totalMem shr 20
    return isTelevision(context) || manager.isLowRamDevice || total < LOW_MB
}

/**
 * Lee el nivel y sus retoques de lo guardado. Con [save] se guarda también lo que haya que pasar de los ajustes de
 * antes: solo el lanzador, porque el juego va en otro proceso y pisaría lo que él haya guardado mientras tanto.
 */
internal fun loadFx(context: Context, prefs: SharedPreferences, save: Boolean = false) {
    val manager = context.getSystemService(ActivityManager::class.java)
    val total = ActivityManager.MemoryInfo().also { manager.getMemoryInfo(it) }.totalMem shr 20
    val tv = isTelevision(context)
    LowMemory = lowMemory(context)
    val saved = prefs.all
    val moved = migrateFx(saved)
    val cap = capOf(saved["fx_auto_cap"] as? String, BuildConfig.VERSION_NAME)
    if (save && (moved.isNotEmpty() || cap == null && "fx_auto_cap" in saved)) prefs.edit().apply {
        for ((key, value) in moved) if (value is Boolean) putBoolean(key, value) else putString(key, value.toString())
        if (cap == null) remove("fx_auto_cap")
    }.apply()
    val all = saved + moved
    fxLevel = FxLevel.entries.firstOrNull { it.name == all["fx_level"] } ?: FxLevel.Auto
    // Los niveles van de más a menos: el tope solo puede bajar.
    fxAuto = autoLevel(tv, manager.isLowRamDevice, total).let { if (cap != null && cap > it) cap else it }
    fxCustom = all["fx_custom"] == true
    Fx = fxOf(fxLevel, fxAuto, all)
    // Si ya se tocó el ajuste de los vídeos, manda él; si no, el nivel.
    Dual.videos = saved["videos"] as? Boolean ?: (Fx.videos != Amount.Off)
}

/** Lo que dura una transición de [ms]: la mitad con las transiciones suaves y nada sin ellas. */
internal fun motion(ms: Long): Long = when (Fx.motion) { Amount.Full -> ms; Amount.Some -> ms / 2; Amount.Off -> 0L }
internal fun motion(ms: Int): Int = motion(ms.toLong()).toInt()

/** La animación de una transición de [ms]; sin transiciones, el cambio directo. */
internal fun <T> pace(ms: Int): FiniteAnimationSpec<T> = if (Fx.motion == Amount.Off) snap() else tween(motion(ms))

// --- Red de seguridad del nivel automático ---

/** Fotogramas seguidos que se miran antes de decidir. */
internal const val FRAME_SAMPLE = 300

/** Parte de ellos, en %, que pueden llegar tarde sin que el nivel baje. */
private const val LATE_PERCENT = 15

/** Lo que se ignora al empezar a medir: arrancar siempre va a tirones. */
private const val WARM_UP_MS = 2000L

/** Cada cuántos fotogramas se vuelve a mirar el refresco de la pantalla, que en algunas cambia sobre la marcha. */
private const val RATE_EVERY = 30

/** Cuenta los fotogramas que llegan tarde, por el instante en que tocaba pintar cada uno. */
internal class FrameTally {
    private var last = 0L
    private var seen = 0
    private var late = 0

    /** Lo que viene no sigue a lo último visto. */
    fun skip() { last = 0L }

    /**
     * Un fotograma que tocaba en [vsync], con la pantalla refrescando cada [period] (los dos en ns). Con la muestra completa
     * dice si el aparato no llega; hasta entonces, null. Un hueco de más de 4 periodos es reposo, no un tirón.
     */
    fun add(vsync: Long, period: Long): Boolean? {
        val gap = if (last == 0L) 0L else vsync - last
        last = vsync
        if (gap <= 0L || gap > period * 4) return null
        seen++
        if (gap * 2 > period * 3) late++
        return if (seen < FRAME_SAMPLE) null else late * 100 > seen * LATE_PERCENT
    }
}

/** El nivel de debajo, o null si ya es el último. */
internal fun lower(level: FxLevel): FxLevel? = when (level) { FxLevel.Max -> FxLevel.Balanced; FxLevel.Balanced -> FxLevel.Fast; else -> null }

/**
 * Mide los fotogramas de [window] en su propio hilo y avisa una vez, en el de la interfaz, de si el aparato no llega
 * ([done]). Mientras [busy], lo medido no cuenta. [rate] es el refresco de la pantalla en Hz. Sirve para una sola medida.
 */
internal class FrameWatch(private val window: Window, private val rate: () -> Float, private val busy: () -> Boolean, private val done: (Boolean) -> Unit) : Window.OnFrameMetricsAvailableListener {
    private val thread = HandlerThread("kos-frames").apply { start() }
    private val main = Handler(Looper.getMainLooper())
    private val from = SystemClock.uptimeMillis() + WARM_UP_MS
    private val tally = FrameTally()
    private var period = 0L
    private var frames = 0
    private var decided = false

    @Volatile private var stopped = false

    init { window.addOnFrameMetricsAvailableListener(this, Handler(thread.looper)) }

    override fun onFrameMetricsAvailable(window: Window, metrics: FrameMetrics, dropped: Int) {
        if (stopped || decided) return
        if (SystemClock.uptimeMillis() < from || busy()) return tally.skip()
        if (frames++ % RATE_EVERY == 0) period = (1e9f / rate().coerceAtLeast(1f)).toLong()
        // Si se ha perdido alguna medida, el hueco no es del dibujo.
        if (dropped > 0) tally.skip()
        val slow = tally.add(metrics.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP), period) ?: return
        decided = true
        main.post { if (!stopped) done(slow) }
    }

    fun stop() {
        stopped = true
        runCatching { window.removeOnFrameMetricsAvailableListener(this) }
        thread.quitSafely()
    }
}
