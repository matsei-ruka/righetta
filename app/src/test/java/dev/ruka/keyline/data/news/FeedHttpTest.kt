package dev.ruka.keyline.data.news

import dev.ruka.keyline.domain.news.FeedCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedHttpTest {
    @Test
    fun resolvesRedirectLocations() {
        assertEquals("https://b.example/x", FeedHttp.resolve("https://a.example/feed", "https://b.example/x"))
        assertEquals("https://a.example/new/rss", FeedHttp.resolve("https://a.example/old/feed?x=1", "/new/rss"))
        assertEquals("https://a.example/old/rss.xml", FeedHttp.resolve("https://a.example/old/feed", "rss.xml"))
        assertEquals("https://cdn.example/rss", FeedHttp.resolve("https://a.example/feed", "//cdn.example/rss"))
    }

    @Test
    fun recognisesFeedsAndRejectsHtmlPages() {
        assertTrue(FeedHttp.looksLikeFeed("<rss><channel><item><title>x</title></item></channel></rss>"))
        assertTrue(FeedHttp.looksLikeFeed("<feed xmlns='http://www.w3.org/2005/Atom'><entry></entry></feed>"))
        assertFalse(FeedHttp.looksLikeFeed("<html><body>Access denied</body></html>"))
    }

    @Test
    fun decodesTheCharsetTheServerOrTheXmlDeclares() {
        val latin = "<?xml version=\"1.0\" encoding=\"ISO-8859-1\"?><item>Perch\u00e9</item>".toByteArray(Charsets.ISO_8859_1)
        assertTrue(FeedHttp.decode(latin, null).contains("Perch\u00e9"))
        val utf = "<item>Perch\u00e9</item>".toByteArray(Charsets.UTF_8)
        assertTrue(FeedHttp.decode(utf, "application/rss+xml; charset=utf-8").contains("Perch\u00e9"))
        assertTrue(FeedHttp.decode(utf, "text/xml").contains("Perch\u00e9"))
    }

    @Test
    fun defaultCatalogIsHttpsWithUniqueIds() {
        val sources = FeedCatalog.sources
        assertTrue(sources.size >= 12)
        assertEquals(sources.size, sources.map { it.id }.toSet().size)
        assertEquals(sources.size, sources.map { it.url }.toSet().size)
        assertTrue(sources.all { it.url.startsWith("https://") })
        assertTrue(sources.none { it.id == "arabian" })
    }
}
