package dev.breakmode.session

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread
import kotlin.math.sin
import kotlin.random.Random

/** Offline ambient focus sound presets synthesized locally with zero audio assets or network. */
enum class AmbientTrack(val title: String) {
    OFF("Silent"),
    BROWN_NOISE("Warm Drift"),
    RAIN("Soft Rain"),
}

/**
 * Lightweight, permission-free offline audio synthesizer for focus study sessions.
 */
object AmbientSoundPlayer {

    private val generation = AtomicLong(0L)

    @Volatile
    private var playingTrack: AmbientTrack = AmbientTrack.OFF

    @Volatile
    private var worker: Thread? = null

    fun currentTrack(): AmbientTrack = playingTrack

    @Synchronized
    fun setTrack(track: AmbientTrack) {
        if (playingTrack == track && worker?.isAlive == true) return
        stop()
        if (track == AmbientTrack.OFF) return
        val myGen = generation.incrementAndGet()
        playingTrack = track
        worker = thread(isDaemon = true, name = "focusbro-ambient") {
            streamLoop(track, myGen)
        }
    }

    @Synchronized
    fun stop() {
        generation.incrementAndGet()
        playingTrack = AmbientTrack.OFF
        worker?.interrupt()
        worker = null
    }

    private fun streamLoop(track: AmbientTrack, myGen: Long) {
        val sampleRate = 22050
        val minBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(4096)

        val audioTrack = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(minBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull() ?: return

        val buffer = ShortArray(512)
        var brown = 0.0
        var rainLp = 0.0
        var phase = 0.0
        val rng = Random(System.nanoTime())

        try {
            audioTrack.play()
            while (generation.get() == myGen && !Thread.currentThread().isInterrupted) {
                for (i in buffer.indices) {
                    val white = rng.nextDouble(-1.0, 1.0)
                    val sample = when (track) {
                        AmbientTrack.BROWN_NOISE -> {
                            brown = (brown + 0.025 * white) / 1.025
                            brown * 4.5
                        }
                        AmbientTrack.RAIN -> {
                            rainLp = rainLp * 0.86 + white * 0.14
                            val shimmer = sin(phase) * 0.015
                            phase += 0.0005
                            val droplet = if (rng.nextInt(900) == 0) rng.nextDouble(-0.22, 0.22) else 0.0
                            rainLp * 2.1 + shimmer + droplet
                        }
                        AmbientTrack.OFF -> 0.0
                    }
                    buffer[i] = (sample.coerceIn(-0.45, 0.45) * Short.MAX_VALUE).toInt().toShort()
                }
                audioTrack.write(buffer, 0, buffer.size)
            }
        } catch (_: Throwable) {
            // Audio device closed or interrupted cleanly.
        } finally {
            runCatching { audioTrack.stop() }
            runCatching { audioTrack.release() }
        }
    }
}
