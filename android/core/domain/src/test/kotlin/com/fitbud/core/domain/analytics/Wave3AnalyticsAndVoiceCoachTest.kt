package com.fitbud.core.domain.analytics

import com.fitbud.core.domain.audio.AudioCoachVoicePersona
import com.fitbud.core.domain.audio.AudioCueCatalog
import com.fitbud.core.domain.audio.AudioCueType
import com.fitbud.core.domain.audio.StrengthRestCueEngine
import com.fitbud.core.domain.audio.acousticProfile
import com.fitbud.core.domain.model.BodyMeasurements
import com.fitbud.core.domain.model.UserPhysiologyProfile
import com.fitbud.core.domain.strength.EquipmentType
import com.fitbud.core.domain.strength.ExerciseDefinition
import com.fitbud.core.domain.strength.ExerciseTrackingType
import com.fitbud.core.domain.strength.MuscleGroup
import com.fitbud.core.domain.strength.RestTimerKind
import com.fitbud.core.domain.strength.StrengthSetType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class Wave3AnalyticsAndVoiceCoachTest {
    @Test
    fun `muscle heatmap weights primary 1 and secondary 05 excluding warmup`() {
        val now = 1_750_000_000_000L
        val hourMs = 3_600_000L
        val bench =
            ExerciseDefinition(
                exerciseId = "ex_bench",
                name = "Bench Press",
                primaryMuscle = MuscleGroup.CHEST,
                secondaryMuscles = setOf(MuscleGroup.TRICEPS, MuscleGroup.SHOULDERS),
                equipment = EquipmentType.BARBELL,
                trackingType = ExerciseTrackingType.WEIGHT_REPS,
                isCustom = false,
            )
        val row =
            ExerciseDefinition(
                exerciseId = "ex_row",
                name = "Barbell Row",
                primaryMuscle = MuscleGroup.UPPER_BACK,
                secondaryMuscles = setOf(MuscleGroup.BICEPS),
                equipment = EquipmentType.BARBELL,
                trackingType = ExerciseTrackingType.WEIGHT_REPS,
                isCustom = false,
            )
        val samples =
            listOf(
                CompletedSetMuscleSample("ex_bench", StrengthSetType.WARMUP, true, now - 10 * hourMs),
                CompletedSetMuscleSample("ex_bench", StrengthSetType.WARMUP, true, now - 10 * hourMs),
                CompletedSetMuscleSample("ex_bench", StrengthSetType.NORMAL, true, now - 10 * hourMs),
                CompletedSetMuscleSample("ex_bench", StrengthSetType.NORMAL, true, now - 10 * hourMs),
                CompletedSetMuscleSample("ex_bench", StrengthSetType.NORMAL, true, now - 10 * hourMs),
                CompletedSetMuscleSample("ex_row", StrengthSetType.NORMAL, true, now - 36 * hourMs),
            )
        val snap = MuscleHeatmapEngine.compute(samples, mapOf("ex_bench" to bench, "ex_row" to row), now)

        assertEquals(3.0, snap.weightedSetsByMuscle[MuscleGroup.CHEST])
        assertEquals(1.5, snap.weightedSetsByMuscle[MuscleGroup.TRICEPS])
        assertEquals(1.5, snap.weightedSetsByMuscle[MuscleGroup.SHOULDERS])
        assertEquals(MuscleFatigueLevel.FATIGUED, snap.fatigueByMuscle[MuscleGroup.CHEST])
        assertEquals(MuscleFatigueLevel.RECOVERING, snap.fatigueByMuscle[MuscleGroup.UPPER_BACK])
        assertEquals(MuscleFatigueLevel.FRESH, snap.fatigueByMuscle[MuscleGroup.QUADRICEPS])
        assertTrue(snap.pushSets > snap.pullSets)
        assertNotNull(snap.imbalanceMessage)
    }

    @Test
    fun `readiness local baseline matches READINESS-LOCAL-01 without health connect`() {
        val snap =
            ReadinessEngine.calculate(
                ReadinessInputs(
                    acuteLoad7d = 420.0,
                    chronicLoad28d = 400.0,
                ),
            )
        assertEquals(1.05, snap.acwr)
        assertEquals(ReadinessLevel.OPTIMAL, snap.recoveryLevel)
        assertTrue(snap.score in 75..100)
        assertFalse(snap.hasHealthConnectInputs)

        val zeroSnap = ReadinessEngine.calculate(ReadinessInputs(Double.NaN, Double.NEGATIVE_INFINITY))
        assertTrue(zeroSnap.score in 0..100)
        assertTrue(zeroSnap.acwr.isFinite())
    }

    @Test
    fun `readiness drops when acute load spikes and vitals indicate fatigue`() {
        val snap =
            ReadinessEngine.calculate(
                ReadinessInputs(
                    acuteLoad7d = 850.0,
                    chronicLoad28d = 400.0,
                    restingHeartRateBpm = 70,
                    baselineRestingHrBpm = 58,
                    hrvRmssdMillis = 20.0,
                    sleepDurationMinutes = 300,
                ),
            )
        assertEquals(ReadinessLevel.LOW, snap.recoveryLevel)
        assertTrue(snap.score < 50)
        assertTrue(snap.hasHealthConnectInputs)
    }

    @Test
    fun `strength rest cue engine emits upbeat countdowns without forbidden phrases`() {
        assertEquals("Tres", StrengthRestCueEngine.cueForRunningSecond(3, RestTimerKind.BETWEEN_SETS)?.spokenText)
        assertEquals("Dos", StrengthRestCueEngine.cueForRunningSecond(2, RestTimerKind.BETWEEN_SETS)?.spokenText)
        assertEquals("Uno", StrengthRestCueEngine.cueForRunningSecond(1, RestTimerKind.BETWEEN_EXERCISES)?.spokenText)
        assertNull(StrengthRestCueEngine.cueForRunningSecond(4, RestTimerKind.BETWEEN_SETS))

        val setFinish = StrengthRestCueEngine.cueForRestFinished(RestTimerKind.BETWEEN_SETS, 0)
        val exFinish = StrengthRestCueEngine.cueForRestFinished(RestTimerKind.BETWEEN_EXERCISES, 0)
        assertEquals(AudioCueType.REST_FINISHED, setFinish.type)
        assertEquals(AudioCueType.REST_FINISHED, exFinish.type)
        assertTrue(setFinish.spokenText != exFinish.spokenText)

        StrengthRestCueEngine.allMotivationalPhrases().forEach { phrase ->
            assertFalse(phrase.contains("hit me", ignoreCase = true))
        }
    }

    @Test
    fun `voice personas expose distinct upbeat acoustic profiles`() {
        val profiles = AudioCoachVoicePersona.entries.map { it to it.acousticProfile(energetic = true) }
        assertEquals(4, profiles.size)
        profiles.forEach { (persona, profile) ->
            assertTrue(profile.speechRate >= 1.04f, "Expected upbeat rate for $persona")
            assertNotNull(StrengthRestCueEngine.previewCue(persona).spokenText)
        }
        assertTrue(AudioCoachVoicePersona.HUMANOID_ROBOT.acousticProfile(true).roboticHarmonics)
        assertFalse(AudioCoachVoicePersona.FEMALE.acousticProfile(true).roboticHarmonics)
        assertTrue(
            AudioCoachVoicePersona.FEMALE.acousticProfile(true).pitch >
                AudioCoachVoicePersona.MALE.acousticProfile(true).pitch,
        )
    }

    @Test
    fun `health profile hydrator fills blanks and prioritizes fresh live watch hr`() {
        val base =
            UserPhysiologyProfile(
                weightKg = null,
                heightCm = 178.0,
                restingHeartRateBpm = null,
                bodyMeasurements = BodyMeasurements(bodyFatPercent = null),
            )
        val merged =
            HealthProfileHydrator.mergeProfileWithHealthSnapshot(
                profile = base,
                snapshot =
                    HealthSnapshotFields(
                        weightKg = 78.5,
                        heightCm = 180.0,
                        bodyFatPercent = 16.2,
                        restingHeartRateBpm = 56,
                    ),
                overwriteExisting = false,
            )
        assertEquals(78.5, merged.weightKg)
        assertEquals(178.0, merged.heightCm)
        assertEquals(16.2, merged.bodyMeasurements.bodyFatPercent)
        assertEquals(56, merged.restingHeartRateBpm)

        val now = 1_750_000_000_000L
        val fresh = HealthProfileHydrator.resolveEffectiveHeartRate(72, now - 30_000L, 64, now)
        assertEquals(72, fresh.bpm)
        assertTrue(fresh.isLiveFromWatch)

        val stale = HealthProfileHydrator.resolveEffectiveHeartRate(80, now - 180_000L, 62, now)
        assertEquals(62, stale.bpm)
        assertFalse(stale.isLiveFromWatch)
    }

    @Test
    fun `audio cue catalog resolves all canonical clips and keeps human pitches natural`() {
        AudioCoachVoicePersona.entries.forEach { persona ->
            val folder = AudioCueCatalog.assetFolderFor(persona)
            assertTrue(folder.isNotBlank())
            val phrases = AudioCueCatalog.allCanonicalPhrasesFor(persona)
            assertEquals(17, phrases.size)
            phrases.forEach { (expectedKey, spoken) ->
                assertEquals(expectedKey, AudioCueCatalog.resolveClipKey(spoken))
            }
        }
        assertEquals(1.02f, AudioCoachVoicePersona.FEMALE.acousticProfile(true).pitch)
        assertEquals(0.98f, AudioCoachVoicePersona.MALE.acousticProfile(true).pitch)
        assertEquals(1.00f, AudioCoachVoicePersona.GENDER_NEUTRAL.acousticProfile(true).pitch)
        assertEquals(0.72f, AudioCoachVoicePersona.HUMANOID_ROBOT.acousticProfile(true).pitch)
    }
}
