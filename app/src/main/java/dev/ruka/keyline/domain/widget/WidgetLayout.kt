package dev.ruka.keyline.domain.widget

import java.util.UUID

/**
 * One cell in the home widget stack. Order in the list is the order on screen.
 * Built-in clock and calendar are real app widgets elsewhere; inside Righetta they
 * are the same records, so move, resize, and remove stay in this list.
 */
enum class WidgetKind {
    Clock,
    Calendar,
    App,
}

enum class WidgetSpan {
    Compact,
    Regular,
    Tall,
    ;

    fun next(): WidgetSpan = entries[(ordinal + 1) % entries.size]

    /** Rough row budget on the Titan's short screen. */
    val cells: Int
        get() = when (this) {
            Compact -> 1
            Regular -> 2
            Tall -> 3
        }
}

data class PlacedWidget(
    val slotId: String,
    val kind: WidgetKind,
    val appWidgetId: Int = -1,
    val provider: String = "",
    val span: WidgetSpan = WidgetSpan.Regular,
) {
    val bound: Boolean get() = appWidgetId >= 0
}

data class WidgetChoice(
    val id: String,
    val label: String,
    val kind: WidgetKind,
    val provider: String,
    /** Widget name without the app, for the picker card title. */
    val name: String = label,
    /** App that owns the widget; empty for Righetta's own. */
    val app: String = "",
    /** Launcher cells the widget asks for; 0 when the provider does not say. */
    val cols: Int = 0,
    val rows: Int = 0,
) {
    /** "4×2" when the size is known, otherwise empty. */
    val sizeLabel: String get() = if (cols > 0 && rows > 0) "$cols×$rows" else ""
}

/** Turns the dp sizes a provider reports into launcher cells. */
object WidgetSizes {
    fun cells(minDp: Int, targetCells: Int = 0): Int {
        if (targetCells > 0) return targetCells.coerceAtMost(8)
        if (minDp <= 0) return 0
        return ((minDp + 30) / 70).coerceIn(1, 8)
    }
}

object WidgetLayout {
    const val UNBOUND = -1
    const val CLOCK_PROVIDER = "dev.ruka.keyline/dev.ruka.keyline.widget.ClockWidgetProvider"
    const val CALENDAR_PROVIDER = "dev.ruka.keyline/dev.ruka.keyline.widget.CalendarWidgetProvider"

    fun seed(): List<PlacedWidget> = listOf(
        PlacedWidget(
            slotId = "clock",
            kind = WidgetKind.Clock,
            provider = CLOCK_PROVIDER,
            span = WidgetSpan.Regular,
        ),
        PlacedWidget(
            slotId = "calendar",
            kind = WidgetKind.Calendar,
            provider = CALENDAR_PROVIDER,
            span = WidgetSpan.Regular,
        ),
    )

    fun newId(): String = "w-" + UUID.randomUUID().toString().substring(0, 8)

    fun encode(widgets: List<PlacedWidget>): String = widgets.joinToString("\n") { widget ->
        listOf(
            widget.slotId.replace("|", ""),
            widget.kind.name,
            widget.appWidgetId.toString(),
            widget.span.name,
            widget.provider.replace("|", ""),
        ).joinToString("|")
    }

    fun decode(raw: String?): List<PlacedWidget> {
        if (raw.isNullOrBlank()) return emptyList()
        val seen = LinkedHashSet<String>()
        val widgets = ArrayList<PlacedWidget>()
        raw.lineSequence().forEach { line ->
            val widget = decodeLine(line) ?: return@forEach
            if (seen.add(widget.slotId)) widgets += widget
        }
        return widgets
    }

    fun move(widgets: List<PlacedWidget>, index: Int, delta: Int): List<PlacedWidget> {
        if (widgets.isEmpty() || delta == 0 || index !in widgets.indices) return widgets
        val target = (index + delta).coerceIn(0, widgets.lastIndex)
        if (target == index) return widgets
        val next = widgets.toMutableList()
        val item = next.removeAt(index)
        next.add(target, item)
        return next
    }

    fun remove(widgets: List<PlacedWidget>, index: Int): List<PlacedWidget> {
        if (index !in widgets.indices) return widgets
        return widgets.filterIndexed { i, _ -> i != index }
    }

    fun resize(widgets: List<PlacedWidget>, index: Int): List<PlacedWidget> {
        if (index !in widgets.indices) return widgets
        return widgets.mapIndexed { i, widget ->
            if (i == index) widget.copy(span = widget.span.next()) else widget
        }
    }

    fun append(widgets: List<PlacedWidget>, widget: PlacedWidget): List<PlacedWidget> =
        insert(widgets, widgets.size, widget)

    /** Puts [widget] at [index] (clamped to the list). Returns the list untouched when it would be a duplicate. */
    fun insert(widgets: List<PlacedWidget>, index: Int, widget: PlacedWidget): List<PlacedWidget> {
        if (widgets.any { it.slotId == widget.slotId }) return widgets
        if (widget.kind != WidgetKind.App && widgets.any { it.kind == widget.kind }) return widgets
        val at = index.coerceIn(0, widgets.size)
        return widgets.toMutableList().also { it.add(at, widget) }
    }

    /** Swaps the widget at [index] for [widget], in the same position. Untouched when it would duplicate another. */
    fun replace(widgets: List<PlacedWidget>, index: Int, widget: PlacedWidget): List<PlacedWidget> {
        if (index !in widgets.indices) return widgets
        val others = widgets.filterIndexed { i, _ -> i != index }
        if (others.any { it.slotId == widget.slotId }) return widgets
        if (widget.kind != WidgetKind.App && others.any { it.kind == widget.kind }) return widgets
        return widgets.mapIndexed { i, old -> if (i == index) widget else old }
    }

    fun catalog(installed: List<WidgetChoice>): List<WidgetChoice> {
        val builtins = listOf(
            WidgetChoice("builtin:clock", "Righetta Clock", WidgetKind.Clock, CLOCK_PROVIDER, name = "Clock", app = "Righetta", cols = 4, rows = 2),
            WidgetChoice("builtin:calendar", "Righetta Calendar", WidgetKind.Calendar, CALENDAR_PROVIDER, name = "Calendar", app = "Righetta", cols = 4, rows = 1),
        )
        val rest = installed
            .filter { it.kind == WidgetKind.App && it.provider != CLOCK_PROVIDER && it.provider != CALENDAR_PROVIDER }
            .distinctBy { it.provider }
            .sortedBy { it.label.lowercase() }
        return builtins + rest
    }

    private inline fun <reified T : Enum<T>> enumByName(raw: String): T? =
        enumValues<T>().firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }

    private fun decodeLine(line: String): PlacedWidget? {
        val parts = line.trim().split('|', limit = 5)
        if (parts.size < 5) return null
        val slotId = parts[0].trim()
        if (slotId.isEmpty()) return null
        val kind = enumByName<WidgetKind>(parts[1]) ?: return null
        val appWidgetId = parts[2].trim().toIntOrNull() ?: UNBOUND
        val span = enumByName<WidgetSpan>(parts[3]) ?: WidgetSpan.Regular
        return PlacedWidget(
            slotId = slotId,
            kind = kind,
            appWidgetId = appWidgetId,
            span = span,
            provider = parts[4].trim(),
        )
    }
}
