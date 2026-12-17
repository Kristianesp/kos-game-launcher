package com.kos.app

import android.content.Context
import androidx.compose.runtime.mutableStateMapOf
import java.io.File

/**
 * Etiquetas reales de los cartuchos (el escaneo de la pegatina) y logos para el hueco del título,
 * bajados por K'Os a su propia carpeta. No tocan nada del usuario: carátulas, etiquetas elegidas a
 * mano y medios de ES-DE siguen donde estaban y mandan sobre estas.
 */
object CartLabels {
    /** Etiquetas bajadas: «sistema/nombre del archivo sin extensión» -> imagen. */
    val images = mutableStateMapOf<String, File>()

    /** Logos bajados para el hueco del título, con la misma clave. */
    val logos = mutableStateMapOf<String, File>()

    /** Juegos que llevan la imagen de otra región a falta de la suya: se enseña, pero la suya se sigue buscando. */
    val borrowed: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    fun key(systemId: String, game: Game) = "$systemId/${game.file.nameWithoutExtension}"

    /** Clave de [borrowed]: la etiqueta y el logo van por separado. */
    fun lent(key: String, logo: Boolean) = if (logo) "logo:$key" else key

    fun labelsDir(context: Context, systemId: String) = File(context.getExternalFilesDir("cartlabels"), systemId)
    fun logosDir(context: Context, systemId: String) = File(context.getExternalFilesDir("cartlogos"), systemId)

    /**
     * Lee lo ya bajado de [systems]. Mira el disco: fuera del hilo de la interfaz; devuelve lo leído.
     * Cada imagen se guarda con el nombre del archivo del juego; si en esta consola el juego se llama
     * distinto (copiadas de otra, o renombrado), se empareja por título con [LabelMatch.best]: misma
     * región si la hay y, ante la duda, ninguna.
     */
    fun read(context: Context, systems: List<GameSystem>): Pair<Map<String, File>, Map<String, File>> {
        val labels = HashMap<String, File>()
        val logos = HashMap<String, File>()
        borrowed.clear()
        val dirs = HashMap<String, Pair<Map<String, File>, Map<String, File>>>()
        fun files(id: String) = dirs.getOrPut(id) {
            fun list(dir: File) = dir.listFiles()?.filter { !it.name.endsWith(".part") }?.associateBy { it.nameWithoutExtension }.orEmpty()
            list(labelsDir(context, id)) to list(logosDir(context, id))
        }
        // Por título, para buscar solo entre los del mismo nombre.
        val byTitle = HashMap<Pair<String, Boolean>, Map<String, List<String>>>()
        fun match(id: String, logo: Boolean, game: Game): File? {
            val all = if (logo) files(id).second else files(id).first
            all[game.file.nameWithoutExtension]?.let { return it }
            if (all.isEmpty()) return null
            val groups = byTitle.getOrPut(id to logo) { all.keys.groupBy { LabelMatch.titleKey(it) } }
            val same = groups[LabelMatch.titleKey(game.file.nameWithoutExtension)] ?: return null
            val found = LabelMatch.best(game.file.name, same) ?: return null
            if (!LabelMatch.sameRegion(game.file.name, found)) borrowed += lent(key(id, game), logo)
            return all[found]
        }
        for (system in systems) for (game in system.games) {
            val id = (game.home ?: system.def).id
            val key = key(id, game)
            if (key !in labels) match(id, false, game)?.let { labels[key] = it }
            if (key !in logos) match(id, true, game)?.let { logos[key] = it }
        }
        return labels to logos
    }
}
