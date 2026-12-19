package com.kos.app

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class PadTest {
    @After
    fun reset() {
        Pad.nintendo = false
    }

    @Test
    fun xboxLeavesTextAlone() {
        assertEquals("A  Aceptar", Pad.caps("A  Aceptar"))
    }

    @Test
    fun nintendoCrossesLooseLettersOnly() {
        Pad.nintendo = true
        assertEquals("B", Pad.caps("A"))
        assertEquals("Pulsa B otra vez", Pad.caps("Pulsa A otra vez"))
        assertEquals("pantalla completa (Y)", Pad.caps("pantalla completa (X)"))
        assertEquals("X + START", Pad.caps("Y + START"))
        assertEquals("L1 / R1", Pad.caps("L1 / R1"))
        assertEquals("Aceptar K'Os BIOS", Pad.caps("Aceptar K'Os BIOS"))
    }
}
