package com.kos.app

import org.junit.Assert.assertEquals
import org.junit.Test

class CoversTest {
    @Test fun guardadosDeAntesSiguenValiendo() =
        assertEquals(listOf(Covers.Flat, Covers.Flow, Covers.Media), Covers.entries.take(3))

    @Test fun soloSeOfreceLoQueHayYLoElegido() {
        assertEquals(listOf(Covers.Flat, Covers.Flow, Covers.Media), Covers.choices(Covers.Flat, emptySet()))
        assertEquals(listOf(Covers.Flat, Covers.Box, Covers.Flow, Covers.Media, Covers.Mix), Covers.choices(Covers.Mix, setOf(Covers.Box)))
    }

    @Test fun laVistaCartuchoPasaASerImagen() {
        // Quien la tenía puesta sigue viendo sus cartuchos; las demás vistas y su imagen no cambian.
        assertEquals(ViewMode.Row.ordinal to Covers.Media.ordinal, migrateView(3, Covers.Flat.ordinal))
        for (view in ViewMode.entries) assertEquals(view.ordinal to Covers.Flow.ordinal, migrateView(view.ordinal, Covers.Flow.ordinal))
        assertEquals(listOf(ViewMode.Row, ViewMode.Column, ViewMode.Cube), ViewMode.entries)
    }
}
