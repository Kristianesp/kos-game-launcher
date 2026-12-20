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
import androidx.lifecycle.lifecycleScope
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.GLRetroViewData
import com.swordfish.libretrodroid.LibretroDroid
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
val BUILTIN_CORES = listOf("mgba", "fceumm", "gambatte", "snes9x", "genesis_plus_gx", "fbneo", "pcsx_rearmed")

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

/** Filas del menú del motor integrado. */
internal enum class EmuRow { Continue, Save, Load, Restart, Exit }

/** Las filas que se ofrecen: guardar y reiniciar con el juego ya en marcha; cargar, si además hay estado. */
internal fun emuRows(running: Boolean, hasState: Boolean): List<EmuRow> = listOfNotNull(
    EmuRow.Continue,
    EmuRow.Save.takeIf { running },
    EmuRow.Load.takeIf { running && hasState },
    EmuRow.Restart.takeIf { running },
    EmuRow.Exit,
)

/** Fila elegida tras moverse [delta] entre [count] filas, sin dar la vuelta. */
internal fun moveRow(selected: Int, delta: Int, count: Int): Int = (selected + delta).coerceIn(0, (count - 1).coerceAtLeast(0))

private val coresInApk = HashMap<String, Boolean>()

/** Si el núcleo viene en el APK para el ABI de este proceso. Sin extraer las bibliotecas, se mira dentro del APK. */
fun builtinInstalled(context: Context, core: String): Boolean {
    if (builtinCore(core) == null) return false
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
    private val held = HashSet<Int>()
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

    /** Se está guardando o cargando: el menú no atiende hasta que acabe. */
    private var busy = false

    /** Última dirección vertical de la cruceta analógica (HAT) en el menú, para moverse una vez por pulsación. */
    private var hat = 0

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

        // El núcleo va por su nombre: sin extraer las bibliotecas (lo normal), no está en nativeLibraryDir y
        // el enlazador lo encuentra dentro del APK; extraídas, también lo busca allí.
        val data = GLRetroViewData(this).apply {
            coreFilePath = coreLibrary(core)
            gameFilePath = rom.absolutePath
            systemDirectory = File(root, "RetroArch/system").absolutePath
            savesDirectory = saves.absolutePath
            saveRAMState = savedSram
            preferLowLatencyAudio = true
        }
        val view = GLRetroView(this, data)
        this.view = view
        lifecycle.addObserver(view)
        setContentView(FrameLayout(this).apply {
            addView(view, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            addView(menuView(rom), FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        })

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
    }

    // Autoguardado y diagnóstico, solo con el juego a la vista: al pararse, onPause ya ha guardado la SRAM.
    override fun onStart() {
        super.onStart()
        if (view == null) return
        if (BuildConfig.DEBUG) handler.postDelayed(report, REPORT_MS)
        handler.postDelayed(autosave, AUTOSAVE_MS)
    }

    override fun onStop() {
        handler.removeCallbacks(report)
        handler.removeCallbacks(autosave)
        super.onStop()
    }

    /** El menú, con el aspecto del de RetroArch y el tema del lanzador (este proceso no lo tiene cargado). */
    private fun menuView(rom: File): ComposeView {
        val prefs = getSharedPreferences("kos", MODE_PRIVATE)
        if (I18n.choice == null) I18n.choice = Lang.entries.getOrNull(prefs.getInt("lang", -1))
        VisualEffects = prefs.getBoolean("vfx", true)
        Pad.nintendo = prefs.getBoolean("pad_nintendo", false)
        loadSkin(prefs)
        val def = intent.getStringExtra(EXTRA_SYSTEM).let { id -> SYSTEMS.firstOrNull { it.id == id } }
        val title = intent.getStringExtra(EXTRA_TITLE) ?: rom.nameWithoutExtension
        return ComposeView(this).apply {
            isFocusable = false
            setContent {
                if (menuOpen) {
                    val lines = rows.map { row ->
                        MenuLine(
                            when (row) {
                                EmuRow.Continue -> S.MENU_CONTINUE.s
                                EmuRow.Save -> S.MENU_SAVE.s
                                EmuRow.Load -> S.MENU_LOAD.s
                                EmuRow.Restart -> S.MENU_RESTART.s
                                EmuRow.Exit -> S.MENU_EXIT.s
                            },
                        )
                    }
                    MenuScreen(lines.size) {
                        MenuPanel(title, def?.let { colorOf(it) } ?: Muted, lines, selected, note = null, hints = listOf(S.HINTS_MENU.s))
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
        held.forEach { view.sendKeyEvent(KeyEvent.ACTION_UP, it, 0) }
        held.clear()
        view.sendMotionEvent(GLRetroView.MOTION_SOURCE_DPAD, 0f, 0f, 0)
        view.sendMotionEvent(GLRetroView.MOTION_SOURCE_ANALOG_LEFT, 0f, 0f, 0)
        view.sendMotionEvent(GLRetroView.MOTION_SOURCE_ANALOG_RIGHT, 0f, 0f, 0)
    }

    private fun openMenu() {
        val view = view ?: return
        if (menuOpen || leaving) return
        releaseAll(view)
        pauseCore()
        rows = emuRows(ready, state?.isFile == true)
        selected = 0
        hat = 0
        menuOpen = true
    }

    private fun closeMenu() {
        if (!menuOpen) return
        menuOpen = false
        resumeCore()
    }

    private fun accept() {
        when (rows.getOrNull(selected)) {
            EmuRow.Continue -> closeMenu()
            EmuRow.Save -> runOnCore(S.STATE_SAVE_FAILED) { view, file ->
                val bytes = view.serializeState(true)
                bytes.isNotEmpty() && runCatching { writeAtomically(file, bytes) }.isSuccess
            }
            EmuRow.Load -> runOnCore(S.STATE_LOAD_FAILED) { view, file ->
                val bytes = file.readBytes()
                bytes.isNotEmpty() && view.unserializeState(bytes, true)
            }
            EmuRow.Restart -> runOnCore(null) { view, _ -> view.reset(true); true }
            EmuRow.Exit -> leave()
            null -> Unit
        }
    }

    /**
     * Le encarga algo al núcleo fuera del hilo principal (se espera a que lo haga) y luego vuelve al juego.
     * Si no sale bien, avisa con [failed]; el juego sigue igual.
     */
    private fun runOnCore(failed: S?, task: (GLRetroView, File) -> Boolean) {
        val view = view ?: return
        val file = state ?: return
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

    /** Lo pedido no se puede abrir: aviso y fuera. */
    private fun fail() {
        if (leaving) return
        val system = intent.getStringExtra(EXTRA_SYSTEM).let { id -> SYSTEMS.firstOrNull { it.id == id }?.name } ?: "K'Os"
        Toast.makeText(this, S.LAUNCH_FAILED.s(system), Toast.LENGTH_LONG).show()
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

    /** Con el menú abierto: cruceta para elegir, A/OK para aceptar y B/atrás para volver al juego. */
    private fun menuKey(event: KeyEvent) {
        if (event.action != KeyEvent.ACTION_DOWN) return
        val code = event.keyCode
        if (event.repeatCount == 0) pressCap(code)?.let { Press.cap = it; Press.count++ }
        if (busy) return
        when (code) {
            KeyEvent.KEYCODE_DPAD_UP -> selected = moveRow(selected, -1, rows.size)
            KeyEvent.KEYCODE_DPAD_DOWN -> selected = moveRow(selected, 1, rows.size)
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> if (event.repeatCount == 0) accept()
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> if (event.repeatCount == 0) closeMenu()
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val view = view ?: return super.dispatchKeyEvent(event)
        if (event.keyCode in VOLUME) return super.dispatchKeyEvent(event)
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
        val code = if (isPad(event)) event.keyCode else REMOTE[event.keyCode] ?: event.keyCode
        if (!KeyEvent.isGamepadButton(code) && code !in DPAD) return super.dispatchKeyEvent(event)
        if (event.repeatCount > 0) return true
        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                held += code
                if (KeyEvent.KEYCODE_BUTTON_SELECT in held && KeyEvent.KEYCODE_BUTTON_START in held) {
                    openMenu()
                    return true
                }
            }
            KeyEvent.ACTION_UP -> held -= code
            else -> return true
        }
        view.sendKeyEvent(event.action, code, 0)
        return true
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        val view = view ?: return super.dispatchGenericMotionEvent(event)
        if (!event.isFromSource(InputDevice.SOURCE_JOYSTICK) || event.action != MotionEvent.ACTION_MOVE) return super.dispatchGenericMotionEvent(event)
        if (menuOpen) {
            // La cruceta de algunos mandos llega como HAT y no como teclas: se mueve al inclinarla, no al mantenerla.
            val y = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
            val now = if (y < -0.5f) -1 else if (y > 0.5f) 1 else 0
            if (now != 0 && now != hat && !busy) selected = moveRow(selected, now, rows.size)
            hat = now
            return true
        }
        view.sendMotionEvent(GLRetroView.MOTION_SOURCE_DPAD, event.getAxisValue(MotionEvent.AXIS_HAT_X), event.getAxisValue(MotionEvent.AXIS_HAT_Y), 0)
        view.sendMotionEvent(GLRetroView.MOTION_SOURCE_ANALOG_LEFT, event.getAxisValue(MotionEvent.AXIS_X), event.getAxisValue(MotionEvent.AXIS_Y), 0)
        view.sendMotionEvent(GLRetroView.MOTION_SOURCE_ANALOG_RIGHT, event.getAxisValue(MotionEvent.AXIS_Z), event.getAxisValue(MotionEvent.AXIS_RZ), 0)
        return true
    }

    /** Con el menú abierto, tocar la pantalla tampoco llega al núcleo. */
    override fun dispatchTouchEvent(event: MotionEvent): Boolean = if (menuOpen) true else super.dispatchTouchEvent(event)

    private companion object {
        const val TAG = "KosEmu"
        const val REPORT_MS = 5_000L
        const val AUTOSAVE_MS = 30_000L
        val DPAD = setOf(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT)
        val VOLUME = setOf(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE)
        val REMOTE = mapOf(
            KeyEvent.KEYCODE_DPAD_CENTER to KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER to KeyEvent.KEYCODE_BUTTON_A,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE to KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_MENU to KeyEvent.KEYCODE_BUTTON_START,
        )
    }
}
