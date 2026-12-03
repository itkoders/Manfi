package com.example.domain.portal

import java.security.MessageDigest
import java.util.Locale
import kotlin.random.Random

data class PortalCredentials(
    val login: String,
    val code: String,
    val portalKey: String
)

object PortalCredentialsGenerator {

    fun generateForStudent(
        fullName: String,
        saltSeed: Int = Random.nextInt(100, 999)
    ): PortalCredentials {
        val parts = extractNameParts(fullName)
        val first = parts.getOrNull(0).orEmpty().ifBlank { "oquvchi" }
        val last = parts.getOrNull(1).orEmpty()

        val rawBase = if (last.isNotBlank()) "${first}.${last}" else first
        val trimmedBase = rawBase.take(24).trimEnd('.')
        val suffix = saltSeed.coerceIn(100, 999)
        val login = "$trimmedBase.$suffix"

        val initial1 = first.firstOrNull()?.uppercaseChar() ?: 'O'
        val initial2 = last.firstOrNull()?.uppercaseChar()
            ?: first.drop(1).firstOrNull()?.uppercaseChar()
            ?: 'Q'
        val digits = Random.nextInt(1000, 10000)
        val code = "$initial1$initial2-$digits"

        return PortalCredentials(
            login = login,
            code = code,
            portalKey = computePortalKey(login, code)
        )
    }

    fun generateForTeacher(
        fullName: String,
        saltSeed: Int = Random.nextInt(100, 999)
    ): PortalCredentials {
        val parts = extractNameParts(fullName)
        val first = parts.getOrNull(0).orEmpty().ifBlank { "ustoz" }
        val last = parts.getOrNull(1).orEmpty()

        val rawBase = if (last.isNotBlank()) "ustoz.${first}.${last}" else "ustoz.$first"
        val trimmedBase = rawBase.take(26).trimEnd('.')
        val suffix = saltSeed.coerceIn(100, 999)
        val login = "$trimmedBase.$suffix"

        val initial1 = first.firstOrNull()?.uppercaseChar() ?: 'U'
        val initial2 = last.firstOrNull()?.uppercaseChar()
            ?: first.drop(1).firstOrNull()?.uppercaseChar()
            ?: 'S'
        val digits = Random.nextInt(1000, 10000)
        val code = "$initial1$initial2-$digits"

        return PortalCredentials(
            login = login,
            code = code,
            portalKey = computePortalKey(login, code)
        )
    }

    fun normalizeLogin(login: String): String =
        login.trim().lowercase(Locale.US).replace(Regex("\\s+"), "")

    fun normalizeCode(code: String): String =
        code.trim().uppercase(Locale.US).replace(Regex("\\s+"), "")

    fun computePortalKey(login: String, code: String): String {
        val normalized = "${normalizeLogin(login)}:${normalizeCode(code)}"
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { byte -> "%02x".format(byte) }
    }

    fun normalizeAdminCode(code: String): String =
        code.trim().replace(Regex("\\s+"), "")

    fun isValidAdminCode(code: String): Boolean =
        normalizeAdminCode(code).length >= 4

    fun computeAdminKey(code: String): String {
        val normalized = "admin_access:${normalizeAdminCode(code)}"
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { byte -> "%02x".format(byte) }
    }

    private fun extractNameParts(fullName: String): List<String> {
        val cleaned = fullName
            .trim()
            .replace("o'", "o", ignoreCase = true)
            .replace("o‘", "o", ignoreCase = true)
            .replace("o’", "o", ignoreCase = true)
            .replace("o`", "o", ignoreCase = true)
            .replace("g'", "g", ignoreCase = true)
            .replace("g‘", "g", ignoreCase = true)
            .replace("g’", "g", ignoreCase = true)
            .replace("g`", "g", ignoreCase = true)
            .replace("'", "")
            .replace("’", "")
            .replace("‘", "")
            .replace("`", "")
            .replace("ʻ", "")
            .replace("ʼ", "")
            .lowercase(Locale.US)

        return cleaned.split(Regex("\\s+"))
            .map { part -> part.replace(Regex("[^a-z0-9]"), "") }
            .filter { it.isNotBlank() }
    }
}
