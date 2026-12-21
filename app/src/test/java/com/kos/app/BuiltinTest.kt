package com.kos.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BuiltinTest {
    @Test
    fun `the built-in launch has its own key and label`() {
        assertEquals("builtin:mgba", Launch.Builtin("mgba").key)
        assertEquals("K'Os · mGBA", Launch.Builtin("mgba").label)
        assertEquals("K'Os · FCEUmm", Launch.Builtin("fceumm").label)
        // No se confunde con el mismo núcleo en RetroArch.
        assertTrue(Launch.Builtin("mgba").key != Launch.RetroArch("mgba").key)
    }

    @Test
    fun `it is never the default and only an alternative in its systems`() {
        fun def(id: String) = SYSTEMS.first { it.id == id }
        assertEquals(Launch.RetroArch("mgba"), def("gba").launch)
        assertTrue(Launch.Builtin("mgba") in def("gba").alternatives)
        assertEquals(Launch.RetroArch("fceumm"), def("nes").launch)
        assertTrue(Launch.Builtin("fceumm") in def("nes").alternatives)
        assertTrue(SYSTEMS.none { it.launch is Launch.Builtin })
        val expected = mapOf(
            "gb" to listOf("mgba", "gambatte"), "gbc" to listOf("mgba", "gambatte"), "gba" to listOf("mgba"), "nes" to listOf("fceumm"),
            "snes" to listOf("snes9x"), "mastersystem" to listOf("genesis_plus_gx"), "megadrive" to listOf("genesis_plus_gx"),
            "gamegear" to listOf("genesis_plus_gx"), "neogeo" to listOf("fbneo"), "arcade" to listOf("fbneo"), "cps" to listOf("fbneo"),
            "cps1" to listOf("fbneo"), "cps2" to listOf("fbneo"), "cps3" to listOf("fbneo"), "psx" to listOf("pcsx_rearmed"),
            "tg16" to listOf("mednafen_pce_fast"),
        )
        val actual = SYSTEMS.associate { def -> def.id to def.alternatives.filterIsInstance<Launch.Builtin>().map { it.core } }.filterValues { it.isNotEmpty() }
        assertEquals(expected, actual)
        // Cada núcleo integrado está en la lista cerrada y tiene nombre y carpeta como en RetroArch.
        for (core in actual.values.flatten()) {
            assertEquals(core, builtinCore(core))
            assertTrue(core, coreFolder(core) != null)
        }
    }

    @Test
    fun `only the cores in the APK are allowed`() {
        assertEquals("mgba", builtinCore("mgba"))
        assertEquals("fceumm", builtinCore("fceumm"))
        assertEquals("fbneo", builtinCore("fbneo"))
        assertNull(builtinCore("bsnes"))
        assertNull(builtinCore("../../mgba"))
        assertNull(builtinCore(""))
        assertNull(builtinCore(null))
        assertEquals("libmgba_libretro_android.so", coreLibrary("mgba"))
    }

    @Test
    fun `the save is looked for in the core folder first and written to the root otherwise`() {
        val saves = File("/saves")
        val rom = File("/roms/gba/Zelda (E).gba")
        val inCore = File("/saves/mGBA/Zelda (E).srm")
        val inRoot = File("/saves/Zelda (E).srm")
        assertEquals(inCore, sramFile(rom, saves, "mGBA") { it == inCore || it == inRoot })
        assertEquals(inRoot, sramFile(rom, saves, "mGBA") { it == inRoot })
        assertEquals(inRoot, sramFile(rom, saves, "mGBA") { false })
        assertEquals(inRoot, sramFile(rom, saves, null) { it == inCore })
    }
}
