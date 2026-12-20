package com.kos.app

import org.junit.Assert.assertEquals
import org.junit.Test

class UpdateTest {
    @Test
    fun `the tag carries the build number and the name to show`() {
        val rc = release("v47-rc1", "")
        assertEquals(47, rc.build)
        assertEquals("RC1", rc.version)
        assertEquals(48, release("v48", "").build)
        assertEquals(34, release("beta-34", "").build)
    }

    @Test
    fun `each build takes its own apk from a release`() {
        val base = "https://github.com/Kristianesp/kos-game-launcher/releases/download/v52-rc6/"
        val both = listOf(base + "KOs_tv_android.apk", base + "KOs-RC6.apk", base + "notes.txt")
        assertEquals(base + "KOs-RC6.apk", pickApk(both, tv = false))
        assertEquals(base + "KOs_tv_android.apk", pickApk(both, tv = true))
        // Una release sin el APK de esa versión no la actualiza con el de la otra.
        assertEquals(null, pickApk(listOf(base + "KOs-RC6.apk"), tv = true))
        assertEquals(null, pickApk(listOf(base + "KOs_tv_android.apk"), tv = false))
        assertEquals(null, pickApk(listOf("https://example.com/KOs-RC6.apk"), tv = false))
    }
}
