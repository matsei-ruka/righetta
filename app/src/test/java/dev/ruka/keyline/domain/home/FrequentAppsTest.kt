package dev.ruka.keyline.domain.home

import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrequentAppsTest {
    private val now = 1_700_000_000_000L
    private val candidates = setOf("com.a/A", "com.b/B", "com.c/C", "com.d/D")

    @Test
    fun pinsComeFirstEvenWhenSomethingElseIsUsedMore() {
        val history = List(6) { LaunchEvent("com.b/B", now - 1_000L) }
        val ranked = FrequentApps.rank(
            pins = listOf("com.c/C"),
            candidates = candidates,
            history = history,
            limit = 2,
            nowMillis = now,
        )
        assertEquals("com.c/C", ranked.first())
        assertEquals("com.b/B", ranked[1])
    }

    @Test
    fun recentLaunchesOutrankOlderOnesAndUsageFillsGaps() {
        val history = listOf(
            LaunchEvent("com.a/A", now - 2 * DAY),
            LaunchEvent("com.b/B", now - 1_000L),
            LaunchEvent("com.b/B", now - 2_000L),
        )
        val ranked = FrequentApps.rank(
            pins = emptyList(),
            candidates = candidates,
            history = history,
            usageMillisByPackage = mapOf("com.d" to 60L * 60_000L),
            limit = 3,
            nowMillis = now,
        )
        assertEquals("com.b/B", ranked[0])
        assertTrue(ranked.contains("com.d/D"))
        assertTrue(ranked.indexOf("com.b/B") < ranked.indexOf("com.a/A"))
    }

    @Test
    fun hiddenAppsAndTheCountCapAreRespected() {
        val ranked = FrequentApps.rank(
            pins = listOf("com.missing/X", "com.a/A", "com.a/A"),
            candidates = setOf("com.a/A", "com.b/B"),
            history = listOf(LaunchEvent("com.b/B", now)),
            limit = 4,
            nowMillis = now,
        )
        assertEquals(listOf("com.a/A", "com.b/B"), ranked)
        assertEquals(8, FrequentApps.clampCount(20))
        assertEquals(1, FrequentApps.clampCount(1))
    }

    @Test
    fun countStepsDownToTheMinimumAndUpToTheMaximum() {
        assertEquals(4, FrequentApps.stepCount(5, -1))
        assertEquals(1, FrequentApps.stepCount(1, -1))
        assertEquals(6, FrequentApps.stepCount(5, 1))
        assertEquals(8, FrequentApps.stepCount(8, 1))
        assertEquals(11, FrequentApps.stepCount(12, -1, FrequentApps.GRID_MIN, FrequentApps.GRID_MAX))
        assertEquals(1, FrequentApps.stepCount(1, -1, FrequentApps.GRID_MIN, FrequentApps.GRID_MAX))
        assertEquals(24, FrequentApps.stepCount(24, 1, FrequentApps.GRID_MIN, FrequentApps.GRID_MAX))
    }

    @Test
    fun largeTypeLeavesFewerHomeRowsThanTheSettingMaximum() {
        val roomy = HomeFit.maxApps(448f, listOf(60f, 18f), rowHeightDp = 36f)
        val large = HomeFit.maxApps(360f, listOf(78f, 32f), rowHeightDp = 52f)
        assertEquals(FrequentApps.MAX_COUNT, roomy)
        assertTrue(large < roomy)
        assertTrue(large in 1..6)
    }

    @Test
    fun launchHistoryKeepsOrderAndDropsTheOldestPastTheCap() {
        val first = LaunchHistory.record(emptyList(), "com.a/A", 10L)
        val second = LaunchHistory.record(first, "com.b/B", 20L)
        assertEquals(second, LaunchHistory.decode(LaunchHistory.encode(second)))
        val many = (1..LaunchHistory.CAP + 5).map { LaunchEvent("com.a/A", it.toLong()) }
        val trimmed = LaunchHistory.record(many, "com.b/B", 9_999L, cap = 10)
        assertEquals(10, trimmed.size)
        assertEquals("com.b/B", trimmed.last().appKey)
    }

    @Test
    fun eventTimeNamesTodayTomorrowAndAllDay() {
        val zone = ZoneOffset.UTC
        val morning = java.time.LocalDate.of(2026, 12, 5).atStartOfDay(zone).toInstant().toEpochMilli()
        val later = morning + 18L * 60L * 60L * 1000L
        assertEquals("Today", EventTime.label(later, allDay = true, nowMillis = morning, zone = zone))
        assertTrue(EventTime.label(later, allDay = false, nowMillis = morning, zone = zone).startsWith("Today · "))
        val tomorrow = morning + DAY
        assertTrue(EventTime.label(tomorrow, allDay = true, nowMillis = morning, zone = zone).startsWith("Tomorrow"))
    }

    @Test
    fun linearPassMatchesThePerCandidateScan() {
        val history = listOf(
            LaunchEvent("com.a/A", now + 5_000L),
            LaunchEvent("com.a/A", now - 1_000L),
            LaunchEvent("com.b/B", now - 3 * DAY),
            LaunchEvent("com.b/B", now - 10 * DAY),
            LaunchEvent("com.c/C", now - 40 * DAY),
            LaunchEvent("com.a/A", now - 2 * DAY),
        )
        val pool = setOf("com.a/A", "com.b/B", "com.c/C", "com.d/D", "com.e/E")
        val usage = mapOf("com.d" to 1_200_000L, "com.e" to 600_000L)
        assertEquals(
            referenceRank(listOf("com.e/E", "com.e/E"), pool, history, usage, 4, now),
            FrequentApps.rank(listOf("com.e/E", "com.e/E"), pool, history, usage, 4, now),
        )
        val many = (0 until 400).map { index ->
            LaunchEvent(pool.elementAt(index % pool.size), now - index * 3_600_000L)
        }
        assertEquals(
            referenceRank(emptyList(), pool, many, usage, 5, now),
            FrequentApps.rank(emptyList(), pool, many, usage, 5, now),
        )
    }

    @Test
    fun typingDoesNotRankHomeOrGridAgain() {
        val pins = listOf("com.a/A")
        val history = listOf(LaunchEvent("com.b/B", now - 1_000L))
        val usage = mapOf("com.d" to 60L * 60_000L)
        val cache = HomeGridCache()
        cache.refresh(pins, candidates, history, usage, 5, 12, now)
        assertEquals(1, cache.refreshes)
        val home = cache.home
        val grid = cache.grid
        cache.refresh(pins, candidates, history, usage, 5, 12, now + 60_000L)
        assertEquals(1, cache.refreshes)
        assertEquals(home, cache.home)
        assertEquals(grid, cache.grid)
        assertEquals(
            FrequentApps.rank(pins, candidates, history, usage, 5, now),
            home,
        )
        val later = history + LaunchEvent("com.c/C", now)
        cache.refresh(pins, candidates, later, usage, 5, 12, now)
        assertEquals(2, cache.refreshes)
        assertEquals(FrequentApps.rank(pins, candidates, later, usage, 5, now), cache.home)
    }

    private fun referenceRank(
        pins: List<String>,
        pool: Set<String>,
        history: List<LaunchEvent>,
        usage: Map<String, Long>,
        limit: Int,
        at: Long,
    ): List<String> {
        val capped = limit.coerceIn(FrequentApps.MIN_COUNT, FrequentApps.MAX_COUNT)
        val pinned = pins.filter { it in pool }.distinct().take(capped)
        if (pinned.size >= capped) return pinned
        val used = pinned.toSet()
        val rest = pool.filter { it !in used }
            .map { key ->
                Triple(
                    key,
                    FrequentApps.score(key, history, usage, at),
                    history.filter { it.appKey == key }.maxOfOrNull { it.atMillis } ?: 0L,
                )
            }
            .sortedWith(
                compareByDescending<Triple<String, Long, Long>> { it.second }
                    .thenByDescending { it.third }
                    .thenBy { it.first },
            )
            .map { it.first }
            .take(capped - pinned.size)
        return pinned + rest
    }

    private companion object {
        const val DAY = 24L * 60L * 60L * 1000L
    }
}
