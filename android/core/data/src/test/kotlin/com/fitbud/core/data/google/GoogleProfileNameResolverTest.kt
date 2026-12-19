package com.fitbud.core.data.google

import com.fitbud.core.data.preferences.decodeAudioCoachPrefs
import com.fitbud.core.data.preferences.encodePrefsJson
import com.fitbud.core.domain.audio.AudioCoachPreferences
import com.fitbud.core.domain.audio.AudioCoachVoicePersona
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.Base64

class GoogleProfileNameResolverTest {
    @Test
    fun `resolve display name prioritizes direct then given family then jwt then email`() {
        assertEquals(
            "Carlos Ruiz",
            GoogleProfileNameResolver.resolveDisplayName(
                displayName = "Carlos Ruiz",
                givenName = "Carlos",
                familyName = "Ruiz",
                idToken = null,
                email = "carlos@example.com",
            ),
        )
        assertEquals(
            "Lucía Mendoza",
            GoogleProfileNameResolver.resolveDisplayName(
                displayName = null,
                givenName = "Lucía",
                familyName = "Mendoza",
                idToken = null,
                email = "lucia@example.com",
            ),
        )
        val payload = Base64.getUrlEncoder().withoutPadding().encodeToString("""{"name":"Ana López"}""".toByteArray())
        val fakeJwt = "header.$payload.signature"
        assertEquals(
            "Ana López",
            GoogleProfileNameResolver.resolveDisplayName(
                displayName = null,
                givenName = null,
                familyName = null,
                idToken = fakeJwt,
                email = "ana.lopez@example.com",
            ),
        )
        assertEquals(
            "jorge.perez",
            GoogleProfileNameResolver.resolveDisplayName(
                displayName = null,
                givenName = null,
                familyName = null,
                idToken = null,
                email = "jorge.perez@example.com",
            ),
        )
    }

    @Test
    fun `audio coach preferences round trip preserves voice persona and energetic tone`() {
        AudioCoachVoicePersona.entries.forEach { persona ->
            val original =
                AudioCoachPreferences(
                    enableBeeps = true,
                    enableVoiceTts = true,
                    enableHaptics = false,
                    duckMusic = true,
                    voicePersona = persona,
                    energeticTone = true,
                )
            val decoded = decodeAudioCoachPrefs(original.encodePrefsJson())
            assertEquals(original, decoded)
        }
        val legacy = decodeAudioCoachPrefs("""{"enableBeeps":true,"enableVoiceTts":false}""")
        assertEquals(AudioCoachVoicePersona.FEMALE, legacy.voicePersona)
        assertEquals(true, legacy.energeticTone)
    }
}
