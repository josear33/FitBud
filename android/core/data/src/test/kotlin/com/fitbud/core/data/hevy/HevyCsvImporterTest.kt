package com.fitbud.core.data.hevy

import com.fitbud.core.data.seed.OfflineExerciseCatalog
import com.fitbud.core.domain.model.UserPhysiologyProfile
import com.fitbud.core.domain.programs.WorkoutPlanActivity
import com.fitbud.core.domain.strength.EquipmentType
import com.fitbud.core.domain.strength.ExerciseTrackingType
import com.fitbud.core.domain.strength.MuscleGroup
import com.fitbud.core.domain.strength.StrengthSetType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class HevyCsvImporterTest {
    private val utc = ZoneOffset.UTC

    @Test
    fun `detects workout and measurement CSV headers including UTF-8 BOM`() {
        val workoutCsv =
            "\uFEFF\"title\",\"start_time\",\"end_time\",\"description\",\"exercise_title\"\n"
        val measCsv =
            "\"date\",\"weight_kg\",\"fat_percent\",\"waist_cm\"\n"
        val unknownCsv = "\"foo\",\"bar\"\n"

        assertEquals(
            HevyCsvType.WORKOUTS,
            HevyCsvReader.detectCsvType(HevyCsvReader.parseRecords(workoutCsv).first()),
        )
        assertEquals(
            HevyCsvType.MEASUREMENTS,
            HevyCsvReader.detectCsvType(HevyCsvReader.parseRecords(measCsv).first()),
        )
        assertEquals(
            HevyCsvType.UNKNOWN,
            HevyCsvReader.detectCsvType(HevyCsvReader.parseRecords(unknownCsv).first()),
        )
    }

    @Test
    fun `parses Spanish and English Hevy month names accurately`() {
        val esJan = HevyCsvReader.parseHevyTimestampMillis("4 ene 2026, 09:15", utc)
        val esApr = HevyCsvReader.parseHevyTimestampMillis("10 abr 2026, 00:00", utc)
        val esAug = HevyCsvReader.parseHevyTimestampMillis("19 ago 2026, 21:30", utc)
        val esDec = HevyCsvReader.parseHevyTimestampMillis("31 dic 2025, 18:05", utc)
        val enDec = HevyCsvReader.parseHevyTimestampMillis("31 dec 2025, 18:05", utc)

        assertEquals(LocalDateTime.of(2026, 1, 4, 9, 15).toInstant(utc).toEpochMilli(), esJan)
        assertEquals(LocalDateTime.of(2026, 4, 10, 0, 0).toInstant(utc).toEpochMilli(), esApr)
        assertEquals(LocalDateTime.of(2026, 8, 19, 21, 30).toInstant(utc).toEpochMilli(), esAug)
        assertEquals(LocalDateTime.of(2025, 12, 31, 18, 5).toInstant(utc).toEpochMilli(), esDec)
        assertEquals(esDec, enDec)
        assertNull(HevyCsvReader.parseHevyTimestampMillis("invalid date", utc))
    }

    @Test
    fun `parses Hevy workouts preserving emojis, quotes, set types, and deterministic session IDs`() {
        val csv =
            """
            "title","start_time","end_time","description","exercise_title","superset_id","exercise_notes","set_index","set_type","weight_kg","reps","distance_km","duration_seconds","rpe"
            "Entrenamiento por la tarde 💪","30 nov 2026, 18:00","30 nov 2026, 19:00","Notas ""con comillas"" y coma, prueba","Press de Banca (Barra)",,,0,"warmup",20,10,,,
            "Entrenamiento por la tarde 💪","30 nov 2026, 18:00","30 nov 2026, 19:00","","Press de Banca (Barra)",,,1,"normal",60,8,,,8.5
            "Entrenamiento por la tarde 💪","30 nov 2026, 18:00","30 nov 2026, 19:00","","Press de Banca (Barra)",,,2,"failure",60,7,,,10
            "Entrenamiento por la tarde 💪","30 nov 2026, 18:00","30 nov 2026, 19:00","","Plancha",,,0,"normal",,,,60,
            "Core & Tirón","4 ene 2026, 09:15","4 ene 2026, 10:00","","Elevación de Gemelos a Una Pierna (Macuerna)",,,0,"normal",16,12,,,
            """.trimIndent()

        val sessions = HevyCsvImporter.parseWorkouts(csv, utc)
        assertEquals(2, sessions.size)
        val latest = sessions.first()
        assertEquals("Entrenamiento por la tarde 💪", latest.title)
        assertEquals("Notas \"con comillas\" y coma, prueba", latest.notes)
        assertEquals(3_600_000L, latest.endTimeMillis - latest.startTimeMillis)
        assertEquals(4, latest.rows.size)
        assertEquals(StrengthSetType.WARMUP, latest.rows[0].setType)
        assertEquals(StrengthSetType.NORMAL, latest.rows[1].setType)
        assertEquals(StrengthSetType.FAILURE, latest.rows[2].setType)
        assertEquals(8.5, latest.rows[1].rpe)
        assertEquals(60, latest.rows[3].durationSeconds)

        // Deterministic session ID on re-parse
        assertEquals(sessions.first().sessionId, HevyCsvImporter.parseWorkouts(csv, utc).first().sessionId)

        // Classifier resolves existing catalog and normalizes typos on custom exercises
        val catalog = OfflineExerciseCatalog.defaultExercises()
        val benchMatch =
            HevyExerciseClassifier.resolveOrCreateExercise(
                rawTitle = "Press de Banca (Barra)",
                sampleRows = latest.rows.take(3),
                existingCatalog = catalog,
            )
        assertEquals("Barbell Bench Press", benchMatch.name)

        val calfRow = sessions.last().rows.first()
        val customCalf =
            HevyExerciseClassifier.resolveOrCreateExercise(
                rawTitle = calfRow.exerciseTitle,
                sampleRows = listOf(calfRow),
                existingCatalog = catalog,
            )
        assertTrue(customCalf.isCustom)
        assertEquals(EquipmentType.DUMBBELL, customCalf.equipment)
        assertEquals(MuscleGroup.CALVES, customCalf.primaryMuscle)
        assertEquals(ExerciseTrackingType.WEIGHT_REPS, customCalf.trackingType)
    }

    @Test
    fun `parses sparse measurement CSV and merges latest non-null values into profile`() {
        val csv =
            """
            "date","weight_kg","fat_percent","neck_cm","shoulder_cm","chest_cm","left_bicep_cm","right_bicep_cm","left_forearm_cm","right_forearm_cm","abdomen_cm","waist_cm","hips_cm","left_thigh_cm","right_thigh_cm","left_calf_cm","right_calf_cm"
            "4 ene 2026, 00:00",81.4,15.2,,120,104,36.5,37,29,29.5,87,,98,58,58.5,38,38.2
            "10 abr 2026, 00:00",,,,,,,,,,,93,,,,,
            "19 ago 2026, 00:00",79.8,14.1,,,,,,,,,,,,,,
            """.trimIndent()

        val parsed = HevyCsvImporter.parseMeasurements(csv, utc)
        assertEquals(3, parsed.entries.size)
        // Sorted descending by timestamp
        assertTrue(parsed.entries[0].recordedAtUtcMillis > parsed.entries[1].recordedAtUtcMillis)
        assertEquals(79.8, parsed.entries[0].weightKg)
        assertEquals(93.0, parsed.entries[1].measurements.waistCm)
        assertNull(parsed.entries[1].weightKg)

        val baseProfile = UserPhysiologyProfile(displayName = "Jarod", heightCm = 178.0)
        val merged = HevyCsvImporter.mergeLatestIntoProfile(baseProfile, parsed.entries)
        assertEquals("Jarod", merged.displayName)
        assertEquals(178.0, merged.heightCm)
        assertEquals(79.8, merged.weightKg)
        assertEquals(14.1, merged.bodyMeasurements.bodyFatPercent)
        assertEquals(93.0, merged.bodyMeasurements.waistCm)
        assertEquals(120.0, merged.bodyMeasurements.shoulderCm)
        assertEquals(29.0, merged.bodyMeasurements.leftForearmCm)
        assertEquals(29.5, merged.bodyMeasurements.rightForearmCm)
        assertNotNull(parsed.entries.first().entryId)
    }

    @Test
    fun `extracts distinct routines as SavedWorkoutPlans using latest session sets and exercise order`() {
        val csv =
            """
            "title","start_time","end_time","description","exercise_title","superset_id","exercise_notes","set_index","set_type","weight_kg","reps","distance_km","duration_seconds","rpe"
            "Lunes!","30 nov 2026, 18:00","30 nov 2026, 18:48","","Press de Banca (Barra)",,,0,"normal",70,10,,,
            "Lunes!","30 nov 2026, 18:00","30 nov 2026, 18:48","","Press de Banca (Barra)",,,1,"normal",70,8,,,
            "Lunes!","30 nov 2026, 18:00","30 nov 2026, 18:48","","Fondos en Banco",,,0,"normal",,12,,,
            "Lunes!","10 nov 2026, 18:00","10 nov 2026, 18:45","","Press de Banca (Barra)",,,0,"normal",60,12,,,
            "Miércoles!","25 nov 2026, 18:21","25 nov 2026, 19:11","","Press de Hombros (Barra)",,,0,"normal",40,10,,,
            """.trimIndent()

        val sessions = HevyCsvImporter.parseWorkouts(csv, utc)
        val catalog = OfflineExerciseCatalog.defaultExercises().toMutableList()
        val resolved =
            sessions.flatMap { it.rows }.map { it.exerciseTitle }.distinct().associateWith { title ->
                val rows = sessions.flatMap { it.rows }.filter { it.exerciseTitle == title }
                HevyExerciseClassifier.resolveOrCreateExercise(title, rows, catalog).exerciseId
            }

        val plans = HevyCsvImporter.extractWorkoutPlans(sessions, resolved, nowUtcMillis = 123_456L)
        assertEquals(2, plans.size)
        val lunes = plans.first { it.name == "Lunes!" }
        assertEquals(2, lunes.activities.size)
        val firstAct = lunes.activities[0] as WorkoutPlanActivity.StrengthActivity
        assertEquals(2, firstAct.sets.size)
        assertEquals(70.0, firstAct.sets[0].weightKg)
        assertEquals(10, firstAct.sets[0].reps)
        assertEquals(123_456L, lunes.updatedAtUtcEpochMillis)
    }

    @Test
    fun `computeImportStageFraction clamps monotonically across edge cases`() {
        assertEquals(0.82f, computeImportStageFraction(processed = 0, total = 0, 0.15f, 0.82f), 0.0001f)
        assertEquals(0.15f, computeImportStageFraction(processed = -5, total = 10, 0.15f, 0.82f), 0.0001f)
        assertEquals(0.485f, computeImportStageFraction(processed = 5, total = 10, 0.15f, 0.82f), 0.0001f)
        assertEquals(0.82f, computeImportStageFraction(processed = 10, total = 10, 0.15f, 0.82f), 0.0001f)
        assertEquals(0.82f, computeImportStageFraction(processed = 99, total = 10, 0.15f, 0.82f), 0.0001f)

        val progress = ExternalImportProgress(stageLabel = "Importando...", processedItems = 3, totalItems = 10)
        assertEquals("Hevy", progress.sourceLabel)
        assertNull(progress.fraction)
        assertEquals(3, progress.processedItems)
        assertEquals(10, progress.totalItems)
    }

    @Test
    fun `classifier prioritizes multi-word rules over generic muscle tokens`() {
        val sample =
            listOf(
                ParsedHevyWorkoutRow(
                    title = "Espalda",
                    startTimeMillis = 0L,
                    endTimeMillis = 1000L,
                    description = "",
                    exerciseTitle = "Jalón al pecho agarre cerrado",
                    setIndex = 0,
                    setType = StrengthSetType.NORMAL,
                    weightKg = 50.0,
                    reps = 10,
                    distanceKm = null,
                    durationSeconds = null,
                    rpe = null,
                ),
            )
        val lat = HevyExerciseClassifier.resolveOrCreateExercise("Jalón al pecho agarre cerrado", sample, emptyList())
        val squat = HevyExerciseClassifier.resolveOrCreateExercise("Sentadilla libre", sample, emptyList())
        val deadlift = HevyExerciseClassifier.resolveOrCreateExercise("Peso muerto rumano", sample, emptyList())

        assertEquals(MuscleGroup.LATS, lat.primaryMuscle)
        assertEquals(MuscleGroup.QUADRICEPS, squat.primaryMuscle)
        assertEquals(MuscleGroup.HAMSTRINGS, deadlift.primaryMuscle)
    }
}
