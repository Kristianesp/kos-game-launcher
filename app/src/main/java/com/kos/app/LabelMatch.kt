package com.kos.app

import java.text.Normalizer

/**
 * Empareja un archivo con su nombre en las listas No-Intro cuando la suma CRC32 no basta (archivo
 * renombrado, traducción, comprimido en 7z). Sin Android: se prueba aparte. Ante la duda no elige
 * ninguno: es mejor la carátula que la etiqueta de otro juego.
 */
object LabelMatch {
    private val ARTICLES = Regex("^(the|a|an|el|la|los|las|le|les|der|die|das) ")
    private val TRAILING_ARTICLE = Regex(", (the|a|an|el|la|los|las|le|les|der|die|das)$")
    private val ROMAN = mapOf("ii" to "2", "iii" to "3", "iv" to "4", "v" to "5", "vi" to "6", "vii" to "7", "viii" to "8", "ix" to "9", "x" to "10")
    private val TAG = Regex("\\(([^)]*)\\)")
    private val REV = Regex("^rev ([0-9a-z.]+)$")
    private val MARKS = Regex("\\p{M}+")
    private val NOT_ALNUM = Regex("[^\\p{L}\\p{N}]+")

    /** Versiones que nunca se eligen solas: no son el juego que salió a la venta. */
    private val UNRELEASED = setOf("beta", "proto", "demo", "sample", "kiosk", "debug", "pirate", "hack")

    /** Regiones en el orden en que se prefieren cuando el archivo no dice la suya. */
    private val REGION_ORDER = listOf("usa", "world", "europe", "japan")

    /** Si la etiqueta [found] es de la región que dice [fileName]; si no dice ninguna, cualquiera vale. */
    fun sameRegion(fileName: String, found: String): Boolean = regions(fileName).let { own -> own.isEmpty() || regions(found).any { it in own } }

    /** Clave del título: sin etiquetas entre paréntesis, acentos, artículos ni signos; números romanos como cifras. */
    fun titleKey(name: String): String {
        val title = name.substringBefore(" (").substringBefore(" [").trim()
        var plain = Normalizer.normalize(title.lowercase(), Normalizer.Form.NFKD).replace(MARKS, "")
        plain = plain.replace("&", " and ").replace(TRAILING_ARTICLE, "")
        plain = plain.replace(NOT_ALNUM, " ").trim().replace(ARTICLES, "")
        return plain.split(' ').filter { it.isNotEmpty() }.joinToString("") { ROMAN[it] ?: it }
    }

    /** Etiquetas entre paréntesis del nombre, en minúsculas. */
    private fun tags(name: String): List<String> = TAG.findAll(name).map { it.groupValues[1].lowercase().trim() }.toList()

    private fun regions(name: String): Set<String> =
        tags(name).flatMap { tag -> tag.split(',').map { it.trim() } }.filter { it in REGION_ORDER || it in OTHER_REGIONS }.toSet()

    private val OTHER_REGIONS = setOf("spain", "france", "germany", "italy", "australia", "korea", "brazil", "asia", "netherlands", "sweden", "canada", "china")

    private fun unreleased(name: String): Boolean =
        tags(name).any { tag -> tag.split(' ', ',').any { it.trim() in UNRELEASED } }

    private fun revision(name: String): String =
        tags(name).firstNotNullOfOrNull { REV.find(it)?.groupValues?.get(1) } ?: ""

    /**
     * Nombre de [candidates] que corresponde a [fileName], o null si ninguno o si quedan varios igual
     * de buenos. Primero el nombre exacto; si no, el mismo título, con la región del archivo o, si no
     * la dice, USA, World, Europe, Japan; las versiones de prueba solo si el archivo también lo es.
     */
    fun best(fileName: String, candidates: Collection<String>): String? {
        val base = fileName.substringBeforeLast('.').takeIf { '.' in fileName && fileName.substringAfterLast('.').length <= 4 } ?: fileName
        candidates.firstOrNull { it.equals(base, ignoreCase = true) }?.let { return it }
        val key = titleKey(base)
        if (key.isEmpty()) return null
        var same = candidates.filter { titleKey(it) == key }
        if (same.isEmpty()) return null
        if (!unreleased(base)) same = same.filter { !unreleased(it) }.ifEmpty { return null }
        val own = regions(base)
        if (own.isNotEmpty()) {
            val mine = same.filter { regions(it).any { r -> r in own } }
            if (mine.isNotEmpty()) same = mine
        }
        val rank = { name: String -> regions(name).minOfOrNull { REGION_ORDER.indexOf(it).takeIf { i -> i >= 0 } ?: REGION_ORDER.size } ?: REGION_ORDER.size + 1 }
        val top = same.minOf(rank)
        same = same.filter { rank(it) == top }
        if (same.size > 1) {
            // Revisiones del mismo juego: la más reciente.
            val latest = same.map { revision(it) }.maxWithOrNull(compareBy({ it.toIntOrNull() ?: -1 }, { it })) ?: ""
            same = same.filter { revision(it) == latest }
        }
        return same.singleOrNull()
    }
}
