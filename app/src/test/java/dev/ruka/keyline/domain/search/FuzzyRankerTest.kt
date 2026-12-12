package dev.ruka.keyline.domain.search

import dev.ruka.keyline.domain.model.SearchItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FuzzyRankerTest {
    @Test
    fun emptyQueryReturnsEveryItemAlphabetically() {
        val items = listOf(
            item("b", "Beta"),
            item("a", "alpha"),
            item("c", "Alpha"),
        )
        assertEquals(listOf("a", "c", "b"), ids("", items))
        assertEquals(listOf("a", "c", "b"), ids("   ", items))
    }

    @Test
    fun blankCatalogAndUnknownQueryStayEmpty() {
        assertTrue(FuzzyRanker.rank("a", emptyList()).isEmpty())
        assertTrue(ids("zzz", sample()).isEmpty())
        assertNull(FuzzyRanker.explain("zzz", item("1", "Phone")))
    }

    @Test
    fun tiersPreferCloserMatches() {
        assertEquals(MatchTier.Exact, tier("maps", "Maps"))
        assertEquals(MatchTier.Exact, tier("wifi", "Wi-Fi"))
        assertEquals(MatchTier.Exact, tier("wi-fi", "Wi-Fi"))
        assertEquals(MatchTier.Exact, tier("cafe", "Café"))
        assertEquals(MatchTier.Exact, tier("CHROME", "Chrome"))
        assertEquals(MatchTier.Prefix, tier("map", "Maps"))
        assertEquals(MatchTier.Prefix, tier("g", "Google Maps"))
        assertEquals(MatchTier.WordPrefix, tier("maps", "Google Maps"))
        assertEquals(MatchTier.WordPrefix, tier("store", "Play Store"))
        assertEquals(MatchTier.Initialism, tier("gm", "Google Maps"))
        assertEquals(MatchTier.Initialism, tier("ps", "Play Store"))
        assertEquals(MatchTier.Substring, tier("ogle", "Google Maps"))
        assertEquals(MatchTier.Prefix, tier("gm", "Gmail"))
        assertEquals(MatchTier.Fuzzy, tier("gl", "Gmail"))
    }

    @Test
    fun realisticQueriesPutTheBestAppFirst() {
        val apps = sample()
        assertEquals(listOf("calendar", "camera", "chrome", "chromium"), ids("c", apps))
        assertEquals(listOf("chrome", "chromium"), ids("chr", apps))
        assertEquals(listOf("chrome", "chromium"), ids("chrom", apps))
        assertEquals(listOf("chrome"), ids("chrome", apps))
        assertEquals(listOf("maps", "gmaps"), ids("maps", apps))
        assertEquals(listOf("gmail", "gmaps"), ids("gm", apps))
        assertEquals("play", ids("ps", apps).first())
        assertEquals(listOf("messages", "messenger"), ids("mess", apps))
        assertEquals(listOf("wifi"), ids("wifi", apps))
        assertEquals(listOf("play"), ids("store", apps))
        assertEquals(listOf("maps", "gmaps"), ids("  maps  ", apps))
    }

    @Test
    fun titleMatchBeatsTheSameKeyword() {
        val items = listOf(
            item("browser", "Browser", listOf("chrome")),
            item("chrome", "Chrome"),
        )
        assertEquals(listOf("chrome", "browser"), ids("chrome", items))
    }

    @Test
    fun tighterFuzzyMatchRanksFirst() {
        val items = listOf(
            item("loose", "zzgzzzzzzzzzzlzzzz"),
            item("tight", "Gmail"),
        )
        assertEquals(listOf("tight", "loose"), ids("gl", items))
    }

    @Test
    fun preparedIndexMatchesExplainRanking() {
        val items = sample() + listOf(
            item("cafe", "Café"),
            item("browser", "Browser", listOf("chrome")),
            item("loose", "zzgzzzzzzzzzzlzzzz"),
        )
        val prepared = FuzzyRanker.prepare(items)
        assertEquals(items.map { it.id }.toSet(), prepared.keys)
        assertEquals(prepared.keys, prepared.byKey.keys)
        assertEquals(
            items.sortedWith(compareBy({ it.title.lowercase() }, { it.id })).map { it.id },
            prepared.alphabetical.map { it.id },
        )
        val queries = listOf("c", "chr", "chrome", "maps", "gm", "ps", "mess", "wifi", "store", "  maps  ", "zzz", "cafe", "gl", "Café")
        for (query in queries) {
            assertEquals(query, explained(query, items), FuzzyRanker.rank(query, prepared).map { it.id })
            assertEquals(FuzzyRanker.rank(query, items).map { it.id }, FuzzyRanker.rank(query, prepared).map { it.id })
        }
        assertEquals(explained("", items), FuzzyRanker.rank("", prepared).map { it.id })
        assertEquals(explained("   ", items), FuzzyRanker.rank("   ", prepared).map { it.id })
    }

    private fun explained(query: String, items: List<SearchItem>): List<String> {
        val compact = buildString {
            val decomposed = java.text.Normalizer.normalize(query, java.text.Normalizer.Form.NFD)
            for (character in decomposed) {
                if (character.category == CharCategory.NON_SPACING_MARK) continue
                if (character.lowercaseChar().isLetterOrDigit()) append(character.lowercaseChar())
            }
        }
        if (compact.isEmpty()) {
            return items.sortedWith(compareBy({ it.title.lowercase() }, { it.id })).map { it.id }
        }
        return items.mapNotNull { item -> FuzzyRanker.explain(query, item)?.let { item to it } }
            .sortedWith(
                compareBy<Pair<SearchItem, Match>> { it.second.tier.ordinal }
                    .thenByDescending { it.second.score }
                    .thenBy { it.first.title.lowercase() }
                    .thenBy { it.first.id },
            )
            .map { it.first.id }
    }

    private fun sample(): List<SearchItem> = listOf(
        item("chrome", "Chrome"),
        item("chromium", "Chromium"),
        item("camera", "Camera"),
        item("calendar", "Calendar"),
        item("gmail", "Gmail"),
        item("maps", "Maps"),
        item("gmaps", "Google Maps"),
        item("play", "Play Store"),
        item("wifi", "Wi-Fi"),
        item("messages", "Messages"),
        item("messenger", "Messenger"),
    )

    private fun tier(query: String, title: String): MatchTier? =
        FuzzyRanker.explain(query, item("1", title))?.tier

    private fun ids(query: String, items: List<SearchItem>): List<String> =
        FuzzyRanker.rank(query, items).map { it.id }

    private fun item(id: String, title: String, keywords: List<String> = emptyList()) =
        SearchItem(id, title, keywords)
}
