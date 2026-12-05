package dev.ruka.keyline.domain.news

/**
 * Newest first, with a cap so one outlet cannot fill the list, and near-duplicate
 * titles kept once (the newer copy).
 */
object FeedMix {
    fun select(articles: List<Article>, perSource: Int = 3, limit: Int = 36): List<Article> {
        if (perSource <= 0 || limit <= 0) return emptyList()
        val used = mutableMapOf<String, Int>()
        val kept = mutableListOf<String>()
        val out = mutableListOf<Article>()
        for (article in articles.sortedByDescending { it.publishedMillis }) {
            if (out.any { it.link == article.link }) continue
            val source = article.source.lowercase()
            if ((used[source] ?: 0) >= perSource) continue
            val title = normalize(article.title)
            if (title.isEmpty() || kept.any { similar(it, title) }) continue
            kept += title
            used[source] = (used[source] ?: 0) + 1
            out += article
            if (out.size >= limit) break
        }
        return out
    }

    private fun normalize(title: String): String =
        title.lowercase()
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun similar(left: String, right: String): Boolean {
        if (left == right) return true
        val a = left.split(' ').filter { it.isNotBlank() }
        val b = right.split(' ').filter { it.isNotBlank() }
        if (a.isEmpty() || b.isEmpty()) return false
        val inter = a.toSet().intersect(b.toSet()).size
        val union = a.toSet().union(b.toSet()).size
        if (union > 0 && inter.toFloat() / union >= 0.8f) return true
        val (shorter, longer) = if (a.size <= b.size) a to b else b to a
        return shorter.size >= 5 && longer.containsAll(shorter)
    }
}
