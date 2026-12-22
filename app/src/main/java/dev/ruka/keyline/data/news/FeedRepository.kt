package dev.ruka.keyline.data.news

import android.content.Context
import dev.ruka.keyline.domain.news.Article
import dev.ruka.keyline.domain.news.FeedCatalog
import dev.ruka.keyline.domain.news.FeedCategory
import dev.ruka.keyline.domain.news.FeedParser
import dev.ruka.keyline.domain.news.FeedSource
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

class FeedRepository(context: Context, private val loader: FeedLoader = FeedLoader(FeedHttp)) {
    private val file = File(context.filesDir, "feeds-cache.json")

    /** Last good stories, however old. Shown at once while a new fetch runs. */
    fun cached(): List<Article> = read()?.articles.orEmpty()

    fun isFresh(): Boolean {
        val cached = read() ?: return false
        return cached.articles.isNotEmpty() && System.currentTimeMillis() - cached.fetchedAt < MAX_AGE
    }

    fun targets(disabledIds: Set<String>, customUrls: List<String>, topics: List<String>): List<FeedSource> = buildList {
        addAll(FeedCatalog.enabled(disabledIds))
        customUrls.mapNotNull { FeedParser.httpsFeed(it) }.forEach { url ->
            add(FeedSource(url, url.substringAfter("://").substringBefore("/"), FeedCategory.World, url))
        }
        topics.forEach { topic ->
            val url = FeedParser.googleTopicUrl(topic) ?: return@forEach
            add(FeedSource(url, topic, FeedCategory.Italy, url))
        }
    }.distinctBy { it.url }

    /** Fetches every enabled feed. Keeps the old cache when nothing new arrives. */
    suspend fun load(
        disabledIds: Set<String>,
        customUrls: List<String>,
        topics: List<String>,
        onProgress: (FeedProgress) -> Unit = {},
    ): FeedProgress {
        val result = loader.load(targets(disabledIds, customUrls, topics), onProgress)
        if (result.articles.isNotEmpty()) write(result.articles)
        return result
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

    private data class Cached(val fetchedAt: Long, val articles: List<Article>)

    companion object {
        private const val MAX_AGE = 20L * 60L * 1000L
        private const val CACHE_VERSION = 3
    }
}
