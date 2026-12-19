package com.fitbud.core.data.google

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.Base64

/**
 * Pure JVM helper resolving Google account display names from Credential Manager fields
 * and optional JWT ID token claims without logging secrets or tokens.
 */
object GoogleProfileNameResolver {
    private const val JWT_PARTS_MIN = 2
    private val json = Json { ignoreUnknownKeys = true }

    fun resolveDisplayName(
        displayName: String?,
        givenName: String?,
        familyName: String?,
        idToken: String?,
        email: String,
    ): String {
        val direct = displayName?.trim()?.takeIf { it.isNotEmpty() }
        val combined =
            listOfNotNull(
                givenName?.trim()?.takeIf { it.isNotEmpty() },
                familyName?.trim()?.takeIf { it.isNotEmpty() },
            ).joinToString(" ").takeIf { it.isNotEmpty() }
        val fromJwt = extractNameFromJwt(idToken)
        val fallback = email.substringBefore('@').trim().ifBlank { email.trim() }
        return direct ?: combined ?: fromJwt ?: fallback
    }

    fun extractNameFromJwt(idToken: String?): String? {
        val parts = idToken?.takeIf { it.isNotBlank() }?.split('.')
        return if (parts == null || parts.size < JWT_PARTS_MIN) {
            null
        } else {
            runCatching {
                val payloadBytes = Base64.getUrlDecoder().decode(parts[1])
                val payloadJson = json.parseToJsonElement(payloadBytes.toString(Charsets.UTF_8)).jsonObject
                val directName = payloadJson["name"]?.jsonPrimitive?.content?.trim()
                if (!directName.isNullOrEmpty()) {
                    directName
                } else {
                    val given = payloadJson["given_name"]?.jsonPrimitive?.content?.trim()
                    val family = payloadJson["family_name"]?.jsonPrimitive?.content?.trim()
                    listOfNotNull(given?.takeIf { it.isNotEmpty() }, family?.takeIf { it.isNotEmpty() })
                        .joinToString(" ")
                        .takeIf { it.isNotEmpty() }
                }
            }.getOrNull()
        }
    }
}
