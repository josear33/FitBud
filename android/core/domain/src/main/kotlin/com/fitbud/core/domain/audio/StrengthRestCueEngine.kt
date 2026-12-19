package com.fitbud.core.domain.audio

import com.fitbud.core.domain.strength.RestTimerKind

/**
 * Pure JVM generator for upbeat strength rest countdowns (`3, 2, 1`) and short motivational
 * cues for both between-sets and between-exercises transitions (`CHG-0025`).
 */
object StrengthRestCueEngine {
    private const val COUNTDOWN_THREE = 3
    private const val COUNTDOWN_TWO = 2
    private const val COUNTDOWN_ONE = 1

    private val betweenSetsPhrases =
        listOf(
            "¡A por la siguiente!",
            "¡Vamos, con energía!",
            "¡Arriba, dale caña!",
            "¡Tú puedes, a por todas!",
        )

    private val betweenExercisesPhrases =
        listOf(
            "¡Cambio de ejercicio, a tope!",
            "¡Nuevo reto, vamos allá!",
            "¡Siguiente ejercicio, con fuerza!",
            "¡A por el próximo bloque!",
        )

    @Suppress("UNUSED_PARAMETER")
    fun cueForRunningSecond(
        remainingSeconds: Int,
        restKind: RestTimerKind = RestTimerKind.BETWEEN_SETS,
    ): AudioCueEvent? {
        val text =
            when (remainingSeconds) {
                COUNTDOWN_THREE -> "Tres"
                COUNTDOWN_TWO -> "Dos"
                COUNTDOWN_ONE -> "Uno"
                else -> return null
            }
        return AudioCueEvent(type = AudioCueType.COUNTDOWN_3_2_1, spokenText = text)
    }

    fun cueForRestFinished(
        restKind: RestTimerKind,
        rotationIndex: Int,
    ): AudioCueEvent {
        val pool =
            when (restKind) {
                RestTimerKind.BETWEEN_SETS -> betweenSetsPhrases
                RestTimerKind.BETWEEN_EXERCISES -> betweenExercisesPhrases
            }
        val index = rotationIndex.mod(pool.size)
        return AudioCueEvent(type = AudioCueType.REST_FINISHED, spokenText = pool[index])
    }

    fun previewCue(persona: AudioCoachVoicePersona): AudioCueEvent {
        val text =
            when (persona) {
                AudioCoachVoicePersona.FEMALE -> "¡Hola! Soy tu coach, hoy vamos a disfrutar entrenando."
                AudioCoachVoicePersona.MALE -> "¡Ey, listo! Vamos con mucha energía a por esa sesión."
                AudioCoachVoicePersona.HUMANOID_ROBOT -> "Sistemas al cien por cien. ¡A romper récords, atleta!"
                AudioCoachVoicePersona.GENDER_NEUTRAL -> "¡Genial verte aquí! Preparados para un gran entreno."
            }
        return AudioCueEvent(type = AudioCueType.WORK_START, spokenText = text)
    }

    fun allMotivationalPhrases(): List<String> = betweenSetsPhrases + betweenExercisesPhrases
}
