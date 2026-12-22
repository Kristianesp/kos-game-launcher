package com.kos.app

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.HandlerThread
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Chasquido al meter el cartucho y al sacarlo. Los sonidos se sintetizan aquí, sin archivos de
 * audio, la primera vez que hacen falta; se reproducen en su propio hilo para no frenar la animación.
 */
object CartSounds {
    enum class Kind { Insert, Eject }

    /** Se pueden apagar en ajustes. Es estado de Compose para que su fila se repinte al cambiarlo. */
    var enabled by mutableStateOf(true)

    private const val RATE = 22050
    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    private val tracks = HashMap<Kind, AudioTrack>()

    fun play(kind: Kind) {
        if (!enabled) return
        val h = handler ?: synchronized(this) {
            handler ?: HandlerThread("cart-sounds").also { it.start(); thread = it }.let { Handler(it.looper) }.also { handler = it }
        }
        h.post {
            runCatching {
                val track = tracks.getOrPut(kind) { build(if (kind == Kind.Insert) insert() else eject()) }
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
                track.reloadStaticData()
                track.play()
            }
        }
    }

    private fun build(samples: ShortArray): AudioTrack {
        val track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * 2)
            .build()
        track.write(samples, 0, samples.size)
        return track
    }

    /** Ruido determinista: el mismo chasquido cada vez. */
    private class Noise(private var seed: Int) {
        fun next(): Float {
            seed = seed * 1103515245 + 12345
            return ((seed ushr 16) and 0x7FFF) / 16384f - 1f
        }
    }

    /** Golpe de plástico en [at] segundos: ruido muy corto, un tono agudo y un golpe grave. */
    private fun click(out: FloatArray, at: Float, gain: Float, pitch: Float, seed: Int) {
        val noise = Noise(seed)
        val start = (at * RATE).toInt()
        for (i in 0 until (0.08f * RATE).toInt()) {
            val n = start + i
            if (n >= out.size) break
            val t = i / RATE.toFloat()
            val snap = noise.next() * exp(-t / 0.004f)
            val ring = sin(2 * PI * pitch * t).toFloat() * exp(-t / 0.012f) * 0.5f
            val thump = sin(2 * PI * 140.0 * t).toFloat() * exp(-t / 0.03f) * 0.6f
            out[n] += gain * (snap + ring + thump)
        }
    }

    /** Roce del cartucho contra la ranura entre [from] y [to] segundos; [rising]: sube o baja. */
    private fun slide(out: FloatArray, from: Float, to: Float, gain: Float, rising: Boolean) {
        val noise = Noise(7)
        var low = 0f
        val a = (from * RATE).toInt()
        val b = (to * RATE).toInt().coerceAtMost(out.size)
        for (n in a until b) {
            val x = (n - a) / (b - a).toFloat()
            // Paso bajo simple: un siseo apagado, no un chorro de ruido.
            low += 0.25f * (noise.next() - low)
            val env = (if (rising) x else 1f - x) * sin(PI * x).toFloat()
            out[n] += gain * low * env
        }
    }

    private fun insert(): ShortArray {
        val out = FloatArray((0.26f * RATE).toInt())
        slide(out, 0f, 0.15f, 0.35f, rising = true)
        click(out, 0.15f, 0.9f, 1900f, 3)
        click(out, 0.175f, 0.35f, 2400f, 5)
        return pcm(out)
    }

    private fun eject(): ShortArray {
        val out = FloatArray((0.22f * RATE).toInt())
        click(out, 0f, 0.7f, 2200f, 11)
        click(out, 0.035f, 0.4f, 1500f, 13)
        slide(out, 0.05f, 0.2f, 0.3f, rising = false)
        return pcm(out)
    }

    private fun pcm(out: FloatArray): ShortArray {
        val peak = out.maxOf { kotlin.math.abs(it) }.coerceAtLeast(1e-3f)
        return ShortArray(out.size) { (out[it] / peak * 0.8f * Short.MAX_VALUE).toInt().toShort() }
    }
}
