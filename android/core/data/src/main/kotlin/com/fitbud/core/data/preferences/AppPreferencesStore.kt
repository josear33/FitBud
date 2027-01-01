@file:Suppress("MagicNumber")

package com.fitbud.core.data.preferences

import android.content.Context
import android.content.SharedPreferences
import com.fitbud.core.domain.audio.AudioCoachPreferences
import com.fitbud.core.domain.courses.CourseBlock
import com.fitbud.core.domain.courses.CourseDifficulty
import com.fitbud.core.domain.courses.CourseProgressionType
import com.fitbud.core.domain.courses.MachineCourse
import com.fitbud.core.domain.courses.SceneryMediaSource
import com.fitbud.core.domain.courses.SceneryTheme
import com.fitbud.core.domain.model.WorkoutModality
import com.fitbud.core.domain.strength.PlateCalculatorEngine
import com.fitbud.core.domain.strength.PlateInventory
import com.fitbud.core.domain.strength.UserEquipmentInventory
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

enum class HudDensityMode {
    IMMERSIVE,
    STANDARD,
    PRO,
}

data class PersistedUserPrefs(
    val weightUnit: String = "KG",
    val autoPauseEnabled: Boolean = true,
    val themePreference: String = "DARK",
    val driveFolderUri: String? = null,
    val driveFolderName: String? = null,
    val driveFolderId: String? = null,
    val audioCoach: AudioCoachPreferences = AudioCoachPreferences(),
    val plateInventory: PlateInventory = PlateInventory(PlateCalculatorEngine.DEFAULT_METRIC_PLATES),
    val pinnedExerciseNotes: Map<String, String> = emptyMap(),
    val hudDensityMode: HudDensityMode = HudDensityMode.STANDARD,
    val equipmentInventory: UserEquipmentInventory = UserEquipmentInventory(),
)

@Serializable
private data class CourseBlockDto(
    val blockIndex: Int,
    val label: String,
    val startOffset: Double,
    val endOffset: Double,
    val normalizedIntensity: Double,
    val minCadence: Double? = null,
    val maxCadence: Double? = null,
    val cueText: String? = null,
)

@Serializable
private data class MachineCourseDto(
    val courseId: String,
    val title: String,
    val description: String,
    val progressionType: String,
    val totalTargetValue: Double,
    val difficulty: String,
    val sceneryTheme: String,
    val blocks: List<CourseBlockDto>,
)

@Singleton
class AppPreferencesStore
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) {
        private val prefs: SharedPreferences =
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        private val json = Json { ignoreUnknownKeys = true }

        fun loadPreferences(): PersistedUserPrefs =
            PersistedUserPrefs(
                weightUnit = prefs.getString(KEY_WEIGHT_UNIT, "KG") ?: "KG",
                autoPauseEnabled = prefs.getBoolean(KEY_AUTO_PAUSE, true),
                themePreference = prefs.getString(KEY_THEME_PREF, "DARK") ?: "DARK",
                driveFolderUri = prefs.getString(KEY_DRIVE_FOLDER_URI, null),
                driveFolderName = prefs.getString(KEY_DRIVE_FOLDER_NAME, null),
                driveFolderId = prefs.getString(KEY_DRIVE_FOLDER_ID, null),
                audioCoach = decodeAudioCoachPrefs(prefs.getString(KEY_AUDIO_COACH_JSON, null)),
                plateInventory = decodePlateInventory(prefs.getString(KEY_PLATE_INVENTORY_JSON, null)),
                pinnedExerciseNotes = decodePinnedNotes(prefs.getString(KEY_PINNED_NOTES_JSON, null)),
                hudDensityMode = decodeHudDensity(prefs.getString(KEY_HUD_DENSITY_MODE, null)),
                equipmentInventory = decodeEquipmentInventory(prefs.getString(KEY_EQUIPMENT_INVENTORY_JSON, null)),
            )

        fun saveEquipmentInventory(inventory: UserEquipmentInventory) {
            prefs.edit().putString(KEY_EQUIPMENT_INVENTORY_JSON, inventory.encodeEquipmentJson()).apply()
        }

        fun saveHudDensityMode(mode: HudDensityMode) {
            prefs.edit().putString(KEY_HUD_DENSITY_MODE, mode.name).apply()
        }

        fun saveAudioCoachPreferences(audioCoach: AudioCoachPreferences) {
            prefs.edit().putString(KEY_AUDIO_COACH_JSON, audioCoach.encodePrefsJson()).apply()
        }

        fun savePlateInventoryAndNotes(
            plateInventory: PlateInventory,
            pinnedNotes: Map<String, String>,
        ) {
            prefs
                .edit()
                .putString(KEY_PLATE_INVENTORY_JSON, plateInventory.encodePlatesJson())
                .putString(KEY_PINNED_NOTES_JSON, pinnedNotes.encodePinnedNotesJson())
                .apply()
        }

        fun savePreferences(
            weightUnit: String,
            autoPauseEnabled: Boolean,
            themePreference: String,
        ) {
            prefs
                .edit()
                .putString(KEY_WEIGHT_UNIT, weightUnit)
                .putBoolean(KEY_AUTO_PAUSE, autoPauseEnabled)
                .putString(KEY_THEME_PREF, themePreference)
                .apply()
        }

        fun saveDriveFolder(
            folderUri: String?,
            folderName: String?,
            folderId: String?,
        ) {
            prefs
                .edit()
                .putString(KEY_DRIVE_FOLDER_URI, folderUri)
                .putString(KEY_DRIVE_FOLDER_NAME, folderName)
                .putString(KEY_DRIVE_FOLDER_ID, folderId)
                .apply()
        }

        fun saveCustomRowingCourses(courses: List<MachineCourse>) {
            val aiOrCustom = courses.filter { it.courseId.startsWith("ai_row_") }
            val dtos = aiOrCustom.map { it.toDto() }
            prefs.edit().putString(KEY_CUSTOM_COURSES_JSON, json.encodeToString(dtos)).apply()
        }

        fun loadCustomRowingCourses(): List<MachineCourse> {
            val raw = prefs.getString(KEY_CUSTOM_COURSES_JSON, null) ?: return emptyList()
            return runCatching {
                json.decodeFromString<List<MachineCourseDto>>(raw).mapNotNull { it.toDomainOrNull() }
            }.getOrDefault(emptyList())
        }

        fun flushSync() {
            prefs.edit().putLong(KEY_LAST_FLUSH_UTC, System.currentTimeMillis()).commit()
        }

        companion object {
            private const val PREFS_NAME = "fitbud_user_prefs"
            private const val KEY_WEIGHT_UNIT = "weight_unit"
            private const val KEY_AUTO_PAUSE = "auto_pause_enabled"
            private const val KEY_THEME_PREF = "theme_preference"
            private const val KEY_DRIVE_FOLDER_URI = "drive_folder_uri"
            private const val KEY_DRIVE_FOLDER_NAME = "drive_folder_name"
            private const val KEY_DRIVE_FOLDER_ID = "drive_folder_id"
            private const val KEY_CUSTOM_COURSES_JSON = "custom_rowing_courses_json"
            private const val KEY_AUDIO_COACH_JSON = "audio_coach_prefs_json"
            private const val KEY_PLATE_INVENTORY_JSON = "plate_inventory_json"
            private const val KEY_PINNED_NOTES_JSON = "pinned_exercise_notes_json"
            private const val KEY_HUD_DENSITY_MODE = "hud_density_mode"
            private const val KEY_EQUIPMENT_INVENTORY_JSON = "equipment_inventory_json"
            private const val KEY_LAST_FLUSH_UTC = "last_flush_utc_millis"
        }
    }

private fun decodeHudDensity(raw: String?): HudDensityMode =
    raw
        ?.let { name -> runCatching { HudDensityMode.valueOf(name) }.getOrNull() }
        ?: HudDensityMode.STANDARD

private fun MachineCourse.toDto(): MachineCourseDto {
    val theme = (mediaSource as? SceneryMediaSource.Procedural2D)?.theme ?: SceneryTheme.ALPINE_LAKE
    return MachineCourseDto(
        courseId = courseId,
        title = title,
        description = description,
        progressionType = progressionType.name,
        totalTargetValue = totalTargetValue,
        difficulty = difficulty.name,
        sceneryTheme = theme.name,
        blocks =
            blocks.map { block ->
                CourseBlockDto(
                    blockIndex = block.blockIndex,
                    label = block.label,
                    startOffset = block.startOffset,
                    endOffset = block.endOffset,
                    normalizedIntensity = block.normalizedIntensity,
                    minCadence = block.targetCadenceSpmRange?.start,
                    maxCadence = block.targetCadenceSpmRange?.endInclusive,
                    cueText = block.cueText,
                )
            },
    )
}

private fun MachineCourseDto.toDomainOrNull(): MachineCourse? =
    runCatching {
        val pType = CourseProgressionType.valueOf(progressionType)
        val diff = CourseDifficulty.valueOf(difficulty)
        val theme = SceneryTheme.valueOf(sceneryTheme)
        MachineCourse(
            courseId = courseId,
            title = title,
            description = description,
            modality = WorkoutModality.ROWING,
            progressionType = pType,
            totalTargetValue = totalTargetValue,
            difficulty = diff,
            mediaSource = SceneryMediaSource.Procedural2D(theme),
            blocks =
                blocks.map { b ->
                    val cadenceRange =
                        if (b.minCadence != null && b.maxCadence != null) {
                            b.minCadence..b.maxCadence
                        } else {
                            null
                        }
                    CourseBlock(
                        blockIndex = b.blockIndex,
                        label = b.label,
                        startOffset = b.startOffset,
                        endOffset = b.endOffset,
                        normalizedIntensity = b.normalizedIntensity,
                        targetCadenceSpmRange = cadenceRange,
                        cueText = b.cueText,
                    )
                },
        )
    }.getOrNull()
