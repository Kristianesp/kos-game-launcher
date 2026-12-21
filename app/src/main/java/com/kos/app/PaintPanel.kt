package com.kos.app

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Shader
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Degradado entre cuatro esquinas: un mapa de 2 × 2 píxeles que la GPU estira mezclando, con el centro de cada
 * píxel en su esquina. Cuesta lo que pintar una imagen; solo se rehace si cambia un color o el tamaño.
 */
internal class CornerBrush {
    private var key: List<Any> = emptyList()
    private var brush: Brush? = null

    fun of(corners: List<Color>, size: Size): Brush {
        val now = corners + size
        brush?.let { if (now == key) return it }
        key = now
        val map = Bitmap.createBitmap(IntArray(4) { corners[it].toArgb() }, 2, 2, Bitmap.Config.ARGB_8888)
        val shader = BitmapShader(map, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        shader.setLocalMatrix(Matrix().apply { setScale(size.width, size.height); postTranslate(-size.width / 2, -size.height / 2) })
        return object : ShaderBrush() { override fun createShader(size: Size) = shader }.also { brush = it }
    }
}

/** Filas del editor: modo, esquina, color, intensidad y brillo. La de la esquina sobra con un solo color. */
internal fun paintRows(paint: Paint): List<Int> = if (paint.mode == PaintMode.Solid) listOf(0, 2, 3, 4) else listOf(0, 1, 2, 3, 4)

private val CORNERS = listOf(S.CORNER_TOP_LEFT, S.CORNER_TOP_RIGHT, S.CORNER_BOTTOM_LEFT, S.CORNER_BOTTOM_RIGHT)
private val SPOTS = listOf(Alignment.TopStart, Alignment.TopEnd, Alignment.BottomStart, Alignment.BottomEnd)

/** Editor del fondo personalizado, sobre el propio fondo: lo que se cambia se ve al momento en toda la pantalla. */
@Composable
internal fun PaintPanel(ui: UiState, accent: Color) {
    val paint = customPaint
    val two = paint.mode == PaintMode.Two
    val tone = paint.tones[ui.paintPoint]
    val shape = RoundedCornerShape(22.dp)
    @Composable
    fun touch(row: Int, name: () -> String) = Modifier.adjustable(ui.paintRow == row, name, pick = { ui.paintRow = row }) {
        ui.press(if (it > 0) android.view.KeyEvent.KEYCODE_DPAD_RIGHT else android.view.KeyEvent.KEYCODE_DPAD_LEFT)
    }
    fun side(point: Int) = if (two) (if (point == 0) S.SIDE_TOP else S.SIDE_BOTTOM).s else CORNERS[point].s
    Box(Modifier.fillMaxSize().then(backdrop(ui.face))) {
        // Marca sobre la pantalla qué color se está cambiando.
        if (paint.mode != PaintMode.Solid) for (point in paint.mode.points) {
            val on = point == ui.paintPoint
            val spot = if (!two) SPOTS[point] else if (point == 0) Alignment.TopCenter else Alignment.BottomCenter
            Box(
                Modifier.align(spot).safe(18.dp, if (two) 12.dp else 18.dp).padding(horizontal = 18.dp, vertical = if (two) 12.dp else 18.dp).size(if (on) 30.dp else 18.dp).clip(CircleShape)
                    .background(Color(paint.tones[point].argb)).border(if (on) 3.dp else 2.dp, Paper.copy(alpha = if (on) 1f else 0.5f), CircleShape),
            )
        }
        Column(Modifier.align(Alignment.Center).width(452.dp).clip(shape).background(lerp(Panel, accent, wash(0.10f, accent) * 0.5f).copy(alpha = 0.94f)).border(1.dp, Paper.copy(alpha = 0.14f), shape).padding(16.dp)) {
            BasicText(S.BACK_CUSTOM.s.uppercase(), modifier = Modifier.padding(start = 12.dp, bottom = 8.dp), style = text(12, FontWeight.Bold, Muted).copy(letterSpacing = 3.sp), maxLines = 1)
            Line(ui.paintRow == 0, accent, touch(0) { paint.mode.label }) {
                for (mode in PaintMode.entries) Chip(mode.label, mode == paint.mode, Modifier.weight(1f))
            }
            if (paint.mode != PaintMode.Solid) Line(ui.paintRow == 1, accent, touch(1) { side(ui.paintPoint) }) {
                for (point in paint.mode.points) Chip(side(point), point == ui.paintPoint, Modifier.weight(1f), Color(paint.tones[point].argb))
            }
            // Cada barra enseña lo que saldría al moverla, con los otros dos valores de ahora.
            Bar(S.PAINT_HUE, ui.paintRow == 2, accent, touch(2) { "${S.PAINT_HUE.s}, ${tone.hue}" }, tone.hue / 359f, (0..6).map { Tone((it * 60).mod(360), tone.strength.coerceAtLeast(50), tone.light.coerceAtLeast(50)) })
            Bar(S.PAINT_STRENGTH, ui.paintRow == 3, accent, touch(3) { "${S.PAINT_STRENGTH.s}, ${tone.strength}" }, tone.strength / 100f, (0..4).map { tone.copy(strength = it * 25) })
            Bar(S.PAINT_LIGHT, ui.paintRow == 4, accent, touch(4) { "${S.PAINT_LIGHT.s}, ${tone.light}" }, tone.light / 100f, listOf(tone.copy(light = 0), tone.copy(light = 100)))
            // En OLED el fondo no se pinta: sin decirlo, parecería que el editor no hace nada.
            if (skin.pure) BasicText(S.PAINT_OLED.s, modifier = Modifier.padding(start = 12.dp, top = 8.dp), style = text(12, color = Muted))
            Spacer(Modifier.height(12.dp))
            Hints(S.HINTS_PAINT.s.split("     ").filterNot { paint.mode == PaintMode.Solid && it.startsWith("L1") }.joinToString("     "), Modifier.fillMaxWidth(), accent = accent)
        }
    }
}

@Composable
private fun Line(selected: Boolean, accent: Color, touch: Modifier, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) = Row(
    touch.fillMaxWidth().selectedRow(selected, Panel, accent, RoundedCornerShape(12.dp), indicator = false).height(48.dp).padding(horizontal = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically, content = content,
)

@Composable
private fun Chip(label: String, on: Boolean, modifier: Modifier, dot: Color? = null) {
    val shape = RoundedCornerShape(9.dp)
    Row(
        modifier.height(34.dp).clip(shape).background(if (on) Paper.copy(alpha = 0.20f) else Color.Transparent).padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot != null) {
            Box(Modifier.size(14.dp).clip(CircleShape).background(dot).border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape))
            Spacer(Modifier.width(6.dp))
        }
        BasicText(label, style = text(13, FontWeight.Bold, if (on) Paper else Muted, TextAlign.Center), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Bar(name: S, selected: Boolean, accent: Color, touch: Modifier, at: Float, stops: List<Tone>) = Line(selected, accent, touch) {
    val round = RoundedCornerShape(9.dp)
    BasicText(name.s, modifier = Modifier.width(96.dp).padding(start = 6.dp), style = text(15, FontWeight.Bold, if (selected) Paper else Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
    BoxWithConstraints(Modifier.weight(1f).height(26.dp), contentAlignment = Alignment.CenterStart) {
        Box(Modifier.fillMaxWidth().height(18.dp).clip(round).background(Brush.horizontalGradient(stops.map { Color(it.argb) })).border(1.dp, Color.White.copy(alpha = 0.3f), round))
        Box(Modifier.offset(x = (maxWidth - 14.dp) * at.coerceIn(0f, 1f)).size(width = 14.dp, height = 26.dp).clip(RoundedCornerShape(7.dp)).background(Color.White).border(2.dp, Color.Black.copy(alpha = 0.35f), RoundedCornerShape(7.dp)))
    }
}
