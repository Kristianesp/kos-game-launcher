package com.kos.app

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class EmuSavesTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val srm get() = File(temp.root, "Zelda.srm")
    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    @Test
    fun `the first write of a session keeps the previous save, and only once`() {
        srm.writeBytes(bytes(1))
        val keeper = SramKeeper(srm)
        assertArrayEquals(bytes(1), keeper.load())
        assertEquals(SramWrite.Same, keeper.write(bytes(1)))
        assertFalse(backup(srm).exists())
        assertEquals(SramWrite.Written, keeper.write(bytes(2)))
        assertEquals(SramWrite.Written, keeper.write(bytes(3)))
        assertArrayEquals(bytes(3), srm.readBytes())
        assertArrayEquals(bytes(1), backup(srm).readBytes())
        // Otra sesión renueva esa copia.
        SramKeeper(srm).apply { load() }.write(bytes(4))
        assertArrayEquals(bytes(3), backup(srm).readBytes())
        assertEquals(setOf("Zelda.srm", "Zelda.srm.bak"), temp.root.list()!!.toSet())
    }

    @Test
    fun `without a previous save there is nothing to load or keep`() {
        val keeper = SramKeeper(srm)
        assertNull(keeper.load())
        assertFalse(keeper.blocked)
        assertEquals(SramWrite.Written, keeper.write(bytes(0, 0)))
        assertFalse(backup(srm).exists())
        // Uno vacío no se le da al núcleo, y se puede escribir encima.
        srm.writeBytes(ByteArray(0))
        val empty = SramKeeper(srm)
        assertNull(empty.load())
        assertEquals(SramWrite.Written, empty.write(bytes(5)))
        assertFalse(backup(srm).exists())
    }

    @Test
    fun `an unreadable save is never written over`() {
        srm.writeBytes(bytes(1))
        val keeper = SramKeeper(srm) { throw IOException("EIO") }
        assertNull(keeper.load())
        assertTrue(keeper.blocked)
        assertEquals(SramWrite.Blocked, keeper.write(bytes(2)))
        assertArrayEquals(bytes(1), srm.readBytes())
    }

    @Test
    fun `blank data does not replace a save with content`() {
        srm.writeBytes(bytes(1, 0))
        val keeper = SramKeeper(srm).apply { load() }
        assertEquals(SramWrite.Refused, keeper.write(bytes(0, 0)))
        assertEquals(SramWrite.Refused, keeper.write(ByteArray(0)))
        assertArrayEquals(bytes(1, 0), srm.readBytes())
        // Tampoco después de haber escrito algo en esta sesión.
        keeper.write(bytes(2, 0))
        assertEquals(SramWrite.Refused, keeper.write(bytes(0, 0)))
        assertArrayEquals(bytes(2, 0), srm.readBytes())
    }

    @Test
    fun `a rejected save survives later sessions`() {
        srm.writeBytes(bytes(9, 9, 9))
        val keeper = SramKeeper(srm).apply { load(); rejected = true }
        assertEquals(SramWrite.Written, keeper.write(bytes(1)))
        assertArrayEquals(bytes(9, 9, 9), backup(srm).readBytes())
        SramKeeper(srm).apply { load() }.write(bytes(2))
        assertArrayEquals(bytes(1), backup(srm).readBytes())
        assertArrayEquals(bytes(9, 9, 9), backup(srm, 1).readBytes())
    }

    @Test
    fun `rejected saves rotate without touching a different bak`() {
        backup(srm).writeBytes(bytes(7))
        for (n in 1..SRAM_COPIES) {
            keepRejected(srm, bytes(n))
            backup(srm, n).setLastModified(n * 100_000L)
        }
        // Repetido: no gasta otra.
        keepRejected(srm, bytes(2))
        assertEquals(listOf(1, 2, 3), (1..SRAM_COPIES).map { backup(srm, it).readBytes().single().toInt() })
        // Llenas, cae la más vieja.
        keepRejected(srm, bytes(4))
        assertEquals(listOf(4, 2, 3), (1..SRAM_COPIES).map { backup(srm, it).readBytes().single().toInt() })
        assertArrayEquals(bytes(7), backup(srm).readBytes())
    }

    @Test
    fun `if a rejected save cannot be kept it is not overwritten`() {
        srm.writeBytes(bytes(9))
        val keeper = SramKeeper(srm).apply { load(); rejected = true }
        // Una carpeta con el nombre del temporal: la copia no se puede escribir.
        File(srm.path + ".bak.tmp").mkdirs()
        assertTrue(runCatching { keeper.write(bytes(1)) }.isFailure)
        assertArrayEquals(bytes(9), srm.readBytes())
    }

    @Test
    fun `the auto state sits next to the slots and is not one of them`() {
        val base = File("/r/Zelda.state")
        assertEquals(File("/r/Zelda.state.gba.auto"), autoFile(base, "gba"))
        assertEquals(File("/r/Zelda.state.auto"), autoFile(base, null))
        assertFalse(autoFile(base, "gba") in (1..STATE_SLOTS).map { slotFile(base, it) })
        // Mismo núcleo y mismo nombre en dos consolas: cada una, el suyo.
        assertFalse(autoFile(base, "megadrive") == autoFile(base, "gamegear"))
    }

    @Test
    fun `nothing is saved until it is known whether the game resumes or starts over`() {
        for (pausing in listOf(false, true)) for (keep in listOf(false, true)) for (blocked in listOf(false, true)) {
            assertEquals(SaveScope.Nothing, saveScope(settled = false, pausing, keep, blocked))
        }
    }

    @Test
    fun `the auto state is saved only on pause, if wanted and with a readable save`() {
        assertEquals(SaveScope.All, saveScope(settled = true, pausing = true, keep = true, blocked = false))
        assertEquals(SaveScope.Sram, saveScope(settled = true, pausing = false, keep = true, blocked = false))
        assertEquals(SaveScope.Sram, saveScope(settled = true, pausing = true, keep = false, blocked = false))
        assertEquals(SaveScope.Sram, saveScope(settled = true, pausing = true, keep = true, blocked = true))
    }

    @Test
    fun `it resumes from a state with content no older than the save`() {
        val auto = File(temp.root, "Zelda.state.auto")
        assertFalse(canResume(auto, srm))
        auto.writeBytes(ByteArray(0))
        assertFalse(canResume(auto, srm))
        auto.writeBytes(bytes(1))
        assertTrue(canResume(auto, srm))
        srm.writeBytes(bytes(1))
        auto.setLastModified(1_000_000)
        srm.setLastModified(1_002_000)
        assertTrue(canResume(auto, srm))
        srm.setLastModified(1_060_000)
        assertFalse(canResume(auto, srm))
    }

    @Test
    fun `a broken state is set aside with its picture gone`() {
        val auto = File(temp.root, "Zelda.state.auto").apply { writeBytes(bytes(1)) }
        thumbFile(auto).writeBytes(bytes(2))
        File(auto.path + ".bad").writeBytes(bytes(3))
        setAside(auto)
        assertEquals(setOf("Zelda.state.auto.bad"), temp.root.list()!!.toSet())
        assertArrayEquals(bytes(1), File(auto.path + ".bad").readBytes())
    }

    @Test
    fun `lack of space is told apart, also inside another error`() {
        val full = IOException("write failed: ENOSPC (No space left on device)")
        assertTrue(noSpace(full))
        assertTrue(noSpace(RomArchiveException(ArchiveProblem.Broken, full)))
        assertFalse(noSpace(RomArchiveException(ArchiveProblem.Broken, IOException("CRC"))))
        assertFalse(noSpace(null))
    }
}
