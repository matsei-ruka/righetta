package dev.ruka.keyline.data.news

import android.content.Context
import dev.ruka.keyline.domain.news.Article
import dev.ruka.keyline.domain.news.FeedParser
import dev.ruka.keyline.update.HttpsFetch
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

class FeedRepository(context: Context) {
    private val file = File(context.filesDir, "feeds-cache.json")

    fun load(urls: List<String>, topics: List<String>, force: Boolean): FeedSnapshot {
        val cached = read()
        val fresh = cached != null && System.currentTimeMillis() - cached.fetchedAt < MAX_AGE
        if (!force && fresh) return FeedSnapshot(cached!!.articles, offline = false)
        val targets = buildList {
            addAll(urls.filter { FeedParser.httpsFeed(it) != null })
            if (isEmpty()) add(DEFAULT)
            topics.mapNotNull { FeedParser.googleTopicUrl(it) }.forEach { add(it) }
        }
        val articles = mutableListOf<Article>()
        var failed = false
        for (url in targets.distinct()) {
            try {
                val body = HttpsFetch.bytes(url, 512L * 1024L).toString(Charsets.UTF_8)
                articles += FeedParser.parse(body)
            } catch (_: Throwable) {
                failed = true
            }
        }
        val merged = articles.distinctBy { it.link }.sortedByDescending { it.publishedMillis }.take(40)
        if (merged.isEmpty() && cached != null) return FeedSnapshot(cached.articles, offline = true)
        if (merged.isNotEmpty()) write(merged)
        return FeedSnapshot(merged, offline = failed && merged.isEmpty())
    }

    private fun read(): Cached? = try {
        if (!file.exists()) null
        else {
            val json = JSONObject(file.readText())
            val items = json.getJSONArray("articles")
            val articles = buildList {
                for (i in 0 until items.length()) {
                    val item = items.getJSONObject(i)
                    add(
                        Article(
                            title = item.getString("title"),
                            link = item.getString("link"),
                            source = item.optString("source"),
                            publishedMillis = item.optLong("published"),
                            imageUrl = item.optString("image").ifBlank { null },
                        ),
                    )
                }
            }
            Cached(json.optLong("fetchedAt"), articles)
        }
    } catch (_: Throwable) {
        null
    }

    private fun write(articles: List<Article>) {
        val array = JSONArray()
        articles.forEach { article ->
            array.put(
                JSONObject()
                    .put("title", article.title)
                    .put("link", article.link)
                    .put("source", article.source)
                    .put("published", article.publishedMillis)
                    .put("image", article.imageUrl.orEmpty()),
            )
        }
        file.writeText(JSONObject().put("fetchedAt", System.currentTimeMillis()).put("articles", array).toString())
    }

    data class FeedSnapshot(val articles: List<Article>, val offline: Boolean)

    private data class Cached(val fetchedAt: Long, val articles: List<Article>)

    companion object {
        const val DEFAULT = "https://news.google.com/rss?hl=it&gl=IT&ceid=IT:it"
        private const val MAX_AGE = 30L * 60L * 1000L
    }
}
