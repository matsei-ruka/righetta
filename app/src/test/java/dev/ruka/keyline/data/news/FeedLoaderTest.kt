package dev.ruka.keyline.data.news

import dev.ruka.keyline.domain.news.FeedCategory
import dev.ruka.keyline.domain.news.FeedSource
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedLoaderTest {
    private fun rss(vararg titles: String): String = buildString {
        append("<rss><channel>")
        titles.forEachIndexed { i, title ->
            append("<item><title>").append(title).append("</title>")
            append("<link>https://example.com/").append(title.replace(' ', '-')).append("</link>")
            append("<pubDate>Sat, 05 Dec 2026 1").append(i).append(":00:00 GMT</pubDate></item>")
        }
        append("</channel></rss>")
    }

    private fun source(id: String) = FeedSource(id, id.uppercase(), FeedCategory.World, "https://$id.example/feed")

    private fun loader(fetcher: FeedFetcher) = FeedLoader(fetcher, parallelism = 4, dispatcher = Dispatchers.Unconfined)

    @Test
    fun mergesEveryFeedAndNamesTheSource() = runBlocking {
        val bodies = mapOf(
            "https://a.example/feed" to rss("Alpha one", "Alpha two"),
            "https://b.example/feed" to rss("Bravo one"),
        )
        val result = loader { url -> FetchOutcome.Body(bodies.getValue(url)) }.load(listOf(source("a"), source("b")))
        assertEquals(3, result.articles.size)
        assertEquals(setOf("A", "B"), result.articles.map { it.source }.toSet())
        assertEquals(0, result.failed)
        assertTrue(result.finished)
        assertFalse(result.unreachable)
    }

    @Test
    fun oneDeadFeedDoesNotHideTheOthers() = runBlocking {
        val result = loader { url ->
            if (url.contains("//dead.")) FetchOutcome.Failure("http 503") else FetchOutcome.Body(rss("Still here"))
        }.load(listOf(source("dead"), source("live")))
        assertEquals(1, result.articles.size)
        assertEquals(1, result.failed)
        assertFalse(result.unreachable)
    }

    @Test
    fun allFeedsFailingIsReportedAsUnreachable() = runBlocking {
        val result = loader { FetchOutcome.Failure("UnknownHostException") }.load(listOf(source("a"), source("b")))
        assertTrue(result.articles.isEmpty())
        assertEquals(2, result.failed)
        assertTrue(result.unreachable)
    }

    @Test
    fun aBodyWithNoStoriesCountsAsFailed() = runBlocking {
        val result = loader { FetchOutcome.Body("<rss><channel></channel></rss>") }.load(listOf(source("a")))
        assertEquals(1, result.failed)
        assertTrue(result.unreachable)
    }

    @Test
    fun reportsProgressAfterEachFeedSoStoriesShowEarly() = runBlocking {
        val seen = mutableListOf<FeedProgress>()
        val sources = listOf(source("a"), source("b"), source("c"))
        loader { FetchOutcome.Body(rss("Story " + it.substringAfter("//").substringBefore("."))) }
            .load(sources) { seen += it }
        assertEquals(3, seen.size)
        assertEquals(listOf(1, 2, 3), seen.map { it.done }.sorted())
        assertTrue(seen.first().articles.isNotEmpty())
        assertTrue(seen.last().finished)
    }

    @Test
    fun noTargetsIsAnEmptyFinishedResult() = runBlocking {
        val result = loader { error("never called") }.load(emptyList())
        assertTrue(result.articles.isEmpty())
        assertEquals(0, result.total)
        assertFalse(result.unreachable)
    }

    @Test
    fun neverRunsMoreFetchesAtOnceThanTheLimit() = runBlocking {
        val running = AtomicInteger()
        val peak = AtomicInteger()
        val seen = ConcurrentHashMap.newKeySet<String>()
        val sources = (1..12).map { source("s$it") }
        FeedLoader(
            { url ->
                val now = running.incrementAndGet()
                peak.accumulateAndGet(now) { a, b -> maxOf(a, b) }
                Thread.sleep(15)
                running.decrementAndGet()
                seen += url
                FetchOutcome.Body(rss("From " + url.substringAfter("//").substringBefore(".")))
            },
            parallelism = 3,
            dispatcher = Dispatchers.IO,
        ).load(sources)
        assertEquals(12, seen.size)
        assertTrue("peak was " + peak.get(), peak.get() in 1..3)
    }
}
