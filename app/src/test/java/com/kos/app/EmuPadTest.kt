package com.kos.app

import android.view.KeyEvent.KEYCODE_BUTTON_A
import android.view.KeyEvent.KEYCODE_BUTTON_B
import android.view.KeyEvent.KEYCODE_BUTTON_L2
import android.view.KeyEvent.KEYCODE_BUTTON_R2
import android.view.KeyEvent.KEYCODE_BUTTON_SELECT
import android.view.KeyEvent.KEYCODE_BUTTON_START
import android.view.KeyEvent.KEYCODE_BUTTON_X
import android.view.KeyEvent.KEYCODE_DPAD_UP
import com.kos.app.PadOut.Fast
import com.kos.app.PadOut.Menu
import com.kos.app.PadOut.Send
import com.kos.app.PadOut.Tap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val A = KEYCODE_BUTTON_A
private const val B = KEYCODE_BUTTON_B
private const val X = KEYCODE_BUTTON_X
private const val R2 = KEYCODE_BUTTON_R2
private const val SELECT = KEYCODE_BUTTON_SELECT
private const val START = KEYCODE_BUTTON_START

class EmuPadTest {
    @Test
    fun `a trigger axis presses and releases with some slack`() {
        val triggers = Triggers()
        assertNull(triggers.axis(R2, 0.5f))
        assertEquals(true, triggers.axis(R2, 0.55f))
        assertNull(triggers.axis(R2, 0.5f))
        assertNull(triggers.axis(R2, 1f))
        assertEquals(false, triggers.axis(R2, 0.45f))
        assertNull(triggers.axis(R2, 0.5f))
        // Cada uno por su lado.
        assertEquals(true, triggers.axis(KEYCODE_BUTTON_L2, 1f))
    }

    @Test
    fun `a trigger that also sends keys counts once`() {
        val triggers = Triggers()
        val gate = PadGate()
        assertEquals(true, triggers.axis(R2, 0.6f))
        assertEquals(listOf(Send(R2, true)), gate.down(R2))
        triggers.key(R2)
        assertEquals(emptyList<PadOut>(), gate.down(R2))
        assertNull(triggers.axis(R2, 1f))
        assertNull(triggers.axis(R2, 0f))
        assertEquals(listOf(Send(R2, false)), gate.up(R2))
    }

    @Test
    fun `select and start open the menu in any order`() {
        assertEquals(listOf(Menu), PadGate().run { down(SELECT); down(START) })
        assertEquals(listOf(Menu), PadGate().run { down(START); down(SELECT) })
    }

    @Test
    fun `select and R2 speed up without reaching the core`() {
        val gate = PadGate()
        assertEquals(emptyList<PadOut>(), gate.down(SELECT))
        assertEquals(listOf(Fast(true)), gate.down(R2))
        assertEquals(listOf(Send(A, true)), gate.down(A))
        assertEquals(listOf(Fast(false)), gate.up(R2))
        // Con SELECT aún pulsado, otra vez; y soltarlo después no lo manda.
        assertEquals(listOf(Fast(true)), gate.down(R2))
        assertEquals(listOf(Fast(false)), gate.up(SELECT))
        assertEquals(emptyList<PadOut>(), gate.up(R2))
    }

    @Test
    fun `if one of the two was already in the core it is released`() {
        val gate = PadGate()
        assertEquals(listOf(Send(R2, true)), gate.down(R2))
        assertEquals(listOf(Send(R2, false), Fast(true)), gate.down(SELECT))
        assertEquals(listOf(Fast(false)), gate.up(SELECT))
        assertEquals(emptyList<PadOut>(), gate.up(R2))
        val other = PadGate()
        other.down(SELECT)
        other.down(A)
        assertEquals(listOf(Send(SELECT, false), Fast(true)), other.down(R2))
    }

    @Test
    fun `select alone arrives on release, or with the next button`() {
        val gate = PadGate()
        gate.down(SELECT)
        assertEquals(listOf(Tap(SELECT)), gate.up(SELECT))
        gate.down(SELECT)
        assertEquals(listOf(Send(SELECT, true), Send(A, true)), gate.down(A))
        assertEquals(listOf(Send(SELECT, false)), gate.up(SELECT))
        gate.down(SELECT)
        assertEquals(listOf(Send(SELECT, true)), gate.moved())
        assertEquals(emptyList<PadOut>(), gate.moved())
        // Soltar algo que no consta como pulsado (se pulsó en el menú) no hace nada.
        assertEquals(emptyList<PadOut>(), PadGate().up(A))
    }

    @Test
    fun `speeding up doubles, or goes to the top`() {
        assertEquals(listOf(2, 3, 3), listOf(1, 2, 3).map(::fastSpeed))
    }

    @Test
    fun `the stick works as a d-pad only when asked and without beating it`() {
        assertEquals(0f, dpadAxis(0f, null))
        assertEquals(1f, dpadAxis(0f, 0.7f))
        assertEquals(0f, dpadAxis(0f, 0.3f))
        assertEquals(-1f, dpadAxis(-1f, 1f))
        assertEquals(listOf("pcsx_rearmed", "swanstation"), BUILTIN_CORES.filterNot(::stickAsDpad))
    }

    @Test
    fun `changing a button swaps it with the one that did it`() {
        val swapped = remap(emptyMap(), target = A, pressed = B)
        assertEquals(mapOf(A to B, B to A), swapped)
        assertEquals(B, sourceOf(swapped, A))
        assertEquals(A, sourceOf(swapped, B))
        assertEquals(X, sourceOf(swapped, X))
        // Un tercero: sigue habiendo un botón para cada cosa.
        val three = remap(swapped, target = A, pressed = X)
        assertEquals(X, sourceOf(three, A))
        assertEquals(PAD_BUTTONS.keys, PAD_BUTTONS.keys.map { sourceOf(three, it) }.toSet())
        // Deshacerlo a mano deja el mapa vacío, y lo que no es un botón no entra.
        assertEquals(emptyMap<Int, Int>(), remap(swapped, target = A, pressed = A))
        assertEquals(swapped, remap(swapped, target = A, pressed = KEYCODE_DPAD_UP))
    }

    @Test
    fun `saved buttons are read back, and nonsense is ignored`() {
        val map = remap(remap(emptyMap(), A, B), X, START)
        assertEquals(map, decodePad(encodePad(map)))
        assertTrue(decodePad(null).isEmpty() && decodePad("").isEmpty() && decodePad("hola").isEmpty())
        // Dos botones para lo mismo dejarían otro sin nadie.
        assertTrue(decodePad("$A:$B").isEmpty())
        assertTrue(decodePad("1:2,2:1").isEmpty())
    }
}
