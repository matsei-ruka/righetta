package dev.ruka.keyline.domain.news

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedMixTest {
    @Test
    fun capsEachSourceAndDropsANearDuplicateTitle() {
        val articles = listOf(
            article("One outlet leads the day", "A", 5),
            article("One outlet leads the day!", "B", 4),
            article("Second from A", "A", 3),
            article("Third from A", "A", 2),
            article("Fourth from A", "A", 1),
            article("Only from B", "B", 6),
        )
        val mixed = FeedMix.select(articles, perSource = 2, limit = 10)
        assertEquals(listOf("Only from B", "One outlet leads the day", "Second from A"), mixed.map { it.title })
        assertTrue(mixed.count { it.source == "A" } <= 2)
        assertEquals(16, FeedCatalog.sources.size)
        assertTrue(FeedCatalog.sources.all { it.url.startsWith("https://") })
        assertEquals(FeedCatalog.sources.size, FeedCatalog.sources.map { it.id }.distinct().size)
    }

    private fun article(title: String, source: String, age: Int) = Article(
        title = title,
        link = "https://example.com/$source/$age",
        source = source,
        publishedMillis = age.toLong(),
    )
}