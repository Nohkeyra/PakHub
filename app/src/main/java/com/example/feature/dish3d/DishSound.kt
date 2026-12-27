package com.example.feature.dish3d

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight zero-asset synthesized sound cues (soft airy whoosh + warm sparkle chime)
 * for exploded-view open/close transitions. Respects device ringer mode silently.
 */
internal class DishSound(context: Context) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val openPcm by lazy { synthesize(isOpening = true) }
    private val closePcm by lazy { synthesize(isOpening = false) }
    private var activeTrack: AudioTrack? = null

    fun playOpen() = play(openPcm)

    fun playClose() = play(closePcm)

    fun release() {
        runCatching {
            activeTrack?.stop()
            activeTrack?.release()
        }
        activeTrack = null
    }

    private fun play(samples: ShortArray) {
        if (audioManager?.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        var track: AudioTrack? = null
        runCatching {
            release()
            val created = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .build(),
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(samples.size * 2)
                .build()
            track = created
            if (created.state != AudioTrack.STATE_INITIALIZED) {
                created.release()
                track = null
                return
            }
            created.write(samples, 0, samples.size)
            created.setVolume(VOLUME)
            created.play()
            activeTrack = created
        }.onFailure {
            runCatching { track?.release() }
        }
    }

    private fun synthesize(isOpening: Boolean): ShortArray {
        val durationSec = if (isOpening) 0.34f else 0.25f
        val count = (SAMPLE_RATE * durationSec).toInt()
        val out = ShortArray(count)
        val rng = Random(if (isOpening) 17 else 42)
        var filtered = 0f
        var chimePhaseA = 0.0
        var chimePhaseB = 0.0

        val fStart = if (isOpening) 660.0 else 587.33
        val fEnd = if (isOpening) 1046.5 else 392.0
        val harmony = if (isOpening) 1318.5 else 783.99

        for (i in 0 until count) {
            val t = i.toFloat() / SAMPLE_RATE
            val u = i.toFloat() / count
            // Soft band-limited airy whoosh envelope.
            val env = sin(u * PI).toFloat().let { it * it }
            val cutoff = if (isOpening) 0.04f + 0.14f * u else 0.16f - 0.12f * u
            val white = rng.nextFloat() * 2f - 1f
            filtered += cutoff * (white - filtered)
            val whoosh = filtered * env * 0.42f

            // Delicate sparkle chime fading smoothly.
            val chimeU = if (isOpening) (u - 0.12f).coerceAtLeast(0f) else (u - 0.08f).coerceAtLeast(0f)
            val chimeEnv = if (chimeU > 0f) exp(-chimeU * 7.5f) * sin((chimeU * 20f).coerceAtMost(1f) * (PI / 2)).toFloat() else 0f
            val freqA = fStart + (fEnd - fStart) * u
            chimePhaseA += 2.0 * PI * freqA / SAMPLE_RATE
            chimePhaseB += 2.0 * PI * harmony / SAMPLE_RATE
            val chime = ((sin(chimePhaseA) * 0.65 + sin(chimePhaseB) * 0.35) * chimeEnv * 0.28).toFloat()

            val sample = (whoosh + chime).coerceIn(-1f, 1f)
            out[i] = (sample * Short.MAX_VALUE).toInt().toShort()
            if (t > durationSec) break
        }
        return out
    }

    private companion object {
        const val SAMPLE_RATE = 22_050
        const val VOLUME = 0.26f
    }
}

@Composable
internal fun rememberDishSound(): DishSound {
    val context = LocalContext.current.applicationContext
    val sound = remember(context) { DishSound(context) }
    DisposableEffect(sound) {
        onDispose { sound.release() }
    }
    return sound
}
