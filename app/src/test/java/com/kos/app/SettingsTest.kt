package com.kos.app

import android.content.Context
import android.content.ContextWrapper
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class SettingsTest {
    /** Unos ajustes con estos sistemas encontrados, cada uno con un juego. */
    private fun uiWith(vararg ids: String) = UiState().apply {
        library = ids.map { id -> SYSTEMS.first { it.id == id }.let { GameSystem(it, listOf(Game(File("/roms/$id/uno.rom"), "Uno", null))) } }
        systems = library
    }

    private fun ids(section: Section, ui: UiState) = sectionGroups(section, ui).flatMap { it.lines }.flatten()

    /** Un contexto sin nada dentro: basta para las opciones que no miran el aparato. */
    private val context by lazy {
        val unsafe = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe").apply { isAccessible = true }.get(null)
        unsafe.javaClass.getMethod("allocateInstance", Class::class.java).invoke(unsafe, ContextWrapper::class.java) as Context
    }

    /** Hace [work] con lo de las dos pantallas y lo devuelve a como estaba. */
    private fun keepingDual(work: () -> Unit) {
        val (available, mode, covers) = Triple(Dual.available, Dual.mode, Dual.stageCovers)
        try { work() } finally { Dual.available = available; Dual.mode = mode; Dual.stageCovers = covers }
    }

    @Test
    fun noSystemLeavesOnlyGeneralSettings() {
        // Biblioteca vacía: no hay de quién ser la sección del sistema, y las demás siguen teniendo opciones.
        val ui = UiState()
        assertEquals(false, Section.System in Section.shown(ui))
        assertEquals(emptyList<Int>(), ids(Section.System, ui))
        for (section in Section.shown(ui)) assertEquals(section.name, true, ids(section, ui).isNotEmpty())
        assertEquals(true, Section.System in Section.shown(uiWith("gbc")))
    }

    /** Con [ui] en la sección de su sistema, en la opción [row]. */
    private fun tuning(ui: UiState, id: String, row: Int) = ui.apply {
        settingsSystem = id
        settingsSection = Section.System
        settingsRow = row
        settingsRail = false
    }

    @Test
    fun losingTheTunedSystemLeavesSomethingToChoose() {
        val ui = tuning(uiWith("gba", "snes"), "snes", 8)
        assertEquals(false, settleSettings(ui))
        // Desaparece el que se ajustaba: se pasa a otro, sin una lista abierta que ya no es la suya.
        ui.settingsPick = 1
        ui.systems = ui.systems.take(1)
        assertEquals(true, settleSettings(ui))
        assertEquals(listOf("gba", -1, Section.System), listOf(ui.settingsSystem, ui.settingsPick, ui.settingsSection))
        assertEquals(false, settleSettings(ui))
        // No queda ninguno: a las secciones, en una que tenga opciones.
        ui.settingsPick = 1
        ui.systems = emptyList()
        assertEquals(true, settleSettings(ui))
        assertEquals(listOf(Section.Games, true, -1), listOf(ui.settingsSection, ui.settingsRail, ui.settingsPick))
        ui.settingsRow = ids(ui.settingsSection, ui).first()
        assertEquals(false, settleSettings(ui))
    }

    @Test
    fun changingTheDualModeDoesNotLeaveAHiddenOption() = keepingDual {
        val ui = uiWith("gba")
        Dual.available = true
        Dual.mode = 1
        ui.settingsSection = Section.Dual
        ui.settingsRow = 26
        assertEquals(false, settleSettings(ui))
        Dual.mode = 2
        assertEquals(true, settleSettings(ui))
        assertEquals(Section.Dual, ui.settingsSection)
    }

    @Test
    fun cardStyleShowsASampleOnlyWithItsImage() {
        val ui = tuning(uiWith("gba"), "gba", 2)
        val system = ui.library.first()
        ui.cards = CardStyle.Real
        assertEquals(false, sampled(ui, system))
        for (style in CardStyle.entries) ui.arts[artKey(style, system.def)] = File("/art.png")
        assertEquals(true, sampled(ui, system))
        ui.cards = CardStyle.Text
        assertEquals(false, sampled(ui, system))
    }

    @Test
    fun consoleModelOnlyWithRealisticCards() {
        val ui = uiWith("gbc")
        val rows = MODEL_ROWS until MODEL_ROWS + MODELS.size
        for (style in CardStyle.entries) {
            ui.cards = style
            val own = listOf(MODEL_ROWS + MODELS.keys.indexOf("gbc")).takeIf { style == CardStyle.Real }.orEmpty()
            assertEquals(own, ids(Section.Systems, ui).filter { it in rows })
            assertEquals(emptyList<Int>(), ids(Section.System, ui).filter { it in rows })
        }
    }

    @Test
    fun effectRowsOnlyWhileCustomising() {
        val ui = UiState()
        val each = FX_AMOUNTS.keys + FX_BLUR_ROW + FX_REFLECTIONS_ROW
        fun ids() = sectionGroups(Section.Look, ui).flatMap { it.lines }.flatten()
        try {
            fxCustom = false
            assertEquals(emptySet<Int>(), ids().toSet() intersect each)
            assertEquals(true, FX_ROW in ids() && FX_CUSTOM_ROW in ids())
            fxCustom = true
            assertEquals(each, ids().toSet() intersect each)
        } finally {
            fxCustom = false
        }
        assertEquals(true, PERF_ROW in sectionGroups(Section.Play, ui).flatMap { it.lines }.flatten())
        // Sus números no son los de los modelos ni los de los tipos de imagen.
        val taken = (MODEL_ROWS until MODEL_ROWS + MODELS.size) + (37 until 37 + MediaKind.entries.size) + listOf(GENERAL_ROW, WEB_ROW, CORE_ROW, FONT_ROW, LICENSES_ROW)
        assertEquals(emptySet<Int>(), (each + FX_ROW + FX_CUSTOM_ROW + PERF_ROW) intersect taken.toSet())
        assertEquals(emptySet<Int>(), setOf(HIDDEN_GAMES_ROW, FIND_ROW, RECENT_ROW, RESCAN_ROW, SYSTEM_ROW, BOX_ROW, EMU_REMOVE_ROW, ONLY_GAME_ROW, FILTER_LIST_ROW) intersect (taken + each + FX_ROW + FX_CUSTOM_ROW + PERF_ROW).toSet())
    }

    @Test
    fun logoAndCountGoToAdvanced() {
        val ui = UiState()
        val groups = sectionGroups(Section.Systems, ui)
        assertEquals(S.GROUP_ADVANCED, groups.last().title)
        for (style in CardStyle.entries) {
            ui.cards = style
            val ids = sectionGroups(Section.Systems, ui).last().lines.flatten()
            assertEquals(listOfNotNull(57, 58, 24.takeIf { style.dark }), ids)
        }
        assertEquals(listOf(64, HIDDEN_GAMES_ROW), sectionGroups(Section.Library, ui).last().lines.flatten())
    }

    @Test
    fun bezelColourOnlyWithBezels() {
        val ui = uiWith("gba", "nes")
        ui.settingsSystem = "gba"
        fun shown() = 4 in ids(Section.System, ui)
        assertEquals(false, shown())
        ui.frames["nes"] = Frame.Bezel
        assertEquals(false, shown())
        ui.frames["gba"] = Frame.Bezel
        assertEquals(true, shown())
    }

    @Test
    fun blackScreenIsInOnePlaceOnly() = keepingDual {
        val ui = uiWith("gba")
        for (two in listOf(true, false)) {
            Dual.available = two
            assertEquals(listOf(Section.Scraper), Section.shown(ui).filter { 52 in ids(it, ui) })
        }
    }

    @Test
    fun everyButtonOfTheSystemsScreenHasItsRow() {
        // La leyenda no los nombra todos: la biblioteca, sí, también vacía.
        for (ui in listOf(UiState(), uiWith("gba"))) assertEquals(true, ids(Section.Library, ui).containsAll(listOf(FIND_ROW, RECENT_ROW, RESCAN_ROW)))
    }

    @Test
    fun everyOptionIsInOnePlaceOnly() = keepingDual {
        val ui = uiWith("gbc", "snes")
        ui.settingsSystem = "gbc"
        ui.cards = CardStyle.Real
        ui.covers = Covers.Media
        ui.screen = Screen.Games
        ui.frames["gbc"] = Frame.Bezel
        for (mode in 0..2) {
            Dual.available = mode > 0
            Dual.mode = mode
            val all = Section.shown(ui).flatMap { ids(it, ui) }
            assertEquals(listOf(SYSTEM_ROW), all.groupBy { it }.filterValues { it.size > 1 }.keys.toList())
        }
    }

    @Test
    fun labelOptionsOnlyWhileTheMediaShows() = keepingDual {
        val ui = uiWith("snes")
        val label = setOf(25, 11, 12)
        fun shown() = ids(Section.Games, ui).toSet() intersect label
        val whole = setOfNotNull(25, 11, 12.takeIf { canTurn(ui.tuned!!.def) })
        Dual.available = false
        Dual.stageCovers = Covers.Media
        ui.covers = Covers.Flat
        assertEquals(emptySet<Int>(), shown())
        ui.covers = Covers.Media
        assertEquals(whole, shown())
        // El escaparate también lo enseña, en la pantalla que esté; sin usar la otra pantalla, no.
        ui.covers = Covers.Flat
        Dual.available = true
        for (mode in 0..2) {
            Dual.mode = mode
            assertEquals(if (mode == 0) emptySet() else whole, shown())
        }
        Dual.stageCovers = Covers.Box
        assertEquals(emptySet<Int>(), shown())
    }

    @Test
    fun arrowsNeverRunAnAction() = keepingDual {
        val ui = uiWith("snes")
        ui.screen = Screen.Games
        ui.covers = Covers.Media
        Dual.available = false
        val actions = setOf(
            9, 10, 27, 28, 29, 34, 46, 47, 53, 60, 63, 64, 67, WEB_ROW, LICENSES_ROW, HIDDEN_GAMES_ROW, FIND_ROW, RECENT_ROW, RESCAN_ROW,
            BOX_ROW, EMU_REMOVE_ROW, ONLY_GAME_ROW, FILTER_LIST_ROW,
        )
        for (id in actions) assertEquals("$id", false, settingOf(context, ui, ui.tuned, id).turns)
        // Y las demás, menos las que preguntan al aparato, cambian con ellas. El núcleo que se baja o se borra también espera a A.
        val asking = setOf(8, 14, CORE_ROW, PERF_ROW)
        for (id in Section.shown(ui).flatMap { ids(it, ui) } - actions - asking) assertEquals("$id", true, settingOf(context, ui, ui.tuned, id).turns)
    }

    @Test
    fun hidingAsksTwice() {
        val ui = uiWith("snes")
        assertEquals(S.HIDE_GO.s, settingOf(context, ui, ui.tuned, 63).value)
        ui.settingsArmed = 63
        assertEquals(S.CONFIRM_AGAIN.s, settingOf(context, ui, ui.tuned, 63).value)
    }

    @Test
    fun favouritesTuneTheRealSystemOfTheGame() {
        val ui = uiWith("gba", "snes")
        val (gba, snes) = ui.library
        val favorites = GameSystem(favoritesDef(), listOf(snes, gba).map { it.games.first().copy(home = it.def) })
        ui.systems = listOf(favorites) + ui.library
        ui.screen = Screen.Games
        assertEquals("snes", ui.ahead)
        ui.gameIndex[FAVORITES] = 1
        assertEquals("gba", ui.ahead)
        // Ni la colección ni la música se ajustan, y pasar a otro sistema no mueve la lista.
        ui.systems += GameSystem(SystemDef(MUSIC, "", "", 0, Launch.Own), emptyList())
        assertEquals(listOf("gba", "snes"), ui.tunable.map { it.def.id })
        ui.settingsSystem = "snes"
        assertEquals("snes", ui.tuned?.def?.id)
        assertEquals(favorites, ui.current)
        ui.systemIndex = ui.systems.lastIndex
        assertEquals(null, ui.ahead)
    }

    @Test
    fun legendFollowsTheRow() {
        fun caps(section: Section, setting: Setting, boxes: Boolean = false) = optionHints(section, setting, boxes).split("     ")
        val few = Setting("", "", listOf("a", "b"), 0)
        val many = Setting("", "", listOf("a", "b", "c", "d"), 0)
        val action = Setting("", "", value = "a")
        assertEquals(4, caps(Section.System, few).size)
        assertEquals(S.HINT_ACCEPT.s, caps(Section.System, few)[1])
        assertEquals(S.HINT_ALL.s, caps(Section.System, many)[1])
        assertEquals("L1 / R1  " + S.HINT_OTHER_SYSTEM.s, caps(Section.System, few)[2])
        assertEquals("L1 / R1  " + S.HINT_OTHER_SECTION.s, caps(Section.Games, few)[2])
        assertEquals(S.HINT_ACCEPT.s, caps(Section.Games, action).first())
        assertEquals(S.HINT_ACCEPT.s, caps(Section.Scraper, Setting("", "", on = true), boxes = true).first())
    }

    @Test
    fun moreOnlyHasActions() = keepingDual {
        Dual.available = false
        val ui = uiWith("snes")
        ui.screen = Screen.Games
        val game = ui.library.first().games.first()
        ui.details = game
        // Cómo se ven los juegos y las opciones del sistema van tras lo de la lista; ocultar, siempre al final.
        assertEquals(listOf(More.Favorite, More.Cart, More.Covers, More.Filter, More.Random, More.Jump, More.Find, More.Looks, More.System, More.Hide), moreRows(ui))
        ui.details = game.copy(app = "com.ejemplo")
        assertEquals(listOf(More.Favorite, More.Cart, More.AppImage, More.Filter, More.Random, More.Jump, More.Find, More.Looks), moreRows(ui))
    }

    @Test
    fun arrowsOfTheCartridgeOnlyChangeValues() {
        // Ni la imagen propia (22) ni restablecer (20).
        assertEquals(listOf(22, 20), CART_ROWS - CART_VALUES.toSet())
    }

    @Test
    fun everyCollectionLeadsToTheSettings() {
        assertEquals(listOf(1, GENERAL_ROW), shelfRows(FAVORITES))
        assertEquals(listOf(0, 1, 2, 3, GENERAL_ROW), shelfRows("mia"))
    }
}
