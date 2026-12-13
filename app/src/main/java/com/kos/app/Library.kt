package com.kos.app

import android.content.Context
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.File

sealed interface Launch {
    /** Núcleo libretro dentro de RetroArch. */
    data class RetroArch(val core: String) : Launch

    /** Emulador independiente al que se le pasa el juego como URI. */
    data class App(val pkg: String, val activity: String, val extra: String) : Launch
}

data class SystemDef(
    val id: String,
    val name: String,
    val short: String,
    val color: Long,
    val launch: Launch,
)

/** [cover] es la carátula plana y [box3d] la caja en perspectiva; cualquiera puede faltar. */
data class Game(val file: File, val title: String, val cover: File?, val box3d: File? = null) {
    fun art(prefer3d: Boolean): File? = if (prefer3d) box3d ?: cover else cover
}

data class GameSystem(val def: SystemDef, val games: List<Game>)

private val DUCKSTATION = Launch.App("com.github.stenzek.duckstation", ".EmulationActivity", "bootPath")
private val AETHERSX2 = Launch.App("xyz.aethersx2.android", ".EmulationActivity", "bootPath")
private val DOLPHIN = Launch.App("org.dolphinemu.dolphinemu", ".ui.main.MainActivity", "AutoStartFile")

/** Sistemas conocidos, en el orden en que se muestran. El id es el nombre de carpeta de ES-DE. */
val SYSTEMS = listOf(
    SystemDef("gb", "Game Boy", "GB", 0xFF8BAC0F, Launch.RetroArch("mgba")),
    SystemDef("gbc", "Game Boy Color", "GBC", 0xFF7B4FBF, Launch.RetroArch("mgba")),
    SystemDef("gba", "Game Boy Advance", "GBA", 0xFF4B58C8, Launch.RetroArch("mgba")),
    SystemDef("nes", "Nintendo Entertainment System", "NES", 0xFFC8343A, Launch.RetroArch("fceumm")),
    SystemDef("snes", "Super Nintendo", "SNES", 0xFF6F62B5, Launch.RetroArch("snes9x")),
    SystemDef("nds", "Nintendo DS", "NDS", 0xFF8C9199, Launch.RetroArch("melondsds")),
    SystemDef("gc", "GameCube", "GC", 0xFF6A5ACD, DOLPHIN),
    SystemDef("wii", "Wii", "Wii", 0xFF3AA0D8, DOLPHIN),
    SystemDef("mastersystem", "Master System", "SMS", 0xFFD0392B, Launch.RetroArch("genesis_plus_gx")),
    SystemDef("megadrive", "Mega Drive", "MD", 0xFF2A6FD6, Launch.RetroArch("genesis_plus_gx")),
    SystemDef("gamegear", "Game Gear", "GG", 0xFF2E9E8F, Launch.RetroArch("genesis_plus_gx")),
    SystemDef("sega32x", "Sega 32X", "32X", 0xFFB58A2E, Launch.RetroArch("picodrive")),
    SystemDef("dreamcast", "Dreamcast", "DC", 0xFFE0762A, Launch.RetroArch("flycast")),
    SystemDef("psx", "PlayStation", "PSX", 0xFF7D8590, DUCKSTATION),
    SystemDef("ps2", "PlayStation 2", "PS2", 0xFF2D4FA8, AETHERSX2),
    SystemDef("tg16", "TurboGrafx-16", "TG16", 0xFFE08A1E, Launch.RetroArch("mednafen_pce_fast")),
    SystemDef("ngpc", "Neo Geo Pocket Color", "NGPC", 0xFF3E8E5A, Launch.RetroArch("mednafen_ngp")),
    SystemDef("neogeo", "Neo Geo", "NEO", 0xFFC9A227, Launch.RetroArch("fbneo")),
    SystemDef("arcade", "Arcade", "ARC", 0xFFD64B7A, Launch.RetroArch("fbneo")),
    SystemDef("cps", "Capcom Play System", "CPS", 0xFF3A76C4, Launch.RetroArch("fbneo")),
    SystemDef("naomi", "Naomi", "NAO", 0xFFD9682B, Launch.RetroArch("flycast")),
    SystemDef("naomi2", "Naomi 2", "NA2", 0xFFB5532A, Launch.RetroArch("flycast")),
    SystemDef("atomiswave", "Atomiswave", "AW", 0xFF8E44AD, Launch.RetroArch("flycast")),
    SystemDef("pico8", "PICO-8", "P8", 0xFFFF77A8, Launch.RetroArch("retro8")),
)

/** Extensiones que nunca son juegos (guardados, metadatos, imágenes sueltas). */
private val NOT_GAMES = setOf(
    "txt", "xml", "cfg", "ini", "dat", "nfo", "pdf", "db", "log", "json",
    "sav", "srm", "state", "ss0", "mcr", "mcd", "ps2", "nv", "eep", "fla", "rtc",
    "jpg", "jpeg", "bmp", "gif", "webp", "mp4", "ips", "ups", "bps", "sub", "ccd",
)

/** Formatos de imagen de disco que traen un índice aparte (.cue, .gdi, .m3u). */
private val DISC_TRACKS = setOf("bin", "img", "raw")
private val DISC_INDEX = setOf("cue", "gdi", "m3u")

private val IMAGES = setOf("png", "jpg", "jpeg", "webp")

private val TAGS = Regex("""\s*[(\[][^)\]]*[)\]]""")

/** Raíces de almacenamiento: memoria interna y tarjetas SD. */
fun storageRoots(context: Context): List<File> =
    context.getExternalFilesDirs(null).filterNotNull().mapNotNull { dir ->
        val path = dir.absolutePath
        val cut = path.indexOf("/Android/data/")
        if (cut > 0) File(path.substring(0, cut)) else null
    }

fun scanLibrary(context: Context): List<GameSystem> {
    val roots = storageRoots(context)
    val romDirs = roots.flatMap { root ->
        root.listFiles { f -> f.isDirectory && f.name.equals("roms", ignoreCase = true) }.orEmpty().toList()
    }
    val esDirs = roots.map { File(it, "ES-DE") }.filter { it.isDirectory }

    return SYSTEMS.mapNotNull { def ->
        val folders = romDirs.flatMap { roms ->
            roms.listFiles { f -> f.isDirectory && f.name.equals(def.id, ignoreCase = true) }.orEmpty().toList()
        }
        if (folders.isEmpty()) return@mapNotNull null

        // Carátulas por orden de preferencia creciente: descargadas, junto a los juegos y las de ES-DE.
        val covers = HashMap<String, File>()
        val names = HashMap<String, String>()
        val boxes = HashMap<String, File>()
        scrapedCoversDir(context, def.id).listFiles()?.forEach { covers[it.nameWithoutExtension] = it }
        scrapedCoversDir(context, def.id, box3d = true).listFiles()?.forEach { boxes[it.nameWithoutExtension] = it }
        for (folder in folders) {
            File(folder, ".media").listFiles { f -> f.extension.lowercase() in IMAGES }
                ?.forEach { covers[it.nameWithoutExtension] = it }
        }
        for (es in esDirs) {
            File(es, "downloaded_media/${def.id}/covers").listFiles()?.forEach { covers[it.nameWithoutExtension] = it }
            File(es, "downloaded_media/${def.id}/3dboxes").listFiles()?.forEach { boxes[it.nameWithoutExtension] = it }
            readGamelist(File(es, "gamelists/${def.id}/gamelist.xml"), names)
        }

        val games = folders.flatMap { folder ->
            val files = folder.listFiles { f -> f.isFile && !f.name.startsWith(".") }.orEmpty()
            val hasIndex = files.any { it.extension.lowercase() in DISC_INDEX }
            files.filter { f ->
                val ext = f.extension.lowercase()
                ext.isNotEmpty() && ext !in NOT_GAMES && !(hasIndex && ext in DISC_TRACKS)
            }.map { f ->
                val base = f.nameWithoutExtension
                val title = names[f.name] ?: base.replace(TAGS, "").replace('_', ' ').trim().ifEmpty { base }
                Game(f, title, covers[base], boxes[base])
            }
        }.sortedBy { it.title.lowercase() }

        if (games.isEmpty()) null else GameSystem(def, games)
    }
}

/** Lee los nombres bonitos del gamelist.xml de ES-DE: nombre de archivo -> título. */
private fun readGamelist(file: File, out: MutableMap<String, String>) {
    if (!file.isFile) return
    runCatching {
        file.inputStream().use { input ->
            val parser = Xml.newPullParser()
            parser.setInput(input, null)
            var path: String? = null
            var name: String? = null
            var tag: String? = null
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        tag = parser.name
                        if (tag == "game") { path = null; name = null }
                    }
                    XmlPullParser.TEXT -> when (tag) {
                        "path" -> path = parser.text
                        "name" -> name = parser.text
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name == "game") {
                            val p = path?.substringAfterLast('/')
                            val n = name?.trim()
                            if (!p.isNullOrEmpty() && !n.isNullOrEmpty()) out[p] = n
                        }
                        tag = null
                    }
                }
                event = parser.next()
            }
        }
    }
}
