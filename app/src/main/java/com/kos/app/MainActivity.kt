package com.kos.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.InputDevice
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withResumed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** El cartucho de un juego (17 a 20) va aparte, en su propio cuadro: se abre manteniendo Y en la lista de juegos. */
val CART_ROWS = listOf(17, 18, 19, 22, 20)

/** Las que tienen un valor que cambian las flechas; las demás hacen algo y solo atienden a A. */
val CART_VALUES = listOf(17, 18, 19)

/** Segundos de espera que se pueden elegir para el vídeo de un juego. */
val VIDEO_DELAYS = listOf(0, 1, 2, 3, 5, 10)

/** Segundos que se pueden elegir para la pantalla en negro al descargar; 0, apagada. */
val SAVER_DELAYS = listOf(0, 10, 20, 30, 60, 120, 300)

/** Clave de [UiState.arts]: el arte de un sistema en un estilo de tarjeta. La baldosa de color lleva el logo: comparte su imagen. */
fun artKey(style: CardStyle, def: SystemDef): String = "${(if (style == CardStyle.Tile) CardStyle.Logo else style).name}/${def.id}"

/** Desde Android 11 los juegos se leen con «acceso a todos los archivos»; antes basta el permiso de almacenamiento. */
@get:ChecksSdkIntAtLeast(api = Build.VERSION_CODES.R)
val allFilesAccess: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

/** Si K'Os puede leer y escribir en la memoria: juegos, imágenes y ajustes de RetroArch. */
fun storageAccess(context: Context): Boolean =
    if (allFilesAccess) Environment.isExternalStorageManager()
    else context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

enum class Screen { Systems, Games, Recent, Music }

/** Cómo se colocan los juegos. El cartucho o disco no es una vista, sino una imagen ([Covers.Media]); quien la tenía puesta pasa por [migrateView]. */
enum class ViewMode(val label: S) { Row(S.VIEW_ROW), Column(S.VIEW_COLUMN), Cube(S.VIEW_CUBE) }

/** Cómo se ven los sistemas: en carrusel o en cuadrícula de baldosas, como el menú de una consola. */
enum class SystemsLayout { Carousel, Grid }

/** Tamaño de los sistemas, de 0 (pequeño) a 2 (grande): escala del carrusel y filas de la cuadrícula. */
val SYSTEM_SCALES = floatArrayOf(0.72f, 0.86f, 1f)
fun systemGridRows(size: Int): Int = when (size) { 0 -> 4; 1 -> 3; else -> 2 }

/**
 * Cómo se enseña cada juego: su carátula plana, en perspectiva, su cartucho o disco, o una de las imágenes
 * de su carpeta de ES-DE ([folder]). El ajuste guarda la posición: las nuevas van siempre al final.
 */
enum class Covers(val label: S, val folder: String? = null) {
    Flat(S.IMAGE_COVER), Flow(S.COVERS_FLOW), Media(S.COVERS_MEDIA),
    Box(S.IMAGE_BOX3D, "3dboxes"), Mix(S.IMAGE_MIX, "miximages"), Screenshot(S.IMAGE_SCREENSHOT, "screenshots"),
    Title(S.IMAGE_TITLE, "titlescreens"), Marquee(S.IMAGE_MARQUEE, "marquees"), Fanart(S.IMAGE_FANART, "fanart"), Back(S.IMAGE_BACK, "backcovers");

    /** Si al juego le falta esa imagen se ve su caja hecha con la carátula, y no la carátula sola. */
    val boxed: Boolean get() = this == Flow || this == Box

    companion object {
        private val ORDER = listOf(Flat, Box, Flow, Media, Mix, Screenshot, Title, Marquee, Fanart, Back)

        /** Las que se ofrecen: las de carpeta, solo si hay imágenes suyas; la elegida ([now]) está siempre. */
        fun choices(now: Covers, available: Set<Covers> = Pictures.available): List<Covers> =
            ORDER.filter { it.folder == null || it == now || it in available }
    }
}

/** Orden de la lista de juegos. El ajuste guarda la posición: los nuevos van siempre al final. */
enum class Sort(private val text: S) {
    Name(S.SORT_NAME), Favorites(S.SORT_FAVORITES), Recent(S.SORT_RECENT), Played(S.SORT_PLAYED);

    val label: String get() = text.s
}

/** Lo que se enseña en grande al saltar por la lista: la letra o la posición. Cada salto es uno nuevo, aunque diga lo mismo. */
class Jump(val text: String)

/** Estado de la interfaz. Lo modifica el mando y lo pinta Compose. */
class UiState {
    var hasAccess by mutableStateOf(false)
    var loading by mutableStateOf(true)
    var systems by mutableStateOf<List<GameSystem>>(emptyList())

    /** Los sistemas encontrados en la memoria, sin colecciones ni sistemas propios. */
    var library by mutableStateOf<List<GameSystem>>(emptyList())

    /** Teclado y lista para escribir un nombre o elegir juegos, apps o emulador. */
    var picker by mutableStateOf<Picker?>(null)

    /** Cuadro de la colección o sistema propio elegido (Y), su fila y si borrar espera la confirmación. */
    var shelfOpen by mutableStateOf(false)
    var shelfRow by mutableStateOf(0)
    var shelfArmed by mutableStateOf(false)
    var screen by mutableStateOf(Screen.Systems)
    var systemIndex by mutableStateOf(0)
    var view by mutableStateOf(ViewMode.Row)
    var sort by mutableStateOf(Sort.Name)
    var launching by mutableStateOf(false)

    /** Juego cuyo vídeo o carátula se está viendo a pantalla completa. */
    var viewer by mutableStateOf<Game?>(null)

    /** El vídeo del visor trae dos pantallas apiladas y se reparte entre las dos de la consola. */
    var viewerSplit = false

    /** Ficha del juego abierta (X): el juego, su sistema de verdad, lo que trae su gamelist.xml (null si nada) y el scroll de la descripción. */
    var details by mutableStateOf<Game?>(null)
    var detailsDef by mutableStateOf<SystemDef?>(null)
    var detailsInfo by mutableStateOf<GameInfo?>(null)
    val detailsScroll = androidx.compose.foundation.ScrollState(0)

    /** «Más» de la ficha (Y): su fila elegida, o null si está cerrado, y si ocultar el juego espera la confirmación. */
    var more by mutableStateOf<More?>(null)
    var hideArmed by mutableStateOf(false)

    /** Panel de filtros de la lista: su fila elegida, o null si está cerrado. */
    var filterRow by mutableStateOf<FilterRow?>(null)

    /** Filtro de la lista de cada sistema, solo durante la sesión, y lo que se sabe de sus juegos por clave de juego, leído al abrir el panel. */
    val listFilters = mutableStateMapOf<String, GameFilter>()
    val facets = mutableStateMapOf<String, Facets>()

    /** Letra o posición que se enseña al saltar por la lista. */
    var jump by mutableStateOf<Jump?>(null)

    /** Pulsa un botón del mando desde un toque en la pantalla, y abre una sección de los ajustes. Los pone MainActivity. */
    var press: (Int) -> Unit = {}
    var openSection: (Section) -> Unit = {}

    /** La lista de sistemas o juegos está a la vista sin nada encima: solo entonces atiende al dedo. */
    val listFree: Boolean get() = !intro && !launching && !settingsOpen && !cartOpen && !shelfOpen && picker == null && details == null && filterRow == null &&
        viewer == null && web == null && licenses == null && askKeys == 0 && !askUpdate

    /** Y las filas de los ajustes, solo sin otra pantalla encima. */
    val settingsFree: Boolean get() = settingsPick < 0 && !paintOpen && picker == null && web == null && licenses == null && askKeys == 0 && !askUpdate

    /** Hay delante un panel que Y solo cerraría; con el teclado encima no, que ahí es el espacio. */
    val panelOpen: Boolean get() = picker == null && (settingsOpen || more != null || cartOpen || filterRow != null || shelfOpen)
    val music = MusicPlayer()
    var message by mutableStateOf<String?>(null)
    val gameIndex = mutableStateMapOf<String, Int>()
    val filters = mutableStateMapOf<String, Filter>()
    val frames = mutableStateMapOf<String, Frame>()
    var cards by mutableStateOf(CardStyle.Logo)
    var systemsLayout by mutableStateOf(SystemsLayout.Carousel)
    var systemsSize by mutableStateOf(2)
    /** Altura del logo del sistema sobre las tarjetas: 0 más arriba, 1 por defecto, 2 más abajo. */
    var logoHeight by mutableStateOf(1)
    var countPlace by mutableStateOf(0)
    /** El recuadro tras el dibujo en las tarjetas de mandos y consolas. */
    var cardBack by mutableStateOf(true)
    var covers by mutableStateOf(Covers.Flat)
    var oled by mutableStateOf(false)
    var legend by mutableStateOf(true)

    /** La hora y la batería, arriba. */
    var clock by mutableStateOf(true)
    var battery by mutableStateOf(true)

    /** El modo rendimiento elegido, y si ahora mismo hay un juego abierto con él: los vídeos se quedan quietos. */
    var perfMode by mutableStateOf(PerfMode.Auto)
    var resting by mutableStateOf(false)

    /** Sistemas ocultos, por id: no salen en la lista ni en las colecciones; sus juegos siguen donde estaban. */
    var hidden by mutableStateOf<Set<String>>(emptySet())

    /** Juegos ocultos desde su ficha, por clave de juego: no salen en ningún sitio; sus archivos siguen donde estaban. */
    var hiddenGames by mutableStateOf<Set<String>>(emptySet())
    var settingsOpen by mutableStateOf(false)
    /** Editor del fondo personalizado, encima de los ajustes: fila y esquina elegidas. */
    var paintOpen by mutableStateOf(false)
    var paintRow by mutableStateOf(0)
    var paintPoint by mutableStateOf(0)

    /** Animación de entrada: tapa la pantalla mientras se carga la biblioteca. */
    var intro by mutableStateOf(true)

    /** Cuándo empieza a deshacerse la pantalla ([Wake]) tras despertar la consola con K'Os a la vista. */
    var wake by mutableStateOf(0L)

    /** Actualizaciones: versión instalada, la nueva si la hay y el texto de estado de la fila. */
    var version by mutableStateOf("")

    /** El servicio que ve SELECT + START dentro de los juegos está activado. */
    var gameKeys by mutableStateOf(false)
    var update by mutableStateOf<Release?>(null)
    var updateStatus by mutableStateOf("")
    var updating by mutableStateOf(false)
    var settingsRow by mutableStateOf(-1)
    var settingsSection by mutableStateOf(Section.System)

    /** El mando está en la columna de secciones de los ajustes, no en sus opciones. */
    var settingsRail by mutableStateOf(false)

    /** Valor señalado en la lista desplegada de una opción; -1 sin lista. */
    var settingsPick by mutableStateOf(-1)

    /** Imágenes que puede llevar la etiqueta en el sistema que se ajusta, buscadas en disco al abrir sus ajustes. */
    var labelChoices by mutableStateOf<List<String?>>(listOf(null, COVERS_CHOICE))

    /** Hay cuenta de ScreenScraper, mirado al abrir los ajustes. */
    var scrapeAccount by mutableStateOf(false)

    /** Cuadro del cartucho del juego elegido, abierto, y su fila. */
    var cartOpen by mutableStateOf(false)
    /** Aviso para activar el menú en el juego: 1 la primera vez, 2 si Android lo ha desactivado. */
    var askKeys by mutableStateOf(0)

    /** Cuadro que ofrece instalar la versión nueva. */
    var askUpdate by mutableStateOf(false)

    /** Panel web abierto: su servidor solo vive mientras se ve. */
    var web by mutableStateOf<WebPanel?>(null)

    /** Pantalla de licencias abierta: su lista, que la cruceta desplaza desde aquí. Cada vez se abre desde arriba. */
    var licenses by mutableStateOf<androidx.compose.foundation.lazy.LazyListState?>(null)
    var cartRow by mutableStateOf(17)

    /** Imágenes del juego que pueden ir en la etiqueta de su cartucho, buscadas al abrir el cuadro. */
    var labels by mutableStateOf<List<java.io.File>>(emptyList())

    /** Opción que espera la segunda pulsación de A (ocultar el sistema, quitar la app añadida, restablecer el cartucho); -1, ninguna. */
    var settingsArmed by mutableStateOf(-1)

    /** Id del sistema que se ajusta. Va aparte del que se ve ([current]): cambiarlo en los ajustes no mueve la lista de detrás. */
    var settingsSystem by mutableStateOf<String?>(null)

    /** Los sistemas que se pueden ajustar: ni las colecciones ni los de apps ni la música. */
    val tunable: List<GameSystem> get() = systems.filter { !it.def.own && it.def.id != MUSIC }

    /** El sistema que se ajusta; null si no hay ninguno (biblioteca vacía). */
    val tuned: GameSystem? get() = tunable.let { all -> all.firstOrNull { it.def.id == settingsSystem } ?: all.firstOrNull() }

    /** El sistema que se tiene delante, que es el que se ajusta al abrir: en una colección o en los recientes, el de verdad del juego elegido. */
    val ahead: String? get() = (if (screen == Screen.Recent) recentGame?.home else current?.let { games(it).getOrNull(indexOf(it))?.home ?: it.def })
        ?.id?.takeIf { id -> tunable.any { it.def.id == id } }

    /** Cambia al terminar una descarga de logos, para que las tarjetas vuelvan a mirar el disco. */
    val arts = mutableStateMapOf<String, java.io.File>()

    /** Claves de [arts] que se han buscado y no se encuentran, y cuántas búsquedas de arte hay en marcha. */
    val artless = mutableStateMapOf<String, Boolean>()
    var fetching by mutableStateOf(0)

    /** Favoritos y última vez jugado, por clave de juego. */
    var favorites by mutableStateOf<Set<String>>(emptySet())
    var played by mutableStateOf<Map<String, Long>>(emptyMap())

    /** Tiempo jugado, en milisegundos, por clave de juego. */
    var times by mutableStateOf<Map<String, Long>>(emptyMap())

    /** Guardar la partida al salir para seguir ahí al volver a abrir el juego, y adelantar la respuesta a los botones. */
    var keepGame by mutableStateOf(true)
    var quickKeys by mutableStateOf(true)

    /** Los últimos juegos abiertos (SELECT), el elegido y las fotos de donde se dejaron, por ruta del juego. */
    var recent by mutableStateOf<List<Game>>(emptyList())
    var recentIndex by mutableStateOf(0)
    var snaps by mutableStateOf<Map<String, Snap>>(emptyMap())
    val recentGame: Game? get() = recent.getOrNull(recentIndex)

    /** El sistema que da color a la pantalla: en los recientes, el del juego elegido. */
    val face: SystemDef? get() = if (screen == Screen.Recent) recentGame?.home else current?.def

    private var revision by mutableStateOf(0)
    private val ordered = HashMap<String, List<Game>>()

    val current: GameSystem? get() = systems.getOrNull(systemIndex)
    fun indexOf(system: GameSystem): Int = (gameIndex[system.def.id] ?: 0).coerceIn(0, games(system).lastIndex.coerceAtLeast(0))
    fun key(system: GameSystem, game: Game): String = "${(game.home ?: system.def).id}/${game.file.name}"

    /** El sistema de verdad del juego: en una colección, el suyo; si no, [system]. */
    fun home(system: GameSystem, game: Game): GameSystem =
        game.home?.let { home -> systems.firstOrNull { it.def.id == home.id } } ?: system
    fun isFavorite(system: GameSystem, game: Game): Boolean = key(system, game) in favorites

    /**
     * Juego del cuadro del cartucho: el elegido en la lista, si su sistema tiene cartucho dibujado
     * y no hay imagen real de su soporte. Sin él, el cuadro no se abre.
     */
    fun cartGame(): Pair<GameSystem, Game>? {
        if (screen != Screen.Games) return null
        val shown = current ?: return null
        val game = games(shown).getOrNull(indexOf(shown)) ?: return null
        val system = home(shown, game)
        if (!hasCartridge(system.def)) return null
        return if (photoOf(system.def, game) == null) system to game else null
    }

    /** Filtro puesto en la lista del sistema, o null. */
    fun filterOf(system: GameSystem): GameFilter? = listFilters[system.def.id]?.takeIf { it.active }

    /** Juegos del sistema en el orden elegido y con su filtro. Se calcula una vez y se reutiliza hasta [reorder]. */
    fun games(system: GameSystem): List<Game> {
        revision
        // La clave de cada juego se forma una vez, no en cada comparación del orden.
        return ordered.getOrPut(system.def.id) {
            val filter = filterOf(system)
            val known = facets[system.def.id]?.of.orEmpty()
            when (sort) {
                Sort.Name -> system.games
                Sort.Favorites -> system.games.map { it to (key(system, it) in favorites) }.sortedByDescending { it.second }.map { it.first }
                Sort.Recent -> system.games.map { it to (played[key(system, it)] ?: 0L) }.sortedByDescending { it.second }.map { it.first }
                Sort.Played -> system.games.map { it to (times[key(system, it)] ?: 0L) }.sortedByDescending { it.second }.map { it.first }
            }.let { all -> if (filter == null) all else all.filter { game -> key(system, game).let { filter.keeps(known[it], it in played) } } }
        }
    }

    fun reorder() {
        ordered.clear()
        revision++
    }
}

class MainActivity : ComponentActivity() {
    internal val ui = UiState()
    private val prefs by lazy { getSharedPreferences("kos", MODE_PRIVATE) }

    /** Juego que esperaba a que el usuario diera acceso a su carpeta. */
    private var pending: Pair<SystemDef, Game>? = null
    /** Hay una búsqueda de un juego concreto en marcha. */
    private var scraping = false
    internal val scrapeWorker by lazy { ScrapeWorker(applicationContext) }
    private val playClock by lazy { PlayClock.of(this) }

    /** Último juego que ha salido al azar, por su ruta: el siguiente es otro. */
    private var lastRandom: String? = null

    /** Juego del que se está buscando el título a mano. */
    private var scrapeTarget: Pair<SystemDef, Game>? = null

    /** X está pulsada en la lista de juegos: al soltar abre la ficha; mantenida busca el juego. */
    private var mediaArmed = false

    /** SELECT está pulsada en sistemas o juegos: al soltar, recientes o favorito; mantenida, buscar un juego. */
    private var selectArmed = false

    /** Lista de la búsqueda de juegos con sus títulos ya normalizados, para la biblioteca y los ocultos con que se hizo. */
    private var searchFor: Triple<List<GameSystem>, Set<String>, Set<String>>? = null
    private var searchItems: Pair<List<PickItem>, List<String>> = emptyList<PickItem>() to emptyList()

    /** Núcleo y momento del último juego abierto en RetroArch, para avisar si se cierra al instante. */
    private var launchedCore: String? = null
    private var launchedAt = 0L

    /** Juego para el que se está eligiendo una imagen de etiqueta. */
    private var labelFor: Pair<GameSystem, Game>? = null

    /** Imagen elegida a mano para la etiqueta: se copia a su carpeta y queda puesta en ese juego. */
    private val pickLabel = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val (system, game) = labelFor ?: return@registerForActivityResult
        labelFor = null
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    val ext = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(contentResolver.getType(uri)).orEmpty().lowercase()
                    contentResolver.openInputStream(uri)!!.use { saveLabel(applicationContext, system.def, game, it, ext) }
                }.getOrNull()
            }
            if (saved == null) { ui.message = S.LABEL_FAILED.s; return@launch }
            setCustom(system.def, game, (Customs[customKey(system.def, game)] ?: Custom()).copy(label = saved))
            if (ui.cartGame()?.second == game) ui.labels = withContext(Dispatchers.IO) { labelImages(applicationContext, system.def, game) }
        }
    }

    /** App a la que se le está eligiendo imagen propia. */
    private var imageFor: String? = null

    private val pickAppImage = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val pkg = imageFor ?: return@registerForActivityResult
        imageFor = null
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    val ext = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(contentResolver.getType(uri)).orEmpty().lowercase()
                    contentResolver.openInputStream(uri)!!.use { saveAppImage(applicationContext, pkg, it, ext) }
                }.isSuccess
            }
            if (saved) refreshShelves() else ui.message = S.LABEL_FAILED.s
        }
    }

    /** Android 8 a 10: el permiso de almacenamiento se pide con el diálogo de Android; al darlo se buscan los juegos. */
    private val askStorage = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (checkAccess()) return@registerForActivityResult
        // Negado sin opción de volver a preguntar («no volver a preguntar»): Android ya no enseña el diálogo y
        // queda darlo en la ficha de la app. Se decide aquí, no con una marca guardada, que la copia de
        // seguridad de Android podría traer a una instalación nueva. Un resultado vacío es un diálogo cerrado.
        if (result.isNotEmpty() && !shouldShowRequestPermissionRationale(Manifest.permission.WRITE_EXTERNAL_STORAGE))
            runCatching { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))) }
    }

    private val pickFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        val waiting = pending
        pending = null
        if (tree == null) {
            ui.message = S.NO_FOLDER_ACCESS.s
            return@registerForActivityResult
        }
        contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ui.message = null
        // Si la carpeta elegida no contiene el juego, avisamos en vez de volver a abrir el selector.
        waiting?.let { (system, game) ->
            lifecycleScope.launch {
                // El resultado llega antes de que K'Os esté del todo de vuelta, y al volver se reanuda lo parado.
                withResumed { }
                clearTheWay(packageOf(applicationContext, system.active))
                when (val result = launchGame(this@MainActivity, system, game)) {
                    is LaunchResult.Failed -> ui.message = result.message
                    is LaunchResult.NeedsFolder -> ui.message = S.WRONG_FOLDER.s
                    LaunchResult.Started -> {
                        track(system, game)
                        markPlayed(system, game)
                        if (ui.sort == Sort.Recent) ui.current?.let { reorder(it) {} }
                        return@launch
                    }
                }
                resumeWork()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        Tv.on = tv
        val (view, covers) = migrateView(prefs.getInt("view", 0), prefs.getInt("covers", if (prefs.getBoolean("boxes3d", false)) 1 else 0))
        ui.view = ViewMode.entries.getOrElse(view) { ViewMode.Row }
        if (view != prefs.getInt("view", 0)) prefs.edit().putInt("view", view).putInt("covers", covers).apply()
        ui.sort = Sort.entries.getOrElse(prefs.getInt("sort", 0)) { Sort.Name }
        ui.cards = CardStyle.entries.getOrElse(prefs.getInt("cards", CardStyle.Logo.ordinal)) { CardStyle.Logo }
        ui.systemsLayout = SystemsLayout.entries.getOrElse(prefs.getInt("systems_layout", 0)) { SystemsLayout.Carousel }
        ui.systemsSize = prefs.getInt("systems_size", 2).coerceIn(0, 2)
        ui.logoHeight = prefs.getInt("logo_height", 1).coerceIn(0, 2)
        ui.countPlace = prefs.getInt("count_place", 0).coerceIn(0, 2)
        ui.covers = Covers.entries.getOrElse(covers) { Covers.Flat }
        ui.oled = prefs.getBoolean("oled", false)
        ui.legend = prefs.getBoolean("legend", true)
        ui.clock = prefs.getBoolean("show_clock", true)
        ui.battery = prefs.getBoolean("show_battery", true)
        ui.hidden = prefs.getStringSet("hidden_systems", emptySet())!!.toSet()
        ui.hiddenGames = prefs.getStringSet("hidden_games", emptySet())!!.toSet()
        ui.times = playClock.times
        ui.press = { code -> for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) handleKey(KeyEvent(action, code)) }
        ui.openSection = { section -> ui.settingsRail = true; ui.settingsSection = section; tuneSystem() }
        Pad.nintendo = prefs.getBoolean("pad_nintendo", false)
        // En una tele sin mando de juego conectado, la leyenda empieza hablando del mando a distancia. Hay teles con
        // dispositivos internos que dicen ser gamepad (el de búsqueda por voz de TCL): cuenta solo el que tiene
        // palancas o va enchufado de fuera.
        if (tv) Press.remote = InputDevice.getDeviceIds().none { id ->
            InputDevice.getDevice(id)?.let { d ->
                d.supportsSource(InputDevice.SOURCE_GAMEPAD) && (d.supportsSource(InputDevice.SOURCE_JOYSTICK) || (Build.VERSION.SDK_INT >= 29 && d.isExternal))
            } == true
        }
        ui.quickKeys = prefs.getBoolean("quick_keys", true)
        ui.keepGame = prefs.getBoolean("keep_game", true)
        ui.perfMode = PerfMode.entries.firstOrNull { it.name == prefs.getString(PERF_KEY, null) } ?: PerfMode.Auto
        // Antes de que los efectos guarden lo suyo: sin nada guardado, está recién instalado.
        val fresh = prefs.all.isEmpty()
        loadFx(this, prefs, save = true)
        // Sin transiciones no hay intro.
        if (Fx.motion == Amount.Off) ui.intro = false
        CartSounds.enabled = prefs.getBoolean("cart_sounds", true)
        ScrapeSettings.load(prefs)
        ui.cardBack = prefs.getBoolean("card_back", true)
        // Recién instalado empieza en Pop; quien ya usaba K'Os sin elegir tema sigue en el oscuro de antes.
        if (!prefs.contains("theme")) prefs.edit().putInt("theme", (if (fresh) Theme.Pop else Theme.Dark).ordinal).apply()
        loadSkin(prefs)
        ui.version = runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull().orEmpty()
        onUpdateFailed = { cancelled -> ui.updating = false; ui.updateStatus = ""; if (!cancelled) ui.message = S.UPDATE_FAILED.s }
        ui.music.onProblem = { ui.message = it }
        ui.music.preset = EqPreset.entries.getOrElse(prefs.getInt("eq", 0)) { EqPreset.Flat }
        prefs.getString("eq_manual", null)?.split(",")?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == EQ_BANDS.size }
            ?.forEachIndexed { band, gain -> ui.music.manual[band] = gain.coerceIn(-EQ_MAX, EQ_MAX) }
        I18n.choice = Lang.entries.getOrNull(prefs.getInt("lang", -1))
        for (def in SYSTEMS) prefs.getString("emu_app_${def.id}", null)?.let { Emulators.extra[def.id] = Launch.App(it.substringAfter('|'), it.substringBefore('|'), "") }
        for (def in SYSTEMS) prefs.getString("emu_${def.id}", null)?.let { Emulators.chosen[def.id] = it }
        Shelves.load(prefs)
        for (def in SYSTEMS) prefs.getString("label_${def.id}", null)?.let { Labels.chosen[def.id] = it }
        lifecycleScope.launch(Dispatchers.IO) { for (def in SYSTEMS) if (def.id in Labels.chosen) loadLabels(applicationContext, def) }
        for (id in MODELS.keys) modelPick[id] = prefs.getInt("model_$id", 0)
        for (def in SYSTEMS) if (prefs.contains("crop_${def.id}")) MediaCrop[def.id] = prefs.getBoolean("crop_${def.id}", false)
        for (def in SYSTEMS) if (prefs.contains("upright_${def.id}")) MediaUpright[def.id] = prefs.getBoolean("upright_${def.id}", false)
        for (def in SYSTEMS) if (prefs.contains("game_screen_${def.id}")) Dual.gameScreen[def.id] = prefs.getInt("game_screen_${def.id}", 0)
        for ((key, value) in prefs.all) if (key.startsWith("shell_") && value is String) Customs[key.removePrefix("shell_")] = Custom.decode(value)
        Dual.mode = prefs.getInt("dual", 1)
        Dual.stageSize = prefs.getInt("stage_size", 2)
        Dual.stageCovers = Covers.entries.getOrElse(prefs.getInt("stage_covers", Covers.Media.ordinal)) { Covers.Media }
        Dual.listSize = prefs.getInt("list_size", 2)
        Dual.gamesSize = prefs.getInt("games_size", 2)
        Dual.videoSound = prefs.getBoolean("video_sound", true)
        Dual.saver = prefs.getInt("saver_delay", 20)
        Dual.videoDelay = prefs.getInt("video_delay", 2)
        Dual.main = this
        Dual.watch(this)
        ui.favorites = prefs.getStringSet("favorites", emptySet())!!.toSet()
        ui.played = prefs.getStringSet("played", emptySet())!!.mapNotNull {
            val at = it.substringBefore('|').toLongOrNull() ?: return@mapNotNull null
            it.substringAfter('|') to at
        }.toMap()
        // Con las pantallas intercambiadas, esta ventana enseña el escaparate y la otra, la lista.
        val display = displayId
        setContent { Rested(display) { if (Dual.listOnSecond) Stage(ui) else KosApp(ui); Viewer(ui, display); Wake(ui.wake) } }
    }

    /** La consola se durmió con K'Os a la vista. */
    private var asleep = false

    override fun onStart() {
        super.onStart()
        ui.music.resume()
        // Con la otra pantalla en uso, su ventana se cerró al suspender: se la espera un momento para
        // que las dos se deshagan a la vez; al volver, ella adelanta la hora.
        if (asleep) ui.wake = android.os.SystemClock.uptimeMillis() + if (Dual.placed && Dual.second == null) WAKE_WAIT_MS else WAKE_MS
        asleep = false
        closeOthers()
        watchFrames()
    }

    /** La medida de los fotogramas en marcha, y si en este arranque ya ha salido bien: no hace falta repetirla. */
    private var watch: FrameWatch? = null
    private var smooth = false

    /**
     * Con el nivel automático se comprueba que el aparato llega: si va a tirones baja un escalón, se apunta con la versión
     * de K'Os y se vuelve a medir. Nunca sube solo.
     */
    private fun watchFrames() {
        watch?.stop()
        watch = null
        if (smooth || fxLevel != FxLevel.Auto || lower(fxAuto) == null) return
        @Suppress("DEPRECATION") val screen = windowManager.defaultDisplay
        val worker = scrapeWorker
        // Buscando juegos o imágenes, o con un vídeo puesto (que marca su propio ritmo), lo medido no dice nada.
        watch = FrameWatch(window, { screen.refreshRate }, { ui.loading || reading.get() > 0 || worker.total > 0 || videosOn.get() > 0 }) { slow ->
            val next = lower(fxAuto)
            if (slow && next != null) {
                prefs.edit().putString("fx_auto_cap", capText(next, BuildConfig.VERSION_NAME)).apply()
                loadFx(this, prefs)
            } else smooth = true
            watchFrames()
        }
    }

    /**
     * En la tele la memoria va justa: al abrir K'Os se cierran las apps que quedan detrás. El sistema
     * solo cierra las que no hacen nada a la vista (la música que suena sigue), y vuelven a abrirse solas.
     * Hasta Android 13: desde Android 14 el sistema ignora la petición para apps ajenas (como en [closeGame])
     * y es él quien las cierra cuando hace falta su memoria.
     */
    private fun closeOthers() {
        if (!isTelevision(this) || Session.inGame || Session.suspended) return
        closeApps(null)
    }

    /** Cierra las apps de fondo que se puedan ([appsToClose]) menos [opening], la que se va a abrir; null desde Android 14, que no deja. */
    private fun closeApps(opening: String?): kotlinx.coroutines.Job? {
        if (android.os.Build.VERSION.SDK_INT >= 34) return null
        val ownSounds = (if (ui.music.playing) 1 else 0) + videosOn.get()
        // Los emuladores que se dejaron detrás con su partida perderían lo que no hayan guardado.
        Session.leave()
        val games = Session.left + setOfNotNull(opening)
        return lifecycleScope.launch(Dispatchers.IO) {
            val manager = getSystemService(android.app.ActivityManager::class.java)
            for (pkg in appsToClose(backgroundApps(applicationContext), inUse(applicationContext, games, ownSounds))) runCatching { manager.killBackgroundProcesses(pkg) }
        }
    }

    /** Lo que el modo rendimiento paró al abrir el juego y hay que reanudar al volver. */
    private class Paused(val scrape: ScrapeWorker.Rest?, val waiting: Boolean, val art: Boolean)
    private var paused: Paused? = null

    /**
     * Con el modo rendimiento, lo último antes de abrir un juego en [pkg]: se para lo que K'Os esté haciendo, se sueltan las
     * imágenes y, en la tele, se cierran las apps de fondo, sin esperar por ellas más de [CLEAR_MS].
     */
    private suspend fun clearTheWay(pkg: String?) {
        if (!performanceMode(applicationContext, prefs)) return
        // Cerrar las apps de otros es solo cosa de la tele: en una consola no se tocan, ni con el modo puesto a mano.
        val closing = if (isTelevision(this)) closeApps(pkg) else null
        if (paused == null) paused = Paused(scrapeWorker.pause() ?: restPending, nextScrape?.isActive == true, artJobs.isNotEmpty())
        scrapeWorker.stop()
        nextScrape?.cancel()
        artJobs.toList().forEach { it.cancel() }
        ui.viewer = null
        ui.resting = true
        ui.music.unload()
        trimImages()
        withTimeoutOrNull(CLEAR_MS) { closing?.join() }
        if (ui.web?.installerOpen == false) closeWebPanel()
    }

    /** De vuelta del juego, o si no llegó a abrirse: sigue lo que paró [clearTheWay]. */
    private fun resumeWork() {
        ui.resting = false
        val was = paused ?: return
        paused = null
        if (was.art) fetchArt()
        if (was.scrape?.manual == true) startScrape(was.scrape.order, manual = true, was.scrape)
        else if (was.scrape != null || was.waiting) scrapeSoon(was.scrape)
    }

    /** Las imágenes se sueltan cuando Android avisa de que falta memoria y, con K'Os tapado, si hay un juego delante ([dropsImages]). */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (dropsImages(level, Session.inGame, LowMemory)) trimImages()
    }

    override fun onStop() {
        watch?.stop()
        watch = null
        ui.music.interrupt()
        asleep = !getSystemService(android.os.PowerManager::class.java).isInteractive
        if (asleep) closeWebPanel()
        if (asleep) Dual.slept = true
        super.onStop()
    }

    override fun onDestroy() {
        onUpdateFailed = null
        if (Dual.main === this) Dual.main = null
        Dual.second?.finish()
        ui.music.release()
        super.onDestroy()
    }

    /** Espera al instalador abierto desde el panel web; pasado el tiempo, el panel se cierra igual. */
    private var installerWait: kotlinx.coroutines.Job? = null

    /** Abre el panel web: arranca su servidor en la red local y enseña dirección y PIN. */
    private fun openWebPanel() {
        if (ui.web != null) return
        ui.web = WebPanel(this).also { it.start() }
        // Lo que llega por la web no cuenta como uso: sin esto la pantalla (o el salvapantallas) cortaría las subidas.
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // Con el instalador del sistema delante no llega ningún aviso propio al apagar la pantalla: se escucha aquí.
        screenOff = object : android.content.BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = closeWebPanel()
        }.also {
            androidx.core.content.ContextCompat.registerReceiver(
                this, it, android.content.IntentFilter(Intent.ACTION_SCREEN_OFF), androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }
    }

    /** Apagado de pantalla mientras el panel web está abierto. */
    private var screenOff: android.content.BroadcastReceiver? = null

    /** Cierra el panel web y su servidor. Si se subió o borró algún juego, se vuelve a leer la biblioteca. */
    private fun closeWebPanel() {
        val web = ui.web ?: return
        installerWait?.cancel()
        screenOff?.let { runCatching { unregisterReceiver(it) } }
        screenOff = null
        window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        web.stop()
        ui.web = null
        if (web.changed) rescan()
        // Los ajustes importados solo se leen al crear la pantalla: se vuelve a crear para que valgan ya.
        if (web.settingsChanged) recreate()
    }

    /** Con el panel web delante: confirmar o rechazar el APK subido y, si no hay ninguno, cerrar. */
    private fun onWebKey(web: WebPanel, code: Int, repeat: Int) {
        if (repeat != 0) return
        val back = code == KeyEvent.KEYCODE_BUTTON_B || code == KeyEvent.KEYCODE_BACK
        if (web.offer != null) {
            if (code in CONFIRM) web.accept() else if (back) web.reject()
            return
        }
        if (back || code == KeyEvent.KEYCODE_BUTTON_START) closeWebPanel()
    }

    /** Con las licencias delante: la cruceta desplaza de una en una (mantenida, sigue) y B o ATRÁS vuelve a los ajustes. */
    private fun onLicensesKey(list: androidx.compose.foundation.lazy.LazyListState, code: Int, repeat: Int) {
        when (code) {
            KeyEvent.KEYCODE_DPAD_UP -> lifecycleScope.launch { list.scrollToItem((list.firstVisibleItemIndex - 1).coerceAtLeast(0)) }
            KeyEvent.KEYCODE_DPAD_DOWN -> if (list.canScrollForward) lifecycleScope.launch { list.scrollToItem(list.firstVisibleItemIndex + 1) }
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> if (repeat == 0) ui.licenses = null
        }
    }

    /** Los últimos juegos, con la foto de donde se dejó cada uno. */
    private fun openRecent() {
        loadRecent()
        // Sin nada jugado aún, lo útil es buscar a qué jugar.
        if (ui.recent.isEmpty()) { openSearch(); return }
        ui.screen = Screen.Recent
    }

    private fun loadRecent() {
        val pool = ui.systems.filter { !it.def.own || Shelves.of(it.def.id)?.apps == true }
        val games = recentGames(ui.played, pool)
        ui.recent = games
        ui.recentIndex = 0
        lifecycleScope.launch { ui.snaps = withContext(Dispatchers.IO) { games.mapNotNull { game -> snapOf(game)?.let { game.file.path to it } }.toMap() } }
    }

    /** Tras ocultar algo con los últimos juegos detrás: se quita de ellos y, si no queda ninguno, se vuelve a los sistemas. */
    private fun trimRecent() {
        if (ui.screen != Screen.Recent) return
        loadRecent()
        if (ui.recent.isEmpty()) ui.screen = Screen.Systems
    }

    private fun onRecentKey(code: Int, repeat: Int) {
        when (code) {
            KeyEvent.KEYCODE_DPAD_LEFT -> ui.recentIndex = (ui.recentIndex - 1).coerceAtLeast(0)
            KeyEvent.KEYCODE_DPAD_RIGHT -> ui.recentIndex = (ui.recentIndex + 1).coerceAtMost(ui.recent.lastIndex)
            KeyEvent.KEYCODE_BUTTON_L1 -> ui.recentIndex = 0
            KeyEvent.KEYCODE_BUTTON_R1 -> ui.recentIndex = ui.recent.lastIndex
            in CONFIRM -> if (repeat == 0) ui.recentGame?.let { game ->
                ui.systems.firstOrNull { it.def.id == game.home?.id }?.let { play(it, game, other = false) }
            }
            KeyEvent.KEYCODE_BUTTON_Y -> if (repeat == 0) openSearch()
            KeyEvent.KEYCODE_BUTTON_START -> if (repeat == 0) openSettings()
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_BACK -> if (repeat == 0) ui.screen = Screen.Systems
        }
    }

    private fun openMusic() {
        ui.screen = Screen.Music
        if (ui.music.scanned) return
        lifecycleScope.launch {
            ui.music.tracks = withContext(Dispatchers.IO) { scanMusic(applicationContext) }
            ui.music.scanned = true
        }
    }

    private fun onMusicKey(code: Int, repeat: Int) {
        val music = ui.music
        if (music.eqOpen) {
            when (code) {
                KeyEvent.KEYCODE_DPAD_LEFT -> music.eqBand = (music.eqBand - 1).coerceAtLeast(0)
                KeyEvent.KEYCODE_DPAD_RIGHT -> music.eqBand = (music.eqBand + 1).coerceAtMost(EQ_BANDS.lastIndex)
                KeyEvent.KEYCODE_DPAD_UP -> music.nudge(1)
                KeyEvent.KEYCODE_DPAD_DOWN -> music.nudge(-1)
                KeyEvent.KEYCODE_BUTTON_L1 -> if (repeat == 0) music.cyclePreset(-1)
                KeyEvent.KEYCODE_BUTTON_R1 -> if (repeat == 0) music.cyclePreset(1)
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BACK -> {
                    music.eqOpen = false
                    prefs.edit().putInt("eq", music.preset.ordinal).putString("eq_manual", music.manual.joinToString(",")).apply()
                }
            }
            return
        }
        when (code) {
            KeyEvent.KEYCODE_BUTTON_START -> if (repeat == 0) music.eqOpen = true
            KeyEvent.KEYCODE_DPAD_UP -> music.move(-1)
            KeyEvent.KEYCODE_DPAD_DOWN -> music.move(1)
            KeyEvent.KEYCODE_BUTTON_L1 -> music.move(-10)
            KeyEvent.KEYCODE_BUTTON_R1 -> music.move(10)
            in CONFIRM -> if (repeat == 0) music.activate()?.let { ui.message = it }
            KeyEvent.KEYCODE_DPAD_RIGHT -> if (repeat == 0) music.skip(1)?.let { ui.message = it }
            KeyEvent.KEYCODE_DPAD_LEFT -> if (repeat == 0) music.skip(-1)?.let { ui.message = it }
            KeyEvent.KEYCODE_BUTTON_X -> if (repeat == 0) {
                music.shuffle = !music.shuffle
                ui.message = if (music.shuffle) S.SHUFFLE_ON.s else S.SHUFFLE_OFF.s
            }
            KeyEvent.KEYCODE_BUTTON_Y -> if (repeat == 0) {
                music.release()
                music.scanned = false
                openMusic()
            }
            // SELECT al soltarla vuelve, como B; mantenida enseña el resto de la leyenda.
            KeyEvent.KEYCODE_BUTTON_SELECT -> if (repeat == 0) selectArmed = true else { selectArmed = false; Press.more = true }
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> ui.screen = Screen.Systems
        }
    }

    override fun onResume() {
        super.onResume()
        installerWait?.cancel()
        ui.web?.installerOpen = false
        pace.press(android.os.SystemClock.uptimeMillis())
        val access = checkAccess()
        displaysChanged()
        returned(displayId)
        askGameKeys()
        checkUpdate(silent = true)
        offerUpdate()
        if (access && !ui.loading) findLabels(force = false)
        readRecipes()
        // Sin RetroArch (una tele recién puesta), los sistemas con núcleo integrado se abren con él.
        lifecycleScope.launch { refreshCores() }
    }

    /** Fecha del emulators.json leído: al volver a K'Os solo se relee si ha cambiado (lo editan a mano). */
    private var recipesRead = -1L
    private var readingRecipes = false

    private fun readRecipes() {
        val file = recipesFile(applicationContext) ?: return
        if (readingRecipes) return
        readingRecipes = true
        val known = recipesRead
        lifecycleScope.launch {
            val read = withContext(Dispatchers.IO) {
                fun stamp() = if (file.isFile) file.lastModified() else 0L
                if (stamp() == known) null else loadRecipes(file) to stamp()
            }
            readingRecipes = false
            if (read == null) return@launch
            Emulators.recipes = read.first.recipes
            recipesRead = read.second
            read.first.problem?.let { ui.message = it }
        }
    }

    /**
     * Mira si hay permiso para leer los juegos y, recién dado o sin nada encontrado, vuelve a buscar. Con una
     * búsqueda en marcha no lanza otra: tras el diálogo del permiso llegan su respuesta y onResume seguidos.
     */
    private fun checkAccess(): Boolean {
        val access = storageAccess(this)
        if (access && (!ui.hasAccess || ui.systems.isEmpty() && !ui.loading)) rescan()
        ui.hasAccess = access
        if (!access) ui.loading = false
        return access
    }

    /**
     * El menú en el juego depende de un permiso que Android solo deja activar a mano en sus ajustes: se
     * ofrece una vez al empezar, y otra si estaba activado y Android lo ha quitado (al forzar el cierre).
     * Con el permiso de ADB, tras un cierre forzado vuelve solo; si lo quitó la persona, se respeta.
     */
    private fun askGameKeys() {
        val was = prefs.getBoolean("in_game_on", false)
        if (was && !ui.gameKeys && !Session.keysChecked && wasForceStopped(this)) ui.gameKeys = enableGameKeys(this)
        Session.keysChecked = true
        if (keysAsked && !ui.gameKeys) ui.message = S.IN_GAME_MISSING.s
        keysAsked = false
        if (ui.gameKeys) {
            ui.askKeys = 0
            if (!was) prefs.edit().putBoolean("in_game_on", true).apply()
        } else if (ui.hasAccess && !Session.inGame && (was || !prefs.getBoolean("in_game_asked", false)) && !isTelevision(this)) {
            // En la tele no se pregunta: el motor integrado tiene su propio menú y el ajuste a mano sigue ahí.
            ui.askKeys = if (was) 2 else 1
        }
    }

    private fun answerGameKeys(accept: Boolean) {
        ui.askKeys = 0
        prefs.edit().putBoolean("in_game_asked", true).putBoolean("in_game_on", false).apply()
        if (accept) turnOnGameKeys()
    }

    /** Se ha ido a los ajustes de accesibilidad: al volver sin activarlo, se explica la otra vía. */
    private var keysAsked = false

    private fun turnOnGameKeys() {
        if (enableGameKeys(this)) {
            ui.gameKeys = true
            prefs.edit().putBoolean("in_game_on", true).apply()
            ui.message = S.IN_GAME_READY.s
            return
        }
        keysAsked = true
        runCatching { startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        android.widget.Toast.makeText(this, S.IN_GAME_HOW.s, android.widget.Toast.LENGTH_LONG).show()
    }

    /** Abre o cierra la segunda ventana según las pantallas encendidas ahora. */
    fun displaysChanged() {
        val dual = Dual.available
        Dual.sync(this)
        // Al aparecer la segunda pantalla hace falta el arte del escaparate.
        if (Dual.available && !dual && ui.systems.isNotEmpty()) fetchArt()
    }

    /** Se ha vuelto del juego, o ha acabado: hasta aquí cuenta lo jugado, o hasta que RetroArch lo cerró, si lo apuntó. */
    private fun endPlay() {
        val open = playClock.open
        val game = Session.game?.takeIf { Session.inGame && Session.system?.active is Launch.RetroArch }
        lifecycleScope.launch {
            val ended = game?.let { withContext(Dispatchers.IO) { closedAt(it) } }
            // Mientras se miraba ya se ha abierto otro juego, que cerró la cuenta de este.
            if (playClock.open != open || !playClock.stop(ended)) return@launch
            ui.times = playClock.times
            if (ui.sort == Sort.Played) ui.current?.let { reorder(it) {} }
        }
    }

    /** Una ventana de K'Os vuelve a verse en [display]; si allí estaba el juego, se ha salido de él. */
    fun returned(display: Int) {
        ui.launching = false
        // Sin el núcleo, RetroArch se queda en negro y no avisa; Android no deja mirar sus núcleos,
        // así que volver a los pocos segundos es la única pista de que no llegó a arrancar.
        ui.gameKeys = gameKeysEnabled(this)
        if (Session.inGame && Dual.gameDisplay.let { it != null && it != display }) return
        Dual.playing = null
        endPlay()
        // El juego recién abierto deja ahora la lista de los que están sin jugar.
        ui.current?.let { if (ui.filterOf(it)?.unplayed == true) reorder(it) {} }
        Session.launcherVisible = true
        if (Session.inGame && Session.closing == null && Session.system?.active is Launch.RetroArch) Session.suspended = true
        Session.leave()
        Session.inGame = false
        // Con la foto que acaba de dejar el juego.
        if (ui.screen == Screen.Recent) loadRecent()
        if (!Session.resume) lifecycleScope.launch(Dispatchers.IO) { cleanKeptState(applicationContext) }
        closeGame()
        resumeWork()
        launchedCore?.let { core ->
            if (android.os.SystemClock.elapsedRealtime() - launchedAt < QUICK_EXIT_MS) ui.message = S.CORE_HINT.s(core)
        }
        launchedCore = null
    }

    override fun onPause() {
        covered(displayId)
        // El panel web se cierra al tapar K'Os, salvo con el instalador que se abrió desde él tras confirmar en la
        // tele, y aun así no más de unos minutos ni con la pantalla apagada.
        val web = ui.web
        if (web != null && web.installerOpen && getSystemService(android.os.PowerManager::class.java).isInteractive) {
            installerWait?.cancel()
            installerWait = lifecycleScope.launch { delay(INSTALLER_MS); closeWebPanel() }
        } else closeWebPanel()
        scrapeWorker.stop()
        nextScrape?.cancel()
        if (ui.paintOpen) savePaint()
        super.onPause()
    }

    /** Algo tapa la ventana de K'Os de [display]; solo cuenta si es la pantalla del juego. */
    fun covered(display: Int) {
        if (Dual.gameDisplay.let { it == null || it == display }) Session.launcherVisible = false
    }

    /** Tras salir con el menú del juego: cierra el emulador ya tapado y, si se pidió, reabre el juego. */
    private fun closeGame() {
        val pkg = Session.closing ?: return
        val again = Session.relaunch
        Session.closing = null
        Session.relaunch = false
        Session.suspended = false
        Session.left -= pkg
        launchedCore = null
        ignoreKeysUntil = android.os.SystemClock.uptimeMillis() + 600
        lifecycleScope.launch {
            val manager = getSystemService(android.app.ActivityManager::class.java)
            // Hasta Android 13 se puede cerrar el emulador cuando ya no se ve; desde Android 14 el sistema
            // ignora la petición y el emulador queda suspendido detrás hasta que haga falta su memoria.
            // Si se reabre el juego, basta un intento: el arranque nuevo sustituye a la sesión anterior.
            // Con el telón echado se viene de [replaceRetroArch]: RetroArch ya se ha cerrado solo.
            for (wait in if (again && Curtain.up) listOf(300L) else if (again) listOf(700L, 700L) else listOf(400L, 600L, 1000L, 2000L, 3000L)) {
                delay(wait)
                if (Session.inGame) return@launch
                runCatching { manager.killBackgroundProcesses(pkg) }
            }
            if (!again) return@launch
            val def = Session.system ?: return@launch
            val game = Session.game ?: return@launch
            ui.systems.firstOrNull { it.def.id == def.id }?.let { play(it, game) }
        }
    }

    private var ignoreKeysUntil = 0L

    /** A está pulsada sobre un juego y aún no se sabe si es pulsación corta o mantenida. */
    private var armed = false

    /** Y está pulsada y aún no se sabe si es un toque (cambiar de vista) o se mantiene (cuadro del cartucho). */
    private var viewArmed = false

    private fun nextView() {
        ui.view = step(ViewMode.entries, ui.view, 1)
        prefs.edit().putInt("view", ui.view.ordinal).apply()
    }

    /** Lee la biblioteca y, antes de enseñarla, las imágenes elegidas para la lista y el escaparate. */
    private suspend fun readLibrary(): List<GameSystem> {
        val saved = snapshot
        val found = withContext(Dispatchers.IO) {
            scanLibrary(applicationContext).also { found ->
                // La foto para el próximo arranque solo se reescribe si ha cambiado algo.
                if (found != saved) saveSnapshot(java.io.File(filesDir, SNAPSHOT_FILE), snapshotKey(), found)
            }
        }
        snapshot = found
        loadPictures(found)
        // Qué otras imágenes hay solo hace falta en los ajustes: no retrasa el arranque.
        lifecycleScope.launch { Pictures.available = withContext(Dispatchers.IO) { availablePictures(applicationContext, found) } }
        return found
    }

    private suspend fun loadPictures(library: List<GameSystem>) {
        fun chosen() = setOf(ui.covers, Dual.stageCovers).filter { it.folder != null }
        val looks = chosen()
        val read = withContext(Dispatchers.IO) { looks.associateWith { readPictures(applicationContext, library, it) } }
        // Mientras se leía se ha podido elegir otra: esa lectura ya trae lo suyo.
        if (looks != chosen()) return
        Pictures.images.keys.retainAll(looks.toSet())
        Pictures.images.putAll(read)
    }

    /** Pasa a la imagen siguiente o anterior de las que hay para los juegos. */
    private fun turnImage(delta: Int) {
        ui.covers = step(Covers.choices(ui.covers), ui.covers, delta)
        prefs.edit().putInt("covers", ui.covers.ordinal).apply()
        lifecycleScope.launch { loadPictures(ui.library) }
    }

    /** Lo que hay guardado como foto de la biblioteca (la leída o la última escrita), para no reescribirla igual. */
    private var snapshot: List<GameSystem>? = null

    /** La primera búsqueda del proceso puede empezar por la foto guardada. */
    private var cold = true

    /** Lo que se ve es la foto y aún se está mirando el disco: no se busca nada en internet con ella. */
    private var checking = false

    /** Lecturas del disco en marcha (juegos, etiquetas y logos), también con la foto ya a la vista: la mira [FrameWatch] desde su hilo. */
    private val reading = java.util.concurrent.atomic.AtomicInteger()

    /** Hace [work], que lee el disco, sin que cuente en la medida de los fotogramas. */
    private fun launchRead(work: suspend () -> Unit) {
        reading.incrementAndGet()
        lifecycleScope.launch { work() }.invokeOnCompletion { reading.decrementAndGet() }
    }

    /** De qué memorias y con qué permiso se hizo la foto: si cambia, no vale. Mira el disco. */
    private fun snapshotKey() = libraryKey(storageRoots(applicationContext), storageAccess(applicationContext))

    private fun rescan() {
        forgetFailed()
        val first = cold
        cold = false
        ui.loading = true
        launchRead {
            // En frío se enseña al momento la foto de la última búsqueda, y la de verdad sigue detrás.
            val cached = if (!first) null else withContext(Dispatchers.IO) { loadSnapshot(java.io.File(filesDir, SNAPSHOT_FILE), snapshotKey()) }
            if (cached != null) {
                snapshot = cached
                loadPictures(cached)
                checking = true
                show(cached)
            }
            val found = try { readLibrary() } finally { checking = false }
            if (cached == null) show(found) else if (found != cached) swap(found)
            scrapeWorker.stop()
            // Con la biblioteca recién leída se busca de nuevo, no lo que quedaba con la de antes.
            restPending = null
            val (labels, logos) = withContext(Dispatchers.IO) { CartLabels.read(applicationContext, found) }
            CartLabels.images.clear(); CartLabels.images.putAll(labels)
            CartLabels.logos.clear(); CartLabels.logos.putAll(logos)
            findLabels(force = true)
        }
    }

    /** Enseña la biblioteca [found] con el sistema que se veía o, al arrancar, el guardado. */
    private suspend fun show(found: List<GameSystem>) {
        if (!filtersJoined(prefs)) {
            // Se une una sola vez y según con qué se juega: antes hay que saber qué emuladores faltan y qué recetas hay.
            refreshCores()
            recipesFile(applicationContext)?.takeIf { recipesRead < 0 }?.let { file ->
                val read = withContext(Dispatchers.IO) { loadRecipes(file) }
                Emulators.recipes = read.recipes
                read.problem?.let { ui.message = it }
            }
            joinFilters(applicationContext, prefs)
        }
        ui.library = found
        found.forEach {
            ui.filters[it.def.id] = filterOf(it.def)
            ui.frames[it.def.id] = frameOf(it.def)
        }
        val keep = if (ui.systems.isEmpty()) prefs.getString("system", null) else ui.current?.def?.id
        rebuild(keep)
        fetchArt()
        ui.loading = false
        refreshShelves(keep)
    }

    /** Cambia la foto por lo que hay de verdad en disco sin mover al usuario: el mismo sistema y, en cada uno, el mismo juego si sigue. */
    private suspend fun swap(found: List<GameSystem>) {
        ui.library = found
        found.forEach {
            ui.filters[it.def.id] = filterOf(it.def)
            ui.frames[it.def.id] = frameOf(it.def)
        }
        rebuild(follow = true)
        fetchArt()
    }

    /**
     * Busca lo que falta (etiquetas, carátulas…), con K'Os delante: primero el sistema que se ve, desde
     * el juego elegido hacia fuera, y luego los demás. Empieza cuando se deja de pulsar; se para sola al terminar o al tapar K'Os.
     */
    private fun findLabels(force: Boolean) {
        scrapeForced = scrapeForced || force
        if (nextScrape?.isActive != true && canScrape()) scrapeSoon()
    }

    /** La búsqueda que aún no ha empezado: espera la calma o se está ordenando. La más nueva sustituye a la anterior. */
    private var nextScrape: kotlinx.coroutines.Job? = null

    /** Lo que quedaba de una búsqueda parada, hasta que se sigue de verdad: la espera se puede interrumpir otra vez. */
    private var restPending: ScrapeWorker.Rest? = null

    /** Tras leer la biblioteca se busca aunque haga poco de la última vez. */
    private var scrapeForced = false

    /** A qué ritmo se pulsa: la búsqueda automática no compite con quien está navegando. */
    private val pace = Pace(android.os.SystemClock.uptimeMillis())

    private fun canScrape(): Boolean = !(Session.inGame || ui.library.isEmpty() || checking || scraping) && scrapeWorker.due(scrapeForced)

    /** Busca solo en cuanto se deja de pulsar un rato: lo que quedaba ([rest] o [restPending]) o todo. */
    private fun scrapeSoon(rest: ScrapeWorker.Rest? = null) {
        if (rest != null) { restPending = rest; scrapeForced = true }
        nextScrape?.cancel()
        nextScrape = lifecycleScope.launch {
            while (true) delay(pace.left(android.os.SystemClock.uptimeMillis()).takeIf { it > 0 } ?: break)
            if (!canScrape()) return@launch
            val left = restPending
            val order = left?.order ?: orderOf(all = true)
            if (!canScrape()) return@launch
            val started = startScrape(order, manual = false, left)
            // Si no ha podido empezar (sin wifi), lo que quedaba se vuelve a intentar otro rato.
            scrapeForced = left != null && !started
            if (started) restPending = null
        }
    }

    private fun startScrape(order: List<Pair<SystemDef, Game>>, manual: Boolean, rest: ScrapeWorker.Rest? = null): Boolean =
        scrapeWorker.start(lifecycleScope, order, manual, finished = ::scraped, rest) { while (pace.fast(android.os.SystemClock.uptimeMillis())) delay(200) }

    /** Juegos por buscar: los de [system] (el que se ve, si no se dice otro), desde el elegido hacia fuera; con [all], después el resto. */
    private suspend fun orderOf(all: Boolean, system: GameSystem? = ui.current): List<Pair<SystemDef, Game>> {
        val near = system?.let { ui.games(it) }.orEmpty()
        val at = system?.let { ui.indexOf(it) } ?: 0
        val rest = if (all) ui.library else emptyList()
        return withContext(Dispatchers.Default) { scrapeOrder(system?.def, near, at, rest) }
    }

    /** Fin de una búsqueda: aviso y, si llegó algo que lee la biblioteca, se vuelve a leer sin perder el juego elegido. */
    private fun scraped(found: Int, library: Boolean) {
        if (found > 0) ui.message = S.SCRAPE_FOUND.s(found)
        if (library) reloadLibrary() else if (found > 0) lifecycleScope.launch { loadPictures(ui.library) }
    }

    private fun reloadLibrary() {
        if (ui.current == null) return
        launchRead {
            ui.library = readLibrary()
            rebuild(follow = true)
        }
    }

    /** Busca a mano el juego elegido; si ScreenScraper no lo reconoce, se escribe el título. */
    private fun scrapeGame(system: GameSystem, game: Game) {
        if (scraping || game.app != null) return
        val def = game.home ?: system.def
        if (screenScraperAccount(applicationContext) == null) { ui.message = S.SCRAPE_NO_ACCOUNT.s; return }
        scraping = true
        scrapeWorker.stop()
        nextScrape?.cancel()
        ui.message = S.SCRAPE_ONE.s(game.title)
        lifecycleScope.launch {
            val result = runCatching { scrapeWorker.one(def, game, null) }
            scraping = false
            result.fold(
                onSuccess = { found ->
                    if (found == null) {
                        ui.message = null
                        scrapeTarget = def to game
                        ui.picker = Picker(Pick.ScrapeTitle, def.id, S.SCRAPE_TYPE_TITLE.s, emptyList(), emptySet(), game.title)
                    } else {
                        ui.message = if (found.first > 0) S.SCRAPE_ONE_DONE.s(game.title, found.first) else S.SCRAPE_ONE_NONE.s(game.title)
                        if (found.second) reloadLibrary()
                    }
                },
                onFailure = { ui.message = S.SCRAPE_OFFLINE.s },
            )
        }
    }

    /** Busca por el título escrito y enseña los resultados para elegir. */
    private fun typeUser(user: String) {
        ui.picker = Picker(Pick.SsUser, null, S.SS_USER.s, emptyList(), emptySet(), user)
    }

    private fun typePassword(user: String) {
        ui.picker = Picker(Pick.SsPassword, user, S.SS_PASSWORD.s, emptyList(), emptySet())
    }

    /**
     * Comprueba la cuenta y la guarda solo si vale: una errata no pisa la que ya funcionaba. Sin conexión se
     * guarda sin comprobar. La contraseña en blanco, con el usuario de antes, es la que ya había.
     */
    private fun tryAccount(user: String, typed: String) {
        val old = readAccount(applicationContext)
        val password = typed.ifEmpty { if (user == old.user) old.password else "" }
        if (password.isEmpty()) { typePassword(user); ui.message = S.SS_NO_PASSWORD.s; return }
        scraping = true
        ui.message = S.SS_CHECKING.s
        lifecycleScope.launch {
            val valid = withContext(Dispatchers.IO) { checkAccount(ScreenScraperAccount(old.devId, old.devPassword, user, password)) }
            scraping = false
            if (valid == false) { if (ui.picker == null && ui.settingsOpen) typePassword(user); ui.message = S.SS_WRONG.s }
            else storeAccount(user, password, checked = valid == true)
        }
    }

    private fun storeAccount(user: String, password: String, checked: Boolean = true) {
        val saved = saveAccount(applicationContext, user, password)
        ui.scrapeAccount = screenScraperAccount(applicationContext) != null
        ui.message = (if (!saved) S.SS_NOT_SAVED else if (user.isEmpty()) S.SS_REMOVED else if (checked) S.SS_SAVED else S.SS_UNCHECKED).s
    }

    private fun searchTitle(text: String) {
        val (def, game) = scrapeTarget ?: return
        if (text.isBlank()) return
        scraping = true
        ui.message = S.SCRAPE_ONE.s(text)
        lifecycleScope.launch {
            val (result, games) = withContext(Dispatchers.IO) { scrapeWorker.search(def, text) }
            scraping = false
            when {
                result is ScrapeResult.Stop -> ui.message = result.reason
                result is ScrapeResult.Offline -> ui.message = S.SCRAPE_OFFLINE.s
                games.isEmpty() -> {
                    ui.message = S.SCRAPE_NO_RESULTS.s(text)
                    ui.picker = Picker(Pick.ScrapeTitle, def.id, S.SCRAPE_TYPE_TITLE.s, emptyList(), emptySet(), text)
                }
                else -> {
                    ui.message = null
                    ui.picker = Picker(Pick.ScrapeResult, def.id, S.SCRAPE_PICK.s(game.title), games.map { PickItem(it.id, it.name, it.detail) }, emptySet()).apply { inList = true }
                }
            }
        }
    }

    /** Baja los recursos del juego elegido en la lista y recuerda la elección. */
    private fun scrapePicked(id: String) {
        val (def, game) = scrapeTarget ?: return
        scrapeTarget = null
        scraping = true
        ui.message = S.SCRAPE_ONE.s(game.title)
        lifecycleScope.launch {
            val result = runCatching { scrapeWorker.one(def, game, id) }
            scraping = false
            val found = result.getOrNull()
            ui.message = when {
                result.isFailure -> S.SCRAPE_OFFLINE.s
                found == null -> S.SCRAPE_ONE_NONE.s(game.title)
                found.first > 0 -> S.SCRAPE_ONE_DONE.s(game.title, found.first)
                else -> S.SCRAPE_ONE_NONE.s(game.title)
            }
            if (found?.second == true) reloadLibrary()
        }
    }

    /** «Buscar ahora»: solo [system] o, con [all], todos empezando por él, con cualquier red y sin esperar a los fallos recientes. */
    private fun scrapeNow(all: Boolean, system: GameSystem? = ui.current) {
        if (scraping || ui.library.isEmpty()) return
        if (screenScraperAccount(applicationContext) == null) ui.message = S.SCRAPE_NO_ACCOUNT.s
        nextScrape?.cancel()
        nextScrape = lifecycleScope.launch { startScrape(orderOf(all, system), manual = true) }
    }

    private fun askAccess() {
        if (!allFilesAccess) {
            askStorage.launch(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE))
            return
        }
        val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName"))
        runCatching { startActivity(intent) }
            .onFailure { startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean = key(event) ?: super.dispatchKeyEvent(event)

    /** OK del mando de la tele pulsado y aún sin soltar; [okHeld] si ya hizo de Y por mantenerlo. */
    private var okDown = false
    private var okHeld = false

    /** Tecla que ha saltado la intro, aún pulsada: ni sus repeticiones ni soltarla hacen nada. 0, ninguna. */
    private var introKey = 0
    private var introTouch = false

    /** Un toque en cualquiera de las dos ventanas; true si se lo queda la intro, que con él se salta. */
    fun touch(event: android.view.MotionEvent): Boolean {
        pace.press(event.eventTime)
        if (event.actionMasked == android.view.MotionEvent.ACTION_DOWN) {
            introTouch = ui.intro
            ui.intro = false
        }
        return introTouch
    }

    override fun dispatchTouchEvent(event: android.view.MotionEvent): Boolean = touch(event) || super.dispatchTouchEvent(event)

    /** Es una tele: la leyenda puede hablar del mando a distancia. */
    private val tv by lazy { isTelevision(this) }

    /**
     * Botón pulsado en cualquiera de las dos ventanas. Devuelve null si le toca a Android. El mando de la tele
     * no tiene START ni Y: MENÚ (o la de ajustes, info o guía que traiga) hace de START y OK mantenido de Y, por
     * eso OK se atiende al soltarlo. En un panel, donde Y solo lo cerraría, mantenido vale como un OK normal.
     */
    fun key(event: KeyEvent): Boolean? {
        val pad = event.isFromSource(InputDevice.SOURCE_GAMEPAD) || event.isFromSource(InputDevice.SOURCE_JOYSTICK)
        // La leyenda sigue a lo último pulsado: el mando de juego o el de la tele. Volumen y demás no cuentan.
        if (tv && event.action == KeyEvent.ACTION_DOWN && (event.keyCode in HANDLED || remoteSettingsKey(event.keyCode, pad, tv))) Press.remote = !pad
        if (event.action == KeyEvent.ACTION_DOWN) pace.press(event.eventTime)
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) introKey = 0
        // Volumen, encendido y demás teclas del aparato no saltan la intro.
        if (ui.intro && event.action == KeyEvent.ACTION_DOWN && (!event.isSystem || event.keyCode == KeyEvent.KEYCODE_BACK || event.keyCode == KeyEvent.KEYCODE_MENU)) {
            ui.intro = false
            introKey = event.keyCode
            return true
        }
        if (introKey == event.keyCode) {
            if (event.action == KeyEvent.ACTION_UP) introKey = 0
            return true
        }
        if (pad) return handleKey(event)
        if (remoteSettingsKey(event.keyCode, pad, tv)) return handleKey(remap(event, KeyEvent.KEYCODE_BUTTON_START))
        when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER -> when (event.action) {
                KeyEvent.ACTION_DOWN -> {
                    if (event.repeatCount == 0) {
                        okDown = true
                        okHeld = false
                    } else if (okDown && !okHeld && !(Press.remote && ui.panelOpen) && okLongPress(event.eventTime - event.downTime, event.isLongPress)) {
                        okHeld = true
                        handleKey(remap(event, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.ACTION_DOWN, 0))
                        handleKey(remap(event, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.ACTION_UP, 0))
                    }
                    return true
                }
                KeyEvent.ACTION_UP -> {
                    val short = okDown && !okHeld
                    okDown = false
                    okHeld = false
                    if (!short) return true
                    handleKey(remap(event, event.keyCode, KeyEvent.ACTION_DOWN, 0))
                    return handleKey(event)
                }
            }
        }
        return handleKey(event)
    }

    /** La misma pulsación con otra tecla, acción o repetición. */
    private fun remap(event: KeyEvent, code: Int, action: Int = event.action, repeat: Int = event.repeatCount) =
        KeyEvent(event.downTime, event.eventTime, action, code, repeat, event.metaState, event.deviceId, event.scanCode, event.flags, event.source)

    private fun handleKey(event: KeyEvent): Boolean? {
        val code = event.keyCode
        if (code !in HANDLED) return null
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            Dual.wake++
            // La tecla de la leyenda que coincide destella (Hints).
            pressCap(code)?.let { Press.cap = it; Press.count++ }
            // Con las pantallas en negro por la descarga, el primer botón solo las despierta.
            if (Dual.dozing) { Dual.dozing = false; Dual.black = false; ignoreKeysUntil = android.os.SystemClock.uptimeMillis() + 400 }
        }
        if (android.os.SystemClock.uptimeMillis() < ignoreKeysUntil) return true
        if (event.action == KeyEvent.ACTION_DOWN && onKey(code, event.repeatCount)) return true
        // Con dos pantallas, A abre el juego al soltarla: mantenida lo manda a la otra pantalla.
        if (event.action == KeyEvent.ACTION_UP && code in CONFIRM && armed) {
            armed = false
            if (ui.screen == Screen.Games && !ui.settingsOpen && !ui.launching) ui.current?.let { system -> chosen(system)?.let { play(system, it, other = false) } }
            return true
        }
        if (event.action == KeyEvent.ACTION_UP && code == KeyEvent.KEYCODE_BUTTON_X && mediaArmed) {
            mediaArmed = false
            if (ui.screen == Screen.Games && !ui.settingsOpen && !ui.launching) ui.current?.let { system -> chosen(system)?.let { openDetails(system, it) } }
            return true
        }
        if (event.action == KeyEvent.ACTION_UP && code == KeyEvent.KEYCODE_BUTTON_SELECT) Press.more = false
        if (event.action == KeyEvent.ACTION_UP && code == KeyEvent.KEYCODE_BUTTON_SELECT && selectArmed) {
            selectArmed = false
            if (!ui.settingsOpen && !ui.launching && ui.picker == null) when (ui.screen) {
                Screen.Systems -> openRecent()
                Screen.Music -> ui.screen = Screen.Systems
                Screen.Games -> ui.current?.let { system -> chosen(system)?.let { toggleFavorite(system, it) } }
                else -> Unit
            }
            return true
        }
        if (event.action == KeyEvent.ACTION_UP && code == KeyEvent.KEYCODE_BUTTON_Y && viewArmed) {
            viewArmed = false
            if (ui.screen == Screen.Games && !ui.settingsOpen && !ui.launching) nextView()
            return true
        }
        // El botón atrás en la pantalla principal sigue el comportamiento normal de Android.
        return if (code == KeyEvent.KEYCODE_BACK) null else true
    }

    /** Elige qué hace la segunda pantalla y lo aplica al momento. */
    private fun setDual(mode: Int) {
        Dual.mode = mode
        Dual.refused = false
        prefs.edit().putInt("dual", mode).apply()
        Dual.sync(this)
        // Cada modo tiene sus opciones: con R3 la elegida puede dejar de existir.
        settle()
    }

    /** Devuelve true si la tecla se ha gestionado. */
    private fun onKey(code: Int, repeat: Int): Boolean {
        if (ui.intro) return true
        // R3 intercambia lista y escaparate entre las dos pantallas.
        if (code == KeyEvent.KEYCODE_BUTTON_THUMBR) {
            if (repeat == 0 && Dual.second != null) setDual(if (Dual.mode == 2) 1 else 2)
            return true
        }
        if (!scraping) ui.message = null
        if (!ui.hasAccess) {
            if (code in CONFIRM && repeat == 0) askAccess()
            return code != KeyEvent.KEYCODE_BACK
        }
        val system = ui.current
        if (ui.launching || opening) return true
        if (ui.viewer != null) {
            if (repeat == 0 && (code in CONFIRM || code == KeyEvent.KEYCODE_BUTTON_B || code == KeyEvent.KEYCODE_BUTTON_X || code == KeyEvent.KEYCODE_BACK)) ui.viewer = null
            return true
        }
        ui.web?.let { web ->
            onWebKey(web, code, repeat)
            return true
        }
        ui.licenses?.let { list ->
            onLicensesKey(list, code, repeat)
            return true
        }
        if (ui.askKeys != 0) {
            if (repeat == 0 && code in CONFIRM) answerGameKeys(true)
            if (repeat == 0 && (code == KeyEvent.KEYCODE_BUTTON_B || code == KeyEvent.KEYCODE_BACK)) answerGameKeys(false)
            return true
        }
        if (ui.askUpdate) {
            if (ui.updating || repeat != 0) return true
            if (code in CONFIRM) ui.update?.let { installUpdate(it) }
            if (code == KeyEvent.KEYCODE_BUTTON_B || code == KeyEvent.KEYCODE_BACK) { ui.askUpdate = false; declined = ui.update?.version }
            return true
        }
        ui.picker?.let { picker ->
            onPickerKey(picker, code, repeat)
            return true
        }
        if (ui.settingsOpen && ui.paintOpen) {
            onPaintKey(code, repeat)
            return true
        }
        // La ficha solo se ve en la lista de juegos: si la pantalla cambió debajo (p. ej. al recargar), se cierra.
        if (ui.screen != Screen.Games) { ui.details = null; ui.more = null; ui.filterRow = null }
        if (ui.details != null) {
            if (ui.more != null) onMoreKey(code, repeat) else onDetailsKey(code, repeat)
            return true
        }
        // Sin ningún sistema (biblioteca vacía) quedan volver a buscar (X) y los ajustes generales (START).
        if (system == null) {
            if (ui.settingsOpen) onSettingsKey(code, repeat)
            else if (code == KeyEvent.KEYCODE_BACK) return false
            else if (repeat == 0 && code == KeyEvent.KEYCODE_BUTTON_X && !ui.loading) rescan()
            // OK también: con el mando de la tele, que no tiene X ni quizá MENÚ, es la única forma de llegar a ellos.
            // Solo el OK del mando o del teclado: la A del mando de juego sigue sin hacer nada aquí.
            else if (repeat == 0 && (code == KeyEvent.KEYCODE_BUTTON_START || code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER)) openSettings()
            return true
        }
        if (ui.filterRow != null) {
            onFilterKey(system, code, repeat)
            return true
        }
        if (ui.shelfOpen) {
            onShelfKey(system, code, repeat)
            return true
        }
        if (ui.cartOpen) {
            when (code) {
                KeyEvent.KEYCODE_DPAD_UP -> { ui.cartRow = CART_ROWS[(CART_ROWS.indexOf(ui.cartRow) - 1).coerceAtLeast(0)]; ui.settingsArmed = -1 }
                KeyEvent.KEYCODE_DPAD_DOWN -> { ui.cartRow = CART_ROWS[(CART_ROWS.indexOf(ui.cartRow) + 1).coerceAtMost(CART_ROWS.lastIndex)]; ui.settingsArmed = -1 }
                KeyEvent.KEYCODE_DPAD_LEFT -> if (ui.cartRow in CART_VALUES) changeCart(-1)
                KeyEvent.KEYCODE_DPAD_RIGHT -> if (ui.cartRow in CART_VALUES) changeCart(1)
                in CONFIRM -> if (repeat == 0) when (ui.cartRow) {
                    // «Imagen propia» abre el selector de archivos de Android.
                    22 -> ui.cartGame()?.let { labelFor = it; runCatching { pickLabel.launch(arrayOf("image/*")) } }
                    20 -> if (confirmed(20)) changeCart(1)
                    else -> changeCart(1)
                }
                // Y solo cierra con una pulsación nueva: la que lo abrió sigue mantenida.
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BACK -> if (repeat == 0) ui.cartOpen = false
            }
            return true
        }
        if (ui.settingsOpen) {
            onSettingsKey(code, repeat)
            return true
        }
        if (ui.screen == Screen.Music) {
            onMusicKey(code, repeat)
            return true
        }
        if (ui.screen == Screen.Recent) {
            onRecentKey(code, repeat)
            return true
        }
        val vertical = ui.view == ViewMode.Column && ui.screen == Screen.Games
        val prev = if (vertical) KeyEvent.KEYCODE_DPAD_UP else KeyEvent.KEYCODE_DPAD_LEFT
        val next = if (vertical) KeyEvent.KEYCODE_DPAD_DOWN else KeyEvent.KEYCODE_DPAD_RIGHT
        val aside = if (vertical) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_DOWN

        when (ui.screen) {
            Screen.Music, Screen.Recent -> Unit
            Screen.Systems -> if (ui.systemsLayout == SystemsLayout.Grid && moveInGrid(code)) Unit else when (code) {
                prev -> moveSystem(-1)
                next -> moveSystem(1)
                KeyEvent.KEYCODE_BUTTON_L1 -> moveSystem(-3)
                KeyEvent.KEYCODE_BUTTON_R1 -> moveSystem(3)
                in CONFIRM -> if (repeat == 0) {
                    if (system.def.id == MUSIC) { openMusic(); return true }
                    if (system.games.isEmpty()) { ui.message = S.SHELF_EMPTY.s; return true }
                    prefs.edit().putString("system", system.def.id).apply()
                    ui.screen = Screen.Games
                }
                KeyEvent.KEYCODE_BUTTON_X -> if (repeat == 0) rescan()
                // SELECT al soltarla abre los recientes; mantenida, la búsqueda de juegos.
                KeyEvent.KEYCODE_BUTTON_SELECT -> holdSelect(repeat)
                KeyEvent.KEYCODE_BUTTON_START -> if (repeat == 0) openSettings()
                // La música no tiene opciones propias: Y abre los ajustes, como START.
                KeyEvent.KEYCODE_BUTTON_Y -> if (repeat == 0) { if (system.def.id == MUSIC) openSettings() else if (system.def.own) openShelf(system) else openSettings(Section.System, rail = false) }
                KeyEvent.KEYCODE_BACK -> return false
            }

            Screen.Games -> when (code) {
                prev -> moveGame(system, -1)
                next -> moveGame(system, 1)
                KeyEvent.KEYCODE_BUTTON_L1 -> jumpGame(system, -1)
                KeyEvent.KEYCODE_BUTTON_R1 -> jumpGame(system, 1)
                // Los gatillos pasan de imagen: carátula, caja 3D, mixta, captura… y dicen cuál queda.
                KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_BUTTON_R2 -> if (repeat == 0) {
                    turnImage(if (code == KeyEvent.KEYCODE_BUTTON_L2) -1 else 1)
                    ui.message = ui.covers.label.s
                }
                // Con el mando de la tele, que no tiene X, la flecha que la lista no usa abre la ficha.
                aside -> if (repeat == 0 && Press.remote) chosen(system)?.let { if (it.app != null) openAppMore(it) else openDetails(system, it) }
                in CONFIRM -> when {
                    !Dual.available -> if (repeat == 0) chosen(system)?.let { play(system, it, other = false) }
                    repeat == 0 -> armed = true
                    armed -> {
                        armed = false
                        chosen(system)?.let { play(system, it, other = true) }
                    }
                }
                // X al soltarla abre la ficha; mantenida busca el juego en ScreenScraper o, en una app, que no tiene ficha, abre «Más».
                KeyEvent.KEYCODE_BUTTON_X -> when {
                    repeat == 0 -> mediaArmed = true
                    mediaArmed -> {
                        mediaArmed = false
                        chosen(system)?.let { if (it.app != null) openAppMore(it) else scrapeGame(system, it) }
                    }
                }
                // Y cambia la vista al soltarla: mantenida abre el cuadro del cartucho o, si el juego no lo admite (un disco,
                // una foto real), lo del cartucho o disco en los ajustes. En un sistema de apps, elige la imagen propia de la app.
                KeyEvent.KEYCODE_BUTTON_Y -> when {
                    repeat == 0 -> viewArmed = true
                    viewArmed -> {
                        viewArmed = false
                        val app = appOf(system)
                        when {
                            app != null -> { imageFor = app; runCatching { pickAppImage.launch(arrayOf("image/*")) } }
                            ui.cartGame() != null -> openCart()
                            // Sin ningún soporte a la vista esa opción no está: se queda en la imagen de los juegos, que lo dice.
                            else -> openSettings(Section.Games, 25, rail = false)
                        }
                    }
                }
                // SELECT al soltarla marca el favorito; mantenida, la búsqueda de juegos.
                KeyEvent.KEYCODE_BUTTON_SELECT -> holdSelect(repeat)
                // Los ajustes, ya en lo que decide cómo se ve esta lista.
                KeyEvent.KEYCODE_BUTTON_START -> if (repeat == 0) openSettings(Section.Games, IMAGE_ROW, rail = false)
                // Con un filtro puesto, Atrás lo quita primero; mantenida no sigue hasta los sistemas.
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> when {
                    ui.filterOf(system) != null -> if (repeat == 0) setFilter(system, GameFilter())
                    repeat == 0 -> ui.screen = Screen.Systems
                }
            }
        }
        return true
    }

    /** El juego elegido en la lista; null si no hay ninguno (un filtro que no deja pasar nada). */
    private fun chosen(system: GameSystem): Game? = ui.games(system).getOrNull(ui.indexOf(system))

    /** Apunta el juego abierto, para el menú que se abre encima con SELECT + START. */
    private fun track(def: SystemDef, game: Game) {
        Session.system = def
        Session.game = game
        Session.pkg = packageOf(applicationContext, def.active)
        Session.inGame = true
        Session.startedAt = System.currentTimeMillis()
        Session.turbo = false
        Dual.playing = Dual.gameDisplay
        playClock.start("${def.id}/${game.file.name}")
    }

    /**
     * RetroArch sigue abierto detrás con otro juego y así no acepta uno nuevo (se queda en negro):
     * se le pone delante, se le cierra y, al volver aquí, [closeGame] abre el juego pedido.
     */
    private fun replaceRetroArch(def: SystemDef, game: Game) {
        Session.suspended = false
        val (oldDef, oldGame) = Session.system to Session.game
        track(def, game)
        Session.closing = Session.pkg
        Session.relaunch = true
        Session.foreground = null
        showRetroArch(this)
        lifecycleScope.launch {
            // Se le cierra en cuanto está delante; si el servicio no avisa, tras lo que suele tardar.
            withTimeoutOrNull(REPLACE_MS) { while (Session.foreground != Session.pkg) delay(16); delay(120) }
            closeRetroArch(applicationContext, oldDef, oldGame)
            if (!Session.launcherVisible) runCatching { startActivity(Dual.home(applicationContext)) }
        }
        // Por si no estaba abierto y lo que se ha traído es un RetroArch vacío: K'Os vuelve delante y sigue.
        window.decorView.postDelayed({
            if (Session.closing != null && !Session.launcherVisible) runCatching { startActivity(Dual.home(applicationContext)) }
        }, REPLACE_MS + 5000)
    }

    private fun markPlayed(def: SystemDef, game: Game) {
        ui.played = ui.played + ("${(game.home ?: def).id}/${game.file.name}" to System.currentTimeMillis())
        prefs.edit().putStringSet("played", ui.played.map { "${it.value}|${it.key}" }.toSet()).apply()
    }

    /** La carátula crece un instante antes de abrir el emulador. */
    private fun play(shown: GameSystem, game: Game, other: Boolean = Dual.other) {
        // En una colección el juego se abre con su sistema de verdad, y una app se abre sola.
        val system = ui.home(shown, game)
        if (opening) return
        Dual.other = other
        game.app?.let { pkg ->
            ui.launching = true
            lifecycleScope.launch {
                delay(motion(IRIS_MILLIS + 30))
                clearTheWay(pkg)
                when (val result = openApp(this@MainActivity, pkg, system.def)) {
                    LaunchResult.Started -> {
                        markPlayed(system.def, game)
                        delay(1500)
                        if (ui.sort == Sort.Recent || ui.filterOf(shown)?.unplayed == true) reorder(shown) {}
                        if (Dual.gameDisplay != null) ui.launching = false
                        return@launch
                    }
                    is LaunchResult.Failed -> ui.message = result.message
                    is LaunchResult.NeedsFolder -> Unit
                }
                resumeWork()
                ui.launching = false
            }
            return
        }
        // Si RetroArch se cerró él solo ya no está detrás: traerlo delante lo abriría vacío.
        if (Session.suspended && closedItself()) {
            Session.suspended = false
            Session.pkg?.let { Session.left -= it }
        }
        val behind = Session.suspended && system.def.active is Launch.RetroArch
        // Desde Android 14 no se puede cerrar otra app tapada, y en algunas consolas (AYN Thor) tampoco con
        // Android 13: hay que traer a RetroArch delante para cerrarlo.
        if (behind) {
            opening = true
            lifecycleScope.launch {
                val veiled = try { raiseCurtain(system.def, game) } finally {
                    ui.launching = true
                    opening = false
                }
                // Con el telón ya cerrado del todo, para que no asome el juego anterior al traerlo delante.
                if (veiled) delay(motion(IRIS_MILLIS - 20))
                replaceRetroArch(system.def, game)
            }
            return
        }
        opening = true
        lifecycleScope.launch {
            val look = async(Dispatchers.IO) { applyLook(system, game) }
            // Puede venir echado de cerrar el juego anterior (ver [replaceRetroArch]).
            val veiled = try { Curtain.up || raiseCurtain(system.def, game) } finally {
                ui.launching = true
                opening = false
            }
            // El cartucho entra o el disco coge velocidad antes de que el emulador tape la pantalla.
            // Con el telón va por encima, y el emulador se abre ya.
            delay(if (veiled) motion(CURTAIN_MS) else if (ui.screen != Screen.Recent && ui.covers == Covers.Media || ui.screen != Screen.Recent && Dual.second != null && Dual.stageMedia) launchMillis(system.def, game) else motion(IRIS_MILLIS + 30))
            val notice = look.await()
            clearTheWay(packageOf(applicationContext, system.def.active))
            Session.resume = false
            Session.boxes.clear()
            when (val result = launchGame(this@MainActivity, system.def, game)) {
                LaunchResult.Started -> {
                    if (veiled) Curtain.started(packageOf(applicationContext, system.def.active), (system.def.active as? Launch.App)?.loads ?: 0L)
                    (system.def.active as? Launch.App)?.takeIf { it.alone }?.let { switchInside(it.pkg) }
                    ui.message = notice
                    launchedCore = (system.def.active as? Launch.RetroArch)?.let { CORE_NAMES[it.core] ?: it.core }
                    launchedAt = android.os.SystemClock.elapsedRealtime()
                    track(system.def, game)
                    markPlayed(system.def, game)
                    // Se reordena con la app ya tapada por el emulador; si no llega a taparla, onResume lo deshace.
                    // Con el filtro «Sin jugar» el juego dejaría la lista y el escaparate enseñaría otro: se hace al volver ([returned]).
                    delay(1500)
                    if (ui.sort == Sort.Recent && ui.filterOf(shown)?.unplayed != true) reorder(shown) {}
                    // Con dos pantallas la lista puede seguir a la vista: la carátula vuelve a su tamaño.
                    if (Dual.gameDisplay != null) ui.launching = false
                    return@launch
                }
                is LaunchResult.Failed -> ui.message = result.message
                is LaunchResult.NeedsFolder -> {
                    pending = system.def to game
                    ui.message = S.PICK_FOLDER.s
                    pickFolder.launch(result.hint)
                }
            }
            Curtain.drop()
            resumeWork()
            ui.launching = false
        }
    }

    /**
     * WatermelonDS con otro juego abierto pregunta si lo cambia y, aceptado, carga el nuevo pero lo deja en
     * pausa hasta que se sale y se vuelve: se le contesta y se le despierta, tapado por el telón.
     */
    private fun switchInside(pkg: String) {
        val again = !Session.opened.add(pkg)
        val service = Session.service ?: return
        // Se contesta con un toque, que el servicio solo sabe dar en la pantalla principal.
        if ((Dual.gameDisplay ?: android.view.Display.DEFAULT_DISPLAY) != android.view.Display.DEFAULT_DISPLAY) return
        lifecycleScope.launch {
            // Recién abierto, la pregunta saldría enseguida; un cuadro más tarde es un error al cargar, y ese hay que verlo.
            // Con dos pantallas, una de las ventanas es la que pone en la otra.
            val own = Dual.displays(this@MainActivity).size - 1
            withTimeoutOrNull(if (again) ASK_MS * 3 else ASK_MS) { while (Session.boxes.size <= own) delay(16) } ?: return@launch
            Curtain.hold(ANSWER_MS * 3 + SWITCH_MS + NUDGE_MS + 600)
            // El cuadro tarda un poco en atender: de más, los toques caen en la pantalla de arriba de la DS, que no es táctil.
            repeat(3) {
                delay(ANSWER_MS)
                service.accept()
            }
            delay(SWITCH_MS)
            runCatching {
                service.startActivity(Intent(service, NudgeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION), Dual.sameScreen())
            }
        }
    }

    /** Se está echando el telón: aún no se ve nada, pero otra pulsación no debe abrir otro juego. */
    private var opening = false

    /**
     * Echa el telón: con una pantalla, el cartucho entra en él; con escaparate, entra en el de esa pantalla
     * mientras la lista se cierra en círculo en el de la suya. Sin transiciones, no se echa.
     */
    private suspend fun raiseCurtain(def: SystemDef, game: Game): Boolean {
        if (Fx.motion == Amount.Off) return false
        val second = Dual.second
        if (ui.screen == Screen.Recent) {
            // La foto crece hasta donde estará el juego; en la otra pantalla, o sin foto, se cierra en círculo.
            val list = if (Dual.listOnSecond) second?.displayId ?: displayId else displayId
            val snap = ui.snaps[game.file.path]?.takeIf { (Dual.target(this, def)?.displayId ?: displayId) == list }
            val area = fraction(applicationContext, def, frameOf(def))
            return lift(listOfNotNull(displayId, second?.displayId).map { screen ->
                Curtain.Sheet(screen) { done ->
                    if (snap != null && screen == list) SnapZoom(snap, area, done) else {
                        Iris(true)
                        androidx.compose.runtime.LaunchedEffect(Unit) { delay(motion(IRIS_MILLIS)); done() }
                    }
                }
            })
        }
        if (game.media == null && !hasMedia(def)) return lift(irisSheets())
        val color = androidx.compose.ui.graphics.Color(def.color)
        val sheets = if (second == null) {
            val spot = Curtain.spot ?: return lift(irisSheets())
            if (ui.covers != Covers.Media || (Dual.target(this, def)?.displayId ?: displayId) != displayId) return lift(irisSheets())
            val tilted = ui.view != ViewMode.Cube
            listOf(Curtain.Sheet(displayId) { done -> Insert(def, game, color, spot, launch = true, tilted = tilted, seated = done) })
        } else {
            val spot = Curtain.stage ?: return lift(irisSheets())
            if (!Dual.stageMedia) return lift(irisSheets())
            val (list, stage) = if (Dual.listOnSecond) second.displayId to displayId else displayId to second.displayId
            listOf(
                Curtain.Sheet(stage) { done -> Insert(def, game, color, spot, launch = true, tilted = true, seated = done) },
                Curtain.Sheet(list) { done ->
                    Iris(true)
                    androidx.compose.runtime.LaunchedEffect(Unit) { done() }
                },
            )
        }
        return lift(sheets)
    }

    /**
     * Sin cartucho que entre, el telón se cierra en círculo en cada pantalla y así aguanta hasta que el juego
     * está delante: tapa los parpadeos del emulador al arrancar.
     */
    private fun irisSheets(): List<Curtain.Sheet> = listOfNotNull(displayId, Dual.second?.displayId).map { screen ->
        Curtain.Sheet(screen, tiles = true) { done ->
            Iris(true)
            androidx.compose.runtime.LaunchedEffect(Unit) { delay(IRIS_HOLD_MS); done() }
        }
    }

    private suspend fun lift(sheets: List<Curtain.Sheet>): Boolean {
        Session.foreground = null
        return Curtain.raise(Session.service, sheets)
    }

    private fun filterOf(def: SystemDef): Filter {
        val saved = savedFilter(applicationContext, prefs, def)
        return if (saved in filtersFor(def)) saved else Filter.None
    }

    private fun frameOf(def: SystemDef): Frame {
        val saved = Frame.entries.getOrElse(prefs.getInt("frame_${def.id}", 0)) { Frame.Original }
        return if (saved in framesFor(def)) saved else Frame.Original
    }

    /** La configuración va por carpeta de juegos, así que se escribe para la del juego que se abre. */
    private fun applyLook(system: GameSystem, game: Game): String? {
        val folder = game.file.parentFile?.name ?: return null
        applyLanguage(applicationContext, system.def, game.file)
        Session.filter = filterOf(system.def)
        Session.frame = frameOf(system.def)
        val resume = Session.resume || ui.keepGame && !Session.fresh && !staleState(system.def, game)
        Session.fresh = false
        return applyLook(
            applicationContext, system.def, Session.filter, Session.frame, folder, ui.oled,
            nativeExit = !gameKeysEnabled(this), resume = resume, keep = ui.keepGame, quick = ui.quickKeys, performance = performanceMode(applicationContext, prefs),
        )
    }

    private fun <T> step(options: List<T>, current: T, delta: Int): T =
        options[(options.indexOf(current) + delta + options.size) % options.size]

    /** Abre los ajustes de [system] (el que se tiene delante) en [section] y [row], donde se dejaron si no se dicen; con [rail], en la columna de secciones. */
    private fun openSettings(section: Section = ui.settingsSection, row: Int = ui.settingsRow, rail: Boolean = true, system: String? = ui.ahead) {
        ui.settingsSystem = system ?: ui.tuned?.def?.id
        ui.settingsPick = -1
        ui.scrapeAccount = screenScraperAccount(applicationContext) != null
        ui.settingsSection = section.takeIf { it in Section.shown(ui) } ?: Section.shown(ui).first()
        ui.settingsRow = row
        ui.settingsOpen = true
        ui.settingsRail = rail
        tuneSystem()
    }

    /** El filtro y el encuadre de ahora: el menú en el juego y el cambio de emulador también los cambian. */
    private fun readLook(def: SystemDef) {
        ui.filters[def.id] = filterOf(def)
        ui.frames[def.id] = frameOf(def)
    }

    /** Lleva el foco a la opción [row]. Un OK a medias (un núcleo, ocultar o quitar) se olvida al cambiar de fila. */
    private fun toRow(row: Int) {
        CoreStore.disarm()
        ui.settingsArmed = -1
        ui.settingsRow = row
    }

    /** Deja elegida una opción que exista y, donde se elige la etiqueta, busca las imágenes que puede llevar en el sistema que se ajusta. */
    private fun tuneSystem() {
        val def = ui.tuned?.def
        if (def != null) readLook(def)
        val rows = sectionGroups(ui.settingsSection, ui).flatMap { it.lines }.flatten()
        toRow(if (ui.settingsRow in rows) ui.settingsRow else rows.first())
        if (def == null || ui.settingsSection != Section.System && ui.settingsSection != Section.Games) return
        // La elegida está siempre, aunque su carpeta ya no exista o aún no se haya leído el disco.
        fun choices(folders: List<String>) = (listOf(null, COVERS_CHOICE) + folders + Labels.chosen[def.id]).distinct()
        ui.labelChoices = choices(emptyList())
        lifecycleScope.launch {
            val folders = withContext(Dispatchers.IO) { labelFolders(applicationContext, def) }
            // Mientras se leía se ha podido pasar a otro sistema: esa lectura ya trae lo suyo.
            if (ui.tuned?.def?.id == def.id) ui.labelChoices = choices(folders)
        }
    }

    /** Con los ajustes abiertos, deja elegido algo que exista ([settleSettings]). True si lo de antes ya no estaba. */
    private fun settle(): Boolean = (ui.settingsOpen && settleSettings(ui)).also { if (it) tuneSystem() }

    private fun openPaint() {
        ui.paintRow = 0
        ui.paintPoint = 0
        ui.paintOpen = true
    }

    /** Los colores se aplican al moverlos, pero se guardan al salir: mantener una flecha no escribe en cada paso. */
    private fun savePaint() = prefs.edit().putString("backdrop_custom", customPaint.save()).apply()

    private fun onPaintKey(code: Int, repeat: Int) {
        val rows = paintRows(customPaint)
        val at = rows.indexOf(ui.paintRow).coerceAtLeast(0)
        fun turnPoint(delta: Int) { ui.paintPoint = step(customPaint.mode.points, ui.paintPoint, delta) }
        fun change(delta: Int) {
            val paint = customPaint
            val tone = paint.tones[ui.paintPoint]
            when (ui.paintRow) {
                0 -> if (repeat == 0) {
                    customPaint = paint.copy(mode = step(PaintMode.entries, paint.mode, delta))
                    ui.paintPoint = 0
                }
                1 -> if (repeat == 0) turnPoint(delta)
                2 -> customPaint = paint.with(ui.paintPoint, tone.copy(hue = (tone.hue + delta * 5).mod(360)))
                3 -> customPaint = paint.with(ui.paintPoint, tone.copy(strength = (tone.strength + delta * 5).coerceIn(0, 100)))
                4 -> customPaint = paint.with(ui.paintPoint, tone.copy(light = (tone.light + delta * 5).coerceIn(0, 100)))
            }
        }
        when (code) {
            KeyEvent.KEYCODE_DPAD_UP -> ui.paintRow = rows[(at - 1).coerceAtLeast(0)]
            KeyEvent.KEYCODE_DPAD_DOWN -> ui.paintRow = rows[(at + 1).coerceAtMost(rows.lastIndex)]
            KeyEvent.KEYCODE_DPAD_LEFT -> change(-1)
            KeyEvent.KEYCODE_DPAD_RIGHT -> change(1)
            KeyEvent.KEYCODE_BUTTON_L1 -> if (repeat == 0) turnPoint(-1)
            KeyEvent.KEYCODE_BUTTON_R1 -> if (repeat == 0) turnPoint(1)
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BUTTON_START, in CONFIRM -> if (repeat == 0) {
                savePaint()
                ui.paintOpen = false
            }
        }
    }

    /**
     * Panel de ajustes: arriba y abajo van de línea en línea y dan la vuelta; los lados cambian el valor, sin hacer nunca
     * nada más, o pasan de casilla en casilla. A cambia el valor, despliega todos si son muchos o hace lo que diga la fila.
     */
    private fun onSettingsKey(code: Int, repeat: Int) {
        // La tecla iba para algo que ya no está: no debe caer en otra cosa.
        if (settle()) return
        val system = ui.tuned
        if (ui.settingsPick >= 0) {
            val setting = settingOf(this, ui, system, ui.settingsRow)
            val count = setting.options.size
            when (code) {
                KeyEvent.KEYCODE_DPAD_UP -> ui.settingsPick = (ui.settingsPick - 1 + count) % count
                KeyEvent.KEYCODE_DPAD_DOWN -> ui.settingsPick = (ui.settingsPick + 1) % count
                in CONFIRM -> if (repeat == 0) {
                    val delta = ui.settingsPick - setting.at
                    ui.settingsPick = -1
                    if (delta != 0) changeSetting(system, delta, listed = true)
                }
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> if (repeat == 0) ui.settingsPick = -1
            }
            return
        }
        if (ui.settingsRail) {
            val sections = Section.shown(ui)
            val here = sections.indexOf(ui.settingsSection)
            when (code) {
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_BUTTON_L1 -> if (repeat == 0 || here > 0) turnSection(-1)
                KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_BUTTON_R1 -> if (repeat == 0 || here < sections.lastIndex) turnSection(1)
                KeyEvent.KEYCODE_DPAD_RIGHT, in CONFIRM -> if (repeat == 0) ui.settingsRail = false
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BACK -> if (repeat == 0) ui.settingsOpen = false
            }
            return
        }
        val lines = sectionGroups(ui.settingsSection, ui).flatMap { it.lines }
        val at = lines.indexOfFirst { ui.settingsRow in it }.coerceAtLeast(0)
        val column = lines[at].indexOf(ui.settingsRow)
        fun toLine(step: Int) = toRow(lines[(at + step + lines.size) % lines.size].let { it[column.coerceIn(0, it.lastIndex)] })
        fun side(step: Int) {
            if (lines[at].size > 1) toRow(lines[at][(column + step).coerceIn(0, lines[at].lastIndex)])
            else if (repeat == 0 && settingOf(this, ui, system, ui.settingsRow).turns) changeSetting(system, step)
        }
        when (code) {
            // Mantenida se para en el extremo; dar la vuelta pide una pulsación nueva.
            KeyEvent.KEYCODE_DPAD_UP -> if (repeat == 0 || at > 0) toLine(-1)
            KeyEvent.KEYCODE_DPAD_DOWN -> if (repeat == 0 || at < lines.lastIndex) toLine(1)
            KeyEvent.KEYCODE_DPAD_LEFT -> side(-1)
            KeyEvent.KEYCODE_DPAD_RIGHT -> side(1)
            in CONFIRM -> if (repeat == 0) {
                val setting = settingOf(this, ui, system, ui.settingsRow)
                if (setting.list) ui.settingsPick = setting.at.coerceAtLeast(0) else changeSetting(system, 1)
            }
            // En las opciones de un sistema, al de al lado; en el resto, a otra sección.
            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1 -> if (repeat == 0) {
                val step = if (code == KeyEvent.KEYCODE_BUTTON_L1) -1 else 1
                if (ui.settingsSection == Section.System) turnSystem(step) else turnSection(step)
            }
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> if (repeat == 0) { toRow(ui.settingsRow); ui.settingsRail = true }
            KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_Y -> if (repeat == 0) ui.settingsOpen = false
        }
    }

    private fun turnSection(delta: Int) {
        ui.settingsSection = step(Section.shown(ui), ui.settingsSection, delta)
        tuneSystem()
    }

    /** Pasa a ajustar otro sistema, sin mover la lista de detrás. */
    private fun turnSystem(delta: Int) {
        val now = ui.tuned?.def?.id ?: return
        ui.settingsSystem = step(ui.tunable.map { it.def.id }, now, delta)
        tuneSystem()
    }

    /** Abre el cuadro del cartucho del juego elegido. */
    private fun openCart() {
        val (system, game) = ui.cartGame() ?: return
        ui.cartRow = CART_ROWS.first()
        ui.settingsArmed = -1
        ui.cartOpen = true
        // Las imágenes que puede llevar la etiqueta se buscan una vez, al abrir, y fuera del hilo de la interfaz.
        ui.labels = emptyList()
        lifecycleScope.launch {
            val found = withContext(Dispatchers.IO) { labelImages(applicationContext, system.def, game) }
            if (ui.cartGame()?.second == game) ui.labels = found
        }
    }

    /** Guarda lo elegido a mano para el cartucho de un juego; sin nada elegido, lo olvida. */
    private fun setCustom(def: SystemDef, game: Game, custom: Custom) {
        val key = customKey(def, game)
        if (custom == Custom()) {
            Customs.remove(key)
            prefs.edit().remove("shell_$key").apply()
        } else {
            Customs[key] = custom
            prefs.edit().putString("shell_$key", custom.encode()).apply()
        }
    }

    private var updateRetry: kotlinx.coroutines.Job? = null

    /**
     * Busca una versión nueva en GitHub. En silencio, al arrancar y al volver a K'Os si hace más de diez minutos de la última vez:
     * solo avisa si la hay, y sin conexión (la WiFi tarda en volver al encender) lo intenta unas veces más.
     */
    private fun checkUpdate(silent: Boolean, attempt: Int = 0) {
        if (ui.updating) return
        if (silent && checkedAt != 0L && android.os.SystemClock.elapsedRealtime() - checkedAt < RECHECK_MS) return
        if (silent && attempt == 0 && updateRetry?.isActive == true) return
        ui.updating = true
        if (!silent) ui.updateStatus = S.UPDATE_CHECKING.s
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { latestRelease() } }
            ui.updating = false
            if (result.isSuccess) checkedAt = android.os.SystemClock.elapsedRealtime()
            if (silent && result.isFailure) {
                val wait = RETRY_MS.getOrNull(attempt) ?: return@launch
                updateRetry = lifecycleScope.launch { delay(wait); checkUpdate(silent = true, attempt + 1) }
                return@launch
            }
            ui.update = result.getOrNull()?.takeIf { it.build > BuildConfig.VERSION_CODE }
            ui.updateStatus = when {
                ui.update != null -> ""
                result.isFailure -> if (silent) "" else S.UPDATE_OFFLINE.s
                else -> S.UPDATE_NONE.s
            }
            if (silent) offerUpdate()
        }
    }

    /** Ofrece la versión nueva, una vez por arranque. Con algo abierto o un juego en marcha, espera a la próxima vuelta a K'Os. */
    private fun offerUpdate() {
        val new = ui.update ?: return
        if (new.version == declined || ui.askUpdate || ui.updating || ui.askKeys != 0 || !ui.hasAccess) return
        if (ui.launching || opening || Session.inGame || !Session.launcherVisible || ui.settingsOpen || ui.cartOpen || ui.shelfOpen || ui.picker != null || ui.viewer != null) return
        ui.askUpdate = true
        // Sale de pronto: la pulsación que iba para la lista no debe contestar.
        ignoreKeysUntil = android.os.SystemClock.uptimeMillis() + 700
    }

    /** Descarga el APK nuevo y lo pasa al instalador del sistema, que pide confirmación. */
    private fun installUpdate(release: Release) {
        if (ui.updating) return
        ui.updating = true
        lifecycleScope.launch {
            val failed = withContext(Dispatchers.IO) {
                runCatching {
                    val apk = downloadUpdate(applicationContext, release) { ui.updateStatus = S.UPDATE_DOWNLOADING.s(it) }
                    commitUpdate(applicationContext, apk)
                }.isFailure
            }
            ui.updating = false
            ui.updateStatus = ""
            // El permiso lo pide ya Android; si se cancela, no se insiste hasta el próximo arranque.
            if (ui.askUpdate) { ui.askUpdate = false; declined = release.version }
            if (failed) ui.message = S.UPDATE_FAILED.s
        }
    }

    /** Cambia la fila elegida del cuadro del cartucho; se ve al momento en el cartucho. */
    private fun changeCart(delta: Int) {
        val (system, game) = ui.cartGame() ?: return
        val custom = Customs[customKey(system.def, game)] ?: Custom()
        setCustom(
            system.def, game,
            when (ui.cartRow) {
                17 -> custom.copy(color = step(listOf<ShellColor?>(null) + ShellColor.entries, custom.color, delta))
                18 -> custom.copy(finish = step(listOf<Finish?>(null) + Finish.entries, custom.finish, delta))
                19 -> custom.copy(label = step(listOf<java.io.File?>(null) + ui.labels, custom.label, delta))
                22 -> return
                else -> Custom()
            },
        )
    }

    /** Primer A sobre la opción elegida: pide otro. Con el segundo, true: se hace. */
    private fun confirmed(row: Int = ui.settingsRow): Boolean {
        val sure = ui.settingsArmed == row
        ui.settingsArmed = if (sure) -1 else row
        return sure
    }

    /** Cambia la opción elegida de los ajustes o hace lo que diga, sobre [system]. [listed]: su valor se ha elegido en la lista desplegada. */
    private fun changeSetting(system: GameSystem?, delta: Int, listed: Boolean = false) {
        // Sin ningún sistema (biblioteca vacía) las opciones de uno no se tocan: no se pueden elegir.
        val def = system?.def
        when (ui.settingsRow) {
            9 -> ui.update?.let { installUpdate(it) } ?: checkUpdate(silent = false)
            WEB_ROW -> if (delta > 0) openWebPanel()
            LICENSES_ROW -> if (delta > 0) ui.licenses = androidx.compose.foundation.lazy.LazyListState()
            CORE_ROW -> if (def != null && delta > 0) {
                val offered = CoreStore.offer(def)
                if (offered != null) downloadCore(offered) else CoreStore.removable(def)?.let { removeCore(it) }
            }
            27, 28 -> {
                val apps = ui.settingsRow == 28
                ui.picker = Picker(if (apps) Pick.NewApps else Pick.NewGames, null, if (apps) S.PICK_NAME_APPS.s else S.PICK_NAME_GAMES.s, emptyList(), emptySet())
            }
            34 -> if (delta > 0) {
                typeUser(readAccount(applicationContext).user)
            }
            29 -> if (def != null && delta > 0) pickEmulator(def)
            EMU_REMOVE_ROW -> if (def != null && delta > 0 && confirmed()) {
                forgetEmulator(def)
                // Sin app añadida la fila ya no está: el foco se queda en la de añadirla.
                if (addedApp(def) == null) toRow(29)
            }
            SYSTEM_ROW -> turnSystem(delta)
            BOX_ROW -> if (delta > 0) {
                ui.settingsSection = Section.Games
                ui.settingsRow = IMAGE_ROW
                tuneSystem()
            }
            ONLY_GAME_ROW -> if (delta > 0) { ui.settingsOpen = false; openCart() }
            FILTER_LIST_ROW -> if (delta > 0) ui.current?.let { ui.settingsOpen = false; openFilter(it) }
            60 -> if (system != null && delta > 0) ui.games(system).getOrNull(ui.indexOf(system))?.let { game ->
                // Se prueba como se juega: desde su lista, con el emulador elegido ahora.
                ui.settingsOpen = false
                ui.systemIndex = ui.systems.indexOfFirst { it.def.id == system.def.id }.coerceAtLeast(0)
                ui.screen = Screen.Games
                play(system, game)
            }
            10 -> if (ui.gameKeys) {
                ui.message = S.IN_GAME_READY.s
            } else {
                turnOnGameKeys()
            }
            13 -> setDual((Dual.mode + delta + 3) % 3)
            26 -> {
                Dual.stageSize = (Dual.stageSize + delta + 3) % 3
                prefs.edit().putInt("stage_size", Dual.stageSize).apply()
            }
            35 -> {
                ScrapeSettings.auto = !ScrapeSettings.auto
                ScrapeSettings.save(prefs)
                if (!ScrapeSettings.auto) { scrapeWorker.stop(); nextScrape?.cancel() }
            }
            36 -> {
                ScrapeSettings.region = step(ScrapeRegion.entries, ScrapeSettings.region, delta)
                ScrapeSettings.save(prefs)
            }
            in 37 until 37 + MediaKind.entries.size -> {
                val kind = MediaKind.entries[ui.settingsRow - 37]
                ScrapeSettings.kinds = if (kind in ScrapeSettings.kinds) ScrapeSettings.kinds - kind else ScrapeSettings.kinds + kind
                ScrapeSettings.save(prefs)
            }
            46 -> scrapeNow(all = false, system)
            47 -> scrapeNow(all = true)
            33 -> {
                CartSounds.enabled = !CartSounds.enabled
                prefs.edit().putBoolean("cart_sounds", CartSounds.enabled).apply()
            }
            31 -> {
                Dual.stageCovers = step(Covers.choices(Dual.stageCovers), Dual.stageCovers, delta)
                prefs.edit().putInt("stage_covers", Dual.stageCovers.ordinal).apply()
                lifecycleScope.launch { loadPictures(ui.library) }
            }
            32 -> {
                Dual.listSize = (Dual.listSize + delta + 3) % 3
                prefs.edit().putInt("list_size", Dual.listSize).apply()
            }
            48 -> {
                ui.systemsLayout = step(SystemsLayout.entries, ui.systemsLayout, delta)
                prefs.edit().putInt("systems_layout", ui.systemsLayout.ordinal).apply()
            }
            49 -> {
                ui.systemsSize = (ui.systemsSize + delta + 3) % 3
                prefs.edit().putInt("systems_size", ui.systemsSize).apply()
            }
            52 -> {
                Dual.saver = step(SAVER_DELAYS, Dual.saver, delta)
                prefs.edit().putInt("saver_delay", Dual.saver).apply()
            }
            53 -> if (delta > 0) {
                ui.settingsOpen = false
                Dual.black = true
            }
            51 -> {
                Dual.videoSound = !Dual.videoSound
                prefs.edit().putBoolean("video_sound", Dual.videoSound).apply()
            }
            54 -> {
                ui.keepGame = !ui.keepGame
                prefs.edit().putBoolean("keep_game", ui.keepGame).apply()
            }
            55 -> {
                ui.quickKeys = !ui.quickKeys
                prefs.edit().putBoolean("quick_keys", ui.quickKeys).apply()
            }
            PERF_ROW -> {
                ui.perfMode = step(PerfMode.entries, ui.perfMode, delta)
                prefs.edit().putString(PERF_KEY, ui.perfMode.name).apply()
            }
            50 -> {
                Dual.gamesSize = (Dual.gamesSize + delta + 3) % 3
                prefs.edit().putInt("games_size", Dual.gamesSize).apply()
            }
            15 -> {
                // Apagados y, después, cada espera.
                val options = listOf(-1) + VIDEO_DELAYS
                val choice = step(options, if (Dual.videos) Dual.videoDelay else -1, delta)
                Dual.videos = choice >= 0
                if (choice >= 0) Dual.videoDelay = choice
                prefs.edit().putBoolean("videos", Dual.videos).putInt("video_delay", Dual.videoDelay).apply()
            }
            14 -> if (def != null) {
                val count = Dual.displays(this).size.coerceAtLeast(1)
                val screen = ((Dual.gameScreen[def.id] ?: 0) + delta + count) % count
                Dual.gameScreen[def.id] = screen
                prefs.edit().putInt("game_screen_${def.id}", screen).apply()
            }
            12 -> if (def != null) {
                val upright = !standsUpright(def)
                MediaUpright[def.id] = upright
                prefs.edit().putBoolean("upright_${def.id}", upright).apply()
            }
            11 -> if (def != null) {
                val crop = !cropsMedia(def)
                MediaCrop[def.id] = crop
                prefs.edit().putBoolean("crop_${def.id}", crop).apply()
            }
            0 -> if (def != null) {
                val options = filtersFor(def)
                if (options.size < 2) { ui.message = S.FILTERS_ELSEWHERE.s(def.name); return }
                val filter = step(options, filterOf(def), delta)
                prefs.edit().putInt("filter_${def.id}", filter.ordinal).apply()
                ui.filters[def.id] = filter
            }
            1 -> if (def != null) {
                val options = framesFor(def)
                if (options.size < 2) { ui.message = S.FRAMING_ELSEWHERE.s(def.name); return }
                val frame = step(options, frameOf(def), delta)
                prefs.edit().putInt("frame_${def.id}", frame.ordinal).apply()
                ui.frames[def.id] = frame
            }
            2 -> {
                ui.cards = step(CardStyle.entries, ui.cards, delta)
                prefs.edit().putInt("cards", ui.cards.ordinal).apply()
                fetchArt()
            }
            IMAGE_ROW -> {
                turnImage(delta)
            }
            57 -> {
                ui.logoHeight = (ui.logoHeight + delta + 3) % 3
                prefs.edit().putInt("logo_height", ui.logoHeight).apply()
            }
            58 -> {
                ui.countPlace = (ui.countPlace + delta + 3) % 3
                prefs.edit().putInt("count_place", ui.countPlace).apply()
            }
            56 -> {
                ui.view = step(ViewMode.entries, ui.view, delta)
                prefs.edit().putInt("view", ui.view.ordinal).apply()
            }
            4 -> {
                ui.oled = !ui.oled
                prefs.edit().putBoolean("oled", ui.oled).apply()
            }
            5 -> {
                // Automático y, después, cada idioma.
                val options = listOf<Lang?>(null) + Lang.entries
                I18n.choice = step(options, I18n.choice, delta)
                prefs.edit().putInt("lang", I18n.choice?.ordinal ?: -1).apply()
                fetchArt()
            }
            8 -> if (def != null) {
                if (def.options.size < 2) { ui.message = S.ONLY_EMULATOR.s(def.name); return }
                val choice = step(def.options, def.active, delta)
                Emulators.chosen[def.id] = choice.key
                prefs.edit().putString("emu_${def.id}", choice.key).apply()
                readLook(def)
                if (!installed(applicationContext, choice)) ui.message = S.EMULATOR_MISSING.s(choice.label.substringBefore(" · "))
            }
            25 -> if (def != null) {
                val folder = step(ui.labelChoices, Labels.chosen[def.id], delta)
                if (folder == null) Labels.chosen.remove(def.id) else Labels.chosen[def.id] = folder
                prefs.edit().apply { if (folder == null) remove("label_${def.id}") else putString("label_${def.id}", folder) }.apply()
                lifecycleScope.launch(Dispatchers.IO) { loadLabels(applicationContext, def) }
            }
            23 -> {
                skin = step(Theme.entries, skin, delta)
                prefs.edit().putInt("theme", skin.ordinal).apply()
            }
            24 -> {
                ui.cardBack = !ui.cardBack
                prefs.edit().putBoolean("card_back", ui.cardBack).apply()
            }
            FX_ROW -> changeFx { putString("fx_level", step(FxLevel.entries, fxLevel, delta).name) }
            FX_CUSTOM_ROW -> {
                val on = !prefs.getBoolean("fx_custom", false)
                // Al encenderlo se parte de lo que se ve ahora.
                val from = if (on) overridesOf(Fx) else emptyMap()
                changeFx {
                    putBoolean("fx_custom", on)
                    for ((key, value) in from) if (value is Boolean) putBoolean(key, value) else putString(key, value.toString())
                }
            }
            in FX_AMOUNTS -> FX_AMOUNTS.getValue(ui.settingsRow).let { (key, now) -> changeFx { putString(key, step(FX_CHOICES, now(Fx), delta).name) } }
            FX_BLUR_ROW -> changeFx { putBoolean("fx_blur", !Fx.blur) }
            FX_REFLECTIONS_ROW -> changeFx { putBoolean("fx_reflections", !Fx.reflections) }
            59 -> {
                Pad.nintendo = !Pad.nintendo
                prefs.edit().putBoolean("pad_nintendo", Pad.nintendo).apply()
            }
            7 -> {
                ui.legend = !ui.legend
                prefs.edit().putBoolean("legend", ui.legend).apply()
            }
            61 -> {
                ui.clock = !ui.clock
                prefs.edit().putBoolean("show_clock", ui.clock).apply()
            }
            62 -> {
                ui.battery = !ui.battery
                prefs.edit().putBoolean("show_battery", ui.battery).apply()
            }
            in MODEL_ROWS until MODEL_ROWS + MODELS.size -> modelDef(ui, ui.settingsRow)?.let { def -> MODELS[def.id]?.let { all ->
                val id = def.id
                modelPick[id] = ((modelPick[id] ?: 0) + delta + all.size) % all.size
                prefs.edit().putInt("model_$id", modelPick[id] ?: 0).apply()
                swapModelArt(def)
            } }
            63 -> if (def != null && delta > 0 && confirmed()) {
                // Se cierra el panel: el sistema ya no está en la lista y el aviso dice dónde volver a verlo.
                ui.settingsOpen = false
                // Sin esto la próxima Y abriría otro sistema con «ocultar» ya elegida.
                ui.settingsRow = SYSTEM_ROW
                setHidden(ui.hidden + def.id)
                ui.message = S.SYSTEM_HIDDEN.s(def.name)
            }
            64 -> if (delta > 0) pickHidden()
            HIDDEN_GAMES_ROW -> if (delta > 0) pickHiddenGames()
            FIND_ROW -> if (delta > 0) { ui.settingsOpen = false; openSearch() }
            RECENT_ROW -> if (delta > 0) { ui.settingsOpen = false; openRecent() }
            RESCAN_ROW -> if (delta > 0) { ui.settingsOpen = false; rescan() }
            65 -> {
                backdropPick = step(Backdrop.entries, backdropPick, delta)
                prefs.edit().putString("backdrop", backdropPick.name).apply()
                // Con las flechas solo se pasa por él: su editor taparía los demás.
                if (backdropPick == Backdrop.Custom && listed) openPaint()
            }
            67 -> if (delta > 0) openPaint()
            66 -> {
                accentPick = step(AccentPick.entries, accentPick, delta)
                prefs.edit().putString("accent", accentPick.name).apply()
            }
            FONT_ROW -> {
                fontPick = step(FontPick.entries, fontPick, delta)
                prefs.edit().putString("font", fontPick.name).apply()
            }
            6 -> {
                val sort = step(Sort.entries, ui.sort, delta)
                prefs.edit().putInt("sort", sort.ordinal).apply()
                // El juego elegido se conserva en la lista que se ve, no en la del sistema que se ajusta.
                ui.current?.let { shown -> reorder(shown) { ui.sort = sort } } ?: run { ui.sort = sort; ui.reorder() }
            }
        }
    }

    /** Guarda un cambio de los efectos y lo aplica al momento, sin reiniciar. */
    private fun changeFx(change: android.content.SharedPreferences.Editor.() -> Unit) {
        prefs.edit().apply(change).apply()
        loadFx(this, prefs)
        // Otro nivel, otra medida.
        smooth = false
        watchFrames()
    }

    /**
     * Pone la imagen y la caja del modelo recién elegido de [def]. Hasta tenerlas sigue la de antes, y si mientras se
     * bajaban se ha pasado a otro modelo, no se toca nada: ya lo hará su propia llamada.
     */
    private fun swapModelArt(def: SystemDef) {
        val pick = pickOf(def)
        lifecycleScope.launch {
            val real = downloadArt(applicationContext, def, CardStyle.Real, pick)
            // La caja solo se ve abajo, con dos pantallas.
            val box = if (Dual.available || boxKey(def) in ui.arts) downloadBox(applicationContext, def, pick) else null
            if (pickOf(def) != pick) return@launch
            if (real != null) keepArt(artKey(CardStyle.Real, def), real) else ui.message = S.ART_FAILED.s
            if (box != null) ui.arts[boxKey(def)] = box
        }
    }

    /** Apunta el arte encontrado para [key], o que no lo hay. */
    private fun keepArt(key: String, file: java.io.File?) {
        if (file == null) { ui.artless[key] = true; return }
        ui.arts[key] = file
        ui.artless.remove(key)
    }

    /**
     * Arte de las tarjetas, y con dos pantallas también el de consola y mando para el escaparate.
     * Cada imagen aparece en cuanto está, sin esperar a las demás.
     */
    private fun fetchArt() {
        val wanted = ui.cards
        // El logo hace falta siempre: es el nombre del sistema elegido, sobre las tarjetas.
        val styles = (listOf(wanted, CardStyle.Logo) + if (Dual.available) listOf(CardStyle.Console, CardStyle.Controller) else emptyList())
            .distinct().filter { it.art != null }
        val systems = ui.systems.map { it.def }.filter { !it.own }
        val gate = kotlinx.coroutines.sync.Semaphore(4)
        // El idioma y los modelos de ahora: al llegar la imagen pueden ser otros.
        val code = nameCode()
        ui.fetching++
        val job = lifecycleScope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {
            var found = 0
            try { kotlinx.coroutines.coroutineScope {
                if (wanted == CardStyle.Real) for (def in ui.systems.map { it.def }.filter { it.id in REAL_OWN }) launch {
                    gate.withPermit { downloadArt(applicationContext, def, CardStyle.Real) }?.let { ui.arts[artKey(CardStyle.Real, def)] = it }
                }
                for (def in ui.systems.map { it.def }.filter { it.id in REAL_OWN }) launch {
                    keepArt(nameKey(def, code), gate.withPermit { downloadName(applicationContext, def, code) })
                }
                // La caja de las portátiles solo se ve abajo, con dos pantallas y tarjetas realistas.
                if (wanted == CardStyle.Real && Dual.available) for (def in systems.filter { boxName(it) != null }) launch {
                    val pick = pickOf(def)
                    gate.withPermit { downloadBox(applicationContext, def, pick) }?.let { if (pickOf(def) == pick) ui.arts[boxKey(def)] = it }
                }
                for (style in styles) for (def in systems) launch {
                    val key = artKey(style, def)
                    if (key !in ui.arts) {
                        val pick = pickOf(def)
                        val file = gate.withPermit { downloadArt(applicationContext, def, style, pick) }
                        // Con otro modelo ya elegido, la imagen la pone [swapModelArt].
                        if (style != CardStyle.Real || pickOf(def) == pick) keepArt(key, file)
                        if (file == null) return@launch
                    }
                    if (key == artKey(wanted, def)) found++
                }
            } } finally { ui.fetching-- }
            if (found == 0 && wanted != CardStyle.Text && systems.isNotEmpty() && ui.cards == wanted) ui.message = S.ART_FAILED.s
        }
        artJobs += job
        job.invokeOnCompletion { artJobs -= job }
        job.start()
    }

    /** Descargas de arte en marcha. */
    private val artJobs: MutableSet<kotlinx.coroutines.Job> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    private fun toggleFavorite(system: GameSystem, game: Game) {
        val key = ui.key(system, game)
        reorder(system) { ui.favorites = if (key in ui.favorites) ui.favorites - key else ui.favorites + key }
        prefs.edit().putStringSet("favorites", ui.favorites).apply()
        assemble()
    }

    /** Aplica un cambio que altera el orden y deja la selección sobre el mismo juego o, si ya no sale en la lista, donde estaba. */
    private fun reorder(system: GameSystem, change: () -> Unit) {
        val at = ui.indexOf(system)
        val selected = ui.games(system).getOrNull(at)
        change()
        ui.reorder()
        ui.gameIndex[system.def.id] = ui.games(system).indexOf(selected).takeIf { it >= 0 } ?: at
    }

    /** Pone el filtro de la lista de [system]; con [GameFilter] vacío, lo quita. */
    private fun setFilter(system: GameSystem, filter: GameFilter) = reorder(system) {
        if (filter.active) ui.listFilters[system.def.id] = filter else ui.listFilters.remove(system.def.id)
    }

    /** Lee de las fichas de ES-DE los géneros y décadas de los juegos de [system], fuera del hilo de la interfaz. Quedan guardados hasta que la biblioteca cambie. */
    private fun loadFacets(system: GameSystem) {
        lifecycleScope.launch {
            val found = withContext(Dispatchers.IO) {
                val infos = HashMap<String, Map<String, GameInfo>>()
                facetsOf(system.games.associate { game ->
                    val def = game.home ?: system.def
                    ui.key(system, game) to facetOf(infos.getOrPut(def.id) { GameInfos.of(applicationContext, def) }[game.file.name])
                })
            }
            if (ui.facets[system.def.id] == found) return@launch
            if (ui.filterOf(system) == null) ui.facets[system.def.id] = found else reorder(system) { ui.facets[system.def.id] = found }
        }
    }

    private fun openFilter(system: GameSystem) {
        ui.filterRow = FilterRow.Genre
        loadFacets(system)
    }

    private fun onFilterKey(system: GameSystem, code: Int, repeat: Int) {
        val row = ui.filterRow ?: return
        val filter = ui.listFilters[system.def.id] ?: GameFilter()
        val facets = ui.facets[system.def.id]
        fun change(delta: Int) = when (row) {
            FilterRow.Genre -> setFilter(system, filter.copy(genre = step(listOf(null) + facets?.genres.orEmpty(), filter.genre, delta)))
            FilterRow.Decade -> setFilter(system, filter.copy(decade = step(listOf(null) + facets?.decades.orEmpty(), filter.decade, delta)))
            FilterRow.Unplayed -> if (repeat == 0) setFilter(system, filter.copy(unplayed = !filter.unplayed)) else Unit
            else -> Unit
        }
        when (code) {
            KeyEvent.KEYCODE_DPAD_UP -> ui.filterRow = FilterRow.entries[(row.ordinal - 1).coerceAtLeast(0)]
            KeyEvent.KEYCODE_DPAD_DOWN -> ui.filterRow = FilterRow.entries[(row.ordinal + 1).coerceAtMost(FilterRow.entries.lastIndex)]
            KeyEvent.KEYCODE_DPAD_LEFT -> change(-1)
            KeyEvent.KEYCODE_DPAD_RIGHT -> change(1)
            in CONFIRM -> if (repeat == 0) when (row) {
                FilterRow.Random -> { ui.filterRow = null; randomIn(system) }
                FilterRow.Clear -> { setFilter(system, GameFilter()); ui.filterRow = null }
                else -> change(1)
            }
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BACK -> if (repeat == 0) ui.filterRow = null
        }
    }

    /** Deja elegido un juego al azar de la lista de [system], con su filtro puesto; nunca el mismo dos veces seguidas. */
    private fun randomIn(system: GameSystem) {
        val games = ui.games(system)
        val game = pickOther(games, games.firstOrNull { it.file.path == lastRandom }) ?: run { ui.message = S.FILTER_EMPTY.s; return }
        lastRandom = game.file.path
        ui.gameIndex[system.def.id] = games.indexOf(game)
    }

    /** Uno al azar de todos los sistemas a la vista, desde la búsqueda abierta en la lista de sistemas. */
    private fun randomAnywhere() {
        val games = withoutHidden(ui.library, ui.hiddenGames).filter { it.def.id !in ui.hidden }.flatMap { system -> system.games.map { system.def.id to it.file.path } }
        val (id, path) = pickOther(games, games.firstOrNull { it.second == lastRandom }) ?: return
        lastRandom = path
        showGame("$id/$path")
    }

    /** Abre el visor a pantalla completa con el vídeo del juego, o su carátula si no tiene. */
    private fun view(game: Game) {
        val video = game.video
        if (video == null && game.cover == null) { ui.message = S.NO_MEDIA.s; return }
        // Los vídeos de dos pantallas vienen en vertical, una encima de otra.
        ui.viewerSplit = video != null && runCatching {
            val meta = android.media.MediaMetadataRetriever()
            try {
                meta.setDataSource(video.path)
                val w = meta.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)!!.toInt()
                val h = meta.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)!!.toInt()
                h > w * 1.2f
            } finally {
                meta.release()
            }
        }.getOrDefault(false)
        ui.viewer = game
    }

    /** La app elegida en la lista de juegos, si es un sistema de apps. */
    private fun appOf(system: GameSystem): String? = ui.games(system).getOrNull(ui.indexOf(system))?.app

    /** Sistemas de apps ya montados: así un cambio de favoritos no vuelve a pintar sus carátulas. */
    private var appSystems: Map<String, GameSystem> = emptyMap()

    /** Vuelve a montar los sistemas de apps, con sus carátulas pintadas fuera del hilo, y luego la lista entera. */
    private fun refreshShelves(keep: String? = null) {
        lifecycleScope.launch {
            val shelves = Shelves.list.filter { it.apps }
            appSystems = withContext(Dispatchers.IO) { shelves.associate { it.id to GameSystem(shelfDef(it), appGames(applicationContext, it)) } }
            rebuild(keep)
        }
    }

    /** Vuelve a montar la lista de sistemas ([rebuild]) sin esperarla. */
    private fun assemble(keep: String? = null) { lifecycleScope.launch { rebuild(keep) } }

    /** Cuántas veces se ha pedido montar la lista y cuál es la última puesta. */
    private var rebuilds = 0
    private val rebuilt = kotlinx.coroutines.flow.MutableStateFlow(0)

    /** Lo pedido para la próxima lista, aunque la que lo pidió se descarte por otra más nueva. */
    private var keepNext: String? = null
    private var followNext = false

    /**
     * Monta la lista de sistemas ([assembleSystems]) fuera del hilo de la interfaz y la pone de una vez; si mientras tanto se
     * pide otra, vale la más nueva. Vuelve con la lista ya puesta. Deja elegido [keep] o, sin él, el que se esté viendo. Con
     * [follow], en cada sistema sigue elegido el mismo juego si aún está.
     */
    private suspend fun rebuild(keep: String? = null, follow: Boolean = false) {
        if (keep != null) keepNext = keep
        followNext = followNext || follow
        val turn = ++rebuilds
        val library = ui.library
        val hidden = ui.hidden
        val hiddenGames = ui.hiddenGames
        val favorites = ui.favorites
        val shelves = Shelves.list
        val apps = appSystems
        val (systems, arts) = withContext(Dispatchers.IO) {
            val systems = assembleSystems(withoutHidden(library, hiddenGames), hidden, favorites, shelves, apps)
            val arts = LinkedHashMap<String, java.io.File>()
            for (def in systems.map { it.def }.filter { it.own }) {
                val art = shelfArt(applicationContext, def, shelves.any { it.id == def.id && it.apps }) ?: continue
                for (style in listOf(CardStyle.Logo, CardStyle.Controller, CardStyle.Console)) arts[artKey(style, def)] = art
                // En Realista, favoritos y música tienen imagen propia; mientras no esté bajada, y en el resto, su dibujo.
                nameFile(applicationContext, def)?.let { arts[nameKey(def)] = it }
                arts[artKey(CardStyle.Real, def)] = def.takeIf { it.id in REAL_OWN }?.let { artFile(applicationContext, it, CardStyle.Real) } ?: art
            }
            systems to arts
        }
        if (turn != rebuilds) { rebuilt.first { it >= turn }; return }
        val chosen = if (!followNext) emptyList() else ui.systems.filter { it.def.id in ui.gameIndex }
            .mapNotNull { system -> ui.games(system).getOrNull(ui.indexOf(system))?.let { system.def.id to it.file.path } }
        val target = keepNext ?: ui.current?.def?.id
        keepNext = null
        followNext = false
        ui.arts.putAll(arts)
        ui.systems = systems
        ui.reorder()
        val at = systems.indexOfFirst { it.def.id == target }
        if (at < 0 && ui.screen == Screen.Games) ui.screen = Screen.Systems
        ui.systemIndex = (if (at >= 0) at else ui.systemIndex).coerceAtMost(systems.lastIndex).coerceAtLeast(0)
        for ((id, path) in chosen) {
            val system = systems.firstOrNull { it.def.id == id } ?: continue
            val index = ui.games(system).indexOfFirst { it.file.path == path }
            if (index >= 0) ui.gameIndex[id] = index
        }
        // Con un filtro puesto, los juegos nuevos también tienen que decir su género y su década.
        for (system in systems) if (ui.filterOf(system) != null) loadFacets(system)
        settle()
        rebuilt.value = turn
    }

    private fun openShelf(system: GameSystem) {
        ui.shelfRow = shelfRows(system.def.id).first()
        ui.shelfArmed = false
        ui.shelfOpen = true
    }

    private fun onShelfKey(system: GameSystem, code: Int, repeat: Int) {
        val id = system.def.id
        val rows = shelfRows(id)
        val shelf = Shelves.of(id)
        when (code) {
            KeyEvent.KEYCODE_DPAD_UP -> { ui.shelfRow = rows[(rows.indexOf(ui.shelfRow) - 1).coerceAtLeast(0)]; ui.shelfArmed = false }
            KeyEvent.KEYCODE_DPAD_DOWN -> { ui.shelfRow = rows[(rows.indexOf(ui.shelfRow) + 1).coerceAtMost(rows.lastIndex)]; ui.shelfArmed = false }
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> if (repeat == 0 && ui.shelfRow == 2 && shelf != null) {
                val color = step(SHELF_COLORS, SHELF_COLORS.firstOrNull { it == shelf.color } ?: SHELF_COLORS[0], if (code == KeyEvent.KEYCODE_DPAD_LEFT) -1 else 1)
                Shelves.put(shelf.copy(color = color))
                Shelves.save(prefs)
                if (shelf.apps) refreshShelves() else assemble()
            }
            in CONFIRM -> if (repeat == 0) when (ui.shelfRow) {
                0 -> if (shelf != null) { ui.shelfOpen = false; ui.picker = Picker(Pick.Rename, id, S.SHELF_NAME.s, emptyList(), emptySet(), shelf.name) }
                1 -> { ui.shelfOpen = false; if (shelf?.apps == true) pickApps(shelf) else pickGames(id) }
                2 -> Unit
                GENERAL_ROW -> { ui.shelfOpen = false; openSettings() }
                3 -> if (shelf != null) {
                    if (!ui.shelfArmed) ui.shelfArmed = true else {
                        ui.shelfOpen = false
                        // La selección pasa a la tarjeta de al lado.
                        val next = (ui.systems.getOrNull(ui.systemIndex + 1) ?: ui.systems.getOrNull(ui.systemIndex - 1))?.def?.id
                        Shelves.list = Shelves.list - shelf
                        Shelves.save(prefs)
                        assemble(next)
                    }
                }
            }
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BACK -> if (repeat == 0) ui.shelfOpen = false
        }
    }

    private fun pickGames(target: String) {
        val chosen = if (target == FAVORITES) ui.favorites else Shelves.of(target)?.items?.toSet() ?: return
        val name = if (target == FAVORITES) S.FAVORITES.s else Shelves.of(target)!!.name
        val items = withoutHidden(ui.library, ui.hiddenGames).filter { it.def.id !in ui.hidden }.flatMap { system -> system.games.map { PickItem("${system.def.id}/${it.file.name}", it.title, system.def.name) } }
            .sortedWith(compareBy({ it.id !in chosen }, { it.title.lowercase() }))
        ui.picker = Picker(Pick.Games, target, S.PICK_GAMES.s(name), items, chosen)
    }

    /** SELECT en sistemas o juegos: se arma al pulsar y, si se mantiene, abre la búsqueda (al soltar, lo de siempre). */
    private fun holdSelect(repeat: Int) {
        when {
            repeat == 0 -> selectArmed = true
            selectArmed -> { selectArmed = false; openSearch() }
        }
    }

    /** Teclado para buscar por nombre entre los juegos de todos los sistemas no ocultos; al elegir uno, salta a él. */
    private fun openSearch() {
        val library = ui.library
        val hidden = ui.hidden
        val hiddenGames = ui.hiddenGames
        lifecycleScope.launch {
            // La lista y sus títulos normalizados se hacen una vez por biblioteca, fuera del hilo: escribir solo filtra.
            val fresh = searchFor?.let { it.first === library && it.second == hidden && it.third == hiddenGames } == true
            if (!fresh) {
                searchItems = withContext(Dispatchers.Default) {
                    val items = withoutHidden(library, hiddenGames).filter { it.def.id !in hidden }
                        .flatMap { system -> system.games.map { PickItem("${system.def.id}/${it.file.path}", it.title, system.def.name) } }
                        .sortedBy { it.title.lowercase() }
                    items to items.map { plain(it.title) }
                }
                searchFor = Triple(library, hidden, hiddenGames)
            }
            val (items, plains) = searchItems
            if (items.isEmpty()) { ui.message = S.NO_GAMES.s; return@launch }
            if (ui.picker != null || ui.settingsOpen || ui.launching) return@launch
            // Lo primero, uno al azar: de la lista abierta, con su filtro, o de todos los sistemas. Al escribir desaparece.
            val scope = ui.current?.takeIf { ui.screen == Screen.Games }?.def?.name ?: S.SCRAPE_EVERYWHERE.s
            ui.picker = Picker(Pick.Play, null, S.SEARCH_GAME.s, listOf(PickItem(RANDOM, S.RANDOM_GAME.s, scope)) + items, emptySet(), plains = listOf("") + plains)
        }
    }

    /** Deja elegido en la lista de su sistema el juego [id] («sistema/ruta») de la búsqueda, listo para jugar con A. */
    private fun showGame(id: String) {
        val systemId = id.substringBefore('/')
        val path = id.substringAfter('/')
        val at = ui.systems.indexOfFirst { it.def.id == systemId && !it.def.own }
        val system = ui.systems.getOrNull(at) ?: return
        fun index() = ui.games(system).indexOfFirst { it.file.path == path }
        // Si el filtro de su lista no lo deja ver, se quita.
        if (index() < 0 && ui.filterOf(system) != null) setFilter(system, GameFilter())
        val index = index()
        if (index < 0) return
        ui.systemIndex = at
        ui.gameIndex[systemId] = index
        prefs.edit().putString("system", systemId).apply()
        ui.screen = Screen.Games
    }

    /**
     * Ficha del juego (X): lo que trae su gamelist.xml de ES-DE, leído la primera vez que se abre una de su
     * sistema y fuera del hilo de la interfaz. Las apps no tienen ficha: van al visor, como antes.
     */
    private fun openDetails(system: GameSystem, game: Game) {
        if (game.app != null) return view(game)
        val def = game.home ?: system.def
        lifecycleScope.launch {
            val info = withContext(Dispatchers.IO) { GameInfos.of(applicationContext, def)[game.file.name] }
            // Mientras se leía se ha podido mover la selección o abrir otro panel: entonces la ficha ya no toca.
            val still = ui.current === system && ui.games(system).getOrNull(ui.indexOf(system)) === game
            if (!still || ui.screen != Screen.Games || ui.picker != null || ui.settingsOpen || ui.launching || ui.cartOpen || ui.shelfOpen || ui.viewer != null) return@launch
            ui.detailsDef = def
            ui.detailsInfo = info
            ui.detailsScroll.scrollTo(0)
            ui.more = null
            ui.details = game
        }
    }

    /** «Más» de una app, sin ficha debajo. */
    private fun openAppMore(app: Game) {
        ui.hideArmed = false
        ui.more = More.Favorite
        ui.details = app
    }

    private fun onDetailsKey(code: Int, repeat: Int) {
        val game = ui.details ?: return
        when (code) {
            // La descripción baja y sube de media página en media página.
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                val scroll = ui.detailsScroll
                val step = scroll.viewportSize * 0.6f * (if (code == KeyEvent.KEYCODE_DPAD_UP) -1 else 1)
                // La animación necesita el reloj de fotogramas de Compose, que lifecycleScope no trae.
                lifecycleScope.launch(AndroidUiDispatcher.Main) { scroll.animateScrollBy(step) }
            }
            in CONFIRM -> if (repeat == 0) { ui.details = null; ui.current?.let { play(it, game, other = false) } }
            // El vídeo o la carátula a pantalla completa, encima de la ficha.
            KeyEvent.KEYCODE_BUTTON_X -> if (repeat == 0) view(game)
            KeyEvent.KEYCODE_BUTTON_Y -> if (repeat == 0) { ui.hideArmed = false; ui.more = More.Favorite }
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> if (repeat == 0) ui.details = null
        }
    }

    /** «Más» de la ficha: lo que se puede hacer con el juego y su lista, con el botón que lo hace desde ella. */
    private fun onMoreKey(code: Int, repeat: Int) {
        val game = ui.details ?: return
        val system = ui.current ?: return
        val rows = moreRows(ui)
        val at = rows.indexOf(ui.more).coerceAtLeast(0)
        val row = rows[at]
        fun close() { ui.more = null; ui.details = null }
        when (code) {
            KeyEvent.KEYCODE_DPAD_UP -> { ui.more = rows[(at - 1).coerceAtLeast(0)]; ui.hideArmed = false }
            KeyEvent.KEYCODE_DPAD_DOWN -> { ui.more = rows[(at + 1).coerceAtMost(rows.lastIndex)]; ui.hideArmed = false }
            in CONFIRM -> if (repeat == 0) when (row) {
                More.Favorite -> {
                    toggleFavorite(system, game)
                    // Fuera de Favoritos la lista ya no lo tiene, y lo demás de «Más» sería para el que ocupa su sitio.
                    if (system.def.id == FAVORITES && !ui.isFavorite(system, game)) close()
                }
                More.Filter -> { close(); openFilter(system) }
                More.Random -> { close(); randomIn(system) }
                More.Jump -> { close(); jumpGame(system, 1) }
                More.Find -> { close(); openSearch() }
                More.Covers -> { close(); scrapeGame(system, game) }
                More.Cart -> { close(); openCart() }
                More.AppImage -> { close(); imageFor = game.app; runCatching { pickAppImage.launch(arrayOf("image/*")) } }
                More.Other -> { close(); play(system, game, other = true) }
                More.Looks -> { close(); openSettings(Section.Games, IMAGE_ROW, rail = false) }
                More.System -> { close(); openSettings(Section.System, rail = false) }
                More.Hide -> if (!ui.hideArmed) ui.hideArmed = true else { close(); hideGame(system, game) }
            }
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BACK -> if (repeat == 0) { if (game.app != null) close() else ui.more = null; ui.hideArmed = false }
        }
    }

    private fun hideGame(system: GameSystem, game: Game) {
        setHiddenGames(ui.hiddenGames + ui.key(system, game))
        ui.message = S.GAME_HIDDEN.s(game.title)
    }

    private fun setHiddenGames(keys: Set<String>) {
        val shown = !keys.containsAll(ui.hiddenGames)
        ui.hiddenGames = keys
        prefs.edit().putStringSet("hidden_games", keys).apply()
        lifecycleScope.launch {
            rebuild(follow = true)
            trimRecent()
            // Un sistema que vuelve no tiene su arte cargado si ya faltaba al arrancar.
            if (shown) fetchArt()
        }
    }

    /** Los juegos ocultos, marcados: el que se desmarca vuelve a las listas al salir. Los de una memoria que ahora no está siguen ocultos. */
    private fun pickHiddenGames() {
        val items = ui.library.flatMap { system -> system.games.map { PickItem("${system.def.id}/${it.file.name}", it.title, system.def.name) } }
            .filter { it.id in ui.hiddenGames }.distinctBy { it.id }.sortedBy { it.title.lowercase() }
        if (items.isEmpty()) { if (ui.hiddenGames.isNotEmpty()) ui.message = S.HIDDEN_AWAY.s; return }
        ui.picker = Picker(Pick.HiddenGames, null, S.HIDDEN_GAMES.s, items, ui.hiddenGames).apply { inList = true }
    }

    /** Sistemas encontrados, con los ocultos marcados: lo que quede marcado al salir se oculta. */
    private fun pickHidden() {
        if (ui.library.isEmpty()) return
        val items = ui.library.map { PickItem(it.def.id, it.def.name, countOf(ui, it)) }.sortedBy { it.id !in ui.hidden }
        ui.picker = Picker(Pick.Hidden, null, S.PICK_HIDDEN.s, items, ui.hidden).apply { inList = true }
    }

    private fun setHidden(ids: Set<String>) {
        val previous = ui.hidden
        ui.hidden = ids
        prefs.edit().putStringSet("hidden_systems", ids).apply()
        val shown = !ids.containsAll(previous)
        lifecycleScope.launch {
            rebuild()
            trimRecent()
            // Los que vuelven no tienen arte cargado si ya estaban ocultos al arrancar; lo descargado sale del disco.
            if (shown) fetchArt()
        }
    }

    private fun pickApps(shelf: Shelf) {
        lifecycleScope.launch {
            val apps = withContext(Dispatchers.IO) { launchableApps(applicationContext) }
            val chosen = shelf.items.toSet()
            val items = apps.map { PickItem(it.pkg, it.label, it.pkg) }.sortedWith(compareBy({ it.id !in chosen }, { it.title.lowercase() }))
            ui.picker = Picker(Pick.Apps, shelf.id, S.PICK_APPS.s(shelf.name), items, chosen)
        }
    }

    private fun pickEmulator(def: SystemDef) {
        lifecycleScope.launch {
            val apps = withContext(Dispatchers.IO) { launchableApps(applicationContext) }
            val chosen = setOfNotNull((def.active as? Launch.User)?.recipe?.pkg ?: Emulators.extra[def.id]?.pkg)
            val items = apps.map { PickItem(it.pkg, it.label, it.pkg) }.sortedWith(compareBy({ it.id !in chosen }, { it.title.lowercase() }))
            ui.picker = Picker(Pick.Emulator, def.id, S.PICK_EMULATOR.s(def.name), items, chosen)
        }
    }

    private fun onPickerKey(picker: Picker, code: Int, repeat: Int) {
        val list = picker.results()
        when (code) {
            KeyEvent.KEYCODE_DPAD_LEFT -> if (picker.inList) picker.inList = false else picker.moveKey(-1, 0)
            KeyEvent.KEYCODE_DPAD_RIGHT -> if (!picker.inList && !picker.moveKey(1, 0) && picker.listed && list.isNotEmpty()) picker.inList = true
            KeyEvent.KEYCODE_DPAD_UP -> if (picker.inList) picker.row = (picker.row - 1).coerceAtLeast(0) else picker.moveKey(0, -1)
            KeyEvent.KEYCODE_DPAD_DOWN -> if (picker.inList) picker.row = (picker.row + 1).coerceAtMost(list.lastIndex) else picker.moveKey(0, 1)
            KeyEvent.KEYCODE_BUTTON_L1 -> if (picker.inList) picker.row = (picker.row - 7).coerceAtLeast(0)
            KeyEvent.KEYCODE_BUTTON_R1 -> if (picker.inList) picker.row = (picker.row + 7).coerceAtMost(list.lastIndex.coerceAtLeast(0))
            KeyEvent.KEYCODE_BUTTON_X -> picker.delete()
            KeyEvent.KEYCODE_BUTTON_Y -> if (repeat == 0) picker.space()
            KeyEvent.KEYCODE_BUTTON_START -> if (repeat == 0) finishPicker(picker, true)
            KeyEvent.KEYCODE_BUTTON_SELECT -> if (repeat == 0 && picker.account) picker.shown = !picker.shown
            // En las listas B guarda lo marcado; al escribir un nombre o elegir emulador, cancela.
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> if (repeat == 0) finishPicker(picker, picker.listed && !picker.single)
            in CONFIRM -> if (repeat == 0) when {
                picker.inList -> list.getOrNull(picker.row)?.let { item ->
                    if (picker.single) {
                        picker.chosen = setOf(item.id)
                        finishPicker(picker, true)
                    } else picker.chosen = if (item.id in picker.chosen) picker.chosen - item.id else picker.chosen + item.id
                }
                picker.key == KEY_SPACE -> picker.space()
                picker.key == KEY_DELETE -> picker.delete()
                picker.key == KEY_OK -> finishPicker(picker, true)
                else -> picker.type(picker.key)
            }
        }
        val count = picker.results().size
        picker.row = picker.row.coerceIn(0, (count - 1).coerceAtLeast(0))
        if (count == 0) picker.inList = false
    }

    private fun finishPicker(picker: Picker, accept: Boolean) {
        // Los ajustes desde los que se abrió siguen debajo: al cerrarlo se vuelve a la misma opción.
        ui.picker = null
        val name = picker.text.trim()
        val target = picker.target
        if (!accept) {
            // El segundo paso vuelve al primero, no a los ajustes.
            if (picker.mode == Pick.SsPassword) typeUser(target.orEmpty())
            if (picker.mode == Pick.Template) SYSTEMS.firstOrNull { it.id == target }?.let { pickEmulator(it) }
            return
        }
        when (picker.mode) {
            Pick.NewGames, Pick.NewApps -> {
                if (name.isEmpty()) { ui.message = S.SHELF_NO_NAME.s; return }
                val apps = picker.mode == Pick.NewApps
                ui.settingsOpen = false
                val shelf = Shelf("kos-shelf-${System.currentTimeMillis()}", name, apps, emptyList(), SHELF_COLORS[(Shelves.list.size + 1) % SHELF_COLORS.size])
                Shelves.put(shelf)
                Shelves.save(prefs)
                ui.screen = Screen.Systems
                assemble(shelf.id)
                if (apps) pickApps(shelf) else pickGames(shelf.id)
            }
            Pick.Rename -> {
                val shelf = target?.let { Shelves.of(it) } ?: return
                if (name.isEmpty()) return
                Shelves.put(shelf.copy(name = name))
                Shelves.save(prefs)
                if (shelf.apps) refreshShelves() else assemble()
            }
            Pick.Games -> if (target == FAVORITES) {
                // Los favoritos que no salen en la lista (los de apps) se quedan como estaban.
                ui.favorites = ui.favorites - picker.items.map { it.id }.toSet() + picker.chosen
                prefs.edit().putStringSet("favorites", ui.favorites).apply()
                assemble()
            } else {
                val shelf = target?.let { Shelves.of(it) } ?: return
                Shelves.put(shelf.copy(items = picker.chosen.toList()))
                Shelves.save(prefs)
                assemble()
            }
            Pick.Apps -> {
                val shelf = target?.let { Shelves.of(it) } ?: return
                Shelves.put(shelf.copy(items = picker.chosen.toList()))
                Shelves.save(prefs)
                refreshShelves()
            }
            Pick.ScrapeTitle -> searchTitle(name)
            Pick.SsUser -> if (name.isEmpty()) storeAccount("", "") else typePassword(name)
            Pick.SsPassword -> tryAccount(target ?: return, name)
            Pick.ScrapeResult -> picker.chosen.firstOrNull()?.let { scrapePicked(it) }
            Pick.Emulator -> offerTemplates(target ?: return, picker.chosen.firstOrNull() ?: return)
            Pick.Hidden -> setHidden(picker.chosen)
            Pick.HiddenGames -> setHiddenGames(picker.chosen)
            Pick.Template -> useTemplate(target ?: return, picker.chosen.firstOrNull()?.toIntOrNull()?.let { templates.getOrNull(it) } ?: return)
            // Con OK o START sin elegir en la lista, el primero de lo escrito.
            Pick.Play -> (picker.chosen.firstOrNull() ?: picker.results().firstOrNull()?.id?.takeIf { name.isNotEmpty() })?.let {
                if (it != RANDOM) showGame(it) else ui.current?.takeIf { ui.screen == Screen.Games }?.let { system -> randomIn(system) } ?: randomAnywhere()
            }
        }
    }

    /** Formas de abrir los juegos que se ofrecen para la app recién elegida en «Otra app». */
    private var templates: List<Recipe> = emptyList()

    /** Tras elegir la app: cómo darle los juegos. Primero las recetas suyas de emulators.json, luego las de siempre. */
    private fun offerTemplates(systemId: String, pkg: String) {
        lifecycleScope.launch {
            val (name, made) = withContext(Dispatchers.IO) {
                val name = appLabel(applicationContext, pkg) ?: pkg
                name to appTemplates(applicationContext, pkg, name, systemId)
            }
            val own = Emulators.recipes.filter { it.pkg == pkg && !it.id.startsWith(PAD) }
            templates = own + made.map { it.second }
            val items = own.mapIndexed { at, recipe -> PickItem("$at", recipe.name, "emulators.json  ·  ${recipe.summary}") } +
                made.mapIndexed { at, (title, recipe) -> PickItem("${own.size + at}", title.s, recipe.summary) }
            ui.picker = Picker(Pick.Template, systemId, S.PICK_TEMPLATE.s(name), items, emptySet()).apply { inList = true }
        }
    }

    /**
     * Guarda la forma elegida como receta en emulators.json, la deja como emulador del sistema y vuelve a sus
     * opciones, en «Probar con un juego». Una receta del usuario no se copia: solo se le añade el sistema.
     */
    private fun useTemplate(systemId: String, recipe: Recipe) {
        val file = recipesFile(applicationContext) ?: return
        lifecycleScope.launch {
            val read = withContext(Dispatchers.IO) {
                val saved = if (recipe.id.startsWith(PAD)) saveRecipe(file, recipe) else systemId in recipe.systems || addRecipeSystem(file, recipe.id, systemId)
                if (saved) loadRecipes(file) to file.lastModified() else null
            }
            if (read == null) { ui.message = S.RECIPES_NOT_SAVED.s; return@launch }
            Emulators.recipes = read.first.recipes
            recipesRead = read.second
            // La app elegida a mano antes de las recetas deja su sitio a esta.
            if (Emulators.extra.remove(systemId) != null) prefs.edit().remove("emu_app_$systemId").apply()
            val key = recipe.launch.key
            Emulators.chosen[systemId] = key
            prefs.edit().putString("emu_$systemId", key).apply()
            SYSTEMS.firstOrNull { it.id == systemId }?.let { readLook(it) }
            ui.message = S.TEMPLATE_SAVED.s
            if (ui.settingsOpen && ui.tuned?.def?.id == systemId) openSettings(Section.System, 60, rail = false, system = systemId)
        }
    }

    /** Primer OK: el aviso de la licencia. Segundo OK: la descarga, con su progreso en la propia opción. */
    private fun downloadCore(core: String) {
        if (CoreStore.busy(core)) return
        val name = CORE_NAMES[core] ?: core
        if (!CoreStore.confirm(core)) { ui.message = S.CORE_NOTICE.s(name); return }
        lifecycleScope.launch {
            val ok = CoreStore.download(applicationContext, core)
            if (ok) {
                refreshCores()
                // La opción pasa a ofrecer borrar el núcleo: el foco va al emulador, que ya lo ofrece, y un OK repetido no borra.
                if (ui.settingsRow == CORE_ROW) ui.settingsRow = 8
            }
            ui.message = if (ok) S.CORE_READY.s(name) else S.CORE_FAILED.s(name)
        }
    }

    /** Primer OK: pide confirmar. Segundo OK: borra el núcleo descargado y la opción vuelve a ofrecer la descarga. */
    private fun removeCore(core: String) {
        if (CoreStore.busy(core)) return
        val name = CORE_NAMES[core] ?: core
        if (!CoreStore.confirm(core)) { ui.message = S.CORE_DELETE_NOTICE.s(name); return }
        lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) { CoreStore.remove(applicationContext, core) }
            refreshCores()
            // Quien lo tenía elegido a mano (también los otros sistemas del mismo núcleo) vuelve a su emulador de siempre.
            val key = Launch.Builtin(core).key
            if (ok && key in Emulators.missing) for (id in Emulators.chosen.filterValues { it == key }.keys) {
                Emulators.chosen.remove(id)
                prefs.edit().remove("emu_$id").apply()
                SYSTEMS.firstOrNull { it.id == id }?.let { readLook(it) }
            }
            // Un OK de más durante el borrado no debe quedar armado para la descarga que la opción ofrece ahora.
            CoreStore.disarm()
            // Si el núcleo también viene en el APK, la opción desaparece: el foco pasa al emulador.
            if (ui.settingsRow == CORE_ROW && ui.tuned?.def?.let { CoreStore.offer(it) ?: CoreStore.removable(it) } == null) ui.settingsRow = 8
            ui.message = if (ok) S.CORE_DELETED.s(name) else S.CORE_DELETE_FAILED.s(name)
        }
    }

    /** Se vuelve a mirar entero qué núcleos faltan y cuáles hay descargados: restar solo uno podía cruzarse con la comprobación de onResume. */
    private suspend fun refreshCores() {
        Emulators.missing = withContext(Dispatchers.IO) { missingEmulators(applicationContext) }
        CoreStore.refresh(applicationContext)
    }

    /**
     * «Quitar la app añadida»: quita el emulador hecho a mano que esté en uso ([addedApp]), la app de antes o la receta hecha
     * con el mando. Las recetas escritas por el usuario en emulators.json no se borran nunca desde aquí.
     */
    private fun forgetEmulator(def: SystemDef) {
        val active = def.active
        val made = (active as? Launch.User)?.recipe?.takeIf { it.id.startsWith(PAD) }
        val legacy = Emulators.extra[def.id]
        if (made == null && legacy == null) return
        if (made != null || active == legacy) {
            Emulators.chosen.remove(def.id)
            prefs.edit().remove("emu_${def.id}").apply()
        }
        if (made == null) {
            Emulators.extra.remove(def.id)
            prefs.edit().remove("emu_app_${def.id}").apply()
        } else recipesFile(applicationContext)?.let { file ->
            lifecycleScope.launch {
                val read = withContext(Dispatchers.IO) { if (removeRecipe(file, made.id)) loadRecipes(file) to file.lastModified() else null }
                if (read == null) { ui.message = S.RECIPES_NOT_SAVED.s; return@launch }
                Emulators.recipes = read.first.recipes
                recipesRead = read.second
            }
        }
        readLook(def)
    }

    private fun moveSystem(delta: Int) {
        ui.systemIndex = (ui.systemIndex + delta).coerceIn(0, ui.systems.lastIndex)
    }

    /**
     * En la cuadrícula los sistemas van por columnas, de arriba abajo: arriba y abajo se mueven dentro de la
     * columna, los lados saltan de columna (a la última baldosa si la de al lado es más corta) y L1/R1, tres columnas.
     */
    private fun moveInGrid(code: Int): Boolean {
        val rows = systemGridRows(ui.systemsSize)
        val at = ui.systemIndex
        val last = ui.systems.lastIndex
        val to = when (code) {
            KeyEvent.KEYCODE_DPAD_UP -> if (at % rows > 0) at - 1 else at
            KeyEvent.KEYCODE_DPAD_DOWN -> if (at % rows < rows - 1 && at < last) at + 1 else at
            KeyEvent.KEYCODE_DPAD_LEFT -> if (at - rows >= 0) at - rows else at
            KeyEvent.KEYCODE_DPAD_RIGHT -> if (at / rows < last / rows) minOf(at + rows, last) else at
            KeyEvent.KEYCODE_BUTTON_L1 -> (at - rows * 3).coerceAtLeast(at % rows)
            KeyEvent.KEYCODE_BUTTON_R1 -> minOf(at + rows * 3, last)
            else -> return false
        }
        ui.systemIndex = to
        return true
    }

    private fun moveGame(system: GameSystem, delta: Int) {
        ui.gameIndex[system.def.id] = (ui.indexOf(system) + delta).coerceIn(0, ui.games(system).lastIndex.coerceAtLeast(0))
    }

    /** L1/R1: en orden alfabético, de letra en letra; en los demás órdenes, diez juegos ([jumpTarget]). La letra o la posición se ve en grande un momento. */
    private fun jumpGame(system: GameSystem, direction: Int) {
        val games = ui.games(system)
        if (games.isEmpty()) return
        val letters = ui.sort == Sort.Name
        val target = jumpTarget(games.size, ui.indexOf(system), direction, letters) { initialOf(games[it].title) }
        ui.gameIndex[system.def.id] = target
        ui.jump = Jump(if (letters) initialOf(games[target].title).toString() else "${target + 1} / ${games.size}")
    }

    private companion object {
        /** Primera fila de la búsqueda: un juego al azar. */
        const val RANDOM = "?"

        const val QUICK_EXIT_MS = 10_000L
        const val REPLACE_MS = 600L

        /** Lo más que se espera a que se cierren las apps de fondo antes de abrir un juego. */
        const val CLEAR_MS = 150L

        /** Lo que tarda el cuadro de WatermelonDS en atender, y él en cargar el juego nuevo. */
        const val ASK_MS = 450L
        const val ANSWER_MS = 300L
        const val SWITCH_MS = 1500L

        /** Lo que tarda el telón en oscurecer la lista: antes no debe asomar la ventana del emulador. */
        const val CURTAIN_MS = 120L

        /** Lo que aguanta cerrado el telón sin cartucho: lo que el emulador tarda en dejar de parpadear, como dura la del cartucho. */
        const val IRIS_HOLD_MS = 1300L
        /** Cuándo contestó GitHub por última vez y qué versión se ha dejado para luego, en este arranque de la app. */
        private var checkedAt = 0L
        private var declined: String? = null
        const val RECHECK_MS = 10 * 60_000L
        val RETRY_MS = listOf(5_000L, 15_000L, 45_000L)
        /** Lo más que el panel web sigue abierto tras abrir el instalador del sistema sin volver a K'Os. */
        const val INSTALLER_MS = 3 * 60_000L
        val CONFIRM = setOf(KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER)
        val HANDLED = CONFIRM + setOf(
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y,
            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_BACK,
            KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_THUMBR,
        )
    }
}
