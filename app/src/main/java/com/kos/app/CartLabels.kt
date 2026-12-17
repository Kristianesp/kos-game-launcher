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

    fun key(systemId: String, game: Game) = "$systemId/${game.file.nameWithoutExtension}"

    fun labelsDir(context: Context, systemId: String) = File(context.getExternalFilesDir("cartlabels"), systemId)
    fun logosDir(context: Context, systemId: String) = File(context.getExternalFilesDir("cartlogos"), systemId)

    /** Lee lo ya bajado de [systems]. Mira el disco: fuera del hilo de la interfaz; devuelve lo leído. */
    fun read(context: Context, systems: List<GameSystem>): Pair<Map<String, File>, Map<String, File>> {
        val labels = HashMap<String, File>()
        val logos = HashMap<String, File>()
        for (system in systems) {
            val id = system.def.id
            labelsDir(context, id).listFiles()?.forEach { if (!it.name.endsWith(".part")) labels["$id/${it.nameWithoutExtension}"] = it }
            logosDir(context, id).listFiles()?.forEach { if (!it.name.endsWith(".part")) logos["$id/${it.nameWithoutExtension}"] = it }
        }
        return labels to logos
    }
}
