package com.kos.app

import android.content.Context
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/** Ficha de un juego sacada del gamelist.xml de ES-DE. Lo que no trae queda en null. */
data class GameInfo(
    val desc: String?,
    val year: String?,
    val developer: String?,
    val publisher: String?,
    val genre: String?,
    val players: String?,
    val stars: Int?,
)

/** Etiquetas del gamelist.xml que van a la ficha; el resto (path, name, imágenes…) no se guarda. */
private val INFO_TAGS = setOf("path", "desc", "releasedate", "developer", "publisher", "genre", "players", "rating")

/** Año de una fecha de ES-DE («19910823T000000»); las vacías o «not-a-date-time», null. */
fun yearOf(date: String?): String? = date?.trim()?.take(4)?.takeIf { it.length == 4 && it.all(Char::isDigit) && it.toInt() in 1950..2100 }

/** Valoración de ES-DE (0 a 1) en estrellas de 0 a 5; sin valorar, null. */
fun starsOf(rating: String?): Int? = rating?.trim()?.toFloatOrNull()?.takeIf { it > 0f }?.let { (it.coerceAtMost(1f) * 5).roundToInt() }?.takeIf { it > 0 }

/** Las estrellas para leer: llenas y vacías hasta cinco. */
fun starText(stars: Int): String = "★".repeat(stars.coerceIn(0, 5)) + "☆".repeat(5 - stars.coerceIn(0, 5))

/** Ficha a partir de las etiquetas de un <game>; null si no trae nada que enseñar. */
fun gameInfoOf(fields: Map<String, String>): GameInfo? {
    fun field(tag: String) = fields[tag]?.trim()?.takeIf { it.isNotEmpty() && !it.equals("unknown", ignoreCase = true) }
    val info = GameInfo(
        desc = field("desc")?.replace("\r\n", "\n"),
        year = yearOf(fields["releasedate"]),
        developer = field("developer"),
        publisher = field("publisher"),
        genre = field("genre"),
        players = field("players"),
        stars = starsOf(fields["rating"]),
    )
    return info.takeIf { it != EMPTY_INFO }
}

private val EMPTY_INFO = GameInfo(null, null, null, null, null, null, null)

/**
 * Fichas por sistema, leídas solo la primera vez que se abre una de ese sistema (no en el escaneo ni en la
 * foto de la biblioteca) y guardadas en memoria. Si ES-DE reescribe su gamelist.xml, se vuelve a leer.
 */
object GameInfos {
    private val cache = ConcurrentHashMap<String, Pair<Long, Map<String, GameInfo>>>()

    /** Fichas del sistema por nombre de archivo. Mira el disco: llamar fuera del hilo de la interfaz. */
    fun of(context: Context, def: SystemDef): Map<String, GameInfo> {
        val files = storageRoots(context).map { File(it, "ES-DE/gamelists/${def.id}/gamelist.xml") }.filter { it.isFile }
        // La fecha de los archivos basta para saber si hay que volver a leer: mirarla no abre nada.
        val stamp = files.fold(files.size.toLong()) { sum, f -> sum * 31 + f.lastModified() }
        cache[def.id]?.takeIf { it.first == stamp }?.let { return it.second }
        val found = HashMap<String, GameInfo>()
        for (file in files) readInfo(file, found)
        cache[def.id] = stamp to found
        return found
    }
}

/** Lee las fichas de un gamelist.xml: nombre de archivo -> ficha. */
private fun readInfo(file: File, out: MutableMap<String, GameInfo>) {
    runCatching {
        file.inputStream().use { input ->
            val parser = Xml.newPullParser()
            parser.setInput(input, null)
            val fields = HashMap<String, String>()
            var tag: String? = null
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        tag = parser.name
                        if (tag == "game") fields.clear()
                    }
                    XmlPullParser.TEXT -> if (tag in INFO_TAGS) fields[tag!!] = fields[tag].orEmpty() + parser.text
                    XmlPullParser.END_TAG -> {
                        if (parser.name == "game") {
                            val p = fields["path"]?.trim()?.substringAfterLast('/')
                            if (!p.isNullOrEmpty()) gameInfoOf(fields)?.let { out[p] = it }
                        }
                        tag = null
                    }
                }
                event = parser.next()
            }
        }
    }
}
