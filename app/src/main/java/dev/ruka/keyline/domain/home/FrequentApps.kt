package dev.ruka.keyline.domain.home

/**
 * Home rows: pinned apps first, then whatever Righetta has actually launched,
 * filled out with optional system usage time. Hidden apps never appear.
 */
object FrequentApps {
    const val DEFAULT_COUNT = 5
    const val MIN_COUNT = 1
    const val MAX_COUNT = 8
    const val GRID_DEFAULT = 12
    const val GRID_MIN = 1
    const val GRID_MAX = 24
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun clampCount(count: Int): Int = count.coerceIn(MIN_COUNT, MAX_COUNT)

    fun clampGrid(count: Int): Int = count.coerceIn(GRID_MIN, GRID_MAX)

    /** One step of a settings stepper. A negative [delta] must be able to reach [min]. */
    fun stepCount(current: Int, delta: Int, min: Int = MIN_COUNT, max: Int = MAX_COUNT): Int =
        (current + delta).coerceIn(min, max)

    fun rank(
        pins: List<String>,
        candidates: Set<String>,
        history: List<LaunchEvent>,
        usageMillisByPackage: Map<String, Long> = emptyMap(),
        limit: Int = DEFAULT_COUNT,
        nowMillis: Long,
        minCount: Int = MIN_COUNT,
        maxCount: Int = MAX_COUNT,
    ): List<String> {
        val capped = limit.coerceIn(minCount, maxCount)
        val pinned = pins.filter { it in candidates }.distinct().take(capped)
        if (pinned.size >= capped) return pinned
        val used = pinned.toSet()
        val tallies = tally(history, nowMillis)
        val rest = ArrayList<Scored>(candidates.size)
        for (key in candidates) {
            if (key in used) continue
            val row = tallies[key]
            val launchScore = row?.score ?: 0L
            val last = row?.last ?: 0L
            val usage = usageMillisByPackage[packageOf(key)] ?: 0L
            rest.add(Scored(key, launchScore + usage / 600_000L, last))
        }
        rest.sortWith(compareByDescending<Scored> { it.score }.thenByDescending { it.last }.thenBy { it.key })
        val take = capped - pinned.size
        return if (rest.size <= take) pinned + rest.map { it.key } else pinned + rest.subList(0, take).map { it.key }
    }

    /**
     * One pass over launch history. A future timestamp still counts as the
     * latest launch, and it does not add points.
     */
    private fun tally(history: List<LaunchEvent>, nowMillis: Long): Map<String, Tally> {
        val tallies = HashMap<String, Tally>(history.size.coerceAtLeast(1))
        for (event in history) {
            val row = tallies.getOrPut(event.appKey) { Tally() }
            val age = nowMillis - event.atMillis
            if (age >= 0) {
                row.score += when {
                    age <= DAY_MS -> 8L
                    age <= 7 * DAY_MS -> 4L
                    age <= 30 * DAY_MS -> 1L
                    else -> 0L
                }
            }
            if (row.last == null || event.atMillis > row.last!!) row.last = event.atMillis
        }
        return tallies
    }

    fun score(
        appKey: String,
        history: List<LaunchEvent>,
        usageMillisByPackage: Map<String, Long>,
        nowMillis: Long,
    ): Long {
        var total = 0L
        for (event in history) {
            if (event.appKey != appKey) continue
            val age = nowMillis - event.atMillis
            if (age < 0) continue
            total += when {
                age <= DAY_MS -> 8L
                age <= 7 * DAY_MS -> 4L
                age <= 30 * DAY_MS -> 1L
                else -> 0L
            }
        }
        val usage = usageMillisByPackage[packageOf(appKey)] ?: 0L
        total += usage / 600_000L
        return total
    }

    fun packageOf(appKey: String): String = appKey.substringBefore('/')

    private data class Scored(val key: String, val score: Long, val last: Long)

    private class Tally(var score: Long = 0L, var last: Long? = null)
}

/**
 * Home and grid lists. The same inputs keep the previous ranking, including
 * when only the clock moved, so a keystroke does not rank again.
 */
class HomeGridCache {
    private var pins: List<String>? = null
    private var candidates: Set<String>? = null
    private var history: List<LaunchEvent>? = null
    private var usage: Map<String, Long>? = null
    private var homeCount: Int = Int.MIN_VALUE
    private var gridCount: Int = Int.MIN_VALUE
    var home: List<String> = emptyList()
        private set
    var grid: List<String> = emptyList()
        private set
    var refreshes: Int = 0
        private set

    fun refresh(
        pins: List<String>,
        candidates: Set<String>,
        history: List<LaunchEvent>,
        usageMillisByPackage: Map<String, Long>,
        homeCount: Int,
        gridCount: Int,
        nowMillis: Long,
    ) {
        if (this.pins === pins &&
            this.candidates === candidates &&
            this.history === history &&
            this.usage === usageMillisByPackage &&
            this.homeCount == homeCount &&
            this.gridCount == gridCount
        ) {
            return
        }
        this.pins = pins
        this.candidates = candidates
        this.history = history
        this.usage = usageMillisByPackage
        this.homeCount = homeCount
        this.gridCount = gridCount
        refreshes += 1
        home = FrequentApps.rank(
            pins = pins,
            candidates = candidates,
            history = history,
            usageMillisByPackage = usageMillisByPackage,
            limit = homeCount,
            nowMillis = nowMillis,
        )
        grid = FrequentApps.rank(
            pins = pins,
            candidates = candidates,
            history = history,
            usageMillisByPackage = usageMillisByPackage,
            limit = gridCount,
            nowMillis = nowMillis,
            minCount = FrequentApps.GRID_MIN,
            maxCount = FrequentApps.GRID_MAX,
        )
    }
}

data class LaunchEvent(
    val appKey: String,
    val atMillis: Long,
)

object LaunchHistory {
    const val CAP = 400

    fun encode(events: List<LaunchEvent>): String = events.joinToString("\n") { event ->
        event.atMillis.toString() + "\t" + event.appKey.replace("\n", "").replace("\t", "")
    }

    fun decode(raw: String?): List<LaunchEvent> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.lineSequence().mapNotNull { line ->
            val tab = line.indexOf('\t')
            if (tab <= 0) return@mapNotNull null
            val at = line.substring(0, tab).toLongOrNull() ?: return@mapNotNull null
            val key = line.substring(tab + 1).trim()
            if (key.isEmpty()) null else LaunchEvent(key, at)
        }.toList()
    }

    fun record(events: List<LaunchEvent>, appKey: String, atMillis: Long, cap: Int = CAP): List<LaunchEvent> {
        val key = appKey.trim()
        if (key.isEmpty()) return events
        val next = events + LaunchEvent(key, atMillis)
        return if (next.size <= cap) next else next.takeLast(cap)
    }
}

data class CalendarEvent(
    val title: String,
    val startMillis: Long,
    val allDay: Boolean,
    val eventId: Long = 0L,
    val endMillis: Long = startMillis,
)

object EventTime {
    fun label(startMillis: Long, allDay: Boolean, nowMillis: Long, zone: java.time.ZoneId): String {
        val start = java.time.Instant.ofEpochMilli(startMillis).atZone(zone)
        val now = java.time.Instant.ofEpochMilli(nowMillis).atZone(zone)
        val day = when (start.toLocalDate()) {
            now.toLocalDate() -> "Today"
            now.toLocalDate().plusDays(1) -> "Tomorrow"
            else -> start.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault())
        }
        if (allDay) return day
        val time = java.time.format.DateTimeFormatter
            .ofLocalizedTime(java.time.format.FormatStyle.SHORT)
            .withLocale(java.util.Locale.getDefault())
            .format(start)
        return "$day · $time"
    }
}
