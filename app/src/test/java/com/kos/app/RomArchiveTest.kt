package com.kos.app

import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class RomArchiveTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun zip(name: String, vararg entries: Pair<String, ByteArray>): File {
        val file = File(tmp.root, name)
        ZipOutputStream(file.outputStream()).use { out ->
            for ((entry, bytes) in entries) {
                out.putNextEntry(ZipEntry(entry))
                out.write(bytes)
                out.closeEntry()
            }
        }
        return file
    }

    private fun problem(block: () -> Unit): ArchiveProblem? = try {
        block()
        null
    } catch (e: RomArchiveException) {
        e.problem
    }

    @Test fun `una sola entrada es el juego, sea cual sea su extensión`() {
        assertEquals("juego.bin", chooseEntry(listOf("juego.bin"), CORE_EXTENSIONS["gambatte"]))
        assertEquals("a/juego.xyz", chooseEntry(listOf("a/juego.xyz"), null))
    }

    @Test fun `con varias, la única que acepta el núcleo`() {
        assertEquals("Tetris.GB", chooseEntry(listOf("leeme.txt", "Tetris.GB", "portada.png"), CORE_EXTENSIONS["gambatte"]))
        // Lo que mete el Finder del Mac no cuenta.
        assertEquals("Tetris.gb", chooseEntry(listOf("Tetris.gb", "__MACOSX/._Tetris.gb"), CORE_EXTENSIONS["gambatte"]))
        // PC Engine: el cartucho .pce, o la hoja .cue de un CD (las pistas .bin no las abre el núcleo).
        assertEquals("Bonk.pce", chooseEntry(listOf("leeme.txt", "Bonk.pce"), CORE_EXTENSIONS["mednafen_pce_fast"]))
        // Un CD comprimido: la hoja sola no vale sin sus pistas, así que no se elige.
        assertNull(chooseEntry(listOf("Ys (Track 1).bin", "Ys (Track 2).bin", "Ys.cue"), CORE_EXTENSIONS["mednafen_pce_fast"]))
    }

    @Test fun `ambiguo o sin ninguna válida, no se elige`() {
        assertNull(chooseEntry(listOf("Tetris (E).gb", "Tetris (U).gb"), CORE_EXTENSIONS["gambatte"]))
        assertNull(chooseEntry(listOf("leeme.txt", "portada.png"), CORE_EXTENSIONS["gambatte"]))
        assertNull(chooseEntry(listOf("a.gb", "b.txt"), null))
        assertNull(chooseEntry(emptyList(), CORE_EXTENSIONS["gambatte"]))
    }

    @Test fun `las recreativas reciben el zip tal cual`() {
        assertFalse(needsUnpacking("fbneo", File("/roms/arcade/sf2.zip")))
        assertFalse(needsUnpacking("mame2003_plus", File("/roms/arcade/sf2.7z")))
        assertTrue(needsUnpacking("gambatte", File("/roms/gb/Tetris.ZIP")))
        assertTrue(needsUnpacking("pcsx_rearmed", File("/roms/psx/Juego.7z")))
        assertTrue(needsUnpacking("mednafen_pce_fast", File("/roms/tg16/Bonk.zip")))
        assertFalse(needsUnpacking("gambatte", File("/roms/gb/Tetris.gb")))
    }

    @Test fun `un zip de una entrada se descomprime entero con el nombre del original`() {
        val bytes = ByteArray(300_000) { (it * 31).toByte() }
        val archive = zip("Tetris (World).zip", "carpeta/tetris.gb" to bytes)
        val dir = File(tmp.root, "roms")
        val rom = unpackRom(archive, CORE_EXTENSIONS["gambatte"], dir)
        assertEquals(File(dir, "Tetris (World).gb"), rom)
        assertArrayEquals(bytes, rom.readBytes())
        assertEquals(listOf(rom.name), dir.list()!!.toList())
    }

    @Test fun `un zip de Windows con nombres que no son UTF-8 también se abre`() {
        val bytes = ByteArray(5_000) { it.toByte() }
        val archive = File(tmp.root, "Pokemon.zip")
        ZipOutputStream(archive.outputStream(), Charsets.ISO_8859_1).use { out ->
            out.putNextEntry(ZipEntry("Pok\u00e9mon.gba")); out.write(bytes); out.closeEntry()
        }
        val rom = unpackRom(archive, CORE_EXTENSIONS["mgba"], File(tmp.root, "roms"))
        assertEquals("Pokemon.gba", rom.name)
        assertArrayEquals(bytes, rom.readBytes())
    }

    @Test fun `zip-slip, la ruta de la entrada no sale de la carpeta`() {
        val archive = zip("malo.zip", "../../fuera.gb" to byteArrayOf(1, 2, 3))
        val dir = File(tmp.newFolder("a", "b"), "roms")
        val rom = unpackRom(archive, CORE_EXTENSIONS["gambatte"], dir)
        assertEquals(dir.canonicalFile, rom.canonicalFile.parentFile)
        assertFalse(File(tmp.root, "fuera.gb").exists())
        assertFalse(File(tmp.root, "a/fuera.gb").exists())
        assertEquals("malo.gb", entryBaseName("../../malo.gb").let { unpackedName(archive, it) })
        assertEquals("malo.gb", unpackedName(archive, "..\\..\\x.gb"))
    }

    @Test fun `pasado el tope no queda nada a medias`() {
        val archive = zip("grande.zip", "grande.gb" to ByteArray(10_000))
        val dir = File(tmp.root, "roms")
        assertEquals(ArchiveProblem.TooBig, problem { unpackRom(archive, CORE_EXTENSIONS["gambatte"], dir, limit = 4_096) })
        assertTrue(dir.list()!!.isEmpty())
    }

    @Test fun `el tope cuenta lo escrito, no lo anunciado`() {
        val out = java.io.ByteArrayOutputStream()
        try {
            copyLimited(ByteArray(5_000).inputStream(), out, 1_000)
            fail()
        } catch (e: RomArchiveException) {
            assertEquals(ArchiveProblem.TooBig, e.problem)
        }
        assertTrue(out.size() <= 1_000)
        assertEquals(1_000L, copyLimited(ByteArray(1_000).inputStream(), java.io.ByteArrayOutputStream(), 1_000))
    }

    @Test fun `ambiguo, dañado o vacío dan su motivo`() {
        val dir = File(tmp.root, "roms")
        val two = zip("dos.zip", "a.gb" to byteArrayOf(1), "b.gb" to byteArrayOf(2))
        assertEquals(ArchiveProblem.NoGame, problem { unpackRom(two, CORE_EXTENSIONS["gambatte"], dir) })
        val broken = File(tmp.root, "roto.zip").apply { writeBytes(ByteArray(64) { 7 }) }
        assertEquals(ArchiveProblem.Broken, problem { unpackRom(broken, CORE_EXTENSIONS["gambatte"], dir) })
        val broken7z = File(tmp.root, "roto.7z").apply { writeBytes(ByteArray(64) { 7 }) }
        assertEquals(ArchiveProblem.Broken, problem { unpackRom(broken7z, CORE_EXTENSIONS["gambatte"], dir) })
    }

    @Test fun `un 7z de una entrada se descomprime`() {
        val bytes = ByteArray(100_000) { (it % 251).toByte() }
        val archive = File(tmp.root, "Juego.7z")
        SevenZOutputFile(archive).use { out ->
            val entry = out.createArchiveEntry(File(tmp.root, "x"), "juego.gba")
            out.putArchiveEntry(entry)
            out.write(bytes)
            out.closeArchiveEntry()
        }
        val rom = unpackRom(archive, CORE_EXTENSIONS["mgba"], File(tmp.root, "roms"))
        assertEquals("Juego.gba", rom.name)
        assertArrayEquals(bytes, rom.readBytes())
    }

    @Test fun `solo se guarda el último y se reutiliza si no ha cambiado`() {
        val dir = File(tmp.root, "cache/roms")
        val first = zip("Uno.zip", "uno.gb" to byteArrayOf(1, 2))
        val rom = unpackedRom(first, "gambatte", dir)
        val mark = rom.lastModified() - 10_000
        rom.setLastModified(mark)
        assertEquals(rom, unpackedRom(first, "gambatte", dir))
        assertEquals(mark, rom.lastModified()) // No se volvió a descomprimir.

        val second = zip("Dos.zip", "dos.gb" to byteArrayOf(3))
        val other = unpackedRom(second, "gambatte", dir)
        assertEquals(listOf(other.name), dir.list()!!.toList())

        // El mismo archivo, cambiado: se descomprime de nuevo.
        zip("Dos.zip", "dos.gb" to byteArrayOf(4, 5, 6)).setLastModified(second.lastModified() + 60_000)
        assertArrayEquals(byteArrayOf(4, 5, 6), unpackedRom(second, "gambatte", dir).readBytes())
    }
}
