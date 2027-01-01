package com.fitbud.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import com.fitbud.app.BuildConfig
import com.fitbud.core.domain.audio.AudioCoachPreferences
import com.fitbud.core.domain.audio.AudioCoachVoicePersona
import com.fitbud.core.domain.audio.AudioCueEvent
import com.fitbud.core.domain.audio.AudioCueType
import com.fitbud.core.domain.audio.acousticProfile
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Three-tier audio coach playback engine (`CHG-0039`):
 * 1. Bundled external neural Spanish clips (`assets/audio_coach/<persona>/`, Piper ONNX + robot vocoder).
 * 2. Gemini TTS (`gemini-2.5-flash-preview-tts`) for dynamic phrases when `GEMINI_API_KEY` is configured.
 * 3. Android `TextToSpeech` preferring HD/neural network voices at natural pitch for human personas.
 */
@Singleton
class AudioCueEngine
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        private val mainHandler = Handler(Looper.getMainLooper())
        private val chimeSynthesizer = UpbeatChimeSynthesizer()
        private val neuralClient = ExternalNeuralTtsClient(context)
        private val asyncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        @Volatile
        private var ttsReady = false
        private var textToSpeech: TextToSpeech? = null
        private var activeFocusRequest: AudioFocusRequest? = null

        fun emit(
            event: AudioCueEvent,
            prefs: AudioCoachPreferences,
        ) {
            if (!prefs.enableBeeps && !prefs.enableVoiceTts && !prefs.enableHaptics) return
            if (prefs.enableHaptics) triggerHaptic(event.type)
            val text = event.spokenText.orEmpty()
            val needsAudio = prefs.enableBeeps || (prefs.enableVoiceTts && text.isNotBlank())
            if (needsAudio && prefs.duckMusic) requestTransientDuckFocus()
            if (prefs.enableBeeps) {
                chimeSynthesizer.play(event.type, prefs.voicePersona, prefs.energeticTone)
            }
            if (prefs.enableVoiceTts && text.isNotBlank()) {
                speakWithBestEngine(text, prefs.voicePersona, prefs.energeticTone)
            }
            if (needsAudio && prefs.duckMusic) {
                mainHandler.postDelayed({ abandonFocus() }, FOCUS_HOLD_MILLIS)
            }
        }

        fun shutdown() {
            abandonFocus()
            chimeSynthesizer.release()
            neuralClient.release()
            runCatching { textToSpeech?.shutdown() }
            textToSpeech = null
        }

        private fun speakWithBestEngine(
            text: String,
            persona: AudioCoachVoicePersona,
            energetic: Boolean,
        ) {
            if (neuralClient.playBundledClip(text, persona)) return
            if (BuildConfig.GEMINI_API_KEY.isNotBlank()) {
                asyncScope.launch {
                    val played = neuralClient.fetchAndPlayGeminiClip(text, persona)
                    if (!played) {
                        mainHandler.post { speakTtsFallback(text, persona, energetic) }
                    }
                }
            } else {
                speakTtsFallback(text, persona, energetic)
            }
        }

        private fun speakTtsFallback(
            text: String,
            persona: AudioCoachVoicePersona,
            energetic: Boolean,
        ) {
            val existing = textToSpeech
            if (existing == null) {
                var engine: TextToSpeech? = null
                engine =
                    TextToSpeech(context) { status ->
                        if (status == TextToSpeech.SUCCESS) {
                            ttsReady = true
                            engine?.let { tts ->
                                configureTtsPersona(tts, persona, energetic)
                                tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID)
                            }
                        }
                    }
                textToSpeech = engine
            } else if (ttsReady) {
                runCatching {
                    configureTtsPersona(existing, persona, energetic)
                    existing.speak(text, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID)
                }
            }
        }

        private fun configureTtsPersona(
            tts: TextToSpeech,
            persona: AudioCoachVoicePersona,
            energetic: Boolean,
        ) {
            val spanish = Locale("es", "ES")
            val chosenLocale =
                if (tts.isLanguageAvailable(spanish) >= TextToSpeech.LANG_AVAILABLE) {
                    spanish
                } else {
                    Locale.getDefault()
                }
            tts.language = chosenLocale
            val profile = persona.acousticProfile(energetic)
            tts.setPitch(profile.pitch)
            tts.setSpeechRate(profile.speechRate)
            pickBestVoice(tts, chosenLocale.language, persona)?.let { selected ->
                runCatching { tts.voice = selected }
            }
        }

        private fun pickBestVoice(
            tts: TextToSpeech,
            language: String,
            persona: AudioCoachVoicePersona,
        ): Voice? {
            val localeVoices =
                tts.voices
                    ?.filter { it.locale.language.equals(language, ignoreCase = true) }
                    ?.sortedWith(
                        compareByDescending<Voice> { it.quality }
                            .thenByDescending { it.isNetworkConnectionRequired },
                    ).orEmpty()
            if (localeVoices.isEmpty()) return null
            val keywords =
                when (persona) {
                    AudioCoachVoicePersona.FEMALE -> listOf("female", "esf", "sfb", "tpa", "neural", "wavenet")
                    AudioCoachVoicePersona.MALE -> listOf("male", "esm", "efc", "efd", "neural", "wavenet")
                    AudioCoachVoicePersona.HUMANOID_ROBOT -> listOf("esd", "male", "network")
                    AudioCoachVoicePersona.GENDER_NEUTRAL -> listOf("neutral", "esg", "neural", "wavenet")
                }
            val matched =
                localeVoices.firstOrNull { voice ->
                    val nameLower = voice.name.lowercase(Locale.ROOT)
                    keywords.any { kw -> kw in nameLower }
                }
            return matched ?: localeVoices.getOrNull(persona.ordinal % localeVoices.size)
        }

        @Suppress("DEPRECATION")
        private fun triggerHaptic(type: AudioCueType) {
            val vibrator =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                    manager?.defaultVibrator
                } else {
                    context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                } ?: return
            val durationMs =
                when (type) {
                    AudioCueType.COUNTDOWN_3_2_1 -> HAPTIC_SHORT_MS
                    AudioCueType.WORK_START, AudioCueType.REST_FINISHED, AudioCueType.SESSION_COMPLETE -> HAPTIC_LONG_MS
                    AudioCueType.REST_START, AudioCueType.BLOCK_CHANGE_5S -> HAPTIC_MEDIUM_MS
                }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(
                        VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE),
                    )
                } else {
                    vibrator.vibrate(durationMs)
                }
            }
        }

        private fun requestTransientDuckFocus() {
            val am = audioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs =
                    AudioAttributes
                        .Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                val req =
                    AudioFocusRequest
                        .Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                        .setAudioAttributes(attrs)
                        .build()
                activeFocusRequest = req
                runCatching { am.requestAudioFocus(req) }
            }
        }

        private fun abandonFocus() {
            val am = audioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                activeFocusRequest?.let { req -> runCatching { am.abandonAudioFocusRequest(req) } }
                activeFocusRequest = null
            }
        }

        companion object {
            private const val FOCUS_HOLD_MILLIS = 3_400L
            private const val HAPTIC_SHORT_MS = 45L
            private const val HAPTIC_MEDIUM_MS = 90L
            private const val HAPTIC_LONG_MS = 160L
            private const val UTTERANCE_ID = "fitbud_audio_cue"
        }
    }
