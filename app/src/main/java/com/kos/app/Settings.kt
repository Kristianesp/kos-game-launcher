package com.kos.app

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import android.view.KeyEvent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** Secciones de los ajustes generales (START): la columna de la izquierda. L1 y R1 también pasan de una a otra. */
enum class Section(val title: S) {
    Look(S.TAB_LOOK), Systems(S.TAB_SYSTEMS), Games(S.TAB_GAMES), Play(S.TAB_PLAY), Dual(S.TAB_DUAL), Scraper(S.TAB_SCRAPER), App(S.TAB_APP);

    companion object {
        /** Las que tienen sentido en esta consola: la de dos pantallas, solo si las hay. */
        fun shown(): List<Section> = entries.filter { it != Dual || com.kos.app.Dual.available }
    }
}

/** Opciones que van juntas. Cada línea lleva una opción, o varias puestas de lado (casillas y botones). */
class SettingsGroup(val title: S?, val lines: List<List<Int>>)

private fun group(title: S?, vararg ids: Int?) = SettingsGroup(title, ids.filterNotNull().map { listOf(it) })

/** Primera de las opciones de modelo de los ajustes generales: una por consola con varios modelos, en el orden de [MODELS]. */
const val MODEL_ROWS = 69

/** «Ajustes de K'Os» en las opciones de un sistema: abre los generales. Con el mando de la tele, OK mantenido llega siempre aquí. */
const val GENERAL_ROW = 99

/** «Panel web» en los ajustes generales: abre su pantalla, con el servidor en marcha mientras se ve. */
const val WEB_ROW = 98

/**
 * «Descargar núcleo» en las opciones de un sistema: solo mientras falte su núcleo integrado y se pueda bajar; una vez
 * descargado con [CoreStore] (no si viene en el APK), la misma fila ofrece borrarlo.
 */
const val CORE_ROW = 97

/** «Tipografía» en los ajustes generales: la fuente de toda la interfaz. */
const val FONT_ROW = 96

/** «Licencias», la última de los ajustes generales: abre la lista de licencias ([LicensesScreen]). */
const val LICENSES_ROW = 95

/** Efectos, en los ajustes generales: el nivel, el interruptor para retocarlos y, con él, cada uno. */
const val FX_ROW = 100
const val FX_CUSTOM_ROW = 101
const val FX_BLUR_ROW = 107
const val FX_REFLECTIONS_ROW = 108

/** «Modo rendimiento», en Emulación ([PerfMode]). */
const val PERF_ROW = 109

/** «Juegos ocultos», en Sistemas: los devuelve a las listas. */
const val HIDDEN_GAMES_ROW = 110

/** En las opciones de un sistema, lo que sus botones hacen desde la pantalla de sistemas y la leyenda no dice: buscar, los últimos juegos y volver a leer. */
const val FIND_ROW = 111
const val RECENT_ROW = 112
const val RESCAN_ROW = 113

/** Los efectos que van por cantidades: dónde se guarda cada uno y cómo está. */
val FX_AMOUNTS: Map<Int, Pair<String, (FxSet) -> Amount>> = mapOf(
    102 to ("fx_backdrop" to FxSet::backdrop), 103 to ("fx_glow" to FxSet::glow), 104 to ("fx_depth" to FxSet::depth),
    105 to ("fx_shadows" to FxSet::shadows), 106 to ("fx_motion" to FxSet::motion),
)

/** Las cantidades en el orden en que se enseñan. */
val FX_CHOICES = listOf(Amount.Full, Amount.Some, Amount.Off)

/** La consola cuyo modelo cambia la opción [id]: la del sistema abierto (68) o la de su fila en los generales. */
fun modelDef(ui: UiState, def: SystemDef?, id: Int): SystemDef? =
    if (id == 68) def else MODELS.keys.elementAtOrNull(id - MODEL_ROWS)?.let { key -> ui.library.firstOrNull { it.def.id == key && key !in ui.hidden }?.def }

/**
 * Opciones de una sección de los ajustes generales. Los números son los de [settingOf] y los del cambio en MainActivity.
 * Lo que depende de otra opción solo sale cuando esa lo pide: nada que elegir sin efecto.
 */
fun sectionGroups(section: Section, ui: UiState): List<SettingsGroup> = when (section) {
    // Aspecto: cómo se ve K'Os. Juegos: su lista. Emulación: lo que pasa con el juego abierto.
    Section.Look -> listOf(
        group(null, 23, 65, 67.takeIf { backdropPick == Backdrop.Custom }, 66, FONT_ROW), group(S.GROUP_BAR, 61, 62),
        group(S.GROUP_EFFECTS, FX_ROW, FX_CUSTOM_ROW, *(if (fxCustom) FX_AMOUNTS.keys + FX_BLUR_ROW + FX_REFLECTIONS_ROW else emptySet()).toTypedArray()),
        group(S.GROUP_BUTTONS, 7, 59),
        // Con dos pantallas va en su sección.
        group(S.SAVER, *(if (Dual.available) emptyArray() else arrayOf(52, 53))),
    )
    Section.Systems -> listOf(
        group(S.GROUP_LIST, 48, 49),
        group(S.SYSTEM_CARDS, 2),
        // El modelo solo cambia la imagen realista: sin ese estilo no hay nada que elegir.
        group(S.MODEL, *MODELS.keys.indices.map { (MODEL_ROWS + it).takeIf { id -> ui.cards == CardStyle.Real && modelDef(ui, null, id) != null } }.toTypedArray()),
        group(S.GROUP_CREATE, 27, 28), group(null, 64, HIDDEN_GAMES_ROW),
        // El recuadro solo existe en los dibujos sueltos (mando, consola, realista).
        group(S.GROUP_ADVANCED, 57, 58, 24.takeIf { ui.cards.dark }),
    )
    Section.Games -> listOf(group(S.GROUP_LIST, 56, 3, 50, 6), group(S.GROUP_SOUND, 15, 51.takeIf { Dual.videos }, 33))
    // El color de los marcos, solo si algún sistema los usa.
    Section.Play -> listOf(group(S.GROUP_IN_GAME, 10, 4.takeIf { ui.frames.values.any { it == Frame.Bezel } }), group(S.GROUP_PLAY, 54, 55), group(null, PERF_ROW))
    // Cada modo tiene lo suyo: el tamaño de la lista o el escaparate.
    Section.Dual -> listOf(group(null, 13, 32.takeIf { Dual.mode == 2 }), group(S.GROUP_STAGE, 31.takeIf { Dual.mode == 1 }, 26.takeIf { Dual.mode == 1 }), group(S.SAVER, 52, 53))
    Section.Scraper -> listOf(
        group(S.GROUP_SEARCH, 34, 35, 36),
        SettingsGroup(S.GROUP_KINDS, MediaKind.entries.map { 37 + it.ordinal }.chunked(3)),
        SettingsGroup(null, listOf(listOf(46, 47))),
    )
    Section.App -> listOf(group(null, 5, 9, WEB_ROW, LICENSES_ROW))
}.filter { it.lines.isNotEmpty() }

/** Opciones de un sistema (Y). Lo que no se puede elegir en él no sale. */
fun systemGroups(def: SystemDef, ui: UiState): List<SettingsGroup> = listOf(
    group(S.GROUP_OPEN, 8, CORE_ROW.takeIf { CoreStore.offer(def) != null || CoreStore.removable(def) != null }, 29, 60, 14.takeIf { Dual.available }),
    group(S.GROUP_SCREEN, 0.takeIf { filtersFor(def).size > 1 }, 1.takeIf { framesFor(def).size > 1 }),
    group(S.TAB_MEDIA, 25.takeIf { hasMedia(def) }, 11.takeIf { hasCartridge(def) }, 12.takeIf { canTurn(def) }),
    // El modelo, solo con las tarjetas realistas, que son las que lo enseñan.
    group(S.SYSTEM_CARDS, 68.takeIf { def.id in MODELS && ui.cards == CardStyle.Real }),
    // Ocultar: solo los sistemas encontrados; las colecciones se borran desde su cuadro.
    group(null, 63.takeIf { !def.own }),
    group(S.MORE, FIND_ROW, RECENT_ROW, RESCAN_ROW),
    group(null, GENERAL_ROW),
).filter { it.lines.isNotEmpty() }

/** Lo que hay ahora mismo en el panel de ajustes. Sin ningún sistema [def] es null y solo quedan los generales. */
fun settingsGroups(ui: UiState, def: SystemDef?): List<SettingsGroup> = if (ui.settingsGeneral || def == null) sectionGroups(ui.settingsSection, ui) else systemGroups(def, ui)

/** Una opción: [options] son todos sus valores y [at] el elegido; [on] la hace un interruptor; si no, es un botón con [value]. */
class Setting(val name: String, val help: String, val options: List<String> = emptyList(), val at: Int = -1, val on: Boolean? = null, val value: String = "",
    /** Muestra de color de cada valor en la lista: de uno o dos colores, o vacía. */
    val swatches: List<List<Long>> = emptyList(),
) {
    /** Con tantos valores, A los despliega en una lista en vez de pasar al siguiente. */
    val list: Boolean get() = options.size > 3
}

private fun levelName(level: FxLevel): String = when (level) {
    FxLevel.Auto -> S.AUTOMATIC
    FxLevel.Max -> S.FX_MAX
    FxLevel.Balanced -> S.FX_BALANCED
    FxLevel.Fast -> S.FX_FAST
}.s

/** Nombre, ayuda y valores de la opción [id]. El orden de los valores es el mismo en que los recorre MainActivity. */
fun settingOf(context: Context, ui: UiState, system: GameSystem?, id: Int): Setting {
    // Sin ningún sistema (biblioteca vacía) las opciones de uno no tienen de quién ser: salen vacías.
    val def = system?.def
    val none = Setting("", "")
    fun pick(name: S, help: S, options: List<String>, at: Int) = Setting(name.s, help.s, options, at)
    fun flip(name: S, help: S, on: Boolean) = Setting(name.s, help.s, on = on)
    fun act(name: S, help: S, value: String) = Setting(name.s, help.s, value = value)
    fun size(name: S, help: S, at: Int) = pick(name, help, listOf(S.STAGE_SMALL.s, S.STAGE_MEDIUM.s, S.STAGE_LARGE.s), at)
    fun amount(name: S, help: S) = pick(name, help, listOf(S.FX_FULL.s, S.FX_SOFT.s, S.FX_NONE.s), FX_CHOICES.indexOf(FX_AMOUNTS.getValue(id).second(Fx)))
    fun look(name: S, help: S, now: Covers) = Covers.choices(now).let { all -> pick(name, help, all.map { it.label.s }, all.indexOf(now)) }
    val worker = (context as? MainActivity)?.scrapeWorker
    val running = worker?.takeIf { it.total > 0 }?.let { S.SCRAPE_RUNNING.s(it.done, it.total) }
    return when (id) {
        0 -> if (def == null) none else filtersFor(def).let { all -> pick(S.FILTER, S.HELP_FILTER, all.map { it.label }, all.indexOf(ui.filters[def.id] ?: Filter.None)) }
        1 -> if (def == null) none else framesFor(def).let { all -> pick(S.FRAMING, S.HELP_FRAMING, all.map { it.label }, all.indexOf(ui.frames[def.id] ?: Frame.Original)) }
        2 -> pick(S.CARD_STYLE, S.HELP_CARDS, CardStyle.entries.map { it.label }, ui.cards.ordinal)
        3 -> look(S.STAGE_COVERS, S.HELP_COVERS, ui.covers)
        4 -> pick(S.BEZELS, S.HELP_BEZELS, listOf(S.BEZEL_COLOR.s, S.BEZEL_BLACK.s), if (ui.oled) 1 else 0)
        5 -> pick(S.LANGUAGE, S.HELP_LANGUAGE, listOf(S.AUTOMATIC.s) + Lang.entries.map { it.label }, I18n.choice?.let { it.ordinal + 1 } ?: 0)
        6 -> pick(S.GAME_ORDER, S.HELP_ORDER, Sort.entries.map { it.label }, ui.sort.ordinal)
        7 -> flip(S.BUTTON_LEGEND, S.HELP_LEGEND, ui.legend)
        65 -> Setting(S.BACKDROP.s, S.HELP_BACKDROP.s, Backdrop.entries.map { it.label }, backdropPick.ordinal, swatches = Backdrop.entries.map { when (it) { Backdrop.Console -> emptyList(); Backdrop.Custom -> customPaint.corners.let { c -> listOf(c[0], c[3]) }; else -> listOf(it.top, it.bottom) } })
        67 -> act(S.PAINT_EDIT, S.HELP_PAINT_EDIT, customPaint.mode.label)
        66 -> Setting(S.ACCENT.s, S.HELP_ACCENT.s, AccentPick.entries.map { it.label }, accentPick.ordinal, swatches = AccentPick.entries.map { if (it.color == 0L) emptyList() else listOf(it.color) })
        FONT_ROW -> pick(S.FONT, S.HELP_FONT, FontPick.entries.map { it.label }, fontPick.ordinal)
        61 -> flip(S.CLOCK, S.HELP_CLOCK, ui.clock)
        62 -> flip(S.BATTERY, S.HELP_BATTERY, ui.battery)
        // En los generales la fila lleva el nombre de la consola; en los de un sistema ya se sabe cuál es.
        68, in MODEL_ROWS until MODEL_ROWS + MODELS.size -> modelDef(ui, def, id)?.let { d -> MODELS[d.id]?.let { all ->
            Setting(if (id == 68) S.MODEL.s else d.name, S.HELP_MODEL.s, all.map { it.label }, (modelPick[d.id] ?: 0).coerceIn(all.indices))
        } } ?: none
        63 -> if (def == null) none else act(S.HIDE_SYSTEM, S.HELP_HIDE_SYSTEM, S.HIDE_GO.s)
        GENERAL_ROW -> act(S.KOS_SETTINGS, S.HELP_KOS_SETTINGS, S.KOS_SETTINGS_GO.s)
        WEB_ROW -> act(S.WEB_PANEL, S.HELP_WEB_PANEL, S.WEB_PANEL_GO.s)
        LICENSES_ROW -> act(S.LICENSES, S.HELP_LICENSES, S.LICENSES_GO.s)
        64 -> ui.library.count { it.def.id in ui.hidden }.let { n -> act(S.HIDDEN_SYSTEMS, S.HELP_HIDDEN_SYSTEMS, if (n == 0) S.HIDDEN_NONE.s else "$n") }
        HIDDEN_GAMES_ROW -> ui.hiddenGames.size.let { n -> act(S.HIDDEN_GAMES, S.HELP_HIDDEN_GAMES, if (n == 0) S.HIDDEN_NONE.s else "$n") }
        FIND_ROW -> act(S.SEARCH_GAME, S.HELP_FIND_GAME, "")
        RECENT_ROW -> act(S.RECENT_GO, S.HELP_RECENT_GO, "")
        RESCAN_ROW -> act(S.RESCAN, S.HELP_RESCAN, "")
        59 -> pick(S.PAD_LETTERS, S.HELP_PAD_LETTERS, listOf("Xbox", "Nintendo"), if (Pad.nintendo) 1 else 0)
        8 -> if (def == null) none else pick(
            S.EMULATOR, S.HELP_EMULATOR,
            def.options.map { it.label + if (installed(context, it)) "" else "  (${S.NOT_INSTALLED.s})" }, def.options.indexOf(def.active),
        )
        CORE_ROW -> def?.let { d ->
            CoreStore.offer(d)?.let { core ->
                val name = CORE_NAMES[core] ?: core
                val value = CoreStore.progress[core]?.let { S.CORE_PROGRESS.s(it) }
                    ?: if (CoreStore.waiting(core)) S.CORE_CONFIRM.s
                    else if (core in CoreStore.failed) S.CORE_RETRY.s
                    else S.CORE_DOWNLOAD.s(CoreStore.megabytes(core) ?: 0)
                Setting(Launch.Builtin(core).label, S.CORE_HELP.s(name), value = value)
            } ?: CoreStore.removable(d)?.let { core ->
                // Descargado con CoreStore: la misma fila pasa a ofrecer borrarlo, con el mismo doble OK.
                val value = if (CoreStore.waiting(core)) S.CORE_DELETE_CONFIRM.s else S.CORE_DELETE.s(CoreStore.megabytes(core) ?: 0)
                Setting(Launch.Builtin(core).label, S.CORE_DELETE_HELP.s(CORE_NAMES[core] ?: core), value = value)
            }
        } ?: none
        9 -> act(S.UPDATE, S.HELP_UPDATE, ui.updateStatus.ifEmpty { ui.update?.let { S.UPDATE_INSTALL.s(it.version) } ?: "${ui.version}  ·  ${S.UPDATE_CHECK.s}" })
        10 -> act(S.IN_GAME_MENU, S.HELP_IN_GAME, if (ui.gameKeys) "SELECT + START" else S.IN_GAME_ENABLE.s)
        11 -> if (def == null) none else flip(S.MEDIA_CROP, S.HELP_CROP, cropsMedia(def))
        12 -> if (def == null) none else pick(S.MEDIA_TURN, S.HELP_TURN, listOf(S.MEDIA_TURN_FLAT.s, S.MEDIA_TURN_UP.s), if (standsUpright(def)) 1 else 0)
        13 -> pick(S.DUAL, S.HELP_DUAL, listOf(S.DUAL_OFF.s, S.DUAL_STAGE.s, S.DUAL_LIST.s), Dual.mode)
        14 -> if (def == null) none else act(S.GAME_SCREEN, S.HELP_GAME_SCREEN, Dual.label(context, def))
        15 -> pick(
            S.VIDEOS, S.HELP_VIDEOS,
            listOf(S.VIDEOS_OFF.s) + VIDEO_DELAYS.map { if (it == 0) S.VIDEOS_NOW.s else S.VIDEOS_AFTER.s(it) },
            if (Dual.videos) VIDEO_DELAYS.indexOf(Dual.videoDelay) + 1 else 0,
        )
        23 -> pick(S.THEME, S.HELP_THEME, Theme.entries.map { it.label }, skin.ordinal)
        24 -> flip(S.CARD_BACK, S.HELP_CARD_BACK, ui.cardBack)
        25 -> if (def == null) none else pick(S.SYSTEM_LABEL, S.HELP_SYSTEM_LABEL, ui.labelChoices.map { labelFolderName(it) }, ui.labelChoices.indexOf(Labels.chosen[def.id]))
        26 -> size(S.SIZE, S.HELP_STAGE_SIZE, Dual.stageSize)
        27 -> act(S.SHELF_NEW, S.HELP_SHELF_NEW, S.CREATE.s)
        28 -> act(S.SHELF_NEW_APPS, S.HELP_SHELF_NEW_APPS, S.CREATE.s)
        29 -> if (def == null) none else act(S.EMU_APP, S.HELP_EMU_APP, (def.active as? Launch.User)?.label ?: Emulators.extra[def.id]?.label ?: S.SHELF_EDIT_GO.s)
        60 -> if (system == null) none else act(S.EMU_TEST, S.HELP_EMU_TEST, ui.games(system).getOrNull(ui.indexOf(system))?.title ?: "—")
        FX_ROW -> pick(S.FX_LEVEL, S.HELP_FX_LEVEL, listOf("${S.AUTOMATIC.s} (${levelName(fxAuto)})") + FxLevel.entries.drop(1).map { levelName(it) }, fxLevel.ordinal)
        FX_CUSTOM_ROW -> flip(S.FX_CUSTOM, S.HELP_FX_CUSTOM, fxCustom)
        102 -> amount(S.BACKDROP, S.HELP_FX_BACKDROP)
        103 -> amount(S.FX_GLOW, S.HELP_FX_GLOW)
        104 -> amount(S.FX_DEPTH, S.HELP_FX_DEPTH)
        105 -> amount(S.FX_SHADOWS, S.HELP_FX_SHADOWS)
        106 -> amount(S.FX_MOTION, S.HELP_FX_MOTION)
        FX_BLUR_ROW -> flip(S.FX_BLUR, S.HELP_FX_BLUR, Fx.blur)
        FX_REFLECTIONS_ROW -> flip(S.REFLECTION, S.HELP_REFLECTION, Fx.reflections)
        31 -> look(S.STAGE_COVERS, S.HELP_STAGE_COVERS, Dual.stageCovers)
        32 -> size(S.LIST_SIZE, S.HELP_LIST_SIZE, Dual.listSize)
        33 -> flip(S.CART_SOUNDS, S.HELP_CART_SOUNDS, CartSounds.enabled)
        34 -> act(S.SCRAPE_ACCOUNT, S.HELP_SCRAPE_ACCOUNT, if (ui.scrapeAccount) S.SCRAPE_ACCOUNT_OK.s else S.SCRAPE_NO_ACCOUNT.s)
        35 -> pick(S.SCRAPE_WHEN, S.HELP_SCRAPE_WHEN, listOf(S.SCRAPE_WHEN_MANUAL.s, S.SCRAPE_WHEN_AUTO.s), if (ScrapeSettings.auto) 1 else 0)
        36 -> pick(S.SCRAPE_REGION, S.HELP_SCRAPE_REGION, ScrapeRegion.entries.map { it.label.s }, ScrapeSettings.region.ordinal)
        46 -> act(S.SCRAPE_NOW, S.HELP_SCRAPE_NOW, running ?: S.SCRAPE_NOW_SYSTEM.s(def?.name ?: "—"))
        47 -> act(S.SCRAPE_NOW_ALL, S.HELP_SCRAPE_ALL, running ?: S.SCRAPE_EVERYWHERE.s)
        48 -> pick(S.SYSTEMS_LAYOUT, S.HELP_SYSTEMS_LAYOUT, listOf(S.LAYOUT_CAROUSEL.s, S.LAYOUT_GRID.s), ui.systemsLayout.ordinal)
        49 -> size(S.SIZE, S.HELP_SYSTEMS_SIZE, ui.systemsSize)
        52 -> pick(
            S.SAVER_WHEN, S.HELP_SCRAPE_SAVER,
            SAVER_DELAYS.map { if (it == 0) S.SAVER_NEVER.s else if (it < 60) S.SAVER_SECONDS.s(it) else S.SAVER_MINUTES.s(it / 60) }, SAVER_DELAYS.indexOf(Dual.saver),
        )
        53 -> act(S.SAVER_NOW, S.HELP_SAVER_NOW, S.SAVER_GO.s)
        51 -> flip(S.VIDEO_SOUND, S.HELP_VIDEO_SOUND, Dual.videoSound)
        50 -> size(S.SIZE, S.HELP_GAMES_SIZE, Dual.gamesSize)
        54 -> flip(S.KEEP_GAME, S.HELP_KEEP_GAME, ui.keepGame)
        55 -> flip(S.QUICK_KEYS, S.HELP_QUICK_KEYS, ui.quickKeys)
        PERF_ROW -> pick(S.PERF_MODE, S.HELP_PERF_MODE, listOf("${S.AUTOMATIC.s} (${(if (isTelevision(context)) S.PERF_ON else S.PERF_OFF).s})", S.PERF_ON.s, S.PERF_OFF.s), ui.perfMode.ordinal)
        58 -> pick(S.COUNT_PLACE, S.HELP_COUNT_PLACE, listOf(S.POS_UP.s, S.POS_DOWN.s, S.POS_CARD.s), ui.countPlace)
        57 -> pick(S.LOGO_HEIGHT, S.HELP_LOGO_HEIGHT, listOf(S.POS_UP.s, S.IMAGE_DEFAULT.s, S.POS_DOWN.s), ui.logoHeight)
        56 -> pick(S.GAMES_VIEW, S.HELP_GAMES_VIEW, ViewMode.entries.map { it.label.s }, ui.view.ordinal)
        else -> MediaKind.entries[id - 37].let { kind ->
            flip(kind.label, if (kind == MediaKind.Video) S.HELP_SCRAPE_VIDEO else S.HELP_SCRAPE_KIND, kind in ScrapeSettings.kinds)
        }
    }
}

/**
 * Panel de ajustes a pantalla completa. Los generales llevan las secciones en una columna a la izquierda; los de un
 * sistema, su logo y el cartucho del juego elegido, que enseña cada cambio al momento.
 */
@Composable
internal fun BoxScope.Settings(ui: UiState, system: GameSystem?, accent: Color) {
    val context = LocalContext.current
    val panel = Panel
    val groups = settingsGroups(ui, system?.def)
    val current = settingOf(context, ui, system, ui.settingsRow)
    val rail = ui.settingsGeneral && ui.settingsRail
    Box(Modifier.fillMaxSize().background(panel).background(Brush.verticalGradient(listOf(lerp(panel, accent, wash(0.16f, accent)), panel))))
    BoxWithConstraints(Modifier.align(Alignment.TopCenter).safe(Margin.Side, 22.dp, Margin.Hints).fillMaxHeight().widthIn(max = 920.dp).fillMaxWidth().padding(horizontal = Margin.Side).padding(top = 22.dp)) {
        val side = (maxWidth * 0.27f).coerceIn(150.dp, 220.dp)
        val gap = if (maxWidth > 700.dp) 24.dp else 14.dp
        val width = maxWidth - side - gap
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.weight(1f)) {
                Column(Modifier.width(side).fillMaxHeight(), horizontalAlignment = if (ui.settingsGeneral) Alignment.Start else Alignment.CenterHorizontally) {
                    if (ui.settingsGeneral || system == null) {
                        Rail(ui, rail, panel, accent)
                        // En el hueco que queda bajo las secciones, lo que cambia la opción elegida.
                        if (system != null && !rail) BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.Center) {
                            if (minOf(maxWidth, maxHeight) >= 56.dp) Sample(ui, system, accent, maxWidth, maxHeight)
                        }
                    } else Preview(ui, system, accent, side)
                }
                Spacer(Modifier.width(gap))
                Groups(ui, system, groups, width, accent)
            }
            // Para qué sirve la opción elegida.
            Box(Modifier.fillMaxWidth().height(50.dp).padding(horizontal = 4.dp), contentAlignment = Alignment.CenterStart) {
                if (!rail) BasicText(current.help, style = text(TextSize.Body, color = Muted), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            val base = S.HINTS_SETTINGS.s.split("     ")
            Hints(
                (if (ui.settingsPick >= 0) listOf(base[0], S.HINT_ACCEPT.s, base[2])
                else if (rail) S.HINTS_RAIL.s.split("     ")
                else if (ui.settingsGeneral) S.HINTS_OPTIONS.s(if (current.list && !stepsInPlace(ui, ui.settingsRow)) S.HINT_ALL.s else S.HINT_ACCEPT.s).split("     ")
                else (if (current.list) base.subList(1, 2) else base.dropLast(1)) + listOfNotNull(S.HINT_ALL.s.takeIf { current.list }, "L1 / R1  " + S.HINT_OTHER_SYSTEM.s, base[2])).joinToString("     "),
                accent = accent,
            )
        }
    }
    if (ui.settingsPick >= 0) Choices(ui, current, ui.settingsPick, accent)
}

/** Las secciones, con su icono de color. Con el mando en las opciones, la suya queda marcada sin encender. */
@Composable
private fun Rail(ui: UiState, focused: Boolean, panel: Color, accent: Color) {
    BasicText(S.SETTINGS.s, modifier = Modifier.padding(start = 8.dp), style = text(TextSize.Title, FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
    Spacer(Modifier.height(Space.S2))
    // Apretadas, para dejar debajo sitio a la muestra de lo que se cambia.
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        for (section in Section.shown()) {
            val on = section == ui.settingsSection
            Row(
                Modifier.fillMaxWidth()
                    .touchable(on && focused, Role.Tab, { section.title.s }, pick = { if (ui.settingsFree) ui.openSection(section) }) { if (ui.settingsFree) ui.press(KeyEvent.KEYCODE_BUTTON_A) }
                    .selectedRow(on && focused, panel, accent, RoundedCornerShape(14.dp), radius = 14.dp, indicator = false, idle = if (on) Paper.copy(alpha = 0.10f) else Color.Transparent).padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconTile(section.icon, 26.dp)
                Spacer(Modifier.width(Space.S3))
                BasicText(section.title.s, style = text(TextSize.Row, FontWeight.Bold, if (on) Paper else Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Dibujos de los iconos, a trazo y por código. */
private enum class G {
    Look, Systems, Games, Dual, Download, Sliders, Sparkle, Reflect, Legend, Clock, Power, Layout, Size, Card, Frame, Plus, Apps,
    View, Image, Sort, Play, Sound, Note, Bookmark, Bolt, Person, Globe, Update, Pad, Chip, Filter, Crop, Turn, Label, Type,
}

/** Un icono: su dibujo sobre un cuadrado de color, como los de los ajustes de un teléfono. */
private class Icon(val glyph: G, val color: Long)

private const val PURPLE = 0xFFAF52DE
private const val BLUE = 0xFF0A84FF
private const val RED = 0xFFFF453A
private const val TEAL = 0xFF30B0C7
private const val GREEN = 0xFF34C759
private const val GREY = 0xFF8E8E93
private const val ORANGE = 0xFFFF9F0A
private const val PINK = 0xFFFF375F
private const val INDIGO = 0xFF5E5CE6
private const val YELLOW = 0xFFE5B400

private val Section.icon: Icon get() = when (this) {
    Section.Look -> Icon(G.Look, PURPLE)
    Section.Systems -> Icon(G.Systems, BLUE)
    Section.Games -> Icon(G.Games, RED)
    Section.Play -> Icon(G.Pad, INDIGO)
    Section.Dual -> Icon(G.Dual, TEAL)
    Section.Scraper -> Icon(G.Download, GREEN)
    Section.App -> Icon(G.Sliders, GREY)
}

/** Icono de cada opción, por su número en [settingOf]. */
private fun iconOf(id: Int): Icon = when (id) {
    FX_ROW -> Icon(G.Sparkle, ORANGE); FX_CUSTOM_ROW -> Icon(G.Sliders, PURPLE); 102 -> Icon(G.Image, ORANGE); 103 -> Icon(G.Bolt, YELLOW); 104 -> Icon(G.Games, RED)
    105 -> Icon(G.Card, INDIGO); 106 -> Icon(G.Play, GREEN); FX_BLUR_ROW -> Icon(G.Filter, TEAL); FX_REFLECTIONS_ROW -> Icon(G.Reflect, BLUE)
    23 -> Icon(G.Look, PURPLE); 7 -> Icon(G.Legend, GREY)
    52, 35 -> Icon(G.Clock, INDIGO); 53 -> Icon(G.Power, RED)
    48 -> Icon(G.Layout, BLUE); 49, 50, 32, 26 -> Icon(G.Size, TEAL); 2 -> Icon(G.Card, ORANGE); 24, 4 -> Icon(G.Frame, GREY)
    27 -> Icon(G.Plus, GREEN); 28, 29 -> Icon(G.Apps, GREEN); 60 -> Icon(G.Play, GREEN)
    56 -> Icon(G.View, BLUE); 3, 31 -> Icon(G.Image, PINK); 6 -> Icon(G.Sort, ORANGE)
    15 -> Icon(G.Play, RED); 51 -> Icon(G.Sound, GREEN); 33 -> Icon(G.Note, PURPLE); 54 -> Icon(G.Bookmark, BLUE); 55 -> Icon(G.Bolt, YELLOW)
    13, 14 -> Icon(G.Dual, TEAL); 34 -> Icon(G.Person, BLUE); 36 -> Icon(G.Globe, GREEN); 5 -> Icon(G.Globe, BLUE)
    65 -> Icon(G.Image, ORANGE); 67 -> Icon(G.Sliders, PURPLE); 66 -> Icon(G.Sparkle, PINK); FONT_ROW -> Icon(G.Type, TEAL)
    61 -> Icon(G.Clock, BLUE); 62 -> Icon(G.Bolt, GREEN); 63, 64 -> Icon(G.Systems, GREY)
    GENERAL_ROW -> Icon(G.Sliders, INDIGO)
    WEB_ROW -> Icon(G.Globe, TEAL)
    LICENSES_ROW -> Icon(G.Label, GREY)
    CORE_ROW -> Icon(G.Download, GREEN)
    PERF_ROW -> Icon(G.Power, ORANGE)
    HIDDEN_GAMES_ROW, FIND_ROW -> Icon(G.Games, GREY); RECENT_ROW -> Icon(G.Clock, BLUE); RESCAN_ROW -> Icon(G.Update, GREEN)
    9 -> Icon(G.Update, GREEN); 57 -> Icon(G.Update, INDIGO); 58 -> Icon(G.Layout, PINK); 59 -> Icon(G.Pad, TEAL); 10 -> Icon(G.Pad, PURPLE); 8 -> Icon(G.Chip, BLUE)
    0 -> Icon(G.Filter, PURPLE); 1 -> Icon(G.Frame, ORANGE); 25 -> Icon(G.Label, PINK); 11 -> Icon(G.Crop, ORANGE); 12 -> Icon(G.Turn, TEAL)
    68, in MODEL_ROWS until MODEL_ROWS + MODELS.size -> Icon(G.Card, PINK)
    else -> Icon(G.Sliders, GREY)
}

@Composable
private fun IconTile(icon: Icon, side: Dp) {
    val color = Color(icon.color)
    Box(
        Modifier.size(side).clip(RoundedCornerShape(side * 0.27f)).background(Brush.verticalGradient(listOf(lerp(color, Color.White, 0.2f), color))),
        contentAlignment = Alignment.Center,
    ) { Canvas(Modifier.size(side * 0.56f)) { glyph(icon.glyph, Color.White) } }
}

private fun DrawScope.glyph(glyph: G, tint: Color) {
    val w = size.width
    val line = Stroke(w * 0.1f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val round = CornerRadius(w * 0.12f)
    fun box(x: Float, y: Float, bw: Float, bh: Float) = drawRoundRect(tint, Offset(w * x, w * y), Size(w * bw, w * bh), round, style = line)
    fun shape(vararg at: Float) = Path().apply { moveTo(w * at[0], w * at[1]); for (i in 2 until at.size step 2) lineTo(w * at[i], w * at[i + 1]) }
    fun path(vararg at: Float) = drawPath(shape(*at), tint, style = line)
    fun fill(vararg at: Float) = drawPath(shape(*at).apply { close() }, tint)
    fun dot(x: Float, y: Float, r: Float = 0.1f) = drawCircle(tint, w * r, Offset(w * x, w * y))
    fun ring(x: Float = 0.5f, y: Float = 0.5f, r: Float = 0.42f) = drawCircle(tint, w * r, Offset(w * x, w * y), style = line)
    fun arc(from: Float, sweep: Float, inset: Float = 0.1f) = drawArc(tint, from, sweep, false, Offset(w * inset, w * inset), Size(w * (1 - 2 * inset), w * (1 - 2 * inset)), style = line)
    when (glyph) {
        // Círculo a medias: claro y oscuro.
        G.Look -> { ring(); drawArc(tint, -90f, 180f, true, Offset(w * 0.08f, w * 0.08f), Size(w * 0.84f, w * 0.84f)) }
        G.Systems -> for (x in listOf(0.08f, 0.56f)) for (y in listOf(0.08f, 0.56f)) box(x, y, 0.36f, 0.36f)
        // Un cartucho con su etiqueta.
        G.Games -> { box(0.13f, 0.06f, 0.74f, 0.88f); drawRoundRect(tint, Offset(w * 0.3f, w * 0.26f), Size(w * 0.4f, w * 0.34f), CornerRadius(w * 0.06f)) }
        G.Dual -> { box(0.06f, 0.06f, 0.88f, 0.42f); box(0.2f, 0.6f, 0.6f, 0.34f) }
        G.Download -> { path(0.5f, 0.08f, 0.5f, 0.62f); path(0.28f, 0.42f, 0.5f, 0.64f, 0.72f, 0.42f); path(0.08f, 0.68f, 0.08f, 0.92f, 0.92f, 0.92f, 0.92f, 0.68f) }
        G.Sliders -> for ((y, knob) in listOf(0.18f to 0.68f, 0.5f to 0.3f, 0.82f to 0.58f)) { path(0.06f, y, 0.94f, y); dot(knob, y, 0.13f) }
        G.Sparkle -> fill(0.5f, 0.02f, 0.62f, 0.38f, 0.98f, 0.5f, 0.62f, 0.62f, 0.5f, 0.98f, 0.38f, 0.62f, 0.02f, 0.5f, 0.38f, 0.38f)
        G.Reflect -> { box(0.22f, 0.06f, 0.56f, 0.44f); path(0.08f, 0.66f, 0.92f, 0.66f); path(0.3f, 0.88f, 0.7f, 0.88f) }
        G.Legend -> { ring(); path(0.34f, 0.7f, 0.5f, 0.3f, 0.66f, 0.7f); path(0.4f, 0.58f, 0.6f, 0.58f) }
        G.Clock -> { ring(); path(0.5f, 0.26f, 0.5f, 0.5f, 0.68f, 0.6f) }
        G.Power -> { arc(-60f, 300f); path(0.5f, 0.04f, 0.5f, 0.46f) }
        G.Layout -> { box(0.3f, 0.12f, 0.4f, 0.76f); path(0.08f, 0.3f, 0.08f, 0.7f); path(0.92f, 0.3f, 0.92f, 0.7f) }
        G.Size -> { path(0.14f, 0.86f, 0.86f, 0.14f); path(0.52f, 0.12f, 0.88f, 0.12f, 0.88f, 0.48f); path(0.12f, 0.52f, 0.12f, 0.88f, 0.48f, 0.88f) }
        G.Card -> { box(0.14f, 0.06f, 0.72f, 0.88f); path(0.32f, 0.72f, 0.68f, 0.72f) }
        G.Frame -> { box(0.06f, 0.12f, 0.88f, 0.76f); drawRect(tint, Offset(w * 0.26f, w * 0.32f), Size(w * 0.48f, w * 0.36f)) }
        G.Plus -> { path(0.5f, 0.12f, 0.5f, 0.88f); path(0.12f, 0.5f, 0.88f, 0.5f) }
        G.Apps -> for (x in listOf(0.24f, 0.76f)) for (y in listOf(0.24f, 0.76f)) dot(x, y, 0.17f)
        G.View -> { box(0.02f, 0.3f, 0.22f, 0.4f); box(0.36f, 0.18f, 0.28f, 0.64f); box(0.76f, 0.3f, 0.22f, 0.4f) }
        G.Image -> { box(0.06f, 0.12f, 0.88f, 0.76f); path(0.16f, 0.74f, 0.4f, 0.5f, 0.56f, 0.64f, 0.68f, 0.54f, 0.84f, 0.74f); dot(0.68f, 0.34f, 0.08f) }
        G.Sort -> { path(0.1f, 0.2f, 0.9f, 0.2f); path(0.1f, 0.5f, 0.64f, 0.5f); path(0.1f, 0.8f, 0.38f, 0.8f) }
        G.Play -> fill(0.24f, 0.1f, 0.9f, 0.5f, 0.24f, 0.9f)
        G.Sound -> { fill(0.06f, 0.36f, 0.28f, 0.36f, 0.54f, 0.12f, 0.54f, 0.88f, 0.28f, 0.64f, 0.06f, 0.64f); path(0.72f, 0.32f, 0.82f, 0.5f, 0.72f, 0.68f) }
        G.Note -> { path(0.36f, 0.76f, 0.36f, 0.2f, 0.82f, 0.1f, 0.82f, 0.66f); dot(0.24f, 0.78f, 0.14f); dot(0.7f, 0.68f, 0.14f) }
        G.Bookmark -> fill(0.22f, 0.06f, 0.78f, 0.06f, 0.78f, 0.94f, 0.5f, 0.7f, 0.22f, 0.94f)
        G.Bolt -> fill(0.6f, 0.02f, 0.16f, 0.58f, 0.46f, 0.58f, 0.4f, 0.98f, 0.84f, 0.42f, 0.54f, 0.42f)
        G.Person -> { ring(0.5f, 0.3f, 0.2f); path(0.12f, 0.92f, 0.2f, 0.7f, 0.5f, 0.62f, 0.8f, 0.7f, 0.88f, 0.92f) }
        G.Globe -> { ring(); path(0.08f, 0.5f, 0.92f, 0.5f); drawOval(tint, Offset(w * 0.3f, w * 0.08f), Size(w * 0.4f, w * 0.84f), style = line) }
        G.Update -> { path(0.5f, 0.92f, 0.5f, 0.12f); path(0.2f, 0.42f, 0.5f, 0.1f, 0.8f, 0.42f) }
        G.Pad -> { box(0.02f, 0.24f, 0.96f, 0.52f); path(0.2f, 0.5f, 0.42f, 0.5f); path(0.31f, 0.39f, 0.31f, 0.61f); dot(0.72f, 0.5f, 0.08f) }
        G.Chip -> {
            box(0.22f, 0.22f, 0.56f, 0.56f)
            for (at in listOf(0.38f, 0.62f)) { path(at, 0.04f, at, 0.2f); path(at, 0.8f, at, 0.96f); path(0.04f, at, 0.2f, at); path(0.8f, at, 0.96f, at) }
        }
        G.Filter -> { box(0.06f, 0.12f, 0.88f, 0.76f); path(0.24f, 0.38f, 0.76f, 0.38f); path(0.24f, 0.62f, 0.76f, 0.62f) }
        G.Crop -> { path(0.26f, 0.04f, 0.26f, 0.74f, 0.96f, 0.74f); path(0.04f, 0.26f, 0.74f, 0.26f, 0.74f, 0.96f) }
        G.Turn -> { arc(180f, 270f, 0.14f); path(0.66f, 0.7f, 0.48f, 0.86f, 0.66f, 1f) }
        G.Label -> { path(0.08f, 0.08f, 0.5f, 0.08f, 0.92f, 0.5f, 0.5f, 0.92f, 0.08f, 0.5f, 0.08f, 0.08f); dot(0.3f, 0.3f, 0.07f) }
        // Una T con su pie: la letra.
        G.Type -> { path(0.12f, 0.16f, 0.88f, 0.16f); path(0.5f, 0.16f, 0.5f, 0.86f); path(0.32f, 0.86f, 0.68f, 0.86f) }
    }
}

/** El sistema que se está ajustando: su logo y el cartucho, disco o carátula del juego elegido. */
@Composable
private fun Preview(ui: UiState, system: GameSystem, accent: Color, side: Dp) {
    val def = system.def
    val logo = ui.arts[artKey(CardStyle.Logo, def)]
    Box(Modifier.fillMaxWidth().height(64.dp), contentAlignment = Alignment.Center) {
        if (logo != null) SystemLogo(logo, def.name, side.value / 350f, owner = def.id)
        else BasicText(def.name, style = text(20, FontWeight.Bold, align = TextAlign.Center), maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    Spacer(Modifier.height(18.dp))
    val game = ui.games(system).getOrNull(ui.indexOf(system)) ?: return
    // Enseña lo que cambia la opción elegida: la consola con su modelo, la pantalla con el encuadre o, si no, el cartucho.
    val model = ui.settingsRow == 68
    val console = ui.arts[artKey(CardStyle.Real, def)].takeIf { model }
    val context = LocalContext.current
    val frame = (ui.frames[def.id] ?: Frame.Original).takeIf { ui.settingsRow == 1 }
    val shown = frame?.let { fraction(context, def, it) }
    val whole = fraction(context, def, Frame.Original)
    Box(Modifier.size(side), contentAlignment = Alignment.Center) {
        when {
            // Sin imagen aún, nada: el cartucho no es lo que se está cambiando.
            model -> {
                WarmModels(def, side - 10.dp)
                if (console != null) SystemArt(console, def, CardStyle.Real, Modifier.size(side - 10.dp))
            }
            frame != null && shown != null && whole != null -> ScreenPreview(game, screenAspect(context, def), shown, whole, frame == Frame.Bezel, accent, side - 10.dp)
            else -> key(def.id) { Cover(game, accent, side - 10.dp, media = def, tilt = true) }
        }
    }
    Spacer(Modifier.height(14.dp))
    val caption = if (model) MODELS[def.id]?.getOrNull(modelPick[def.id] ?: 0)?.label ?: def.name else game.title
    BasicText(caption, style = text(TextSize.Body, color = Muted, align = TextAlign.Center), maxLines = 2, overflow = TextOverflow.Ellipsis)
}

/** Con la opción del modelo de [def] elegida, baja y lee en segundo plano las imágenes de todos los suyos: cambiar de uno a otro es al momento. */
@Composable
private fun WarmModels(def: SystemDef, side: Dp) {
    val context = LocalContext.current
    val px = with(LocalDensity.current) { side.roundToPx() }
    LaunchedEffect(def.id, px) {
        // Pasando por las filas deprisa no se baja nada.
        delay(SETTLE_MILLIS)
        for (pick in MODELS[def.id].orEmpty().indices) {
            downloadArt(context, def, CardStyle.Real, pick)?.let { warmArt(context, it, px) }
            if (Dual.available) downloadBox(context, def, pick)?.let { if (Dual.artSide > 0) warmArt(context, it, Dual.artSide) }
        }
    }
}

/** Opciones que cambian la pantalla de sistemas entera: los efectos, tema, fondo, acento, reloj, batería, leyenda y letras, y la disposición, el tamaño, el logo, la cuenta y el fondo de las tarjetas. */
private val SCREEN_ROWS = setOf(23, 65, 66, 61, 62, 7, 59, 48, 49, 57, 58, 24, FX_ROW, FX_CUSTOM_ROW, FX_BLUR_ROW, FX_REFLECTIONS_ROW) + FX_AMOUNTS.keys

/**
 * Opciones de los ajustes generales con muestra al lado. Aceptar pasa a su valor siguiente aunque tengan muchos,
 * en vez de desplegar la lista, que taparía la muestra.
 */
fun stepsInPlace(ui: UiState, row: Int): Boolean =
    // El fondo no: al pasar por «Personalizado» abriría su editor.
    ui.settingsGeneral && row != 65 && (row == 2 || row == 3 || row in SCREEN_ROWS || row in MODEL_ROWS until MODEL_ROWS + MODELS.size)

/** En los ajustes generales, la muestra de lo que cambia la opción elegida: la tarjeta de un sistema o la imagen de un juego. Nada si no cambia ninguna imagen. */
@Composable
private fun Sample(ui: UiState, system: GameSystem, accent: Color, wide: Dp, tall: Dp) {
    val row = ui.settingsRow
    val size = minOf(wide, tall)
    when {
        // Lo que cambia la pantalla de sistemas entera se ve en ella, en pequeño.
        row in SCREEN_ROWS -> SystemsMiniature(ui, wide, tall)
        row == 2 -> faceOf(ui, system.def) { _, _ -> size }.let { face -> if (face.art != null) SystemArt(face.art, system.def, face.style, Modifier.size(size)) }
        row >= MODEL_ROWS -> modelDef(ui, system.def, row)?.let { def ->
            WarmModels(def, size)
            ui.arts[artKey(CardStyle.Real, def)]?.let { SystemArt(it, def, CardStyle.Real, Modifier.size(size)) }
        }
        row == 3 -> ui.games(system).getOrNull(ui.indexOf(system))?.let { game ->
            val def = game.home ?: system.def
            key(ui.covers) { Cover(game, accent, size, media = def.takeIf { ui.covers == Covers.Media }, tilt = ui.covers == Covers.Media, box = def.takeIf { ui.covers.boxed }, look = ui.covers) }
        }
    }
}

/**
 * La pantalla en pequeño con el juego dentro, del tamaño y la forma que le da el encuadre: [shown] y [whole] son la
 * parte de la pantalla que ocupa con el elegido y con el original. Con [bezel], lo que sobra es marco y no negro.
 */
@Composable
private fun ScreenPreview(game: Game, aspect: Float, shown: android.graphics.PointF, whole: android.graphics.PointF, bezel: Boolean, accent: Color, side: Dp) {
    val w = side
    val h = side / aspect
    val x by animateFloatAsState(shown.x / whole.x, tween(220), label = "frameX")
    val y by animateFloatAsState(shown.y / whole.y, tween(220), label = "frameY")
    val shape = RoundedCornerShape(Radius.Key)
    Box(
        Modifier.size(w, h).clip(shape).background(if (bezel) lerp(Color.Black, accent, 0.35f) else Color.Black).border(2.dp, Paper.copy(alpha = 0.35f), shape),
        contentAlignment = Alignment.Center,
    ) {
        // La imagen se recorta a la forma original del sistema y es esa la que se encoge o se estira.
        Box(Modifier.size(w * whole.x, h * whole.y).graphicsLayer { scaleX = x; scaleY = y }.background(lerp(Color.Black, accent, 0.5f))) {
            if (game.cover != null) AsyncImage(
                model = game.cover, imageLoader = imageLoader(LocalContext.current), contentDescription = null,
                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** Las opciones, por grupos. Si no caben, la columna se mueve lo justo para enseñar la elegida. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Groups(ui: UiState, system: GameSystem?, groups: List<SettingsGroup>, width: Dp, accent: Color) {
    val context = LocalContext.current
    val scroll = rememberScrollState()
    // Lo que se pide ver de la elegida: la fila y, debajo, el hueco de la flecha de [MoreBelow], que si no la taparía.
    val clear = with(LocalDensity.current) { Rect(0f, 0f, 1f, 82.dp.toPx()) }
    val top = groups.firstOrNull()?.lines?.firstOrNull()?.contains(ui.settingsRow) == true
    LaunchedEffect(top, ui.settingsSection, system?.def?.id) { if (top) scroll.scrollTo(0) }
    Box(Modifier.width(width).fillMaxHeight()) {
    Column(Modifier.fillMaxSize().verticalScroll(scroll, enabled = false)) {
        groups.forEachIndexed { at, group ->
            if (at > 0) Spacer(Modifier.height(10.dp))
            if (group.title != null) BasicText(
                group.title.s.uppercase(), modifier = Modifier.padding(start = 14.dp, bottom = 6.dp, top = if (at > 0) 2.dp else 0.dp),
                style = text(TextSize.Small, FontWeight.Bold, Muted).copy(letterSpacing = 2.sp), maxLines = 1,
            )
            val tiles = group.lines.any { it.size > 1 }
            Column(
                if (tiles) Modifier.fillMaxWidth() else Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.Group)).background(Paper.copy(alpha = 0.05f)).padding(4.dp),
                verticalArrangement = Arrangement.spacedBy(if (tiles) 6.dp else 0.dp),
            ) {
                group.lines.forEachIndexed { n, line ->
                if (!tiles && n > 0) Box(Modifier.padding(start = 48.dp, end = 10.dp).fillMaxWidth().height(1.dp).background(Paper.copy(alpha = 0.07f)))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (id in line) key(id) {
                        val selected = id == ui.settingsRow && !(ui.settingsGeneral && ui.settingsRail)
                        val view = remember { BringIntoViewRequester() }
                        LaunchedEffect(selected, system?.def?.id, ui.settingsSection, groups.sumOf { it.lines.size }) { if (selected && !top) view.bringIntoView(clear) }
                        val setting = settingOf(context, ui, system, id)
                        val name = { listOf(setting.name, setting.options.getOrNull(setting.at) ?: setting.value).filter { it.isNotEmpty() }.joinToString(", ") + if (setting.on == true) ", ✓" else "" }
                        val touch = Modifier.touchable(
                            selected, if (setting.on != null) Role.Switch else Role.Button, name,
                            pick = { if (ui.settingsFree) { if (id != ui.settingsRow) CoreStore.disarm(); ui.settingsRail = false; ui.settingsRow = id } },
                        ) { if (ui.settingsFree) ui.press(KeyEvent.KEYCODE_BUTTON_A) }
                        Box(Modifier.weight(1f).bringIntoViewRequester(view).then(touch)) {
                            if (tiles) Tile(setting, selected, accent) else Option(id, setting, selected, width - 8.dp, accent, arrows = !ui.settingsGeneral)
                        }
                    }
                }
                }
            }
        }
    }
    if (scroll.canScrollForward) MoreBelow()
    }
}

/** Una opción en su fila: con sitio enseña todos sus valores; si no, el elegido. [arrows]: lo cambian las flechas. */
@Composable
private fun Option(id: Int, setting: Setting, selected: Boolean, width: Dp, accent: Color, arrows: Boolean) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // Se miran los anchos una vez por texto y tipografía: hasta tres valores, si caben junto al nombre.
    val segments = remember(setting.name, setting.options, width, density, fontPick) {
        setting.options.size in 2..3 && with(density) {
            val name = measurer.measure(setting.name, text(TextSize.Row, FontWeight.Bold)).size.width.toDp()
            val all = setting.options.fold(0.dp) { sum, option -> sum + measurer.measure(option, text(TextSize.Body, FontWeight.Bold)).size.width.toDp() + 20.dp }
            name + all + 28.dp + 16.dp + 6.dp + 38.dp <= width
        }
    }
    Row(
        Modifier.fillMaxWidth().selectedRow(selected, Panel, accent, RoundedCornerShape(Radius.Row)).height(46.dp).padding(start = 10.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(iconOf(id), 26.dp)
        Spacer(Modifier.width(Space.S3))
        BasicText(setting.name, style = text(TextSize.Row, FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.width(Space.S4))
        Spacer(Modifier.weight(0.001f))
        when {
            setting.on != null -> Switch(setting.on, accent)
            segments -> Row(Modifier.clip(RoundedCornerShape(10.dp)).background(Paper.copy(alpha = 0.08f)).padding(3.dp)) {
                setting.options.forEachIndexed { index, option ->
                    val on = index == setting.at
                    // En la fila elegida, el valor puesto va en negativo: es lo que se cambia.
                    val fill = if (!on) Color.Transparent else if (selected) Paper else Paper.copy(alpha = 0.16f)
                    BasicText(
                        option, modifier = Modifier.clip(RoundedCornerShape(Radius.Key)).background(fill).padding(horizontal = 10.dp, vertical = 5.dp),
                        style = text(TextSize.Body, FontWeight.Bold, if (!on) Muted else if (selected) Ink else Paper), maxLines = 1,
                    )
                }
            }
            else -> {
                val value = if (setting.options.isEmpty()) setting.value else setting.options.getOrElse(setting.at) { "" }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    BasicText(
                        if (arrows && selected && setting.options.size > 1) "‹  $value  ›" else value,
                        modifier = Modifier.valuePulse(selected, value, TransformOrigin(1f, 0.5f)),
                        style = text(TextSize.Row, color = if (selected) Paper else Muted, align = TextAlign.End), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    // Por dónde va entre todos sus valores.
                    if (selected && setting.options.size > 1) Row(Modifier.padding(top = 4.dp, end = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (index in setting.options.indices) Box(Modifier.size(4.dp).clip(RoundedCornerShape(2.dp)).background(Paper.copy(alpha = if (index == setting.at) 1f else 0.3f)))
                    }
                }
            }
        }
    }
}

/** Interruptor: el botón se desliza al cambiar. */
@Composable
private fun Switch(on: Boolean, accent: Color) {
    val slide by animateFloatAsState(if (on) 1f else 0f, tween(140), label = "switch")
    val track = Paper.copy(alpha = 0.2f)
    val lit = lerp(accent, Color.White, 0.3f)
    Canvas(Modifier.size(width = 42.dp, height = 24.dp)) {
        val r = size.height / 2f
        drawRoundRect(lerp(track, lit, slide), cornerRadius = CornerRadius(r))
        drawCircle(Color.White, r * 0.76f, Offset(r + (size.width - 2 * r) * slide, r))
    }
}

/** Opción de las que van de lado: casilla con su marca, o botón. */
@Composable
private fun Tile(setting: Setting, selected: Boolean, accent: Color) {
    val shape = RoundedCornerShape(Radius.Row)
    val on = setting.on
    val lit = lerp(accent, Color.White, 0.3f)
    Row(
        Modifier.fillMaxWidth()
            .selectedRow(selected, Panel, accent, shape, indicator = false, idle = Paper.copy(alpha = if (on == false) 0.04f else 0.09f))
            .height(if (on == null) 52.dp else 40.dp).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (on == null) Arrangement.Center else Arrangement.Start,
    ) {
        if (on != null) {
            Canvas(Modifier.size(16.dp)) {
                val round = CornerRadius(size.width * 0.28f)
                if (on) {
                    drawRoundRect(lit, cornerRadius = round)
                    val w = size.width
                    drawPath(
                        Path().apply { moveTo(w * 0.24f, w * 0.52f); lineTo(w * 0.43f, w * 0.7f); lineTo(w * 0.77f, w * 0.32f) },
                        Color.White, style = Stroke(w * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                } else drawRoundRect(Paper.copy(alpha = 0.35f), cornerRadius = round, style = Stroke(1.5.dp.toPx()))
            }
            Spacer(Modifier.width(Space.S2))
            BasicText(setting.name, style = text(TextSize.Body, FontWeight.Bold, if (on || selected) Paper else Muted), maxLines = 2, overflow = TextOverflow.Ellipsis)
        } else Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText(setting.name, style = text(TextSize.Row, FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicText(setting.value, style = text(TextSize.Small, color = if (selected) Paper else Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Filas de la lista de valores que caben a la vez. */
private const val CHOICES_VISIBLE = 8

/** Todos los valores de una opción, para ir derecho al que se quiere. */
@Composable
private fun Choices(ui: UiState, setting: Setting, at: Int, accent: Color) {
    val panel = Panel
    val shape = RoundedCornerShape(20.dp)
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).safe(20.dp, 20.dp), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(20.dp).widthIn(max = 420.dp).fillMaxWidth().clip(shape).background(lerp(panel, accent, wash(0.10f, accent)))
                .border(1.dp, Paper.copy(alpha = 0.12f), shape).padding(14.dp),
        ) {
            BasicText(setting.name.uppercase(), modifier = Modifier.padding(start = 12.dp, bottom = 10.dp, top = 2.dp), style = text(TextSize.Small, FontWeight.Bold, Muted).copy(letterSpacing = 3.sp), maxLines = 1)
            val first = (at - CHOICES_VISIBLE / 2).coerceIn(0, (setting.options.size - CHOICES_VISIBLE).coerceAtLeast(0))
            setting.options.drop(first).take(CHOICES_VISIBLE).forEachIndexed { index, option ->
                val selected = first + index == at
                val chosen = first + index == setting.at
                Row(
                    Modifier.fillMaxWidth()
                        .touchable(selected, Role.RadioButton, { if (chosen) "$option, ✓" else option }, pick = { ui.settingsPick = first + index }) { ui.press(KeyEvent.KEYCODE_BUTTON_A) }
                        .selectedRow(selected, panel, accent, RoundedCornerShape(Radius.Row), indicator = false).height(42.dp).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    setting.swatches.getOrNull(first + index)?.takeIf { it.isNotEmpty() }?.let { tones ->
                        val dot = RoundedCornerShape(Radius.Key)
                        Box(Modifier.size(width = 34.dp, height = 22.dp).clip(dot).background(Brush.verticalGradient(listOf(Color(tones.first()), Color(tones.last())))).border(1.dp, Color.White.copy(alpha = 0.35f), dot))
                        Spacer(Modifier.width(Space.S3))
                    }
                    BasicText(option, modifier = Modifier.weight(1f), style = text(TextSize.Row, if (chosen) FontWeight.Bold else FontWeight.Normal, if (selected || chosen) Paper else Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (chosen) BasicText("✓", style = text(TextSize.Row, FontWeight.Bold, lerp(accent, Color.White, 0.4f)))
                }
            }
        }
    }
}
