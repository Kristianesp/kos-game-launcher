package com.kos.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GameInfoTest {
    @Test fun `año de la fecha de ES-DE`() {
        assertEquals("1991", yearOf("19910823T000000"))
        assertNull(yearOf("not-a-date-time"))
        assertNull(yearOf(""))
        assertNull(yearOf(null))
    }

    @Test fun `valoración en estrellas`() {
        assertEquals(4, starsOf("0.8"))
        assertEquals(5, starsOf("1"))
        assertNull(starsOf("0"))
        assertNull(starsOf("x"))
        assertEquals("★★★★☆", starText(4))
    }

    @Test fun `ficha con lo que hay y sin ficha si no hay nada`() {
        val info = gameInfoOf(mapOf("path" to "./Zelda.sfc", "desc" to "  Link\r\nvuelve  ", "releasedate" to "19911121T000000", "genre" to "Aventura", "developer" to "unknown"))
        assertEquals(GameInfo("Link\nvuelve", "1991", null, null, "Aventura", null, null), info)
        assertNull(gameInfoOf(mapOf("path" to "./Zelda.sfc", "name" to "Zelda", "rating" to "0")))
    }

    @Test fun `buscar sin acentos ni mayúsculas, con títulos normalizados una vez`() {
        val items = listOf(PickItem("snes/a", "Pokémon Stadium", "N64"), PickItem("gb/b", "Tetris", "GB"))
        val picker = Picker(Pick.Play, null, "", items, emptySet())
        picker.text = "POKEMON sta"
        assertEquals(listOf("snes/a"), picker.results().map { it.id })
        picker.text = ""
        assertEquals(2, picker.results().size)
    }
}
