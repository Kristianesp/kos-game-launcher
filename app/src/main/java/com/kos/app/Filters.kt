package com.kos.app

import kotlin.random.Random

// Filtros, saltos y juego al azar de la lista de juegos. Lógica pura: se prueba en la JVM.

/** Lo que se mira de un juego para filtrar: sus géneros y su década (1990), sacados de su ficha ([GameInfo]). */
data class Facet(val genres: List<String> = emptyList(), val decade: Int? = null)

/** Filtro puesto en la lista de un sistema. Dura lo que la sesión: no se guarda. */
data class GameFilter(val genre: String? = null, val decade: Int? = null, val unplayed: Boolean = false) {
    val active: Boolean get() = genre != null || decade != null || unplayed
}

private val GENRE_CUT = Regex("\\s*[,;|/]\\s*")

/** Los géneros de una ficha, uno a uno: ES-DE los trae juntos («Action, Platform» o «Shooter / Run and Gun»). */
fun genresOf(text: String?): List<String> =
    text.orEmpty().split(GENRE_CUT).map { it.trim() }.filter { it.isNotEmpty() }.map { it.replaceFirstChar(Char::uppercaseChar) }.distinctBy { it.lowercase() }

fun facetOf(info: GameInfo?): Facet = Facet(genresOf(info?.genre), info?.year?.toIntOrNull()?.let { it / 10 * 10 })

/** Los géneros que hay, sin repetir aunque cambien las mayúsculas y en orden alfabético. */
fun genresIn(facets: Collection<Facet>): List<String> = facets.flatMap { it.genres }.distinctBy { it.lowercase() }.sortedBy { it.lowercase() }

fun decadesIn(facets: Collection<Facet>): List<Int> = facets.mapNotNull { it.decade }.distinct().sorted()

/** Las fichas de un sistema, por clave de juego, con los géneros y décadas que hay entre ellas ya sacados. */
data class Facets(val of: Map<String, Facet>, val genres: List<String>, val decades: List<Int>)

fun facetsOf(all: Map<String, Facet>): Facets = Facets(all, genresIn(all.values), decadesIn(all.values))

fun decadeText(decade: Int): String = "$decade–${decade + 9}"

/** Si un juego pasa el filtro. Uno sin ficha ([facet] null) no tiene género ni década que cumplir. */
fun GameFilter.keeps(facet: Facet?, played: Boolean): Boolean =
    (genre == null || facet?.genres.orEmpty().any { it.equals(genre, ignoreCase = true) }) &&
        (decade == null || facet?.decade == decade) && !(unplayed && played)

/** El filtro en una línea, para el distintivo de la lista: «Platform · 1990–1999 · Sin jugar». [unplayed]: cómo se dice esto último. */
fun GameFilter.label(unplayed: String): String =
    listOfNotNull(genre, decade?.let { decadeText(it) }, unplayed.takeIf { this.unplayed }).joinToString("  ·  ")

/** Uno al azar de [items] que no sea [last], salvo que no haya otro. Null si no hay ninguno. */
fun <T> pickOther(items: List<T>, last: T?, random: Random = Random.Default): T? =
    items.filter { it != last }.ifEmpty { items }.randomOrNull(random)

/** Cuántos juegos avanza el salto cuando la lista no va por orden alfabético. */
const val JUMP_GAMES = 10

/** Letra por la que salta un título: los números y signos cuentan todos como uno. */
fun initialOf(title: String): Char = title.trimStart().firstOrNull()?.uppercaseChar()?.takeIf { it.isLetter() } ?: '#'

/**
 * Adónde lleva L1 (-1) o R1 (1) desde [at] en una lista de [count]: con [letters], al primero de la letra anterior o
 * siguiente (yendo atrás, antes al principio de la suya); si no, [JUMP_GAMES] juegos.
 */
fun jumpTarget(count: Int, at: Int, direction: Int, letters: Boolean, initial: (Int) -> Char): Int {
    if (count == 0) return 0
    val last = count - 1
    if (!letters) return (at + JUMP_GAMES * direction).coerceIn(0, last)
    val here = initial(at)
    if (direction > 0) return (at + 1..last).firstOrNull { initial(it) != here } ?: last
    val start = (at downTo 0).takeWhile { initial(it) == here }.last()
    if (start < at || start == 0) return start
    return (start - 1 downTo 0).takeWhile { initial(it) == initial(start - 1) }.last()
}

/** La biblioteca sin los juegos ocultos ([hidden], por clave «sistema/archivo»); un sistema que se queda sin ninguno no sale. Sus archivos no se tocan. */
fun withoutHidden(library: List<GameSystem>, hidden: Set<String>): List<GameSystem> {
    if (hidden.isEmpty()) return library
    val touched = hidden.mapTo(HashSet()) { it.substringBefore('/') }
    return library.mapNotNull { system ->
        if (system.def.id !in touched) return@mapNotNull system
        val left = system.games.filter { "${system.def.id}/${it.file.name}" !in hidden }
        if (left.size == system.games.size) system else if (left.isEmpty()) null else GameSystem(system.def, left)
    }
}

/** Posición que tuvo la vista «Cartucho o disco», que ahora es solo una imagen ([Covers.Media]). */
private const val OLD_MEDIA_VIEW = 3

/** Vista e imagen guardadas ([view], [covers]) sin aquella vista: quien la tenía puesta sigue viendo lo mismo, en fila y con el soporte. */
fun migrateView(view: Int, covers: Int): Pair<Int, Int> =
    if (view == OLD_MEDIA_VIEW) ViewMode.Row.ordinal to Covers.Media.ordinal else view to covers
