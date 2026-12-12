package dev.ruka.keyline.domain.search

import dev.ruka.keyline.domain.model.SearchItem
import java.text.Normalizer
import java.util.Locale

/**
 * Ranks search hits for the launcher.
 *
 * Higher tiers always beat lower ones. Inside a tier, a higher score wins,
 * then the title in case-insensitive Unicode order, then the id.
 *
 * 1. Exact — the whole label matches, ignoring case and punctuation (`wifi` / `Wi-Fi`).
 * 2. Prefix — the label starts with the query.
 * 3. Word prefix — a word inside the label starts with the query (`store` → Play Store).
 * 4. Initialism — two or more letters match the starts of the words (`ps` → Play Store).
 * 5. Substring — the letters sit together somewhere in the label.
 * 6. Fuzzy — the letters appear in order, with a bonus for consecutive and early hits.
 *
 * A match that comes only from [SearchItem.keywords] is dropped one tier, so a title
 * hit stays ahead of a package-name hit. An empty query returns every item, alphabetically.
 *
 * Per-key shortcuts and contact search can reuse this ranker unchanged: feed it more
 * [SearchItem]s. Ordering uses [Locale.ROOT] so tests and devices agree.
 */
fun interface Ranker {
    fun rank(query: String, items: List<SearchItem>): List<SearchItem>
}

enum class MatchTier {
    Exact,
    Prefix,
    WordPrefix,
    Initialism,
    Substring,
    Fuzzy,
}

data class Match(
    val tier: MatchTier,
    val score: Int,
)

/**
 * One app, normalized once. Typing matches this record and does not
 * touch [Normalizer] or the word splitter again.
 */
class PreparedSearch internal constructor(
    internal val entries: List<PreparedEntry>,
    val alphabetical: List<SearchItem>,
    val byKey: Map<String, SearchItem>,
    val keys: Set<String>,
)

internal class PreparedEntry(
    val item: SearchItem,
    val titleLower: String,
    val title: PreparedText,
    val keywords: List<PreparedText>,
)

internal class PreparedText(
    val norm: String,
    val compact: String,
    val words: List<String>,
    val initials: String,
    val compactPoints: IntArray,
)

object FuzzyRanker : Ranker {
    override fun rank(query: String, items: List<SearchItem>): List<SearchItem> =
        rank(query, prepare(items))

    fun prepare(items: List<SearchItem>): PreparedSearch {
        val entries = items.map { item ->
            PreparedEntry(
                item = item,
                titleLower = item.title.lowercase(Locale.ROOT),
                title = prepareText(item.title),
                keywords = item.keywords.map { prepareText(it) },
            )
        }
        val alphabetical = entries
            .sortedWith(compareBy<PreparedEntry> { it.titleLower }.thenBy { it.item.id })
            .map { it.item }
        val byKey = LinkedHashMap<String, SearchItem>(entries.size)
        for (entry in entries) byKey[entry.item.id] = entry.item
        return PreparedSearch(entries, alphabetical, byKey, byKey.keys)
    }

    fun rank(query: String, prepared: PreparedSearch): List<SearchItem> {
        val norm = normalize(query)
        val compactQuery = compact(norm)
        if (compactQuery.isEmpty()) return prepared.alphabetical
        val queryPoints = codePoints(compactQuery)
        val matches = ArrayList<Scored>(prepared.entries.size)
        for (entry in prepared.entries) {
            val match = matchPrepared(norm, compactQuery, queryPoints, entry) ?: continue
            matches.add(Scored(entry, match))
        }
        matches.sortWith(SCORED)
        return matches.map { it.entry.item }
    }

    fun explain(query: String, item: SearchItem): Match? {
        val title = matchText(query, item.title)
        val keyword = item.keywords
            .mapNotNull { matchText(query, it) }
            .minWithOrNull(compareBy<Match> { it.tier.ordinal }.thenByDescending { it.score })
            ?.let { match -> Match(tier = match.tier.demoted(), score = match.score / 2) }
        return listOfNotNull(title, keyword)
            .minWithOrNull(compareBy<Match> { it.tier.ordinal }.thenByDescending { it.score })
    }

    private fun matchText(query: String, text: String): Match? {
        val normalizedQuery = normalize(query)
        val normalizedText = normalize(text)
        val queryCompact = compact(normalizedQuery)
        val textCompact = compact(normalizedText)
        if (queryCompact.isEmpty() || textCompact.isEmpty()) return null
        if (textCompact == queryCompact) return Match(MatchTier.Exact, 0)
        if (normalizedText.startsWith(normalizedQuery)) return Match(MatchTier.Prefix, 0)
        if (words(normalizedText).any { it.startsWith(normalizedQuery) }) {
            return Match(MatchTier.WordPrefix, 0)
        }
        if (queryCompact.length >= 2 && initials(normalizedText).startsWith(queryCompact)) {
            return Match(MatchTier.Initialism, 0)
        }
        if (normalizedText.contains(normalizedQuery) || textCompact.contains(queryCompact)) {
            return Match(MatchTier.Substring, 0)
        }
        val fuzzy = fuzzyScore(queryCompact, textCompact) ?: return null
        return Match(MatchTier.Fuzzy, fuzzy)
    }

    private fun fuzzyScore(query: String, label: String): Int? =
        fuzzyScore(codePoints(query), codePoints(label))

    private fun fuzzyScore(queryPoints: IntArray, labelPoints: IntArray): Int? {
        if (queryPoints.isEmpty() || labelPoints.isEmpty()) return null
        var queryIndex = 0
        var score = 0
        var streak = 0
        var previous = -2
        for (index in labelPoints.indices) {
            if (queryIndex == queryPoints.size) break
            if (labelPoints[index] != queryPoints[queryIndex]) continue
            var add = 16
            if (index == 0) add += 24
            if (previous == index - 1) {
                streak += 1
                add += 18 + streak * 6
            } else {
                streak = 0
                if (previous >= 0) add -= (index - previous - 1).coerceAtMost(12)
            }
            score += add
            previous = index
            queryIndex += 1
        }
        if (queryIndex < queryPoints.size) return null
        val leftover = labelPoints.size - queryPoints.size
        score += (32 - leftover).coerceAtLeast(0)
        return score.coerceAtLeast(1)
    }

    private data class Scored(val entry: PreparedEntry, val match: Match)

    private val SCORED = compareBy<Scored> { it.match.tier.ordinal }
        .thenByDescending { it.match.score }
        .thenBy { it.entry.titleLower }
        .thenBy { it.entry.item.id }

    private fun matchPrepared(
        queryNorm: String,
        queryCompact: String,
        queryPoints: IntArray,
        entry: PreparedEntry,
    ): Match? {
        val title = matchPreparedText(queryNorm, queryCompact, queryPoints, entry.title)
        var keyword: Match? = null
        for (text in entry.keywords) {
            val next = matchPreparedText(queryNorm, queryCompact, queryPoints, text) ?: continue
            if (keyword == null || BETTER.compare(next, keyword) < 0) keyword = next
        }
        val demoted = keyword?.let { Match(tier = it.tier.demoted(), score = it.score / 2) }
        return when {
            title == null -> demoted
            demoted == null -> title
            BETTER.compare(title, demoted) <= 0 -> title
            else -> demoted
        }
    }

    private fun matchPreparedText(
        queryNorm: String,
        queryCompact: String,
        queryPoints: IntArray,
        text: PreparedText,
    ): Match? {
        if (queryCompact.isEmpty() || text.compact.isEmpty()) return null
        if (text.compact == queryCompact) return Match(MatchTier.Exact, 0)
        if (text.norm.startsWith(queryNorm)) return Match(MatchTier.Prefix, 0)
        if (text.words.any { it.startsWith(queryNorm) }) return Match(MatchTier.WordPrefix, 0)
        if (queryCompact.length >= 2 && text.initials.startsWith(queryCompact)) {
            return Match(MatchTier.Initialism, 0)
        }
        if (text.norm.contains(queryNorm) || text.compact.contains(queryCompact)) {
            return Match(MatchTier.Substring, 0)
        }
        val fuzzy = fuzzyScore(queryPoints, text.compactPoints) ?: return null
        return Match(MatchTier.Fuzzy, fuzzy)
    }

    private fun prepareText(raw: String): PreparedText {
        val norm = normalize(raw)
        val compactText = compact(norm)
        val parts = words(norm)
        return PreparedText(
            norm = norm,
            compact = compactText,
            words = parts,
            initials = initials(norm),
            compactPoints = codePoints(compactText),
        )
    }

    private val BETTER = compareBy<Match> { it.tier.ordinal }.thenByDescending { it.score }
}

internal fun normalize(raw: String): String {
    val decomposed = Normalizer.normalize(raw, Normalizer.Form.NFD)
    val builder = StringBuilder(decomposed.length)
    for (character in decomposed) {
        if (character.category == CharCategory.NON_SPACING_MARK) continue
        builder.append(character.lowercaseChar())
    }
    return builder.toString().trim()
}

internal fun compact(normalized: String): String = buildString {
    for (character in normalized) {
        if (character.isLetterOrDigit()) append(character)
    }
}

internal fun words(normalized: String): List<String> =
    normalized.split(WORD_SPLIT).filter { it.isNotEmpty() }

internal fun initials(normalized: String): String = buildString {
    for (word in words(normalized)) {
        appendCodePoint(word.codePointAt(0))
    }
}

private fun codePoints(value: String): IntArray {
    val points = IntArray(value.codePointCount(0, value.length))
    var offset = 0
    var index = 0
    while (offset < value.length) {
        val point = value.codePointAt(offset)
        points[index] = point
        index += 1
        offset += Character.charCount(point)
    }
    return points
}

private fun MatchTier.demoted(): MatchTier = when (this) {
    MatchTier.Exact -> MatchTier.Prefix
    MatchTier.Prefix -> MatchTier.WordPrefix
    MatchTier.WordPrefix -> MatchTier.Initialism
    MatchTier.Initialism -> MatchTier.Substring
    MatchTier.Substring -> MatchTier.Fuzzy
    MatchTier.Fuzzy -> MatchTier.Fuzzy
}

private val WORD_SPLIT = Regex("""[^\p{L}\p{N}]+""")
