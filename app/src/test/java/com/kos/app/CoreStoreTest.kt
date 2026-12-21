package com.kos.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest

class CoreStoreTest {
    private val dir = Files.createTempDirectory("cores").toFile()
    private val target = File(dir, "arm64-v8a/libsnes9x_libretro_android.so")
    private val bytes = ByteArray(200_000) { (it * 31).toByte() }
    private val sha = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun receive(data: ByteArray, size: Long = bytes.size.toLong(), hash: String = sha) =
        CoreStore.receive(ByteArrayInputStream(data), target, size, hash)

    /** Lo que queda en la carpeta además del núcleo: ningún temporal a medias. */
    private fun leftovers() = target.parentFile?.listFiles().orEmpty().filter { it != target }

    @Test
    fun `the abi is the first of the device that the process runs and the catalog has`() {
        val catalog = setOf("arm64-v8a", "armeabi-v7a")
        assertEquals("arm64-v8a", CoreStore.chooseAbi(listOf("arm64-v8a", "armeabi-v7a", "armeabi"), listOf("arm64-v8a"), catalog))
        // Un proceso de 32 bits en un aparato de 64 carga los de 32.
        assertEquals("armeabi-v7a", CoreStore.chooseAbi(listOf("arm64-v8a", "armeabi-v7a", "armeabi"), listOf("armeabi-v7a", "armeabi"), catalog))
        assertNull(CoreStore.chooseAbi(listOf("x86_64", "x86"), listOf("x86_64"), catalog))
    }

    @Test
    fun `the catalog has every downloadable core for both abis with its fixed size and hash`() {
        for (core in listOf("snes9x", "genesis_plus_gx", "fbneo")) {
            assertTrue(CoreStore.downloadable(core))
            assertEquals(setOf("arm64-v8a", "armeabi-v7a"), CoreStore.CATALOG.filter { it.core == core }.map { it.abi }.toSet())
        }
        assertFalse(CoreStore.downloadable("mgba"))
        for (entry in CoreStore.CATALOG) {
            assertTrue(entry.core in BUILTIN_CORES)
            assertTrue(entry.size > 0)
            assertTrue(Regex("[0-9a-f]{64}").matches(entry.sha256))
            assertTrue(entry.url.startsWith("https://raw.githubusercontent.com/Swordfish90/LemuroidCores/1.17.0/"))
        }
    }

    @Test
    fun `a file with the right size and hash is installed`() {
        assertTrue(receive(bytes))
        assertTrue(target.readBytes().contentEquals(bytes))
        assertTrue(leftovers().isEmpty())
        target.setWritable(true)
    }

    @Test
    fun `a bad hash is rejected and nothing stays`() {
        assertFalse(receive(bytes, hash = "0".repeat(64)))
        assertFalse(target.exists())
        assertTrue(leftovers().isEmpty())
    }

    @Test
    fun `a file bigger than expected is cut off and rejected`() {
        assertFalse(receive(bytes + ByteArray(1)))
        assertFalse(target.exists())
        assertTrue(leftovers().isEmpty())
    }

    @Test
    fun `a short file is rejected`() {
        assertFalse(receive(bytes.copyOf(bytes.size - 1)))
        assertFalse(target.exists())
        assertTrue(leftovers().isEmpty())
    }

    @Test
    fun `only a downloaded core of the system can be removed`() {
        fun def(id: String) = SYSTEMS.first { it.id == id }
        assertEquals("snes9x", CoreStore.removable(def("snes"), setOf("snes9x")))
        assertEquals("genesis_plus_gx", CoreStore.removable(def("megadrive"), setOf("snes9x", "genesis_plus_gx")))
        // Sin descargar, o descargado el de otro sistema: nada que borrar.
        assertNull(CoreStore.removable(def("snes"), emptySet()))
        assertNull(CoreStore.removable(def("snes"), setOf("genesis_plus_gx", "fbneo")))
        // Los que vienen en el APK no se descargan con CoreStore, así que nunca se ofrecen.
        assertNull(CoreStore.removable(def("gbc"), setOf("mgba", "gambatte")))
    }

    @Test
    fun `deleting removes a read-only core and its leftover temporary`() {
        // receive lo deja de solo lectura, como en el aparato.
        assertTrue(receive(bytes))
        val part = File(target.path + ".part").apply { writeBytes(byteArrayOf(1)) }
        assertTrue(CoreStore.delete(target))
        assertFalse(target.exists())
        assertFalse(part.exists())
        // Ya borrado, o sin haberse bajado nunca: sigue sin estar, y eso es éxito.
        assertTrue(CoreStore.delete(target))
    }

    @Test
    fun `a bad download keeps the core already installed`() {
        assertTrue(receive(bytes))
        assertFalse(receive(bytes, hash = "f".repeat(64)))
        assertTrue(target.readBytes().contentEquals(bytes))
        target.setWritable(true)
    }
}
