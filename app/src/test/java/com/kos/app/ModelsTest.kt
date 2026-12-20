package com.kos.app

import org.junit.Assert.assertEquals
import org.junit.Test

class ModelsTest {
    @Test
    fun `the stock model keeps the bare system id`() {
        assertEquals("gbc", realName("gbc", 0))
        assertEquals("snes", realName("snes", 0))
        // Un sistema sin modelos, o una posición que ya no existe, no inventa nombre.
        assertEquals("snes", realName("snes", 3))
        assertEquals("nds", realName("nds", 9))
    }

    @Test
    fun `other models add their slug and every one has an image name`() {
        assertEquals("gbc-lima", realName("gbc", 1))
        assertEquals("nds-blanca", realName("nds", 1))
        assertEquals("n3ds-snes", realName("n3ds", 1))
        val names = MODELS.flatMap { (id, all) -> all.indices.map { realName(id, it) } }
        assertEquals(names.size, names.distinct().size)
    }

    @Test
    fun `the box follows the chosen model when that model has its own`() {
        fun def(id: String) = SYSTEMS.first { it.id == id }
        modelPick["nds"] = 1; modelPick["gbc"] = 3
        assertEquals("nds-blanca", boxName(def("nds")))
        // Todos los colores de Game Boy Color comparten la caja; un sistema sin caja no inventa ninguna.
        assertEquals("gbc", boxName(def("gbc")))
        assertEquals(null, boxName(def("snes")))
        modelPick.clear()
        assertEquals("nds", boxName(def("nds")))
    }

    @Test
    fun `another image chosen for the system wins over the real photo`() {
        val gb = SYSTEMS.first { it.id == "gb" }
        val game = Game(java.io.File("/roms/gb/Alfa.gb"), "Alfa", null, java.io.File("/media/gb/physicalmedia/Alfa.png"))
        Labels.chosen.remove("gb")
        assertEquals(game.media, photoOf(gb, game))
        Labels.chosen["gb"] = COVERS_CHOICE
        assertEquals(null, photoOf(gb, game))
        Labels.chosen.remove("gb")
    }
}
