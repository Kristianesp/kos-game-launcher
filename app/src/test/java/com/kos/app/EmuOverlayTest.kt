package com.kos.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmuOverlayTest {
    @Test
    fun `la imagen queda entera y centrada en su hueco`() {
        assertEquals(Area(240, 0, 1440, 1080), fitIn(Area(0, 0, 1920, 1080), 4f / 3))
        assertEquals(Area(10, 65, 100, 50), fitIn(Area(10, 40, 100, 100), 2f))
        val room = Area(0, 0, 100, 100)
        for (bad in listOf(0f, -1f, Float.NaN, Float.POSITIVE_INFINITY)) assertEquals(room, fitIn(room, bad))
    }

    @Test
    fun `el hueco de un marco cuenta la sombra y no lo opaco`() {
        val alpha = { x: Int, y: Int -> if (x !in 10..89 || y !in 5..64) 255 else if (x < 14) 200 else 0 }
        assertEquals(Area(10, 5, 80, 60), holeOf(100, 80, alpha))
        assertEquals(Area(0, 0, 100, 80), holeOf(100, 80) { _, _ -> 0 })
    }

    @Test
    fun `una imagen sin hueco no es un marco`() {
        assertNull(holeOf(100, 80) { _, _ -> 255 })
        assertNull(holeOf(100, 80) { x, y -> if (x in 48..52 && y in 38..42) 0 else 255 })
        assertNull(holeOf(0, 0) { _, _ -> 0 })
    }

    @Test
    fun `el hueco crece con el marco`() {
        val place = fitIn(Area(0, 0, 1920, 1080), 640f / 480)
        assertEquals(Area(240, 0, 1440, 961), holeIn(place, 640, 480, Area(0, 0, 640, 427)))
    }

    @Test
    fun `el fosforo reparte los tres colores y casi no levanta el negro`() {
        for (x in 0 until 3) for (y in 0 until 1080) {
            val color = tubeColor(x, y, 1080)
            val alpha = color ushr 24
            val parts = listOf(color shr 16 and 255, color shr 8 and 255, color and 255)
            assertEquals(2, parts.count { it == 0 })
            // Sobre negro, lo que se llega a ver.
            assertTrue(parts[x] * alpha / 255 <= 29)
        }
        assertTrue((tubeColor(0, 0, 1080) ushr 24) != (tubeColor(0, 2, 1080) ushr 24))
    }

    private fun system(id: String, launch: Launch) = SystemDef(id, id, id, 0xFF000000, launch, emptyList())

    @Test
    fun `los filtros son los mismos con retroarch y con el nucleo integrado`() {
        val ra = Launch.RetroArch("fceumm")
        assertEquals(Filter.entries, filtersFor(system("nes", ra)))
        assertEquals(Filter.entries, filtersFor(system("nes", Launch.Builtin("fceumm"))))
        assertEquals(Filter.entries, filtersFor(system("cps2", ra)))
        // En 3D, con RetroArch, solo los que no cuestan; en una portátil 3D, ninguno.
        assertEquals(listOf(Filter.None, Filter.Lines, Filter.Grid, Filter.Tube), filtersFor(system("psx", ra)))
        assertEquals(listOf(Filter.None), filtersFor(system("nds", ra)))
    }

    @Test
    fun `los filtros que son una capa piden reabrir el juego y los demas no`() {
        val nes = system("nes", Launch.RetroArch("fceumm"))
        fun live(def: SystemDef, now: Filter, before: Filter) = canLive(def, now, before, Frame.Original, Frame.Original)
        assertTrue(live(nes, Filter.ZFast, Filter.None))
        assertTrue(live(nes, Filter.Tube, Filter.Tube))
        assertFalse(live(nes, Filter.Tube, Filter.None))
        assertFalse(live(nes, Filter.None, Filter.Grid))
        // En recreativas el tubo es un shader: se cambia en vivo.
        assertTrue(live(system("cps2", Launch.RetroArch("fbneo")), Filter.Tube, Filter.None))
    }

    @Test
    fun `al unir los filtros manda el del motor con el que se juega`() {
        assertEquals(10, joinedFilter(builtin = true, old = 10, now = 1))
        assertEquals(0, joinedFilter(builtin = true, old = null, now = 1))
        assertNull(joinedFilter(builtin = true, old = null, now = null))
        assertEquals(1, joinedFilter(builtin = false, old = 10, now = 1))
        assertNull(joinedFilter(builtin = false, old = 10, now = null))
    }
}
