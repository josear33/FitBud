package com.fitbud.core.domain.rowing

enum class GhostPacerMode {
    OFF,
    PERSONAL_BEST,
    LAST_SESSION,
    TARGET_PACE_500M,
}

data class GhostReferencePoint(
    val elapsedSeconds: Double,
    val distanceMeters: Double,
)

data class GhostPacerConfig(
    val mode: GhostPacerMode = GhostPacerMode.OFF,
    val targetPaceSecPer500m: Double? = null,
)

data class GhostPacerState(
    val ghostDistanceMeters: Double,
    val deltaMeters: Double,
    val isAhead: Boolean,
)

/**
 * Pure JVM engine computing virtual Ghost Pacer position and live delta against the athlete.
 */
object GhostPacerEngine {
    private const val SPLIT_DISTANCE_METERS = 500.0

    fun evaluate(
        config: GhostPacerConfig,
        elapsedSeconds: Double,
        athleteDistanceMeters: Double,
        referenceCurve: List<GhostReferencePoint> = emptyList(),
    ): GhostPacerState? {
        val safeElapsed = elapsedSeconds.coerceAtLeast(0.0)
        val safeAthlete = athleteDistanceMeters.coerceAtLeast(0.0)
        val ghostDistance =
            when (config.mode) {
                GhostPacerMode.OFF -> null
                GhostPacerMode.TARGET_PACE_500M -> {
                    val pace = config.targetPaceSecPer500m
                    if (pace != null && pace > 0.0) (SPLIT_DISTANCE_METERS / pace) * safeElapsed else null
                }
                GhostPacerMode.PERSONAL_BEST,
                GhostPacerMode.LAST_SESSION,
                -> interpolateCurve(referenceCurve, safeElapsed)
            }
        return ghostDistance?.let { ghost ->
            val delta = safeAthlete - ghost
            GhostPacerState(
                ghostDistanceMeters = ghost,
                deltaMeters = delta,
                isAhead = delta >= 0.0,
            )
        }
    }

    private fun interpolateCurve(
        points: List<GhostReferencePoint>,
        elapsedSeconds: Double,
    ): Double? {
        if (points.isEmpty()) return null
        val sorted = points.sortedBy { it.elapsedSeconds }
        val first = sorted.first()
        val last = sorted.last()
        return when {
            elapsedSeconds <= first.elapsedSeconds -> first.distanceMeters
            elapsedSeconds >= last.elapsedSeconds -> last.distanceMeters
            else -> {
                val upperIdx = sorted.indexOfFirst { it.elapsedSeconds >= elapsedSeconds }
                val prev = sorted[upperIdx - 1]
                val next = sorted[upperIdx]
                val span = (next.elapsedSeconds - prev.elapsedSeconds).coerceAtLeast(MIN_SPAN)
                val fraction = ((elapsedSeconds - prev.elapsedSeconds) / span).coerceIn(0.0, 1.0)
                prev.distanceMeters + (next.distanceMeters - prev.distanceMeters) * fraction
            }
        }
    }

    private const val MIN_SPAN = 1e-6
}
