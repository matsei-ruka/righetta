package dev.ruka.keyline.domain.news

data class Article(
    val title: String,
    val link: String,
    val source: String,
    val publishedMillis: Long,
    val imageUrl: String? = null,
)

object FeedParser {
    fun parse(xml: String, nowMillis: Long = System.currentTimeMillis(), limit: Int = 40): List<Article> {
        val blocks = BLOCK.findAll(xml).map { it.groupValues[2] }.toList()
        return blocks.mapNotNull { block -> article(block, nowMillis) }
            .distinctBy { it.link }
            .take(limit.coerceAtLeast(1))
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
        val published = text(block, "pubDate")
            ?: text(block, "updated")
            ?: text(block, "published")
            ?: text(block, "dc:date")
        val image = imageUrl(block)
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

    private fun imageUrl(block: String): String? {
        val found = mutableListOf<Pair<String, Int>>()
        MEDIA.findAll(block).forEach { match ->
            val attrs = match.groupValues[2]
            val url = attrValue(attrs, "url") ?: return@forEach
            val width = attrValue(attrs, "width")?.toIntOrNull() ?: 0
            found += unescape(url) to width
        }
        IMG.findAll(unescape(block)).forEach { match ->
            found += unescape(match.groupValues[1]) to 0
        }
        val https = found.filter { it.first.startsWith("https://") }
        if (https.isEmpty()) return null
        val widest = https.maxOf { it.second }
        return if (widest > 0) https.last { it.second == widest }.first else https.last().first
    }

    private fun attrValue(attrs: String, name: String): String? {
        val match = Regex("(?is)\\b$name\\s*=\\s*['\"]([^'\"]+)['\"]").find(attrs) ?: return null
        return match.groupValues[1].trim().ifBlank { null }
    }

    private fun unescape(value: String): String {
        val named = value
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
        return ENTITY.replace(named) { match ->
            val body = match.groupValues[1]
            val code = if (body[0] == 'x' || body[0] == 'X') body.drop(1).toInt(16) else body.toInt()
            if (code in 0..0x10FFFF) String(Character.toChars(code)) else match.value
        }
    }

    private fun parseTime(raw: String?, nowMillis: Long): Long {
        if (raw.isNullOrBlank()) return 0L
        val text = raw.trim()
        val patterns = listOf(
            "EEE, d MMM yyyy HH:mm:ss Z",
            "EEE, d MMM yyyy HH:mm:ss z",
            "EEE, d MMM yyyy HH:mm Z",
            "EEE, d MMM yyyy HH:mm z",
            "yyyy-MM-dd'T'HH:mm:ssX",
            "yyyy-MM-dd'T'HH:mm:ss.SSSX",
        )
        for (pattern in patterns) {
            val parsed = runCatching {
                java.time.ZonedDateTime.parse(
                    text,
                    java.time.format.DateTimeFormatter.ofPattern(pattern, java.util.Locale.US),
                ).toInstant().toEpochMilli()
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return runCatching { java.time.Instant.parse(text).toEpochMilli() }.getOrDefault(0L)
    }

    private val BLOCK = Regex("(?is)<(item|entry)\\b[^>]*>(.*?)</\\1>")
    private val MEDIA = Regex("(?is)<(media:content|media:thumbnail|enclosure)\\b([^>]*)/?>")
    private val IMG = Regex("(?is)<img\\b[^>]*\\bsrc\\s*=\\s*['\"]([^'\"]+)['\"]")
    private val ENTITY = Regex("&#(x[0-9A-Fa-f]+|\\d+);")
}

fun Article.ago(nowMillis: Long): String {
    if (publishedMillis <= 0L) return ""
    val delta = (nowMillis - publishedMillis).coerceAtLeast(0L)
    val minutes = delta / 60_000L
    return when {
        minutes < 1 -> "now"
        minutes < 60 -> "${minutes}m"
        minutes < 60 * 24 -> "${minutes / 60}h"
        else -> "${minutes / (60 * 24)}d"
    }
}
