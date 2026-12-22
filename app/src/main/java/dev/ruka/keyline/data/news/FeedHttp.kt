package dev.ruka.keyline.data.news

import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

sealed interface FetchOutcome {
    data class Body(val text: String) : FetchOutcome
    data class Failure(val reason: String) : FetchOutcome
}

fun interface FeedFetcher {
    fun fetch(url: String): FetchOutcome
}

/**
 * One https GET for a news feed. Short timeouts, so one slow outlet cannot hold the rest.
 * Redirects to any https host are followed, because outlets move their feeds between hosts
 * and CDNs. A body that is cut at [MAX_BYTES] is parsed as far as it goes.
 */
object FeedHttp : FeedFetcher {
    private const val CONNECT_MS = 8_000
    private const val READ_MS = 10_000
    const val MAX_BYTES = 1_500_000
    private const val MAX_REDIRECTS = 5

    private val AGENTS = listOf(
        "Mozilla/5.0 (Linux; Android 15; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36",
        "Righetta/0.7 (+https://github.com/matsei-ruka/righetta)",
    )

    override fun fetch(url: String): FetchOutcome {
        var last = "no answer"
        for (agent in AGENTS) {
            when (val outcome = once(url, agent)) {
                is FetchOutcome.Body -> return outcome
                is FetchOutcome.Failure -> {
                    last = outcome.reason
                    // Only a refusal is worth a second try with another identity.
                    if (!last.startsWith("http 403") && !last.startsWith("http 401") && !last.startsWith("http 406")) {
                        return outcome
                    }
                }
            }
        }
        return FetchOutcome.Failure(last)
    }

    private fun once(start: String, agent: String): FetchOutcome {
        var current = start
        if (!current.startsWith("https://")) return FetchOutcome.Failure("not https")
        try {
            repeat(MAX_REDIRECTS + 1) {
                val connection = URL(current).openConnection() as HttpURLConnection
                connection.instanceFollowRedirects = false
                connection.connectTimeout = CONNECT_MS
                connection.readTimeout = READ_MS
                connection.setRequestProperty("User-Agent", agent)
                connection.setRequestProperty(
                    "Accept",
                    "application/rss+xml, application/atom+xml, application/xml;q=0.9, text/xml;q=0.8, */*;q=0.5",
                )
                try {
                    val code = connection.responseCode
                    if (code in 300..399) {
                        val location = connection.getHeaderField("Location") ?: return FetchOutcome.Failure("redirect without location")
                        val next = resolve(current, location)
                        if (!next.startsWith("https://")) return FetchOutcome.Failure("redirect to non-https")
                        current = next
                        return@repeat
                    }
                    if (code !in 200..299) return FetchOutcome.Failure("http $code")
                    val bytes = readCapped(connection.inputStream)
                    val text = decode(bytes, connection.contentType)
                    return if (looksLikeFeed(text)) FetchOutcome.Body(text) else FetchOutcome.Failure("not a feed")
                } finally {
                    connection.disconnect()
                }
            }
            return FetchOutcome.Failure("too many redirects")
        } catch (error: Throwable) {
            return FetchOutcome.Failure(error.javaClass.simpleName + (error.message?.let { ": " + it.take(80) } ?: ""))
        }
    }

    private fun readCapped(input: java.io.InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        input.use {
            while (out.size() < MAX_BYTES) {
                val read = it.read(buffer, 0, minOf(buffer.size, MAX_BYTES - out.size()))
                if (read < 0) break
                out.write(buffer, 0, read)
            }
        }
        return out.toByteArray()
    }

    internal fun decode(bytes: ByteArray, contentType: String?): String {
        val header = contentType?.substringAfter("charset=", "")?.substringBefore(';')?.trim('"', ' ').orEmpty()
        val head = String(bytes, 0, minOf(bytes.size, 200), Charsets.ISO_8859_1)
        val declared = Regex("encoding=[\"']([A-Za-z0-9_\\-]+)[\"']").find(head)?.groupValues?.get(1).orEmpty()
        val name = header.ifEmpty { declared }.ifEmpty { "UTF-8" }
        val charset = runCatching { charset(name) }.getOrDefault(Charsets.UTF_8)
        return String(bytes, charset)
    }

    internal fun looksLikeFeed(text: String): Boolean {
        val head = text.take(MAX_BYTES)
        return head.contains("<item", ignoreCase = true) || head.contains("<entry", ignoreCase = true)
    }

    internal fun resolve(base: String, location: String): String {
        val trimmed = location.trim()
        if (trimmed.startsWith("https://") || trimmed.startsWith("http://")) return trimmed
        val scheme = base.substringBefore("://")
        val rest = base.substringAfter("://").substringBefore('?').substringBefore('#')
        val host = rest.substringBefore('/')
        if (trimmed.startsWith("//")) return "$scheme:$trimmed"
        if (trimmed.startsWith("/")) return "$scheme://$host$trimmed"
        val path = rest.substringAfter('/', "")
        val dir = if (path.contains('/')) path.substringBeforeLast('/') + "/" else ""
        return "$scheme://$host/$dir$trimmed"
    }
}
