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
    fun systemOptionsAlwaysReachGeneralSettings() {
        // OK mantenido abre las opciones de un sistema: desde ellas siempre se llega a los ajustes de K'Os.
        val ui = UiState()
        for (def in SYSTEMS) assertTrue(GENERAL_ROW in systemGroups(def, ui).flatMap { it.lines }.flatten())
    }

    @Test
    fun legendsNameFourActionsAtMost() {
        val all = listOf(
            S.HINTS_SYSTEMS, S.HINTS_SYSTEMS_TV, S.HINTS_SHELF, S.HINTS_SHELF_TV, S.HINTS_PLAYER, S.HINTS_PLAYER_TV, S.HINTS_GAMES, S.HINTS_GAMES_TV,
            S.HINTS_APPS, S.HINTS_APPS_TV, S.HINTS_DETAILS, S.HINTS_MORE, S.HINTS_FILTER, S.HINTS_RECENT, S.HINTS_MUSIC, S.HINTS_MUSIC_MORE, S.HINTS_PICK_LIST,
            S.HINTS_PICK_ONE, S.HINTS_PICK_NAME, S.HINTS_ACCOUNT, S.HINTS_OPTIONS, S.HINTS_SETTINGS,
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
}
