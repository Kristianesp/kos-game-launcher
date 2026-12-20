package com.kos.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder

/** Margen blanco del QR, en módulos: el mínimo que pide el estándar. */
internal const val QR_QUIET = 4

/** Enlace que abre el panel y entra solo. El PIN va en el fragmento (#): el navegador no lo manda al servidor ni queda en registros. */
internal fun panelLink(ip: String, port: Int, pin: String): String = "http://$ip:$port/#pin=$pin"

/** Módulos del QR (true = negro) como [fila][columna], sin margen y con corrección de errores M. */
internal fun qrMatrix(text: String): Array<BooleanArray> {
    val m = Encoder.encode(text, ErrorCorrectionLevel.M).matrix
    return Array(m.height) { y -> BooleanArray(m.width) { x -> m.get(x, y).toInt() == 1 } }
}

/**
 * QR nítido de [link] con su leyenda debajo: módulos negros sobre blanco, con margen, y un número entero de píxeles por
 * módulo (el mayor que cabe en [size]) para que ningún borde salga suavizado ni los módulos de distinto ancho.
 */
@Composable
internal fun QrCode(link: String, size: Dp) {
    val matrix = remember(link) { runCatching { qrMatrix(link) }.getOrNull() } ?: return
    val n = matrix.size
    val total = n + 2 * QR_QUIET
    val density = LocalDensity.current
    val cell = (with(density) { size.roundToPx() } / total).coerceAtLeast(1)
    val side = with(density) { (cell * total).toDp() }
    Column(Modifier.width(side), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.size(side)) {
            drawRect(Color.White)
            for (y in 0 until n) {
                var x = 0
                while (x < n) {
                    if (!matrix[y][x]) { x++; continue }
                    // Tramos horizontales de módulos negros: menos rectángulos y sin costuras entre ellos.
                    var end = x
                    while (end < n && matrix[y][end]) end++
                    drawRect(Color.Black, Offset(((x + QR_QUIET) * cell).toFloat(), ((y + QR_QUIET) * cell).toFloat()), Size(((end - x) * cell).toFloat(), cell.toFloat()))
                    x = end
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        BasicText(S.WEB_SCAN.s, style = text(12, color = Muted, align = TextAlign.Center), maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
