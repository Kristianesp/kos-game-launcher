package com.kos.app

import org.junit.Assert.assertEquals
import org.junit.Test

class RemoteHintsTest {
    private fun told(hints: String) = remoteHints(hints, "ATRÁS", "MENÚ", "Mantener")

    @Test
    fun padButtonsBecomeRemoteKeysAndTheMissingOnesGo() {
        assertEquals(
            "OK  Jugar     ATRÁS  Atrás     OK  Mantener: vista     MENÚ  Ajustes",
            told("A  Jugar     B  Atrás     L2 / R2  Imagen     X  Ficha     Y  Vista     SELECT  Favorito     START  Ajustes"),
        )
    }

    @Test
    fun arrowsStay() {
        assertEquals("↑ ↓  Elegir     ← →  Cambiar     ATRÁS  Cerrar", told("↑ ↓  Elegir     ← →  Cambiar     B  Cerrar"))
    }

    @Test
    fun legendsAlreadyWrittenForTheRemoteAreLeftAlone() {
        val own = "OK  Abrir     OK  Mantener: editar     MENÚ  Ajustes"
        assertEquals(own, told(own))
        assertEquals("ATRÁS  Cerrar", told("ATRÁS  Cerrar"))
    }
}
