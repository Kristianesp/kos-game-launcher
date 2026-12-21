package com.kos.app

import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsTest {
    @Test
    fun noSystemLeavesOnlyGeneralSettings() {
        // Biblioteca vacía: aunque se pidan los de un sistema, salen los generales de la sección elegida.
        val ui = UiState().apply { settingsGeneral = false; settingsSection = Section.App }
        val ids = settingsGroups(ui, null).flatMap { it.lines }.flatten()
        assertEquals(sectionGroups(Section.App, ui).flatMap { it.lines }.flatten(), ids)
    }

    @Test
    fun consoleModelOnlyWithRealisticCards() {
        val gbc = SYSTEMS.first { it.id == "gbc" }
        val ui = UiState()
        for (style in CardStyle.entries) {
            ui.cards = style
            val ids = systemGroups(gbc, ui).flatMap { it.lines }.flatten()
            assertEquals(style == CardStyle.Real, 68 in ids)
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
        assertEquals(emptySet<Int>(), setOf(HIDDEN_GAMES_ROW, FIND_ROW, RECENT_ROW, RESCAN_ROW) intersect (taken + each + FX_ROW + FX_CUSTOM_ROW + PERF_ROW).toSet())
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
        assertEquals(true, HIDDEN_GAMES_ROW in groups.flatMap { it.lines }.flatten())
    }

    @Test
    fun bezelColourOnlyWithBezels() {
        val ui = UiState()
        fun shown() = 4 in sectionGroups(Section.Play, ui).flatMap { it.lines }.flatten()
        assertEquals(false, shown())
        ui.frames["gba"] = Frame.Bezel
        assertEquals(true, shown())
    }

    @Test
    fun blackScreenIsInOnePlaceOnly() {
        val ui = UiState()
        val before = Dual.available
        try {
            for (two in listOf(true, false)) {
                Dual.available = two
                val where = Section.shown().filter { section -> 52 in sectionGroups(section, ui).flatMap { it.lines }.flatten() }
                assertEquals(listOf(if (two) Section.Dual else Section.Look), where)
            }
        } finally {
            Dual.available = before
        }
    }

    @Test
    fun everyButtonOfTheSystemsScreenHasItsRow() {
        // La leyenda no los nombra todos: sus opciones, sí.
        for (def in SYSTEMS) {
            val ids = systemGroups(def, UiState()).flatMap { it.lines }.flatten()
            assertEquals(true, ids.containsAll(listOf(FIND_ROW, RECENT_ROW, RESCAN_ROW)))
        }
    }
}
