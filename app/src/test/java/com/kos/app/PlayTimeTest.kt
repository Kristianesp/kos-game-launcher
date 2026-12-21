package com.kos.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayTimeTest {
    private val hour = 3_600_000L

    @Test
    fun sessionsAreCappedAndSkipTheDark() {
        assertEquals(hour, sessionTime(0, hour, 0))
        assertEquals(hour, sessionTime(0, 3 * hour, 2 * hour))
        assertEquals(MAX_SESSION_MS, sessionTime(0, 40 * hour, 0))
        // Un reloj que va hacia atrás no resta.
        assertEquals(0L, sessionTime(5 * hour, hour, 0))
    }

    @Test
    fun closingAddsToTheGame() {
        val log = PlayLog(mapOf("gba/a.gba" to hour), PlaySession("gba/a.gba", 4, hour))
        assertEquals(PlayLog(mapOf("gba/a.gba" to 2 * hour)), closePlay(log, 4, 2 * hour, 0))
        // Reiniciado entre medias: no se sabe cuánto fue.
        assertEquals(PlayLog(mapOf("gba/a.gba" to hour)), closePlay(log, 5, 9 * hour, 0))
        // Con la hora de cierre del juego, no cuenta lo de después.
        assertEquals(PlayLog(mapOf("gba/a.gba" to hour + 5)), closePlay(log, 4, 4 * hour, 0, most = 5))
        assertEquals(PlayLog(mapOf("gba/a.gba" to 2 * hour)), closePlay(log, 4, 2 * hour, 0, most = 3 * hour))
        val idle = PlayLog(mapOf("x" to 1L))
        assertEquals(idle, closePlay(idle, 4, hour, 0))
    }

    @Test
    fun fileSurvivesTheTrip() {
        val log = PlayLog(mapOf("gba/a|b.gba" to 5L, "nes/Año 1.nes" to 7L), PlaySession("snes/x|y.sfc", 3, 99))
        assertEquals(log, decodePlay(encodePlay(log)))
        assertEquals(PlayLog(), decodePlay(""))
        assertEquals(PlayLog(mapOf("b" to 3L)), decodePlay("nada\n-4|a\n3|b\n>x|1|c\n>1|c\n5|\n"))
    }

    @Test
    fun timeReadsShort() {
        assertNull(playText(59_000))
        assertEquals("8 min", playText(8 * 60_000L))
        assertEquals("2 h", playText(2 * hour))
        assertEquals("3 h 25 min", playText(3 * hour + 25 * 60_000L))
    }
}
