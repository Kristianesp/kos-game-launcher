package com.kos.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EffectsTest {
    private val period = 16_666_667L

    @Test
    fun `the automatic level follows the device at every limit`() {
        assertEquals(FxLevel.Fast, autoLevel(tv = false, lowRam = true, totalMb = 8000))
        assertEquals(FxLevel.Fast, autoLevel(tv = false, lowRam = false, totalMb = 2499))
        assertEquals(FxLevel.Balanced, autoLevel(tv = false, lowRam = false, totalMb = 2500))
        assertEquals(FxLevel.Balanced, autoLevel(tv = false, lowRam = false, totalMb = 4499))
        assertEquals(FxLevel.Max, autoLevel(tv = false, lowRam = false, totalMb = 4500))
        assertEquals(FxLevel.Fast, autoLevel(tv = true, lowRam = false, totalMb = 3499))
        assertEquals(FxLevel.Balanced, autoLevel(tv = true, lowRam = false, totalMb = 3500))
        assertEquals(FxLevel.Balanced, autoLevel(tv = true, lowRam = false, totalMb = 16000))
        assertEquals(FxLevel.Fast, autoLevel(tv = true, lowRam = true, totalMb = 16000))
    }

    @Test
    fun `each level sets every effect`() {
        val max = fxOf(FxLevel.Max, FxLevel.Fast, emptyMap())
        assertEquals(FxSet(Amount.Full, Amount.Full, Amount.Full, Amount.Full, Amount.Full, Amount.Full, blur = true, reflections = true), max)
        val balanced = fxOf(FxLevel.Balanced, FxLevel.Fast, emptyMap())
        assertEquals(FxSet(Amount.Some, Amount.Some, Amount.Some, Amount.Some, Amount.Some, Amount.Some, blur = false, reflections = false), balanced)
        val fast = fxOf(FxLevel.Fast, FxLevel.Max, emptyMap())
        assertEquals(FxSet(Amount.Off, Amount.Off, Amount.Off, Amount.Off, Amount.Off, Amount.Off, blur = false, reflections = false), fast)
        // Automático es el nivel que dé el aparato.
        assertEquals(balanced, fxOf(FxLevel.Auto, FxLevel.Balanced, emptyMap()))
    }

    @Test
    fun `overrides win only while customising is on`() {
        val touched = mapOf("fx_glow" to "Off", "fx_motion" to "Some", "fx_blur" to false)
        assertEquals(fxOf(FxLevel.Max, FxLevel.Max, emptyMap()), fxOf(FxLevel.Max, FxLevel.Max, touched))
        assertEquals(fxOf(FxLevel.Max, FxLevel.Max, emptyMap()), fxOf(FxLevel.Max, FxLevel.Max, touched + ("fx_custom" to false)))
        val custom = fxOf(FxLevel.Max, FxLevel.Max, touched + ("fx_custom" to true))
        assertEquals(fxOf(FxLevel.Max, FxLevel.Max, emptyMap()).copy(glow = Amount.Off, motion = Amount.Some, blur = false), custom)
        // Un valor que no existe o de otro tipo deja el del nivel.
        val odd = mapOf("fx_custom" to true, "fx_glow" to "Mucho", "fx_depth" to 3, "fx_reflections" to "no")
        assertEquals(fxOf(FxLevel.Balanced, FxLevel.Max, emptyMap()), fxOf(FxLevel.Balanced, FxLevel.Max, odd))
    }

    @Test
    fun `customising starts from the current effects`() {
        for (level in listOf(FxLevel.Max, FxLevel.Balanced, FxLevel.Fast)) {
            val now = fxOf(level, level, emptyMap())
            // Los vídeos no se retocan: siguen al nivel.
            assertEquals(now.copy(videos = Amount.Full), fxOf(FxLevel.Max, level, overridesOf(now) + ("fx_custom" to true)))
        }
    }

    @Test
    fun `old switches move once to the new settings`() {
        assertEquals(mapOf("fx_level" to "Auto"), migrateFx(mapOf("theme" to 1)))
        assertEquals(mapOf("fx_level" to "Auto"), migrateFx(mapOf("vfx" to true, "reflections" to true)))
        assertEquals(mapOf("fx_level" to "Auto", "fx_custom" to true, "fx_glow" to "Off", "fx_backdrop" to "Off"), migrateFx(mapOf("vfx" to false)))
        assertEquals(mapOf("fx_level" to "Auto", "fx_custom" to true, "fx_reflections" to false), migrateFx(mapOf("vfx" to true, "reflections" to false)))
        assertEquals(emptyMap<String, Any>(), migrateFx(mapOf("fx_level" to "Max", "vfx" to false, "reflections" to false)))
        val moved = fxOf(FxLevel.Auto, FxLevel.Max, migrateFx(mapOf("vfx" to false, "reflections" to false)))
        assertEquals(fxOf(FxLevel.Max, FxLevel.Max, emptyMap()).copy(glow = Amount.Off, backdrop = Amount.Off, reflections = false), moved)
    }

    @Test
    fun `the cap of the automatic level only lasts for its version`() {
        assertEquals(FxLevel.Balanced, capOf(capText(FxLevel.Balanced, "RC9"), "RC9"))
        assertNull(capOf(capText(FxLevel.Balanced, "RC8"), "RC9"))
        assertNull(capOf(null, "RC9"))
        assertNull(capOf("RC9|Auto", "RC9"))
        assertNull(capOf("RC9", "RC9"))
    }

    @Test
    fun `levels go down one step and stop at the last`() {
        assertEquals(FxLevel.Balanced, lower(FxLevel.Max))
        assertEquals(FxLevel.Fast, lower(FxLevel.Balanced))
        assertNull(lower(FxLevel.Fast))
    }

    /** Pasa [late] intervalos dobles y el resto justos, y devuelve la decisión. */
    private fun measure(late: Int): Boolean? {
        val tally = FrameTally()
        var at = 1_000_000_000L
        assertNull(tally.add(at, period))
        for (n in 1..FRAME_SAMPLE) {
            at += if (n <= late) period * 2 else period
            val slow = tally.add(at, period)
            if (n < FRAME_SAMPLE) assertNull(slow) else return slow
        }
        return null
    }

    @Test
    fun `more than fifteen percent of late frames is too slow`() {
        assertFalse(measure(0)!!)
        assertFalse(measure(45)!!)
        assertTrue(measure(46)!!)
        assertTrue(measure(300)!!)
    }

    @Test
    fun `rest and skipped frames do not count`() {
        val tally = FrameTally()
        var at = 1_000_000_000L
        tally.add(at, period)
        // Reposo: huecos de más de cuatro periodos.
        repeat(FRAME_SAMPLE * 2) { at += period * 5; assertNull(tally.add(at, period)) }
        // Tras [skip] el primer intervalo no se mide.
        repeat(FRAME_SAMPLE * 2) { at += period * 2; tally.skip(); assertNull(tally.add(at, period)) }
        repeat(FRAME_SAMPLE - 1) { at += period; assertNull(tally.add(at, period)) }
        assertFalse(tally.add(at + period, period)!!)
    }
}
