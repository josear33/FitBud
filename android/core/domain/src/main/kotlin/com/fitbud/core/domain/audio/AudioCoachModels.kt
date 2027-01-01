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

private const val FEMALE_PITCH = 1.02f
private const val FEMALE_RATE = 1.08f
private const val FEMALE_CHIME_HZ = 587.33
private const val MALE_PITCH = 0.98f
private const val MALE_RATE = 1.07f
private const val MALE_CHIME_HZ = 440.0
private const val ROBOT_PITCH = 0.72f
private const val ROBOT_RATE = 1.04f
private const val ROBOT_CHIME_HZ = 523.25
private const val NEUTRAL_PITCH = 1.00f
private const val NEUTRAL_RATE = 1.07f
private const val NEUTRAL_CHIME_HZ = 523.25
private const val CALM_RATE_DELTA = 0.06f

/**
 * Maps canonical Spanish coach cues to bundled external neural audio clip keys
 * stored under `assets/audio_coach/<persona>/<clipKey>.(mp3|wav)` (`CHG-0039`).
 */
object AudioCueCatalog {
    private val clipKeyByNormalizedPhrase: Map<String, String> =
        mapOf(
            "tres" to "count_3",
            "dos" to "count_2",
            "uno" to "count_1",
            "¡a por la siguiente!" to "set_0",
            "¡vamos, con energía!" to "set_1",
            "¡arriba, dale caña!" to "set_2",
            "¡tú puedes, a por todas!" to "set_3",
            "¡cambio de ejercicio, a tope!" to "ex_0",
            "¡nuevo reto, vamos allá!" to "ex_1",
            "¡siguiente ejercicio, con fuerza!" to "ex_2",
            "¡a por el próximo bloque!" to "ex_3",
            "¡hola! soy tu coach, hoy vamos a disfrutar entrenando." to "preview",
            "¡ey, listo! vamos con mucha energía a por esa sesión." to "preview",
            "sistemas al cien por cien. ¡a romper récords, atleta!" to "preview",
            "¡genial verte aquí! preparados para un gran entreno." to "preview",
            "descanso" to "rest",
            "vuelta a la calma" to "cooldown",
            "sesión completada" to "complete",
            "hiit completado" to "hiit_complete",
            "arranca el bloque híbrido de remo." to "hybrid_row",
        )

    fun resolveClipKey(spokenText: String?): String? {
        val norm = spokenText?.trim()?.lowercase() ?: return null
        return clipKeyByNormalizedPhrase[norm]
    }

    fun assetFolderFor(persona: AudioCoachVoicePersona): String =
        when (persona) {
            AudioCoachVoicePersona.FEMALE -> "female"
            AudioCoachVoicePersona.MALE -> "male"
            AudioCoachVoicePersona.HUMANOID_ROBOT -> "robot"
            AudioCoachVoicePersona.GENDER_NEUTRAL -> "neutral"
        }

    fun allCanonicalPhrasesFor(persona: AudioCoachVoicePersona): List<Pair<String, String>> =
        listOf(
            "count_3" to "Tres",
            "count_2" to "Dos",
            "count_1" to "Uno",
            "set_0" to "¡A por la siguiente!",
            "set_1" to "¡Vamos, con energía!",
            "set_2" to "¡Arriba, dale caña!",
            "set_3" to "¡Tú puedes, a por todas!",
            "ex_0" to "¡Cambio de ejercicio, a tope!",
            "ex_1" to "¡Nuevo reto, vamos allá!",
            "ex_2" to "¡Siguiente ejercicio, con fuerza!",
            "ex_3" to "¡A por el próximo bloque!",
            "preview" to (StrengthRestCueEngine.previewCue(persona).spokenText.orEmpty()),
            "rest" to "Descanso",
            "cooldown" to "Vuelta a la calma",
            "complete" to "Sesión completada",
            "hiit_complete" to "HIIT completado",
            "hybrid_row" to "Arranca el bloque híbrido de remo.",
        )
}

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
