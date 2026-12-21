package com.kos.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.compose.ui.unit.dp
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.GLRetroViewData
import com.swordfish.libretrodroid.LibretroDroid
import com.swordfish.libretrodroid.ShaderConfig
import com.swordfish.libretrodroid.Variable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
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
internal enum class EmuRow { Continue, Save, Load, Disk, Filter, Options, Restart, Exit }

/**
 * Filtros de imagen del motor integrado (los que trae LibretroDroid y los CRT de engine/), en el orden en que se
 * ofrecen. Se guarda el ordinal: los nuevos van siempre al final. [fixed] es un nombre propio que no se traduce.
 */
internal enum class EmuFilter(private val text: S?, private val fixed: String? = null) {
    None(S.FILTER_NONE), Crt(null), Lcd(null), Sharp(S.FILTER_SHARP), Smooth(S.FILTER_SMOOTH), Lines(S.FILTER_LINES),
    ZFast(null, "zFast CRT"), CrtPi(null, "CRT-Pi"), Easymode(null, "CRT EasyMode");

    val label: String get() = text?.s ?: fixed ?: name.uppercase()
}

/**
 * Las filas que se ofrecen: guardar y reiniciar con el juego ya en marcha; cargar, si además hay algún estado;
 * el disco, si el juego tiene más de uno; el filtro, siempre que haya imagen; las opciones, si el núcleo declara alguna.
 */
internal fun emuRows(running: Boolean, hasState: Boolean, disks: Int = 0, options: Boolean = false): List<EmuRow> = listOfNotNull(
    EmuRow.Continue,
    EmuRow.Save.takeIf { running },
    EmuRow.Load.takeIf { running && hasState },
    EmuRow.Disk.takeIf { running && disks > 1 },
    EmuRow.Filter.takeIf { running },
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

/** Abre el juego en [EmuActivity], encima del lanzador y en su misma tarea. */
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

/**
 * Juego con un núcleo libretro dentro de K'Os (LibretroDroid), en su propio proceso: al salir se cierra entero y
 * el lanzador no carga con el núcleo. SELECT + START, o atrás desde el mando de la tele, abre el menú del juego.
 */
class EmuActivity : ComponentActivity() {
    private var view: GLRetroView? = null
    private var core = ""
    private var sram: File? = null
    private var savedSram: ByteArray? = null
    private var state: File? = null

    /** Lo pulsado, por puerto y tecla, y el orden en que se han usado los mandos (su puerto). */
    private val held = HashSet<Pair<Int, Int>>()
    private val ports = ArrayList<Int>()
    private val handler = Handler(Looper.getMainLooper())
    private val createdAt = SystemClock.elapsedRealtime()
    private var firstFrameMs = -1L
    private var frames = 0
    private var ready = false
    private var leaving = false

    /** Menú encima del juego: mientras está abierto el núcleo está en pausa y no recibe ninguna tecla. */
    private var menuOpen by mutableStateOf(false)
    private var rows by mutableStateOf(listOf(EmuRow.Continue, EmuRow.Exit))
    private var selected by mutableStateOf(0)

    /** Ranura elegida para guardar y cargar (se recuerda mientras dura el juego) y las que tienen algo. */
    private var slot by mutableStateOf(1)
    private var slotsUsed by mutableStateOf(emptySet<Int>())

    /** Discos del juego y el puesto (desde 0); se leen tras el primer fotograma. */
    private var disks by mutableStateOf(0)
    private var disk by mutableStateOf(0)

    /** Filtro de imagen: se recuerda por sistema. */
    private var shade by mutableStateOf(EmuFilter.None)
    private var lines: View? = null

    /** SELECT mantenido abre el menú, como SELECT + START. */
    private val holdSelect = Runnable { openMenu() }
    private val shadeKey get() = "@shader_${intent.getStringExtra(EXTRA_SYSTEM)}"
    private val tv by lazy { isTelevision(this) }

    /** Lista de opciones del núcleo, abierta desde el menú. */
    private var optionsOpen by mutableStateOf(false)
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

    /** Capa raíz, la vista del menú (null hasta que se crea) y la ROM para su título. */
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
        val core = builtinCore(intent.getStringExtra(EXTRA_CORE))
        val rom = intent.getStringExtra(EXTRA_ROM)?.let(::File)?.takeIf { it.isFile && it.canRead() }
        if (core == null || rom == null) return fail()
        this.core = core
        fullScreen()

        val root = Environment.getExternalStorageDirectory()
        val saves = File(root, "RetroArch/saves")
        val sram = sramFile(rom, saves, coreFolder(core))
        this.sram = sram
        state = stateFile(root, core, rom)
        savedSram = runCatching { sram.takeIf { it.isFile }?.readBytes() }.getOrNull()

        // Un .zip o .7z se descomprime antes, fuera del hilo principal: los núcleos integrados no los abren (los de
        // recreativas sí, y lo reciben tal cual). El guardado y los estados siguen saliendo del archivo original.
        if (!needsUnpacking(core, rom)) return start(rom, rom)
        lifecycleScope.launch {
            val game = withContext(Dispatchers.IO) { runCatching { unpackedRom(rom, core, File(cacheDir, "roms")) } }
            game.onSuccess { start(rom, it) }.onFailure { e ->
                val problem = (e as? RomArchiveException)?.problem ?: ArchiveProblem.Broken
                Log.w(TAG, "core=$core unpack_failed=$problem")
                fail(
                    when (problem) {
                        ArchiveProblem.NoGame -> S.ROM_ARCHIVE_NO_GAME.s(rom.name)
                        ArchiveProblem.TooBig -> S.ROM_ARCHIVE_TOO_BIG.s(rom.name, MAX_UNPACKED / (1024 * 1024))
                        ArchiveProblem.Broken -> S.ROM_ARCHIVE_BROKEN.s(rom.name)
                    },
                )
            }
        }
    }

    /** Arranca el núcleo con [game]: el juego elegido, [rom], o lo descomprimido de él. */
    private fun start(rom: File, game: File) {
        val core = this.core
        val root = Environment.getExternalStorageDirectory()
        val saves = File(root, "RetroArch/saves")

        // El núcleo va por su nombre: sin extraer las bibliotecas (lo normal), no está en nativeLibraryDir y
        // el enlazador lo encuentra dentro del APK; extraídas, también lo busca allí.
        val data = GLRetroViewData(this).apply {
            // Uno descargado va por su ruta; los del APK, por su nombre.
            coreFilePath = CoreStore.path(this@EmuActivity, core)?.absolutePath ?: coreLibrary(core)
            gameFilePath = game.absolutePath
            systemDirectory = File(root, "RetroArch/system").absolutePath
            savesDirectory = saves.absolutePath
            saveRAMState = savedSram
            preferLowLatencyAudio = true
            shade = EmuFilter.entries.getOrElse(optionPrefs.getInt(shadeKey, 0)) { EmuFilter.None }
            shader = shaderOf(shade)
            // Las opciones del núcleo que se cambiaron en el menú, desde el arranque.
            variables = savedOptions(core, optionPrefs.all).map { (key, value) -> Variable(key, value, "") }.toTypedArray()
        }
        val view = GLRetroView(this, data)
        this.view = view
        lifecycle.addObserver(view)
        val frame = FrameLayout(this).apply { addView(view, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)) }
        lines = ScanlinesView(this).also {
            it.visibility = if (shade == EmuFilter.Lines) View.VISIBLE else View.GONE
            frame.addView(it, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }
        this.frame = frame
        menuRom = rom
        // Las preferencias (idioma, botones, efectos, tema) se leen siempre al arrancar, abra o no el menú.
        loadMenuPrefs()
        // En la tele el menú (Compose) se crea la primera vez que se abre: casi nunca se abre y así el
        // juego arranca sin cargar Compose. En las portátiles, como siempre, desde el principio.
        if (!isTelevision(this)) addMenu()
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
        ready = true
        firstFrameMs = SystemClock.elapsedRealtime() - createdAt
        readDisks()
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

    // Autoguardado y diagnóstico, solo con el juego a la vista: al pararse, onPause ya ha guardado la SRAM.
    override fun onStart() {
        super.onStart()
        if (view == null) return
        startTimers()
    }

    private fun startTimers() {
        if (BuildConfig.DEBUG) handler.postDelayed(report, REPORT_MS)
        handler.postDelayed(autosave, AUTOSAVE_MS)
    }

    override fun onStop() {
        handler.removeCallbacks(report)
        handler.removeCallbacks(autosave)
        super.onStop()
    }

    /** Lo que el menú necesita de las preferencias del lanzador (este proceso no lo tiene cargado). */
    private fun loadMenuPrefs() {
        val prefs = getSharedPreferences("kos", MODE_PRIVATE)
        if (I18n.choice == null) I18n.choice = Lang.entries.getOrNull(prefs.getInt("lang", -1))
        VisualEffects = prefs.getBoolean("vfx", true)
        Pad.nintendo = prefs.getBoolean("pad_nintendo", false)
        loadSkin(prefs)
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
        val def = intent.getStringExtra(EXTRA_SYSTEM).let { id -> SYSTEMS.firstOrNull { it.id == id } }
        val title = intent.getStringExtra(EXTRA_TITLE) ?: rom.nameWithoutExtension
        return ComposeView(this).apply {
            isFocusable = false
            setContent {
                val accent = def?.let { colorOf(it) } ?: Muted
                if (menuOpen && optionsOpen && inCats) {
                    // Las categorías, con cuántas opciones tiene cada una.
                    val first = listWindow(catSel, cats.size, OPTION_ROWS)
                    val lines = cats.drop(first).take(OPTION_ROWS).map { cat -> MenuLine(cat, options.count { it.category == cat }.toString(), arrows = false) }
                    val note = if (cats.size > OPTION_ROWS) "${catSel + 1}/${cats.size}" else null
                    MenuScreen(lines.size, OPTIONS_WIDTH) {
                        MenuPanel(S.EMU_MENU_OPTIONS.s, accent, lines, catSel - first, note, hints = listOf(S.EMU_MENU_HINTS_CATEGORIES.s), width = OPTIONS_WIDTH)
                    }
                } else if (menuOpen && optionsOpen) {
                    val list = shown
                    // Solo las que caben, con la elegida a la vista; la nota dice por cuál se va.
                    val first = listWindow(optionSel, list.size, OPTION_ROWS)
                    // La elegida se lee entera (ocupa las líneas que necesite); las demás, recortadas.
                    val lines = list.drop(first).take(OPTION_ROWS).mapIndexed { i, it ->
                        if (first + i == optionSel) MenuLine(it.name, it.value) else MenuLine(clip(it.name, 44), clip(it.value, 22))
                    }
                    val note = if (list.size > OPTION_ROWS) "${optionSel + 1}/${list.size}" else null
                    val title = optionCat?.let { "${S.EMU_MENU_OPTIONS.s} · $it" } ?: S.EMU_MENU_OPTIONS.s
                    MenuScreen(lines.size, OPTIONS_WIDTH) {
                        MenuPanel(title, accent, lines, optionSel - first, note, hints = listOf(S.EMU_MENU_HINTS_OPTIONS.s), width = OPTIONS_WIDTH)
                    }
                } else if (menuOpen) {
                    val slotText = if (slot in slotsUsed) S.EMU_MENU_SLOT.s(slot) else S.EMU_MENU_SLOT_EMPTY.s(slot)
                    val lines = rows.map { row ->
                        when (row) {
                            EmuRow.Continue -> MenuLine(S.MENU_CONTINUE.s)
                            EmuRow.Save -> MenuLine(S.MENU_SAVE.s, slotText)
                            EmuRow.Load -> MenuLine(S.MENU_LOAD.s, slotText)
                            EmuRow.Disk -> MenuLine(S.EMU_MENU_DISK.s, "${disk + 1}/$disks")
                            EmuRow.Filter -> MenuLine(S.FILTER.s, shade.label)
                            EmuRow.Options -> MenuLine(S.EMU_MENU_OPTIONS.s)
                            EmuRow.Restart -> MenuLine(S.MENU_RESTART.s)
                            EmuRow.Exit -> MenuLine(S.MENU_EXIT.s)
                        }
                    }
                    MenuScreen(lines.size) {
                        MenuPanel(title, accent, lines, selected, note = null, hints = listOf(S.HINTS_MENU.s))
                    }
                }
            }
        }
    }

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
            saveSram()
            handler.postDelayed(this, AUTOSAVE_MS)
        }
    }

    /** Escribe el guardado si cambió. */
    private fun saveSram() {
        val view = view ?: return
        val target = sram ?: return
        if (!ready) return
        runCatching {
            val bytes = view.serializeSRAM(true)
            if (bytes.isEmpty() || savedSram?.contentEquals(bytes) == true) return
            writeAtomically(target, bytes)
            savedSram = bytes
        }.onFailure { Log.w(TAG, "core=$core sram_save_failed=${it.javaClass.simpleName}") }
    }

    override fun onPause() {
        saveSram()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        // Al volver, LibretroDroid reanuda el juego por su cuenta: con el menú abierto debe seguir en pausa.
        handler.post { if (menuOpen) pauseCore() }
    }

    /**
     * Pausa como LibretroDroid al dejar la app: se para el hilo de dibujo (y con él el núcleo) y el sonido.
     * Lo que se le encarga al núcleo (guardar, cargar, reiniciar) se sigue atendiendo en pausa.
     */
    private fun pauseCore() {
        val view = view ?: return
        view.audioEnabled = false
        view.onPause()
        LibretroDroid.pause()
    }

    private fun resumeCore() {
        val view = view ?: return
        LibretroDroid.resume()
        view.onResume()
        view.audioEnabled = true
    }

    /** Suelta en el núcleo todo lo pulsado, para que nada se quede apretado mientras está el menú. */
    private fun releaseAll(view: GLRetroView) {
        held.forEach { (port, code) -> view.sendKeyEvent(KeyEvent.ACTION_UP, code, port) }
        held.clear()
        for (port in 0 until ports.size.coerceAtLeast(1)) {
            view.sendMotionEvent(GLRetroView.MOTION_SOURCE_DPAD, 0f, 0f, port)
            view.sendMotionEvent(GLRetroView.MOTION_SOURCE_ANALOG_LEFT, 0f, 0f, port)
            view.sendMotionEvent(GLRetroView.MOTION_SOURCE_ANALOG_RIGHT, 0f, 0f, port)
        }
    }

    private fun openMenu() {
        val view = view ?: return
        if (menuOpen || leaving) return
        handler.removeCallbacks(holdSelect)
        releaseAll(view)
        pauseCore()
        val base = state
        slotsUsed = if (base == null) emptySet() else (1..STATE_SLOTS).filterTo(HashSet()) { slotFile(base, it).isFile }
        // Con el núcleo en pausa se pueden leer sus opciones sin pisarle.
        options = if (ready) categorize(readOptions(view), S.EMU_OPTIONS_OTHER.s) else emptyList()
        cats = optionCategories(options, S.EMU_OPTIONS_OTHER.s)
        catSel = 0
        optionCat = null
        rows = emuRows(ready, slotsUsed.isNotEmpty(), disks, options.isNotEmpty())
        selected = 0
        optionsOpen = false
        optionSel = 0
        hat = 0
        hatX = 0
        addMenu()
        menuOpen = true
    }

    private fun closeMenu() {
        if (!menuOpen) return
        menuOpen = false
        optionsOpen = false
        handler.removeCallbacks(hatRepeat)
        resumeCore()
    }

    /** Las opciones que el núcleo declara, con su valor actual. */
    private fun readOptions(view: GLRetroView): List<CoreOption> =
        runCatching { view.getVariables().mapNotNull { coreOption(it.key, it.value, it.description, it.category) } }.getOrDefault(emptyList())

    /** Arriba y abajo: la fila del menú o la opción. */
    private fun move(delta: Int) {
        if (optionsOpen && inCats) catSel = moveRow(catSel, delta, cats.size)
        else if (optionsOpen) optionSel = moveRow(optionSel, delta, shown.size)
        else selected = moveRow(selected, delta, rows.size)
    }

    /** Izquierda y derecha: la ranura, el disco o el valor de la opción. */
    private fun change(delta: Int) {
        if (optionsOpen) return if (inCats) Unit else changeOption(delta)
        when (rows.getOrNull(selected)) {
            EmuRow.Save, EmuRow.Load -> slot = cycle(slot - 1, delta, STATE_SLOTS) + 1
            EmuRow.Disk -> changeDisk(delta)
            EmuRow.Filter -> {
                shade = EmuFilter.entries[cycle(shade.ordinal, delta, EmuFilter.entries.size)]
                view?.shader = shaderOf(shade)
                lines?.visibility = if (shade == EmuFilter.Lines) View.VISIBLE else View.GONE
                optionPrefs.edit().putInt(shadeKey, shade.ordinal).apply()
            }
            else -> Unit
        }
    }

    private fun shaderOf(shade: EmuFilter): ShaderConfig = when (shade) {
        EmuFilter.None -> ShaderConfig.Default
        EmuFilter.Crt -> ShaderConfig.CRT
        EmuFilter.Lcd -> ShaderConfig.LCD
        EmuFilter.Sharp -> ShaderConfig.Sharp
        EmuFilter.Smooth -> ShaderConfig.CUT()
        // Las líneas las pinta K'Os encima: las de LibretroDroid se apagan solas con juegos de alta resolución.
        EmuFilter.Lines -> ShaderConfig.Default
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

    /** Atrás: de una categoría a la lista de categorías; de las opciones al menú; del menú, al juego. */
    private fun back() {
        if (optionsOpen && cats.isNotEmpty() && optionCat != null) {
            optionCat = null
            optionSel = 0
        } else if (optionsOpen) optionsOpen = false else closeMenu()
    }

    private fun accept() {
        if (optionsOpen && inCats) {
            optionCat = cats.getOrNull(catSel)
            optionSel = 0
            return
        }
        if (optionsOpen) return changeOption(1)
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
                bytes.isNotEmpty() && view.unserializeState(bytes, true)
            }
            EmuRow.Disk -> Unit
            EmuRow.Filter -> change(1)
            EmuRow.Options -> {
                optionSel = 0
                catSel = 0
                optionCat = null
                optionsOpen = true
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
            val ok = withContext(Dispatchers.IO) { runCatching { task(view, file) }.getOrDefault(false) }
            busy = false
            if (leaving) return@launch
            if (!ok) {
                Log.w(TAG, "core=$core state_failed")
                failed?.let { Toast.makeText(this@EmuActivity, it.s, Toast.LENGTH_SHORT).show() }
            }
            closeMenu()
        }
    }

    /** Guarda, cierra y termina el proceso del juego. */
    private fun leave() {
        if (leaving) return
        leaving = true
        saveSram()
        finish()
    }

    /** Lo pedido no se puede abrir: aviso ([message], o el de siempre) y fuera. */
    private fun fail(message: String? = null) {
        if (leaving) return
        val system = intent.getStringExtra(EXTRA_SYSTEM).let { id -> SYSTEMS.firstOrNull { it.id == id }?.name } ?: "K'Os"
        Toast.makeText(this, message ?: S.LAUNCH_FAILED.s(system), Toast.LENGTH_LONG).show()
        leaving = true
        finish()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
        if (isFinishing) Process.killProcess(Process.myPid())
    }

    private fun isPad(event: KeyEvent) =
        event.isFromSource(InputDevice.SOURCE_GAMEPAD) || event.isFromSource(InputDevice.SOURCE_JOYSTICK)

    /** Con el menú abierto: arriba y abajo para elegir, izquierda y derecha para cambiar, A/OK acepta y B/atrás vuelve. */
    private fun menuKey(event: KeyEvent) {
        if (event.action != KeyEvent.ACTION_DOWN) return
        val code = event.keyCode
        if (event.repeatCount == 0) pressCap(code)?.let { Press.cap = it; Press.count++ }
        if (busy) return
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
        val view = view ?: return super.dispatchKeyEvent(event)
        if (event.keyCode in VOLUME) return super.dispatchKeyEvent(event)
        // En la tele, las leyendas del menú hablan del último mando usado: el de la tele (OK, ATRÁS) o uno de juego.
        if (tv && event.action == KeyEvent.ACTION_DOWN) Press.remote = !isPad(event)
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
        val port = portOf(event.device, pad)
        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                held += port to code
                if (code == KeyEvent.KEYCODE_BUTTON_SELECT) handler.postDelayed(holdSelect, HOLD_SELECT_MS)
                // SELECT + START del mismo mando, sea cual sea su jugador.
                if ((port to KeyEvent.KEYCODE_BUTTON_SELECT) in held && (port to KeyEvent.KEYCODE_BUTTON_START) in held) {
                    openMenu()
                    return true
                }
            }
            KeyEvent.ACTION_UP -> {
                held -= port to code
                if (code == KeyEvent.KEYCODE_BUTTON_SELECT) handler.removeCallbacks(holdSelect)
            }
            else -> return true
        }
        view.sendKeyEvent(event.action, code, port)
        return true
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        val view = view ?: return super.dispatchGenericMotionEvent(event)
        if (!event.isFromSource(InputDevice.SOURCE_JOYSTICK) || event.action != MotionEvent.ACTION_MOVE) return super.dispatchGenericMotionEvent(event)
        if (menuOpen) {
            // La cruceta de algunos mandos llega como HAT y no como teclas: se mueve al inclinarla, no al mantenerla.
            val y = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
            val x = event.getAxisValue(MotionEvent.AXIS_HAT_X)
            val nowY = if (y < -0.5f) -1 else if (y > 0.5f) 1 else 0
            val nowX = if (x < -0.5f) -1 else if (x > 0.5f) 1 else 0
            if (!busy) {
                if (nowY != 0 && nowY != hat) move(nowY)
                if (nowX != 0 && nowX != hatX) change(nowX)
            }
            if (nowY != hat) {
                handler.removeCallbacks(hatRepeat)
                if (nowY != 0) handler.postDelayed(hatRepeat, HAT_HOLD_MS)
            }
            hat = nowY
            hatX = nowX
            return true
        }
        val port = portOf(event.device, true)
        view.sendMotionEvent(GLRetroView.MOTION_SOURCE_DPAD, event.getAxisValue(MotionEvent.AXIS_HAT_X), event.getAxisValue(MotionEvent.AXIS_HAT_Y), port)
        view.sendMotionEvent(GLRetroView.MOTION_SOURCE_ANALOG_LEFT, event.getAxisValue(MotionEvent.AXIS_X), event.getAxisValue(MotionEvent.AXIS_Y), port)
        view.sendMotionEvent(GLRetroView.MOTION_SOURCE_ANALOG_RIGHT, event.getAxisValue(MotionEvent.AXIS_Z), event.getAxisValue(MotionEvent.AXIS_RZ), port)
        return true
    }

    /** Con el menú abierto, tocar la pantalla tampoco llega al núcleo. */
    override fun dispatchTouchEvent(event: MotionEvent): Boolean = if (menuOpen) true else super.dispatchTouchEvent(event)

    private companion object {
        const val TAG = "KosEmu"
        const val REPORT_MS = 5_000L
        const val AUTOSAVE_MS = 30_000L

        /** Opciones del núcleo a la vista a la vez. */
        const val OPTION_ROWS = 7

        /** Cruceta mantenida en el menú: espera antes de repetir y ritmo de la repetición. */
        const val HAT_HOLD_MS = 400L
        const val HAT_REPEAT_MS = 70L

        /** Cuánto hay que mantener SELECT para que abra el menú. */
        const val HOLD_SELECT_MS = 800L

        /** Ancho del panel de opciones: sus nombres y valores son largos. */
        val OPTIONS_WIDTH = 640.dp

        /** Clave de los controles propios de la portátil en el reparto de puertos (no es id de ningún dispositivo). */
        const val BUILT_IN = Int.MIN_VALUE
        val DPAD = setOf(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT)
        val VOLUME = setOf(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE)
        val REMOTE = mapOf(
            KeyEvent.KEYCODE_DPAD_CENTER to KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER to KeyEvent.KEYCODE_BUTTON_A,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE to KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_MENU to KeyEvent.KEYCODE_BUTTON_START,
        )
    }
}
