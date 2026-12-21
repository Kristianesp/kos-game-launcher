package com.kos.app

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.storage.StorageManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.util.Collections

/** Lo que pasa con el APK subido desde la web. La web solo ve esto; se decide en la tele. */
enum class ApkState(val key: String) {
    None("none"), Waiting("waiting"), Installing("installing"), Installed("installed"), Rejected("rejected"), Failed("failed"), Invalid("invalid"), Incompatible("incompatible"),
}

/** APK subido, ya comprobado: lo que se enseña en la tele antes de instalarlo. */
class ApkOffer(val file: File, val label: String, val pkg: String, val version: String)

// Los ports con sus datos dentro pasan de 1 GB.
private const val MAX_APK = 4L * 1024 * 1024 * 1024
private const val MAX_LOGIN = 64L

/** Margen de espacio libre que se deja al subir: no se llena la memoria hasta el último byte. */
private const val SPARE = 32L * 1024 * 1024

/** Puertos que se prueban en orden; si están ocupados, cualquiera libre. */
private val PORTS = listOf(8080, 8888, 0)

/**
 * Panel web de K'Os: servidor en la red local con su PIN, sus rutas y el APK pendiente. Vive solo mientras su
 * pantalla está abierta: [start] al abrirla y [stop] al cerrarla, al tapar K'Os o al apagar la pantalla.
 */
class WebPanel(context: Context) {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val gate = PinGate()
    private var server: MiniHttpServer? = null
    @Volatile private var ip = ""
    @Volatile private var port = 0

    /** Entre [start] y [stop]. */
    @Volatile private var open = false

    /** Sigue a la red mientras está abierto: si cambia la dirección, el servidor pasa a la nueva. */
    private var watch: ConnectivityManager.NetworkCallback? = null

    /** Dirección que se enseña (http://ip:puerto) y PIN; [problem], por qué no arrancó. */
    var address by mutableStateOf<String?>(null)
        private set
    var pin by mutableStateOf("")
        private set
    var problem by mutableStateOf<S?>(null)
        private set

    /** Enlace del QR: la dirección con el PIN en el fragmento. Cambia con la dirección (otra red) o con el PIN (tras 5 fallos). */
    val link: String? get() = address?.let { panelLink(ip, port, pin) }

    /** APK esperando la confirmación en la tele, y el estado que ve la web. */
    var offer by mutableStateOf<ApkOffer?>(null)
        private set
    @Volatile var apkState = ApkState.None
        private set

    /** Se ha subido o borrado algún juego: la biblioteca se vuelve a leer al cerrar. */
    @Volatile var changed = false
        private set

    /** Se han importado ajustes: K'Os solo los lee al arrancar, así que se aplican la próxima vez que se abra (o si quien cierra el panel recarga). */
    @Volatile var settingsChanged = false
        private set

    /** El instalador del sistema, abierto desde aquí tras confirmar en la tele, tapa K'Os: no es salir. */
    @Volatile var installerOpen = false

    /** Archivos que se están recibiendo, para no escribir dos veces el mismo a la vez. */
    private val busy = Collections.synchronizedSet(HashSet<String>())

    fun start() {
        open = true
        gate.onPin = { fresh -> main.post { pin = fresh } }
        bind()
        // Otra wifi, IP renovada, cable fuera o red que vuelve: sin esto se enseñaría una dirección muerta.
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = rebind()
            override fun onLost(network: Network) = rebind()
            override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) = rebind()
        }
        val manager = app.getSystemService(ConnectivityManager::class.java)
        if (manager != null && runCatching { manager.registerDefaultNetworkCallback(callback, main) }.isSuccess) watch = callback
    }

    /** La red ha cambiado (en el hilo principal): si la dirección ya no es la del servidor, se vuelve a abrir en la nueva. */
    private fun rebind() {
        if (!open) return
        val local = localAddress(app)
        if (server != null && local?.hostAddress == ip) return
        server?.stop()
        server = null
        address = null
        bind()
    }

    /** Arranca el servidor en la dirección local actual, en el primer puerto libre. */
    private fun bind() {
        val local = localAddress(app)
        if (local == null) { problem = S.WEB_NO_NETWORK; return }
        for (p in PORTS) {
            val s = MiniHttpServer(local, p, ::route)
            try {
                s.start()
            } catch (e: Exception) {
                s.stop()
                continue
            }
            server = s
            ip = local.hostAddress ?: ""
            port = s.boundPort
            address = "http://$ip:$port"
            pin = gate.pin
            problem = null
            current = this
            return
        }
        problem = S.WEB_FAILED
    }

    fun stop() {
        open = false
        watch?.let { cb -> runCatching { app.getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(cb) } }
        watch = null
        server?.stop()
        server = null
        gate.logout()
        if (current === this) current = null
        offer?.file?.delete()
        offer = null
        File(app.cacheDir, APK_PART).delete()
    }

    // --- Rutas ---

    private fun route(req: HttpRequest): HttpResponse {
        if (!hostAllowed(req.header("host"), ip, port)) return status(421)
        val cookie = cookieValue(req.header("cookie"), COOKIE)
        // Página de entrada y lo suyo: sin sesión.
        when (req.path) {
            "/", "/index.html" -> return if (req.method == "GET") asset("index.html", "text/html; charset=utf-8") else status(405)
            "/app.js" -> return if (req.method == "GET") asset("app.js", "text/javascript; charset=utf-8") else status(405)
            "/app.css" -> return if (req.method == "GET") asset("app.css", "text/css; charset=utf-8") else status(405)
            "/api/i18n" -> return if (req.method == "GET") json(webStrings()) else status(405)
            "/api/login" -> return if (req.method == "POST") login(req) else status(405)
        }
        if (!req.path.startsWith("/api/")) return status(404)
        apiDenied(req, gate, ip, port)?.let { return status(it) }
        return try {
            when (req.method to req.path) {
                "GET" to "/api/session" -> json(JSONObject().put("csrf", gate.csrfOf(cookie)))
                "POST" to "/api/logout" -> { gate.logout(); HttpResponse(204, headers = mapOf("Set-Cookie" to "$COOKIE=; HttpOnly; SameSite=Strict; Path=/; Max-Age=0")) }
                "GET" to "/api/storage" -> json(storage())
                "GET" to "/api/systems" -> json(systems())
                "GET" to "/api/games" -> games(req)
                "PUT" to "/api/games" -> uploadGame(req)
                "DELETE" to "/api/games" -> deleteGame(req)
                "GET" to "/api/bios" -> json(listing(listOf(biosDir())))
                "PUT" to "/api/bios" -> biosDir().let { dir -> dir.mkdirs(); receive(dir, req) }
                "DELETE" to "/api/bios" -> delete(biosDir(), req.query["name"])
                "GET" to "/api/apk" -> json(apkJson())
                "PUT" to "/api/apk" -> uploadApk(req)
                "GET" to "/api/apps" -> json(apps())
                "DELETE" to "/api/apps" -> uninstall(req)
                "GET" to "/api/settings" -> exportSettings()
                "PUT" to "/api/settings" -> importSettings(req)
                else -> status(if (req.path in ROUTES) 405 else 404)
            }
        } catch (e: HttpError) {
            status(e.status)
        }
    }

    private fun login(req: HttpRequest): HttpResponse {
        if (!originAllowed(req.header("origin"), ip, port)) return status(403)
        if (req.length > MAX_LOGIN) return status(413)
        val tried = req.body.readBytes().toString(Charsets.UTF_8).trim()
        return when (val result = gate.login(tried)) {
            is Login.Ok -> HttpResponse(
                200, body = JSONObject().put("csrf", result.csrf).toString().toByteArray(),
                headers = mapOf("Set-Cookie" to "$COOKIE=${result.token}; HttpOnly; SameSite=Strict; Path=/"),
            )
            is Login.Wrong -> HttpResponse(401, body = JSONObject().put("error", "pin").put("left", result.left).toString().toByteArray())
            // Sin esperar en el hilo: el bloqueo de PinGate ya limita el ritmo, y un hilo dormido es uno menos libre.
            is Login.Locked -> HttpResponse(429, body = JSONObject().put("error", "locked").put("wait", result.waitMs).toString().toByteArray())
        }
    }

    // --- Espacio y sistemas ---

    private fun storage(): JSONArray {
        val out = JSONArray()
        val manager = app.getSystemService(StorageManager::class.java)
        storageRoots(app).forEachIndexed { i, root ->
            val name = if (i == 0) null else runCatching { manager?.getStorageVolume(root)?.getDescription(app) }.getOrNull()
            out.put(JSONObject().put("name", name ?: if (i == 0) "" else root.name).put("internal", i == 0).put("free", root.usableSpace).put("total", root.totalSpace))
        }
        return out
    }

    /** Carpetas «roms» de cada memoria, como las busca [scanLibrary]. */
    private fun romDirs(): List<File> = storageRoots(app).flatMap { root ->
        root.listFiles { f -> f.name.equals("roms", ignoreCase = true) && f.isDirectory }.orEmpty().toList()
    }

    /** Carpetas del sistema [id] dentro de las «roms». */
    private fun systemDirs(id: String): List<File> = romDirs().flatMap { dir ->
        dir.listFiles { f -> f.name.equals(id, ignoreCase = true) && f.isDirectory }.orEmpty().toList()
    }

    /** Archivos que se ven en [dirs] (no ocultos, no carpetas). */
    private fun files(dir: File): List<File> = dir.listFiles { f -> !f.name.startsWith(".") && f.isFile }.orEmpty().sortedBy { it.name.lowercase() }

    private fun systems(): JSONArray {
        val out = JSONArray()
        for (def in SYSTEMS) {
            val all = systemDirs(def.id).flatMap(::files)
            out.put(JSONObject().put("id", def.id).put("name", def.name).put("games", all.size).put("bytes", all.sumOf { it.length() }))
        }
        return out
    }

    /** El sistema del parámetro, si es uno conocido; si no, nada. */
    private fun system(req: HttpRequest): SystemDef = SYSTEMS.firstOrNull { it.id == req.query["system"] } ?: throw HttpError(400, "system")

    private fun listing(dirs: List<File>): JSONArray {
        val out = JSONArray()
        dirs.forEachIndexed { i, dir -> for (f in files(dir)) out.put(JSONObject().put("name", f.name).put("size", f.length()).put("dir", i)) }
        return out
    }

    private fun games(req: HttpRequest): HttpResponse = json(listing(systemDirs(system(req).id)))

    /** Carpeta donde se suben los juegos de [def]: la suya, o se crea dentro de la carpeta ROMs (o de <interno>/ROMs). */
    private fun uploadDir(def: SystemDef): File {
        systemDirs(def.id).firstOrNull()?.let { return it }
        val roms = romDirs().firstOrNull() ?: File(storageRoots(app).firstOrNull() ?: throw HttpError(500), "ROMs")
        val dir = File(roms, def.id)
        if (!dir.isDirectory && !dir.mkdirs()) throw HttpError(500, "mkdir")
        return dir
    }

    private fun uploadGame(req: HttpRequest): HttpResponse {
        val def = system(req)
        return receive(uploadDir(def), req).also { if (it.status == 201) changed = true }
    }

    private fun deleteGame(req: HttpRequest): HttpResponse {
        val dirs = systemDirs(system(req).id)
        val dir = req.query["dir"]?.toIntOrNull()?.let { dirs.getOrNull(it) } ?: throw HttpError(400, "dir")
        return delete(dir, req.query["name"]).also { if (it.status == 204) changed = true }
    }

    private fun biosDir(): File = File(storageRoots(app).firstOrNull() ?: throw HttpError(500), "RetroArch/system")

    /** Borra el archivo [name] de [dir]: solo un archivo, hijo directo de esa carpeta. */
    private fun delete(dir: File, name: String?): HttpResponse {
        val file = childOf(dir, name ?: "") ?: throw HttpError(400, "name")
        if (!file.isFile) return status(404)
        return if (file.delete()) status(204) else status(500)
    }

    /**
     * Recibe el cuerpo como el archivo [HttpRequest.query] «name» dentro de [dir], en streaming: primero a un
     * parcial oculto y, completo, se renombra. Si se corta, el parcial se borra. No pisa lo que ya exista.
     */
    private fun receive(dir: File, req: HttpRequest): HttpResponse {
        val target = childOf(dir, req.query["name"] ?: "") ?: throw HttpError(400, "name")
        if (req.header("content-length") == null) return status(411)
        if (target.exists()) return status(409)
        if (dir.usableSpace < req.length + SPARE) return status(507)
        val part = File(dir, ".${target.name}.part")
        if (!busy.add(target.path)) return status(409)
        try {
            if (!copy(req.body, part, req.length)) return status(400)
            // Panel cerrado mientras llegaba: no se deja nada escrito.
            if (!open) return status(503)
            if (target.exists() || !part.renameTo(target)) return status(409)
            return status(201)
        } finally {
            part.delete()
            busy.remove(target.path)
        }
    }

    /** Copia exactamente [length] bytes de [input] a [to]; false si llegan menos (conexión cortada). */
    private fun copy(input: InputStream, to: File, length: Long): Boolean {
        var done = 0L
        try {
            to.outputStream().use { out ->
                val buffer = ByteArray(64 * 1024)
                while (done < length) {
                    val n = input.read(buffer, 0, minOf(buffer.size.toLong(), length - done).toInt())
                    if (n < 0) break
                    out.write(buffer, 0, n)
                    done += n
                }
            }
        } catch (e: IOException) {
            return false
        }
        return done == length
    }

    // --- APK ---

    private fun apkJson(): JSONObject = JSONObject().put("state", apkState.key).apply {
        offer?.let { put("label", it.label).put("package", it.pkg).put("version", it.version) }
    }

    private fun uploadApk(req: HttpRequest): HttpResponse {
        if (req.header("content-length") == null) return status(411)
        if (req.length > MAX_APK) return status(413)
        synchronized(this) {
            if (offer != null || apkState == ApkState.Waiting || apkState == ApkState.Installing || !busy.add(APK_PART)) return status(409)
        }
        val part = File(app.cacheDir, APK_PART)
        try {
            // El instalador hace su propia copia: hace falta sitio para las dos.
            if (app.cacheDir.usableSpace < req.length * 2 + SPARE) return status(507)
            if (!copy(req.body, part, req.length)) return status(400)
            val apk = File(app.cacheDir, "web-${System.nanoTime()}.apk")
            if (!part.renameTo(apk)) return status(500)
            val info = runCatching { app.packageManager.getPackageArchiveInfo(apk.path, 0) }.getOrNull()
            val ai = info?.applicationInfo
            if (info == null || ai == null) {
                apk.delete()
                apkState = ApkState.Invalid
                return HttpResponse(422, body = apkJson().toString().toByteArray())
            }
            // Hecha para otro procesador (solo 64 bits en una tele de 32): se dice ya, sin llegar al instalador.
            if (!abiFits(apkAbis(apk), Build.SUPPORTED_ABIS.toList())) {
                apk.delete()
                apkState = ApkState.Incompatible
                return HttpResponse(422, body = apkJson().toString().toByteArray())
            }
            ai.sourceDir = apk.path
            ai.publicSourceDir = apk.path
            val label = runCatching { ai.loadLabel(app.packageManager).toString() }.getOrNull()?.take(80) ?: info.packageName
            @Suppress("DEPRECATION")
            val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
            val version = listOfNotNull(info.versionName?.take(40), "($code)").joinToString(" ")
            val fresh = ApkOffer(apk, label, info.packageName, version)
            apkState = ApkState.Waiting
            main.post {
                if (server == null) { apk.delete(); return@post }
                offer = fresh
                // Con la pantalla en reposo (descargando), la pregunta tiene que verse: se despierta.
                Dual.black = false
                Dual.wake++
            }
            return HttpResponse(202, body = JSONObject().put("state", "waiting").put("label", label).put("package", info.packageName).put("version", version).toString().toByteArray())
        } finally {
            part.delete()
            busy.remove(APK_PART)
        }
    }

    /** Dicho que no en la tele: el APK se borra. */
    fun reject() {
        offer?.file?.delete()
        offer = null
        apkState = ApkState.Rejected
    }

    /**
     * Dicho que sí en la tele: se entrega al instalador del sistema, como las actualizaciones ([commitUpdate]),
     * que vuelve a pedir confirmación. Nunca se instala sin ella.
     */
    fun accept() {
        val apk = offer ?: return
        offer = null
        apkState = ApkState.Installing
        Thread {
            try {
                val installer = app.packageManager.packageInstaller
                val id = installer.createSession(PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL))
                installer.openSession(id).use { session ->
                    session.openWrite("app.apk", 0, apk.file.length()).use { output ->
                        apk.file.inputStream().use { it.copyTo(output) }
                        session.fsync(output)
                    }
                    val status = PendingIntent.getBroadcast(
                        app, id, Intent(app, WebPanelReceiver::class.java),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                    )
                    session.commit(status.intentSender)
                }
            } catch (e: Exception) {
                apkState = ApkState.Failed
            } finally {
                apk.file.delete()
            }
        }.start()
    }

    /** Respuesta del instalador del sistema. */
    internal fun installed(status: Int) {
        apkState = when (status) {
            PackageInstaller.STATUS_SUCCESS -> ApkState.Installed
            PackageInstaller.STATUS_FAILURE_ABORTED -> ApkState.Rejected
            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> ApkState.Incompatible
            else -> ApkState.Failed
        }
    }

    /** Apps que se abren a mano (las del lanzador de la consola o de la tele), por nombre. Solo se enseñan. */
    private fun apps(): JSONArray {
        val pm = app.packageManager
        val rows = backgroundApps(app).mapNotNull { pkg ->
            val info = runCatching { pm.getPackageInfo(pkg, 0) }.getOrNull() ?: return@mapNotNull null
            val ai = info.applicationInfo ?: return@mapNotNull null
            val size = (listOf(ai.sourceDir) + ai.splitSourceDirs.orEmpty()).sumOf { runCatching { File(it).length() }.getOrDefault(0L) }
            JSONObject().put("name", ai.loadLabel(pm).toString().take(80)).put("package", pkg).put("version", info.versionName?.take(40) ?: "").put("size", size)
                .put("removable", removable(ai))
        }
        return JSONArray(rows.sortedBy { it.getString("name").lowercase() })
    }

    /** Las que puso el usuario: las del sistema no se desinstalan desde aquí. */
    private fun removable(ai: android.content.pm.ApplicationInfo) = ai.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM == 0

    /**
     * Pide al sistema desinstalar una app de la lista. Como al instalar, es el aparato quien confirma: el
     * sistema enseña su pregunta y sin el sí en el mando no se quita nada.
     */
    private fun uninstall(req: HttpRequest): HttpResponse {
        val pkg = req.query["package"] ?: throw HttpError(400, "package")
        if (pkg !in backgroundApps(app)) return status(404)
        val ai = runCatching { app.packageManager.getApplicationInfo(pkg, 0) }.getOrNull() ?: return status(404)
        if (!removable(ai)) return status(403)
        val answer = PendingIntent.getBroadcast(
            app, pkg.hashCode(), Intent(app, WebPanelReceiver::class.java).setAction(WebPanelReceiver.UNINSTALL),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
        return runCatching { app.packageManager.packageInstaller.uninstall(pkg, answer.intentSender) }.fold({ status(202) }, { status(500) })
    }

    // --- Ajustes ---

    private fun prefs() = app.getSharedPreferences("kos", Context.MODE_PRIVATE)

    /** Los ajustes que pueden viajar a otro aparato, como archivo para descargar. Nada de PIN, cuentas, rutas ni historial: ver [exportable]. */
    private fun exportSettings(): HttpResponse = HttpResponse(
        200, body = backupJson(exportable(prefs().all)).toByteArray(Charsets.UTF_8),
        headers = mapOf("Content-Disposition" to "attachment; filename=\"kos-settings.json\""),
    )

    /**
     * Importa un archivo de ajustes del mismo panel (misma sesión y mismo token anti-CSRF que el resto de escrituras).
     * Se revisa entero antes de tocar nada ([readBackup]): si algo no cuadra, no se aplica nada a medias.
     */
    private fun importSettings(req: HttpRequest): HttpResponse {
        if (req.header("content-length") == null) return status(411)
        if (req.length > MAX_BACKUP) return status(413)
        val bytes = req.body.readBytes()
        if (bytes.size.toLong() != req.length) return status(400)
        return when (val check = readBackup(bytes.toString(Charsets.UTF_8))) {
            is BackupCheck.Bad -> HttpResponse(422, body = JSONObject().put("error", check.why.code).toString().toByteArray())
            is BackupCheck.Ok -> {
                // Panel cerrado mientras llegaba: no se deja nada escrito.
                if (!open) return status(503)
                if (!applyBackup(prefs(), check.values)) return status(500)
                settingsChanged = true
                json(JSONObject().put("applied", check.values.size).put("skipped", check.skipped))
            }
        }
    }

    // --- Respuestas ---

    private fun status(code: Int) = HttpResponse(code)

    private fun json(body: Any) = HttpResponse(200, body = body.toString().toByteArray(Charsets.UTF_8))

    private fun asset(name: String, type: String): HttpResponse =
        HttpResponse(200, type, app.assets.open("web/$name").use { it.readBytes() })

    /** Textos de la página, en el idioma de K'Os. */
    private fun webStrings(): JSONObject = JSONObject().apply { for ((key, s) in WEB_STRINGS) put(key, s.s) }

    companion object {
        /** El panel abierto ahora, para la respuesta del instalador. */
        @Volatile var current: WebPanel? = null
        private const val APK_PART = "web.apk.part"
        private val ROUTES = setOf("/api/session", "/api/logout", "/api/storage", "/api/systems", "/api/games", "/api/bios", "/api/apk", "/api/apps", "/api/settings")
    }
}

/** Procesadores para los que un APK trae bibliotecas nativas (sus carpetas lib/<abi>/); vacío si no trae ninguna. */
fun apkAbis(apk: File): Set<String> = runCatching {
    java.util.zip.ZipFile(apk).use { zip ->
        zip.entries().asSequence().map { it.name.split('/') }.filter { it.size == 3 && it[0] == "lib" }.map { it[1] }.toSet()
    }
}.getOrDefault(emptySet())

/** Un APK sin bibliotecas nativas vale en cualquier aparato; con ellas, alguna ha de ser de las del aparato. */
fun abiFits(apk: Set<String>, device: List<String>): Boolean = apk.isEmpty() || apk.any { it in device }

/**
 * Dirección IPv4 de la red local activa (wifi o cable); null si no hay. El servidor escucha solo en ella.
 */
fun localAddress(context: Context): InetAddress? {
    val manager = context.getSystemService(ConnectivityManager::class.java) ?: return null
    val network = manager.activeNetwork ?: return null
    val caps = manager.getNetworkCapabilities(network) ?: return null
    if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) && !caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return null
    return manager.getLinkProperties(network)?.linkAddresses?.map { it.address }
        ?.firstOrNull { it is Inet4Address && it.isSiteLocalAddress && !it.isLoopbackAddress }
}

/** Respuesta del instalador a una app del panel web. No es exportado: solo le llega el aviso del sistema. */
class WebPanelReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            @Suppress("DEPRECATION")
            val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
            WebPanel.current?.installerOpen = true
            runCatching { context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure { if (intent.action != UNINSTALL) WebPanel.current?.installed(PackageInstaller.STATUS_FAILURE) }
            return
        }
        // El resultado de una desinstalación no es el de un APK enviado: la página vuelve a pedir la lista.
        if (intent.action != UNINSTALL) WebPanel.current?.installed(status)
    }

    companion object {
        const val UNINSTALL = "com.kos.app.web.UNINSTALL"
    }
}

/** Textos de la página web, por la clave que usa su JS. */
private val WEB_STRINGS = linkedMapOf(
    "title" to S.WEB_PANEL, "pinAsk" to S.WEB_PIN_ASK, "enter" to S.WEB_ENTER, "pinWrong" to S.WEB_PIN_WRONG, "pinLocked" to S.WEB_PIN_LOCKED,
    "space" to S.WEB_SPACE, "internal" to S.WEB_INTERNAL, "freeOf" to S.WEB_FREE_OF, "systems" to S.WEB_SYSTEMS, "games" to S.WEB_GAMES,
    "noGames" to S.WEB_NO_GAMES, "upload" to S.WEB_UPLOAD, "delete" to S.WEB_DELETE, "deleteSure" to S.WEB_DELETE_SURE, "back" to S.WEB_BACK,
    "bios" to S.WEB_BIOS, "app" to S.WEB_APP, "appHelp" to S.WEB_APP_HELP, "waiting" to S.WEB_APK_WAITING, "installing" to S.WEB_APK_INSTALLING,
    "installed" to S.WEB_APK_INSTALLED, "rejected" to S.WEB_APK_REJECTED, "failed" to S.WEB_APK_FAILED, "invalid" to S.WEB_APK_INVALID, "incompatible" to S.WEB_APK_INCOMPATIBLE, "appsInstalled" to S.WEB_APPS_INSTALLED, "uninstall" to S.WEB_UNINSTALL, "uninstallSure" to S.WEB_UNINSTALL_SURE, "uninstallAsked" to S.WEB_UNINSTALL_ASKED,
    "exists" to S.WEB_EXISTS, "noSpace" to S.WEB_NO_SPACE, "tooBig" to S.WEB_TOO_BIG, "error" to S.WEB_ERROR, "logout" to S.WEB_LOGOUT, "expired" to S.WEB_EXPIRED,
    "plain" to S.WEB_PLAIN, "done" to S.WEB_DONE,
    "backupTab" to S.WEB_BACKUP_TAB, "backupHelp" to S.WEB_BACKUP_HELP, "backupExport" to S.WEB_BACKUP_EXPORT, "backupImport" to S.WEB_BACKUP_IMPORT,
    "backupSure" to S.WEB_BACKUP_SURE, "backupExported" to S.WEB_BACKUP_EXPORTED, "backupImported" to S.WEB_BACKUP_IMPORTED,
    "backupBad" to S.WEB_BACKUP_BAD, "backupVersion" to S.WEB_BACKUP_VERSION,
)
