package com.kos.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.util.Random

class WebServerTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun parse(raw: String, now: () -> Long = { 0L }) = readRequest(ByteArrayInputStream(raw.toByteArray(Charsets.ISO_8859_1)), now)

    private fun status(raw: String, now: () -> Long = { 0L }): Int = try {
        parse(raw, now); 0
    } catch (e: HttpError) {
        e.status
    }

    // --- Petición ---

    @Test
    fun parsesLineHeadersQueryAndBody() {
        val r = parse("PUT /api/games?system=nes&name=Mario%20Bros.nes HTTP/1.1\r\nHost: 192.168.1.5:8080\r\nContent-Length: 5\r\nX-KOS-Token: abc\r\n\r\nhelloEXTRA")!!
        assertEquals("PUT", r.method)
        assertEquals("/api/games", r.path)
        assertEquals("nes", r.query["system"])
        assertEquals("Mario Bros.nes", r.query["name"])
        assertEquals("192.168.1.5:8080", r.header("Host"))
        assertEquals("abc", r.header("x-kos-token"))
        assertEquals(5L, r.length)
        // El cuerpo no pasa de lo anunciado.
        assertEquals("hello", r.body.readBytes().toString(Charsets.UTF_8))
    }

    @Test
    fun bareLineFeedsAndEmptyConnection() {
        assertEquals("/", parse("GET / HTTP/1.0\nHost: a\n\n")!!.path)
        assertNull(parse(""))
    }

    @Test
    fun rejectsMalformedRequests() {
        assertEquals(400, status("GET /\r\n\r\n"))
        assertEquals(400, status("GET  / HTTP/1.1\r\n\r\n"))
        assertEquals(505, status("GET / HTTP/2.0\r\n\r\n"))
        assertEquals(405, status("TRACE / HTTP/1.1\r\n\r\n"))
        assertEquals(400, status("GET http://evil/ HTTP/1.1\r\n\r\n"))
        assertEquals(400, status("GET / HTTP/1.1\r\nBad Header: x\r\n\r\n"))
        assertEquals(400, status("GET / HTTP/1.1\r\nHost: a\r\n folded\r\n\r\n"))
        assertEquals(400, status("GET / HTTP/1.1\r\nHost: a\r\nHost: b\r\n\r\n"))
        assertEquals(400, status("PUT / HTTP/1.1\r\nContent-Length: -1\r\n\r\n"))
        assertEquals(400, status("PUT / HTTP/1.1\r\nContent-Length: 1,1\r\n\r\n"))
        assertEquals(400, status("PUT / HTTP/1.1\r\nContent-Length: 1\r\nContent-Length: 2\r\n\r\n"))
        assertEquals(501, status("PUT / HTTP/1.1\r\nTransfer-Encoding: chunked\r\n\r\n"))
        assertEquals(400, status("GET /?a=%zz HTTP/1.1\r\n\r\n"))
        assertEquals(400, status("GET /?a=1&a=2 HTTP/1.1\r\n\r\n"))
        assertEquals(400, status("GET / HTTP/1.1\r\nHost: a")) // Cortada antes de acabar.
    }

    @Test
    fun enforcesLimits() {
        assertEquals(431, status("GET / HTTP/1.1\r\nX: " + "a".repeat(MAX_HEAD) + "\r\n\r\n"))
        val many = (0..MAX_HEADERS).joinToString("") { "X$it: 1\r\n" }
        assertEquals(431, status("GET / HTTP/1.1\r\n$many\r\n"))
        assertEquals(400, status("GET /" + "a".repeat(MAX_TARGET) + " HTTP/1.1\r\n\r\n"))
        // Cabeceras que llegan demasiado despacio.
        var t = 0L
        assertEquals(408, status("GET / HTTP/1.1\r\nHost: a\r\n\r\n") { t += 1000; t })
    }

    // --- Nombres y rutas ---

    @Test
    fun acceptsOrdinaryNames() {
        assertEquals("Super Mario Bros (USA).nes", safeName("Super Mario Bros (USA).nes"))
        assertEquals("ポケモン 赤.gb", safeName("ポケモン 赤.gb"))
        assertEquals("scph5501.bin", safeName("scph5501.bin"))
        // Se normaliza a NFC: la misma tilde compuesta o descompuesta da el mismo nombre.
        assertEquals("Pokémon.gba", safeName("Poke\u0301mon.gba"))
    }

    @Test
    fun rejectsDangerousNames() {
        val bad = listOf(
            "", " ", ".", "..", "../x.nes", "..\\x.nes", "a/b.nes", "a\\b.nes", "/etc/passwd", "C:\\x.nes", "C:x",
            "x\u0000.nes", "x\n.nes", "x\u007F", ".hidden", "x.nes.", "x.nes ", " x.nes",
            "a\u202Egnp.exe", "a\u200Bb", "a\u2215b", "a\uFF0Fb", "a\uFF3Cb", "a\uE000b", "a\uFFFDb", "a\uD800b",
            "a*b", "a?b", "a<b", "a>b", "a|b", "a\"b", "x".repeat(201), "é".repeat(101),
        )
        for (name in bad) assertNull("«$name»", safeName(name))
        assertNotNull(safeName("x".repeat(200)))
    }

    @Test
    fun childStaysInsideItsFolder() {
        val dir = tmp.newFolder("roms", "nes")
        val outside = tmp.newFile("secret.txt")
        assertEquals(File(dir.canonicalFile, "a.nes"), childOf(dir, "a.nes"))
        for (name in listOf("../secret.txt", "..\\secret.txt", outside.absolutePath, "..", ".", "", "x\u0000")) {
            assertNull(name, childOf(dir, name))
        }
    }

    @Test
    fun linksPointingOutsideAreRejected() {
        val dir = tmp.newFolder("bios")
        val outside = tmp.newFile("elsewhere.bin")
        val link = File(dir, "link.bin")
        try {
            java.nio.file.Files.createSymbolicLink(link.toPath(), outside.toPath())
        } catch (e: Exception) {
            // Sin permiso para enlaces (Windows): sale como omitida, no como pasada.
            Assume.assumeTrue("sin enlaces simbólicos: ${e.javaClass.simpleName}", false)
        }
        assertNull(childOf(dir, "link.bin"))
    }

    // --- Host y origen ---

    @Test
    fun hostMustBeOurOwn() {
        assertTrue(hostAllowed("192.168.50.90:8080", "192.168.50.90", 8080))
        assertFalse(hostAllowed(null, "192.168.50.90", 8080))
        assertFalse(hostAllowed("192.168.50.90", "192.168.50.90", 8080))
        assertFalse(hostAllowed("evil.example:8080", "192.168.50.90", 8080))
        assertFalse(hostAllowed("192.168.50.90:8080.evil.example", "192.168.50.90", 8080))
        assertFalse(hostAllowed("localhost:8080", "192.168.50.90", 8080))
        assertTrue(originAllowed(null, "10.0.0.2", 8888))
        assertTrue(originAllowed("http://10.0.0.2:8888", "10.0.0.2", 8888))
        assertFalse(originAllowed("http://evil.example", "10.0.0.2", 8888))
        assertFalse(originAllowed("null", "10.0.0.2", 8888))
    }

    @Test
    fun cookieAndSecrets() {
        assertEquals("abc", cookieValue("a=1; kos_session=abc; b=2", "kos_session"))
        assertNull(cookieValue("xkos_session=abc", "kos_session"))
        assertNull(cookieValue(null, "kos_session"))
        assertTrue(sameSecret("abc", "abc"))
        assertFalse(sameSecret("abc", "abd"))
        assertFalse(sameSecret(null, "abc"))
    }

    // --- PIN y sesión ---

    @Test
    fun pinIsSixDigitsAndLoginGivesSession() {
        val gate = PinGate(Random(1))
        assertTrue(gate.pin.matches(Regex("\\d{6}")))
        val ok = gate.login(gate.pin) as Login.Ok
        assertTrue(ok.token.length >= 32 && ok.csrf.length >= 32)
        assertNotEquals(ok.token, ok.csrf)
        assertTrue(gate.session(ok.token))
        assertFalse(gate.session("x"))
        assertFalse(gate.session(null))
        assertTrue(gate.csrfOk(ok.token, ok.csrf))
        assertFalse(gate.csrfOk(ok.token, null))
        assertFalse(gate.csrfOk(ok.token, ok.token))
        // Entrar otra vez echa a la sesión anterior.
        val again = gate.login(gate.pin) as Login.Ok
        assertFalse(gate.session(ok.token))
        assertTrue(gate.session(again.token))
        gate.logout()
        assertFalse(gate.session(again.token))
    }

    @Test
    fun fiveFailsChangePinAndLockButKeepSession() {
        var now = 0L
        val gate = PinGate(Random(7)) { now }
        var shown: String? = null
        gate.onPin = { shown = it }
        val session = (gate.login(gate.pin) as Login.Ok).token
        val old = gate.pin
        val wrong = if (old == "000000") "111111" else "000000"
        repeat(4) { assertTrue(gate.login(wrong) is Login.Wrong) }
        assertTrue(gate.login(wrong) is Login.Locked)
        // Quien falla sin PIN no echa a quien ya entró.
        assertTrue(gate.session(session))
        assertEquals(gate.pin, shown)
        // Bloqueado unos segundos: ni con el PIN bueno.
        assertTrue(gate.login(gate.pin) is Login.Locked)
        now += PinGate.LOCK_MS
        assertTrue(gate.login(gate.pin) is Login.Ok)
        assertTrue(listOf("", "12345", "1234567", "abcdef", " ${gate.pin}").none { gate.login(it) is Login.Ok })
    }

    @Test
    fun idleSessionExpires() {
        var now = 0L
        val gate = PinGate(Random(3)) { now }
        val token = (gate.login(gate.pin) as Login.Ok).token
        now += PinGate.IDLE_MS - 1
        assertTrue(gate.session(token))
        now += PinGate.IDLE_MS + 1
        assertFalse(gate.session(token))
    }

    @Test
    fun pinsChangeBetweenStarts() {
        val pins = (1..20).map { PinGate().pin }.toSet()
        assertTrue(pins.size > 1)
        if (pins.any { !it.matches(Regex("\\d{6}")) }) fail()
    }

    // --- Rutas con sesión ---

    private val ip = "192.168.50.90"
    private val port = 8080

    private fun req(method: String, vararg headers: Pair<String, String>) =
        HttpRequest(method, "/api/games", emptyMap(), headers.associate { it.first.lowercase() to it.second }, 0L, ByteArrayInputStream(ByteArray(0)))

    @Test
    fun apiNeedsHostSessionOriginAndCsrf() {
        val gate = PinGate(Random(5))
        val ok = gate.login(gate.pin) as Login.Ok
        val host = "host" to "$ip:$port"
        val cookie = "cookie" to "$COOKIE=${ok.token}"
        val csrf = CSRF_HEADER to ok.csrf
        // Leer: Host propio y sesión.
        assertNull(apiDenied(req("GET", host, cookie), gate, ip, port))
        assertEquals(421, apiDenied(req("GET", "host" to "evil.example:$port", cookie), gate, ip, port))
        assertEquals(421, apiDenied(req("GET", cookie), gate, ip, port))
        assertEquals(401, apiDenied(req("GET", host), gate, ip, port))
        assertEquals(401, apiDenied(req("GET", host, "cookie" to "$COOKIE=x"), gate, ip, port))
        // Cambiar: además, el token anti-CSRF en su cabecera y, si lo dice, la propia página como origen.
        for (m in listOf("PUT", "POST", "DELETE")) {
            assertNull(apiDenied(req(m, host, cookie, csrf), gate, ip, port))
            assertNull(apiDenied(req(m, host, cookie, csrf, "origin" to "http://$ip:$port"), gate, ip, port))
            assertEquals(403, apiDenied(req(m, host, cookie), gate, ip, port))
            assertEquals(403, apiDenied(req(m, host, cookie, CSRF_HEADER to ok.token), gate, ip, port))
            assertEquals(403, apiDenied(req(m, host, cookie, csrf, "origin" to "http://evil.example"), gate, ip, port))
            assertEquals(401, apiDenied(req(m, host, csrf), gate, ip, port))
        }
        // Tras salir, nada pasa.
        gate.logout()
        assertEquals(401, apiDenied(req("GET", host, cookie), gate, ip, port))
        assertEquals(401, apiDenied(req("PUT", host, cookie, csrf), gate, ip, port))
    }

    @Test
    fun apkForAnotherProcessorIsToldApart() {
        val dir = java.nio.file.Files.createTempDirectory("kos-apk").toFile()
        fun apk(vararg entries: String) = java.io.File(dir, "a${entries.size}.apk").also { file ->
            java.util.zip.ZipOutputStream(file.outputStream()).use { zip -> for (e in entries) { zip.putNextEntry(java.util.zip.ZipEntry(e)); zip.closeEntry() } }
        }
        try {
            val tv = listOf("armeabi-v7a", "armeabi")
            assertEquals(setOf("arm64-v8a"), apkAbis(apk("classes.dex", "lib/arm64-v8a/libgame.so")))
            assertEquals(false, abiFits(setOf("arm64-v8a"), tv))
            assertEquals(true, abiFits(setOf("arm64-v8a", "armeabi-v7a"), tv))
            // Sin bibliotecas nativas vale en cualquiera; una carpeta lib suelta más honda no cuenta.
            assertEquals(emptySet<String>(), apkAbis(apk("classes.dex", "assets/lib/x/y/z.so", "res/a.xml")))
            assertEquals(true, abiFits(emptySet(), tv))
            assertEquals(emptySet<String>(), apkAbis(java.io.File(dir, "missing.apk")))
        } finally {
            dir.deleteRecursively()
        }
    }
}
