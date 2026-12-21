package com.kos.app

import org.junit.Assert.assertEquals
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
}
