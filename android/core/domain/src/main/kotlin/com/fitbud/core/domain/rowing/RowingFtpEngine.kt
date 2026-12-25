package com.fitbud.core.domain.rowing

enum class RowingPowerZone {
    P1,
    P2,
    P3,
    P4,
    P5,
}

data class RowingFtpProfile(
    val ftpWatts: Double,
    val measuredAtUtcMillis: Long? = null,
    val sourceLabel: String = "manual",
)

/**
 * Pure JVM rowing power calibration engine implementing P1-P5 FTP zones and
 * standard 2000m / Ramp test FTP estimators (`DOM-0003` / `SPEC-0002`).
 */
object RowingFtpEngine {
    private const val P1_MAX_FRACTION = 0.55
    private const val P2_MAX_FRACTION = 0.75
    private const val P3_MAX_FRACTION = 0.90
    private const val P4_MAX_FRACTION = 1.05
    private const val TEST_2000M_FACTOR = 0.95
    private const val RAMP_TEST_FACTOR = 0.75
    const val DEFAULT_FTP_WATTS = 200.0

    fun zoneForWatts(
        watts: Double,
        ftpWatts: Double,
    ): RowingPowerZone {
        val safeFtp = ftpWatts.takeIf { it.isFinite() && it > 0.0 } ?: DEFAULT_FTP_WATTS
        val ratio = (watts.coerceAtLeast(0.0)) / safeFtp
        return when {
            ratio < P1_MAX_FRACTION -> RowingPowerZone.P1
            ratio < P2_MAX_FRACTION -> RowingPowerZone.P2
            ratio < P3_MAX_FRACTION -> RowingPowerZone.P3
            ratio < P4_MAX_FRACTION -> RowingPowerZone.P4
            else -> RowingPowerZone.P5
        }
    }

    fun estimateFtpFrom2000m(averageWatts: Double): Double = (averageWatts.coerceAtLeast(0.0)) * TEST_2000M_FACTOR

    fun estimateFtpFromRamp(peakOneMinuteWatts: Double): Double =
        (peakOneMinuteWatts.coerceAtLeast(0.0)) * RAMP_TEST_FACTOR
}
