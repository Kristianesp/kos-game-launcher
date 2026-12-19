package com.kos.app

import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsTest {
    @Test
    fun noSystemLeavesOnlyGeneralSettings() {
        // Biblioteca vacía: aunque se pidan los de un sistema, salen los generales de la sección elegida.
        val ui = UiState().apply { settingsGeneral = false; settingsSection = Section.App }
        val ids = settingsGroups(ui, null).flatMap { it.lines }.flatten()
        assertEquals(sectionGroups(Section.App).flatMap { it.lines }.flatten(), ids)
    }
}
