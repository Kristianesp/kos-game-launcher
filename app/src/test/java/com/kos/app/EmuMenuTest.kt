package com.kos.app

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class EmuMenuTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun `the quick state lives in K'Os own folder, by core folder and rom name`() {
        val root = File("/sdcard")
        assertEquals(File(root, "RetroArch/kos/states/mGBA/Pokemon (E).state"), stateFile(root, "mgba", File("/roms/gba/Pokemon (E).gba")))
        assertEquals(File(root, "RetroArch/kos/states/FCEUmm/Zelda.state"), stateFile(root, "fceumm", File("/roms/nes/Zelda.zip")))
        // Nunca en la carpeta de estados de RetroArch, que usa otro formato.
        assertFalse(stateFile(root, "mgba", File("/roms/gba/a.gba")).path.replace('\\', '/').contains("RetroArch/states"))
    }

    @Test
    fun `an unknown core folder falls back to the core id`() {
        assertEquals(File("/r", "RetroArch/kos/states/foo/a.state"), stateFile(File("/r"), "foo", File("a.bin")))
    }

    @Test
    fun `rows offer load only with a state and nothing but continue and exit before the game runs`() {
        assertEquals(listOf(EmuRow.Continue, EmuRow.Save, EmuRow.Load, EmuRow.Restart, EmuRow.Exit), emuRows(running = true, hasState = true))
        assertEquals(listOf(EmuRow.Continue, EmuRow.Save, EmuRow.Restart, EmuRow.Exit), emuRows(running = true, hasState = false))
        assertEquals(listOf(EmuRow.Continue, EmuRow.Exit), emuRows(running = false, hasState = true))
    }

    @Test
    fun `moving stops at both ends`() {
        assertEquals(0, moveRow(0, -1, 5))
        assertEquals(1, moveRow(0, 1, 5))
        assertEquals(4, moveRow(4, 1, 5))
        assertEquals(3, moveRow(4, -1, 5))
        // Sin la fila de cargar hay una menos.
        assertEquals(3, moveRow(3, 1, 4))
        assertEquals(0, moveRow(0, 1, 1))
        assertEquals(0, moveRow(0, 1, 0))
    }

    @Test
    fun `writing atomically replaces the file and leaves no temporary`() {
        val target = File(temp.root, "states/mGBA/game.state")
        writeAtomically(target, byteArrayOf(1, 2, 3))
        writeAtomically(target, byteArrayOf(4, 5))
        assertArrayEquals(byteArrayOf(4, 5), target.readBytes())
        assertFalse(File(target.parentFile, "game.state.tmp").exists())
    }
}
