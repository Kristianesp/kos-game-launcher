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
        assertEquals(listOf(EmuRow.Continue, EmuRow.Save, EmuRow.Load, EmuRow.Filter, EmuRow.Restart, EmuRow.Exit), emuRows(running = true, hasState = true))
        assertEquals(listOf(EmuRow.Continue, EmuRow.Save, EmuRow.Filter, EmuRow.Restart, EmuRow.Exit), emuRows(running = true, hasState = false))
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
    fun `slot one is the existing state file and the others sit next to it`() {
        val base = File("/r/RetroArch/kos/states/mGBA/Zelda.state")
        assertEquals(base, slotFile(base, 1))
        assertEquals(File("/r/RetroArch/kos/states/mGBA/Zelda.state2"), slotFile(base, 2))
        assertEquals(File("/r/RetroArch/kos/states/mGBA/Zelda.state4"), slotFile(base, STATE_SLOTS))
        assertEquals((1..STATE_SLOTS).map { slotFile(base, it) }.toSet().size, STATE_SLOTS)
    }

    @Test
    fun `disc and options rows appear only when there is something to change`() {
        assertEquals(
            listOf(EmuRow.Continue, EmuRow.Save, EmuRow.Load, EmuRow.Disk, EmuRow.Filter, EmuRow.Options, EmuRow.Restart, EmuRow.Exit),
            emuRows(running = true, hasState = true, disks = 2, options = true),
        )
        assertEquals(listOf(EmuRow.Continue, EmuRow.Save, EmuRow.Filter, EmuRow.Restart, EmuRow.Exit), emuRows(running = true, hasState = false, disks = 1))
        assertEquals(listOf(EmuRow.Continue, EmuRow.Exit), emuRows(running = false, hasState = false, disks = 3, options = true))
    }

    @Test
    fun `values wrap around`() {
        assertEquals(1, cycle(0, 1, 4))
        assertEquals(3, cycle(0, -1, 4))
        assertEquals(0, cycle(3, 1, 4))
        assertEquals(0, cycle(0, 1, 0))
        // Ranuras de 1 a 4.
        assertEquals(4, cycle(1 - 1, -1, STATE_SLOTS) + 1)
    }

    @Test
    fun `core options come from the libretro description`() {
        assertEquals(
            CoreOption("mgba_skip_bios", "Skip BIOS intro", listOf("OFF", "ON"), "ON"),
            coreOption("mgba_skip_bios", "ON", "Skip BIOS intro; OFF|ON"),
        )
        // Un valor que no es de la lista se muestra como el de fábrica, el primero.
        assertEquals("1x", coreOption("k", "9x", "Scale; 1x|2x (native)")?.value)
        assertEquals(listOf("1x", "2x (native)"), coreOption("k", null, "Scale; 1x|2x (native)")?.values)
        // Sin nombre, la clave; sin valores o sin descripción, nada.
        assertEquals("k", coreOption("k", "a", "; a|b")?.name)
        assertNull(coreOption("k", "a", "Only; a"))
        assertNull(coreOption("k", "a", ""))
        assertNull(coreOption("k", "a", null))
        assertNull(coreOption(null, "a", "X; a|b"))
    }

    @Test
    fun `many options are grouped by category`() {
        fun option(key: String, category: String = "") = CoreOption(key, key, listOf("a", "b"), "a", category)
        // Pocas opciones: una sola lista, aunque el núcleo traiga categorías.
        val few = listOf(option("c_a", "Video"), option("c_b", "Audio"))
        assertEquals(listOf("", ""), categorize(few, "Other").map { it.category })
        assertEquals(emptyList<String>(), optionCategories(categorize(few, "Other"), "Other"))
        // Las del núcleo mandan; las que no tienen van a «Otras», al final.
        val declared = listOf(option("c_x")) + (1..8).map { option("c_v$it", "Video") } + (1..8).map { option("c_a$it", "Audio") }
        assertEquals(listOf("Video", "Audio", "Other"), optionCategories(categorize(declared, "Other"), "Other"))
        // Sin categorías, se deducen de las claves: el grupo tras el nombre del núcleo, sin número final.
        val keys = (1..8).map { "swan_GPU_o$it" } + (1..4).map { "swan_Controller1_o$it" } + (1..4).map { "swan_Controller2_o$it" } +
            listOf("swan_gpu_x", "swan_gpu_y", "swan_display_a", "swan_display_b", "swan_Alone_z", "swan_single")
        val guessed = categorize(keys.map { option(it) }, "Other")
        assertEquals(listOf("GPU", "Controller", "Display", "Other"), optionCategories(guessed, "Other"))
        assertEquals(10, guessed.count { it.category == "GPU" })
        assertEquals(8, guessed.count { it.category == "Controller" })
        assertEquals(2, guessed.count { it.category == "Other" })
        // Si todo cae en la misma, no hay categorías.
        val same = (1..20).map { option("core_o$it") }
        assertEquals(emptyList<String>(), optionCategories(categorize(same, "Other"), "Other"))
    }

    @Test
    fun `stepping an option wraps through its values`() {
        val option = CoreOption("k", "K", listOf("a", "b", "c"), "a")
        assertEquals("b", option.step(1).value)
        assertEquals("c", option.step(-1).value)
        assertEquals("a", option.step(1).step(1).step(1).value)
    }

    @Test
    fun `saved options are kept per core`() {
        val all = mapOf(
            optionPref("mgba", "b") to "2", optionPref("mgba", "a") to "1", optionPref("fceumm", "a") to "x",
            "mgba:" to "vacía", "mgba:n" to 3,
        )
        assertEquals(listOf("a" to "1", "b" to "2"), savedOptions("mgba", all))
        assertEquals(listOf("a" to "x"), savedOptions("fceumm", all))
        assertTrue(savedOptions("snes9x", all).isEmpty())
    }

    @Test
    fun `the options window keeps the chosen one in view`() {
        assertEquals(0, listWindow(0, 20, 7))
        assertEquals(0, listWindow(3, 20, 7))
        assertEquals(1, listWindow(4, 20, 7))
        assertEquals(13, listWindow(19, 20, 7))
        assertEquals(0, listWindow(4, 5, 7))
        for (selected in 0 until 20) assertTrue(selected - listWindow(selected, 20, 7) in 0 until 7)
    }

    @Test
    fun `long texts are clipped`() {
        assertEquals("abc", clip("abc", 5))
        assertEquals("abcd…", clip("abcdefgh", 5))
    }

    @Test
    fun `each pad gets the next port in the order it is first used`() {
        val order = ArrayList<Int>()
        assertEquals(0, padPort(order, 7))
        assertEquals(1, padPort(order, 3))
        assertEquals(0, padPort(order, 7))
        assertEquals(2, padPort(order, 9, ports = 3))
        // Sin puertos libres, al jugador 1.
        assertEquals(0, padPort(order, 11, ports = 3))
        assertEquals(listOf(7, 3, 9), order)
    }

    @Test
    fun `writing atomically replaces the file and leaves no temporary`() {
        val target = File(temp.root, "states/mGBA/game.state")
        writeAtomically(target, byteArrayOf(1, 2, 3))
        writeAtomically(target, byteArrayOf(4, 5))
        assertArrayEquals(byteArrayOf(4, 5), target.readBytes())
        assertFalse(File(target.parentFile, "game.state.tmp").exists())
    }

    @Test
    fun `the saved filter keeps its meaning, old ones keep their place and the new CRT ones go last`() {
        val old = listOf(EmuFilter.None, EmuFilter.Crt, EmuFilter.Lcd, EmuFilter.Sharp, EmuFilter.Smooth, EmuFilter.Lines)
        assertEquals(old, EmuFilter.entries.take(old.size))
        assertEquals(listOf(EmuFilter.ZFast, EmuFilter.CrtPi, EmuFilter.Easymode, EmuFilter.Grid, EmuFilter.Tube), EmuFilter.entries.drop(old.size))
        assertEquals(listOf("zFast CRT", "CRT-Pi", "CRT EasyMode"), EmuFilter.entries.drop(old.size).take(3).map { it.label })
    }

    @Test
    fun `the grid darkens between cells, evenly on any screen`() {
        for (length in listOf(480, 720, 1080, 1240, 2160)) for (cells in listOf(144, 160, 240)) {
            val marks = (0 until length).map { gridAlpha(it, length, cells, 110) }
            assertTrue(marks.all { it in 0..110 })
            // La misma luz en una punta que en la otra: sin bandas.
            val means = marks.chunked(length / 4).filter { it.size == length / 4 }.map { it.average() }
            assertEquals(means.min(), means.max(), 2.0)
        }
        // Más nítida, más estrecha: oscurece menos en conjunto.
        assertTrue((0 until 1080).sumOf { gridAlpha(it, 1080, 160, 110, sharp = 3) } < (0 until 1080).sumOf { gridAlpha(it, 1080, 160, 110) })
    }
}
