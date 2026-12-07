package dev.ruka.keyline.update

import dev.ruka.keyline.domain.update.UpdateManifest
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class UpdateStatus {
    Idle,
    Checking,
    Downloading,
    NeedPermission,
    UpToDate,
    ChecksumMismatch,
    NotKeyline,
    Failed,
}

/** Process-wide offer so a background check and the open activity share one prompt. */
object UpdateBus {
    private val _offer = MutableStateFlow<UpdateManifest?>(null)
    val offer: StateFlow<UpdateManifest?> = _offer.asStateFlow()

    private val _status = MutableStateFlow(UpdateStatus.Idle)
    val status: StateFlow<UpdateStatus> = _status.asStateFlow()

    fun offer(manifest: UpdateManifest?) {
        _offer.value = manifest
    }

    fun status(status: UpdateStatus) {
        _status.value = status
    }
}

object AppVisibility {
    val resumed = AtomicBoolean(false)
}

/** Plain-text update trace. Query strings are stripped so signed URLs are not stored. */
object UpdateLog {
    private val _lines = MutableStateFlow<List<String>>(emptyList())
    val lines: StateFlow<List<String>> = _lines.asStateFlow()

    fun clear() {
        synchronized(this) {
            _lines.value = _lines.value.filter { it.contains("  wallpaper  ") }
        }
    }

    fun line(step: String, message: String) {
        val row = "${stamp()}  $step  $message"
        synchronized(this) {
            _lines.value = (_lines.value + row).takeLast(400)
        }
    }

    fun error(step: String, error: Throwable) {
        val detail = error.message?.take(300)?.let { " $it" }.orEmpty()
        line(step, "ERROR ${error.javaClass.simpleName}$detail")
    }

    fun text(): String = _lines.value.joinToString("\n")

    fun persist(context: android.content.Context) {
        val body = synchronized(this) { text() }
        runCatching {
            logFile(context).writeText(body)
        }
    }

    fun load(context: android.content.Context) {
        val stored = runCatching { logFile(context).readText() }.getOrNull().orEmpty()
        _lines.value = if (stored.isBlank()) emptyList() else stored.lines().takeLast(400)
    }

    fun safeUrl(url: String): String {
        val cut = url.indexOf('?')
        return if (cut >= 0) url.substring(0, cut) + "?…" else url
    }

    private fun logFile(context: android.content.Context) = java.io.File(context.filesDir, "update-log.txt")

    private fun stamp(): String {
        val now = java.time.LocalTime.now()
        return "%02d:%02d:%02d".format(now.hour, now.minute, now.second)
    }
}
