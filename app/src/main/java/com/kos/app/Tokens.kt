package com.kos.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import kotlin.math.roundToInt

// Las medidas de la interfaz: tamaños de texto, radios, espacios y márgenes. En una consola son las de siempre; la tele, que
// se mira de lejos y a veces recorta los bordes, tiene además un tamaño mínimo y un margen de seguridad. Los dibujos
// (tarjetas, cartuchos, baldosas) y el menú del juego integrado llevan las suyas.

/** Tamaños de texto, en sp de diseño. */
internal object TextSize {
    const val Tiny = 10
    const val Small = 12
    const val Body = 13
    const val Row = 15
    const val Head = 17
    const val Title = 24
}

/** Radios de las esquinas: teclas, filas, grupos y cuadros. */
internal object Radius {
    val Key = 8.dp
    val Row = 12.dp
    val Group = 16.dp
    val Panel = 22.dp
}

/** Espacios entre elementos, de cuatro en cuatro. */
internal object Space {
    val S1 = 4.dp
    val S2 = 8.dp
    val S3 = 12.dp
    val S4 = 16.dp
    val S5 = 20.dp
    val S6 = 24.dp
}

/** Márgenes de siempre de la pantalla: a los lados, bajo la franja de la hora y bajo la leyenda. */
internal object Margin {
    val Side = 24.dp
    val Bar = 12.dp
    val Header = 44.dp
    val Hints = 15.dp
}

/** Lo que solo vale en una tele. Lo enciende MainActivity al arrancar, con [isTelevision]. */
internal object Tv {
    var on by mutableStateOf(false)

    /** Texto mínimo que se lee desde el sofá, en sp. */
    const val MIN_TEXT = 14f

    /** Parte de cada lado que una tele puede recortar. */
    const val SAFE = 0.05f
}

/** Tamaño real de un texto de [size] con el factor [scale] de su tipografía: en la tele nunca baja de [Tv.MIN_TEXT], tampoco con las muy anchas. */
internal fun textSize(size: Int, scale: Float, tv: Boolean): Float = (size * scale).let { if (tv) it.coerceAtLeast(Tv.MIN_TEXT) else it }

/** Lo que falta en un borde de [length] que ya deja [had] para llegar al margen seguro. */
internal fun safeGap(length: Int, had: Int): Int = ((length * Tv.SAFE).roundToInt() - had).coerceAtLeast(0)

/**
 * En la tele, deja el margen seguro en los cuatro lados de lo que ocupa la pantalla entera, contando lo que su contenido ya
 * deja ([side], [top], [bottom]). Fuera de la tele no hace nada. [Dp.Infinity] no añade nada en ese lado.
 */
internal fun Modifier.safe(side: Dp, top: Dp = Dp.Infinity, bottom: Dp = top): Modifier = if (!Tv.on) this else layout { measurable, constraints ->
    fun gap(length: Int, had: Dp) = if (had == Dp.Infinity) 0 else safeGap(length, had.roundToPx())
    val x = gap(constraints.maxWidth, side)
    val y = gap(constraints.maxHeight, top)
    val under = gap(constraints.maxHeight, bottom)
    val placed = measurable.measure(constraints.offset(-2 * x, -(y + under)))
    layout(placed.width + 2 * x, placed.height + y + under) { placed.place(x, y) }
}
