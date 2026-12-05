package dev.ruka.keyline.domain.news

data class Article(
    val title: String,
    val link: String,
    val source: String,
    val publishedMillis: Long,
    val imageUrl: String? = null,
)

object FeedParser {
    fun parse(xml: String, nowMillis: Long = System.currentTimeMillis()): List<Article> {
        val blocks = BLOCK.findAll(xml).map { it.groupValues[2] }.toList()
        return blocks.mapNotNull { block -> article(block, nowMillis) }
            .distinctBy { it.link }
            .take(40)
    }

    fun googleTopicUrl(topic: String): String? {
        val query = topic.trim()
        if (query.isEmpty()) return null
        val encoded = query.map { char ->
            if (char.isLetterOrDigit()) char.toString() else "%${char.code.toString(16).uppercase().padStart(2, '0')}"
        }.joinToString("")
        return "https://news.google.com/rss/search?q=$encoded&hl=it&gl=IT&ceid=IT:it"
    }

    fun httpsFeed(raw: String): String? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("https://")) return null
        if (trimmed.contains(' ') || trimmed.contains('\n')) return null
        return trimmed
    }

    private fun article(block: String, nowMillis: Long): Article? {
        val title = text(block, "title")?.let(::unescape).orEmpty()
        if (title.isBlank()) return null
        val link = attr(block, "link", "href")
            ?: text(block, "link")
            ?: text(block, "id")
            ?: return null
        if (!link.startsWith("https://") && !link.startsWith("http://")) return null
        val source = text(block, "source")?.let(::unescape)
            ?: attr(block, "source", "url")?.substringAfter("//")?.substringBefore("/")
            ?: ""
        val published = text(block, "pubDate") ?: text(block, "updated") ?: text(block, "published")
        val image = attr(block, "enclosure", "url")
            ?: attr(block, "media:content", "url")
            ?: attr(block, "media:thumbnail", "url")
        return Article(
            title = title,
            link = link,
            source = source.ifBlank { "News" },
            publishedMillis = parseTime(published, nowMillis),
            imageUrl = image?.takeIf { it.startsWith("https://") },
        )
    }

    private fun text(block: String, tag: String): String? {
        val match = Regex("(?is)<$tag\\b[^>]*>(?:<!\\[CDATA\\[)?(.*?)(?:]]>)?</$tag>").find(block) ?: return null
        return match.groupValues[1].trim().ifBlank { null }
    }

    private fun attr(block: String, tag: String, name: String): String? {
        val match = Regex("(?is)<$tag\\b[^>]*\\b$name\\s*=\\s*['\"]([^'\"]+)['\"]").find(block) ?: return null
        return match.groupValues[1].trim().ifBlank { null }
    }

    private fun unescape(value: String): String = value
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")

    private fun parseTime(raw: String?, nowMillis: Long): Long {
        if (raw.isNullOrBlank()) return nowMillis
        val patterns = listOf(
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "yyyy-MM-dd'T'HH:mm:ssX",
            "yyyy-MM-dd'T'HH:mm:ss.SSSX",
        )
        for (pattern in patterns) {
            val parsed = runCatching {
                java.time.ZonedDateTime.parse(
                    raw,
                    java.time.format.DateTimeFormatter.ofPattern(pattern, java.util.Locale.US),
                ).toInstant().toEpochMilli()
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return runCatching { java.time.Instant.parse(raw).toEpochMilli() }.getOrDefault(nowMillis)
    }

    private val BLOCK = Regex("(?is)<(item|entry)\\b[^>]*>(.*?)</\\1>")
}

fun Article.ago(nowMillis: Long): String {
    val delta = (nowMillis - publishedMillis).coerceAtLeast(0L)
    val minutes = delta / 60_000L
    return when {
        minutes < 1 -> "now"
        minutes < 60 -> "${minutes}m"
        minutes < 60 * 24 -> "${minutes / 60}h"
        else -> "${minutes / (60 * 24)}d"
    }
}
