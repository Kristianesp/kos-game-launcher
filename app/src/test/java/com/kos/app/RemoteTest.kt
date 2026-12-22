package com.kos.app

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteTest {
    @Test
    fun remoteMenuKeysOpenSettings() {
        for (code in listOf(KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_SETTINGS, KeyEvent.KEYCODE_INFO, KeyEvent.KEYCODE_GUIDE, KeyEvent.KEYCODE_BOOKMARK, KeyEvent.KEYCODE_PROG_RED)) {
            assertTrue(remoteSettingsKey(code, fromPad = false, tv = true))
        }
    }

    @Test
    fun outsideTheTvOnlyMenuOpensSettings() {
        // En una portátil o en el móvil, ajustes, info y guía siguen siendo de Android, como antes.
        assertTrue(remoteSettingsKey(KeyEvent.KEYCODE_MENU, fromPad = false, tv = false))
        for (code in listOf(KeyEvent.KEYCODE_SETTINGS, KeyEvent.KEYCODE_INFO, KeyEvent.KEYCODE_GUIDE, KeyEvent.KEYCODE_BOOKMARK, KeyEvent.KEYCODE_PROG_RED)) {
            assertFalse(remoteSettingsKey(code, fromPad = false, tv = false))
        }
    }

    @Test
    fun okHeldNeedsTimeEvenWithAndroidLongPressFlag() {
        // Mandos que repiten ellos mismos: la marca llega en la primera repetición, a veces a 250 ms.
        assertFalse(okLongPress(250, longPress = true))
        assertFalse(okLongPress(LONG_OK_MIN_MS - 1, longPress = true))
        assertTrue(okLongPress(LONG_OK_MIN_MS, longPress = true))
        assertFalse(okLongPress(LONG_OK_MS - 1, longPress = false))
        assertTrue(okLongPress(LONG_OK_MS, longPress = false))
    }

    @Test
    fun padKeysAndSystemKeysDoNot() {
        // Desde un mando de juego, MENÚ no es START: ese mando ya tiene START.
        assertFalse(remoteSettingsKey(KeyEvent.KEYCODE_MENU, fromPad = true, tv = true))
        for (code in listOf(KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_HOME, KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE, KeyEvent.KEYCODE_DPAD_CENTER)) {
            assertFalse(remoteSettingsKey(code, fromPad = false, tv = true))
        }
    }

    @Test
    fun systemOptionsAlwaysReachTheOtherSections() {
        // OK mantenido abre las opciones de un sistema: están en el mismo panel, y ATRÁS lleva a las demás secciones, también a los ajustes de K'Os.
        val ui = UiState()
        for (def in SYSTEMS) {
            ui.systems = listOf(GameSystem(def, emptyList()))
            assertTrue(Section.shown(ui).containsAll(listOf(Section.System, Section.Library, Section.App)))
        }
        try {
            for (lang in Lang.entries) {
                I18n.choice = lang
                for (setting in listOf(Setting("", "", listOf("a", "b"), 0), Setting("", "", value = "a"))) {
                    val told = remoteHints(optionHints(Section.System, setting, boxes = false), "BACK", "MENU", "HOLD")
                    assertTrue(told, told.split("     ").last().startsWith("BACK  "))
                    assertFalse(told, "L1" in told)
                }
            }
        } finally {
            I18n.choice = null
        }
    }

    @Test
    fun legendsNameFourActionsAtMost() {
        val all = listOf(
            S.HINTS_SYSTEMS, S.HINTS_SYSTEMS_TV, S.HINTS_SHELF, S.HINTS_SHELF_TV, S.HINTS_PLAYER, S.HINTS_PLAYER_TV, S.HINTS_GAMES, S.HINTS_GAMES_TV,
            S.HINTS_APPS, S.HINTS_APPS_TV, S.HINTS_DETAILS, S.HINTS_MORE, S.HINTS_FILTER, S.HINTS_RECENT, S.HINTS_MUSIC, S.HINTS_MUSIC_MORE, S.HINTS_PICK_LIST,
            S.HINTS_PICK_ONE, S.HINTS_PICK_NAME, S.HINTS_ACCOUNT, S.HINTS_OPTIONS, S.HINTS_RAIL, S.HINTS_SHELF_PANEL, S.HINTS_SETTINGS,
        )
        try {
            for (lang in Lang.entries) {
                I18n.choice = lang
                for (hints in all) assertTrue("${lang.name} ${hints.name}: ${hints.s}", hints.s.split("     ").size <= 4)
            }
        } finally {
            I18n.choice = null
        }
    }

    @Test
    fun remoteLegendSpeaksOfRemoteKeys() {
        val def = SYSTEMS.first { !it.own && it.id != MUSIC }
        assertEquals(S.HINTS_SYSTEMS, systemsHints(def, remote = false))
        assertEquals(S.HINTS_SYSTEMS_TV, systemsHints(def, remote = true))
        // En ningún idioma habla de botones que el mando de la tele no tiene.
        try {
            for (lang in Lang.entries) {
                I18n.choice = lang
                for (hints in listOf(S.HINTS_SYSTEMS_TV, S.HINTS_SHELF_TV, S.HINTS_PLAYER_TV, S.HINTS_GAMES_TV, S.HINTS_APPS_TV)) {
                    val text = hints.s
                    // Y al pasar por la leyenda se queda como está.
                    assertEquals(text, remoteHints(text, S.HINT_KEY_BACK.s, S.HINT_KEY_MENU.s, S.HINT_KEY_HOLD.s))
                    assertFalse(text, Regex("\\b(START|SELECT|L1|R1)\\b|(^|\\s)[ABXY]  ").containsMatchIn(text))
                }
            }
        } finally {
            I18n.choice = null
        }
    }

    @Test
    fun okHeldDoesNotCloseThePanels() {
        val ui = UiState()
        assertFalse(ui.panelOpen)
        for (open in listOf<(Boolean) -> Unit>(
            { ui.settingsOpen = it }, { ui.cartOpen = it }, { ui.shelfOpen = it }, { ui.more = if (it) More.Favorite else null }, { ui.filterRow = if (it) FilterRow.Genre else null },
        )) {
            open(true)
            assertTrue(ui.panelOpen)
            // Con el teclado encima, OK mantenido sigue siendo el espacio.
            ui.picker = Picker(Pick.NewGames, null, "", emptyList(), emptySet())
            assertFalse(ui.panelOpen)
            ui.picker = null
            open(false)
            assertFalse(ui.panelOpen)
        }
    }

    @Test
    fun textsForTheRemoteOnlyNameItsKeys() {
        val texts = listOf(
            S.HELP_COVERS, S.HELP_GAMES_VIEW, S.HELP_VIDEOS, S.HELP_VIDEO_SOUND, S.HELP_SCRAPE_NOW, S.HELP_RECENT_GO, S.HELP_FIND_GAME, S.HELP_RESCAN, S.HELP_GAME_SCREEN,
            S.CONFIRM_AGAIN, S.SHELF_DELETE_SURE, S.HIDE_GAME_SURE, S.SAVER_GO, S.NEED_ACCESS_HOW, S.NEED_ACCESS_HOW_OLD, S.SHELF_EMPTY, S.NO_GAMES_HOW, S.NO_MUSIC_HOW,
        )
        val buttons = Regex("(?<![\\w'’])([ABXY]|L[12]|R[123]|SELECT|START)(?![\\w'’])")
        try {
            for (lang in Lang.entries) {
                I18n.choice = lang
                for (id in texts) {
                    Press.remote = false
                    val pad = id.s
                    assertTrue(pad, buttons.containsMatchIn(pad))
                    Press.remote = true
                    val told = id.s
                    assertTrue("${lang.name} ${id.name}", told.isNotBlank())
                    assertFalse(told, buttons.containsMatchIn(told))
                    assertEquals(told, pad.endsWith('.'), told.endsWith('.'))
                }
            }
        } finally {
            Press.remote = false
            I18n.choice = null
        }
    }
}
