package com.kos.app

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class ShelvesTest {
    private fun system(id: String, vararg paths: String) =
        GameSystem(SYSTEMS.first { it.id == id }, paths.map { Game(File("/$it"), File(it).name.substringBefore('.'), null) })

    private val library = listOf(system("gb", "sd/gb/Tetris.gb", "sd/gb/Alfa.gb", "int/gb/Alfa.gb"), system("nes", "sd/nes/Tetris.nes", "sd/nes/Beta.nes"))

    @Test fun `una colección saca sus juegos por clave, con su sistema y en orden`() {
        val games = shelfGames(listOf("nes/Tetris.nes", "gb/Tetris.gb", "gb/Alfa.gb", "gb/Borrado.gb", "gb/Tetris.gb"), library)
        // El mismo archivo en dos memorias sale dos veces; con el mismo título, en el orden de la biblioteca.
        assertEquals(listOf("/sd/gb/Alfa.gb", "/int/gb/Alfa.gb", "/sd/gb/Tetris.gb", "/sd/nes/Tetris.nes").map(::File), games.map { it.file })
        assertEquals(listOf("gb", "gb", "gb", "nes"), games.map { it.home?.id })
    }

    @Test fun `favoritos y colecciones delante, lo encontrado sin lo oculto y la música al final`() {
        val app = Game(File("/kos-apps/x.y"), "Port", null, app = "x.y")
        val apps = Shelf("s-apps", "Ports", true, listOf("x.y"), 0)
        val mixed = Shelf("s-mix", "Mezcla", false, listOf("nes/Beta.nes", "gb/Tetris.gb"), 0)
        val systems = assembleSystems(library, setOf("nes"), setOf("gb/Tetris.gb", "nes/Beta.nes", "s-apps/x.y"), listOf(apps, mixed), mapOf("s-apps" to GameSystem(shelfDef(apps), listOf(app))))
        assertEquals(listOf(FAVORITES, "s-apps", "s-mix", "gb", MUSIC), systems.map { it.def.id })
        assertEquals(listOf("Port", "Tetris"), systems[0].games.map { it.title })
        assertEquals(listOf("Tetris"), systems[2].games.map { it.title })
    }

    @Test fun `sin juegos ni colecciones no hay nada, ni la música`() {
        assertEquals(emptyList<GameSystem>(), assembleSystems(emptyList(), emptySet(), emptySet(), emptyList(), emptyMap()))
    }
}
