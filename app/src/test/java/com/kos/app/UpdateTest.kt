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
}
