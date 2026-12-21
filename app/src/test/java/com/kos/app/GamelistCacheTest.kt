package com.kos.app

import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GamelistCacheTest {
    private val dir = Files.createTempDirectory("kos").toFile()
    private val file = File(dir, "gamelist.xml")
    private var reads = 0

    /** Lector de prueba: «archivo=título» por línea; una línea «!» simula un error a medias. */
    private val cache = GamelistCache parse@{ f, out ->
        reads++
        for (line in f.readLines()) {
            if (line == "!") return@parse false
            out[line.substringBefore('=')] = line.substringAfter('=')
        }
        true
    }

    @After fun clean() { dir.deleteRecursively() }

    private fun write(text: String, modified: Long) {
        file.writeText(text)
        file.setLastModified(modified)
    }

    @Test fun `un archivo sin cambios no se vuelve a leer`() {
        write("a.gb=Alfa\nb.gb=Beta", 1_000_000)
        assertEquals(mapOf("a.gb" to "Alfa", "b.gb" to "Beta"), cache.names(file))
        assertEquals(mapOf("a.gb" to "Alfa", "b.gb" to "Beta"), cache.names(file))
        assertEquals(1, reads)
    }

    @Test fun `si cambia la fecha o el tamaño se relee`() {
        write("a.gb=Alfa", 1_000_000)
        cache.names(file)
        write("a.gb=Alfa 2", 1_000_000)
        assertEquals(mapOf("a.gb" to "Alfa 2"), cache.names(file))
        write("a.gb=Alfa 3", 2_000_000)
        assertEquals(mapOf("a.gb" to "Alfa 3"), cache.names(file))
        assertEquals(3, reads)
    }

    @Test fun `si el archivo desaparece no hay títulos y se olvida`() {
        write("a.gb=Alfa", 1_000_000)
        cache.names(file)
        assertTrue(file.delete())
        assertEquals(emptyMap<String, String>(), cache.names(file))
        write("a.gb=Alfa", 1_000_000)
        assertEquals(mapOf("a.gb" to "Alfa"), cache.names(file))
        assertEquals(2, reads)
    }

    @Test fun `lo leído a medias vale esa vez pero no se guarda`() {
        write("a.gb=Alfa\n!\nb.gb=Beta", 1_000_000)
        assertEquals(mapOf("a.gb" to "Alfa"), cache.names(file))
        cache.names(file)
        assertEquals(2, reads)
    }

    @Test fun `se olvida lo que ya no se busca`() {
        write("a.gb=Alfa", 1_000_000)
        cache.names(file)
        cache.keepOnly(setOf(file.path))
        cache.names(file)
        assertEquals(1, reads)
        cache.keepOnly(emptySet())
        cache.names(file)
        assertEquals(2, reads)
    }

    @Test fun `lo que no cabe se lee cada vez`() {
        var parsed = 0
        val small = GamelistCache(max = 2) { f, out -> parsed++; f.readLines().forEach { out[it] = it }; true }
        write("a\nb", 1_000_000)
        val big = File(dir, "otro.xml").apply { writeText("c") }
        small.names(file)
        assertEquals(mapOf("c" to "c"), small.names(big))
        small.names(big)
        small.names(file)
        assertEquals(3, parsed)
    }

    @Test fun `se guarda en disco y se recupera sin releer`() {
        write("a.gb=Alfa: ñ", 1_000_000)
        cache.names(file)
        val saved = File(dir, GAMELIST_CACHE_FILE)
        cache.save(saved)
        assertFalse(File(dir, "$GAMELIST_CACHE_FILE.tmp").exists())
        var again = 0
        val loaded = GamelistCache { _, _ -> again++; true }
        loaded.load(saved)
        assertEquals(mapOf("a.gb" to "Alfa: ñ"), loaded.names(file))
        assertEquals(0, again)
        // Un archivo dañado no carga nada: se relee.
        saved.writeBytes(byteArrayOf(1, 2, 3))
        val broken = GamelistCache { _, _ -> again++; true }
        broken.load(saved)
        broken.names(file)
        assertEquals(1, again)
    }
}
