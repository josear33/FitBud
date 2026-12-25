package com.fitbud.core.data.export

import com.fitbud.core.data.db.WorkoutSessionEntity
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

data class TcxTrackpointSample(
    val utcMillis: Long,
    val distanceMeters: Double,
    val heartRateBpm: Int? = null,
    val watts: Double? = null,
    val cadenceSpm: Int? = null,
)

/**
 * Pure JVM Garmin TCX 2.0 XML exporter for rowing and cardio workouts (`SPEC-0004` / `TASK-0006`).
 * Produces valid chronological UTC trackpoints without PII.
 */
object TcxWorkoutExporter {
    private const val MILLIS_PER_SECOND = 1000.0
    private val ISO_UTC: DateTimeFormatter = DateTimeFormatter.ISO_INSTANT

    fun exportToXml(
        session: WorkoutSessionEntity,
        trackpoints: List<TcxTrackpointSample> = emptyList(),
    ): String {
        val startIso = ISO_UTC.format(Instant.ofEpochMilli(session.startedAtUtcMillis))
        val durationSec = (session.activeDurationMillis / MILLIS_PER_SECOND).coerceAtLeast(0.0)
        val sortedPoints = trackpoints.sortedBy { it.utcMillis }

        return buildString {
            appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
            appendLine(
                """<TrainingCenterDatabase xmlns="http://www.garmin.com/xmlschemas/TrainingCenterDatabase/v2">""",
            )
            appendLine("  <Activities>")
            appendLine("""    <Activity Sport="Other">""")
            appendLine("      <Id>$startIso</Id>")
            appendLine("""      <Lap StartTime="$startIso">""")
            appendLine("        <TotalTimeSeconds>${String.format(Locale.US, "%.1f", durationSec)}</TotalTimeSeconds>")
            val distanceText = String.format(Locale.US, "%.1f", session.totalDistanceMeters)
            appendLine("        <DistanceMeters>$distanceText</DistanceMeters>")
            appendLine("        <Calories>${session.totalEnergyKcal.roundToInt()}</Calories>")
            session.averageHeartRateBpm?.let { avgHr ->
                appendLine("        <AverageHeartRateBpm><Value>$avgHr</Value></AverageHeartRateBpm>")
            }
            session.maxHeartRateBpm?.let { maxHr ->
                appendLine("        <MaximumHeartRateBpm><Value>$maxHr</Value></MaximumHeartRateBpm>")
            }
            appendLine("        <Intensity>Active</Intensity>")
            appendLine("        <TriggerMethod>Manual</TriggerMethod>")
            appendTrackpoints(sortedPoints)
            appendLine("      </Lap>")
            appendLine("    </Activity>")
            appendLine("  </Activities>")
            appendLine("</TrainingCenterDatabase>")
        }
    }

    private fun StringBuilder.appendTrackpoints(points: List<TcxTrackpointSample>) {
        if (points.isEmpty()) return
        appendLine("        <Track>")
        points.forEach { pt ->
            val timeIso = ISO_UTC.format(Instant.ofEpochMilli(pt.utcMillis))
            appendLine("          <Trackpoint>")
            appendLine("            <Time>$timeIso</Time>")
            val pointDistance = String.format(Locale.US, "%.2f", pt.distanceMeters)
            appendLine("            <DistanceMeters>$pointDistance</DistanceMeters>")
            pt.heartRateBpm?.let { hr ->
                appendLine("            <HeartRateBpm><Value>$hr</Value></HeartRateBpm>")
            }
            pt.cadenceSpm?.let { cad ->
                appendLine("            <Cadence>$cad</Cadence>")
            }
            appendLine("          </Trackpoint>")
        }
        appendLine("        </Track>")
    }
}
