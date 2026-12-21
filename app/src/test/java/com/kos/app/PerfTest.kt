package com.kos.app

import android.content.ComponentCallbacks2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PerfTest {
    private val running = setOf("emu", "teclado", "inicio", "asistente", "video", "tienda")

    @Test fun `se cierra lo de fondo menos lo que está en uso`() {
        val used = InUse(games = setOf("emu"), keyboard = setOf("teclado"), homes = setOf("inicio"), accessibility = setOf("asistente"))
        assertEquals(setOf("video", "tienda"), appsToClose(running, used))
        assertEquals(running, appsToClose(running, InUse()))
    }

    @Test fun `los emuladores que quedan detrás con su partida se recuerdan todos`() {
        try {
            Session.left.clear()
            Session.pkg = "retroarch"; Session.inGame = true; Session.closing = null
            Session.leave()
            // Otro juego abierto encima, con otro emulador.
            Session.pkg = "dolphin"
            Session.leave()
            // El que se cierra desde el menú no se guarda, ni el último abierto si ya se había vuelto.
            Session.pkg = "ppsspp"; Session.closing = "ppsspp"
            Session.leave()
            Session.closing = null; Session.inGame = false
            Session.leave()
            assertEquals(setOf("retroarch", "dolphin"), Session.left)
            assertEquals(setOf("tienda"), appsToClose(setOf("retroarch", "dolphin", "tienda"), InUse(games = Session.left)))
        } finally {
            Session.left.clear(); Session.pkg = null; Session.inGame = false; Session.closing = null
        }
    }

    @Test fun `con otra app sonando no se cierra ninguna, que no se sabe cuál es`() {
        assertEquals(emptySet<String>(), appsToClose(running, InUse(sounding = true)))
    }

    @Test fun `los paquetes salen de la lista de componentes de Android`() {
        assertEquals(setOf("a.b", "c.d"), packagesIn("a.b/.Uno:c.d/c.d.Dos:a.b/.Tres"))
        assertEquals(emptySet<String>(), packagesIn(null))
        assertEquals(emptySet<String>(), packagesIn("null"))
        assertEquals(emptySet<String>(), packagesIn(""))
    }

    @Test fun `el modo rendimiento manda sobre los botones rápidos`() {
        assertEquals(emptyList<String>(), paceLines(quick = false, performance = false))
        assertTrue("preemptive_frames_enable = \"true\"" in paceLines(quick = true, performance = false))
        val lines = paceLines(quick = true, performance = true)
        assertEquals(
            listOf(
                "video_threaded = \"true\"", "audio_latency = \"96\"", "rewind_enable = \"false\"", "video_frame_delay = \"0\"",
                "run_ahead_enabled = \"false\"", "preemptive_frames_enable = \"false\"",
            ),
            lines,
        )
        assertEquals(lines, paceLines(quick = false, performance = true))
    }

    @Test fun `las imágenes se sueltan sin memoria siempre y, tapado, con un juego`() {
        val hidden = ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN
        val short = ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
        assertTrue(dropsImages(short, inGame = false, low = false))
        assertTrue(dropsImages(hidden, inGame = true, low = false))
        assertTrue(dropsImages(hidden, inGame = false, low = true))
        assertFalse(dropsImages(hidden, inGame = false, low = false))
        assertFalse(dropsImages(ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE, inGame = true, low = true))
    }
}
