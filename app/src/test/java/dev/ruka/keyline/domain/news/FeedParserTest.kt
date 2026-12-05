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

    @Test
    fun prefersTheWiderMediaImageAndReadsAnImageInTheDescription() {
        val wide = """
            <item>
              <title>Wide</title>
              <link>https://example.com/wide</link>
              <media:content width="140" url="https://example.com/small.jpg"/>
              <media:content width="700" url="https://example.com/large.jpg"/>
            </item>
        """.trimIndent()
        assertEquals("https://example.com/large.jpg", FeedParser.parse(wide).single().imageUrl)
        val described = """
            <item>
              <title>Described</title>
              <link>https://example.com/described</link>
              <description>&lt;img src="https://example.com/inline.jpg"&gt; text</description>
            </item>
        """.trimIndent()
        assertEquals("https://example.com/inline.jpg", FeedParser.parse(described).single().imageUrl)
        val dated = """
            <item>
              <title>Qatar&#8217;s bill</title>
              <link>https://example.com/dated</link>
              <pubDate>Sat, 05 Dec 2026 12:55:53 +0000</pubDate>
            </item>
        """.trimIndent()
        val parsed = FeedParser.parse(dated, nowMillis = 1_700_000_000_000L).single()
        assertEquals("Qatar’s bill", parsed.title)
        assertTrue(parsed.publishedMillis > 1_700_000_000_000L)
    }
}
