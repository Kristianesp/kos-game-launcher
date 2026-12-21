package com.kos.app

import android.view.KeyEvent

/*
 * El mando en el motor integrado, entre lo que llega de Android y lo que recibe el núcleo: gatillos que solo mandan
 * ejes, combinaciones con SELECT, palanca como cruceta y botones cambiados. Sin vistas, para probarlo.
 */

/** Recorrido del gatillo desde el que cuenta como pulsado, y por debajo del que se suelta. */
internal const val TRIGGER_ON = 0.55f
internal const val TRIGGER_OFF = 0.45f

/** Los gatillos de un mando. Si además manda la tecla, mandan ellas y el eje se ignora: si no, contaría dos veces. */
internal class Triggers {
    private val down = HashSet<Int>()
    private val keyed = HashSet<Int>()

    /** Ha llegado la tecla [code]. */
    fun key(code: Int) {
        keyed += code
        down -= code
    }

    /** El eje del gatillo [code] está en [value]: si con eso se pulsa (true) o se suelta (false); null si sigue igual. */
    fun axis(code: Int, value: Float): Boolean? {
        if (code in keyed) return null
        val was = code in down
        val now = if (was) value > TRIGGER_OFF else value >= TRIGGER_ON
        if (now == was) return null
        if (now) down += code else down -= code
        return now
    }
}

/** Lo que hay que hacer tras pulsar o soltar un botón. */
internal sealed interface PadOut {
    data class Send(val code: Int, val down: Boolean) : PadOut

    /** Pulsar y soltar enseguida. */
    data class Tap(val code: Int) : PadOut
    data class Fast(val on: Boolean) : PadOut
    data object Menu : PadOut
}

/**
 * Combinaciones de un jugador, con los botones de verdad (antes de cambiarlos): SELECT + START abre el menú y
 * SELECT + R2 acelera mientras se mantienen, sin que esos dos lleguen al núcleo. Para eso SELECT espera: llega con el
 * siguiente botón, o al soltarlo si no hubo otro.
 */
internal class PadGate {
    private val held = HashSet<Int>()
    private val sent = HashSet<Int>()
    private var waiting = false
    private var fast = false

    fun down(code: Int): List<PadOut> {
        if (!held.add(code)) return emptyList()
        if (SELECT in held && START in held) return listOf(PadOut.Menu)
        if (code == SELECT && R2 in held || code == R2 && SELECT in held) {
            waiting = false
            fast = true
            val other = if (code == R2) SELECT else R2
            return listOfNotNull(PadOut.Send(other, false).takeIf { sent.remove(other) }, PadOut.Fast(true))
        }
        if (code == SELECT) {
            waiting = true
            return emptyList()
        }
        sent += code
        return moved() + PadOut.Send(code, true)
    }

    fun up(code: Int): List<PadOut> {
        if (!held.remove(code)) return emptyList()
        if (fast && (code == SELECT || code == R2)) {
            fast = false
            return listOf(PadOut.Fast(false))
        }
        if (code == SELECT && waiting) {
            waiting = false
            return listOf(PadOut.Tap(SELECT))
        }
        return if (sent.remove(code)) listOf(PadOut.Send(code, false)) else emptyList()
    }

    /** Se ha movido la cruceta o la palanca: si SELECT esperaba, es parte de la jugada y le llega ya al núcleo. */
    fun moved(): List<PadOut> {
        if (!waiting) return emptyList()
        waiting = false
        sent += SELECT
        return listOf(PadOut.Send(SELECT, true))
    }

    private companion object {
        const val SELECT = KeyEvent.KEYCODE_BUTTON_SELECT
        const val START = KeyEvent.KEYCODE_BUTTON_START
        const val R2 = KeyEvent.KEYCODE_BUTTON_R2
    }
}

/** Velocidades del avance rápido. */
internal const val MAX_SPEED = 3

/** A qué velocidad se va con SELECT + R2: el doble, o la máxima si el juego ya iba acelerado. */
internal fun fastSpeed(speed: Int): Int = if (speed <= 1) 2 else MAX_SPEED

/** Núcleos que usan la palanca de verdad; en los demás hace de cruceta. */
private val ANALOG_CORES = setOf("pcsx_rearmed", "swanstation")

internal fun stickAsDpad(core: String): Boolean = core !in ANALOG_CORES

/** Un eje de la cruceta (-1, 0 o 1): el suyo ([hat]) y, si no está pulsada, el de la palanca ([stick], null si no hace de cruceta). */
internal fun dpadAxis(hat: Float, stick: Float?): Float {
    fun side(v: Float) = if (v <= -0.5f) -1f else if (v >= 0.5f) 1f else 0f
    return side(hat).takeIf { it != 0f } ?: side(stick ?: 0f)
}

/** Botones que se pueden cambiar, en el orden del menú, y cómo se llaman. */
internal val PAD_BUTTONS: Map<Int, String> = linkedMapOf(
    KeyEvent.KEYCODE_BUTTON_A to "A", KeyEvent.KEYCODE_BUTTON_B to "B", KeyEvent.KEYCODE_BUTTON_X to "X", KeyEvent.KEYCODE_BUTTON_Y to "Y",
    KeyEvent.KEYCODE_BUTTON_L1 to "L1", KeyEvent.KEYCODE_BUTTON_R1 to "R1", KeyEvent.KEYCODE_BUTTON_L2 to "L2", KeyEvent.KEYCODE_BUTTON_R2 to "R2",
    KeyEvent.KEYCODE_BUTTON_THUMBL to "L3", KeyEvent.KEYCODE_BUTTON_THUMBR to "R3",
    KeyEvent.KEYCODE_BUTTON_SELECT to "SELECT", KeyEvent.KEYCODE_BUTTON_START to "START",
)

/** El botón del mando que en [map] (del mando al núcleo; los que faltan, iguales) hace de [target]. */
internal fun sourceOf(map: Map<Int, Int>, target: Int): Int = PAD_BUTTONS.keys.firstOrNull { (map[it] ?: it) == target } ?: target

/** [map] con el botón [pressed] haciendo de [target]. El que lo hacía se queda con lo que hacía [pressed]: ninguno se pierde. */
internal fun remap(map: Map<Int, Int>, target: Int, pressed: Int): Map<Int, Int> {
    if (target !in PAD_BUTTONS || pressed !in PAD_BUTTONS) return map
    val before = sourceOf(map, target)
    return (map + (before to (map[pressed] ?: pressed)) + (pressed to target)).filter { (from, to) -> from != to }
}

internal fun encodePad(map: Map<Int, Int>): String = map.entries.sortedBy { it.key }.joinToString(",") { "${it.key}:${it.value}" }

/** Lo guardado con [encodePad]. Si no cuadra (botones que no existen o dos que hacen lo mismo), como si no hubiera nada. */
internal fun decodePad(text: String?): Map<Int, Int> {
    if (text.isNullOrEmpty()) return emptyMap()
    val map = text.split(',').associate { pair -> (pair.substringBefore(':').toIntOrNull() ?: -1) to (pair.substringAfter(':', "").toIntOrNull() ?: -1) }
    return map.takeIf { it.keys == it.values.toSet() && PAD_BUTTONS.keys.containsAll(it.keys) } ?: emptyMap()
}
