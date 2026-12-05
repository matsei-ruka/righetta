package dev.ruka.keyline.data.news

import android.content.Context
import dev.ruka.keyline.domain.news.Article
import dev.ruka.keyline.domain.news.FeedCatalog
import dev.ruka.keyline.domain.news.FeedCategory
import dev.ruka.keyline.domain.news.FeedMix
import dev.ruka.keyline.domain.news.FeedParser
import dev.ruka.keyline.domain.news.FeedSource
import dev.ruka.keyline.update.HttpsFetch
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

class FeedRepository(context: Context) {
    private val file = File(context.filesDir, "feeds-cache.json")

    fun load(disabledIds: Set<String>, customUrls: List<String>, topics: List<String>, force: Boolean): FeedSnapshot {
        val cached = read()
        val fresh = cached != null && System.currentTimeMillis() - cached.fetchedAt < MAX_AGE
        if (!force && fresh) return FeedSnapshot(cached!!.articles, offline = false)
        val targets = buildList {
            addAll(FeedCatalog.enabled(disabledIds))
            customUrls.mapNotNull { FeedParser.httpsFeed(it) }.forEach { url ->
                add(FeedSource(url, url.substringAfter("://").substringBefore("/"), FeedCategory.World, url))
            }
            topics.forEach { topic ->
                val url = FeedParser.googleTopicUrl(topic) ?: return@forEach
                add(FeedSource(url, topic, FeedCategory.Italy, url))
            }
        }.distinctBy { it.url }
        if (targets.isEmpty()) return FeedSnapshot(emptyList(), offline = false)
        val articles = mutableListOf<Article>()
        var failed = false
        for (source in targets) {
            val body = fetch(source.url)
            if (body == null) {
                failed = true
                continue
            }
            articles += FeedParser.parse(body, limit = 8).map { it.copy(source = source.name) }
        }
        val merged = FeedMix.select(articles)
        if (merged.isEmpty() && cached != null) return FeedSnapshot(cached.articles, offline = true)
        if (merged.isNotEmpty()) write(merged)
        return FeedSnapshot(merged, offline = failed && merged.isEmpty())
    }

    private fun fetch(url: String): String? {
        var lastStatus: String? = null
        for (agent in AGENTS) {
            val result = runCatching {
                HttpsFetch.bytes(url, 700L * 1024L, agent, 12_000, 20_000).toString(Charsets.UTF_8)
            }
            result.getOrNull()?.let { return it }
            lastStatus = result.exceptionOrNull()?.message
            if (lastStatus?.contains("http 403") != true && lastStatus?.contains("http 401") != true) return null
        }
        return null
    }

    private fun read(): Cached? = try {
        if (!file.exists()) null
        else {
            val json = JSONObject(file.readText())
            if (json.optInt("version") != CACHE_VERSION) return null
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
        file.writeText(
            JSONObject()
                .put("version", CACHE_VERSION)
                .put("fetchedAt", System.currentTimeMillis())
                .put("articles", array)
                .toString(),
        )
    }

    data class FeedSnapshot(val articles: List<Article>, val offline: Boolean)

    private data class Cached(val fetchedAt: Long, val articles: List<Article>)

    companion object {
        private const val MAX_AGE = 30L * 60L * 1000L
        private const val CACHE_VERSION = 3
        private val AGENTS = listOf(
            "Righetta/0.6.2 (+https://github.com/matsei-ruka/righetta)",
            "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36",
        )
    }
}
