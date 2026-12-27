package com.fitbud.core.data.preferences

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class ExerciseRememberedPrefs(
    val restSeconds: Int? = null,
    val barId: String? = null,
)

@Serializable
data class ActiveSessionDraft(
    val modality: String,
    val title: String,
    val savedAtUtcMillis: Long,
    val completedSets: Int = 0,
    val distanceMeters: Double = 0.0,
)

enum class ThumbRailSide {
    RIGHT,
    LEFT,
}

data class QolUserPrefs(
    val onboardingCompleted: Boolean = false,
    val onboardingGoal: String = "HYBRID",
    val volumeButtonsControlEnabled: Boolean = false,
    val autoDaylightThemeEnabled: Boolean = false,
    val thumbRailSide: ThumbRailSide = ThumbRailSide.RIGHT,
    val exerciseDefaults: Map<String, ExerciseRememberedPrefs> = emptyMap(),
    val activeDraft: ActiveSessionDraft? = null,
)

/**
 * Dedicated local-first SharedPreferences store for Plan B QoL state without PII (`CHG-0029`).
 */
@Singleton
class QolPreferencesStore
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) {
        private val prefs: SharedPreferences =
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        private val json = Json { ignoreUnknownKeys = true }

        fun load(): QolUserPrefs =
            QolUserPrefs(
                onboardingCompleted = prefs.getBoolean(KEY_ONBOARDING_DONE, false),
                onboardingGoal = prefs.getString(KEY_ONBOARDING_GOAL, "HYBRID") ?: "HYBRID",
                volumeButtonsControlEnabled = prefs.getBoolean(KEY_VOLUME_BUTTONS, false),
                autoDaylightThemeEnabled = prefs.getBoolean(KEY_AUTO_DAYLIGHT, false),
                thumbRailSide = decodeThumbRailSide(prefs.getString(KEY_THUMB_RAIL_SIDE, null)),
                exerciseDefaults = decodeExerciseDefaults(json, prefs.getString(KEY_EXERCISE_DEFAULTS, null)),
                activeDraft = decodeDraft(json, prefs.getString(KEY_ACTIVE_DRAFT, null)),
            )

        fun markOnboardingComplete(goal: String) {
            prefs
                .edit()
                .putBoolean(KEY_ONBOARDING_DONE, true)
                .putString(KEY_ONBOARDING_GOAL, goal)
                .apply()
        }

        fun saveQolToggles(
            volumeButtonsEnabled: Boolean,
            autoDaylightEnabled: Boolean,
        ) {
            prefs
                .edit()
                .putBoolean(KEY_VOLUME_BUTTONS, volumeButtonsEnabled)
                .putBoolean(KEY_AUTO_DAYLIGHT, autoDaylightEnabled)
                .apply()
        }

        fun saveThumbRailSide(side: ThumbRailSide) {
            prefs.edit().putString(KEY_THUMB_RAIL_SIDE, side.name).apply()
        }

        fun saveExercisePrefs(
            exerciseId: String,
            remembered: ExerciseRememberedPrefs,
        ) {
            val current = decodeExerciseDefaults(json, prefs.getString(KEY_EXERCISE_DEFAULTS, null)).toMutableMap()
            current[exerciseId] = remembered
            prefs.edit().putString(KEY_EXERCISE_DEFAULTS, json.encodeToString(current)).apply()
        }

        fun saveSessionDraft(draft: ActiveSessionDraft) {
            prefs.edit().putString(KEY_ACTIVE_DRAFT, json.encodeToString(draft)).apply()
        }

        fun clearSessionDraft() {
            prefs.edit().remove(KEY_ACTIVE_DRAFT).apply()
        }

        companion object {
            private const val PREFS_NAME = "fitbud_qol_prefs"
            private const val KEY_ONBOARDING_DONE = "onboarding_completed"
            private const val KEY_ONBOARDING_GOAL = "onboarding_goal"
            private const val KEY_VOLUME_BUTTONS = "volume_buttons_control_enabled"
            private const val KEY_AUTO_DAYLIGHT = "auto_daylight_theme_enabled"
            private const val KEY_THUMB_RAIL_SIDE = "thumb_rail_side"
            private const val KEY_EXERCISE_DEFAULTS = "exercise_defaults_json"
            private const val KEY_ACTIVE_DRAFT = "active_session_draft_json"
        }
    }

private fun decodeThumbRailSide(raw: String?): ThumbRailSide =
    if (raw == ThumbRailSide.LEFT.name) ThumbRailSide.LEFT else ThumbRailSide.RIGHT

private fun decodeExerciseDefaults(
    json: Json,
    raw: String?,
): Map<String, ExerciseRememberedPrefs> {
    if (raw.isNullOrBlank()) return emptyMap()
    return runCatching {
        json.decodeFromString<Map<String, ExerciseRememberedPrefs>>(raw)
    }.getOrDefault(emptyMap())
}

private fun decodeDraft(
    json: Json,
    raw: String?,
): ActiveSessionDraft? {
    if (raw.isNullOrBlank()) return null
    return runCatching {
        json.decodeFromString<ActiveSessionDraft>(raw)
    }.getOrNull()
}
