package dev.ruka.keyline.data.news

import dev.ruka.keyline.domain.news.Article
import dev.ruka.keyline.domain.news.FeedMix
import dev.ruka.keyline.domain.news.FeedParser
import dev.ruka.keyline.domain.news.FeedSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

data class FeedProgress(
    val articles: List<Article>,
    val done: Int,
    val total: Int,
    val failed: Int,
) {
    val finished: Boolean get() = done >= total

    /** Nothing arrived and every feed that answered failed too. */
    val unreachable: Boolean get() = finished && total > 0 && failed >= total && articles.isEmpty()
}

/**
 * Fetches every feed at the same time (a few at once), and reports after each one lands,
 * so the first stories appear in a second or two instead of after the slowest outlet.
 */
class FeedLoader(
    private val fetcher: FeedFetcher,
    private val parallelism: Int = 6,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val perSource: Int = 8,
) {
    suspend fun load(targets: List<FeedSource>, onProgress: (FeedProgress) -> Unit = {}): FeedProgress {
        if (targets.isEmpty()) return FeedProgress(emptyList(), 0, 0, 0)
        val gate = Semaphore(parallelism.coerceAtLeast(1))
        val lock = Mutex()
        val collected = mutableListOf<Article>()
        var done = 0
        var failed = 0
        var latest = FeedProgress(emptyList(), 0, targets.size, 0)
        coroutineScope {
            targets.map { source ->
                async {
                    val parsed: List<Article>? = gate.withPermit {
                        withContext(dispatcher) {
                            when (val outcome = fetcher.fetch(source.url)) {
                                is FetchOutcome.Body -> runCatching {
                                    FeedParser.parse(outcome.text, limit = perSource).map { it.copy(source = source.name) }
                                }.getOrNull()?.takeIf { it.isNotEmpty() }
                                is FetchOutcome.Failure -> null
                            }
                        }
                    }
                    val snapshot = lock.withLock {
                        done += 1
                        if (parsed == null) failed += 1 else collected += parsed
                        latest = FeedProgress(FeedMix.select(collected), done, targets.size, failed)
                        latest
                    }
                    onProgress(snapshot)
                }
            }.awaitAll()
        }
        return latest
    }
}
