package com.kos.app

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/**
 * Recursos que se pueden bajar de cada juego: tipos de ScreenScraper, por orden de preferencia, y la
 * carpeta de ES-DE donde van ([folder]; null para las etiquetas, que van a la carpeta propia de K'Os).
 */
enum class MediaKind(val types: List<String>, val folder: String?, val label: S, val byDefault: Boolean, val maxBytes: Long = 8L * 1024 * 1024) {
    Cover(listOf("box-2D"), "covers", S.SCRAPE_COVER, true),
    Box3D(listOf("box-3D"), "3dboxes", S.SCRAPE_BOX3D, true),
    Physical(listOf("support-2D"), "physicalmedia", S.SCRAPE_PHYSICAL, true),
    Label(listOf("support-texture"), null, S.SCRAPE_LABEL, true),
    Logo(listOf("wheel-hd", "wheel"), "marquees", S.SCRAPE_LOGO, true),
    Screenshot(listOf("ss"), "screenshots", S.SCRAPE_SCREENSHOT, false),
    Title(listOf("sstitle"), "titlescreens", S.SCRAPE_TITLE, false),
    Fanart(listOf("fanart"), "fanart", S.SCRAPE_FANART, false),
    Video(listOf("video-normalized", "video"), "videos", S.SCRAPE_VIDEO, false, 40L * 1024 * 1024),
}

/** Región preferida para elegir entre las imágenes de un juego; [ss] es su código en ScreenScraper. */
enum class ScrapeRegion(val ss: String?, val label: S) {
    Auto(null, S.AUTOMATIC), Europe("eu", S.REGION_EUROPE), Usa("us", S.REGION_USA), Japan("jp", S.REGION_JAPAN), Spain("sp", S.REGION_SPAIN)
}

/** Ajustes del scraper. Se guardan en las preferencias de la app. */
object ScrapeSettings {
    /** Buscar solo, al abrir K'Os con wifi; si no, solo con el botón. */
    var auto by mutableStateOf(true)
    var region by mutableStateOf(ScrapeRegion.Auto)
    var kinds by mutableStateOf(MediaKind.entries.filter { it.byDefault }.toSet())

    fun load(prefs: SharedPreferences) {
        auto = prefs.getBoolean("scrape_auto", true)
        region = ScrapeRegion.entries.getOrElse(prefs.getInt("scrape_region", 0)) { ScrapeRegion.Auto }
        kinds = MediaKind.entries.filter { prefs.getBoolean("scrape_${it.name}", it.byDefault) }.toSet()
    }

    fun save(prefs: SharedPreferences) {
        prefs.edit().apply {
            putBoolean("scrape_auto", auto)
            putInt("scrape_region", region.ordinal)
            for (kind in MediaKind.entries) putBoolean("scrape_${kind.name}", kind in kinds)
        }.apply()
    }
}

/** Dónde está o irá cada recurso. Mira el disco: fuera del hilo de la interfaz. */
object ScrapePaths {
    /** Carpetas de medios de ES-DE del sistema, en todos los almacenamientos que la tengan. */
    fun esDirs(context: Context, systemId: String): List<File> =
        storageRoots(context).map { File(it, "ES-DE/downloaded_media/$systemId") }

    /** Carpeta de ES-DE donde se guarda lo nuevo: la del almacenamiento que ya tiene ES-DE o, si ninguno, el primero. */
    fun target(context: Context, systemId: String, kind: MediaKind): File {
        if (kind.folder == null) return CartLabels.labelsDir(context, systemId)
        val roots = storageRoots(context)
        val root = roots.firstOrNull { File(it, "ES-DE").isDirectory } ?: roots.first()
        return File(root, "ES-DE/downloaded_media/$systemId/${kind.folder}")
    }

    private val VIDEOS = setOf("mp4", "mkv", "avi", "webm")

    /**
     * Carpetas de un sistema, pedidas a Android solo la primera vez que hacen falta: en una pasada se
     * comparten para todos sus juegos, en vez de llamar a getExternalFilesDir(s) por cada uno.
     */
    class Dirs(private val context: Context, private val systemId: String, roots: Lazy<List<File>> = lazy { storageRoots(context) }) {
        val es by lazy { roots.value.map { File(it, "ES-DE/downloaded_media/$systemId") } }
        val labels by lazy { CartLabels.labelsDir(context, systemId) }
        val logos by lazy { CartLabels.logosDir(context, systemId) }
        val covers by lazy { scrapedCoversDir(context, systemId) }
    }

    /** Archivo que ya hay de ese recurso para el juego, en cualquier sitio donde K'Os lo leería. */
    fun existing(context: Context, def: SystemDef, game: Game, kind: MediaKind, cached: Dirs = Dirs(context, def.id)): File? {
        val base = game.file.nameWithoutExtension
        val exts = if (kind == MediaKind.Video) VIDEOS else IMAGES
        val dirs = when (kind) {
            MediaKind.Label -> listOf(cached.labels)
            MediaKind.Cover -> cached.es.map { File(it, "covers") } + cached.covers + File(game.file.parentFile, ".media")
            else -> cached.es.map { File(it, kind.folder!!) }
        }
        return dirs.firstNotNullOfOrNull { dir -> exts.firstNotNullOfOrNull { ext -> File(dir, "$base.$ext").takeIf { it.isFile } } }
    }
}

/** Juegos elegidos a mano en ScreenScraper: clave del juego -> id. Se guardan en la app. */
object ScrapePins {
    private var map: HashMap<String, String>? = null
    private fun file(context: Context) = File(context.filesDir, "scrape-pins.tsv")

    @Synchronized
    fun of(context: Context, key: String): String? = load(context)[key]

    @Synchronized
    fun put(context: Context, key: String, id: String) {
        load(context)[key] = id
        runCatching { file(context).writeText(load(context).entries.joinToString("") { "${it.key}\t${it.value}\n" }) }
    }

    private fun load(context: Context): HashMap<String, String> = map ?: HashMap<String, String>().also { m ->
        runCatching { file(context).forEachLine { line -> line.split('\t').takeIf { it.size == 2 }?.let { m[it[0]] = it[1] } } }
        map = m
    }
}

/**
 * Baja los recursos que faltan de cada juego. En automático, con K'Os delante, wifi y sin un juego
 * abierto, empezando por el sistema que se ve; con el botón, el sistema o todos, con cualquier red. Se
 * para al tapar K'Os y no deja nada corriendo. Lo que no se encuentra no se vuelve a pedir en dos
 * semanas (salvo con el botón). Nunca pisa un archivo que ya exista.
 */
class ScrapeWorker(private val context: Context) {
    private var job: Job? = null
    private var lastRun = 0L

    /** Progreso para los ajustes: juegos mirados y total; 0 de 0 sin búsqueda en marcha. */
    var done by mutableStateOf(0)
    var total by mutableStateOf(0)

    val running get() = job?.isActive == true

    fun stop() {
        job?.cancel()
    }

    /** Toca buscar solo: automático, sin otra en marcha y, salvo [force], hace rato de la última. */
    fun due(force: Boolean): Boolean =
        ScrapeSettings.auto && !running && (force || lastRun == 0L || SystemClock.elapsedRealtime() - lastRun >= PAUSE_MS)

    /**
     * Busca en [order], en ese orden. [manual]: pedido con el botón (cualquier red, sin respetar los
     * fallos recientes ni el modo). [finished] se llama en el hilo de la interfaz con cuántos recursos
     * nuevos hay y si alguno es de los que lee la biblioteca (carátulas, cajas, soportes, vídeos).
     */
    fun start(scope: CoroutineScope, order: List<Pair<SystemDef, Game>>, manual: Boolean, finished: (Int, Boolean) -> Unit) {
        if (running && !manual) return
        val account = screenScraperAccount(context)
        val network = if (manual) anyNetwork(context) else freeNetwork(context)
        val todo = if (network) order else order.filter { it.first.id == "pico8" }
        if (todo.isEmpty()) return
        lastRun = SystemClock.elapsedRealtime()
        val previous = job
        previous?.cancel()
        job = scope.launch(Dispatchers.IO) {
            previous?.join()
            val misses = Misses(context)
            var ssStopped = false
            var offline = 0
            var found = 0
            var library = false
            withContext(Dispatchers.Main) { done = 0; total = todo.size }
            // Raíces y carpetas, una vez por pasada (y por sistema) en lugar de una por juego.
            val roots = lazy { storageRoots(context) }
            val dirs = HashMap<String, ScrapePaths.Dirs>()
            try {
                for ((i, pair) in todo.withIndex()) {
                    val (def, game) = pair
                    ensureActive()
                    if (i % 10 == 0) withContext(Dispatchers.Main) { done = i }
                    // Lo que no se encuentra se apunta sobre la marcha: si Android cierra K'Os, no se vuelve a pedir.
                    if (i % 50 == 49) misses.save()
                    if (Session.inGame || offline >= 3) break
                    val key = CartLabels.key(def.id, game)
                    val useSs = account != null && !ssStopped && screenScraperCovers(def)
                    // En la tele, si el sistema no puede dar nada, ni se mira el disco: es la misma condición que
                    // `possible`, pero con los tipos elegidos en vez de los que faltan (que exigen mirarlo).
                    if (Lite && def.id != "pico8" && !useSs && !(MediaKind.Logo in ScrapeSettings.kinds && hasTitleSlot(def) && NoIntroDat.covers(def.id) && libretroName(def.id) != null)) continue
                    val wanted = wanted(def, game, key, dirs.getOrPut(def.id) { ScrapePaths.Dirs(context, def.id, roots) })
                    if (wanted.isEmpty()) continue
                    // Sin cuenta solo hay logos de libretro (con la lista No-Intro) y la etiqueta de PICO-8.
                    val possible = def.id == "pico8" || useSs || MediaKind.Logo in wanted && hasTitleSlot(def) && NoIntroDat.covers(def.id) && libretroName(def.id) != null
                    if (!possible) continue
                    if (!manual && misses.skip(key, game.file, useSs, wanted)) continue
                    val result = try {
                        fetch(def, game, key, wanted, if (useSs) account else null, null)
                    } catch (e: java.io.IOException) {
                        Outcome(offline = true)
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Outcome()
                    }
                    if (result.stop) ssStopped = true
                    found += result.files.size
                    if (result.files.keys.any { it in LIBRARY_KINDS }) library = true
                    publish(key, result)
                    if (result.offline) { offline++; continue }
                    offline = 0
                    if (!result.stop && result.files.size < wanted.size) misses.add(key, game.file, useSs, wanted)
                }
            } finally {
                misses.save()
                NoIntroDat.release()
                withContext(kotlinx.coroutines.NonCancellable + Dispatchers.Main) { done = 0; total = 0 }
            }
            withContext(Dispatchers.Main) { finished(found, library) }
        }
    }

    /** No tiene etiqueta (o logo), o la que enseña es prestada de otra región. */
    private fun needs(key: String, logo: Boolean): Boolean =
        key !in (if (logo) CartLabels.logos else CartLabels.images) || CartLabels.lent(key, logo) in CartLabels.borrowed

    /** Recursos activados que le faltan al juego; las etiquetas y logos ya en disco se registran sin pedir nada. */
    private suspend fun wanted(def: SystemDef, game: Game, key: String, dirs: ScrapePaths.Dirs): Set<MediaKind> {
        val base = game.file.nameWithoutExtension
        if (needs(key, logo = false)) onDisk(dirs.labels, base)?.let { withContext(Dispatchers.Main) { CartLabels.images[key] = it; CartLabels.borrowed -= key } }
        if (needs(key, logo = true)) onDisk(dirs.logos, base)?.let { withContext(Dispatchers.Main) { CartLabels.logos[key] = it; CartLabels.borrowed -= CartLabels.lent(key, true) } }
        return ScrapeSettings.kinds.filter { kind ->
            // De las recreativas, la «etiqueta» y el «soporte» son fotos del mueble: no se bajan.
            if (def.id in MEDIA_IS_CABINET && (kind == MediaKind.Label || kind == MediaKind.Physical)) return@filter false
            when (kind) {
                MediaKind.Label -> needs(key, logo = false)
                // El logo solo hace falta en los cartuchos con franja de título.
                MediaKind.Logo -> hasTitleSlot(def) && needs(key, logo = true) && ScrapePaths.existing(context, def, game, kind, dirs) == null
                else -> ScrapePaths.existing(context, def, game, kind, dirs) == null
            }
        }.toSet()
    }

    private suspend fun publish(key: String, result: Outcome) {
        val label = result.files[MediaKind.Label]
        val logo = result.files[MediaKind.Logo] ?: result.libretroLogo
        if (label != null || logo != null) withContext(Dispatchers.Main) {
            label?.let { CartLabels.images[key] = it; CartLabels.borrowed -= key }
            logo?.let { CartLabels.logos[key] = it; CartLabels.borrowed -= CartLabels.lent(key, true) }
        }
    }

    /**
     * Busca un juego concreto, pedido a mano: por [gameId] si se ha elegido en la lista, o como en la
     * búsqueda automática. Devuelve cuántos recursos nuevos hay, null si ScreenScraper no lo encuentra,
     * o lanza IOException sin red. El resultado se publica en [CartLabels].
     */
    suspend fun one(def: SystemDef, game: Game, gameId: String?): Pair<Int, Boolean>? = withContext(Dispatchers.IO) { oneHere(def, game, gameId) }

    private suspend fun oneHere(def: SystemDef, game: Game, gameId: String?): Pair<Int, Boolean>? {
        val account = screenScraperAccount(context) ?: return null
        val key = CartLabels.key(def.id, game)
        if (gameId != null) ScrapePins.put(context, key, gameId)
        val wanted = ScrapeSettings.kinds.filter { kind ->
            if (def.id in MEDIA_IS_CABINET && (kind == MediaKind.Label || kind == MediaKind.Physical)) return@filter false
            // A mano la etiqueta se vuelve a bajar (es de K'Os, se puede rehacer); lo demás solo si falta.
            kind == MediaKind.Label || kind == MediaKind.Logo && hasTitleSlot(def) || ScrapePaths.existing(context, def, game, kind) == null
        }.toSet()
        val result = fetch(def, game, key, wanted, account, gameId ?: ScrapePins.of(context, key), relabel = true)
        if (result.offline) throw java.io.IOException("offline")
        if (result.stop) return null
        if (!result.identified) return null
        publish(key, result)
        return result.files.size to result.files.keys.any { it in LIBRARY_KINDS }
    }

    /** Busca por título en ScreenScraper, para elegir a mano. */
    fun search(def: SystemDef, text: String): Pair<ScrapeResult, List<SsGame>> {
        val account = screenScraperAccount(context) ?: return ScrapeResult.Stop(S.SCRAPE_NO_ACCOUNT.s) to emptyList()
        return screenScraperSearch(account, def, text)
    }

    private class Outcome(
        val files: Map<MediaKind, File> = emptyMap(), val libretroLogo: File? = null,
        val offline: Boolean = false, val stop: Boolean = false, val identified: Boolean = false,
    )

    /** [relabel]: pedido a mano; la etiqueta (de K'Os) se cambia por la nueva si la hay. */
    private suspend fun fetch(def: SystemDef, game: Game, key: String, wanted: Set<MediaKind>, account: ScreenScraperAccount?, gameId: String?, relabel: Boolean = false): Outcome {
        val base = game.file.nameWithoutExtension
        val files = HashMap<MediaKind, File>()
        // PICO-8: la etiqueta va dentro del propio cartucho .p8.png, en el cuadrado de 128 × 128 que empieza en (16, 24).
        if (def.id == "pico8" && MediaKind.Label in wanted && game.file.name.lowercase().endsWith(".png")) {
            cropPico8(game.file, CartLabels.labelsDir(context, def.id).apply { mkdirs() }, base)?.let { files[MediaKind.Label] = it }
        }
        val rest = wanted - files.keys
        if (rest.isEmpty()) return Outcome(files, identified = true)
        if (!anyNetwork(context)) return Outcome(files, offline = true)

        // Quién es el juego: por su CRC32 en la lista No-Intro; si no, por su nombre. El CRC sirve
        // también a ScreenScraper aunque no haya lista.
        val pinned = gameId ?: ScrapePins.of(context, key)
        val dat = if (NoIntroDat.covers(def.id) && pinned == null) NoIntroDat.of(context, def.id) else null
        if (NoIntroDat.covers(def.id) && pinned == null && dat == null && account == null) return Outcome(files, offline = true)
        currentCoroutineContext().ensureActive()
        val sums = if (pinned == null && (dat != null || account != null)) RomHash.of(context, game.file) else null
        currentCoroutineContext().ensureActive()

        var libretroLogo: File? = null
        // El logo de libretro, por el nombre canónico, no gasta cuota de ScreenScraper.
        val logoForTitle = MediaKind.Logo in rest && hasTitleSlot(def)
        if (logoForTitle && dat != null && libretroName(def.id) != null) {
            val canonical = sums?.let { dat.byCrc[it.crc] ?: it.bare?.let(dat.byCrc::get) } ?: dat.best(game.file.name)
            if (canonical != null) {
                val target = File(CartLabels.logosDir(context, def.id).apply { mkdirs() }, "$base.png")
                if (download(libretroName(def.id)!!, canonical, target, "Named_Logos")) libretroLogo = target
            }
        }
        if (account == null) return Outcome(files, libretroLogo)

        currentCoroutineContext().ensureActive()
        val (result, jeu) = screenScraperGame(account, def, game, sums?.crc, pinned)
        if (jeu == null) return Outcome(files, libretroLogo, offline = result is ScrapeResult.Offline, stop = result is ScrapeResult.Stop)
        for (kind in rest) {
            currentCoroutineContext().ensureActive()
            val url = runCatching { mediaUrl(jeu, kind.types) }.getOrNull() ?: continue
            val dir = ScrapePaths.target(context, def.id, kind)
            val old = ScrapePaths.existing(context, def, game, kind)
            // Nunca se pisa lo del usuario; la etiqueta de K'Os, solo a mano, y solo cuando la nueva ya está bajada.
            if (old != null && !(relabel && kind == MediaKind.Label)) continue
            val file = if (old == null) screenScraperFile(url, dir, base, kind.maxBytes) ?: continue
            else {
                val fresh = screenScraperFile(url, File(dir, ".new"), base, kind.maxBytes) ?: continue
                old.delete()
                File(dir, fresh.name).takeIf { fresh.renameTo(it) } ?: continue
            }
            files[kind] = file
        }
        return Outcome(files, libretroLogo, identified = true)
    }

    private fun cropPico8(file: File, dir: File, base: String): File? {
        val bitmap = BitmapFactory.decodeFile(file.path) ?: return null
        try {
            if (bitmap.width < 144 || bitmap.height < 152) return null
            val crop = Bitmap.createBitmap(bitmap, 16, 24, 128, 128)
            val target = File(dir, "$base.png")
            val part = File(dir, "$base.png.part")
            val ok = runCatching { part.outputStream().use { crop.compress(Bitmap.CompressFormat.PNG, 100, it) }; part.renameTo(target) }.getOrDefault(false)
            crop.recycle()
            if (!ok) part.delete()
            return target.takeIf { ok }
        } finally {
            bitmap.recycle()
        }
    }

    private fun onDisk(dir: File, base: String): File? =
        IMAGES.firstNotNullOfOrNull { ext -> File(dir, "$base.$ext").takeIf { it.isFile } }

    /** Juegos ya buscados sin suerte, para no volver a gastar red en ellos hasta pasado un tiempo. */
    private class Misses(context: Context) {
        private val file = File(context.filesDir, "label-misses.tsv")
        private val map = HashMap<String, Pair<String, Long>>()
        private var changed = false

        init {
            runCatching {
                file.forEachLine { line ->
                    val p = line.split('\t')
                    if (p.size == 3) map[p[0]] = p[1] to (p[2].toLongOrNull() ?: 0L)
                }
            }
        }

        /** El archivo, si se preguntó a ScreenScraper y qué se buscaba: con cuenta nueva o recursos nuevos se repite. */
        private fun stamp(file: File, ss: Boolean, wanted: Set<MediaKind>) =
            "${file.length()}:${file.lastModified()}:${if (ss) 1 else 0}:${wanted.sumOf { 1 shl it.ordinal }}"

        fun skip(key: String, file: File, ss: Boolean, wanted: Set<MediaKind>): Boolean {
            val (was, at) = map[key] ?: return false
            if (System.currentTimeMillis() - at >= RETRY_MS) return false
            val parts = was.split(':')
            if (parts.size < 4 || parts[0] != file.length().toString() || parts[1] != file.lastModified().toString()) return false
            val askedSs = parts[2] == "1"
            val mask = parts[3].toIntOrNull() ?: 0
            // Se repite si ahora hay cuenta y antes no, o si se piden recursos que entonces no se pidieron.
            return (askedSs || !ss) && wanted.all { mask and (1 shl it.ordinal) != 0 }
        }

        fun add(key: String, file: File, ss: Boolean, wanted: Set<MediaKind>) {
            map[key] = stamp(file, ss, wanted) to System.currentTimeMillis()
            changed = true
        }

        fun save() {
            if (!changed) return
            runCatching { file.writeText(map.entries.joinToString("") { "${it.key}\t${it.value.first}\t${it.value.second}\n" }) }
        }
    }

    companion object {
        private const val PAUSE_MS = 30L * 60 * 1000
        private const val RETRY_MS = 14L * 24 * 60 * 60 * 1000

        /** Recursos que lee la biblioteca al escanear: si llega alguno, se vuelve a leer. */
        val LIBRARY_KINDS = setOf(MediaKind.Cover, MediaKind.Physical, MediaKind.Video)

        /** Red comprobada y sin límite de datos (wifi o cable, no datos móviles). */
        fun freeNetwork(context: Context): Boolean = network(context)?.let {
            it.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) && it.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        } == true

        /** Red comprobada, sea cual sea: para lo pedido a mano. */
        fun anyNetwork(context: Context): Boolean = network(context)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true

        private fun network(context: Context): NetworkCapabilities? {
            val manager = context.getSystemService(ConnectivityManager::class.java) ?: return null
            return runCatching { manager.getNetworkCapabilities(manager.activeNetwork) }.getOrNull()
        }
    }
}
