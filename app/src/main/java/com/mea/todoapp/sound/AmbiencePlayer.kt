package com.mea.todoapp.sound

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Process
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

/** Plays an [Ambience] until it is told to stop. One sound fades into the next. */
@Singleton
class AmbiencePlayer @Inject constructor() {
    private var current: Player? = null

    @Synchronized
    fun play(ambience: Ambience) {
        if (current?.ambience == ambience) return
        current?.leave()
        current = Player(ambience).apply { start() }
    }

    @Synchronized
    fun stop() {
        current?.leave()
        current = null
    }
}

private class Player(val ambience: Ambience) : Thread("ambience") {
    @Volatile private var isLeaving = false

    fun leave() {
        isLeaving = true
    }

    override fun run() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
        val rate = AudioTrack.getNativeOutputSampleRate(AudioManager.STREAM_MUSIC).takeIf { it > 0 } ?: 44_100
        val track = runCatching { track(rate) }.getOrNull() ?: return
        try {
            track.play()
            val synth = synthFor(ambience, rate, Random.nextInt())
            val block = FloatArray(rate / 10 * 2)
            var volume = 0f
            while (volume > 0f || !isLeaving) {
                synth.fill(block)
                val step = if (isLeaving) -1f / (FADE_OUT * rate) else 1f / (FADE_IN * rate)
                for (i in block.indices step 2) {
                    volume = (volume + step).coerceIn(0f, 1f)
                    val gain = volume * volume
                    block[i] *= gain
                    block[i + 1] *= gain
                }
                if (track.write(block, 0, block.size, AudioTrack.WRITE_BLOCKING) < 0) break
            }
            track.stop()
        } finally {
            track.release()
        }
    }

    private fun track(rate: Int): AudioTrack {
        val format = AudioFormat.Builder()
            .setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build()
        val least = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_FLOAT)
        return AudioTrack.Builder()
            .setAudioAttributes(ATTRIBUTES)
            .setAudioFormat(format)
            // Long enough to let the processor rest in between, short enough to stop without delay.
            .setBufferSizeInBytes(maxOf(least, rate * BYTES_PER_FRAME * 2 / 5))
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_POWER_SAVING)
            .build()
    }

    private companion object {
        const val BYTES_PER_FRAME = 8
        const val FADE_IN = 1.6f
        const val FADE_OUT = 0.7f
    }
}

internal val ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_MEDIA)
    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
    .build()
