package dev.ruka.keyline.domain.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetProvidersTest {
    private fun choice(
        flat: String = "com.example/com.example.W",
        className: String = "com.example.W",
        label: String? = "Weather",
        app: String? = "Example",
        home: Boolean = true,
    ) = WidgetProviders.choice(flat, className, label, app, home)

    @Test
    fun listsAHomeScreenProviderWithItsAppName() {
        val row = choice()!!
        assertEquals("Weather · Example", row.label)
        assertEquals(WidgetKind.App, row.kind)
        assertEquals("com.example/com.example.W", row.provider)
    }

    @Test
    fun doesNotRepeatTheAppNameWhenTheLabelHasIt() {
        assertEquals("Example Clock", choice(label = "Example Clock")!!.label)
    }

    @Test
    fun aMissingLabelFallsBackToTheClassNameInsteadOfDroppingTheRow() {
        assertEquals("W · Example", choice(label = null)!!.label)
        assertEquals("W", choice(label = " ", app = null)!!.label)
    }

    @Test
    fun skipsLockScreenOnlyProviders() {
        assertNull(choice(home = false))
    }

    @Test
    fun righettasOwnWidgetsComeFromTheBuiltInRowsOnly() {
        assertNull(choice(flat = WidgetLayout.CLOCK_PROVIDER))
        assertNull(choice(flat = WidgetLayout.CALENDAR_PROVIDER))
    }

    @Test
    fun catalogAlwaysStartsWithRighettaClockAndCalendar() {
        val empty = WidgetLayout.catalog(emptyList())
        assertEquals(listOf("Righetta Clock", "Righetta Calendar"), empty.map { it.label })
        val third = choice()!!
        val full = WidgetLayout.catalog(listOf(third, third))
        assertEquals(3, full.size)
        assertTrue(full.last().kind == WidgetKind.App)
        assertNotNull(full.firstOrNull { it.kind == WidgetKind.Clock })
    }
}
