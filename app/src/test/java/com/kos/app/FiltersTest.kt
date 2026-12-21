package com.kos.app

import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class FiltersTest {
    @Test
    fun genresAreSplitAndNotRepeated() {
        assertEquals(listOf("Action", "Platform"), genresOf("action, Platform;ACTION"))
        assertEquals(listOf("Shooter", "Run and Gun"), genresOf("Shooter / Run and Gun"))
        assertEquals(emptyList<String>(), genresOf(null))
        assertEquals(listOf("Action", "Puzzle"), genresIn(listOf(Facet(listOf("Puzzle")), Facet(listOf("Action")), Facet(listOf("action")))))
    }

    @Test
    fun facetsListWhatThereIs() {
        val all = mapOf("a" to Facet(listOf("Puzzle"), 1990), "b" to Facet(listOf("Action", "puzzle"), 1980), "c" to Facet())
        assertEquals(Facets(all, listOf("Action", "Puzzle"), listOf(1980, 1990)), facetsOf(all))
    }

    @Test
    fun filtersAddUp() {
        val facet = Facet(listOf("Platform"), 1990)
        assertTrue(GameFilter().keeps(null, played = true))
        assertTrue(GameFilter(genre = "platform", decade = 1990, unplayed = true).keeps(facet, played = false))
        assertFalse(GameFilter(genre = "platform", unplayed = true).keeps(facet, played = true))
        assertFalse(GameFilter(decade = 1980).keeps(facet, played = false))
        // Sin ficha no se sabe su género ni su década.
        assertFalse(GameFilter(genre = "Platform").keeps(null, played = false))
        assertTrue(GameFilter(unplayed = true).keeps(null, played = false))
        assertFalse(GameFilter().active)
        assertEquals("Platform  ·  1990–1999  ·  Sin jugar", GameFilter("Platform", 1990, true).label("Sin jugar"))
    }

    @Test
    fun randomNeverRepeatsTheLastOne() {
        val random = Random(7)
        var last: Int? = null
        repeat(200) {
            val next = pickOther(listOf(1, 2, 3), last, random)
            assertTrue(next != last)
            last = next
        }
        assertEquals(1, pickOther(listOf(1), 1, random))
        assertNull(pickOther(emptyList<Int>(), null, random))
    }

    @Test
    fun jumpsGoByLetter() {
        val titles = listOf("1942", "Aladdin", "Asterix", "Batman", "Zelda", "Zool")
        fun go(at: Int, way: Int) = jumpTarget(titles.size, at, way, letters = true) { initialOf(titles[it]) }
        assertEquals(1, go(0, 1))
        assertEquals(3, go(1, 1))
        assertEquals(5, go(4, 1))
        assertEquals(1, go(2, -1))
        assertEquals(1, go(3, -1))
        assertEquals(0, go(1, -1))
        assertEquals(0, go(0, -1))
        assertEquals('#', initialOf("1942"))
    }

    @Test
    fun jumpsGoTenByTenInOtherOrders() {
        fun go(count: Int, at: Int, way: Int) = jumpTarget(count, at, way, letters = false) { 'x' }
        assertEquals(10, go(25, 0, 1))
        assertEquals(24, go(25, 20, 1))
        assertEquals(0, go(25, 4, -1))
        assertEquals(0, go(0, 0, 1))
    }

    @Test
    fun hiddenGamesLeaveTheLibrary() {
        val gba = SYSTEMS.first { it.id == "gba" }
        val nes = SYSTEMS.first { it.id == "nes" }
        val library = listOf(
            GameSystem(gba, listOf(Game(File("/x/uno.gba"), "Uno", null), Game(File("/x/dos.gba"), "Dos", null))),
            GameSystem(nes, listOf(Game(File("/x/uno.gba"), "Uno", null))),
        )
        assertSame(library, withoutHidden(library, emptySet()))
        val left = withoutHidden(library, setOf("gba/uno.gba"))
        assertEquals(listOf("Dos"), left[0].games.map { it.title })
        assertSame(library[1], left[1])
        assertEquals(listOf(gba), withoutHidden(library, setOf("nes/uno.gba")).map { it.def })
    }
}
