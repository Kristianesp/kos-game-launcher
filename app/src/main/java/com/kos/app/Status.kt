package com.kos.app

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.util.Date

/** Lo que enseña la barra de estado. Se actualiza con los avisos del sistema, sin sondeos. */
private data class DeviceStatus(
    val time: String = "",
    val battery: Int = -1,
    val charging: Boolean = false,
    val wifi: Boolean = false,
    val bluetooth: Boolean = false,
)

private fun readStatus(context: Context, battery: Intent?): DeviceStatus {
    val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val state = battery?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    // Sin batería (una tele) Android dice 0 %: no se enseña.
    val present = battery?.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true) ?: false
    return DeviceStatus(
        time = DateFormat.getTimeFormat(context).format(Date()),
        battery = if (!present || level < 0 || scale <= 0) -1 else level * 100 / scale,
        charging = state == BatteryManager.BATTERY_STATUS_CHARGING || state == BatteryManager.BATTERY_STATUS_FULL,
        wifi = runCatching { context.applicationContext.getSystemService(WifiManager::class.java).isWifiEnabled }.getOrDefault(false),
        bluetooth = runCatching { context.getSystemService(BluetoothManager::class.java).adapter.isEnabled }.getOrDefault(false),
    )
}

/**
 * HUD de cápsulas: hora a la izquierda; bluetooth, wifi (solo si están encendidos) y batería a la derecha.
 * Cada lado se puede ocultar ([showClock], [showBattery]); sin ninguno no se escucha ningún aviso del sistema.
 */
@Composable
fun StatusBar(modifier: Modifier = Modifier, color: Color, showClock: Boolean = true, showBattery: Boolean = true) {
    val context = LocalContext.current
    var status by remember { mutableStateOf(DeviceStatus()) }
    if (showClock || showBattery) DisposableEffect(context, showClock, showBattery) {
        var battery: Intent? = null
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(received: Context, intent: Intent) {
                if (intent.action == Intent.ACTION_BATTERY_CHANGED) battery = intent
                status = readStatus(context, battery)
            }
        }
        // Sin reloj sobra el aviso de cada minuto; sin batería, el de batería y los de las conexiones.
        val filter = IntentFilter().apply {
            if (showBattery) {
                addAction(Intent.ACTION_BATTERY_CHANGED)
                addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            }
            if (showClock) {
                addAction(Intent.ACTION_TIME_TICK)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }
        }
        // La batería es un aviso permanente: registrar el receptor ya devuelve el último valor.
        battery = ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        status = readStatus(context, battery)
        onDispose { context.unregisterReceiver(receiver) }
    }

    val style = TextStyle(color = color, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    // Cápsulas estáticas (sin animación): hora a la izquierda, estado del equipo a la derecha.
    val shape = RoundedCornerShape(50)
    val pill = Modifier
        .background(Panel.copy(alpha = 0.65f), shape)
        .border(1.dp, Paper.copy(alpha = 0.08f), shape)
        .padding(horizontal = 12.dp, vertical = 4.dp)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (showClock && status.time.isNotEmpty()) Row(pill, verticalAlignment = Alignment.CenterVertically) { BasicText(status.time, style = style) }
        Spacer(Modifier.weight(1f))
        if (showBattery && (status.bluetooth || status.wifi || status.battery >= 0)) Row(pill, verticalAlignment = Alignment.CenterVertically) {
            if (status.bluetooth) BluetoothIcon(color)
            if (status.wifi) {
                if (status.bluetooth) Spacer(Modifier.width(14.dp))
                WifiIcon(color)
            }
            if (status.battery >= 0) {
                if (status.bluetooth || status.wifi) Spacer(Modifier.width(14.dp))
                BasicText((if (status.charging) "⚡ " else "") + "${status.battery}%", style = style)
                Spacer(Modifier.width(7.dp))
                BatteryIcon(status.battery, color)
            }
        }
    }
}

@Composable
private fun BatteryIcon(level: Int, color: Color) {
    Canvas(Modifier.size(width = 28.dp, height = 14.dp)) {
        val stroke = 1.6.dp.toPx()
        val body = Size(size.width - 3.dp.toPx(), size.height)
        val round = CornerRadius(3.dp.toPx())
        drawRoundRect(color, Offset(stroke / 2, stroke / 2), Size(body.width - stroke, body.height - stroke), round, style = Stroke(stroke))
        drawRoundRect(color, Offset(body.width + 0.5.dp.toPx(), size.height * 0.3f), Size(2.5.dp.toPx(), size.height * 0.4f), CornerRadius(1.dp.toPx()))
        val gap = stroke + 1.5.dp.toPx()
        val fill = (body.width - gap * 2) * level.coerceIn(0, 100) / 100f
        drawRoundRect(
            if (level <= 15) Color(0xFFE5534B) else color,
            Offset(gap, gap), Size(fill, body.height - gap * 2), CornerRadius(1.5.dp.toPx()),
        )
    }
}

@Composable
private fun WifiIcon(color: Color) {
    Canvas(Modifier.size(width = 20.dp, height = 15.dp)) {
        val stroke = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round)
        val center = Offset(size.width / 2, size.height - 1.5.dp.toPx())
        listOf(1f, 0.64f, 0.3f).forEach { part ->
            val radius = (size.height - 2.5.dp.toPx()) * part
            drawArc(color, 225f, 90f, false, Offset(center.x - radius, center.y - radius), Size(radius * 2, radius * 2), style = stroke)
        }
        drawCircle(color, 1.5.dp.toPx(), center)
    }
}

@Composable
private fun BluetoothIcon(color: Color) {
    Canvas(Modifier.size(width = 11.dp, height = 17.dp)) {
        val w = size.width
        val h = size.height
        val rune = Path().apply {
            moveTo(w * 0.08f, h * 0.28f)
            lineTo(w * 0.92f, h * 0.72f)
            lineTo(w * 0.5f, h * 0.97f)
            lineTo(w * 0.5f, h * 0.03f)
            lineTo(w * 0.92f, h * 0.28f)
            lineTo(w * 0.08f, h * 0.72f)
        }
        drawPath(rune, color, style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
