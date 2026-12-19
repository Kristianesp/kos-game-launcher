package com.kos.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PopTest {
    private val white = 0xFFFFFFFFL

    @Test
    fun whiteReadsOnEveryPopColour() {
        // Cada consola, con su color y con los grises claros de algunas paletas (Dreamcast, 3DS).
        for (def in SYSTEMS) for ((top, bottom) in listOf(popPair(def.color, def.color, def.color), popPair(0xFFE8E4DA, 0xFFB9BCC2, def.color))) {
            assertTrue(def.id, contrast(top, white) >= 4.0)
            assertTrue(def.id, contrast(bottom, white) >= 4.0)
        }
    }

    @Test
    fun greyGivesWayToTheSystemColour() {
        // Game Boy: el gris de la carcasa cede al magenta del sistema.
        val color = vivid(0xFFB9B8B0, 0xFFA51E5C)
        val r = color shr 16 and 0xFF
        val g = color shr 8 and 0xFF
        assertTrue(r > g + 80)
    }

    @Test
    fun bothEndsOfTheGradientDiffer() {
        // NES: gris arriba y rojo abajo, el mismo que el del sistema; la punta de abajo cambia de tono.
        val (top, bottom) = popPair(0xFF9E9FA6, 0xFFC8343A, 0xFFC8343A)
        assertNotEquals(top, bottom)
    }

    @Test
    fun onlySystemAccentsWashPanelsStrongly() {
        for (def in SYSTEMS) assertTrue(def.id, washesStrong(popPair(def.color, def.color, def.color).first))
        // El recambio sin sistema del tema Pop, casi blanco: tiñe lo de siempre.
        assertFalse(washesStrong(0xFFF0ECF8))
    }

    @Test
    fun darkInkOnlyOnLightColours() {
        assertTrue(darkInkOn(0xFFB9BCC2))
        assertTrue(darkInkOn(0xFFFFE066))
        assertFalse(darkInkOn(0xFF2A6FD6))
        assertFalse(darkInkOn(0xFFA51E5C))
    }

    @Test
    fun whiteReadsOnEveryBackdropAndAccent() {
        for (back in Backdrop.entries - Backdrop.Console) {
            assertTrue(back.name, contrast(back.top, white) >= 4.0 && contrast(back.bottom, white) >= 4.0)
            assertTrue(back.name, washesStrong(fixedAccent(AccentPick.Auto, back, true)!!))
        }
        for (accent in AccentPick.entries - AccentPick.Auto - AccentPick.Console) assertTrue(accent.name, washesStrong(fixedAccent(accent, Backdrop.Console, true)!!))
    }

    @Test
    fun consoleColoursUnlessSomethingIsChosen() {
        assertNull(fixedAccent(AccentPick.Auto, Backdrop.Console, true))
        assertNull(fixedAccent(AccentPick.Console, Backdrop.Ocean, true))
    }
}
