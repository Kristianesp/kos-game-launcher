package com.kos.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CoreLanguageTest {
    private val flycast = CORE_LANGUAGES.getValue("flycast")

    @Test fun replacesOnlyTheFactoryValue() {
        val text = "reicast_hle_bios = \"disabled\"\nreicast_language = \"English\"\nreicast_region = \"USA\"\n"
        assertEquals(text.replace("English", "Spanish"), withLanguage(text, flycast, Lang.Es, null))
        assertNull(withLanguage(text.replace("English", "Japanese"), flycast, Lang.Es, null))
        assertNull(withLanguage(text.replace("English", "Spanish"), flycast, Lang.Es, null))
    }

    @Test fun addsTheMissingLine() {
        assertEquals("dolphin_language = \"4\"\n", withLanguage("", CORE_LANGUAGES.getValue("dolphin"), Lang.Es, null))
        assertEquals("a = \"1\"\nreicast_language = \"French\"\n", withLanguage("a = \"1\"", flycast, Lang.Fr, null))
        assertNull(withLanguage("", flycast, Lang.En, null))
    }

    @Test fun followsALaterChangeOfLanguage() {
        val ours = "reicast_language = \"Spanish\"\n"
        assertEquals("reicast_language = \"English\"\n", withLanguage(ours, flycast, Lang.En, Lang.Es))
        assertNull(withLanguage(ours, flycast, Lang.En, null))
        assertNull(withLanguage(ours, flycast, Lang.Pt, Lang.Es))
    }
}
