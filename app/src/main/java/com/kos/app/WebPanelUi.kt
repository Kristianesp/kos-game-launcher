package com.kos.app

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.min

/**
 * Reparto de la pantalla del panel en dp de diseño (la interfaz mide siempre al menos 620 × 540): con pantalla apaisada
 * el QR va a un lado del texto; si no cabe grande, debajo. [text] es el ancho para la dirección.
 */
internal class PanelLayout(val beside: Boolean, val card: Float, val qr: Float, val text: Float)

internal fun panelLayout(width: Float, height: Float): PanelLayout {
    // Al lado: tarjeta ancha; el texto conserva 340 dp y el QR cabe a lo alto con holgura.
    val wide = min(width - 48f, 900f)
    val room = wide - 72f
    val beside = min(min(280f, height - 270f), room - 24f - 340f)
    // Debajo: tarjeta compacta; el QR toma la altura que sobra tras la dirección, el PIN y la leyenda.
    val tall = min(width - 24f, 760f)
    val below = min(min(300f, height - 380f), tall - 48f)
    if (beside >= below) {
        val qr = beside.coerceAtLeast(120f)
        return PanelLayout(true, wide, qr, room - 24f - qr)
    }
    return PanelLayout(false, tall, below.coerceAtLeast(120f), tall - 48f)
}

/** Pantalla del panel web: dirección, PIN y su QR en grande para entrar desde otro equipo; encima, el APK por confirmar. */
@Composable
internal fun WebPanelScreen(panel: WebPanel, accent: Color) {
    val shape = RoundedCornerShape(24.dp)
    val back = Panel
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.86f)).safe(12.dp, 12.dp), contentAlignment = Alignment.Center) {
        val layout = panelLayout(maxWidth.value, maxHeight.value)
        val beside = layout.beside
        Column(
            Modifier.padding(if (beside) 24.dp else 12.dp).widthIn(max = layout.card.dp).fillMaxWidth().clip(shape).background(back)
                .background(Brush.verticalGradient(listOf(lerp(back, accent, wash(0.16f, accent)), back)))
                .border(1.dp, Paper.copy(alpha = 0.10f), shape)
                .padding(horizontal = if (beside) 36.dp else 24.dp, vertical = if (beside) 30.dp else 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            BasicText(S.WEB_PANEL.s.uppercase(), style = text(13, FontWeight.Bold, Muted).copy(letterSpacing = 4.sp))
            Spacer(Modifier.height(if (beside) 22.dp else 10.dp))
            val address = panel.address
            val link = panel.link
            if (address == null) {
                BasicText((panel.problem ?: S.WEB_FAILED).s, style = text(20, align = TextAlign.Center))
            } else if (beside) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Access(address, panel.pin, layout.text, big = true)
                        Spacer(Modifier.height(24.dp))
                        LocalNote()
                    }
                    if (link != null) {
                        Spacer(Modifier.width(24.dp))
                        QrCode(link, layout.qr.dp)
                    }
                }
            } else {
                Access(address, panel.pin, layout.text, big = false)
                if (link != null) {
                    Spacer(Modifier.height(10.dp))
                    QrCode(link, layout.qr.dp)
                }
                Spacer(Modifier.height(8.dp))
                LocalNote()
            }
            Spacer(Modifier.height(20.dp))
            Hints((if (Press.remote) S.WEB_HINTS_TV else S.WEB_HINTS).s, accent = accent)
        }
        panel.offer?.let { offer -> ApkAsk(offer, accent) }
    }
}

/** Dirección y PIN; la dirección encoge (monoespaciada, ~0,62 em por letra) para caber siempre en [room] dp. */
@Composable
private fun Access(address: String, pin: String, room: Float, big: Boolean) {
    BasicText(S.WEB_OPEN_ON.s, style = text(15, color = Muted, align = TextAlign.Center))
    Spacer(Modifier.height(if (big) 10.dp else 6.dp))
    val size = (room / (address.length * 0.62f)).coerceIn(16f, if (big) 40f else 34f).toInt()
    BasicText(address, style = text(size, FontWeight.Bold).copy(fontFamily = FontFamily.Monospace), maxLines = 1, overflow = TextOverflow.Ellipsis)
    Spacer(Modifier.height(if (big) 26.dp else 12.dp))
    BasicText(S.WEB_PIN.s, style = text(15, color = Muted))
    Spacer(Modifier.height(if (big) 6.dp else 2.dp))
    BasicText(pin.chunked(3).joinToString(" "), style = text(if (big) 56 else 46, FontWeight.Bold).copy(fontFamily = FontFamily.Monospace, letterSpacing = 6.sp))
}

@Composable
private fun LocalNote() = BasicText(S.WEB_LOCAL_ONLY.s, style = text(12, color = Muted, align = TextAlign.Center))

/** Confirmación en la tele del APK subido: nombre, paquete y versión. Solo con ella se abre el instalador. */
@Composable
private fun ApkAsk(offer: ApkOffer, accent: Color) {
    val shape = RoundedCornerShape(22.dp)
    val back = Panel
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)).safe(24.dp, 24.dp), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(24.dp).widthIn(max = 560.dp).clip(shape).background(back).border(1.dp, Paper.copy(alpha = 0.10f), shape)
                .padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BasicText(S.WEB_APP.s.uppercase(), style = text(13, FontWeight.Bold, Muted).copy(letterSpacing = 3.sp))
            Spacer(Modifier.height(14.dp))
            BasicText(offer.label, style = text(22, FontWeight.Bold, align = TextAlign.Center), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            BasicText(offer.pkg, style = text(14, color = Muted).copy(fontFamily = FontFamily.Monospace), maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicText(offer.version, style = text(14, color = Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(16.dp))
            BasicText(S.WEB_APK_ASK.s, style = text(17, align = TextAlign.Center))
            Spacer(Modifier.height(20.dp))
            Hints((if (Press.remote) S.WEB_APK_HINTS_TV else S.WEB_APK_HINTS).s, accent = accent)
        }
    }
}
