package dev.ruka.keyline.domain.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class WidgetPlacementTest {
    private fun clock() = PlacedWidget("clock", WidgetKind.Clock, provider = WidgetLayout.CLOCK_PROVIDER)
    private fun calendar() = PlacedWidget("calendar", WidgetKind.Calendar, provider = WidgetLayout.CALENDAR_PROVIDER)
    private fun app(id: String, appWidgetId: Int = 1) =
        PlacedWidget(id, WidgetKind.App, appWidgetId = appWidgetId, provider = "com.example/com.example.$id")

    @Test
    fun insertPutsAWidgetAtTheChosenPosition() {
        val deck = listOf(clock(), calendar())
        assertEquals(listOf("w", "clock", "calendar"), WidgetLayout.insert(deck, 0, app("w")).map { it.slotId })
        assertEquals(listOf("clock", "w", "calendar"), WidgetLayout.insert(deck, 1, app("w")).map { it.slotId })
        assertEquals(listOf("clock", "calendar", "w"), WidgetLayout.insert(deck, 2, app("w")).map { it.slotId })
    }

    @Test
    fun insertClampsAnOutOfRangePositionAndAppendIsTheBottom() {
        val deck = listOf(clock())
        assertEquals(listOf("w", "clock"), WidgetLayout.insert(deck, -4, app("w")).map { it.slotId })
        assertEquals(listOf("clock", "w"), WidgetLayout.insert(deck, 40, app("w")).map { it.slotId })
        assertEquals(listOf("clock", "w"), WidgetLayout.append(deck, app("w")).map { it.slotId })
    }

    @Test
    fun insertRefusesASecondClockOrADuplicateSlot() {
        val deck = listOf(clock(), app("w"))
        assertSame(deck, WidgetLayout.insert(deck, 0, clock().copy(slotId = "other")))
        assertSame(deck, WidgetLayout.insert(deck, 0, app("w", 9)))
    }

    @Test
    fun replaceSwapsInTheSamePositionAndKeepsTheRestInOrder() {
        val deck = listOf(clock(), app("old", 5), calendar())
        val next = WidgetLayout.replace(deck, 1, app("new", 6))
        assertEquals(listOf("clock", "new", "calendar"), next.map { it.slotId })
        assertEquals(6, next[1].appWidgetId)
    }

    @Test
    fun replaceAllowsTheSameBuiltinKindOnItselfButNotAsATwin() {
        val deck = listOf(clock(), calendar())
        val clockAgain = clock().copy(slotId = "again")
        assertEquals(listOf("again", "calendar"), WidgetLayout.replace(deck, 0, clockAgain).map { it.slotId })
        assertSame(deck, WidgetLayout.replace(deck, 1, clockAgain))
        assertSame(deck, WidgetLayout.replace(deck, 7, app("x")))
    }

    @Test
    fun cellsComeFromTheProviderTargetOrTheMinimumSize() {
        assertEquals(4, WidgetSizes.cells(minDp = 250, targetCells = 4))
        assertEquals(4, WidgetSizes.cells(minDp = 250))
        assertEquals(2, WidgetSizes.cells(minDp = 110))
        assertEquals(1, WidgetSizes.cells(minDp = 40))
        assertEquals(0, WidgetSizes.cells(minDp = 0))
        assertEquals(8, WidgetSizes.cells(minDp = 5000))
    }

    @Test
    fun aChoiceShowsItsSizeAsColumnsByRows() {
        val sized = WidgetProviders.choice("a/b.C", "b.C", "Weather", "Meteo", homeScreen = true, cols = 4, rows = 2)
        assertNotNull(sized)
        assertEquals("4×2", sized!!.sizeLabel)
        assertEquals("Weather", sized.name)
        assertEquals("Meteo", sized.app)
        assertEquals("", WidgetProviders.choice("a/b.C", "b.C", "Weather", "Meteo", homeScreen = true)!!.sizeLabel)
        assertNull(WidgetProviders.choice("a/b.C", "b.C", "Glance", null, homeScreen = false))
    }

    @Test
    fun theBuiltInCatalogRowsCarryASizeAndAppName() {
        val clockRow = WidgetLayout.catalog(emptyList()).first { it.kind == WidgetKind.Clock }
        assertEquals("Righetta", clockRow.app)
        assertEquals("4×2", clockRow.sizeLabel)
    }
}
