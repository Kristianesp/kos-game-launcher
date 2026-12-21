package com.kos.app

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrapeTest {
    private fun system(id: String, vararg names: String) = GameSystem(SYSTEMS.first { it.id == id }, names.map { Game(File("/roms/$id/$it"), it, null) })

    @Test fun `se busca desde el elegido hacia fuera y luego lo demás, sin repetir ni apps`() {
        val gb = system("gb", "a.gb", "b.gb", "c.gb", "d.gb")
        val nes = system("nes", "x.nes")
        val app = Game(File("/kos-apps/p"), "p", null, app = "p")
        val order = scrapeOrder(gb.def, gb.games + app, 2, listOf(nes, gb))
        assertEquals(listOf("c.gb", "b.gb", "d.gb", "a.gb", "x.nes"), order.map { it.second.title })
        assertEquals(emptyList<Any>(), scrapeOrder(null, emptyList(), 0, emptyList()))
    }

    @Test fun `cada carpeta se lista una vez y lo bajado se apunta`() {
        var lists = 0
        val listing = ScrapePaths.Listing { dir -> lists++; if (dir.name == "covers") arrayOf("Zelda.PNG") else null }
        val covers = File("/m/covers")
        assertEquals(File(covers, "Zelda.PNG"), listing.find(covers, "zelda.png"))
        assertNull(listing.find(covers, "Mario.png"))
        listing.add(File(covers, "Mario.png"))
        assertEquals(File(covers, "Mario.png"), listing.find(covers, "Mario.png"))
        assertNull(listing.find(File("/m/videos"), "Zelda.mp4"))
        assertNull(listing.find(File("/m/videos"), "Mario.mp4"))
        assertEquals(2, lists)
    }

    @Test fun `la búsqueda espera a que se deje de pulsar y se aparta al navegar deprisa`() {
        val pace = Pace(1_000)
        assertEquals(5_000, pace.left(1_000))
        assertEquals(0, pace.left(6_000))
        // Una pulsación suelta no es navegar deprisa.
        pace.press(10_000)
        assertFalse(pace.fast(10_010))
        assertEquals(4_000, pace.left(11_000))
        pace.press(10_100)
        assertTrue(pace.fast(10_200))
        assertFalse(pace.fast(11_100))
    }
}
