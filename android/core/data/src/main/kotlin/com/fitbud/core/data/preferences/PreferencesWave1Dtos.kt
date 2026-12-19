package com.fitbud.core.data.preferences

import com.fitbud.core.domain.audio.AudioCoachPreferences
import com.fitbud.core.domain.audio.AudioCoachVoicePersona
import com.fitbud.core.domain.strength.PlateCalculatorEngine
import com.fitbud.core.domain.strength.PlateInventory
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val wave1PrefsJson = Json { ignoreUnknownKeys = true }

@Serializable
private data class AudioCoachPrefsDto(
    val enableBeeps: Boolean = true,
    val enableVoiceTts: Boolean = true,
    val enableHaptics: Boolean = true,
    val duckMusic: Boolean = true,
    val voicePersona: String = AudioCoachVoicePersona.FEMALE.name,
    val energeticTone: Boolean = true,
)

@Serializable
private data class PlateInventoryDto(
    val availablePlatesKg: List<Double> = PlateCalculatorEngine.DEFAULT_METRIC_PLATES,
    val defaultBarId: String = "olympic_20",
)

internal fun AudioCoachPreferences.encodePrefsJson(): String =
    wave1PrefsJson.encodeToString(
        AudioCoachPrefsDto(
            enableBeeps = enableBeeps,
            enableVoiceTts = enableVoiceTts,
            enableHaptics = enableHaptics,
            duckMusic = duckMusic,
            voicePersona = voicePersona.name,
            energeticTone = energeticTone,
        ),
    )

internal fun decodeAudioCoachPrefs(raw: String?): AudioCoachPreferences {
    if (raw.isNullOrBlank()) return AudioCoachPreferences()
    return runCatching {
        val dto = wave1PrefsJson.decodeFromString<AudioCoachPrefsDto>(raw)
        val persona =
            runCatching { AudioCoachVoicePersona.valueOf(dto.voicePersona) }
                .getOrDefault(AudioCoachVoicePersona.FEMALE)
        AudioCoachPreferences(
            enableBeeps = dto.enableBeeps,
            enableVoiceTts = dto.enableVoiceTts,
            enableHaptics = dto.enableHaptics,
            duckMusic = dto.duckMusic,
            voicePersona = persona,
            energeticTone = dto.energeticTone,
        )
    }.getOrDefault(AudioCoachPreferences())
}

internal fun PlateInventory.encodePlatesJson(): String =
    wave1PrefsJson.encodeToString(
        PlateInventoryDto(
            availablePlatesKg = availablePlatesKg,
            defaultBarId = defaultBarId,
        ),
    )

internal fun decodePlateInventory(raw: String?): PlateInventory {
    val fallback = PlateInventory(PlateCalculatorEngine.DEFAULT_METRIC_PLATES)
    if (raw.isNullOrBlank()) return fallback
    return runCatching {
        val dto = wave1PrefsJson.decodeFromString<PlateInventoryDto>(raw)
        PlateInventory(
            availablePlatesKg = dto.availablePlatesKg.ifEmpty { fallback.availablePlatesKg },
            defaultBarId = dto.defaultBarId,
        )
    }.getOrDefault(fallback)
}

internal fun Map<String, String>.encodePinnedNotesJson(): String = wave1PrefsJson.encodeToString(this)

internal fun decodePinnedNotes(raw: String?): Map<String, String> {
    if (raw.isNullOrBlank()) return emptyMap()
    return runCatching {
        wave1PrefsJson.decodeFromString<Map<String, String>>(raw)
    }.getOrDefault(emptyMap())
}
