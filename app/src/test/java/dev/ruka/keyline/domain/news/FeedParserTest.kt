package dev.ruka.keyline.domain.news

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedParserTest {
    @Test
    fun parsesRssItemsAndSkipsNonHttpLinks() {
        val xml = """
            <rss><channel>
              <item>
                <title><![CDATA[Ship Righetta]]></title>
                <link>https://example.com/righetta</link>
                <source url="https://example.com">Example</source>
                <pubDate>Sat, 05 Dec 2026 12:00:00 GMT</pubDate>
                <enclosure url="https://example.com/a.jpg" type="image/jpeg" />
              </item>
              <item>
                <title>Skip me</title>
                <link>not a url</link>
              </item>
            </channel></rss>
        """.trimIndent()
        val articles = FeedParser.parse(xml, nowMillis = 1_700_000_000_000L)
        assertEquals(1, articles.size)
        assertEquals("Ship Righetta", articles[0].title)
        assertEquals("Example", articles[0].source)
        assertEquals("https://example.com/a.jpg", articles[0].imageUrl)
        assertTrue(articles[0].publishedMillis > 0L)
    }

    @Test
    fun topicAndFeedUrlsStayHttps() {
        assertEquals(
            "https://news.google.com/rss/search?q=Titan%202&hl=it&gl=IT&ceid=IT:it",
            FeedParser.googleTopicUrl("Titan 2"),
        )
        assertNull(FeedParser.httpsFeed("http://example.com/rss"))
        assertEquals("https://example.com/rss", FeedParser.httpsFeed(" https://example.com/rss "))
    }
}
