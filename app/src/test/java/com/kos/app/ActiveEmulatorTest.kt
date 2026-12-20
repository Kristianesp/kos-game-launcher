package com.kos.app

import org.junit.Assert.assertEquals
import org.junit.Test

class ActiveEmulatorTest {
    private val retroArch = Launch.RetroArch("snes9x")
    private val other = Launch.RetroArch("bsnes")
    private val builtin = Launch.Builtin("snes9x")
    private val options = listOf(retroArch, other, builtin)

    @Test
    fun `with RetroArch installed nothing changes`() {
        assertEquals(retroArch, activeLaunch(options, retroArch, null, emptySet()))
        assertEquals(retroArch, activeLaunch(options, retroArch, null, setOf(builtin.key)))
    }

    @Test
    fun `without the default the installed built-in core is used`() {
        assertEquals(builtin, activeLaunch(options, retroArch, null, setOf(retroArch.key)))
    }

    @Test
    fun `without any of them the default stays`() {
        assertEquals(retroArch, activeLaunch(options, retroArch, null, setOf(retroArch.key, builtin.key)))
        assertEquals(retroArch, activeLaunch(listOf(retroArch, other), retroArch, null, setOf(retroArch.key)))
    }

    @Test
    fun `a choice made by hand is always kept`() {
        val missing = setOf(retroArch.key, other.key)
        assertEquals(other, activeLaunch(options, retroArch, other.key, missing))
        assertEquals(retroArch, activeLaunch(options, retroArch, retroArch.key, missing))
        // Las elecciones de antes, por nombre.
        assertEquals(other, activeLaunch(options, retroArch, other.label, missing))
        // Una elección que ya no existe vuelve al de por defecto, como antes.
        assertEquals(retroArch, activeLaunch(options, retroArch, "user:gone", missing))
    }
}
