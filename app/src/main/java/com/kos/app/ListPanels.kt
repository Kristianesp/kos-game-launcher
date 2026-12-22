package com.kos.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

// Los cuadros de la lista de juegos («Más» de la ficha y los filtros), la letra del salto, y el toque y la lectura en voz
// alta de las filas y tarjetas.

/** Si algún servicio de accesibilidad puede leer la pantalla. Lo mira [Rested] una vez por ventana; sin él, nada describe lo que se ve. */
internal object Reader {
    var on = false
}

/** Para un lector de pantalla: qué es, cómo se llama y si está elegido. Sin lector no añade nada. [open]: lo que hace al activarlo. */
internal fun Modifier.spoken(selected: Boolean, role: Role = Role.Button, name: () -> String, open: (() -> Unit)? = null): Modifier =
    if (!Reader.on) this else clearAndSetSemantics {
        contentDescription = name()
        this.role = role
        this.selected = selected
        if (open != null) onClick { open(); true }
    }

/**
 * Una fila o tarjeta que se puede tocar y leer: el toque la elige ([pick]) y otro sobre la elegida la abre ([open]). Arrastrar
 * sigue siendo de lo que haya dentro. Con un lector de pantalla se describe a sí misma ([spoken]).
 */
@Composable
internal fun Modifier.touchable(selected: Boolean, role: Role = Role.Button, name: () -> String, pick: () -> Unit, open: () -> Unit): Modifier {
    val tap by rememberUpdatedState { if (selected) open() else pick() }
    return pointerInput(Unit) { detectTapGestures { tap() } }.spoken(selected, role, name) { tap() }
}

/**
 * Lo mismo para lo que se ajusta con las flechas: el primer toque lo elige y, ya elegido, la mitad derecha (o la de arriba, con
 * [vertical]) sube su valor y la otra lo baja ([nudge]).
 */
@Composable
internal fun Modifier.adjustable(selected: Boolean, name: () -> String, pick: () -> Unit, vertical: Boolean = false, nudge: (Int) -> Unit): Modifier {
    val tap by rememberUpdatedState { up: Boolean -> if (selected) nudge(if (up) 1 else -1) else pick() }
    return pointerInput(vertical) { detectTapGestures { tap(if (vertical) it.y < size.height / 2 else it.x > size.width / 2) } }.spoken(selected, name = name) { tap(true) }
}

/** Lo que ofrece «Más» en la ficha de un juego: [cap] es el botón que lo hace desde la lista, mantenido si [held]. */
enum class More(val title: S, val cap: String? = null, val held: Boolean = false) {
    // Lo del juego, lo de la lista y, al final, ocultarlo.
    Favorite(S.MORE_FAVORITE, "SELECT"), Cart(S.TAB_CART, "Y", held = true), AppImage(S.SHELL_PICK, "Y", held = true), Covers(S.SCRAPE_HOLD, "X", held = true),
    Other(S.MORE_OTHER, "A", held = true),
    Filter(S.FILTER_GAMES), Random(S.RANDOM_GAME), Jump(S.JUMP_LETTER, "L1 / R1"), Find(S.SEARCH_GAME, "SELECT", held = true),
    Looks(S.MORE_LOOKS, "START"), System(S.MORE_SYSTEM),
    Hide(S.HIDE_GAME)
}

/**
 * Las filas de «Más» que valen para el juego elegido: su cartucho, si se puede retocar, y la otra pantalla, si la hay. Una app no
 * tiene carátulas que descargar, ni opciones de su sistema, ni se oculta (se quita de él), pero sí imagen propia.
 */
fun moreRows(ui: UiState): List<More> = More.entries.filter {
    when (it) {
        More.Cart -> ui.cartGame() != null
        More.Other -> Dual.available
        More.AppImage -> ui.details?.app != null
        More.Covers, More.Hide -> ui.details?.app == null
        More.System -> ui.details?.app == null && ui.ahead != null
        else -> true
    }
}

enum class FilterRow(val title: S) {
    Genre(S.INFO_GENRE), Decade(S.FILTER_DECADE), Unplayed(S.FILTER_UNPLAYED), Random(S.RANDOM_GAME), Clear(S.FILTER_CLEAR)
}

/** Una fila de [RowsPanel]. [arrows]: su valor cambia con las flechas. */
private class PanelRow(val title: String, val value: String = "", val arrows: Boolean = false, val cap: String? = null, val held: Boolean = false)

/** Filas que caben a la vez; con más, la lista se mueve y una flecha dice que sigue. */
private const val PANEL_ROWS = 8

/** Cuadro con un título y una lista de filas que se recorre con el mando o con el dedo. */
@Composable
private fun RowsPanel(ui: UiState, title: String, rows: List<PanelRow>, at: Int, hints: String, accent: Color, pick: (Int) -> Unit) = ModalFrame(accent, 520.dp) {
    BasicText(title.uppercase(), style = text(TextSize.Body, FontWeight.Bold, Muted).copy(letterSpacing = 4.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
    Spacer(Modifier.height(Space.S3))
    val first = (at - PANEL_ROWS / 2).coerceIn(0, (rows.size - PANEL_ROWS).coerceAtLeast(0))
    Box {
        Column {
            rows.drop(first).take(PANEL_ROWS).forEachIndexed { index, row ->
                val selected = first + index == at
                Row(
                    Modifier.fillMaxWidth()
                        .touchable(selected, name = { listOf(row.title, row.value).filter { it.isNotEmpty() }.joinToString(", ") }, pick = { pick(first + index) }) { ui.press(android.view.KeyEvent.KEYCODE_BUTTON_A) }
                        .selectedRow(selected, Panel, accent, RoundedCornerShape(Radius.Row)).height(40.dp).padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(row.title, style = text(TextSize.Row, FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.width(Space.S4))
                    BasicText(
                        if (row.arrows && selected) "‹  ${row.value}  ›" else row.value,
                        modifier = Modifier.weight(1f).valuePulse(selected, row.value, TransformOrigin(1f, 0.5f)),
                        style = text(TextSize.Row, color = if (selected) Paper else Muted, align = TextAlign.End), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    // El mando de la tele no tiene esos botones: con él, solo la fila.
                    if (row.cap != null && !Press.remote) RowKey(row.cap, row.held)
                }
            }
        }
        if (first + PANEL_ROWS < rows.size) MoreBelow()
    }
    Spacer(Modifier.height(Space.S4))
    Hints(hints, Modifier.fillMaxWidth(), accent = accent)
}

/** El botón que hace desde la lista lo mismo que una fila, al final de ella; mantenido si [held]. */
@Composable
internal fun RowKey(cap: String, held: Boolean) {
    Spacer(Modifier.width(Space.S3))
    if (held) BasicText(S.HOLD.s, modifier = Modifier.padding(end = 6.dp), style = text(TextSize.Small, color = Muted), maxLines = 1)
    Box(
        Modifier.defaultMinSize(minWidth = 21.dp, minHeight = 20.dp)
            .keycap(Paper.copy(alpha = 0.14f), Paper.copy(alpha = 0.24f), Radius.Key).padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) { BasicText(Pad.caps(cap), style = text(TextSize.Tiny, FontWeight.Bold), maxLines = 1) }
}

/** Flecha hacia abajo sobre un degradado del panel: la lista sigue. */
@Composable
internal fun BoxScope.MoreBelow() {
    val panel = Panel
    Canvas(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(26.dp)) {
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, panel.copy(alpha = 0.85f))))
        val w = 7.dp.toPx()
        val y = size.height - 10.dp.toPx()
        for (side in listOf(-1f, 1f)) drawLine(Paper, Offset(center.x + side * w, y), Offset(center.x, y + w * 0.7f), 2.5.dp.toPx(), StrokeCap.Round)
    }
}

/** «Más» de la ficha: las funciones de la lista que la leyenda no anuncia, cada una con su botón. */
@Composable
internal fun MorePanel(ui: UiState, game: Game, accent: Color) {
    val system = ui.current ?: return
    val rows = moreRows(ui)
    RowsPanel(
        ui, game.title,
        rows.map { row ->
            val title = when {
                row == More.Jump && ui.sort != Sort.Name -> S.JUMP_TEN.s
                // En una colección, el sistema de verdad del juego.
                row == More.System -> row.title.s(ui.tunable.firstOrNull { it.def.id == ui.ahead }?.def?.name.orEmpty())
                else -> row.title.s
            }
            val value = when (row) {
                More.Favorite -> if (ui.isFavorite(system, game)) "★" else "☆"
                More.Filter -> ui.filterOf(system)?.label(S.FILTER_UNPLAYED.s).orEmpty()
                More.Looks, More.System -> "›"
                More.Hide -> if (ui.hideArmed) S.HIDE_GAME_SURE.s else S.SHELF_DELETE_SAFE.s
                else -> ""
            }
            PanelRow(title, value, cap = row.cap, held = row.held)
        },
        rows.indexOf(ui.more).coerceAtLeast(0), S.HINTS_MORE.s, accent,
    ) { ui.more = rows[it]; ui.hideArmed = false }
}

/** Filtros de la lista: género, década y sin jugar, con cuántos juegos quedan; y uno al azar de ellos. */
@Composable
internal fun FilterPanel(ui: UiState, system: GameSystem, accent: Color) {
    val filter = ui.listFilters[system.def.id] ?: GameFilter()
    val known = ui.facets[system.def.id]
    // Mientras se leen las fichas, sin valor; leídas y sin ese dato, se dice.
    fun value(now: String?, any: Boolean) = now ?: if (known == null) "…" else if (any) S.FILTER_ANY.s else S.FILTER_NO_DATA.s
    val games = ui.games(system).size
    RowsPanel(
        ui, "${S.FILTER_GAMES.s}  ·  " + if (games == 1) S.GAMES_ONE.s else S.GAMES_COUNT.s(games),
        FilterRow.entries.map { row ->
            when (row) {
                FilterRow.Genre -> PanelRow(row.title.s, value(filter.genre, known?.genres.orEmpty().isNotEmpty()), arrows = true)
                FilterRow.Decade -> PanelRow(row.title.s, value(filter.decade?.let { decadeText(it) }, known?.decades.orEmpty().isNotEmpty()), arrows = true)
                FilterRow.Unplayed -> PanelRow(row.title.s, (if (filter.unplayed) S.YES else S.NO).s, arrows = true)
                else -> PanelRow(row.title.s)
            }
        },
        (ui.filterRow ?: FilterRow.Genre).ordinal, S.HINTS_FILTER.s, accent,
    ) { ui.filterRow = FilterRow.entries[it] }
}

/** Lo que se ve la letra del salto en total, y cuánto de ello se está yendo. */
private const val JUMP_MS = 600L
private const val JUMP_FADE_MS = 250

/** La letra (o la posición) del salto, grande y translúcida en el centro. Sin transiciones, aparece y se quita sin más. */
@Composable
internal fun BoxScope.JumpMark(ui: UiState) {
    val jump = ui.jump ?: return
    val fade = remember { Animatable(1f) }
    LaunchedEffect(jump) {
        fade.snapTo(1f)
        if (Fx.motion == Amount.Off) delay(JUMP_MS) else {
            delay(JUMP_MS - JUMP_FADE_MS)
            fade.animateTo(0f, tween(JUMP_FADE_MS))
        }
        ui.jump = null
    }
    // Al salir de la lista a medias, que no aparezca en la siguiente.
    DisposableEffect(Unit) { onDispose { ui.jump = null } }
    Box(
        Modifier.align(Alignment.Center).graphicsLayer { alpha = 0.72f * fade.value }
            .background(Ink.copy(alpha = 0.55f), RoundedCornerShape(Radius.Panel)).padding(horizontal = 28.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) { BasicText(jump.text, style = text(if (jump.text.length == 1) 150 else 56, FontWeight.Bold, align = TextAlign.Center), maxLines = 1) }
}

/** Distintivo del filtro puesto en la lista: qué filtra. */
@Composable
internal fun FilterBadge(label: String, accent: Color, modifier: Modifier = Modifier) = Row(modifier, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
    Canvas(Modifier.size(12.dp)) {
        // Un embudo.
        val w = size.width
        for ((y, half) in listOf(0.2f to 0.5f, 0.5f to 0.32f, 0.8f to 0.12f)) drawLine(Paper, Offset(w * (0.5f - half), w * y), Offset(w * (0.5f + half), w * y), w * 0.13f, StrokeCap.Round)
    }
    BasicText(
        label, modifier = Modifier.padding(start = 6.dp).background(accent.copy(alpha = 0.35f), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 2.dp),
        style = text(TextSize.Small, FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis,
    )
}
