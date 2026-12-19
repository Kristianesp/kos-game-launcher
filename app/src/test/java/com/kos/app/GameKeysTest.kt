package com.kos.app

import org.junit.Assert.assertEquals
import org.junit.Test

class GameKeysTest {
    private val ours = "com.kos.app/com.kos.app.GameKeys"

    @Test fun `activar el menú conserva los demás servicios de accesibilidad`() {
        assertEquals("com.rp/com.rp.A:com.b/com.b.B:$ours", withService("com.rp/com.rp.A:com.b/com.b.B", ours))
    }

    @Test fun `sin ninguno queda solo el nuestro y no se repite`() {
        assertEquals(ours, withService(null, ours))
        assertEquals(ours, withService("", ours))
        assertEquals("$ours:com.b/com.b.B", withService("$ours:com.b/com.b.B", ours))
    }
}
