package dev.ruka.keyline.domain.update

import java.net.URI
import java.security.MessageDigest

object UpdateUrls {
    fun httpsOrNull(raw: String): String? {
        val trimmed = raw.trim()
        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return null
        }
        if (!uri.scheme.equals("https", ignoreCase = true)) return null
        if (uri.host.isNullOrBlank()) return null
        if (uri.userInfo != null) return null
        return trimmed
    }
}

object Checksums {
    fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).toHex()

    fun matches(actual: String, expected: String): Boolean =
        actual.equals(expected.trim(), ignoreCase = true)

    private fun ByteArray.toHex(): String = joinToString("") { byte -> "%02x".format(byte) }
}

/**
 * Package name, the SHA-256 of the certificates that signed this APK,
 * and the v3 rotation history from oldest to newest when the platform reports one.
 */
data class SigningIdentity(
    val packageName: String,
    val certificateSha256: Set<String>,
    val certificateHistory: List<String> = emptyList(),
)

object ApkIdentity {
    fun sameInstall(installed: SigningIdentity, candidate: SigningIdentity): Boolean {
        if (installed.packageName != candidate.packageName) return false
        val left = installed.certificateSha256.map { it.lowercase() }.toSet()
        val right = candidate.certificateSha256.map { it.lowercase() }.toSet()
        return left.isNotEmpty() && left == right
    }

    /**
     * A rotated release is trusted when the installed certificate appears in the
     * candidate's verified signing history and the candidate's current certificate
     * is in that same history. An unchanged certificate still matches on its own.
     */
    fun acceptsUpdate(installed: SigningIdentity, candidate: SigningIdentity): Boolean {
        if (sameInstall(installed, candidate)) return true
        if (installed.packageName != candidate.packageName) return false
        val installedNow = installed.certificateSha256.map { it.lowercase() }.toSet()
        val candidateNow = candidate.certificateSha256.map { it.lowercase() }.toSet()
        if (installedNow.isEmpty() || candidateNow.isEmpty()) return false
        val history = candidate.certificateHistory.map { it.lowercase() }
        if (history.isEmpty()) return false
        if (history.last() !in candidateNow) return false
        if (!candidateNow.all { it in history }) return false
        return installedNow.all { it in history }
    }
}
