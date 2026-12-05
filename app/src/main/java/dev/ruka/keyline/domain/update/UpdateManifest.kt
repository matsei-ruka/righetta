package dev.ruka.keyline.domain.update

/**
 * One published build, as described by `update.json` on the public repo.
 * [apkUrl] is https only. [sha256] is 64 hex characters.
 */
data class UpdateManifest(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val sha256: String,
    val minSdk: Int,
    val releaseNotes: String,
    val mandatory: Boolean = false,
)

sealed interface UpdateDecision {
    data object None : UpdateDecision
    data object Skipped : UpdateDecision
    data class Available(val manifest: UpdateManifest) : UpdateDecision
}

object UpdateOffer {
    fun decide(
        manifest: UpdateManifest,
        installedVersionCode: Int,
        deviceSdk: Int,
        skippedVersionCode: Int,
    ): UpdateDecision {
        if (manifest.versionCode <= installedVersionCode) return UpdateDecision.None
        if (deviceSdk < manifest.minSdk) return UpdateDecision.None
        if (!manifest.mandatory && manifest.versionCode == skippedVersionCode) return UpdateDecision.Skipped
        return UpdateDecision.Available(manifest)
    }
}

object UpdateManifestJson {
    fun parse(text: String): UpdateManifest? {
        val values = FlatJson.parse(text) ?: return null
        val versionCode = values.int("versionCode") ?: return null
        val versionName = values.string("versionName") ?: return null
        val apkUrl = values.string("apkUrl") ?: return null
        val sha256 = values.string("sha256") ?: return null
        val minSdk = values.int("minSdk") ?: return null
        val notes = values.string("releaseNotes").orEmpty()
        val mandatory = values.bool("mandatory") ?: false
        if (versionCode <= 0 || minSdk <= 0 || versionName.isBlank()) return null
        if (UpdateUrls.httpsOrNull(apkUrl) == null) return null
        if (!sha256.matches(SHA256)) return null
        return UpdateManifest(
            versionCode = versionCode,
            versionName = versionName,
            apkUrl = apkUrl,
            sha256 = sha256,
            minSdk = minSdk,
            releaseNotes = notes,
            mandatory = mandatory,
        )
    }

    fun encode(manifest: UpdateManifest): String = buildString {
        append("{\n")
        field("versionCode", manifest.versionCode.toString(), last = false)
        field("versionName", quote(manifest.versionName), last = false)
        field("apkUrl", quote(manifest.apkUrl), last = false)
        field("sha256", quote(manifest.sha256), last = false)
        field("minSdk", manifest.minSdk.toString(), last = false)
        field("releaseNotes", quote(manifest.releaseNotes), last = false)
        field("mandatory", if (manifest.mandatory) "true" else "false", last = true)
        append("}\n")
    }

    private fun StringBuilder.field(name: String, raw: String, last: Boolean) {
        append("  ").append(quote(name)).append(": ").append(raw)
        if (!last) append(",")
        append("\n")
    }

    private val SHA256 = Regex("^[0-9a-fA-F]{64}$")
}

private fun quote(value: String): String = buildString {
    append('"')
    value.forEach { char ->
        when (char) {
            '\\' -> append("\\\\")
            '"' -> append("\\\"")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> append(char)
        }
    }
    append('"')
}
