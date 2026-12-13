package com.quyetbkhoa.qcyrust.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Bundle
import android.speech.tts.TextToSpeech
import com.quyetbkhoa.qcyrust.core.AncMode
import java.util.Locale
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Provides subtle UI touch sounds and concise voice prompts ("ANC", "Normal", "Ambient")
 * using USAGE_MEDIA without requesting AudioFocus, so background music is NEVER ducked.
 */
class SoundFeedbackManager(context: Context) {
    private val sampleRate = 44100
    private val lock = Any()

    private val tapTrack: AudioTrack? = createStaticTrack(generatePopPcm(780.0, 420.0, 22, 0.28))
    private val toggleOnTrack: AudioTrack? = createStaticTrack(generatePopPcm(640.0, 920.0, 28, 0.28))
    private val toggleOffTrack: AudioTrack? = createStaticTrack(generatePopPcm(620.0, 400.0, 28, 0.25))

    @Volatile
    private var ttsReady = false
    private var tts: TextToSpeech? = null

    @Volatile
    var enabled: Boolean = true

    private var lastSpokenGroup: Int = -1

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.let { engine ->
                    engine.language = Locale.US
                    engine.setSpeechRate(1.15f)
                    engine.setPitch(1.0f)
                    // USAGE_MEDIA + no AudioFocus request => mixes cleanly without ducking music
                    engine.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    ttsReady = true
                }
            }
        }
    }

    private fun createStaticTrack(pcm: ShortArray): AudioTrack? {
        return try {
            val byteSize = pcm.size * 2
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val format = AudioFormat.Builder()
                .setSampleRate(sampleRate)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(format)
                .setBufferSizeInBytes(byteSize)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
                .apply {
                    write(pcm, 0, pcm.size)
                }
        } catch (_: Exception) {
            null
        }
    }

    private fun generatePopPcm(
        startHz: Double,
        endHz: Double,
        durationMs: Int,
        amplitude: Double,
    ): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val freq = startHz + (endHz - startHz) * t
            // Smooth attack (first 10%) + exponential decay so there is zero harsh click
            val attack = if (t < 0.1) t / 0.1 else 1.0
            val decay = exp(-5.5 * t)
            val env = attack * decay * amplitude
            phase += 2.0 * PI * freq / sampleRate
            val sample = (sin(phase) * env * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i] = sample.toShort()
        }
        return out
    }

    private fun replay(track: AudioTrack?) {
        if (!enabled || track == null) return
        synchronized(lock) {
            try {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop()
                }
                track.reloadStaticData()
                track.play()
            } catch (_: Exception) {
            }
        }
    }

    fun playTap() = replay(tapTrack)

    fun playToggle(active: Boolean) = replay(if (active) toggleOnTrack else toggleOffTrack)

    fun announceAncMode(mode: AncMode, forceSpeak: Boolean = false) {
        if (!enabled) return
        val group = when {
            mode.isAncGroup -> 0
            mode == AncMode.OFF -> 1
            else -> 2
        }
        if (!forceSpeak && group == lastSpokenGroup) {
            playTap()
            return
        }
        lastSpokenGroup = group
        val phrase = when (group) {
            0 -> "ANC"
            1 -> "Normal"
            else -> "Ambient"
        }
        if (ttsReady) {
            val params = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 0.65f)
            }
            tts?.speak(phrase, TextToSpeech.QUEUE_FLUSH, params, "anc_mode_$group")
        } else {
            playTap()
        }
    }

    fun syncInitialAncGroup(mode: AncMode) {
        lastSpokenGroup = when {
            mode.isAncGroup -> 0
            mode == AncMode.OFF -> 1
            else -> 2
        }
    }

    fun release() {
        synchronized(lock) {
            listOf(tapTrack, toggleOnTrack, toggleOffTrack).forEach {
                try {
                    it?.stop()
                    it?.release()
                } catch (_: Exception) {
                }
            }
        }
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
    }
}
