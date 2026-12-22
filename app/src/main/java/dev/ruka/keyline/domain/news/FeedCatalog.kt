package dev.ruka.keyline.domain.news

enum class FeedCategory {
    Uae,
    World,
    Italy,
    Business,
}

data class FeedSource(
    val id: String,
    val name: String,
    val category: FeedCategory,
    val url: String,
)

/**
 * Public https feeds checked from this project before they were added.
 * A source is included only when its URL returned HTTP 200 and at least one item.
 */
object FeedCatalog {
    val sources: List<FeedSource> = listOf(
        FeedSource("national", "The National", FeedCategory.Uae, "https://www.thenationalnews.com/arc/outboundfeeds/rss/?outputType=xml"),
        FeedSource("khaleej", "Khaleej Times", FeedCategory.Uae, "https://www.khaleejtimes.com/api/v1/collections/uae.rss"),
        FeedSource("gulfnews", "Gulf News", FeedCategory.Uae, "https://gulfnews.com/stories.rss"),
        FeedSource("bbc", "BBC World", FeedCategory.World, "https://feeds.bbci.co.uk/news/world/rss.xml"),
        FeedSource("aljazeera", "Al Jazeera English", FeedCategory.World, "https://www.aljazeera.com/xml/rss/all.xml"),
        FeedSource("guardian", "The Guardian", FeedCategory.World, "https://www.theguardian.com/world/rss"),
        FeedSource("france24", "France 24", FeedCategory.World, "https://www.france24.com/en/rss"),
        FeedSource("dw", "DW", FeedCategory.World, "https://rss.dw.com/rdf/rss-en-world"),
        FeedSource("npr", "NPR", FeedCategory.World, "https://feeds.npr.org/1004/rss.xml"),
        FeedSource("euronews", "Euronews", FeedCategory.World, "https://www.euronews.com/rss?format=mrss&level=theme&name=news"),
        FeedSource("google-it", "Google News Italy", FeedCategory.Italy, "https://news.google.com/rss?hl=it&gl=IT&ceid=IT:it"),
        FeedSource("ansa", "ANSA", FeedCategory.Italy, "https://www.ansa.it/sito/notizie/topnews/topnews_rss.xml"),
        FeedSource("repubblica", "la Repubblica", FeedCategory.Italy, "https://www.repubblica.it/rss/homepage/rss2.0.xml"),
        FeedSource("cnbc", "CNBC", FeedCategory.Business, "https://www.cnbc.com/id/100727362/device/rss/rss.html"),
        FeedSource("techcrunch", "TechCrunch", FeedCategory.Business, "https://techcrunch.com/feed/"),
        FeedSource("bbc-tech", "BBC Technology", FeedCategory.Business, "https://feeds.bbci.co.uk/news/technology/rss.xml"),
        FeedSource("sky", "Sky News", FeedCategory.World, "https://feeds.skynews.com/feeds/rss/world.xml"),
        FeedSource("corriere", "Corriere della Sera", FeedCategory.Italy, "https://xml2.corriereobjects.it/rss/homepage.xml"),
    )

    fun enabled(disabledIds: Set<String>): List<FeedSource> = sources.filter { it.id !in disabledIds }
}
