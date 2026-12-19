package com.fitbud.core.domain.audio

enum class AudioCueType {
    COUNTDOWN_3_2_1,
    WORK_START,
    REST_START,
    BLOCK_CHANGE_5S,
    REST_FINISHED,
    SESSION_COMPLETE,
}

enum class AudioCoachVoicePersona(
    val displayLabel: String,
) {
    FEMALE("Mujer"),
    MALE("Hombre"),
    HUMANOID_ROBOT("Robot"),
    GENDER_NEUTRAL("Neutro"),
}

data class VoicePersonaAcousticProfile(
    val pitch: Float,
    val speechRate: Float,
    val chimeBaseFrequencyHz: Double,
    val roboticHarmonics: Boolean = false,
)

data class AudioCueEvent(
    val type: AudioCueType,
    val spokenText: String? = null,
)

data class AudioCoachPreferences(
    val enableBeeps: Boolean = true,
    val enableVoiceTts: Boolean = true,
    val enableHaptics: Boolean = true,
    val duckMusic: Boolean = true,
    val voicePersona: AudioCoachVoicePersona = AudioCoachVoicePersona.FEMALE,
    val energeticTone: Boolean = true,
)

private const val FEMALE_PITCH = 1.18f
private const val FEMALE_RATE = 1.12f
private const val FEMALE_CHIME_HZ = 587.33
private const val MALE_PITCH = 0.88f
private const val MALE_RATE = 1.10f
private const val MALE_CHIME_HZ = 440.0
private const val ROBOT_PITCH = 0.72f
private const val ROBOT_RATE = 1.04f
private const val ROBOT_CHIME_HZ = 523.25
private const val NEUTRAL_PITCH = 1.03f
private const val NEUTRAL_RATE = 1.12f
private const val NEUTRAL_CHIME_HZ = 523.25
private const val CALM_RATE_DELTA = 0.08f

fun AudioCoachVoicePersona.acousticProfile(energetic: Boolean = true): VoicePersonaAcousticProfile {
    val base =
        when (this) {
            AudioCoachVoicePersona.FEMALE ->
                VoicePersonaAcousticProfile(
                    pitch = FEMALE_PITCH,
                    speechRate = FEMALE_RATE,
                    chimeBaseFrequencyHz = FEMALE_CHIME_HZ,
                )
            AudioCoachVoicePersona.MALE ->
                VoicePersonaAcousticProfile(
                    pitch = MALE_PITCH,
                    speechRate = MALE_RATE,
                    chimeBaseFrequencyHz = MALE_CHIME_HZ,
                )
            AudioCoachVoicePersona.HUMANOID_ROBOT ->
                VoicePersonaAcousticProfile(
                    pitch = ROBOT_PITCH,
                    speechRate = ROBOT_RATE,
                    chimeBaseFrequencyHz = ROBOT_CHIME_HZ,
                    roboticHarmonics = true,
                )
            AudioCoachVoicePersona.GENDER_NEUTRAL ->
                VoicePersonaAcousticProfile(
                    pitch = NEUTRAL_PITCH,
                    speechRate = NEUTRAL_RATE,
                    chimeBaseFrequencyHz = NEUTRAL_CHIME_HZ,
                )
        }
    return if (energetic) base else base.copy(speechRate = (base.speechRate - CALM_RATE_DELTA).coerceAtLeast(1.0f))
}
