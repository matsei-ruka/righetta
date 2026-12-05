package dev.ruka.keyline.domain.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetLayoutTest {
    @Test
    fun seedPutsClockAboveCalendar() {
        val seeded = WidgetLayout.seed()
        assertEquals(listOf(WidgetKind.Clock, WidgetKind.Calendar), seeded.map { it.kind })
        assertEquals(WidgetSpan.Regular, seeded[0].span)
        assertTrue(WidgetLayout.decode(WidgetLayout.encode(seeded)).containsAll(seeded))
        assertEquals(seeded, WidgetLayout.decode(WidgetLayout.encode(seeded)))
    }

    @Test
    fun roundTripKeepsOrderSpanAndProvider() {
        val widgets = listOf(
            PlacedWidget("clock", WidgetKind.Clock, provider = WidgetLayout.CLOCK_PROVIDER, span = WidgetSpan.Tall),
            PlacedWidget("w-1", WidgetKind.App, appWidgetId = 7, provider = "com.example/com.example.Weather", span = WidgetSpan.Compact),
            PlacedWidget("calendar", WidgetKind.Calendar, provider = WidgetLayout.CALENDAR_PROVIDER),
        )
        assertEquals(widgets, WidgetLayout.decode(WidgetLayout.encode(widgets)))
    }

    @Test
    fun decodeDropsBlankAndBrokenLinesAndDuplicateIds() {
        val raw = """
            clock|CLOCK|-1|REGULAR|${WidgetLayout.CLOCK_PROVIDER}
            
            not-a-widget
            clock|CLOCK|-1|REGULAR|duplicate
            w-9|APP|4|COMPACT|com.example/com.example.One
        """.trimIndent()
        val decoded = WidgetLayout.decode(raw)
        assertEquals(listOf("clock", "w-9"), decoded.map { it.slotId })
        assertEquals(4, decoded[1].appWidgetId)
        assertEquals(WidgetSpan.Compact, decoded[1].span)
    }

    @Test
    fun moveSwapsWithTheNeighborAndStopsAtTheEnds() {
        val widgets = listOf(clock(), calendar(), app("a"), app("b"))
        assertEquals(listOf("calendar", "clock", "a", "b"), WidgetLayout.move(widgets, 0, 1).map { it.slotId })
        assertEquals(listOf("clock", "calendar", "b", "a"), WidgetLayout.move(widgets, 3, -1).map { it.slotId })
        assertEquals(widgets.map { it.slotId }, WidgetLayout.move(widgets, 0, -1).map { it.slotId })
        assertEquals(widgets.map { it.slotId }, WidgetLayout.move(widgets, 3, 1).map { it.slotId })
        assertEquals(widgets, WidgetLayout.move(widgets, 9, 1))
    }

    @Test
    fun removeAndResizeKeepTheOthersInOrder() {
        val widgets = listOf(clock(), calendar())
        assertEquals(listOf("calendar"), WidgetLayout.remove(widgets, 0).map { it.slotId })
        assertEquals(WidgetSpan.Tall, WidgetLayout.resize(widgets, 0).first().span)
        assertEquals(WidgetSpan.Compact, WidgetLayout.resize(WidgetLayout.resize(widgets, 1), 1)[1].span)
        assertEquals(widgets, WidgetLayout.remove(widgets, 4))
    }

    @Test
    fun appendRefusesASecondClock() {
        val widgets = WidgetLayout.seed()
        val again = WidgetLayout.append(widgets, clock().copy(slotId = "clock-2"))
        assertEquals(2, again.size)
        val added = WidgetLayout.append(widgets, app("extra"))
        assertEquals(3, added.size)
        assertEquals("extra", added.last().slotId)
    }

    @Test
    fun catalogKeepsBuiltinsFirst() {
        val installed = listOf(
            WidgetChoice("com.b/B", "Beta", WidgetKind.App, "com.b/B"),
            WidgetChoice("com.a/A", "Alpha", WidgetKind.App, "com.a/A"),
            WidgetChoice("ours", "Righetta Clock", WidgetKind.App, WidgetLayout.CLOCK_PROVIDER),
        )
        val catalog = WidgetLayout.catalog(installed)
        assertEquals(listOf(WidgetKind.Clock, WidgetKind.Calendar, WidgetKind.App, WidgetKind.App), catalog.map { it.kind })
        assertEquals(listOf("Alpha", "Beta"), catalog.drop(2).map { it.label })
        assertFalse(catalog.any { it.provider == WidgetLayout.CLOCK_PROVIDER && it.kind == WidgetKind.App })
    }

    private fun clock() = PlacedWidget("clock", WidgetKind.Clock, provider = WidgetLayout.CLOCK_PROVIDER)
    private fun calendar() = PlacedWidget("calendar", WidgetKind.Calendar, provider = WidgetLayout.CALENDAR_PROVIDER)
    private fun app(id: String) = PlacedWidget(id, WidgetKind.App, appWidgetId = 1, provider = "com.example/$id")
}
