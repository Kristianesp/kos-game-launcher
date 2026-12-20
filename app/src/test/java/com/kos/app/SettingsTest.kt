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
}
