package com.kos.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LicensesTest {
    @Test
    fun everyBuiltinCoreHasItsLicense() {
        val listed = LICENSES.mapNotNull { it.core }
        for (core in BUILTIN_CORES) assertTrue("falta la licencia de $core", core in listed)
    }

    @Test
    fun everyFontHasItsLicense() {
        // La del sistema es la de Android, no va en el APK.
        val listed = LICENSES.mapNotNull { it.font }
        for (font in FontPick.entries.filter { it != FontPick.System }) assertTrue("falta la licencia de $font", font in listed)
    }

    @Test
    fun noDuplicateNames() {
        val names = LICENSES.map { it.name }
        assertEquals(names.toSet().size, names.size)
    }

    @Test
    fun theModifiedEngineSaysSo() {
        // La GPL pide avisar de que LibretroDroid va cambiado (el parche está en engine/).
        assertTrue(LICENSES.single { it.name.startsWith("LibretroDroid") }.modified)
    }

    @Test
    fun settingsRowOpensLicensesAtTheEnd() {
        val ids = sectionGroups(Section.App, UiState()).flatMap { it.lines }.flatten()
        assertEquals(LICENSES_ROW, ids.last())
    }
}
