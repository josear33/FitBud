@file:Suppress("MagicNumber")

package com.fitbud.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.fitbud.core.domain.audio.AudioCoachVoicePersona
import com.fitbud.core.domain.audio.AudioCueType
import com.fitbud.core.domain.audio.acousticProfile
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Synthesizes bright, upbeat ascending PCM chimes via [AudioTrack] instead of flat
 * telecom beeps, adapting harmonic timbre to the selected [AudioCoachVoicePersona].
 */
class UpbeatChimeSynthesizer {
    private val executor = Executors.newSingleThreadExecutor()

    fun play(
        type: AudioCueType,
        persona: AudioCoachVoicePersona,
        energetic: Boolean,
    ) {
        executor.execute {
            runCatching {
                val profile = persona.acousticProfile(energetic)
                val pcm = buildChimePcm(type, profile.chimeBaseFrequencyHz, profile.roboticHarmonics)
                playPcm(pcm)
            }
        }
    }

    fun release() {
        executor.shutdownNow()
    }

    private fun buildChimePcm(
        type: AudioCueType,
        baseHz: Double,
        robotic: Boolean,
    ): ShortArray {
        val ratios =
            when (type) {
                AudioCueType.COUNTDOWN_3_2_1 -> listOf(1.0)
                AudioCueType.WORK_START, AudioCueType.REST_FINISHED -> listOf(1.0, 1.25, 1.5, 2.0)
                AudioCueType.REST_START -> listOf(1.25, 1.0)
                AudioCueType.BLOCK_CHANGE_5S -> listOf(1.0, 1.5)
                AudioCueType.SESSION_COMPLETE -> listOf(1.0, 1.25, 1.5, 1.875, 2.0)
            }
        val noteMs = if (type == AudioCueType.COUNTDOWN_3_2_1) SHORT_NOTE_MS else CHIME_NOTE_MS
        val samplesPerNote = (SAMPLE_RATE_HZ * noteMs) / MILLIS_PER_SECOND
        val buffer = ShortArray(samplesPerNote * ratios.size)
        ratios.forEachIndexed { idx, ratio ->
            val freq = baseHz * ratio
            val offset = idx * samplesPerNote
            for (i in 0 until samplesPerNote) {
                val t = i.toDouble() / SAMPLE_RATE_HZ
                val env = (1.0 - exp(-t * ATTACK_RATE)) * exp(-t * DECAY_RATE)
                val fundamental = sin(2.0 * PI * freq * t)
                val harmonic =
                    if (robotic) {
                        0.38 * sin(2.0 * PI * freq * 3.0 * t)
                    } else {
                        0.28 * sin(2.0 * PI * freq * 2.0 * t)
                    }
                val sample =
                    ((fundamental + harmonic) * env * AMPLITUDE).toInt().coerceIn(
                        Short.MIN_VALUE.toInt(),
                        Short.MAX_VALUE.toInt(),
                    )
                buffer[offset + i] = sample.toShort()
            }
        }
        return buffer
    }

    private fun playPcm(pcm: ShortArray) {
        val attrs =
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        val format =
            AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(SAMPLE_RATE_HZ)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
        val byteSize = pcm.size * 2
        val track =
            AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(format)
                .setBufferSizeInBytes(byteSize.coerceAtLeast(MIN_BUFFER_BYTES))
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            val sleepMs = (pcm.size * MILLIS_PER_SECOND) / SAMPLE_RATE_HZ + PLAY_PAD_MS
            Thread.sleep(sleepMs.toLong())
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }

    companion object {
        private const val SAMPLE_RATE_HZ = 44_100
        private const val MILLIS_PER_SECOND = 1_000
        private const val SHORT_NOTE_MS = 105
        private const val CHIME_NOTE_MS = 90
        private const val PLAY_PAD_MS = 30
        private const val MIN_BUFFER_BYTES = 4_096
        private const val ATTACK_RATE = 180.0
        private const val DECAY_RATE = 12.0
        private const val AMPLITUDE = 18_500.0
    }
}
