package com.kos.app

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipesTest {
    private val base = Recipe("id", "Test", "", systems = listOf("psp"))

    private fun ok(command: String, recipe: Recipe = base): Recipe = (parseCommand(command, recipe) as Parsed.Ok).recipe

    @After
    fun reset() {
        Emulators.chosen.clear()
    }

    @Test
    fun pegasusAmStart() {
        val r = ok("am start --user 0 -a android.intent.action.VIEW -n org.ppsspp.ppsspp/.PpssppActivity -d {file.path}")
        assertEquals("org.ppsspp.ppsspp", r.pkg)
        assertEquals(".PpssppActivity", r.activity)
        assertEquals("android.intent.action.VIEW", r.action)
        assertEquals(Mark.ROM, r.data)
        assertFalse(r.clearTask)
    }

    @Test
    fun daijishoExtrasAndFlags() {
        val r = ok("-n com.retroarch.aarch64/com.retroarch.browser.retroactivity.RetroActivityFuture -e ROM {file.path} -e LIBRETRO opera --ez QUIT true --activity-clear-task")
        assertEquals(listOf(RecipeExtra("ROM", ExtraType.Text, Mark.ROM), RecipeExtra("LIBRETRO", ExtraType.Text, "opera"), RecipeExtra("QUIT", ExtraType.Bool, "true")), r.extras)
        assertTrue(r.clearTask)
        assertEquals(null, r.action)
    }

    @Test
    fun esdeCommand() {
        val r = ok("%EMULATOR_DUCKSTATION% %ACTIVITY_CLEAR_TASK% %ACTIVITY_CLEAR_TOP% %EXTRABOOL_resumeState%=false %EXTRA_bootPath%=%ROMSAF%", base.copy(pkg = "com.github.stenzek.duckstation"))
        assertEquals("com.github.stenzek.duckstation", r.pkg)
        assertEquals(listOf(RecipeExtra("resumeState", ExtraType.Bool, "false"), RecipeExtra("bootPath", ExtraType.Text, Mark.SAF)), r.extras)
        assertTrue(r.clearTask && r.clearTop)
        assertTrue(r.uses(Mark.SAF))
        assertFalse(r.uses(Mark.PROVIDER))
    }

    @Test
    fun esdeDataGetsViewAndArrays() {
        val r = ok("%DATA%=%ROMPROVIDER% %EXTRAARRAY_Args%=-r,a\\,b %EXTRAINTEGER_n%=3", base.copy(pkg = "a.b"))
        assertEquals("android.intent.action.VIEW", r.action)
        assertEquals(Mark.PROVIDER, r.data)
        assertEquals(listOf("-r", "a,b"), r.extras[0].items)
        assertEquals(RecipeExtra("n", ExtraType.Int, "3"), r.extras[1])
    }

    @Test
    fun unsupportedIsNamed() {
        assertEquals(Parsed.Unsupported("%INJECT%"), parseCommand("%EXTRA_game%=%INJECT%=%ROM%", base.copy(pkg = "a.b")))
        assertEquals(Parsed.Unsupported("{tags.id}"), parseCommand("-n a.b/.C -e launch {tags.id}", base))
        assertEquals(Parsed.Unsupported("-S"), parseCommand("-S -n a.b/.C", base))
        assertEquals(Parsed.Unsupported("--ei"), parseCommand("-n a.b/.C --ei n many", base))
        assertEquals(Parsed.NoPackage, parseCommand("-a android.intent.action.VIEW -d {file.uri}", base))
        assertEquals(Parsed.Unsupported("file://"), parseCommand("-n a.b/.C -d file://{file.path}", base))
        assertEquals(Parsed.Unsupported("file://"), parseCommand("%DATA%=file://%ROM%", base.copy(pkg = "a.b")))
        assertEquals(Parsed.Unsupported("file://"), parseCommand("-n a.b/.C --eu game file:///sdcard/x.iso", base))
    }

    @Test
    fun quotesKeepSpaces() {
        assertEquals(listOf("-e", "title", "Two words", ""), words("-e title \"Two words\" ''"))
    }

    @Test
    fun marksFilled() {
        val values = markValues("/storage/emulated/0/ROMs/psp/Game (E).iso", "a.b")
        assertEquals("/storage/emulated/0/ROMs/psp|Game (E)|a.b", fill("${Mark.DIR}|${Mark.BASE}|${Mark.PKG}", values))
    }

    @Test
    fun choiceFollowsKeyNotLabel() {
        // Dos emuladores con el mismo nombre: se abre el elegido, no el primero que se llame así.
        val other = Launch.App("Dolphin", "fork.dolphin", ".Main")
        val def = SystemDef("test", "Test", "T", 0L, Launch.App("Dolphin", "org.dolphinemu.dolphinemu", ".Main"), listOf(other))
        Emulators.chosen["test"] = other.key
        assertEquals(other, def.active)
        // Lo guardado antes, por nombre, sigue valiendo.
        Emulators.chosen["test"] = "Dolphin"
        assertEquals(def.launch, def.active)
    }
}
