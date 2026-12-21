package com.kos.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.RectF
import android.hardware.display.DisplayManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.util.Log
import android.view.Gravity
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.PixelCopy
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.lifecycleScope
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.GLRetroViewData
import com.swordfish.libretrodroid.LibretroDroid
import com.swordfish.libretrodroid.ShaderConfig
import com.swordfish.libretrodroid.Variable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.ZipFile

/**
 * Núcleos que pueden venir dentro de K'Os; ningún otro se carga. mgba y fceumm van en todos los APK; los demás, solo
 * en el de depuración propio (cores-personal), y [builtinInstalled] dice si están de verdad.
 */
val BUILTIN_CORES = listOf("mgba", "fceumm", "gambatte", "snes9x", "genesis_plus_gx", "fbneo", "pcsx_rearmed", "swanstation", "mednafen_pce_fast")

internal const val EXTRA_CORE = "core"
internal const val EXTRA_ROM = "rom"
internal const val EXTRA_SYSTEM = "system"
internal const val EXTRA_TITLE = "title"

/** El núcleo pedido, solo si es uno de los integrados. */
internal fun builtinCore(core: String?): String? = core?.takeIf { it in BUILTIN_CORES }

/** Nombre de la biblioteca del núcleo, tal como va en el APK. */
internal fun coreLibrary(core: String) = "lib${core}_libretro_android.so"

/**
 * Dónde está el guardado del juego: primero en la carpeta del núcleo y luego en la raíz, como RetroArch. Si no hay
 * ninguno, en la raíz: ahí se escribirá.
 */
internal fun sramFile(rom: File, saves: File, folder: String?, exists: (File) -> Boolean = File::isFile): File {
    val name = rom.nameWithoutExtension + ".srm"
    val root = File(saves, name)
    return listOfNotNull(folder?.let { File(File(saves, it), name) }, root).firstOrNull(exists) ?: root
}

/** El estado rápido del juego, uno por juego, en la carpeta propia de K'Os: los de RetroArch tienen otro formato. */
internal fun stateFile(root: File, core: String, rom: File): File =
    File(root, "RetroArch/kos/states/${coreFolder(core) ?: core}/${rom.nameWithoutExtension}.state")

/** Escribe a un temporal y luego en su sitio, para no dejar el archivo a medias. */
internal fun writeAtomically(target: File, bytes: ByteArray) {
    target.parentFile?.mkdirs()
    val temp = File(target.parentFile, target.name + ".tmp")
    FileOutputStream(temp).use { out ->
        out.write(bytes)
        out.fd.sync()
    }
    try {
        Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    } catch (e: Exception) {
        temp.delete()
        throw e
    }
}

/** Ranuras de estado del menú; la 1 es el estado de siempre. */
internal const val STATE_SLOTS = 4

/** Archivo de la ranura [slot] (1 a [STATE_SLOTS]): la 1 es [base] tal cual, para no perder los estados de antes. */
internal fun slotFile(base: File, slot: Int): File = if (slot <= 1) base else File(base.parentFile, "${base.name}$slot")

/**
 * Líneas de barrido pintadas encima del juego, como las de una tele de tubo de 240 líneas. Van en píxeles de la
 * pantalla, así que se ven igual con juegos de baja o de alta resolución.
 */
internal class ScanlinesView(context: Context) : View(context) {
    private val soft = android.graphics.Paint().apply { color = 0x2E000000 }
    private val dark = android.graphics.Paint().apply { color = 0x66000000 }

    override fun onDraw(canvas: android.graphics.Canvas) {
        val step = height / 240f
        var y = 0f
        while (y < height) {
            canvas.drawRect(0f, y + step * 0.45f, width.toFloat(), y + step * 0.65f, soft)
            canvas.drawRect(0f, y + step * 0.65f, width.toFloat(), y + step, dark)
            y += step
        }
    }
}

/** Filas del menú del motor integrado. */
internal enum class EmuRow { Continue, Save, Load, Undo, Disk, Speed, Filter, Settings, Options, Restart, Exit }

/**
 * Filtros de imagen del motor integrado (los que trae LibretroDroid y los CRT de engine/), en el orden en que se
 * ofrecen. Se guarda el ordinal: los nuevos van siempre al final. [fixed] es un nombre propio que no se traduce.
 */
internal enum class EmuFilter(private val text: S?, private val fixed: String? = null) {
    None(S.FILTER_NONE), Crt(null), Lcd(null), Sharp(S.FILTER_SHARP), Smooth(S.FILTER_SMOOTH), Lines(S.FILTER_LINES),
    ZFast(null, "zFast CRT"), CrtPi(null, "CRT-Pi"), Easymode(null, "CRT EasyMode"), Grid(S.FILTER_GRID),
    Tube(S.FILTER_TUBE);

    val label: String get() = text?.s ?: fixed ?: name.uppercase()
}

/**
 * Las filas que se ofrecen: guardar y reiniciar con el juego ya en marcha; cargar, si además hay algún estado;
 * el disco, si el juego tiene más de uno; el filtro, siempre que haya imagen; las opciones, si el núcleo declara alguna;
 * deshacer la carga, si la hubo ([undo]). La velocidad y la página de pantalla, sonido y mando, con [extras].
 */
internal fun emuRows(
    running: Boolean, hasState: Boolean, disks: Int = 0, options: Boolean = false, undo: Boolean = false, extras: Boolean = false,
): List<EmuRow> = listOfNotNull(
    EmuRow.Continue,
    EmuRow.Save.takeIf { running },
    EmuRow.Load.takeIf { running && hasState },
    EmuRow.Undo.takeIf { running && undo },
    EmuRow.Disk.takeIf { running && disks > 1 },
    EmuRow.Speed.takeIf { running && extras },
    EmuRow.Filter.takeIf { running },
    EmuRow.Settings.takeIf { running && extras },
    EmuRow.Options.takeIf { running && options },
    EmuRow.Restart.takeIf { running },
    EmuRow.Exit,
)

/** Fila elegida tras moverse [delta] entre [count] filas, sin dar la vuelta. */
internal fun moveRow(selected: Int, delta: Int, count: Int): Int = (selected + delta).coerceIn(0, (count - 1).coerceAtLeast(0))

/** Valor elegido tras moverse [delta] entre [count] (ranura, disco, opción): da la vuelta, son pocos. */
internal fun cycle(index: Int, delta: Int, count: Int): Int = if (count <= 0) 0 else Math.floorMod(index + delta, count)

/** Una opción del núcleo: clave, nombre, valores posibles, el elegido y su categoría (vacía si no tiene). */
internal data class CoreOption(val key: String, val name: String, val values: List<String>, val value: String, val category: String = "")

/**
 * LibretroDroid da la descripción tal como la declara el núcleo, «Nombre; valor1|valor2|…» (el primero es el de
 * fábrica). Una variable sin valores (p. ej. una guardada que este núcleo ya no tiene) no se ofrece.
 */
internal fun coreOption(key: String?, value: String?, description: String?, category: String? = null): CoreOption? {
    if (key.isNullOrEmpty() || description == null) return null
    val cut = description.indexOf(';')
    if (cut < 0) return null
    val values = description.substring(cut + 1).trimStart().split('|').filter { it.isNotEmpty() }
    if (values.size < 2) return null
    val name = description.substring(0, cut).trim().ifEmpty { key }
    return CoreOption(key, name, values, value?.takeIf { it in values } ?: values.first(), category?.trim().orEmpty())
}

/** Hasta aquí las opciones se enseñan en una sola lista; con más, por categorías. */
internal const val OPTIONS_FLAT_MAX = 14

/**
 * Las opciones, cada una con su categoría: la que declara el núcleo y, si no declara ninguna, la que se deduce de
 * las claves. Las que quedan sueltas van a [other]. Con pocas opciones o una sola categoría, todas sin categoría.
 */
internal fun categorize(options: List<CoreOption>, other: String): List<CoreOption> {
    val flat = options.map { if (it.category.isEmpty()) it else it.copy(category = "") }
    if (options.size <= OPTIONS_FLAT_MAX) return flat
    val named = if (options.any { it.category.isNotEmpty() }) options else guessCategories(options)
    val filled = named.map { if (it.category.isEmpty()) it.copy(category = other) else it }
    return if (filled.distinctBy { it.category }.size < 2) flat else filled
}

/**
 * Categorías deducidas de las claves, que suelen ser «núcleo_grupo_opción» (swanstation_GPU_Renderer,
 * pcsx_rearmed_gpu_…): el grupo, sin número final (Controller1 y Controller2 van juntas), si lo comparten dos o más.
 */
internal fun guessCategories(options: List<CoreOption>): List<CoreOption> {
    if (options.isEmpty()) return options
    val common = options.map { it.key }.reduce { a, b -> a.commonPrefixWith(b) }.substringBeforeLast('_', "")
    val prefix = if (common.isEmpty()) "" else common + "_"
    fun group(key: String) = key.removePrefix(prefix).substringBefore('_', "").trimEnd { it.isDigit() }
    val sizes = options.groupingBy { group(it.key) }.eachCount()
    return options.map { option ->
        val group = group(option.key)
        val label = when {
            group.isEmpty() || (sizes[group] ?: 0) < 2 -> ""
            group.any { it.isUpperCase() } -> group
            group.length <= 3 -> group.uppercase()
            else -> group.replaceFirstChar { it.uppercase() }
        }
        option.copy(category = label)
    }
}

/** Las categorías en el orden en que aparecen, con [other] al final. Vacía si las opciones no las llevan. */
internal fun optionCategories(options: List<CoreOption>, other: String): List<String> =
    options.map { it.category }.distinct().filter { it.isNotEmpty() }.sortedBy { it == other }

/** La opción con el valor [delta] pasos más allá. */
internal fun CoreOption.step(delta: Int): CoreOption =
    copy(value = values[cycle(values.indexOf(value).coerceAtLeast(0), delta, values.size)])

/** Clave en las preferencias de las opciones: por núcleo, porque cada uno tiene las suyas. */
internal fun optionPref(core: String, key: String) = "$core:$key"

/** Las opciones guardadas de [core], como clave y valor, entre todas las preferencias [all]. */
internal fun savedOptions(core: String, all: Map<String, *>): List<Pair<String, String>> {
    val prefix = "$core:"
    return all.mapNotNull { (k, v) ->
        if (!k.startsWith(prefix) || v !is String || k.length == prefix.length) null else k.substring(prefix.length) to v
    }.sortedBy { it.first }
}

/** Primera fila a la vista de una lista de [count] con [size] a la vez, con la elegida hacia el centro. */
internal fun listWindow(selected: Int, count: Int, size: Int): Int =
    (selected - size / 2).coerceIn(0, (count - size).coerceAtLeast(0))

/**
 * Lo mismo, pero sin mover la lista de donde la dejó el dedo ([held]) mientras la elegida siga a la vista: el segundo
 * toque tiene que caer en la misma fila.
 */
internal fun heldWindow(held: Int?, selected: Int, count: Int, size: Int): Int =
    held?.takeIf { selected in it until it + size && it in 0..(count - size).coerceAtLeast(0) } ?: listWindow(selected, count, size)

/** Recorta un texto que no cabe en la fila. */
internal fun clip(text: String, max: Int): String = if (text.length <= max) text else text.take(max - 1).trimEnd() + "…"

/** Puertos del núcleo (jugadores) que se reparten entre mandos. */
internal const val PAD_PORTS = 4

/**
 * Puerto del mando [id]: el primero que se usa es el jugador 1, el siguiente el 2, y así; [order] los recuerda.
 * Si ya no quedan puertos, al jugador 1.
 */
internal fun padPort(order: MutableList<Int>, id: Int, ports: Int = PAD_PORTS): Int {
    val index = order.indexOf(id)
    if (index >= 0) return index
    if (order.size >= ports) return 0
    order += id
    return order.size - 1
}

private val coresInApk = HashMap<String, Boolean>()

/** Si el núcleo viene en el APK para el ABI de este proceso. Sin extraer las bibliotecas, se mira dentro del APK. */
fun builtinInstalled(context: Context, core: String): Boolean {
    if (builtinCore(core) == null) return false
    // Antes que la caché: uno bajado con CoreStore puede llegar después de haber mirado el APK.
    if (CoreStore.installed(context, core) != null) return true
    return synchronized(coresInApk) {
        coresInApk.getOrPut(core) {
            runCatching {
                val info = context.applicationInfo
                val name = coreLibrary(core)
                if (File(info.nativeLibraryDir, name).isFile) return@runCatching true
                val abis = if (Process.is64Bit()) Build.SUPPORTED_64_BIT_ABIS else Build.SUPPORTED_32_BIT_ABIS
                ZipFile(info.sourceDir).use { zip ->
                    val abi = abis.firstOrNull { zip.getEntry("lib/$it/liblibretrodroid.so") != null }
                    abi != null && zip.getEntry("lib/$abi/$name") != null
                }
            }.getOrDefault(false)
        }
    }
}

/**
 * Abre el juego en [EmuActivity], en una tarea propia: si fuera la del lanzador, tocar el icono de K'Os (que es singleTask)
 * cerraría el juego.
 */
fun startBuiltin(context: Context, system: SystemDef, game: Game, core: String): LaunchResult {
    if (!builtinInstalled(context, core)) return LaunchResult.Failed(S.EMULATOR_MISSING.s(Launch.Builtin(core).label))
    val intent = Intent(context, EmuActivity::class.java)
        .putExtra(EXTRA_CORE, core)
        .putExtra(EXTRA_ROM, game.file.absolutePath)
        .putExtra(EXTRA_SYSTEM, system.id)
        .putExtra(EXTRA_TITLE, game.title)
    if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return try {
        context.startActivity(intent, Dual.gameOptions(context, system))
        LaunchResult.Started
    } catch (e: Exception) {
        LaunchResult.Failed(S.LAUNCH_FAILED.s(system.name))
    }
}

/** Páginas del menú del motor integrado; [Resume] es la pregunta al abrir un juego dejado a medias. */
private enum class Page { Main, Settings, Buttons, Options, Resume }

/** Filas de «Pantalla, sonido y mando». */
private enum class EmuSetting { Hz, Output, Bezel, Latency, Stick, Buttons }

/**
 * Juego con un núcleo libretro dentro de K'Os (LibretroDroid), en su propio proceso y en su propia tarea: al salir se
 * cierra entero y el lanzador no carga con el núcleo. Si se vuelve a K'Os sin salir, el juego espera detrás, en pausa.
 * SELECT + START, o atrás desde el mando de la tele o la pantalla, abre el menú del juego.
 */
class EmuActivity : ComponentActivity() {
    private var view: GLRetroView? = null
    private var core = ""
    private var sram: SramKeeper? = null
    private var state: File? = null

    /** El estado automático de este juego: fijo, porque al cambiar de juego el intent ya es el del otro. */
    private var auto: File? = null

    /** Ya se sabe si se sigue o se empieza de cero; hasta entonces no se escribe nada ([saveScope]). */
    @Volatile private var settled = false

    /** Lo que se guarda va por aquí, fuera del hilo principal; [turn], para tocar el estado del núcleo de uno en uno. */
    private val saver = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val turn = Mutex()
    private var saving: Job? = null

    /** Hilo de apoyo: recibe las fotos de la pantalla y cierra el proceso si el núcleo se cuelga ([armed]). */
    private val helper by lazy { HandlerThread("kos-emu").apply { start() }.let { Handler(it.looper) } }
    private val hung = Runnable {
        Log.e(TAG, "core=$core hung")
        Process.killProcess(Process.myPid())
    }

    /** Lo pulsado en el núcleo, por puerto y tecla, y el orden en que se han usado los mandos (su puerto). */
    private val sent = HashSet<Pair<Int, Int>>()
    private val ports = ArrayList<Int>()
    private val gates = HashMap<Int, PadGate>()
    private val triggers = HashMap<Int, Triggers>()

    /** Botones cambiados (del mando al núcleo) y si la palanca hace de cruceta, por sistema. */
    private var buttons by mutableStateOf(emptyMap<Int, Int>())
    private var stick by mutableStateOf(false)

    private val handler = Handler(Looper.getMainLooper())
    private val createdAt = SystemClock.elapsedRealtime()
    private var firstFrameMs = -1L
    private var frames = 0
    private var ready = false
    private var leaving = false

    /** El motor ha dado un error: ya no se cierra bien. */
    private var broken = false

    /** Lo que falta para abrir el juego mientras se cierra el anterior. */
    private var waiting: (() -> Unit)? = null

    /** Android ha recreado la actividad: se sigue donde estaba, sin preguntar. */
    private var recreated = false

    /** Se está cambiando a otro juego, pedido con este aún abierto. */
    private var switching = false

    /** Se ha vuelto a este juego desde fuera: puede que K'Os ya no sea lo que hay debajo. */
    private var returned = false

    /** Las preferencias del lanzador; aquí solo se leen. */
    private val kos by lazy { getSharedPreferences("kos", MODE_PRIVATE) }
    private val keep by lazy { kos.getBoolean("keep_game", true) }

    /** Modo rendimiento, fijo desde que se abre el juego. */
    private var perf by mutableStateOf(false)
    private var screen: ScreenRate? = null
    private var scaler: OutputScaler? = null
    private val heat = HeatWatch(this) { cool() }
    private var heatTold = false

    /** Otra app se ha quedado con el sonido. */
    private var muted = false

    /** Y para siempre: Android no lo devuelve solo. Se vuelve a pedir en cuanto se toque el juego ([regainFocus]). */
    private var focusLost = false
    private val focus by lazy {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .setOnAudioFocusChangeListener({ change ->
                when (change) {
                    AudioManager.AUDIOFOCUS_GAIN -> muted = false
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> muted = true
                    AudioManager.AUDIOFOCUS_LOSS -> {
                        muted = true
                        focusLost = true
                    }
                }
                view?.audioEnabled = !muted && !menuOpen
            }, handler)
            .build()
    }

    /** Menú encima del juego: mientras está abierto el núcleo está en pausa y no recibe ninguna tecla. */
    private var menuOpen by mutableStateOf(false)
    private var page by mutableStateOf(Page.Main)
    private var rows by mutableStateOf(listOf(EmuRow.Continue, EmuRow.Exit))
    private var selected by mutableStateOf(0)
    private var settingSel by mutableStateOf(0)
    private var buttonSel by mutableStateOf(0)
    private var resumeSel by mutableStateOf(0)
    private var resumeImage by mutableStateOf<ImageBitmap?>(null)

    /** Primera fila a la vista donde la dejó el dedo, y en qué página. */
    private var held by mutableStateOf<Pair<Any, Int>?>(null)
    private val place get() = page to optionCat
    private val asking get() = menuOpen && page == Page.Resume

    /** Ranura elegida para guardar y cargar (se recuerda mientras dura el juego) y las que tienen algo. */
    private var slot by mutableStateOf(1)
    private var slotsUsed by mutableStateOf(emptySet<Int>())

    /** Cómo estaba el juego antes de cargar una ranura, para deshacerlo. */
    @Volatile private var undo: ByteArray? = null

    /** Velocidad elegida en el menú; vuelve a x1 al abrirlo y al pausar. */
    private var speed by mutableStateOf(1)

    /** Discos del juego y el puesto (desde 0); se leen tras el primer fotograma. */
    private var disks by mutableStateOf(0)
    private var disk by mutableStateOf(0)

    /** Filtro de imagen: se recuerda por sistema. */
    private var shade by mutableStateOf(EmuFilter.None)
    private var lines: View? = null
    private var grid: CoverView? = null
    private var tube: CoverView? = null
    private var bezel: BezelView? = null
    private var bezelOn by mutableStateOf(true)

    /** Pantalla y sonido: valen para todos los juegos. */
    private var hzAuto by mutableStateOf(true)
    private var output by mutableStateOf(OutputSize.Auto)
    private var latency by mutableStateOf(AudioLatency.Normal)

    /** Botón que se está cambiando: el siguiente que se pulse hará de él. */
    private var capturing by mutableStateOf<Int?>(null)

    /** SELECT mantenido abre el menú, como SELECT + START. */
    private val holdSelect = Runnable { openMenu() }
    private val system get() = intent.getStringExtra(EXTRA_SYSTEM)
    private val shadeKey get() = "@shader_$system"
    private val padKey get() = "@pad_$system"
    private val stickKey get() = "@stick_$system"
    private val bezelKey get() = "${BEZEL}_$system"
    private val tv by lazy { isTelevision(this) }

    /** Opciones del núcleo, abiertas desde el menú. */
    private var options by mutableStateOf(emptyList<CoreOption>())
    private var optionSel by mutableStateOf(0)

    /** Con muchas opciones, primero se elige categoría: la lista de categorías, la elegida en ella y la abierta. */
    private var cats by mutableStateOf(emptyList<String>())
    private var catSel by mutableStateOf(0)
    private var optionCat by mutableStateOf<String?>(null)
    private val inCats get() = cats.isNotEmpty() && optionCat == null

    /** Las opciones a la vista: todas, o las de la categoría abierta. */
    private val shown get() = if (cats.isEmpty()) options else options.filter { it.category == optionCat }

    /** Opciones elegidas, por núcleo: preferencias propias de este proceso; las "kos" son del lanzador. */
    private val optionPrefs by lazy { getSharedPreferences("emu_options", MODE_PRIVATE) }

    /** Capa raíz, la vista del menú (null hasta que se abre) y la ROM para su título. */
    private var frame: FrameLayout? = null
    private var menu: ComposeView? = null
    private var menuRom: File? = null

    /** Se está guardando o cargando: el menú no atiende hasta que acabe. */
    private var busy = false

    /** Última dirección de la cruceta analógica (HAT) en el menú, para moverse una vez por pulsación. */
    private var hat = 0
    private var hatX = 0

    /** Cruceta (HAT) mantenida arriba o abajo en el menú: tras una pausa, sigue pasando filas sola. */
    private val hatRepeat = object : Runnable {
        override fun run() {
            if (!menuOpen || hat == 0) return
            if (!busy) move(hat)
            handler.postDelayed(this, HAT_REPEAT_MS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        alive += this
        // El juego que estaba abierto puede no ser aquel con el que nació la actividad (ver [onNewIntent]).
        savedInstanceState?.getBundle(SAVED_GAME)?.let { intent.replaceExtras(it) }
        recreated = savedInstanceState?.getBoolean(SAVED_ASK) == false
        returned = savedInstanceState != null
        val core = builtinCore(intent.getStringExtra(EXTRA_CORE))
        val rom = intent.getStringExtra(EXTRA_ROM)?.let(::File)?.takeIf { it.isFile && it.canRead() }
        // Las preferencias (idioma, botones, efectos, tema) se leen siempre al arrancar, abra o no el menú.
        loadMenuPrefs()
        if (core == null || rom == null) return fail()
        this.core = core
        fullScreen()
        perf = performanceMode(this, kos)
        if (perf) sustainPerformance(this)

        val root = Environment.getExternalStorageDirectory()
        sram = SramKeeper(sramFile(rom, File(root, "RetroArch/saves"), coreFolder(core)))
        state = stateFile(root, core, rom).also { auto = autoFile(it, system) }

        // Recién salido de otro juego, su actividad puede seguir cerrándose, y el motor es uno por proceso: se espera.
        if (alive.size == 1) return open(core, rom)
        waiting = { open(core, rom) }
        setContentView(loadingView(intent.getStringExtra(EXTRA_TITLE) ?: rom.nameWithoutExtension))
    }

    /** La actividad anterior ya se ha cerrado, y con ella el motor. */
    private fun proceed() {
        if (alive.size != 1 || leaving || isFinishing) return
        waiting?.also { waiting = null }?.invoke()
    }

    private fun open(core: String, rom: File) {
        // Un .zip o .7z se descomprime antes, fuera del hilo principal: los núcleos integrados no los abren (los de
        // recreativas sí, y lo reciben tal cual). El guardado y los estados siguen saliendo del archivo original.
        if (!needsUnpacking(core, rom)) return start(rom, rom)
        setContentView(loadingView(intent.getStringExtra(EXTRA_TITLE) ?: rom.nameWithoutExtension))
        lifecycleScope.launch {
            val game = withContext(Dispatchers.IO) { runCatching { unpackedRom(rom, core, File(cacheDir, "roms")) } }
            game.onSuccess { start(rom, it) }.onFailure { e ->
                val problem = (e as? RomArchiveException)?.problem ?: ArchiveProblem.Broken
                val full = noSpace(e)
                Log.w(TAG, "core=$core unpack_failed=${if (full) "NoSpace" else problem}")
                fail(
                    when {
                        full -> S.EMU_NO_SPACE.s(rom.name)
                        problem == ArchiveProblem.NoGame -> S.ROM_ARCHIVE_NO_GAME.s(rom.name)
                        problem == ArchiveProblem.TooBig -> S.ROM_ARCHIVE_TOO_BIG.s(rom.name, MAX_UNPACKED / (1024 * 1024))
                        else -> S.ROM_ARCHIVE_BROKEN.s(rom.name)
                    },
                )
            }
        }
    }

    /** Lo que se ve mientras se descomprime. Con vistas de Android: en una tele, cargar Compose para esto tarda más. */
    private fun loadingView(title: String): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        fun line(text: String, size: Float, color: Int) = TextView(context).also {
            it.text = text
            it.textSize = size
            it.setTextColor(color)
            it.gravity = Gravity.CENTER
            val side = (32 * resources.displayMetrics.density).toInt()
            it.setPadding(side, side / 3, side, 0)
            addView(it)
        }
        addView(ProgressBar(context), LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        line(title, 20f, 0xFFFFFFFF.toInt())
        line(S.EMU_LOADING.s, 15f, 0xFFA0A4B0.toInt())
    }

    /** Arranca el núcleo con [game]: el juego elegido, [rom], o lo descomprimido de él. */
    private fun start(rom: File, game: File) {
        val core = this.core
        val root = Environment.getExternalStorageDirectory()
        val saved = sram?.load()
        if (sram?.blocked == true) {
            Log.w(TAG, "core=$core sram_unreadable")
            toast(S.EMU_SRAM_UNREADABLE, long = true)
        }
        hzAuto = !optionPrefs.getBoolean(HZ_KEEP, false)
        output = OutputSize.entries.getOrElse(optionPrefs.getInt(OUTPUT, 0)) { OutputSize.Auto }
        bezelOn = optionPrefs.getBoolean(bezelKey, true)
        latency = AudioLatency.entries.getOrElse(optionPrefs.getInt(LATENCY, -1)) { usualLatency(perf, hasLowLatency(this)) }
        stick = optionPrefs.getBoolean(stickKey, stickAsDpad(core))
        buttons = decodePad(optionPrefs.getString(padKey, null))

        // El núcleo va por su nombre: sin extraer las bibliotecas (lo normal), no está en nativeLibraryDir y
        // el enlazador lo encuentra dentro del APK; extraídas, también lo busca allí.
        val data = GLRetroViewData(this).apply {
            // Uno descargado va por su ruta; los del APK, por su nombre.
            coreFilePath = CoreStore.path(this@EmuActivity, core)?.absolutePath ?: coreLibrary(core)
            gameFilePath = game.absolutePath
            systemDirectory = File(root, "RetroArch/system").absolutePath
            savesDirectory = File(root, "RetroArch/saves").absolutePath
            saveRAMState = saved
            preferLowLatencyAudio = true
            audioBufferFrames = audioFrames(latency, Build.VERSION.SDK_INT)
            performanceHint = perf
            shade = EmuFilter.entries.getOrElse(optionPrefs.getInt(shadeKey, 0)) { EmuFilter.None }
            shader = shaderOf(shade)
            // Las opciones del núcleo que se cambiaron en el menú, desde el arranque.
            variables = savedOptions(core, optionPrefs.all).map { (key, value) -> Variable(key, value, "") }.toTypedArray()
        }
        val view = GLRetroView(this, data)
        this.view = view
        lifecycle.addObserver(view)
        screen = ScreenRate(this, view, tv).also { it.auto = hzAuto }
        scaler = OutputScaler(view, perf).also { it.choice = output; it.heavy = shade in HEAVY_FILTERS }
        val frame = FrameLayout(this).apply { addView(view, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)) }
        lines = ScanlinesView(this).also {
            it.visibility = if (shade == EmuFilter.Lines) View.VISIBLE else View.GONE
            frame.addView(it, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }
        grid = GridView(this, LCD_SIZES[system]).also {
            it.visibility = if (shade == EmuFilter.Grid) View.VISIBLE else View.GONE
            frame.addView(it, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }
        tube = TubeView(this).also {
            it.visibility = if (shade == EmuFilter.Tube) View.VISIBLE else View.GONE
            frame.addView(it, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }
        frame.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) frame.post(::arrange)
        }
        system?.let { id ->
            lifecycleScope.launch {
                val found = withContext(Dispatchers.IO) { loadBezel(id) } ?: return@launch
                bezel = BezelView(this@EmuActivity, found)
                // Justo encima del juego y debajo de los filtros.
                frame.addView(bezel, 1, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
                arrange()
            }
        }
        this.frame = frame
        menuRom = rom
        // El menú (Compose) se crea la primera vez que se abre: así el juego arranca sin cargarlo.
        setContentView(frame)
        // Tras descomprimir, onStart ya pasó sin juego: el autoguardado empieza ahora.
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) startTimers()

        lifecycleScope.launch {
            // Contar cada fotograma despierta el hilo principal decenas de veces por segundo: solo para el
            // diagnóstico de depuración. Si no, basta con el primero.
            if (BuildConfig.DEBUG) view.getGLRetroEvents().collect { event ->
                if (event !is GLRetroView.GLRetroEvents.FrameRendered) return@collect
                frames++
                firstFrame()
            } else {
                view.getGLRetroEvents().first { it is GLRetroView.GLRetroEvents.FrameRendered }
                firstFrame()
            }
        }
        lifecycleScope.launch {
            view.getGLRetroErrors().collect { error ->
                Log.w(TAG, "core=$core error=$error")
                fail()
            }
        }
    }

    private fun firstFrame() {
        if (ready) return
        val view = view ?: return
        ready = true
        firstFrameMs = SystemClock.elapsedRealtime() - createdAt
        // Después del que pone el motor al cargar: al pausar se avisa al revés, así que este va antes y aún hay imagen.
        lifecycle.addObserver(guard)
        // Sin decidir nada sobre este juego ([settled]), así que al pausar no se guarda: sigue como se dejó.
        if (switching) return recreate()
        readDisks()
        checkSram(view)
        if (perf) lighten(view)
        screen?.apply()
        arrange()
        val auto = resumable()
        when {
            auto == null -> {
                settled = true
                if (menuOpen) {
                    pauseCore()
                    fillMenu(view)
                }
            }
            recreated -> resume(auto)
            else -> ask(auto)
        }
    }

    /** Cuántos discos tiene el juego y cuál está puesto: el núcleo lo sabe ya cargado, en su hilo. */
    private fun readDisks() {
        val view = view ?: return
        lifecycleScope.launch {
            val (count, current) = withContext(Dispatchers.IO) {
                if (core == "swanstation") 0 to 0 else runCatching { view.getAvailableDisks(true) to view.getCurrentDisk(true) }.getOrDefault(0 to 0)
            }
            disks = count
            disk = current.coerceIn(0, (count - 1).coerceAtLeast(0))
        }
    }

    /** Si el núcleo no aceptó el guardado que había, antes de escribir otro se aparta una copia. */
    private fun checkSram(view: GLRetroView) {
        if (view.sramRestored != false) return
        sram?.rejected = true
        Log.w(TAG, "core=$core sram_rejected")
        lifecycleScope.launch {
            // Un juego que no guarda así (tamaño 0) no va a escribir nada: no hay de qué avisar.
            val size = withContext(Dispatchers.IO) { runCatching { view.serializeSRAM(true).size }.getOrDefault(0) }
            if (size > 0) toast(S.EMU_SRAM_REJECTED, long = true)
        }
    }

    /** En modo rendimiento, las opciones ligeras del núcleo que la persona no haya elegido. No se guardan como suyas. */
    private fun lighten(view: GLRetroView) {
        val touched = savedOptions(core, optionPrefs.all).mapTo(HashSet()) { it.first }
        view.queueEvent {
            val changes = profileChanges(core, readOptions(view), touched)
            if (changes.isNotEmpty()) runCatching { view.updateVariables(*changes.map { (key, value) -> Variable(key, value, "") }.toTypedArray()) }
        }
    }

    /** Muy caliente y con un filtro CRT de los que cuestan: zFast por esta vez, sin cambiar el elegido. */
    private fun cool() {
        if (shade !in HOT_FILTERS) return
        Log.w(TAG, "core=$core hot")
        show(EmuFilter.ZFast)
        if (!heatTold) toast(S.EMU_HOT, long = true)
        heatTold = true
    }

    // Autoguardado y diagnóstico, solo con el juego a la vista: al pararse, ya se ha guardado todo.
    override fun onStart() {
        super.onStart()
        if (view == null) return
        startTimers()
    }

    private fun startTimers() {
        if (BuildConfig.DEBUG) handler.postDelayed(report, REPORT_MS)
        handler.postDelayed(autosave, AUTOSAVE_MS)
        handler.postDelayed(shape, SHAPE_MS)
        screen?.start()
        heat.start()
    }

    override fun onRestart() {
        super.onRestart()
        returned = true
    }

    override fun onStop() {
        handler.removeCallbacks(report)
        handler.removeCallbacks(autosave)
        handler.removeCallbacks(shape)
        screen?.stop()
        heat.stop()
        await(saving)
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBundle(SAVED_GAME, intent.extras)
        // Con la pregunta en pantalla o con otro juego de camino, al volver hay que preguntar.
        outState.putBoolean(SAVED_ASK, switching || asking)
    }

    /** K'Os pide un juego con este aún abierto detrás: si es el mismo, se sigue; si es otro, se cambia a él. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (listOf(EXTRA_ROM, EXTRA_CORE).all { intent.getStringExtra(it) == this.intent.getStringExtra(it) } || leaving) return
        setIntent(intent)
        switching = true
        // A medio cargar, el motor no se puede cerrar: lo hará el primer fotograma.
        if (ready || view == null) recreate()
    }

    /** Lo que el menú necesita de las preferencias del lanzador (este proceso no lo tiene cargado). */
    private fun loadMenuPrefs() {
        if (I18n.choice == null) I18n.choice = Lang.entries.getOrNull(kos.getInt("lang", -1))
        loadFx(this, kos)
        Pad.nintendo = kos.getBoolean("pad_nintendo", false)
        loadSkin(kos)
    }

    /** Añade el menú encima del juego, una sola vez. */
    private fun addMenu() {
        if (menu != null) return
        val frame = frame ?: return
        val rom = menuRom ?: return
        menu = menuView(rom).also { frame.addView(it, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)) }
    }

    /** El menú, con el aspecto del de RetroArch y el tema del lanzador. */
    private fun menuView(rom: File): ComposeView {
        val def = system.let { id -> SYSTEMS.firstOrNull { it.id == id } }
        val title = intent.getStringExtra(EXTRA_TITLE) ?: rom.nameWithoutExtension
        val touch = EmuTouch(::pick, ::nudge, { if (!busy && capturing == null) move(it) }, { if (!busy && !asking) back() })
        return ComposeView(this).apply {
            isFocusable = false
            setContent { if (menuOpen) EmuMenu(menuPage(title), def?.let { colorOf(it) } ?: Muted, touch) }
        }
    }

    private fun menuPage(title: String): EmuPage = when {
        page == Page.Resume -> EmuPage(title, resumeLines(), resumeSel, S.HINTS_MENU.s, MENU_ROWS, image = resumeImage, first = firstRow)
        // Las categorías, con cuántas opciones tiene cada una.
        page == Page.Options && inCats -> EmuPage(
            S.EMU_MENU_OPTIONS.s, cats.map { cat -> MenuLine(cat, options.count { it.category == cat }.toString(), arrows = false) },
            catSel, S.EMU_MENU_HINTS_CATEGORIES.s, OPTION_ROWS, OPTIONS_WIDTH, first = firstRow,
        )
        page == Page.Options -> EmuPage(
            optionCat?.let { "${S.EMU_MENU_OPTIONS.s} · $it" } ?: S.EMU_MENU_OPTIONS.s,
            // La elegida se lee entera (ocupa las líneas que necesite); las demás, recortadas.
            shown.mapIndexed { i, it -> if (i == optionSel) MenuLine(it.name, it.value) else MenuLine(clip(it.name, 44), clip(it.value, 22)) },
            optionSel, S.EMU_MENU_HINTS_OPTIONS.s, OPTION_ROWS, OPTIONS_WIDTH, first = firstRow,
        )
        page == Page.Settings -> EmuPage(
            S.EMU_MENU_SETTINGS.s, EmuSetting.entries.map(::settingLine), settingSel, S.EMU_MENU_HINTS_OPTIONS.s, MENU_ROWS, OPTIONS_WIDTH,
            note = when (EmuSetting.entries[settingSel]) {
                EmuSetting.Latency -> S.EMU_LATENCY_NOTE.s
                EmuSetting.Bezel -> S.EMU_BEZEL_NOTE.s("${system.orEmpty()}.png")
                else -> null
            },
            first = firstRow,
        )
        page == Page.Buttons -> EmuPage(S.EMU_MENU_BUTTONS.s, buttonLines(), buttonSel, S.EMU_MENU_HINTS_CATEGORIES.s, MENU_ROWS, first = firstRow)
        else -> EmuPage(title, rows.map(::mainLine), selected, S.HINTS_MENU.s, MENU_ROWS, first = firstRow)
    }

    private fun resumeLines() = listOf(MenuLine(S.EMU_RESUME.s), MenuLine(S.EMU_RESUME_FRESH.s))

    private fun mainLine(row: EmuRow): MenuLine {
        val slotText = if (slot in slotsUsed) S.EMU_MENU_SLOT.s(slot) else S.EMU_MENU_SLOT_EMPTY.s(slot)
        return when (row) {
            EmuRow.Continue -> MenuLine(S.MENU_CONTINUE.s)
            EmuRow.Save -> MenuLine(S.MENU_SAVE.s, slotText)
            EmuRow.Load -> MenuLine(S.MENU_LOAD.s, slotText)
            EmuRow.Undo -> MenuLine(S.EMU_MENU_UNDO.s)
            EmuRow.Disk -> MenuLine(S.EMU_MENU_DISK.s, "${disk + 1}/$disks")
            EmuRow.Speed -> MenuLine(S.EMU_MENU_SPEED.s, "x$speed")
            EmuRow.Filter -> MenuLine(S.FILTER.s, if (perf && shade in HEAVY_FILTERS) S.EMU_FILTER_HEAVY.s(shade.label) else shade.label)
            EmuRow.Settings -> MenuLine(S.EMU_MENU_SETTINGS.s)
            EmuRow.Options -> MenuLine(S.EMU_MENU_OPTIONS.s)
            EmuRow.Restart -> MenuLine(S.MENU_RESTART.s)
            EmuRow.Exit -> MenuLine(S.MENU_EXIT.s)
        }
    }

    private fun settingLine(row: EmuSetting): MenuLine = when (row) {
        EmuSetting.Hz -> MenuLine(S.EMU_MENU_HZ.s, if (hzAuto) S.AUTOMATIC.s else S.EMU_HZ_KEEP.s)
        EmuSetting.Output -> MenuLine(
            S.EMU_MENU_OUTPUT.s,
            when (output) { OutputSize.Auto -> S.EMU_OUTPUT_AUTO.s; OutputSize.Full -> S.EMU_OUTPUT_FULL.s; OutputSize.P720 -> "720p" },
        )
        EmuSetting.Bezel -> MenuLine(S.EMU_MENU_BEZEL.s, if (bezel == null) S.EMU_BEZEL_NONE.s else if (bezelOn) S.EMU_YES.s else S.FX_NONE.s)
        EmuSetting.Latency -> MenuLine(
            S.EMU_MENU_LATENCY.s,
            when (latency) { AudioLatency.Low -> S.EMU_LATENCY_LOW; AudioLatency.Normal -> S.EMU_LATENCY_NORMAL; AudioLatency.High -> S.EMU_LATENCY_HIGH }.s,
        )
        EmuSetting.Stick -> MenuLine(S.EMU_MENU_STICK.s, if (stick) S.EMU_YES.s else S.FX_NONE.s)
        EmuSetting.Buttons -> MenuLine(S.EMU_MENU_BUTTONS.s)
    }

    /** Cada botón de la consola con el del mando que lo hace, y al final, dejarlos como venían. */
    private fun buttonLines(): List<MenuLine> = PAD_BUTTONS.map { (code, name) ->
        val source = PAD_BUTTONS[sourceOf(buttons, code)].orEmpty()
        MenuLine(name, if (capturing == code) S.EMU_BUTTONS_PRESS.s else Pad.caps(source), arrows = false)
    } + MenuLine(S.SHELL_RESET.s)

    /** Pantalla completa, sin barras, encendida y en el modo juego de la tele. */
    private fun fullScreen() {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= 30) window.setPreferMinimalPostProcessing(true)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private fun toast(text: S, long: Boolean = false) = Toast.makeText(this, text.s, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()

    private val shape = object : Runnable {
        override fun run() {
            arrange()
            handler.postDelayed(this, SHAPE_MS)
        }
    }

    /** Fotogramas de los últimos 5 s y lo que tardó el primero. Solo el núcleo y cifras. */
    private val report = object : Runnable {
        override fun run() {
            Log.i(TAG, "core=$core frames_5s=$frames first_frame_ms=$firstFrameMs")
            frames = 0
            handler.postDelayed(this, REPORT_MS)
        }
    }

    private val autosave = object : Runnable {
        override fun run() {
            // Si el anterior sigue en ello (una tarjeta lenta), este se salta.
            if (saving?.isActive != true) persist(pausing = false)
            handler.postDelayed(this, AUTOSAVE_MS)
        }
    }

    /**
     * Guarda la partida y, al pausar, el estado para seguir donde está ([saveScope]). Vuelve al momento: lo hace [saver].
     * Primero se saca todo del núcleo y después se escribe: con una tarjeta lenta, el motor puede pararse a mitad.
     */
    private fun persist(pausing: Boolean) {
        val view = view ?: return
        if (!ready) return
        val before = saving?.takeIf { it.isActive }
        val deadline = SystemClock.elapsedRealtime() + SAVE_WAIT_MS
        saving = saver.launch {
            val shot = turn.withLock { capture(view, pausing, deadline) }
            // Las escrituras, en el orden en que se pidieron.
            before?.join()
            store(shot)
        }
    }

    /** Lo sacado del núcleo, a falta de escribirlo. */
    private class Shot(val sram: ByteArray? = null, val state: ByteArray? = null, val thumb: ByteArray? = null)

    private fun capture(view: GLRetroView, pausing: Boolean, deadline: Long): Shot {
        // Se mira aquí, con el turno: puede que se estuviera cargando el estado.
        val scope = saveScope(settled, pausing, keep, sram?.blocked == true)
        if (scope == SaveScope.Nothing) return Shot()
        val saved = runCatching { view.serializeSRAM(true) }
            // El núcleo responde: el último estado cargado no lo ha tumbado.
            .onSuccess { if (optionPrefs.contains(LOADING)) optionPrefs.edit().remove(LOADING).apply() }
            .onFailure { Log.w(TAG, "core=$core sram_save_failed=${it.javaClass.simpleName}") }
            .getOrNull()
        // Pasado el plazo, el motor ya está parado y sin OpenGL: pedirle el estado podría tumbarlo.
        if (scope != SaveScope.All || SystemClock.elapsedRealtime() >= deadline) return Shot(saved)
        val state = runCatching { view.serializeState(true) }
            .onFailure { Log.w(TAG, "core=$core auto_save_failed=${it.javaClass.simpleName}") }
            .getOrNull()?.takeIf { it.isNotEmpty() } ?: return Shot(saved)
        return Shot(saved, state, runCatching { snapshot(view) }.getOrNull())
    }

    /** Escribe el guardado, si cambió, y después el estado: así este nunca queda más viejo. */
    private fun store(shot: Shot) {
        shot.sram?.let { bytes ->
            runCatching { sram?.write(bytes) }
                .onSuccess { if (it == SramWrite.Refused) Log.i(TAG, "core=$core sram_empty") }
                .onFailure { Log.w(TAG, "core=$core sram_save_failed=${it.javaClass.simpleName}") }
        }
        val target = auto ?: return
        val state = shot.state ?: return
        runCatching {
            writeAtomically(target, state)
            // Mejor sin foto que con la de otro momento.
            if (shot.thumb == null || runCatching { writeAtomically(thumbFile(target), shot.thumb) }.isFailure) thumbFile(target).delete()
        }.onFailure { Log.w(TAG, "core=$core auto_save_failed=${it.javaClass.simpleName}") }
    }

    /** Espera a que [job] acabe, pero no más de lo que aguanta Android sin dar la app por colgada. */
    private fun await(job: Job?) {
        if (job?.isActive == true) runBlocking { withTimeoutOrNull(SAVE_WAIT_MS) { job.join() } }
    }

    /** Foto pequeña de lo que se ve, o null si no llega enseguida. */
    private fun snapshot(view: GLRetroView): ByteArray? {
        if (view.width <= 0 || view.height <= 0 || !view.holder.surface.isValid) return null
        val bitmap = Bitmap.createBitmap(THUMB_WIDTH, (THUMB_WIDTH * view.height / view.width).coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val done = CountDownLatch(1)
        val ok = AtomicBoolean(false)
        PixelCopy.request(view, bitmap, { result -> ok.set(result == PixelCopy.SUCCESS); done.countDown() }, helper)
        if (!done.await(THUMB_WAIT_MS, TimeUnit.MILLISECONDS) || !ok.get()) return null
        return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, 80, it) }.toByteArray()
    }

    /** El estado automático del que se puede seguir, si lo hay y «Mantener la partida» está encendido. */
    private fun resumable(): File? {
        if (!keep) return null
        val auto = auto ?: return null
        if (optionPrefs.getString(LOADING, null) == auto.path) {
            // La última vez que se cargó, el núcleo se llevó el proceso por delante.
            optionPrefs.edit().remove(LOADING).apply()
            if (auto.isFile) {
                Log.w(TAG, "core=$core auto_crashed")
                setAside(auto)
                toast(S.EMU_RESUME_FAILED, long = true)
            }
            return null
        }
        return auto.takeIf { canResume(it, sram?.target ?: return null) }
    }

    /** Pregunta si seguir donde se dejó, con el juego en pausa detrás. */
    private fun ask(auto: File) {
        val view = view ?: return
        releaseAll(view)
        handler.removeCallbacks(holdSelect)
        resumeSel = 0
        page = Page.Resume
        addMenu()
        menuOpen = true
        pauseCore()
        lifecycleScope.launch {
            resumeImage = withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(thumbFile(auto).path)?.asImageBitmap() }.getOrNull()
            }
        }
    }

    /** Sigue desde [auto]. Si no se puede cargar, se aparta y el juego empieza de cero. */
    private fun resume(auto: File) {
        val view = view ?: return
        busy = true
        if (!menuOpen) pauseCore()
        lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) {
                turn.withLock {
                    // Un estado roto puede tumbar al núcleo y con él al proceso: queda apuntado cuál era.
                    optionPrefs.edit().putString(LOADING, auto.path).commit()
                    val before = runCatching { view.serializeSRAM(true) }.getOrNull()
                    runCatching { view.unserializeState(auto.readBytes(), true) }.getOrDefault(false).also { ok ->
                        if (!ok) {
                            // A medio cargar puede haber dejado cualquier cosa: se arranca de nuevo, con el guardado de antes.
                            runCatching { view.reset(true) }
                            if (hasContent(before)) runCatching { view.unserializeSRAM(before!!, true) }
                            setAside(auto)
                        }
                        settled = true
                    }
                }
            }
            busy = false
            if (ok) handler.postDelayed({ optionPrefs.edit().remove(LOADING).apply() }, SETTLED_MS)
            else {
                optionPrefs.edit().remove(LOADING).apply()
                Log.w(TAG, "core=$core auto_load_failed")
                toast(S.EMU_RESUME_FAILED, long = true)
            }
            if (leaving) return@launch
            if (menuOpen) closeMenu() else resumeCore()
        }
    }

    /**
     * Antes de que el motor se pare y después de que siga. Al pausar el núcleo aún tiene su contexto de OpenGL, que
     * hace falta para sacar el estado de los que pintan con la GPU.
     */
    private val guard = LifecycleEventObserver { _, event ->
        when (event) {
            Lifecycle.Event.ON_PAUSE -> pausing()
            Lifecycle.Event.ON_RESUME -> resuming()
            else -> Unit
        }
    }

    private fun pausing() {
        val view = view ?: return
        // Con el núcleo colgado, el motor espera al hilo de dibujo sin límite: antes de eso, fuera.
        helper.postDelayed(hung, HUNG_MS)
        handler.removeCallbacks(holdSelect)
        speed = 1
        view.frameSpeed = 1
        sent.clear()
        gates.clear()
        screen?.running = false
        persist(pausing = true)
        await(saving)
        getSystemService(AudioManager::class.java).abandonAudioFocusRequest(focus)
    }

    private fun resuming() {
        val view = view ?: return
        helper.removeCallbacks(hung)
        // Al volver, LibretroDroid reanuda el juego por su cuenta: con el menú abierto debe seguir en pausa.
        if (menuOpen || busy) return pauseCore()
        screen?.running = true
        gainFocus()
    }

    override fun onPause() {
        // Llega con el motor ya parado.
        helper.removeCallbacks(hung)
        super.onPause()
    }

    private fun gainFocus() {
        // Aunque no lo den (una llamada), se juega: solo se calla si luego lo quita otra app.
        muted = false
        focusLost = false
        getSystemService(AudioManager::class.java).requestAudioFocus(focus)
        view?.audioEnabled = true
    }

    /** Otra app se quedó con el sonido (un vídeo en la otra pantalla) y se ha vuelto a jugar. */
    private fun regainFocus() {
        if (focusLost && !menuOpen && !busy && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) gainFocus()
    }

    /** Los botones llegan por [press]. El volumen no cuenta: puede ser para lo que suena en la otra pantalla. */
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) regainFocus()
        return super.dispatchTouchEvent(event)
    }

    /**
     * Para el núcleo y el sonido. El hilo de dibujo sigue vivo, con su contexto de OpenGL, y atiende lo que se le
     * encargue (guardar, cargar, reiniciar); solo deja de pedirle fotogramas al núcleo.
     */
    private fun pauseCore() {
        val view = view ?: return
        view.audioEnabled = false
        screen?.running = false
        // Hasta que acabe el fotograma a medias; si el núcleo se ha colgado, el menú se abre igual para poder salir.
        val idle = CountDownLatch(1)
        view.queueEvent(idle::countDown)
        idle.await(SAVE_WAIT_MS, TimeUnit.MILLISECONDS)
        LibretroDroid.pause()
    }

    private fun resumeCore() {
        val view = view ?: return
        // Con la actividad en pausa, el motor seguirá él solo al volver.
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        LibretroDroid.resume()
        screen?.running = true
        gainFocus()
    }

    /** Suelta en el núcleo todo lo pulsado, para que nada se quede apretado mientras está el menú. */
    private fun releaseAll(view: GLRetroView) {
        sent.forEach { (port, code) -> view.sendKeyEvent(KeyEvent.ACTION_UP, code, port) }
        sent.clear()
        gates.clear()
        for (port in 0 until ports.size.coerceAtLeast(1)) {
            view.sendMotionEvent(GLRetroView.MOTION_SOURCE_DPAD, 0f, 0f, port)
            view.sendMotionEvent(GLRetroView.MOTION_SOURCE_ANALOG_LEFT, 0f, 0f, port)
            view.sendMotionEvent(GLRetroView.MOTION_SOURCE_ANALOG_RIGHT, 0f, 0f, port)
        }
    }

    private fun openMenu() {
        val view = view ?: return
        if (menuOpen || leaving || busy) return
        handler.removeCallbacks(holdSelect)
        speed = 1
        view.frameSpeed = 1
        releaseAll(view)
        // Mientras carga no hay nada que pausar (y el motor aún no puede): lo hará el primer fotograma.
        if (ready) pauseCore()
        fillMenu(view)
        addMenu()
        menuOpen = true
    }

    /** Lo que enseña el menú, desde su primera página. */
    private fun fillMenu(view: GLRetroView) {
        val base = state
        slotsUsed = if (base == null) emptySet() else (1..STATE_SLOTS).filterTo(HashSet()) { slotFile(base, it).isFile }
        // Con el núcleo en pausa se pueden leer sus opciones sin pisarle.
        options = if (ready) categorize(readOptions(view), S.EMU_OPTIONS_OTHER.s) else emptyList()
        cats = optionCategories(options, S.EMU_OPTIONS_OTHER.s)
        catSel = 0
        optionCat = null
        rows = emuRows(ready, slotsUsed.isNotEmpty(), disks, options.isNotEmpty(), undo != null, extras = true)
        selected = 0
        held = null
        page = Page.Main
        capturing = null
        settingSel = 0
        buttonSel = 0
        optionSel = 0
        hat = 0
        hatX = 0
    }

    private fun closeMenu() {
        if (!menuOpen) return
        menuOpen = false
        page = Page.Main
        capturing = null
        resumeImage = null
        handler.removeCallbacks(hatRepeat)
        if (!ready) return
        // El filtro se puede haber elegido con el aparato ya caliente. Al cerrar, para poder pasar por todos en el menú.
        if (heat.severe) cool()
        view?.frameSpeed = speed
        resumeCore()
    }

    /** Las opciones que el núcleo declara, con su valor actual. */
    private fun readOptions(view: GLRetroView): List<CoreOption> =
        runCatching { view.getVariables().mapNotNull { coreOption(it.key, it.value, it.description, it.category) } }.getOrDefault(emptyList())

    /** La fila elegida de la página abierta. */
    private var cursor: Int
        get() = when (page) {
            Page.Main -> selected
            Page.Settings -> settingSel
            Page.Buttons -> buttonSel
            Page.Options -> if (inCats) catSel else optionSel
            Page.Resume -> resumeSel
        }
        set(value) = when (page) {
            Page.Main -> selected = value
            Page.Settings -> settingSel = value
            Page.Buttons -> buttonSel = value
            Page.Options -> if (inCats) catSel = value else optionSel = value
            Page.Resume -> resumeSel = value
        }

    private val count: Int
        get() = when (page) {
            Page.Main -> rows.size
            Page.Settings -> EmuSetting.entries.size
            Page.Buttons -> PAD_BUTTONS.size + 1
            Page.Options -> if (inCats) cats.size else shown.size
            Page.Resume -> 2
        }

    private val pageRows get() = if (page == Page.Options) OPTION_ROWS else MENU_ROWS
    private val firstRow get() = heldWindow(held?.takeIf { it.first == place }?.second, cursor, count, pageRows)

    /** Arriba y abajo: la fila, con la lista siguiéndola. */
    private fun move(delta: Int) {
        held = null
        cursor = moveRow(cursor, delta, count)
    }

    /** Tocar una fila la acepta; las que llevan un valor que se cambia, primero se eligen. */
    private fun pick(index: Int) {
        if (busy || index !in 0 until count) return
        if (capturing != null) {
            capturing = null
            return
        }
        val was = cursor
        held = place to firstRow
        cursor = index
        val valued = when (page) {
            Page.Main -> mainLine(rows[index]).value != null
            Page.Settings -> settingLine(EmuSetting.entries[index]).value != null
            Page.Options -> !inCats
            Page.Buttons, Page.Resume -> false
        }
        if (!valued || was == index) accept()
    }

    /** Las flechas ‹ › de una fila. */
    private fun nudge(index: Int, delta: Int) {
        if (busy || index !in 0 until count) return
        held = place to firstRow
        cursor = index
        change(delta)
    }

    /** Izquierda y derecha: la ranura, el disco o el valor de la opción. */
    private fun change(delta: Int) {
        when (page) {
            Page.Options -> if (!inCats) changeOption(delta)
            Page.Settings -> changeSetting(delta)
            Page.Buttons, Page.Resume -> Unit
            Page.Main -> when (rows.getOrNull(selected)) {
                EmuRow.Save, EmuRow.Load -> slot = cycle(slot - 1, delta, STATE_SLOTS) + 1
                EmuRow.Disk -> changeDisk(delta)
                EmuRow.Speed -> speed = cycle(speed - 1, delta, MAX_SPEED) + 1
                EmuRow.Filter -> {
                    show(EmuFilter.entries[cycle(shade.ordinal, delta, EmuFilter.entries.size)])
                    optionPrefs.edit().putInt(shadeKey, shade.ordinal).apply()
                }
                else -> Unit
            }
        }
    }

    private fun changeSetting(delta: Int) {
        val edit = optionPrefs.edit()
        when (EmuSetting.entries[settingSel]) {
            EmuSetting.Hz -> {
                hzAuto = !hzAuto
                screen?.auto = hzAuto
                edit.putBoolean(HZ_KEEP, !hzAuto)
            }
            EmuSetting.Output -> {
                output = OutputSize.entries[cycle(output.ordinal, delta, OutputSize.entries.size)]
                scaler?.choice = output
                edit.putInt(OUTPUT, output.ordinal)
            }
            EmuSetting.Bezel -> if (bezel != null) {
                bezelOn = !bezelOn
                arrange()
                edit.putBoolean(bezelKey, bezelOn)
            }
            EmuSetting.Latency -> {
                latency = AudioLatency.entries[cycle(latency.ordinal, delta, AudioLatency.entries.size)]
                edit.putInt(LATENCY, latency.ordinal)
            }
            EmuSetting.Stick -> {
                stick = !stick
                edit.putBoolean(stickKey, stick)
            }
            EmuSetting.Buttons -> Unit
        }
        edit.apply()
    }

    /**
     * Coloca la imagen en el hueco del marco, si hay uno puesto, y los filtros de encima justo sobre la imagen. Hasta el
     * primer fotograma no se sabe su proporción, y luego puede cambiar ([shape]): si todo sigue igual, no hace nada.
     */
    private fun arrange() {
        val view = view ?: return
        val frame = frame ?: return
        if (!ready || frame.width <= 0 || frame.height <= 0) return
        val whole = Area(0, 0, frame.width, frame.height)
        val around = bezel?.takeIf { bezelOn }
        bezel?.visibility = if (around != null) View.VISIBLE else View.GONE
        val room = around?.run { holeIn(place(whole.width, whole.height), bezel.image.width, bezel.image.height, bezel.hole) } ?: whole
        val part = RectF(
            room.left.toFloat() / whole.width, room.top.toFloat() / whole.height,
            (room.left + room.width).toFloat() / whole.width, (room.top + room.height).toFloat() / whole.height,
        )
        if (view.viewport != part) view.viewport = part
        val picture = fitIn(room, view.contentAspect)
        grid?.area = picture
        tube?.area = picture
    }

    /** Pone el filtro en pantalla, sin recordarlo. */
    private fun show(filter: EmuFilter) {
        shade = filter
        view?.shader = shaderOf(filter)
        lines?.visibility = if (filter == EmuFilter.Lines) View.VISIBLE else View.GONE
        grid?.visibility = if (filter == EmuFilter.Grid) View.VISIBLE else View.GONE
        tube?.visibility = if (filter == EmuFilter.Tube) View.VISIBLE else View.GONE
        scaler?.heavy = filter in HEAVY_FILTERS
    }

    private fun shaderOf(shade: EmuFilter): ShaderConfig = when (shade) {
        EmuFilter.None -> ShaderConfig.Default
        EmuFilter.Crt -> ShaderConfig.CRT
        EmuFilter.Lcd -> ShaderConfig.LCD
        EmuFilter.Sharp -> ShaderConfig.Sharp
        EmuFilter.Smooth -> ShaderConfig.CUT()
        // Las líneas las pinta K'Os encima: las de LibretroDroid se apagan solas con juegos de alta resolución.
        EmuFilter.Lines, EmuFilter.Grid, EmuFilter.Tube -> ShaderConfig.Default
        // CRT de una pasada del motor de K'Os (engine/): sus líneas siguen con juegos de más de ~300 líneas.
        EmuFilter.ZFast -> ShaderConfig.CRTZFast
        EmuFilter.CrtPi -> ShaderConfig.CRTPi
        EmuFilter.Easymode -> ShaderConfig.CRTEasyMode
    }

    /** Cambia la opción elegida en el núcleo (en pausa: la recoge al seguir) y la guarda para la próxima vez. */
    private fun changeOption(delta: Int) {
        val option = shown.getOrNull(optionSel)?.step(delta) ?: return
        options = options.map { if (it.key == option.key) option else it }
        runCatching { view?.updateVariables(Variable(option.key, option.value, "")) }
            .onFailure { Log.w(TAG, "core=$core option_failed=${it.javaClass.simpleName}") }
        optionPrefs.edit().putString(optionPref(core, option.key), option.value).apply()
    }

    /** Pone otro disco: el núcleo lo hace en su hilo; el menú espera. */
    private fun changeDisk(delta: Int) {
        val view = view ?: return
        if (disks < 2) return
        val next = cycle(disk, delta, disks)
        busy = true
        lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { view.changeDisk(next, true) }.isSuccess }
            busy = false
            if (ok) disk = next else Log.w(TAG, "core=$core disk_failed")
        }
    }

    /** [pressed] pasa a hacer del botón que se está cambiando. */
    private fun capture(pressed: Int) {
        val target = capturing ?: return
        if (pressed !in PAD_BUTTONS) return
        capturing = null
        saveButtons(remap(buttons, target, pressed))
    }

    private fun saveButtons(map: Map<Int, Int>) {
        buttons = map
        optionPrefs.edit().putString(padKey, encodePad(map)).apply()
    }

    /** Atrás: de cada página a la que la abrió; del menú, al juego. En la pregunta del principio, seguir, que es lo normal. */
    private fun back() {
        when {
            capturing != null -> capturing = null
            page == Page.Resume -> {
                resumeSel = 0
                accept()
            }
            page == Page.Options && cats.isNotEmpty() && optionCat != null -> {
                optionCat = null
                optionSel = 0
            }
            page == Page.Buttons -> page = Page.Settings
            page != Page.Main -> page = Page.Main
            else -> closeMenu()
        }
    }

    private fun accept() {
        when (page) {
            Page.Main -> acceptRow()
            Page.Resume -> {
                val auto = auto
                if (resumeSel == 0 && auto != null) resume(auto) else {
                    settled = true
                    closeMenu()
                }
            }
            Page.Settings -> if (EmuSetting.entries[settingSel] == EmuSetting.Buttons) {
                buttonSel = 0
                page = Page.Buttons
            } else changeSetting(1)
            Page.Buttons -> PAD_BUTTONS.keys.elementAtOrNull(buttonSel).let { if (it == null) saveButtons(emptyMap()) else capturing = it }
            Page.Options -> if (inCats) {
                optionCat = cats.getOrNull(catSel)
                optionSel = 0
            } else changeOption(1)
        }
    }

    private fun acceptRow() {
        val file = state?.let { slotFile(it, slot) }
        when (rows.getOrNull(selected)) {
            EmuRow.Continue -> closeMenu()
            EmuRow.Save -> runOnCore(S.STATE_SAVE_FAILED, file) { view, target ->
                val bytes = view.serializeState(true)
                bytes.isNotEmpty() && runCatching { writeAtomically(target, bytes) }.isSuccess
            }
            // Una ranura vacía no se carga: ya se ve que lo está.
            EmuRow.Load -> if (slot in slotsUsed) runOnCore(S.STATE_LOAD_FAILED, file) { view, source ->
                val bytes = source.readBytes()
                val before = runCatching { view.serializeState(true) }.getOrNull()?.takeIf { it.isNotEmpty() }
                val ok = bytes.isNotEmpty() && runCatching { view.unserializeState(bytes, true) }.getOrDefault(false)
                // Si no entra, el juego se queda como estaba, no a medio cargar.
                if (ok) undo = before else if (before != null) view.unserializeState(before, true)
                ok
            }
            EmuRow.Undo -> runOnCore(S.STATE_LOAD_FAILED, state) { view, _ ->
                (undo?.let { view.unserializeState(it, true) } == true).also { if (it) undo = null }
            }
            EmuRow.Disk -> Unit
            EmuRow.Speed, EmuRow.Filter -> change(1)
            EmuRow.Settings -> {
                settingSel = 0
                page = Page.Settings
            }
            EmuRow.Options -> {
                optionSel = 0
                catSel = 0
                optionCat = null
                page = Page.Options
            }
            EmuRow.Restart -> runOnCore(null, state) { view, _ -> view.reset(true); true }
            EmuRow.Exit -> leave()
            null -> Unit
        }
    }

    /**
     * Le encarga algo al núcleo fuera del hilo principal (se espera a que lo haga) y luego vuelve al juego.
     * Si no sale bien, avisa con [failed]; el juego sigue igual.
     */
    private fun runOnCore(failed: S?, file: File?, task: (GLRetroView, File) -> Boolean) {
        val view = view ?: return
        file ?: return
        busy = true
        lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) { turn.withLock { runCatching { task(view, file) }.getOrDefault(false) } }
            busy = false
            if (leaving) return@launch
            if (!ok) {
                Log.w(TAG, "core=$core state_failed")
                failed?.let { toast(it) }
            }
            closeMenu()
        }
    }

    /** Cierra y termina el proceso del juego. Se guarda todo al pausar, de camino. */
    private fun leave() {
        if (leaving) return
        leaving = true
        // A medio cargar, cerrar el motor lo rompería en pleno trabajo: basta con acabar el proceso.
        if (!ready) view?.let { lifecycle.removeObserver(it) }
        // El juego va en su propia tarea: si se ha vuelto a él desde fuera, debajo puede no estar K'Os. Con dos
        // pantallas no se toca: la suya sigue en la otra.
        val alone = (getSystemService(DISPLAY_SERVICE) as DisplayManager).displays.size == 1
        if (returned && alone) runCatching { startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        // Con su tarea: si no, quedaría en Recientes una tarjeta que vuelve a abrir el juego.
        finishAndRemoveTask()
    }

    /** Lo pedido no se puede abrir: aviso ([message], o el de siempre) y fuera. */
    private fun fail(message: String? = null) {
        if (leaving) return
        val name = SYSTEMS.firstOrNull { it.id == system }?.name ?: "K'Os"
        Toast.makeText(this, message ?: S.LAUNCH_FAILED.s(name), Toast.LENGTH_LONG).show()
        leaving = true
        broken = view != null
        finishAndRemoveTask()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        await(saving)
        super.onDestroy()
        waiting = null
        alive -= this
        // Si ya se está abriendo otro juego, el proceso es suyo; salvo que el motor no se haya podido cerrar (a medio
        // cargar o con un error), que entonces no le sirve.
        val closed = view == null || ready && !broken
        if (isFinishing && (alive.isEmpty() || !closed)) Process.killProcess(Process.myPid())
        // Lo que quede por escribir ([saver]) acaba solo: cancelarlo sería perderlo.
        helper.looper.quitSafely()
        // En otra vuelta, con la ventana de esta ya quitada.
        alive.singleOrNull()?.let { it.handler.post(it::proceed) }
    }

    private fun isPad(event: KeyEvent) =
        event.isFromSource(InputDevice.SOURCE_GAMEPAD) || event.isFromSource(InputDevice.SOURCE_JOYSTICK)

    /** Con el menú abierto: arriba y abajo para elegir, izquierda y derecha para cambiar, A/OK acepta y B/atrás vuelve. */
    private fun menuKey(event: KeyEvent) {
        if (event.action != KeyEvent.ACTION_DOWN) return
        val code = event.keyCode
        if (event.repeatCount == 0) pressCap(code)?.let { Press.cap = it; Press.count++ }
        if (busy) return
        if (capturing != null) {
            // Atrás del mando de la tele o de la pantalla lo deja como estaba.
            if (event.repeatCount == 0) if (code == KeyEvent.KEYCODE_BACK) capturing = null else if (isPad(event)) capture(code)
            return
        }
        when (code) {
            KeyEvent.KEYCODE_DPAD_UP -> move(-1)
            KeyEvent.KEYCODE_DPAD_DOWN -> move(1)
            KeyEvent.KEYCODE_DPAD_LEFT -> change(-1)
            KeyEvent.KEYCODE_DPAD_RIGHT -> change(1)
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> if (event.repeatCount == 0) accept()
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> if (event.repeatCount == 0) back()
        }
    }

    /**
     * Puerto del núcleo para lo que llega de [device]: cada mando, el suyo. Los controles propios de una portátil
     * pueden llegar como varios dispositivos y son todos el mismo jugador; el mando de la tele, el jugador 1.
     */
    private fun portOf(device: InputDevice?, pad: Boolean): Int {
        if (!pad || device == null) return 0
        // Antes de Android 10 no se sabe cuáles son los controles propios: todo al jugador 1, como siempre.
        if (Build.VERSION.SDK_INT < 29) return 0
        val id = if (!device.isExternal) BUILT_IN else device.id
        // Un mando que se reconecta llega con otro número: ocupa el puerto del que ya no está, no uno nuevo.
        if (id !in ports) {
            val gone = ports.indexOfFirst { it != BUILT_IN && InputDevice.getDevice(it) == null }
            if (gone >= 0) { ports[gone] = id; return gone }
        }
        return padPort(ports, id)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (view == null) return super.dispatchKeyEvent(event)
        if (event.keyCode in VOLUME) return super.dispatchKeyEvent(event)
        // En la tele, las leyendas del menú hablan del último mando usado: el de la tele (OK, ATRÁS) o uno de juego.
        if (tv && event.action == KeyEvent.ACTION_DOWN) Press.remote = !isPad(event)
        if (event.keyCode in TRIGGERS) triggersOf(event.deviceId).key(event.keyCode)
        if (menuOpen) {
            menuKey(event)
            return true
        }
        // Atrás desde el mando de la tele (o la pantalla): el menú. El de un mando de juego no hace nada.
        if (event.keyCode == KeyEvent.KEYCODE_BACK) {
            if (!isPad(event) && event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) openMenu()
            return true
        }
        // Mando de la tele: OK hace de A y play/pausa o menú de START, para poder al menos empezar a jugar.
        val pad = isPad(event)
        val code = if (pad) event.keyCode else REMOTE[event.keyCode] ?: event.keyCode
        if (!KeyEvent.isGamepadButton(code) && code !in DPAD) return super.dispatchKeyEvent(event)
        if (event.repeatCount > 0) return true
        if (event.action == KeyEvent.ACTION_DOWN || event.action == KeyEvent.ACTION_UP) press(portOf(event.device, pad), code, event.action == KeyEvent.ACTION_DOWN, pad)
        return true
    }

    private fun triggersOf(device: Int) = triggers.getOrPut(device) { Triggers() }

    /** Un botón del jugador de [port], pulsado o soltado. El mando de la tele ([pad] falso) va aparte y sin botones cambiados. */
    private fun press(port: Int, code: Int, down: Boolean, pad: Boolean) {
        if (down) regainFocus()
        if (code == KeyEvent.KEYCODE_BUTTON_SELECT) {
            handler.removeCallbacks(holdSelect)
            if (down) handler.postDelayed(holdSelect, HOLD_SELECT_MS)
        }
        val gate = gates.getOrPut(if (pad) port else REMOTE_GATE) { PadGate() }
        act(if (down) gate.down(code) else gate.up(code), port, pad)
    }

    private fun act(steps: List<PadOut>, port: Int, pad: Boolean) {
        for (step in steps) when (step) {
            is PadOut.Send -> toCore(port, step.code, step.down, pad)
            is PadOut.Tap -> {
                toCore(port, step.code, true, pad)
                // Lo bastante para que el núcleo lo vea en algún fotograma.
                handler.postDelayed({ toCore(port, step.code, false, pad) }, TAP_MS)
            }
            is PadOut.Fast -> {
                if (step.on) handler.removeCallbacks(holdSelect)
                view?.frameSpeed = if (step.on) fastSpeed(speed) else speed
            }
            PadOut.Menu -> openMenu()
        }
    }

    private fun toCore(port: Int, code: Int, down: Boolean, pad: Boolean) {
        val target = if (pad) buttons[code] ?: code else code
        // Lo que ya se soltó al abrir el menú no se suelta otra vez.
        if (if (down) !sent.add(port to target) else !sent.remove(port to target)) return
        view?.sendKeyEvent(if (down) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP, target, port)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        val view = view ?: return super.dispatchGenericMotionEvent(event)
        if (!event.isFromSource(InputDevice.SOURCE_JOYSTICK) || event.action != MotionEvent.ACTION_MOVE) return super.dispatchGenericMotionEvent(event)
        val port = portOf(event.device, true)
        // Los gatillos de muchos mandos solo mandan ejes, y según cuál, unos u otros.
        pull(event, KeyEvent.KEYCODE_BUTTON_L2, MotionEvent.AXIS_LTRIGGER, MotionEvent.AXIS_BRAKE, port)
        pull(event, KeyEvent.KEYCODE_BUTTON_R2, MotionEvent.AXIS_RTRIGGER, MotionEvent.AXIS_GAS, port)
        if (menuOpen) {
            // La cruceta de algunos mandos llega como HAT y no como teclas: se mueve al inclinarla, no al mantenerla.
            val y = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
            val x = event.getAxisValue(MotionEvent.AXIS_HAT_X)
            val nowY = if (y < -0.5f) -1 else if (y > 0.5f) 1 else 0
            val nowX = if (x < -0.5f) -1 else if (x > 0.5f) 1 else 0
            if (!busy && capturing == null) {
                if (nowY != 0 && nowY != hat) move(nowY)
                if (nowX != 0 && nowX != hatX) change(nowX)
            }
            if (nowY != hat) {
                handler.removeCallbacks(hatRepeat)
                if (nowY != 0 && capturing == null) handler.postDelayed(hatRepeat, HAT_HOLD_MS)
            }
            hat = nowY
            hatX = nowX
            return true
        }
        val x = dpadAxis(event.getAxisValue(MotionEvent.AXIS_HAT_X), event.getAxisValue(MotionEvent.AXIS_X).takeIf { stick })
        val y = dpadAxis(event.getAxisValue(MotionEvent.AXIS_HAT_Y), event.getAxisValue(MotionEvent.AXIS_Y).takeIf { stick })
        if (x != 0f || y != 0f) {
            regainFocus()
            gates[port]?.let { act(it.moved(), port, true) }
        }
        view.sendMotionEvent(GLRetroView.MOTION_SOURCE_DPAD, x, y, port)
        view.sendMotionEvent(GLRetroView.MOTION_SOURCE_ANALOG_LEFT, event.getAxisValue(MotionEvent.AXIS_X), event.getAxisValue(MotionEvent.AXIS_Y), port)
        view.sendMotionEvent(GLRetroView.MOTION_SOURCE_ANALOG_RIGHT, event.getAxisValue(MotionEvent.AXIS_Z), event.getAxisValue(MotionEvent.AXIS_RZ), port)
        return true
    }

    /** El gatillo [code] según sus dos ejes posibles. */
    private fun pull(event: MotionEvent, code: Int, axis: Int, other: Int, port: Int) {
        val down = triggersOf(event.deviceId).axis(code, maxOf(event.getAxisValue(axis), event.getAxisValue(other))) ?: return
        if (!menuOpen) press(port, code, down, pad = true)
        else if (down && !busy) capture(code)
    }

    private companion object {
        /** Las de este proceso sin destruir, solo desde el hilo principal: al ir de un juego a otro pueden coincidir dos. */
        val alive = ArrayList<EmuActivity>()

        const val TAG = "KosEmu"
        const val REPORT_MS = 5_000L
        const val AUTOSAVE_MS = 30_000L

        /** Cada cuánto se mira si el juego ha cambiado la proporción de su imagen: Mega Drive lo hace ya empezado. */
        const val SHAPE_MS = 500L

        /** Lo más que se espera a que se guarde, o a que el núcleo acabe un fotograma. */
        const val SAVE_WAIT_MS = 2_000L

        /** Sin respuesta en este tiempo al pausar, el núcleo está colgado: antes de los 5 s de Android. */
        const val HUNG_MS = 4_000L

        /** Un estado recién cargado que aguanta esto ya no va a tumbar al núcleo. */
        const val SETTLED_MS = 3_000L

        const val THUMB_WIDTH = 320
        const val THUMB_WAIT_MS = 250L

        /** Claves propias en las preferencias de las opciones, sin núcleo. */
        const val HZ_KEEP = "@hz_keep"
        const val OUTPUT = "@output"
        const val BEZEL = "@bezel"
        const val LATENCY = "@latency"
        const val LOADING = "@loading"

        const val SAVED_GAME = "game"
        const val SAVED_ASK = "ask"

        /** Filas a la vista a la vez: del menú y de las opciones del núcleo. */
        const val MENU_ROWS = 8
        const val OPTION_ROWS = 7

        /** Cruceta mantenida en el menú: espera antes de repetir y ritmo de la repetición. */
        const val HAT_HOLD_MS = 400L
        const val HAT_REPEAT_MS = 70L

        /** Cuánto hay que mantener SELECT para que abra el menú. */
        const val HOLD_SELECT_MS = 800L
        const val TAP_MS = 50L

        /** Ancho del panel de opciones: sus nombres y valores son largos. */
        val OPTIONS_WIDTH = 640.dp

        /** Clave de los controles propios de la portátil en el reparto de puertos (no es id de ningún dispositivo). */
        const val BUILT_IN = Int.MIN_VALUE

        /** El mando de la tele, entre las combinaciones de los jugadores. */
        const val REMOTE_GATE = -1
        val TRIGGERS = setOf(KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_BUTTON_R2)
        val DPAD = setOf(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT)
        val VOLUME = setOf(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE)
        val REMOTE = mapOf(
            KeyEvent.KEYCODE_DPAD_CENTER to KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER to KeyEvent.KEYCODE_BUTTON_A,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE to KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_MENU to KeyEvent.KEYCODE_BUTTON_START,
        )
    }
}
