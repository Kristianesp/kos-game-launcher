package com.kos.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Una página del menú del motor integrado: todas sus filas, la elegida, cuántas se ven a la vez ([rows]) y desde cuál ([first]). */
internal class EmuPage(
    val title: String, val lines: List<MenuLine>, val selected: Int, val hints: String,
    val rows: Int, val width: Dp = MENU_WIDTH, val note: String? = null, val image: ImageBitmap? = null,
    val first: Int = listWindow(selected, lines.size, rows),
)

/** Lo que hace el dedo en el menú: elegir una fila, cambiar su valor con ‹ ›, pasar filas arrastrando y tocar fuera. */
internal class EmuTouch(val pick: (Int) -> Unit, val step: (Int, Int) -> Unit, val scroll: (Int) -> Unit, val outside: () -> Unit)

/** El menú del motor integrado: el mismo aspecto que [MenuPanel], pero también se maneja con el dedo. */
@Composable
internal fun EmuMenu(page: EmuPage, accent: Color, touch: EmuTouch) {
    val act by rememberUpdatedState(touch)
    val lines = page.lines.drop(page.first).take(page.rows)
    Box(
        Modifier.fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { act.outside() } }
            .pointerInput(Unit) {
                var moved = 0f
                detectVerticalDragGestures(onDragStart = { moved = 0f }) { change, amount ->
                    change.consume()
                    moved += amount
                    val step = DRAG_ROW.toPx()
                    // Como en cualquier lista: al subir el dedo, asoman las de abajo.
                    while (moved <= -step) { moved += step; act.scroll(1) }
                    while (moved >= step) { moved -= step; act.scroll(-1) }
                }
            },
    ) {
        // La miniatura ocupa lo que unas tres filas.
        MenuScreen(lines.size + if (page.image != null) 3 else 0, page.width) {
            val panel = if (skin.light || skin.vivid) Panel else Color(0xFF1B1D24)
            val shape = RoundedCornerShape(22.dp)
            Column(
                Modifier.width(page.width).clip(shape)
                    .background(panel)
                    .background(Brush.verticalGradient(listOf(lerp(panel, accent, wash(0.16f, accent)), panel)))
                    .border(1.dp, (if (skin.light) Color.Black else Color.White).copy(alpha = 0.10f), shape)
                    // Tocar el panel entre filas no es tocar fuera.
                    .tap {}
                    .padding(horizontal = 26.dp, vertical = 24.dp),
            ) {
                BasicText(page.title.uppercase(), style = text(13, FontWeight.Bold, Muted).copy(letterSpacing = 3.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(16.dp))
                page.image?.let {
                    Image(it, null, Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(12.dp)).background(Color.Black), contentScale = ContentScale.Fit)
                    Spacer(Modifier.height(12.dp))
                }
                lines.forEachIndexed { i, line ->
                    val index = page.first + i
                    EmuLine(line, index == page.selected, panel, accent, page.width, { act.pick(index) }, { act.step(index, it) })
                }
                val place = if (page.lines.size > page.rows) "${page.selected + 1}/${page.lines.size}" else null
                val note = listOfNotNull(place, page.note).joinToString(" · ")
                if (note.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    BasicText(note, style = text(12, color = Muted), modifier = Modifier.padding(horizontal = 14.dp))
                }
                Spacer(Modifier.height(18.dp))
                Hints(page.hints, accent = accent)
            }
        }
    }
}

@Composable
private fun EmuLine(line: MenuLine, active: Boolean, panel: Color, accent: Color, width: Dp, pick: () -> Unit, step: (Int) -> Unit) {
    val value = line.value
    Row(
        Modifier.fillMaxWidth().selectedRow(active, panel, accent, RoundedCornerShape(12.dp)).tap(pick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(line.name, style = text(17, FontWeight.Bold), modifier = Modifier.weight(1f).padding(vertical = 13.dp))
        if (value == null) return@Row
        val arrows = active && line.arrows
        if (arrows) Arrow("‹") { step(-1) }
        BasicText(
            value, style = text(16, color = if (active) Paper else Muted),
            modifier = Modifier.padding(start = if (arrows) 0.dp else 12.dp).widthIn(max = width * 0.5f).valuePulse(active, value, TransformOrigin(1f, 0.5f)),
        )
        if (arrows) Arrow("›") { step(1) }
    }
}

/** Flecha de cambiar el valor, con sitio para el dedo. */
@Composable
private fun Arrow(mark: String, tap: () -> Unit) =
    BasicText(mark, style = text(16), modifier = Modifier.tap(tap).padding(horizontal = 12.dp, vertical = 13.dp))

@Composable
private fun Modifier.tap(action: () -> Unit): Modifier {
    val act by rememberUpdatedState(action)
    return pointerInput(Unit) { detectTapGestures { act() } }
}

/** Lo que hay que arrastrar para pasar una fila. */
private val DRAG_ROW = 28.dp
