package com.kos.app

import android.content.Context
import android.os.Environment
import java.io.File

/**
 * Opción con la que un núcleo de RetroArch dice a los juegos el idioma de la consola. Solo van los
 * que traen uno fijo (inglés): melonDS DS, DeSmuME y PPSSPP ya siguen al idioma de RetroArch, y las
 * demás consolas no tienen idioma de sistema.
 */
internal class CoreLanguage(val key: String, val values: Map<Lang, String>)

private val NAMES = mapOf(Lang.En to "English", Lang.Es to "Spanish", Lang.Fr to "French", Lang.De to "German", Lang.It to "Italian")

internal val CORE_LANGUAGES = mapOf(
    "flycast" to CoreLanguage("reicast_language", NAMES),
    "melonds" to CoreLanguage("melonds_language", NAMES),
    "dolphin" to CoreLanguage("dolphin_language", mapOf(Lang.En to "1", Lang.De to "2", Lang.Fr to "3", Lang.Es to "4", Lang.It to "5")),
)

/**
 * Deja el idioma [lang] en el texto de un archivo de opciones. Solo cambia lo que el núcleo trae de
 * fábrica (o nada) y lo que K'Os puso antes ([before]): si el jugador eligió otro, se respeta.
 * Devuelve null si no hay nada que escribir.
 */
internal fun withLanguage(text: String, option: CoreLanguage, lang: Lang, before: Lang?): String? {
    val wanted = option.values[lang] ?: return null
    val line = Regex("(?m)^${Regex.escape(option.key)} *= *\"([^\"]*)\"")
    val current = line.find(text)?.groupValues?.get(1)
    if (current == wanted) return null
    if (current == null) {
        if (wanted == option.values[Lang.En]) return null
        return (if (text.isEmpty() || text.endsWith("\n")) text else "$text\n") + "${option.key} = \"$wanted\"\n"
    }
    if (current != option.values[Lang.En] && current != before?.let(option.values::get)) return null
    return line.replace(text, Regex.escapeReplacement("${option.key} = \"$wanted\""))
}

/**
 * Pone el núcleo en el idioma de K'Os una sola vez por idioma: lo que se cambie después en RetroArch
 * manda. Hay que llamarlo con RetroArch cerrado, porque al salir reescribe sus opciones.
 */
fun applyLanguage(context: Context, def: SystemDef, game: File) {
    val core = (def.active as? Launch.RetroArch)?.core ?: return
    val option = CORE_LANGUAGES[core] ?: return
    val lang = I18n.lang.takeIf { it in option.values } ?: return
    val prefs = context.getSharedPreferences("kos", Context.MODE_PRIVATE)
    val before = prefs.getString("spoken_$core", null)
    if (before == lang.code) return
    runCatching {
        val name = coreFolder(core) ?: return
        val folder = File(Environment.getExternalStorageDirectory(), "RetroArch/config/$name")
        folder.mkdirs()
        val main = File(folder, "$name.opt")
        // Las opciones por carpeta o por juego mandan sobre las del núcleo, pero solo si ya existen.
        val own = listOfNotNull(game.parentFile?.name, game.nameWithoutExtension).map { File(folder, "$it.opt") }.filter { it.exists() }
        for (file in listOf(main) + own) {
            val text = if (file.exists()) file.readText() else ""
            withLanguage(text, option, lang, Lang.entries.firstOrNull { it.code == before })?.let(file::writeText)
        }
        prefs.edit().putString("spoken_$core", lang.code).apply()
    }
}
