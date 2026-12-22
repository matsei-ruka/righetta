package dev.ruka.keyline.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeMenuTest {
    @Test
    fun numbersAndLettersPickTheSameRows() {
        assertEquals(0, homeMenuShortcut("1", false))
        assertEquals(0, homeMenuShortcut("S", false))
        assertEquals(1, homeMenuShortcut("2", false))
        assertEquals(1, homeMenuShortcut("w", false))
        assertEquals(2, homeMenuShortcut("3", false))
        assertEquals(2, homeMenuShortcut("T", false))
    }

    @Test
    fun aAddsAWidgetOnlyWhileEditing() {
        assertEquals(1, homeMenuShortcut("a", true))
        assertNull(homeMenuShortcut("a", false))
    }

    @Test
    fun otherKeysDoNothing() {
        assertNull(homeMenuShortcut("x", false))
        assertNull(homeMenuShortcut("4", false))
        assertNull(homeMenuShortcut("", false))
    }
}
