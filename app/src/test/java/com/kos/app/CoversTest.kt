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

    @Test fun sinVistaRepetida() =
        assertEquals(listOf(ViewMode.Row, ViewMode.Column, ViewMode.Cube), viewChoices(Covers.Media))
}
