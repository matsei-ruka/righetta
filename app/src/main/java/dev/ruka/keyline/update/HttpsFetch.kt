package dev.ruka.keyline.update

import dev.ruka.keyline.domain.update.UpdateUrls
import java.io.File
import java.net.HttpURLConnection
import java.net.URI

/**
 * The only HTTP client in Righetta. It refuses anything that is not https,
 * including redirects.
 */
internal object HttpsFetch {
    fun bytes(url: String, maxBytes: Long): ByteArray {
        val buffer = ByteArray(8192)
        var total = 0
        val out = java.io.ByteArrayOutputStream()
        transfer(url) { input ->
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > maxBytes) error("response is larger than $maxBytes bytes")
                out.write(buffer, 0, read)
            }
        }
        return out.toByteArray()
    }

    fun file(url: String, dest: File, maxBytes: Long) {
        val buffer = ByteArray(8192)
        var total = 0L
        dest.outputStream().use { out ->
            transfer(url) { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > maxBytes) error("download is larger than $maxBytes bytes")
                    out.write(buffer, 0, read)
                }
            }
        }
    }

    private fun transfer(url: String, body: (java.io.InputStream) -> Unit) {
        var current = UpdateUrls.httpsOrNull(url) ?: error("refusing non-https url")
        repeat(MAX_REDIRECTS) { _ ->
            val connection = (URI(current).toURL().openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 60_000
                setRequestProperty("Accept", "*/*")
                setRequestProperty("User-Agent", "Righetta")
            }
            try {
                val code = connection.responseCode
                if (code in 300..399) {
                    val location = connection.getHeaderField("Location") ?: error("redirect without a location")
                    val resolved = if (location.startsWith("https://") || location.startsWith("http://")) {
                        location
                    } else {
                        URI(current).resolve(location).toString()
                    }
                    current = UpdateUrls.httpsOrNull(resolved) ?: error("refusing non-https redirect")
                    return@repeat
                }
                if (code !in 200..299) error("http $code")
                connection.inputStream.use(body)
                return
            } finally {
                connection.disconnect()
            }
        }
        error("too many redirects")
    }

    private const val MAX_REDIRECTS = 5
}
