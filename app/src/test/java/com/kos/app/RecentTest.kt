package com.kos.app

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentTest {
    private fun system(id: String, vararg names: String) =
        GameSystem(SYSTEMS.first { it.id == id }, names.map { Game(File("/roms/$id/$it"), it.substringBefore('.'), null) })

    @Test fun `del más reciente al más antiguo, de cualquier sistema y solo los que siguen`() {
        val library = listOf(system("snes", "Alfa.sfc", "Beta.sfc"), system("gb", "Gama.gb"))
        val played = mapOf("snes/Alfa.sfc" to 10L, "gb/Gama.gb" to 30L, "snes/Borrado.sfc" to 40L)
        val recent = recentGames(played, library)
        assertEquals(listOf("Gama", "Alfa"), recent.map { it.title })
        assertEquals(listOf("gb", "snes"), recent.map { it.home?.id })
    }

    @Test fun `solo los diez últimos`() {
        val names = (1..15).map { "Juego$it.gb" }
        val played = names.withIndex().associate { (i, name) -> "gb/$name" to i.toLong() }
        val recent = recentGames(played, listOf(system("gb", *names.toTypedArray())))
        assertEquals((15 downTo 6).map { "Juego$it" }, recent.map { it.title })
    }

    @Test fun `un estado más viejo que el guardado del juego no se carga`() {
        assertFalse(isStale(state = 1_000_000, saved = 1_000_008)) // Lo escribe RetroArch al cerrarse.
        assertFalse(isStale(state = 1_000_000, saved = 0))
        assertFalse(isStale(state = 0, saved = 1_000_000))
        assertTrue(isStale(state = 1_000_000, saved = 1_060_000))
    }
}
