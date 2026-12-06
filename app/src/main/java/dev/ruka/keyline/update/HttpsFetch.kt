package dev.ruka.keyline.update

import dev.ruka.keyline.domain.update.UpdateUrls
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * The only HTTP client in Righetta. It refuses anything that is not https.
 * Redirects are followed by hand so each host can be logged, and so a long
 * release-asset URL is not rejected by a strict URI parser.
 */
internal object HttpsFetch {
    const val BROWSER_AGENT =
        "Mozilla/5.0 (Linux; Android 15; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    fun bytes(
        url: String,
        maxBytes: Long,
        userAgent: String = BROWSER_AGENT,
        connectTimeoutMs: Int = 20_000,
        readTimeoutMs: Int = 30_000,
        step: String = "fetch",
    ): ByteArray {
        val buffer = ByteArray(8192)
        var total = 0
        val out = java.io.ByteArrayOutputStream()
        transfer(url, userAgent, connectTimeoutMs, readTimeoutMs, step, null) { input ->
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > maxBytes) error("response is larger than $maxBytes bytes")
                out.write(buffer, 0, read)
            }
        }
        UpdateLog.line(step, "body $total bytes")
        return out.toByteArray()
    }

    fun file(
        url: String,
        dest: File,
        maxBytes: Long,
        step: String = "download",
        onProgress: (Long, Long) -> Unit = { _, _ -> },
    ) {
        val buffer = ByteArray(16384)
        var total = 0L
        var length = -1L
        dest.outputStream().use { out ->
            transfer(url, BROWSER_AGENT, 20_000, 120_000, step, { length = it }) { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > maxBytes) error("download is larger than $maxBytes bytes")
                    out.write(buffer, 0, read)
                    onProgress(total, length)
                }
            }
        }
        UpdateLog.line(step, "saved $total bytes")
    }

    private fun transfer(
        url: String,
        userAgent: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
        step: String,
        onLength: ((Long) -> Unit)?,
        body: (InputStream) -> Unit,
    ) {
        var current = UpdateUrls.httpsOrNull(url) ?: error("refusing non-https url")
        UpdateLog.line(step, "GET ${UpdateLog.safeUrl(current)}")
        repeat(MAX_REDIRECTS) { hop ->
            val connection = open(current).apply {
                instanceFollowRedirects = false
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                setRequestProperty("Accept", "*/*")
                setRequestProperty("User-Agent", userAgent)
            }
            try {
                val code = connection.responseCode
                val host = UpdateUrls.hostOf(current) ?: "?"
                UpdateLog.line(step, "HTTP $code from $host (hop $hop)")
                if (code in 300..399) {
                    val location = connection.getHeaderField("Location") ?: error("redirect without a location")
                    val resolved = resolve(current, location)
                    val next = UpdateUrls.httpsOrNull(resolved) ?: error("refusing non-https redirect")
                    if (!UpdateUrls.allowedDownloadHost(UpdateUrls.hostOf(next).orEmpty())) {
                        error("redirect host is not allowed")
                    }
                    UpdateLog.line(step, "redirect ${UpdateUrls.hostOf(next)} ${UpdateLog.safeUrl(next).length} chars")
                    current = next
                    return@repeat
                }
                if (code !in 200..299) error("http $code")
                val contentLength = connection.contentLengthLong
                if (contentLength > 0) onLength?.invoke(contentLength)
                connection.inputStream.use(body)
                return
            } finally {
                connection.disconnect()
            }
        }
        error("too many redirects")
    }

    private fun open(url: String): HttpURLConnection {
        return URL(url).openConnection() as HttpURLConnection
    }

    private fun resolve(base: String, location: String): String {
        val trimmed = location.trim()
        if (trimmed.startsWith("https://") || trimmed.startsWith("http://")) return trimmed
        val root = base.substringBefore('?').substringBefore('#')
        if (trimmed.startsWith("/")) {
            val scheme = base.substringBefore("://")
            val host = root.substringAfter("://").substringBefore('/')
            return "$scheme://$host$trimmed"
        }
        val slash = root.lastIndexOf('/')
        val prefix = if (slash >= 0) root.substring(0, slash + 1) else root
        return prefix + trimmed
    }

    private const val MAX_REDIRECTS = 8
}
