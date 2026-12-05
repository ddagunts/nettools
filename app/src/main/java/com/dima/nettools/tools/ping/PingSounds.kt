package com.dima.nettools.tools.ping

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Short sounds for ping replies and timeouts, synthesized once per run (no audio files).
 *
 * The reply is a soft, high pluck that stays pleasant once a second. The timeout is lower, two
 * falling notes with a slight buzz and beating, so it stands out without being shrill.
 */
class PingSounds private constructor(private val reply: AudioTrack?, private val timeout: AudioTrack?) {

    /** When the sound playing now ends, in [System.nanoTime] terms. */
    @Volatile private var playingUntil = 0L

    fun playReply() = play(reply, REPLY_MS)

    fun playTimeout() = play(timeout, TIMEOUT_MS)

    /** Lets a sound that is still playing finish (even when the run was stopped), then frees the tracks. */
    suspend fun release() {
        val remainingMs = (playingUntil - System.nanoTime()) / 1_000_000L
        if (remainingMs > 0) withContext(NonCancellable) { delay(remainingMs) }
        reply?.release()
        timeout?.release()
    }

    private fun play(track: AudioTrack?, lengthMs: Int) {
        if (track == null) return
        try {
            // A static track replays from the start once it is paused and rewound.
            track.pause()
            track.playbackHeadPosition = 0
            track.play()
            playingUntil = System.nanoTime() + lengthMs * 1_000_000L
        } catch (e: IllegalStateException) {
            // The track was released or never initialized: stay silent rather than fail the ping.
        }
    }

    companion object {
        const val SAMPLE_RATE = 44_100
        const val REPLY_MS = 140
        const val TIMEOUT_MS = 320

        /** Builds only the sounds that are switched on; throws if audio output is unavailable. */
        fun create(reply: Boolean, timeout: Boolean): PingSounds =
            PingSounds(
                reply = if (reply) track(replySamples()) else null,
                timeout = if (timeout) track(timeoutSamples()) else null,
            )

        /** E6 with a quiet octave, fast attack and quick exponential decay: about 0.14 s. */
        fun replySamples(): ShortArray = render(durationMs = REPLY_MS, gain = 0.35) { t ->
            val env = attack(t, 0.004) * exp(-t / 0.035)
            env * (sin(2 * PI * 1318.5 * t) + 0.25 * sin(2 * PI * 2637.0 * t))
        }

        /** B♭4 then F4, each a slightly detuned pair with odd harmonics: about 0.32 s. */
        fun timeoutSamples(): ShortArray = render(durationMs = TIMEOUT_MS, gain = 0.28) { t ->
            val noteLength = 0.15
            val gap = 0.02
            val (freq, local) = when {
                t < noteLength -> 466.2 to t
                t < noteLength + gap -> return@render 0.0
                else -> 349.2 to (t - noteLength - gap)
            }
            val env = attack(local, 0.005) * exp(-local / 0.09) * release(local, noteLength, 0.01)
            env * (buzz(freq, local) + 0.6 * buzz(freq * 1.03, local)) / 1.6
        }

        /** A square-ish tone: the first three odd harmonics. */
        private fun buzz(freq: Double, t: Double): Double =
            sin(2 * PI * freq * t) + sin(2 * PI * 3 * freq * t) / 3 + sin(2 * PI * 5 * freq * t) / 5

        private fun attack(t: Double, length: Double) = min(1.0, t / length)

        private fun release(t: Double, end: Double, length: Double) = ((end - t) / length).coerceIn(0.0, 1.0)

        private inline fun render(durationMs: Int, gain: Double, wave: (Double) -> Double): ShortArray {
            val n = SAMPLE_RATE * durationMs / 1000
            val total = durationMs / 1000.0
            return ShortArray(n) { i ->
                val t = i.toDouble() / SAMPLE_RATE
                // A short fade at the very end so the sound never stops on a click.
                val sample = wave(t) * gain * release(t, total, 0.008)
                (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).roundToInt().toShort()
            }
        }

        private fun track(samples: ShortArray): AudioTrack {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(samples.size * 2)
                .build()
            track.write(samples, 0, samples.size)
            return track
        }
    }
}
