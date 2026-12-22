package dev.ruka.keyline.domain.news

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedParserRealWorldTest {
    @Test
    fun parsesAtomEntries() {
        val xml = """
            <feed xmlns="http://www.w3.org/2005/Atom">
              <entry>
                <title>Atom story</title>
                <link rel="alternate" href="https://example.com/atom"/>
                <updated>2026-12-05T10:00:00Z</updated>
              </entry>
            </feed>
        """.trimIndent()
        val articles = FeedParser.parse(xml)
        assertEquals(1, articles.size)
        assertEquals("https://example.com/atom", articles[0].link)
        assertTrue(articles[0].publishedMillis > 0L)
    }

    @Test
    fun readsATruncatedFeedAsFarAsItGoes() {
        val xml = """
            <rss><channel>
              <item><title>First</title><link>https://example.com/1</link></item>
              <item><title>Second</title><link>https://example.com/2</link></item>
              <item><title>Cut off</title><link>https://exam
        """.trimIndent()
        assertEquals(listOf("First", "Second"), FeedParser.parse(xml).map { it.title })
    }

    @Test
    fun readsNamespacedMediaAndHtmlEntities() {
        val xml = """
            <rss xmlns:media="http://search.yahoo.com/mrss/"><channel>
              <item>
                <title>Rock &amp; roll &#8217;26</title>
                <link>https://example.com/rock</link>
                <media:thumbnail url="https://img.example.com/t.jpg" width="240"/>
                <media:content url="https://img.example.com/big.jpg" width="976"/>
              </item>
            </channel></rss>
        """.trimIndent()
        val article = FeedParser.parse(xml).single()
        assertEquals("Rock & roll \u201926", article.title)
        assertEquals("https://img.example.com/big.jpg", article.imageUrl)
    }
}
