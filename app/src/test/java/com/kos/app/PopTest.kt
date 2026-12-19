package com.kos.app

import org.junit.Assert.assertEquals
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
        for (back in Backdrop.entries - Backdrop.Console - Backdrop.Custom) {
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

    @Test
    fun whiteReadsOnAnyCustomTone() {
        for (hue in 0 until 360 step 5) for (strength in 0..100 step 25) assertTrue("$hue/$strength", contrast(Tone(hue, strength, 100).argb, white) >= 4.0)
    }

    @Test
    fun mutedTextReadsOnTheLightThemeWithAnyCustomTone() {
        for (hue in 0 until 360 step 15) for (strength in listOf(0, 50, 100)) for (light in listOf(0, 50, 100)) {
            assertTrue("$hue/$strength/$light", contrast(softened(0xFFECEBE7, Tone(hue, strength, light).argb, 0.34f), 0xFF5E626C) >= 3.6)
        }
    }

    @Test
    fun customPaintKeepsItsColoursAndSurvivesBadText() {
        val paint = Paint.START.copy(mode = PaintMode.Two).with(2, Tone(10, 20, 30))
        assertEquals(paint, Paint.read(paint.save()))
        assertEquals(listOf(paint.tones[0].argb, paint.tones[0].argb, paint.tones[2].argb, paint.tones[2].argb), paint.corners)
        assertEquals(1, paint.copy(mode = PaintMode.Solid).corners.toSet().size)
        for (bad in listOf(null, "", "Four", "Four|1,2|3,4,5|6,7,8|9,9,9", "Nope|1,2,3|1,2,3|1,2,3|1,2,3")) assertEquals(Paint.START, Paint.read(bad))
    }
}
