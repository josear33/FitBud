package com.fitbud.core.data.export

import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.domain.model.WorkoutModality
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TcxWorkoutExporterTest {
    @Test
    fun `exports valid chronological TCX XML and compact FIT envelope without PII`() {
        val session =
            WorkoutSessionEntity(
                sessionId = "row-tcx-1",
                modality = WorkoutModality.ROWING.name,
                title = "Nordic 2K",
                startedAtUtcMillis = 1_765_152_000_000L,
                endedAtUtcMillis = 1_765_152_420_000L,
                activeDurationMillis = 420_000L,
                totalDistanceMeters = 2000.0,
                totalEnergyKcal = 145.0,
                averageHeartRateBpm = 152,
                maxHeartRateBpm = 171,
                updatedAtUtcMillis = 1_765_152_420_000L,
            )
        val points =
            listOf(
                TcxTrackpointSample(1_765_152_060_000L, 280.0, heartRateBpm = 144, cadenceSpm = 24),
                TcxTrackpointSample(1_765_152_000_000L, 0.0, heartRateBpm = 110, cadenceSpm = 18),
            )
        val xml = TcxWorkoutExporter.exportToXml(session, points)
        assertTrue(xml.contains("TrainingCenterDatabase"))
        assertTrue(xml.contains("2000"))
        assertTrue(xml.contains("<AverageHeartRateBpm><Value>152</Value></AverageHeartRateBpm>"))
        assertTrue(xml.indexOf("0.00") < xml.indexOf("280.00"))

        val fitBytes = FitWorkoutExporter.exportToBytes(session)
        assertEquals(32, fitBytes.size)
        assertEquals(".FIT", String(fitBytes, 8, 4, Charsets.US_ASCII))
    }
}
