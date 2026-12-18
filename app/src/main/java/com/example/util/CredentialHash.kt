package com.example.util

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Locale

object CredentialHash {
    private const val DOMAIN_PREFIX = "lantera_mekarsari_invite_v1:"

    private val RT_CODE_REGEX = Regex("^rw(\\d{1,2})[-_/]?rt(\\d{1,2})$")
    private val RW_CODE_REGEX = Regex("^rw(\\d{1,2})$")

    /**
     * Normalizes usernames so territory code variants like "RW 25", "RW25", "RW 8",
     * "RW08-RT05", and "rw8-rt5" resolve to the same canonical lowercase token.
     */
    fun normalizeUsername(raw: String): String {
        val compact = raw.trim().replace(Regex("\\s+"), "").lowercase(Locale.ROOT)
        val rtMatch = RT_CODE_REGEX.matchEntire(compact)
        if (rtMatch != null) {
            val rwNum = rtMatch.groupValues[1].toIntOrNull()
            val rtNum = rtMatch.groupValues[2].toIntOrNull()
            if (rwNum != null && rtNum != null) {
                return String.format(Locale.ROOT, "rw%02d-rt%02d", rwNum, rtNum)
            }
        }
        val rwMatch = RW_CODE_REGEX.matchEntire(compact)
        if (rwMatch != null) {
            val rwNum = rwMatch.groupValues[1].toIntOrNull()
            if (rwNum != null) {
                return String.format(Locale.ROOT, "rw%02d", rwNum)
            }
        }
        return compact
    }

    fun matchesOfficialCode(input: String, kodeWilayah: String): Boolean =
        normalizeUsername(input) == normalizeUsername(kodeWilayah)

    /**
     * Produces a deterministic 64-character lowercase hex SHA-256 digest used as the
     * non-listable Firestore document ID in /officialInvites/{inviteId} so plaintext
     * passwords are never stored in Firestore or logged.
     */
    fun computeInviteId(username: String, password: String): String {
        val normalizedUser = normalizeUsername(username)
        val normalizedPass = password.trim()
        val material = "$DOMAIN_PREFIX$normalizedUser:$normalizedPass"
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(material.toByteArray(StandardCharsets.UTF_8))
        return buildString(digest.size * 2) {
            for (b in digest) {
                append(String.format(Locale.ROOT, "%02x", b))
            }
        }
    }
}
