package com.fitbud.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

class DomainBuildSmokeTest {
    @Test
    fun `domain spec version matches ratified specification`() {
        assertEquals("1.0.0", FitBudDomain.DOMAIN_SPEC_VERSION)
    }

    @Test
    fun `verification fixtures directory is reachable from domain tests`() {
        val fixturesDirPath = System.getProperty("fitbud.fixtures.dir")
        val fixturesDir = File(fixturesDirPath)
        assertTrue(fixturesDir.exists() && fixturesDir.isDirectory)

        val requiredFixtures =
            listOf(
                "ble-ftms/ftms-vectors.json",
                "proform-sport-rl/proform-sport-rl-vectors.json",
                "wearos-pixel-watch/wearos-vectors.json",
                "domain-strength-and-courses/strength-and-courses-vectors.json",
            )
        requiredFixtures.forEach { relativePath ->
            assertTrue(File(fixturesDir, relativePath).isFile, "Missing fixture: $relativePath")
        }
    }
}
