package com.kos.app

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.net.URLDecoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.Normalizer
import java.util.Random
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

// Servidor HTTP/1.1 mínimo del panel web y su lógica pura (sin Android): leer peticiones, sanear nombres, PIN y sesión.
// Una petición por conexión: cada respuesta cierra.

/** Límites de una petición: cabeceras, su número, la dirección pedida y el tiempo para llegar al cuerpo. */
internal const val MAX_HEAD = 16 * 1024
internal const val MAX_HEADERS = 64
internal const val MAX_TARGET = 4096
internal const val HEAD_MS = 10_000L

/** Error que se contesta tal cual con su código. */
class HttpError(val status: Int, message: String = "") : Exception(message)

/** Petición ya leída. Cabeceras con el nombre en minúsculas; el cuerpo, sin leer, en [body], que no pasa de [length]. */
class HttpRequest(
    val method: String,
    val path: String,
    val query: Map<String, String>,
    val headers: Map<String, String>,
    val length: Long,
    val body: InputStream,
) {
    fun header(name: String): String? = headers[name.lowercase()]
}

private val METHODS = setOf("GET", "POST", "PUT", "DELETE")
private val TOKEN = Regex("[!#$%&'*+.^_`|~0-9A-Za-z-]+")

/**
 * Lee la petición de [input] (que debe admitir leer byte a byte sin coste: un BufferedInputStream). Devuelve null si
 * la conexión se cierra sin mandar nada. Lanza [HttpError] si algo no cumple los límites o el formato.
 */
fun readRequest(input: InputStream, now: () -> Long = System::currentTimeMillis, maxHead: Int = MAX_HEAD): HttpRequest? {
    val start = now()
    val head = ByteArrayOutputStream()
    // Los últimos cuatro bytes leídos, para ver la línea vacía que cierra las cabeceras (CRLF CRLF, o LF LF).
    var last = 0
    while (true) {
        val b = input.read()
        if (b < 0) {
            if (head.size() == 0) return null
            throw HttpError(400, "truncated")
        }
        head.write(b)
        if (head.size() > maxHead) throw HttpError(431, "head")
        if (now() - start > HEAD_MS) throw HttpError(408, "slow")
        last = (last shl 8) or b
        if (last == 0x0D0A0D0A || last and 0xFFFF == 0x0A0A) break
    }
    val lines = head.toString(Charsets.ISO_8859_1.name()).split("\n").map { it.removeSuffix("\r") }.dropLastWhile { it.isEmpty() }
    if (lines.isEmpty()) throw HttpError(400, "empty")
    val parts = lines[0].split(' ')
    if (parts.size != 3) throw HttpError(400, "line")
    val (method, target, version) = parts
    if (version != "HTTP/1.1" && version != "HTTP/1.0") throw HttpError(505, "version")
    if (method !in METHODS) throw HttpError(405, "method")
    if (target.isEmpty() || target.length > MAX_TARGET || !target.startsWith("/") || target.any { it <= ' ' || it.code >= 0x7F }) throw HttpError(400, "target")
    if (lines.size - 1 > MAX_HEADERS) throw HttpError(431, "headers")
    val headers = HashMap<String, String>()
    for (line in lines.drop(1)) {
        val colon = line.indexOf(':')
        if (colon <= 0) throw HttpError(400, "header")
        val name = line.substring(0, colon)
        // Sin espacios antes de los dos puntos ni cabeceras partidas en varias líneas (obs-fold).
        if (!TOKEN.matches(name)) throw HttpError(400, "header")
        val value = line.substring(colon + 1).trim(' ', '\t')
        if (value.any { it.code < 0x20 && it != '\t' || it.code == 0x7F }) throw HttpError(400, "header")
        val key = name.lowercase()
        // Duplicadas que importan: ambigüedad que algún intermediario podría leer de otra forma.
        if (key in headers && key in setOf("host", "content-length", "cookie", "transfer-encoding", "x-kos-token")) throw HttpError(400, "duplicate")
        headers[key] = value
    }
    if (headers["transfer-encoding"] != null) throw HttpError(501, "chunked")
    val length = headers["content-length"]?.let { if (it.isEmpty() || it.length > 15 || !it.all(Char::isDigit)) throw HttpError(400, "length") else it.toLong() } ?: 0L
    val q = target.indexOf('?')
    val path = if (q < 0) target else target.substring(0, q)
    if ('#' in target) throw HttpError(400, "target")
    val query = if (q < 0) emptyMap() else parseQuery(target.substring(q + 1))
    return HttpRequest(method, path, query, headers, length, Bounded(input, length))
}

/** Parámetros de la dirección. Repetidos o mal codificados: error, no se adivina cuál vale. */
fun parseQuery(raw: String): Map<String, String> {
    val out = LinkedHashMap<String, String>()
    if (raw.isEmpty()) return out
    for (pair in raw.split('&')) {
        if (pair.isEmpty()) continue
        val eq = pair.indexOf('=')
        val key = decode(if (eq < 0) pair else pair.substring(0, eq))
        val value = if (eq < 0) "" else decode(pair.substring(eq + 1))
        if (key in out) throw HttpError(400, "query")
        out[key] = value
    }
    return out
}

private fun decode(s: String): String = try {
    URLDecoder.decode(s, "UTF-8")
} catch (e: IllegalArgumentException) {
    throw HttpError(400, "query")
}

/** Cuerpo de la petición: no deja leer más allá de lo anunciado, que ya es de la siguiente (o basura). */
private class Bounded(input: InputStream, private var left: Long) : FilterInputStream(input) {
    override fun read(): Int {
        if (left <= 0) return -1
        val b = super.read()
        if (b >= 0) left--
        return b
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (left <= 0) return -1
        val n = super.read(b, off, minOf(len.toLong(), left).toInt())
        if (n > 0) left -= n
        return n
    }

    override fun available(): Int = minOf(super.available().toLong(), left).toInt()
    override fun skip(n: Long): Long = super.skip(minOf(n, left)).also { left -= it }
    override fun close() = Unit
    override fun markSupported() = false
}

/** Cabeceras de toda respuesta: nada se guarda en caché, se adivina tipo ni se mete en un marco ajeno. */
internal val SECURITY_HEADERS = linkedMapOf(
    "X-Content-Type-Options" to "nosniff",
    "Cache-Control" to "no-store",
    "X-Frame-Options" to "DENY",
    "Referrer-Policy" to "no-referrer",
    "Content-Security-Policy" to "default-src 'self'; script-src 'self'; style-src 'self'; img-src 'self'; connect-src 'self'; " +
        "frame-ancestors 'none'; base-uri 'none'; form-action 'none'; object-src 'none'",
)

/** Respuesta: código, tipo, cuerpo y cabeceras de más (la cookie de sesión). */
class HttpResponse(val status: Int, val type: String = "application/json; charset=utf-8", val body: ByteArray = ByteArray(0), val headers: Map<String, String> = emptyMap())

private val REASONS = mapOf(
    200 to "OK", 201 to "Created", 204 to "No Content", 400 to "Bad Request", 401 to "Unauthorized", 403 to "Forbidden",
    404 to "Not Found", 405 to "Method Not Allowed", 408 to "Request Timeout", 409 to "Conflict", 411 to "Length Required",
    413 to "Payload Too Large", 415 to "Unsupported Media Type", 421 to "Misdirected Request", 422 to "Unprocessable Content",
    429 to "Too Many Requests", 431 to "Request Header Fields Too Large", 500 to "Internal Server Error",
    501 to "Not Implemented", 503 to "Service Unavailable", 505 to "HTTP Version Not Supported", 507 to "Insufficient Storage",
)

fun writeResponse(out: OutputStream, response: HttpResponse) {
    val head = StringBuilder()
    head.append("HTTP/1.1 ").append(response.status).append(' ').append(REASONS[response.status] ?: "Error").append("\r\n")
    head.append("Content-Type: ").append(response.type).append("\r\n")
    head.append("Content-Length: ").append(response.body.size).append("\r\n")
    head.append("Connection: close\r\n")
    for ((k, v) in SECURITY_HEADERS) head.append(k).append(": ").append(v).append("\r\n")
    for ((k, v) in response.headers) head.append(k).append(": ").append(v).append("\r\n")
    head.append("\r\n")
    out.write(head.toString().toByteArray(Charsets.UTF_8))
    out.write(response.body)
    out.flush()
}

/** Caracteres que no valen en un nombre: separadores (también los que se le parecen) y los prohibidos en FAT/exFAT de las SD. */
private const val FORBIDDEN = "/\\:*?\"<>|\u2215\u2044\uFF0F\uFF3C\u29F8\u29F9"

/**
 * El nombre de archivo [raw] saneado, o null si no se puede usar tal cual: vacío, «.» o «..», oculto (empieza por
 * punto), con separadores o caracteres de control, de formato (bidi, anchura cero), sustitutos sueltos o uso privado,
 * acabado en punto o espacio, o de más de [maxBytes] bytes en UTF-8. No se arregla nada: o vale o no.
 */
fun safeName(raw: String, maxBytes: Int = 200): String? {
    val name = Normalizer.normalize(raw, Normalizer.Form.NFC)
    if (name.isEmpty() || name.isBlank() || name.startsWith(".") || name.endsWith(".") || name.endsWith(" ") || name.startsWith(" ")) return null
    if (name.toByteArray(Charsets.UTF_8).size > maxBytes) return null
    var i = 0
    while (i < name.length) {
        val cp = name.codePointAt(i)
        if (cp < 0x20 || cp == 0x7F || cp == 0xFFFD || cp.toChar() in FORBIDDEN && cp <= 0xFFFF) return null
        when (Character.getType(cp)) {
            Character.CONTROL.toInt(), Character.FORMAT.toInt(), Character.SURROGATE.toInt(), Character.PRIVATE_USE.toInt(),
            Character.UNASSIGNED.toInt(), Character.LINE_SEPARATOR.toInt(), Character.PARAGRAPH_SEPARATOR.toInt() -> return null
        }
        i += Character.charCount(cp)
    }
    return name
}

/**
 * El archivo [raw] dentro de [dir], o null si el nombre no es seguro ([safeName]) o si su ruta canónica no es hija
 * directa de la de [dir] (enlaces que apuntan fuera, trucos de ruta). Nunca sale de [dir].
 */
fun childOf(dir: File, raw: String): File? {
    val name = safeName(raw) ?: return null
    return try {
        val base = dir.canonicalFile
        val file = File(base, name).canonicalFile
        if (file.parentFile == base && file.name == name) file else null
    } catch (e: IOException) {
        null
    }
}

/** La cabecera Host es exactamente la dirección y puerto propios: lo demás puede ser DNS rebinding. */
fun hostAllowed(host: String?, ip: String, port: Int): Boolean = host != null && host.equals("$ip:$port", ignoreCase = true)

/** Origen de una petición que cambia algo: si el navegador lo dice, debe ser la propia página. */
fun originAllowed(origin: String?, ip: String, port: Int): Boolean = origin == null || origin.equals("http://$ip:$port", ignoreCase = true)

/** Valor de la cookie [name] en la cabecera Cookie. */
fun cookieValue(header: String?, name: String): String? =
    header?.split(';')?.map { it.trim() }?.firstOrNull { it.startsWith("$name=") }?.substring(name.length + 1)

/** Comparación en tiempo constante (para igual longitud). */
fun sameSecret(a: String?, b: String?): Boolean =
    a != null && b != null && MessageDigest.isEqual(a.toByteArray(Charsets.UTF_8), b.toByteArray(Charsets.UTF_8))

/** Resultado de entrar con un PIN. */
sealed interface Login {
    class Ok(val token: String, val csrf: String) : Login
    class Wrong(val left: Int) : Login
    /** Demasiados intentos: PIN nuevo y espera de [waitMs]. */
    class Locked(val waitMs: Long) : Login
}

/**
 * PIN y sesión del panel. PIN de 6 cifras nuevo en cada arranque; una sola sesión a la vez (entrar echa a la
 * anterior); tras [MAX_FAILS] fallos, PIN nuevo y unos segundos sin poder probar.
 */
class PinGate(private val random: Random = SecureRandom(), private val clock: () -> Long = { System.nanoTime() / 1_000_000 }) {
    /** Lo que se hace al cambiar el PIN (enseñarlo en la pantalla). */
    var onPin: ((String) -> Unit)? = null

    @Volatile var pin: String = newPin()
        private set
    private var token: String? = null
    private var csrf: String? = null
    private var seen = 0L
    private var fails = 0
    private var lockedUntil = 0L

    private fun newPin(): String = random.nextInt(1_000_000).toString().padStart(6, '0')

    private fun secret(): String = ByteArray(32).also(random::nextBytes).joinToString("") { "%02x".format(it.toInt() and 0xFF) }

    @Synchronized
    fun login(tried: String): Login {
        val now = clock()
        if (now < lockedUntil) return Login.Locked(lockedUntil - now)
        if (tried.length == 6 && tried.all { it in '0'..'9' } && sameSecret(tried, pin)) {
            fails = 0
            token = secret()
            csrf = secret()
            seen = now
            return Login.Ok(token!!, csrf!!)
        }
        fails++
        if (fails < MAX_FAILS) return Login.Wrong(MAX_FAILS - fails)
        // La sesión ya abierta sigue: los fallos de otro no la comprometen, y anularla dejaría echar al usuario sin PIN.
        fails = 0
        lockedUntil = now + LOCK_MS
        pin = newPin()
        onPin?.invoke(pin)
        return Login.Locked(LOCK_MS)
    }

    /** La cookie [cookie] es la sesión válida, y no lleva [IDLE_MS] sin usarse. Cada uso la alarga. */
    @Synchronized
    fun session(cookie: String?): Boolean {
        val now = clock()
        if (token == null || !sameSecret(cookie, token)) return false
        if (now - seen > IDLE_MS) { token = null; csrf = null; return false }
        seen = now
        return true
    }

    /** El token anti-CSRF de la sesión [cookie], o null sin sesión. */
    @Synchronized
    fun csrfOf(cookie: String?): String? = if (session(cookie)) csrf else null

    /** La cabecera anti-CSRF [header] coincide con la de la sesión [cookie]. */
    @Synchronized
    fun csrfOk(cookie: String?, header: String?): Boolean = session(cookie) && sameSecret(header, csrf)

    @Synchronized
    fun logout() { token = null; csrf = null }

    companion object {
        const val MAX_FAILS = 5
        const val LOCK_MS = 5_000L
        const val IDLE_MS = 30 * 60_000L
    }
}

/** Cookie de sesión y cabecera del token anti-CSRF del panel. */
internal const val COOKIE = "kos_session"
internal const val CSRF_HEADER = "x-kos-token"

/**
 * Código con que se rechaza [req] en una ruta /api/ con sesión, o null si pasa: el Host es el propio, hay sesión y,
 * si cambia algo (no GET), viene de la propia página y con el token anti-CSRF en su cabecera, no solo la cookie.
 */
fun apiDenied(req: HttpRequest, gate: PinGate, ip: String, port: Int): Int? {
    if (!hostAllowed(req.header("host"), ip, port)) return 421
    val cookie = cookieValue(req.header("cookie"), COOKIE)
    if (!gate.session(cookie)) return 401
    if (req.method != "GET") {
        if (!originAllowed(req.header("origin"), ip, port)) return 403
        if (!gate.csrfOk(cookie, req.header(CSRF_HEADER))) return 403
    }
    return null
}

/**
 * Servidor en [address]:[port] (0, cualquiera libre). Pocos hilos y pocas conexiones en cola: las que no caben se
 * cierran. Cada conexión tiene tiempo de lectura acotado. [handle] atiende una petición y puede leer su cuerpo.
 */
class MiniHttpServer(private val address: InetAddress, private val port: Int, private val handle: (HttpRequest) -> HttpResponse) {
    private var socket: ServerSocket? = null
    private val pool = ThreadPoolExecutor(THREADS, THREADS, 30, TimeUnit.SECONDS, ArrayBlockingQueue(QUEUE))
    @Volatile private var running = false

    /** Conexiones aceptadas y aún abiertas (también las que esperan hilo): [stop] las cierra todas. */
    private val clients: MutableSet<Socket> = ConcurrentHashMap.newKeySet()

    val boundPort: Int get() = socket?.localPort ?: 0

    fun start() {
        val server = ServerSocket(port, QUEUE, address)
        socket = server
        running = true
        Thread({
            while (running) {
                val client = try { server.accept() } catch (e: IOException) { break }
                clients.add(client)
                try {
                    pool.execute { serve(client) }
                } catch (e: RejectedExecutionException) {
                    clients.remove(client)
                    runCatching { client.close() }
                }
            }
        }, "kos-web").apply { isDaemon = true }.start()
    }

    /**
     * Para del todo: ni conexiones nuevas ni las que siguen abiertas. Cerrar sus sockets corta las lecturas en curso
     * (una subida a medias falla y su parcial se borra), que interrumpir el hilo no corta.
     */
    fun stop() {
        running = false
        runCatching { socket?.close() }
        pool.shutdownNow()
        for (c in clients) runCatching { c.close() }
        clients.clear()
    }

    private fun serve(client: Socket) {
        try {
            client.use { s ->
                // Hasta tener las cabeceras, poco tiempo por lectura: una conexión callada no retiene un hilo.
                s.soTimeout = HEAD_READ_MS
                val input = s.getInputStream().buffered(16 * 1024)
                val out = s.getOutputStream()
                val response = try {
                    val request = readRequest(input) ?: return
                    s.soTimeout = READ_MS
                    handle(request)
                } catch (e: HttpError) {
                    HttpResponse(e.status, "text/plain; charset=utf-8", "${e.status}".toByteArray())
                } catch (e: RuntimeException) {
                    // Un fallo inesperado de una petición se contesta; nunca cierra la app.
                    HttpResponse(500, "text/plain; charset=utf-8", "500".toByteArray())
                }
                writeResponse(out, response)
                // Si no se leyó el cuerpo (rechazado de entrada), se deja de mandar y se vacía un poco lo que siga
                // llegando: cerrar con datos sin leer corta la conexión y el navegador no vería la respuesta.
                // Con un plazo total, no por lectura: quien manda a goteo no retiene el hilo.
                s.shutdownOutput()
                val until = System.nanoTime() + DRAIN_MS * 1_000_000L
                val sink = ByteArray(16 * 1024)
                var drained = 0L
                while (drained < DRAIN) {
                    val left = (until - System.nanoTime()) / 1_000_000L
                    if (left <= 0) break
                    s.soTimeout = left.toInt().coerceAtLeast(1)
                    val n = input.read(sink)
                    if (n < 0) break
                    drained += n
                }
            }
        } catch (e: SocketException) {
            // Conexión cortada (o cerrada por stop).
        } catch (e: IOException) {
            // Tiempo agotado o cortada.
        } catch (e: Exception) {
            // Nada de una conexión puede tumbar el proceso: un hilo del grupo con una excepción sin atrapar lo cierra.
        } finally {
            clients.remove(client)
        }
    }

    companion object {
        const val THREADS = 4
        const val QUEUE = 8
        const val HEAD_READ_MS = 5_000
        const val READ_MS = 20_000
        const val DRAIN = 4L * 1024 * 1024
        const val DRAIN_MS = 2_000L
    }
}
