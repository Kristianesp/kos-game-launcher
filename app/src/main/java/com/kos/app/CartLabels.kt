package com.kos.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.SystemClock
import androidx.compose.runtime.mutableStateMapOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Etiquetas reales de los cartuchos (el escaneo de la pegatina) y logos para el hueco del título,
 * bajados por K'Os a su propia carpeta. No tocan nada del usuario: carátulas, etiquetas elegidas a
 * mano y medios de ES-DE siguen donde estaban y mandan sobre estas.
 */
object CartLabels {
    /** Etiquetas bajadas: «sistema/nombre del archivo sin extensión» -> imagen. */
    val images = mutableStateMapOf<String, File>()

    /** Logos bajados para el hueco del título, con la misma clave. */
    val logos = mutableStateMapOf<String, File>()

    fun key(systemId: String, game: Game) = "$systemId/${game.file.nameWithoutExtension}"

    fun labelsDir(context: Context, systemId: String) = File(context.getExternalFilesDir("cartlabels"), systemId)
    fun logosDir(context: Context, systemId: String) = File(context.getExternalFilesDir("cartlogos"), systemId)

    /** Lee lo ya bajado de [systems]. Mira el disco: fuera del hilo de la interfaz; devuelve lo leído. */
    fun read(context: Context, systems: List<GameSystem>): Pair<Map<String, File>, Map<String, File>> {
        val labels = HashMap<String, File>()
        val logos = HashMap<String, File>()
        for (system in systems) {
            val id = system.def.id
            labelsDir(context, id).listFiles()?.forEach { if (!it.name.endsWith(".part")) labels["$id/${it.nameWithoutExtension}"] = it }
            logosDir(context, id).listFiles()?.forEach { if (!it.name.endsWith(".part")) logos["$id/${it.nameWithoutExtension}"] = it }
        }
        return labels to logos
    }
}

/**
 * Busca, con K'Os delante, las etiquetas que faltan: primero los juegos del sistema que se está
 * viendo, desde el elegido hacia fuera. Solo con red sin límite de datos y sin un juego abierto; se
 * para al tapar K'Os y no deja nada corriendo. Lo que no se encuentra no se vuelve a pedir en dos semanas.
 */
class LabelWorker(private val context: Context) {
    private var job: Job? = null
    private var lastRun = 0L

    /** Hay una búsqueda en marcha. */
    val running get() = job?.isActive == true

    /** Se para la búsqueda; la nueva espera a que acabe del todo la anterior, que puede seguir en una descarga. */
    fun stop() {
        job?.cancel()
    }

    /** Toca buscar: no hay otra en marcha y, salvo [force], hace rato de la última. Barato: se mira antes de montar la lista. */
    fun due(force: Boolean): Boolean =
        !running && (force || lastRun == 0L || SystemClock.elapsedRealtime() - lastRun >= PAUSE_MS)

    /**
     * Empieza a buscar si toca. [order] son los juegos en el orden en que se buscan. [force]: la
     * biblioteca ha cambiado, aunque se buscara hace poco. Cada etiqueta o logo nuevo aparece en
     * [CartLabels] según llega; [done], en el hilo de la interfaz, dice cuántas etiquetas nuevas hay.
     */
    fun start(
        scope: CoroutineScope, order: List<Pair<SystemDef, Game>>, force: Boolean, done: (Int) -> Unit,
    ) {
        if (!due(force)) return
        val account = screenScraperAccount(context)
        // Sin red sin límite solo se puede sacar la etiqueta de los cartuchos de PICO-8, que va dentro del archivo.
        val network = freeNetwork(context)
        val todo = if (network) order else order.filter { it.first.id == "pico8" }
        if (todo.isEmpty()) return
        lastRun = SystemClock.elapsedRealtime()
        val previous = job
        job = scope.launch(Dispatchers.IO) {
            previous?.join()
            val misses = Misses(context)
            var ssStopped = false
            var offline = 0
            var labels = 0
            try {
                for ((def, game) in todo) {
                    ensureActive()
                    if (Session.inGame || offline >= 3) break
                    val key = CartLabels.key(def.id, game)
                    // Ya en disco (copiada de otra consola, por ejemplo) pero sin leer: se usa sin pedir nada.
                    val base = game.file.nameWithoutExtension
                    val labelHere = if (key in CartLabels.images) null else onDisk(CartLabels.labelsDir(context, def.id), base)
                    val logoHere = if (key in CartLabels.logos) null else onDisk(CartLabels.logosDir(context, def.id), base)
                    if (labelHere != null || logoHere != null) withContext(Dispatchers.Main) {
                        labelHere?.let { CartLabels.images[key] = it }
                        logoHere?.let { CartLabels.logos[key] = it }
                    }
                    val wantsLabel = key !in CartLabels.images
                    val wantsLogo = hasTitleSlot(def) && key !in CartLabels.logos
                    val useSs = account != null && !ssStopped && screenScraperCovers(def)
                    // Sin cuenta solo hay logos de libretro (con la lista No-Intro) y la etiqueta de PICO-8.
                    val possible = def.id == "pico8" || useSs || wantsLogo && NoIntroDat.covers(def.id) && libretroName(def.id) != null
                    if (!wantsLabel && !wantsLogo || !possible) continue
                    if (misses.skip(key, game.file, useSs)) continue
                    val result = try {
                        fetch(def, game, wantsLabel, wantsLogo, if (useSs) account else null)
                    } catch (e: java.io.IOException) {
                        Outcome(offline = true)
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Outcome()
                    }
                    if (result.stop) ssStopped = true
                    if (result.label) labels++
                    if (result.labelFile != null || result.logoFile != null) withContext(Dispatchers.Main) {
                        result.labelFile?.let { CartLabels.images[key] = it }
                        result.logoFile?.let { CartLabels.logos[key] = it }
                    }
                    if (result.offline) { offline++; continue }
                    offline = 0
                    if (!result.stop && (wantsLabel && !result.label || wantsLogo && !result.logo)) misses.add(key, game.file, useSs)
                }
            } finally {
                // También si se corta al tapar K'Os: lo ya buscado no se vuelve a pedir.
                misses.save()
                NoIntroDat.release()
            }
            withContext(Dispatchers.Main) { done(labels) }
        }
    }

    private fun onDisk(dir: File, base: String): File? =
        IMAGES.firstNotNullOfOrNull { ext -> File(dir, "$base.$ext").takeIf { it.isFile } }

    private class Outcome(
        val label: Boolean = false, val logo: Boolean = false, val labelFile: File? = null, val logoFile: File? = null,
        val offline: Boolean = false, val stop: Boolean = false,
    )

    private suspend fun fetch(def: SystemDef, game: Game, wantsLabel: Boolean, wantsLogo: Boolean, account: ScreenScraperAccount?): Outcome {
        val base = game.file.nameWithoutExtension
        val labelDir = CartLabels.labelsDir(context, def.id).apply { mkdirs() }
        // PICO-8: la etiqueta va dentro del propio cartucho .p8.png, en el cuadrado de 128 × 128 que empieza en (16, 24).
        if (def.id == "pico8") {
            if (!game.file.name.lowercase().endsWith(".png")) return Outcome()
            val bitmap = BitmapFactory.decodeFile(game.file.path) ?: return Outcome()
            if (bitmap.width < 144 || bitmap.height < 152) return Outcome()
            val target = File(labelDir, "$base.png")
            val crop = Bitmap.createBitmap(bitmap, 16, 24, 128, 128)
            val saved = save(target) { out -> crop.compress(Bitmap.CompressFormat.PNG, 100, out) }
            crop.recycle(); bitmap.recycle()
            return if (saved) Outcome(label = true, labelFile = target) else Outcome()
        }
        if (!freeNetwork(context)) return Outcome(offline = true)

        // Quién es el juego: por su CRC32 en la lista No-Intro; si no, por su nombre. El CRC sirve
        // también a ScreenScraper aunque no haya lista.
        val dat = if (NoIntroDat.covers(def.id)) NoIntroDat.of(context, def.id) else null
        // Lista que no se ha podido bajar: es la red, no el juego; se vuelve a probar otro día.
        if (NoIntroDat.covers(def.id) && dat == null) return Outcome(offline = true)
        currentCoroutineContext().ensureActive()
        val sums = if (dat != null || account != null) RomHash.of(context, game.file) else null
        currentCoroutineContext().ensureActive()
        val canonical = if (!wantsLogo || dat == null || libretroName(def.id) == null) null
        else sums?.let { dat.byCrc[it.crc] ?: it.bare?.let(dat.byCrc::get) } ?: dat.best(game.file.name)

        var logoFile: File? = null
        // El logo de libretro, por el nombre canónico, no gasta cuota de ScreenScraper.
        if (canonical != null) {
            val remote = libretroName(def.id)
            val target = File(CartLabels.logosDir(context, def.id).apply { mkdirs() }, "$base.png")
            if (remote != null && download(remote, canonical, target, "Named_Logos")) logoFile = target
        }
        if (account == null || !wantsLabel && logoFile != null) return Outcome(logo = logoFile != null, logoFile = logoFile)

        currentCoroutineContext().ensureActive()
        val (result, json) = screenScraperGame(account, def, game, sums?.crc)
        if (json == null) return Outcome(logo = logoFile != null, logoFile = logoFile, offline = result is ScrapeResult.Offline, stop = result is ScrapeResult.Stop)
        var labelFile: File? = null
        if (wantsLabel) runCatching { mediaUrl(json, LABEL_TYPES) }.getOrNull()?.let { url ->
            val (bytes, ext) = screenScraperImage(url) ?: return Outcome(logo = logoFile != null, logoFile = logoFile, offline = true)
            if (ext != null) {
                val target = File(labelDir, "$base.$ext")
                if (save(target) { it.write(bytes) }) labelFile = target
            }
        }
        if (wantsLogo && logoFile == null) runCatching { mediaUrl(json, LOGO_TYPES) }.getOrNull()?.let { url ->
            val (bytes, ext) = screenScraperImage(url) ?: return@let
            if (ext != null) {
                val target = File(CartLabels.logosDir(context, def.id).apply { mkdirs() }, "$base.$ext")
                if (save(target) { it.write(bytes) }) logoFile = target
            }
        }
        return Outcome(label = labelFile != null, logo = logoFile != null, labelFile = labelFile, logoFile = logoFile)
    }

    /** Escribe en un .part y lo renombra: nunca queda una imagen a medias. No pisa otra con distinta extensión. */
    private fun save(target: File, write: (java.io.OutputStream) -> Unit): Boolean {
        val part = File(target.path + ".part")
        return runCatching {
            part.outputStream().use(write)
            part.renameTo(target)
        }.getOrElse { part.delete(); false }
    }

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

        /** El archivo y si se preguntó a ScreenScraper: si después hay cuenta, se vuelve a buscar. */
        private fun stamp(file: File, ss: Boolean) = "${file.length()}:${file.lastModified()}:${if (ss) 1 else 0}"

        fun skip(key: String, file: File, ss: Boolean): Boolean {
            val (was, at) = map[key] ?: return false
            val fresh = System.currentTimeMillis() - at < RETRY_MS
            // Ya se buscó con ScreenScraper, o se busca igual que entonces: no se repite hasta que caduque.
            return fresh && (was == stamp(file, ss) || was == stamp(file, true))
        }

        fun add(key: String, file: File, ss: Boolean) {
            map[key] = stamp(file, ss) to System.currentTimeMillis()
            changed = true
        }

        fun save() {
            if (!changed) return
            runCatching { file.writeText(map.entries.joinToString("") { "${it.key}\t${it.value.first}\t${it.value.second}\n" }) }
        }
    }

    companion object {
        /** Entre una búsqueda y la siguiente, si nada ha cambiado. */
        private const val PAUSE_MS = 30L * 60 * 1000
        private const val RETRY_MS = 14L * 24 * 60 * 60 * 1000

        /** Escaneo de la pegatina; en los discos, la serigrafía del disco. */
        private val LABEL_TYPES = listOf("support-texture")
        private val LOGO_TYPES = listOf("wheel-hd", "wheel")

        /** Red comprobada y sin límite de datos (wifi o cable, no datos móviles). */
        fun freeNetwork(context: Context): Boolean {
            val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
            val caps = runCatching { manager.getNetworkCapabilities(manager.activeNetwork) }.getOrNull() ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        }
    }
}
