package com.kos.app

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.File

sealed interface Launch {
    /** Nombre que se muestra al elegir emulador; también identifica la elección guardada. */
    val label: String

    /** Núcleo libretro dentro de RetroArch. */
    data class RetroArch(val core: String) : Launch {
        override val label: String get() = "RetroArch · ${CORE_NAMES[core] ?: core}"
    }

    /**
     * Emulador independiente al que se le pasa el juego como URI. [activity] puede ser relativa al
     * paquete (".Main") o completa; [extra] es el extra donde algunos esperan además la URI. [loads]: lo
     * que tarda su propia pantalla de carga, en ms, para no enseñarla al abrir. [alone]: cambia de
     * juego sin cerrarse, y no sabe hacerlo si se le vacía la tarea.
     */
    data class App(
        override val label: String,
        val pkg: String,
        val activity: String,
        val extra: String? = null,
        val action: String = Intent.ACTION_VIEW,
        val loads: Long = 0L,
        val alone: Boolean = false,
    ) : Launch

    /** Núcleo libretro que viene dentro de K'Os y se juega en [EmuActivity], sin RetroArch. */
    data class Builtin(val core: String) : Launch {
        override val label: String get() = "K'Os · ${CORE_NAMES[core] ?: core}"
    }

    /** Colecciones y sistemas propios: cada juego se abre con el de su sistema, y cada app sola. */
    data object Own : Launch {
        override val label: String get() = "K'Os"
    }

    /** Emulador del usuario descrito por una receta: de emulators.json o hecha con el mando en «Otra app». */
    data class User(val recipe: Recipe) : Launch {
        override val label: String get() = recipe.name
    }
}

/**
 * Lo que identifica la elección guardada. No es el nombre, que se puede repetir (una app elegida a mano que se
 * llame como un emulador conocido) y entonces se abría el otro.
 */
val Launch.key: String get() = when (this) {
    is Launch.RetroArch -> "retroarch:$core"
    is Launch.Builtin -> "builtin:$core"
    is Launch.App -> "app:$pkg/$activity"
    is Launch.User -> "user:${recipe.id}"
    Launch.Own -> "own"
}

/** Un núcleo sin paquete es RetroArch con ese núcleo; lo demás, la app de la receta. */
val Recipe.launch: Launch get() = if (core != null && pkg.isEmpty()) Launch.RetroArch(core) else Launch.User(this)

/** Emulador elegido para cada sistema (por su [key]; antes, por su [Launch.label]); sin elección, ver [activeLaunch]. */
object Emulators {
    val chosen = mutableStateMapOf<String, String>()

    /** App cualquiera elegida a mano como emulador del sistema, para las que K'Os no conoce. */
    val extra = mutableStateMapOf<String, Launch.App>()

    /** Recetas de emulators.json: cada una se ofrece en sus sistemas. */
    var recipes by mutableStateOf<List<Recipe>>(emptyList())

    /** Emuladores (por [key]) que no están instalados, de los sistemas con núcleo integrado. Se mira al volver a K'Os. */
    var missing by mutableStateOf(emptySet<String>())
}

/** Lo que [Emulators.missing] debe tener ahora: el de por defecto y los integrados de cada sistema que tenga alguno. */
fun missingEmulators(context: Context): Set<String> =
    SYSTEMS.filter { def -> def.alternatives.any { it is Launch.Builtin } }
        .flatMap { def -> listOf(def.launch) + def.alternatives.filterIsInstance<Launch.Builtin>() }
        .distinctBy { it.key }
        // Un núcleo bajado con CoreStore cuenta como instalado aunque el APK no lo traiga.
        .filterNot { installed(context, it) || (it is Launch.Builtin && CoreStore.installed(context, it.core) != null) }
        .map { it.key }.toSet()

/**
 * El emulador con el que se abre un sistema. Lo elegido a mano manda siempre ([chosen] por su key; antes, por su
 * nombre). Sin elección, el de por defecto; si falta y hay un núcleo integrado instalado, ese.
 */
internal fun activeLaunch(options: List<Launch>, default: Launch, chosen: String?, missing: Set<String>): Launch {
    if (chosen != null) return options.firstOrNull { it.key == chosen } ?: options.firstOrNull { it.label == chosen } ?: default
    if (default.key !in missing) return default
    return options.firstOrNull { it is Launch.Builtin && it.key !in missing } ?: default
}

data class SystemDef(
    val id: String,
    val name: String,
    val short: String,
    val color: Long,
    val launch: Launch,
    val alternatives: List<Launch> = emptyList(),
) {
    // Un núcleo integrado que este APK no trae (el de consolas lleva menos que el de teles) no se ofrece.
    val options: List<Launch> get() =
        (listOf(launch) + alternatives + listOfNotNull(Emulators.extra[id]) + Emulators.recipes.filter { id in it.systems }.map { it.launch }).distinctBy { it.key }
            .filterNot { it is Launch.Builtin && it.key in Emulators.missing && it.key != Emulators.chosen[id] }

    /** El emulador con el que se abre ahora mismo el sistema; ver [activeLaunch]. */
    val active: Launch get() = activeLaunch(options, launch, Emulators.chosen[id], Emulators.missing)
}

/** [media]: imagen real del cartucho o disco, si el usuario la tiene. */
/** [video]: el vídeo del juego que haya bajado ES-DE, para el escaparate de la segunda pantalla. */
/** [home]: en una colección, el sistema de verdad del juego. [app]: el paquete, si es una app de Android. */
data class Game(
    val file: File, val title: String, val cover: File?, val media: File? = null, val video: File? = null,
    val home: SystemDef? = null, val app: String? = null,
)

data class GameSystem(val def: SystemDef, val games: List<Game>)

/** Nombre de cada núcleo: el que muestra RetroArch y el de su carpeta de configuración. */
val CORE_NAMES = mapOf(
    "mgba" to "mGBA", "gambatte" to "Gambatte", "sameboy" to "SameBoy", "vbam" to "VBA-M",
    "fceumm" to "FCEUmm", "nestopia" to "Nestopia", "mesen" to "Mesen",
    "snes9x" to "Snes9x", "snes9x2010" to "Snes9x 2010", "bsnes" to "bsnes",
    "mupen64plus_next_gles3" to "Mupen64Plus-Next", "parallel_n64" to "ParaLLEl N64",
    "melondsds" to "melonDS DS", "melonds" to "melonDS", "desmume" to "DeSmuME", "dolphin" to "Dolphin",
    "genesis_plus_gx" to "Genesis Plus GX", "picodrive" to "PicoDrive", "flycast" to "Flycast",
    "swanstation" to "SwanStation", "pcsx_rearmed" to "PCSX-ReARMed", "mednafen_psx_hw" to "Beetle PSX HW", "ppsspp" to "PPSSPP",
    "mednafen_pce_fast" to "Beetle PCE Fast", "mednafen_pce" to "Beetle PCE",
    "mednafen_ngp" to "Beetle NeoPop", "race" to "RACE",
    "fbneo" to "FinalBurn Neo", "mame2003_plus" to "MAME 2003-Plus", "retro8" to "Retro8",
)

/** Carpeta de configuración de RetroArch para ese núcleo: la de su nombre interno, que en Dolphin no es el que se enseña. */
fun coreFolder(core: String): String? = if (core == "dolphin") "dolphin-emu" else CORE_NAMES[core]

private fun ra(core: String) = Launch.RetroArch(core)
private fun cores(vararg cores: String): List<Launch> = cores.map { Launch.RetroArch(it) }
private fun builtin(vararg cores: String): List<Launch> = cores.map { Launch.Builtin(it) }

private val DUCKSTATION = Launch.App("DuckStation", "com.github.stenzek.duckstation", ".EmulationActivity", "bootPath")
private val AETHERSX2 = Launch.App("AetherSX2 / NetherSX2", "xyz.aethersx2.android", ".EmulationActivity", "bootPath")
private val DOLPHIN = Launch.App("Dolphin", "org.dolphinemu.dolphinemu", ".ui.main.MainActivity", "AutoStartFile")
private val PPSSPP = Launch.App("PPSSPP", "org.ppsspp.ppsspp", ".PpssppActivity")
private val PPSSPP_GOLD = Launch.App("PPSSPP Gold", "org.ppsspp.ppssppgold", "org.ppsspp.ppsspp.PpssppActivity")
private val FLYCAST = Launch.App("Flycast", "com.flycast.emulator", ".MainActivity")
private val REDREAM = Launch.App("Redream", "io.recompiled.redream", ".MainActivity")
private val MELONDS = Launch.App("melonDS", "me.magnum.melonds", ".ui.emulator.EmulatorActivity", "uri", "me.magnum.melonds.LAUNCH_ROM")
// Derivado de melonDS (melonDualDS): otro paquete, con las clases del original.
private val WATERMELONDS = Launch.App("WatermelonDS", "me.magnum.melondualds", "me.magnum.melonds.ui.emulator.EmulatorActivity", "uri", "me.magnum.melondualds.LAUNCH_ROM", loads = 1600L, alone = true)
private val AZAHAR = Launch.App("Azahar", "org.azahar_emu.azahar", "org.citra.citra_emu.activities.EmulationActivity")
private val EDEN = Launch.App("Eden", "dev.eden.eden_emulator", "org.yuzu.yuzu_emu.activities.EmulationActivity")
private val EDEN_NIGHTLY = Launch.App("Eden Nightly", "dev.eden.eden_emulator.nightly", "org.yuzu.yuzu_emu.activities.EmulationActivity")
// nx2arm no deja abrir un juego desde fuera: se abre la app y el juego se elige allí.
private val NX2 = Launch.App("nx2arm", "com.nx.arm", "")
private val M64PLUS = Launch.App("M64Plus FZ", "org.mupen64plusae.v3.fzurita", "paulscode.android.mupen64plusae.SplashActivity")

/** Paquetes de los emuladores independientes; el manifiesto debe declararlos en <queries>. */
private val FLYCAST_ALTERNATIVES = listOf(FLYCAST)

/**
 * Sistemas conocidos, en el orden en que se muestran. El id es el nombre de carpeta de ES-DE.
 * El primer emulador es el de por defecto y los demás se pueden elegir en las opciones del sistema.
 */
val SYSTEMS = listOf(
    SystemDef("gb", "Game Boy", "GB", 0xFFA51E5C, ra("mgba"), cores("gambatte", "sameboy") + builtin("mgba", "gambatte")),
    SystemDef("gbc", "Game Boy Color", "GBC", 0xFF7B4FBF, ra("mgba"), cores("gambatte", "sameboy") + builtin("mgba", "gambatte")),
    SystemDef("gba", "Game Boy Advance", "GBA", 0xFF4B58C8, ra("mgba"), cores("vbam") + Launch.Builtin("mgba")),
    SystemDef("nes", "Nintendo Entertainment System", "NES", 0xFFC8343A, ra("fceumm"), cores("nestopia", "mesen") + Launch.Builtin("fceumm")),
    SystemDef("snes", "Super Nintendo", "SNES", 0xFF6F62B5, ra("snes9x"), cores("snes9x2010", "bsnes") + builtin("snes9x")),
    SystemDef("n64", "Nintendo 64", "N64", 0xFF2E8B57, ra("mupen64plus_next_gles3"), cores("parallel_n64") + M64PLUS),
    SystemDef("nds", "Nintendo DS", "NDS", 0xFF8C9199, ra("melondsds"), cores("melonds", "desmume") + MELONDS + WATERMELONDS),
    SystemDef("n3ds", "Nintendo 3DS", "3DS", 0xFFB9BCC2, AZAHAR),
    SystemDef("gc", "GameCube", "GC", 0xFF6A5ACD, DOLPHIN, cores("dolphin")),
    SystemDef("wii", "Wii", "Wii", 0xFF3AA0D8, DOLPHIN, cores("dolphin")),
    SystemDef("switch", "Nintendo Switch", "NSW", 0xFFE60012, EDEN, listOf(EDEN_NIGHTLY)),
    SystemDef("switch2", "Nintendo Switch 2", "NS2", 0xFFD3161E, NX2),
    SystemDef("mastersystem", "Master System", "SMS", 0xFFD0392B, ra("genesis_plus_gx"), cores("picodrive") + builtin("genesis_plus_gx")),
    SystemDef("megadrive", "Mega Drive", "MD", 0xFF2A6FD6, ra("genesis_plus_gx"), cores("picodrive") + builtin("genesis_plus_gx")),
    SystemDef("gamegear", "Game Gear", "GG", 0xFF2E9E8F, ra("genesis_plus_gx"), builtin("genesis_plus_gx")),
    SystemDef("sega32x", "Sega 32X", "32X", 0xFFB58A2E, ra("picodrive")),
    SystemDef("dreamcast", "Dreamcast", "DC", 0xFFE0762A, ra("flycast"), listOf(FLYCAST, REDREAM)),
    SystemDef("psx", "PlayStation", "PSX", 0xFF7D8590, DUCKSTATION, cores("swanstation", "pcsx_rearmed", "mednafen_psx_hw") + Launch.Builtin("pcsx_rearmed") + Launch.Builtin("swanstation")),
    SystemDef("ps2", "PlayStation 2", "PS2", 0xFF2D4FA8, AETHERSX2),
    SystemDef("psp", "PSP", "PSP", 0xFF5B6A8A, PPSSPP, listOf(PPSSPP_GOLD) + cores("ppsspp")),
    SystemDef("tg16", "TurboGrafx-16", "TG16", 0xFFE08A1E, ra("mednafen_pce_fast"), cores("mednafen_pce") + Launch.Builtin("mednafen_pce_fast")),
    SystemDef("ngpc", "Neo Geo Pocket Color", "NGPC", 0xFF3E8E5A, ra("mednafen_ngp"), cores("race")),
    SystemDef("neogeo", "Neo Geo", "NEO", 0xFFC9A227, ra("fbneo"), cores("mame2003_plus") + builtin("fbneo")),
    SystemDef("arcade", "Arcade", "ARC", 0xFFD64B7A, ra("fbneo"), cores("mame2003_plus") + builtin("fbneo")),
    SystemDef("cps", "Capcom Play System", "CPS", 0xFF3A76C4, ra("fbneo"), cores("mame2003_plus") + builtin("fbneo")),
    SystemDef("cps1", "Capcom Play System 1", "CPS1", 0xFF3F9B5B, ra("fbneo"), cores("mame2003_plus") + builtin("fbneo")),
    SystemDef("cps2", "Capcom Play System 2", "CPS2", 0xFF3A76C4, ra("fbneo"), cores("mame2003_plus") + builtin("fbneo")),
    SystemDef("cps3", "Capcom Play System 3", "CPS3", 0xFF7F8794, ra("fbneo"), cores("mame2003_plus") + builtin("fbneo")),
    SystemDef("naomi", "Naomi", "NAO", 0xFFD9682B, ra("flycast"), FLYCAST_ALTERNATIVES),
    SystemDef("naomi2", "Naomi 2", "NA2", 0xFFB5532A, ra("flycast"), FLYCAST_ALTERNATIVES),
    SystemDef("atomiswave", "Atomiswave", "AW", 0xFF8E44AD, ra("flycast"), FLYCAST_ALTERNATIVES),
    SystemDef("pico8", "PICO-8", "P8", 0xFFFF77A8, ra("retro8")),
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

internal val IMAGES = setOf("png", "jpg", "jpeg", "webp")

private val TAGS = Regex("""\s*[(\[][^)\]]*[)\]]""")

/** Sistemas cuyos juegos traen aparte la actualización y los DLC, cada uno con su identificador. */
private val SWITCH_SYSTEMS = setOf("switch", "switch2")
private val SWITCH_FORMATS = setOf("nsp", "xci", "nsz", "xcz")
private val SWITCH_ID = Regex("""\[([0-9A-Fa-f]{16})]""")
private val SWITCH_EXTRA = Regex("""[\[(](UPD|UPDATE|DLC)\b""", RegexOption.IGNORE_CASE)

/** El juego base: su identificador acaba en 000 (las actualizaciones, en 800; los DLC, en otro número). */
private fun isSwitchBase(f: File): Boolean =
    SWITCH_ID.find(f.name)?.groupValues?.get(1)?.endsWith("000") ?: !SWITCH_EXTRA.containsMatchIn(f.name)

/** Raíces de almacenamiento: memoria interna y tarjetas SD. */
fun storageRoots(context: Context): List<File> =
    context.getExternalFilesDirs(null).filterNotNull().mapNotNull { dir ->
        val path = dir.absolutePath
        val cut = path.indexOf("/Android/data/")
        if (cut > 0) File(path.substring(0, cut)) else null
    }

/** Recreativas cuyo «soporte» en ScreenScraper es la foto del mueble: ahí va siempre el cartucho o la placa dibujados, con la carátula. */
internal val MEDIA_IS_CABINET = setOf("arcade", "cps", "cps1", "cps2", "cps3", "naomi", "naomi2")

fun scanLibrary(context: Context): List<GameSystem> {
    val roots = storageRoots(context)
    val romDirs = roots.flatMap { root ->
        root.listFiles { f -> f.name.equals("roms", ignoreCase = true) && f.isDirectory }.orEmpty().toList()
    }
    val esDirs = roots.map { File(it, "ES-DE") }.filter { it.isDirectory }
    // Cada carpeta roms se lista una sola vez para todos los sistemas; solo se mira en disco si es carpeta
    // la entrada que se llama como uno, y no las demás (en ES-DE hay más de cien).
    val romEntries = romDirs.map { it.listFiles().orEmpty() }
    // Solo en la tele: los títulos de un gamelist.xml que no ha cambiado no se vuelven a analizar.
    val gamelists = if (Lite) gamelistCache(context) else null

    return SYSTEMS.mapNotNull { def ->
        val folders = romEntries.flatMap { entries ->
            entries.filter { f -> f.name.equals(def.id, ignoreCase = true) && f.isDirectory }
        }
        if (folders.isEmpty()) return@mapNotNull null

        // Carátulas por orden de preferencia creciente: descargadas, junto a los juegos y las de ES-DE.
        val covers = HashMap<String, File>()
        val names = HashMap<String, String>()
        val media = HashMap<String, File>()
        val videos = HashMap<String, File>()
        scrapedCoversDir(context, def.id).listFiles()?.forEach { covers[it.nameWithoutExtension] = it }
        for (folder in folders) {
            File(folder, ".media").listFiles { f -> f.extension.lowercase() in IMAGES }
                ?.forEach { covers[it.nameWithoutExtension] = it }
        }
        for (es in esDirs) {
            File(es, "downloaded_media/${def.id}/covers").listFiles()?.forEach { covers[it.nameWithoutExtension] = it }
            if (def.id !in MEDIA_IS_CABINET) File(es, "downloaded_media/${def.id}/physicalmedia").listFiles()?.forEach { media[it.nameWithoutExtension] = it }
            File(es, "downloaded_media/${def.id}/videos").listFiles()?.forEach { videos[it.nameWithoutExtension] = it }
            val gamelist = File(es, "gamelists/${def.id}/gamelist.xml")
            // Los títulos del archivo, aplicados en el mismo orden que si se leyera aquí: mismo resultado.
            if (gamelists != null) names.putAll(gamelists.names(gamelist)) else readGamelist(gamelist, names)
        }

        val switch = def.id in SWITCH_SYSTEMS
        val games = folders.flatMap { folder ->
            // Un solo listado por carpeta, y «¿es archivo?» solo en lo que ya pasa el filtro por nombre: no
            // hace falta mirar en disco guardados, imágenes y demás que se descartan igual.
            val entries = folder.listFiles { f -> !f.name.startsWith(".") }.orEmpty()
            val hasIndex = entries.any { it.extension.lowercase() in DISC_INDEX && it.isFile }
            val loose = entries.filter { f ->
                val ext = f.extension.lowercase()
                ext.isNotEmpty() && ext !in NOT_GAMES && !(hasIndex && ext in DISC_TRACKS) && (!switch || isSwitchBase(f)) && f.isFile
            }.map { f ->
                val base = f.nameWithoutExtension
                val title = names[f.name] ?: base.replace(TAGS, "").replace('_', ' ').trim().ifEmpty { base }
                Game(f, title, covers[base], media[base], videos[base])
            }
            // Switch: cada juego puede ir en su carpeta con la actualización y los DLC; se abre el juego base.
            val nested = if (!switch) emptyList() else entries.filter { it.isDirectory }.mapNotNull { dir ->
                val f = dir.listFiles { f -> f.isFile && f.extension.lowercase() in SWITCH_FORMATS && isSwitchBase(f) }
                    .orEmpty().minByOrNull { it.name } ?: return@mapNotNull null
                val base = f.nameWithoutExtension
                val title = names[f.name] ?: dir.name.replace(TAGS, "").replace('_', ' ').trim().ifEmpty { dir.name }
                Game(f, title, covers[base] ?: covers[dir.name], media[base] ?: media[dir.name], videos[base] ?: videos[dir.name])
            }
            loose + nested
        }.sortedBy { it.title.lowercase() }

        if (games.isEmpty()) null else GameSystem(def, games)
    }.also { gamelists?.save(File(context.cacheDir, GAMELIST_CACHE_FILE)) }
}

/** Caché de títulos de los gamelist.xml, cargada del disco la primera vez que se busca en la tele. */
private var gamelistCacheLoaded: GamelistCache? = null

private fun gamelistCache(context: Context): GamelistCache = synchronized(GamelistCache::class) {
    gamelistCacheLoaded ?: GamelistCache(::readGamelist).also {
        it.load(File(context.cacheDir, GAMELIST_CACHE_FILE))
        gamelistCacheLoaded = it
    }
}

/** Elección de etiqueta de un sistema que deja siempre la carátula, aunque haya etiqueta real bajada. */
const val COVERS_CHOICE = ":covers"

/** Carpeta, junto a las de ES-DE, donde K'Os guarda las etiquetas elegidas a mano; también se pueden dejar ahí. */
const val LABELS_FOLDER = "labels"

/** Carpetas de imágenes de ES-DE que pueden hacer de etiqueta del cartucho, en el orden en que se ofrecen, con su nombre. */
private val LABEL_FOLDERS = linkedMapOf(
    LABELS_FOLDER to S.IMAGE_OWN,
    "miximages" to S.IMAGE_MIX, "screenshots" to S.IMAGE_SCREENSHOT, "titlescreens" to S.IMAGE_TITLE,
    "marquees" to S.IMAGE_MARQUEE, "3dboxes" to S.IMAGE_BOX3D, "fanart" to S.IMAGE_FANART, "backcovers" to S.IMAGE_BACK,
)

/**
 * Imágenes del juego que existen en esas carpetas de ES-DE, como las carátulas de [scanLibrary].
 * Mira el disco: llamar fuera del hilo de la interfaz.
 */
fun labelImages(context: Context, def: SystemDef, game: Game): List<File> {
    val base = game.file.nameWithoutExtension
    val media = mediaDirs(context, def, game)
    val found = LABEL_FOLDERS.keys.mapNotNull { folder ->
        media.firstNotNullOfOrNull { dir -> IMAGES.firstNotNullOfOrNull { ext -> File(dir, "$folder/$base.$ext").takeIf { it.isFile } } }
    }
    // La etiqueta real bajada por K'Os va justo después de la propia.
    val real = CartLabels.images[CartLabels.key((game.home ?: def).id, game)]?.takeIf { it.isFile } ?: return found
    val own = found.takeWhile { it.parentFile?.name == LABELS_FOLDER }
    return own + real + found.drop(own.size)
}

/** Imagen que llevan en la etiqueta todos los cartuchos de un sistema, si se ha elegido otra que la carátula. */
object Labels {
    /** Carpeta de ES-DE elegida por sistema, o [COVERS_CHOICE]; sin elección, la etiqueta real o la carátula. */
    val chosen = mutableStateMapOf<String, String>()

    /** Imágenes de esa carpeta por sistema: nombre del juego sin extensión -> archivo. */
    val images = mutableStateMapOf<String, Map<String, File>>()
}

private fun systemMedia(context: Context, def: SystemDef): List<File> =
    storageRoots(context).map { File(it, "ES-DE/downloaded_media/${def.id}") }.filter { it.isDirectory }

/** Carpetas de imágenes de ES-DE que tiene el sistema para la etiqueta de sus cartuchos. Mira el disco. */
fun labelFolders(context: Context, def: SystemDef): List<String> {
    val media = systemMedia(context, def)
    return LABEL_FOLDERS.keys.filter { folder -> folder != LABELS_FOLDER && media.any { File(it, folder).isDirectory } }
}

/** Nombre de la carpeta de imágenes [folder]; null es la etiqueta real (o la carátula, si no hay). */
fun labelFolderName(folder: String?): String = when (folder) {
    null -> S.IMAGE_REAL_OR_COVER.s
    COVERS_CHOICE -> S.IMAGE_COVER.s
    else -> LABEL_FOLDERS[folder]?.s ?: S.IMAGE_COVER.s
}

/** Lee las imágenes de la carpeta elegida para el sistema y las deja en [Labels.images]. Mira el disco: fuera del hilo de la interfaz. */
fun loadLabels(context: Context, def: SystemDef) {
    val folder = Labels.chosen[def.id]
    if (folder == null || folder == COVERS_CHOICE) { Labels.images.remove(def.id); return }
    val found = HashMap<String, File>()
    for (dir in systemMedia(context, def).asReversed()) {
        File(dir, folder).listFiles { f -> f.extension.lowercase() in IMAGES }?.forEach { found[it.nameWithoutExtension] = it }
    }
    if (Labels.chosen[def.id] == folder) Labels.images[def.id] = found
}

/** Imágenes de ES-DE que se pueden enseñar en vez de la carátula: solo se leen las elegidas. */
object Pictures {
    /** Clases de imagen que hay en alguna parte, para no ofrecer las que no. */
    var available by mutableStateOf(emptySet<Covers>())

    /** Por clase: ruta del juego -> imagen. */
    val images = mutableStateMapOf<Covers, Map<String, File>>()

    /** Imagen del juego de esa clase, o null si no la tiene o no es de carpeta. */
    fun of(look: Covers, game: Game): File? = images[look]?.get(game.file.path)
}

/** Imágenes de la clase [look] de toda la biblioteca. Mira el disco: fuera del hilo de la interfaz. */
fun readPictures(context: Context, library: List<GameSystem>, look: Covers): Map<String, File> {
    val found = HashMap<String, File>()
    for (system in library) {
        val images = HashMap<String, File>()
        for (dir in systemMedia(context, system.def)) {
            File(dir, look.folder ?: return found).listFiles { f -> f.extension.lowercase() in IMAGES }?.forEach { images[it.nameWithoutExtension] = it }
        }
        if (images.isNotEmpty()) for (game in system.games) images[game.file.nameWithoutExtension]?.let { found[game.file.path] = it }
    }
    return found
}

/** Clases de imagen que tiene algún sistema de la biblioteca. Mira el disco: fuera del hilo de la interfaz. */
fun availablePictures(context: Context, library: List<GameSystem>): Set<Covers> {
    val media = library.flatMap { systemMedia(context, it.def) }
    return Covers.entries.filter { look -> look.folder != null && media.any { !File(it, look.folder).list().isNullOrEmpty() } }.toSet()
}

/** Marquesinas ya buscadas en disco, por ruta del juego (vacía si no tiene). */
private val MARQUEES = java.util.concurrent.ConcurrentHashMap<String, java.util.Optional<File>>()

/** Marquesina del juego si ya se buscó; null si aún no se ha mirado el disco. */
fun knownMarquee(game: Game): java.util.Optional<File>? = MARQUEES[game.file.path]

/** Imagen de marquesina de ES-DE del juego, o null. La primera vez mira el disco: llamar fuera del hilo de la interfaz. */
fun marqueeOf(context: Context, def: SystemDef, game: Game): File? = MARQUEES.getOrPut(game.file.path) {
    val base = game.file.nameWithoutExtension
    java.util.Optional.ofNullable(
        mediaDirs(context, def, game).firstNotNullOfOrNull { dir -> IMAGES.firstNotNullOfOrNull { ext -> File(dir, "marquees/$base.$ext").takeIf { it.isFile } } },
    )
}.orElse(null)

/** Carpetas de medios del sistema de ese juego: primero la de su carátula, luego las de cada ES-DE. */
private fun mediaDirs(context: Context, def: SystemDef, game: Game): List<File> =
    (listOfNotNull(game.cover?.parentFile?.parentFile) +
        storageRoots(context).map { File(it, "ES-DE/downloaded_media/${def.id}") }.filter { it.isDirectory }).distinct()

/**
 * Copia [from] como etiqueta propia del juego, en la carpeta [LABELS_FOLDER] de sus medios (o, si no
 * tiene, en la de la app), y devuelve el archivo. [ext] es su extensión. Escribe en disco: fuera del hilo de la interfaz.
 */
fun saveLabel(context: Context, def: SystemDef, game: Game, from: java.io.InputStream, ext: String): File {
    val dir = File(mediaDirs(context, def, game).firstOrNull() ?: File(context.getExternalFilesDir(null), def.id), LABELS_FOLDER)
    dir.mkdirs()
    val base = game.file.nameWithoutExtension
    // Una sola etiqueta propia por juego: la anterior, con cualquier extensión, se va.
    for (old in IMAGES) File(dir, "$base.$old").delete()
    val target = File(dir, "$base.${ext.takeIf { it in IMAGES } ?: "png"}")
    target.outputStream().use { from.copyTo(it) }
    return target
}

/** Nombre de la imagen de etiqueta [file] por su carpeta; null es la de su sistema. */
fun labelName(file: File?): String =
    if (file == null) S.IMAGE_DEFAULT.s
    else if (file.parentFile?.parentFile?.name == "cartlabels") S.IMAGE_REAL.s
    else LABEL_FOLDERS[file.parentFile?.name]?.s ?: file.nameWithoutExtension

/** Lee los nombres bonitos del gamelist.xml de ES-DE: nombre de archivo -> título. Dice si lo leyó entero. */
private fun readGamelist(file: File, out: MutableMap<String, String>): Boolean {
    if (!file.isFile) return false
    return runCatching {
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
    }.isSuccess
}
