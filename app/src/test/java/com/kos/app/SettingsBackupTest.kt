package com.kos.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsBackupTest {
    private fun ok(check: BackupCheck): BackupCheck.Ok = check as? BackupCheck.Ok ?: error("se esperaba Ok y fue ${(check as BackupCheck.Bad).why}")
    private fun why(check: BackupCheck): BackupProblem = (check as? BackupCheck.Bad ?: error("se esperaba un rechazo")).why

    @Test
    fun `export keeps only known settings and keeps their types`() {
        val all = mapOf(
            "theme" to 2, "oled" to true, "backdrop" to "Aurora", "hidden_systems" to setOf("gba", "nes"), "eq_manual" to "0,1,-2,3,4",
            "system" to "gba", "played" to setOf("1700000000|gba/zelda.gba"), "favorites" to setOf("gba/zelda.gba"), "unknown_key" to 1,
        )
        val out = exportable(all)
        assertEquals(setOf("theme", "oled", "backdrop", "hidden_systems", "eq_manual"), out.keys)
        assertEquals(2, out["theme"])
        assertEquals(true, out["oled"])
        assertEquals(setOf("gba", "nes"), out["hidden_systems"])
        // Salen ordenadas: el archivo no cambia de una exportación a otra.
        assertEquals(out.keys.sorted(), out.keys.toList())
    }

    @Test
    fun `export drops a known key whose value would not be accepted back`() {
        val out = exportable(mapOf("theme" to 999, "oled" to 1, "backdrop" to "../etc", "legend" to false))
        assertEquals(setOf("legend"), out.keys)
    }

    @Test
    fun `every key the app writes is either allowed or explicitly excluded`() {
        val rules = backupRules(listOf("gba"), listOf("gbc"), listOf("Cover"))
        val written = listOf(
            "view", "sort", "cards", "systems_layout", "systems_size", "logo_height", "count_place", "covers", "oled", "legend",
            "show_clock", "show_battery", "hidden_systems", "pad_nintendo", "quick_keys", "keep_game", "reflections", "vfx",
            "cart_sounds", "scrape_auto", "scrape_region", "scrape_Cover", "card_back", "theme", "eq", "eq_manual", "lang", "backdrop",
            "backdrop_custom", "accent", "model_gbc", "crop_gba", "upright_gba", "filter_gba", "frame_gba", "stage_size",
            "stage_covers", "list_size", "games_size", "video_sound", "saver_delay", "videos", "video_delay", "boxes3d", "font",
            "fx_level", "fx_custom", "fx_backdrop", "fx_glow", "fx_depth", "fx_shadows", "fx_motion", "fx_blur", "fx_reflections", PERF_KEY,
        )
        for (key in written) assertNotNull("$key debería viajar", ruleFor(key, rules))
        val kept = listOf(
            "system", "played", "kept_state", "in_game_on", "in_game_asked", "favorites", "hidden_games", "shelves", "dual", "fx_auto_cap", "shell_gba/zelda.gba",
            "emu_gba", "emu_app_gba", "label_gba", "spoken_mgba", "game_screen_gba",
        )
        for (key in kept) {
            assertTrue("$key debería estar excluida", isExcluded(key))
            assertNull(ruleFor(key, rules))
        }
    }

    @Test
    fun `no rule of the table is shadowed by an exclusion`() {
        for (key in BACKUP_RULES.keys) assertFalse("$key tiene regla y a la vez está excluida", isExcluded(key))
    }

    @Test
    fun `an excluded key is never exported or imported even if a rule names it`() {
        val rules = BACKUP_RULES + mapOf(
            "system" to PrefRule(PrefType.Text, max = 40), "kept_state" to PrefRule(PrefType.Text, max = 400),
            "emu_gba" to PrefRule(PrefType.Text, max = 40), "shell_x" to PrefRule(PrefType.Text, max = 400),
        )
        val all = mapOf("system" to "gba", "kept_state" to "/sdcard/RetroArch/states/a.state|1", "emu_gba" to "mgba", "shell_x" to "|||/sdcard/a.png", "theme" to 1)
        assertEquals(setOf("theme"), exportable(all, rules).keys)
        val check = ok(checkBackup(BACKUP_VERSION, all, rules))
        assertEquals(setOf("theme"), check.values.keys)
        assertEquals(4, check.skipped)
    }

    @Test
    fun `secrets are never exported or imported even with a rule`() {
        val names = listOf("web_pin", "panel_secret", "ss_password", "sspassword", "ssid", "api_token", "csrf", "session_cookie", "login_user", "devpassword")
        val rules = names.associateWith { PrefRule(PrefType.Text, max = 100) } + ("theme" to whole())
        val all = names.associateWith { "valor" } + ("theme" to 3)
        assertEquals(setOf("theme"), exportable(all, rules).keys)
        assertEquals(setOf("theme"), ok(checkBackup(BACKUP_VERSION, all, rules)).values.keys)
        for (name in names) assertTrue("$name debería ser sensible", isExcluded(name))
    }

    private fun whole() = PrefRule(PrefType.Whole, 0, 63)

    @Test
    fun `a key that looks like a path is excluded`() {
        assertTrue(isExcluded("roms/gba"))
        assertTrue(isExcluded("C:\\games"))
        assertFalse(isExcluded("show_clock"))
        assertFalse(isExcluded("pad_nintendo"))
    }

    @Test
    fun `the version must be the current one`() {
        val entries = mapOf("theme" to 1)
        assertEquals(BackupProblem.Version, why(checkBackup(null, entries)))
        assertEquals(BackupProblem.Version, why(checkBackup(0, entries)))
        assertEquals(BackupProblem.Version, why(checkBackup(BACKUP_VERSION + 1, entries)))
        assertEquals(1, ok(checkBackup(BACKUP_VERSION, entries)).values.size)
    }

    @Test
    fun `a known key with the wrong type rejects the whole file`() {
        assertEquals(BackupProblem.Value, why(checkBackup(BACKUP_VERSION, mapOf("oled" to 1, "theme" to 1))))
        assertEquals(BackupProblem.Value, why(checkBackup(BACKUP_VERSION, mapOf("theme" to true))))
        assertEquals(BackupProblem.Value, why(checkBackup(BACKUP_VERSION, mapOf("theme" to 1L))))
        assertEquals(BackupProblem.Value, why(checkBackup(BACKUP_VERSION, mapOf("theme" to 1.5f))))
        assertEquals(BackupProblem.Value, why(checkBackup(BACKUP_VERSION, mapOf("backdrop" to 3))))
        assertEquals(BackupProblem.Value, why(checkBackup(BACKUP_VERSION, mapOf("hidden_systems" to "gba"))))
        // Un valor que no se pudo leer con el tipo que declaraba llega como null.
        assertEquals(BackupProblem.Value, why(checkBackup(BACKUP_VERSION, mapOf("theme" to null))))
    }

    @Test
    fun `numbers outside their range are rejected`() {
        assertEquals(BackupProblem.Value, why(checkBackup(BACKUP_VERSION, mapOf("theme" to -1))))
        assertEquals(BackupProblem.Value, why(checkBackup(BACKUP_VERSION, mapOf("theme" to 64))))
        assertEquals(BackupProblem.Value, why(checkBackup(BACKUP_VERSION, mapOf("systems_size" to 3))))
        assertEquals(BackupProblem.Value, why(checkBackup(BACKUP_VERSION, mapOf("saver_delay" to Int.MAX_VALUE))))
        assertTrue(checkBackup(BACKUP_VERSION, mapOf("lang" to -1, "systems_size" to 2, "saver_delay" to 300)) is BackupCheck.Ok)
    }

    @Test
    fun `unknown and excluded keys are skipped and counted`() {
        val check = ok(checkBackup(BACKUP_VERSION, mapOf("theme" to 1, "from_a_newer_version" to "x", "system" to "gba", "emu_gba" to "mgba")))
        assertEquals(setOf("theme"), check.values.keys)
        assertEquals(3, check.skipped)
    }

    @Test
    fun `a file with nothing to apply is rejected`() {
        assertEquals(BackupProblem.Empty, why(checkBackup(BACKUP_VERSION, emptyMap())))
        assertEquals(BackupProblem.Empty, why(checkBackup(BACKUP_VERSION, mapOf("system" to "gba", "nothing" to 1))))
    }

    @Test
    fun `too many entries are rejected`() {
        val many = (0 until 2001).associate { "k$it" to 1 }
        assertEquals(BackupProblem.Format, why(checkBackup(BACKUP_VERSION, many)))
    }

    @Test
    fun `texts keep to their shape and length`() {
        fun check(key: String, value: Any) = checkBackup(BACKUP_VERSION, mapOf(key to value))
        assertTrue(check("backdrop", "Aurora") is BackupCheck.Ok)
        assertEquals(BackupProblem.Value, why(check("backdrop", "../../etc/passwd")))
        assertEquals(BackupProblem.Value, why(check("backdrop", "")))
        assertEquals(BackupProblem.Value, why(check("backdrop", "A".repeat(33))))
        assertEquals(BackupProblem.Value, why(check("accent", "Rojo\n")))
        // Cada tipografía viaja por su nombre de enum; uno con espacios o signos no pasaría.
        for (pick in FontPick.entries) assertTrue(pick.name, check("font", pick.name) is BackupCheck.Ok)
        assertEquals(BackupProblem.Value, why(check("font", "Press Start 2P")))
        assertTrue(check("backdrop_custom", "Four|265,75,90|330,80,95|220,85,85|180,85,90") is BackupCheck.Ok)
        assertTrue(check("backdrop_custom", "Solid|265,75,90") is BackupCheck.Ok)
        assertEquals(BackupProblem.Value, why(check("backdrop_custom", "Four|a,b,c")))
        assertEquals(BackupProblem.Value, why(check("backdrop_custom", "Four|/sdcard,1,2")))
        assertTrue(check("eq_manual", "0,1,-2,3,4") is BackupCheck.Ok)
        assertEquals(BackupProblem.Value, why(check("eq_manual", "0,1,x")))
        assertEquals(BackupProblem.Value, why(check("eq_manual", "1".repeat(100))))
    }

    @Test
    fun `sets are bounded in size and in every element`() {
        fun check(value: Any) = checkBackup(BACKUP_VERSION, mapOf("hidden_systems" to value))
        assertTrue(check(setOf("gba", "kos-music")) is BackupCheck.Ok)
        assertTrue(check(emptySet<String>()) is BackupCheck.Ok)
        assertEquals(BackupProblem.Value, why(check((0 until 257).map { "s$it" }.toSet())))
        assertEquals(BackupProblem.Value, why(check(setOf("a".repeat(65)))))
        assertEquals(BackupProblem.Value, why(check(setOf("/sdcard/roms"))))
        assertEquals(BackupProblem.Value, why(check(setOf("gba", 3))))
    }

    @Test
    fun `per system keys only exist for real systems`() {
        val gba = SYSTEMS.first().id
        assertTrue(checkBackup(BACKUP_VERSION, mapOf("crop_$gba" to true, "filter_$gba" to 2, "frame_$gba" to 1, "upright_$gba" to false)) is BackupCheck.Ok)
        val check = ok(checkBackup(BACKUP_VERSION, mapOf("theme" to 1, "crop_nonexistent" to true, "filter_nonexistent" to 2)))
        assertEquals(setOf("theme"), check.values.keys)
        assertEquals(2, check.skipped)
        // Los modelos solo existen donde la consola los tiene.
        val withModels = MODELS.keys.first()
        assertTrue(checkBackup(BACKUP_VERSION, mapOf("model_$withModels" to 1)) is BackupCheck.Ok)
        assertEquals(BackupProblem.Empty, why(checkBackup(BACKUP_VERSION, mapOf("model_nonexistent" to 1))))
    }

    @Test
    fun `an export reads back as the same values`() {
        val all = mapOf(
            "theme" to 2, "oled" to false, "lang" to -1, "backdrop" to "Aurora", "hidden_systems" to setOf("gba", "nes"),
            "eq_manual" to "0,1,-2,3,4", "system" to "gba", "favorites" to setOf("gba/a.gba"),
        )
        val exported = exportable(all)
        val back = ok(checkBackup(BACKUP_VERSION, exported))
        assertEquals(exported, back.values)
        assertEquals(0, back.skipped)
    }

    @Test
    fun `long and float settings keep their type`() {
        val rules = mapOf("big" to PrefRule(PrefType.Big, 0, 1L shl 40), "ratio" to PrefRule(PrefType.Decimal))
        assertEquals(PrefType.Big, prefTypeOf(5L))
        assertEquals(PrefType.Decimal, prefTypeOf(0.5f))
        assertEquals(PrefType.Whole, prefTypeOf(5))
        assertEquals(PrefType.Items, prefTypeOf(setOf("a")))
        assertNull(prefTypeOf(1.5))
        val out = exportable(mapOf("big" to (1L shl 33), "ratio" to 0.25f), rules)
        assertEquals(mapOf("big" to (1L shl 33), "ratio" to 0.25f), out)
        // Un entero no pasa por largo ni al revés: el tipo tiene que coincidir.
        assertEquals(BackupProblem.Value, why(checkBackup(BACKUP_VERSION, mapOf("big" to 5), rules)))
        assertEquals(BackupProblem.Value, why(checkBackup(BACKUP_VERSION, mapOf("ratio" to Float.NaN), rules)))
        assertTrue(checkBackup(BACKUP_VERSION, mapOf("big" to 5L, "ratio" to 1f), rules) is BackupCheck.Ok)
    }

    @Test
    fun `visual levels travel and old switches still count`() {
        for (level in FxLevel.entries) assertTrue(checkBackup(BACKUP_VERSION, mapOf("fx_level" to level.name)) is BackupCheck.Ok)
        val now = overridesOf(fxOf(FxLevel.Balanced, FxLevel.Max, emptyMap())) + mapOf("fx_level" to "Balanced", "fx_custom" to true)
        assertEquals(now, ok(checkBackup(BACKUP_VERSION, exportable(now))).values)
        // Una copia de antes de los niveles: se quitan los de aquí y, al abrir, se pasan los suyos.
        val old = ok(checkBackup(BACKUP_VERSION, mapOf("vfx" to false, "reflections" to true))).values
        assertTrue("fx_level" in staleFx(old))
        assertEquals(Amount.Off, fxOf(FxLevel.Auto, FxLevel.Max, migrateFx(now - staleFx(old) + old)).glow)
        // Una nueva lleva los dos: mandan los niveles. Y una sin efectos no toca nada.
        assertTrue(staleFx(now + old).isEmpty())
        assertTrue(staleFx(mapOf("theme" to 1)).isEmpty())
    }

    @Test
    fun `accepted sets are copies`() {
        val mine = mutableSetOf("gba")
        val check = ok(checkBackup(BACKUP_VERSION, mapOf("hidden_systems" to mine)))
        mine.add("nes")
        assertEquals(setOf("gba"), check.values["hidden_systems"])
    }
}
