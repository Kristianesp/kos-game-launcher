package com.kos.app

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LibraryCacheTest {
    private val key = libraryKey(listOf(File("/storage/emulated/0"), File("/storage/1234-ABCD")), access = true)

    private val library = listOf(
        GameSystem(SYSTEMS.first { it.id == "gb" }, listOf(
            Game(File("/roms/gb/Alfa (E).gb"), "Alfa", File("/media/gb/covers/Alfa (E).png"), File("/media/gb/physicalmedia/Alfa (E).png"), File("/media/gb/videos/Alfa (E).mp4")),
            Game(File("/roms/gb/Beta.gb"), "Beta", null),
        )),
        GameSystem(SYSTEMS.first { it.id == "psx" }, listOf(Game(File("/roms/psx/Gama.cue"), "Gama: ñ", null, video = File("/v/Gama.mp4")))),
    )

    private fun bytes(library: List<GameSystem>, key: String = this.key) =
        ByteArrayOutputStream().also { writeSnapshot(it, key, library) }.toByteArray()

    @Test fun `la foto devuelve la misma biblioteca, en el mismo orden`() =
        assertEquals(library, readSnapshot(ByteArrayInputStream(bytes(library)), key))

    @Test fun `otras memorias u otro permiso invalidan la foto`() {
        val data = bytes(library)
        assertNull(readSnapshot(ByteArrayInputStream(data), libraryKey(listOf(File("/storage/emulated/0")), access = true)))
        assertNull(readSnapshot(ByteArrayInputStream(data), libraryKey(listOf(File("/storage/emulated/0"), File("/storage/1234-ABCD")), access = false)))
        assertNotEquals(key, libraryKey(listOf(File("/storage/1234-ABCD"), File("/storage/emulated/0")), access = true))
    }

    @Test fun `otra versión del formato invalida la foto`() {
        val data = bytes(library)
        data[3] = (SNAPSHOT_VERSION + 1).toByte()
        assertNull(readSnapshot(ByteArrayInputStream(data), key))
    }

    @Test fun `una foto dañada no se lee`() {
        val data = bytes(library)
        assertNull(readSnapshot(ByteArrayInputStream(data.copyOf(data.size - 3)), key))
        assertNull(readSnapshot(ByteArrayInputStream(data + 0.toByte()), key))
        assertNull(readSnapshot(ByteArrayInputStream(ByteArray(0)), key))
        assertNull(readSnapshot(ByteArrayInputStream(ByteArray(64) { 0x7F }), key))
        // Un sistema que esta versión no conoce.
        val unknown = ByteArrayOutputStream().also { out ->
            DataOutputStream(out).apply { writeInt(SNAPSHOT_VERSION); writeUTF(key); writeInt(1); writeUTF("nada"); writeInt(0); flush() }
        }.toByteArray()
        assertNull(readSnapshot(ByteArrayInputStream(unknown), key))
    }

    @Test fun `sin juegos no hay foto`() = assertNull(readSnapshot(ByteArrayInputStream(bytes(emptyList())), key))

    @Test fun `se guarda de una vez y sin juegos se borra`() {
        val dir = Files.createTempDirectory("kos").toFile()
        try {
            val file = File(dir, SNAPSHOT_FILE)
            assertNull(loadSnapshot(file, key))
            saveSnapshot(file, key, library)
            assertEquals(library, loadSnapshot(file, key))
            saveSnapshot(file, key, library.take(1))
            assertEquals(library.take(1), loadSnapshot(file, key))
            assertFalse(File(dir, "$SNAPSHOT_FILE.tmp").exists())
            file.writeBytes(byteArrayOf(1, 2, 3))
            assertNull(loadSnapshot(file, key))
            saveSnapshot(file, key, emptyList())
            assertFalse(file.exists())
        } finally {
            dir.deleteRecursively()
        }
    }
}
