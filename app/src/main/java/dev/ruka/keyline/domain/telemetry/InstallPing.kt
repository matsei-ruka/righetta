package dev.ruka.keyline.domain.telemetry

/**
 * One anonymous install report. The id is a random UUID stored on the device.
 * It is not an Android ID, an IMEI, or an account.
 */
data class InstallPing(
    val event: String,
    val installId: String,
    val versionName: String,
    val versionCode: Int,
    val previousVersionCode: Int?,
    val manufacturer: String,
    val model: String,
    val sdkInt: Int,
    val locale: String,
    val timezone: String,
    val simCountry: String,
    val networkCountry: String,
)

object InstallPingLogic {
    const val INSTALL = "install"
    const val UPDATE = "update"

    val fields = listOf(
        "event",
        "installId",
        "versionName",
        "versionCode",
        "previousVersionCode",
        "manufacturer",
        "model",
        "sdkInt",
        "locale",
        "timezone",
        "simCountry",
        "networkCountry",
    )

    sealed interface Decision {
        data object Skip : Decision
        data class Send(val event: String, val previousVersionCode: Int?) : Decision
    }

    /**
     * One report per versionCode, and only when the owner left the toggle on
     * and this build was given a token. A missing stored version is a fresh install.
     */
    fun isEmulator(fingerprint: String, model: String, hardware: String): Boolean {
        val print = fingerprint.lowercase()
        val device = model.lowercase()
        val chip = hardware.lowercase()
        return print.startsWith("generic") ||
            print.contains("emulator") ||
            device.startsWith("sdk_gphone") ||
            chip == "goldfish" ||
            chip == "ranchu"
    }

    fun decide(
        enabled: Boolean,
        tokenPresent: Boolean,
        reportedVersionCode: Int?,
        currentVersionCode: Int,
        emulator: Boolean = false,
    ): Decision {
        if (emulator || !enabled || !tokenPresent) return Decision.Skip
        if (reportedVersionCode == null) return Decision.Send(INSTALL, null)
        if (reportedVersionCode == currentVersionCode) return Decision.Skip
        return Decision.Send(UPDATE, reportedVersionCode)
    }

    fun body(ping: InstallPing): String = buildString {
        append('{')
        field("event", quote(ping.event), last = false)
        field("installId", quote(ping.installId), last = false)
        field("versionName", quote(ping.versionName), last = false)
        field("versionCode", ping.versionCode.toString(), last = false)
        field("previousVersionCode", ping.previousVersionCode?.toString() ?: "null", last = false)
        field("manufacturer", quote(ping.manufacturer), last = false)
        field("model", quote(ping.model), last = false)
        field("sdkInt", ping.sdkInt.toString(), last = false)
        field("locale", quote(ping.locale), last = false)
        field("timezone", quote(ping.timezone), last = false)
        field("simCountry", quote(ping.simCountry), last = false)
        field("networkCountry", quote(ping.networkCountry), last = true)
        append('}')
    }

    private fun StringBuilder.field(name: String, raw: String, last: Boolean) {
        append('"').append(name).append('"').append(':').append(raw)
        if (!last) append(',')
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
                else -> if (char.code < 0x20) append("\\u%04x".format(char.code)) else append(char)
            }
        }
        append('"')
    }
}
