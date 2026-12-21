package com.kos.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmuPerfTest {
    @Test
    fun `a screen with 60 and 120 stays one to one`() {
        assertEquals(60f, pickRate(listOf(120f, 60f), 60f))
        assertEquals(60f, pickRate(listOf(120f, 60f), 59.7275f))
        assertEquals(60f, pickRate(listOf(60f, 120f), 60.0988f))
        assertEquals(59.94f, pickRate(listOf(59.94f, 60f), 59.73f))
    }

    @Test
    fun `a rate that already fits is kept`() {
        val tv = listOf(50f, 59.94f, 60f)
        assertEquals(60f, pickRate(tv, 59.7275f, now = 60f))
        assertEquals(59.94f, pickRate(tv, 60.0988f, now = 59.94f))
        // Si no casa uno a uno, se cambia.
        assertEquals(50f, pickRate(tv, 50.007f, now = 60f))
        assertEquals(60f, pickRate(listOf(60f, 120f), 60f, now = 120f))
        assertEquals(60f, pickRate(listOf(50f, 60f), 60f, now = 59.94f))
    }

    @Test
    fun `a tapped row stays under the finger`() {
        assertEquals(0, heldWindow(null, selected = 0, count = 10, size = 7))
        assertEquals(0, heldWindow(0, selected = 5, count = 10, size = 7))
        // Fuera de la vista, o con una lista más corta: como siempre.
        assertEquals(listWindow(8, 10, 7), heldWindow(0, selected = 8, count = 10, size = 7))
        assertEquals(0, heldWindow(3, selected = 4, count = 5, size = 7))
    }

    @Test
    fun `PAL games go to 50 when there is one`() {
        assertEquals(50f, pickRate(listOf(50f, 60f), 50.007f))
        assertEquals(60f, pickRate(listOf(50f, 60f), 59.83f))
        assertEquals(100f, pickRate(listOf(60f, 100f), 50f))
        // Sin nada que case, a igual distancia el de menos repeticiones.
        assertEquals(60f, pickRate(listOf(60f, 120f), 50f))
    }

    @Test
    fun `a single rate, 90 and 144`() {
        assertEquals(60f, pickRate(listOf(60f), 50f))
        assertEquals(60f, pickRate(listOf(60f, 90f), 60f))
        assertEquals(90f, pickRate(listOf(90f), 60f))
        assertEquals(60f, pickRate(listOf(60f, 90f, 120f, 144f), 60f))
        assertEquals(120f, pickRate(listOf(90f, 120f, 144f), 60f))
        assertEquals(144f, pickRate(listOf(60f, 144f), 50f))
    }

    @Test
    fun `with no known rate nothing is asked`() {
        assertNull(pickRate(listOf(60f), 0f))
        assertNull(pickRate(listOf(60f), Float.NaN))
        assertNull(pickRate(emptyList(), 60f))
    }

    @Test
    fun `the output drops to 720 lines keeping its shape`() {
        assertEquals(1280 to 720, outputSize(1920, 1080, OutputSize.Auto, perf = true, heavy = true))
        assertNull(outputSize(1920, 1080, OutputSize.Auto, perf = true, heavy = false))
        assertNull(outputSize(1920, 1080, OutputSize.Auto, perf = false, heavy = true))
        assertEquals(1280 to 720, outputSize(3840, 2160, OutputSize.P720, perf = false, heavy = false))
        assertEquals(960 to 720, outputSize(1440, 1080, OutputSize.P720, perf = false, heavy = false))
        assertNull(outputSize(1920, 1080, OutputSize.Full, perf = true, heavy = true))
        assertNull(outputSize(1280, 720, OutputSize.P720, perf = true, heavy = true))
        assertNull(outputSize(0, 0, OutputSize.P720, perf = true, heavy = true))
    }

    @Test
    fun `audio latency is higher only on slow devices without low latency`() {
        assertEquals(AudioLatency.High, usualLatency(perf = true, lowLatency = false))
        assertEquals(AudioLatency.Normal, usualLatency(perf = true, lowLatency = true))
        assertEquals(AudioLatency.Normal, usualLatency(perf = false, lowLatency = false))
        // Alta es siempre más que lo del motor: 4 fotogramas, u 8 antes de Android 8.1.
        assertEquals(0f, audioFrames(AudioLatency.Normal, 34))
        assertTrue(audioFrames(AudioLatency.High, 34) > 4f && audioFrames(AudioLatency.High, 26) > 8f)
        assertTrue(audioFrames(AudioLatency.Low, 34) < 4f && audioFrames(AudioLatency.Low, 26) < 8f)
    }

    @Test
    fun `profiles touch only what the core declares and the player has not chosen`() {
        val skip = CoreOption("pcsx_rearmed_frameskip_type", "Frameskip", listOf("disabled", "auto"), "disabled")
        val neon = CoreOption("pcsx_rearmed_neon_enhancement_enable", "Enhanced", listOf("disabled", "enabled"), "enabled")
        assertEquals(listOf(skip.key to "auto", neon.key to "disabled"), profileChanges("pcsx_rearmed", listOf(skip, neon), emptySet()))
        assertEquals(listOf(neon.key to "disabled"), profileChanges("pcsx_rearmed", listOf(skip, neon), setOf(skip.key)))
        // Ya puesta, sin ese valor o sin esa opción: nada.
        assertTrue(profileChanges("pcsx_rearmed", listOf(skip.copy(value = "auto"), neon.copy(values = listOf("a", "b"))), emptySet()).isEmpty())
        assertTrue(profileChanges("pcsx_rearmed", emptyList(), emptySet()).isEmpty())
        assertTrue(profileChanges("fceumm", listOf(skip), emptySet()).isEmpty())
        assertTrue(PERF_PROFILES.keys.all { it in BUILTIN_CORES })
    }

    @Test
    fun `the new menu rows show up when they apply`() {
        assertEquals(
            listOf(EmuRow.Continue, EmuRow.Save, EmuRow.Load, EmuRow.Undo, EmuRow.Speed, EmuRow.Filter, EmuRow.Settings, EmuRow.Restart, EmuRow.Exit),
            emuRows(running = true, hasState = true, undo = true, extras = true),
        )
        assertEquals(listOf(EmuRow.Continue, EmuRow.Exit), emuRows(running = false, hasState = true, undo = true, extras = true))
    }

    @Test fun refrescosPorFotograma() {
        assertEquals(1, refreshesPerFrame(60f, 60.0988f))
        assertEquals(2, refreshesPerFrame(120.00001f, 60.0988f))
        assertEquals(2, refreshesPerFrame(120f, 59.7275f))
        assertEquals(3, refreshesPerFrame(180f, 60f))
        // Sin múltiplo exacto manda el temporizador.
        assertEquals(1, refreshesPerFrame(120f, 50f))
        assertEquals(1, refreshesPerFrame(90f, 60f))
        assertEquals(1, refreshesPerFrame(120f, 0f))
    }
}
