package dev.ruka.keyline.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class PreferencesModelTest {
    @Test
    fun accentAndFontWrap() {
        assertEquals(Accent.Ice, Accent.Amber.cycled(1))
        assertEquals(Accent.Violet, Accent.Amber.cycled(-1))
        assertEquals(Accent.Amber, Accent.Violet.cycled(1))
        assertEquals(FontScale.Large, FontScale.Default.cycled(1))
        assertEquals(FontScale.Small, FontScale.Default.cycled(-1))
        assertEquals(FontScale.Small, FontScale.Large.cycled(1))
        assertEquals(FontScale.Default, FontScale.Large.cycled(-1))
    }

    @Test
    fun pinOrderKeepsSequenceAndDropsBlanks() {
        val chrome = componentKey("com.android.chrome", "com.google.android.apps.chrome.Main")
        val maps = componentKey("com.google.android.apps.maps", "com.google.android.maps.MapsActivity")
        val encoded = PinOrder.encode(listOf(chrome, "  ", maps, chrome))
        assertEquals(listOf(chrome, maps), PinOrder.decode(encoded))
        assertEquals(emptyList<String>(), PinOrder.decode(null))
        assertEquals(emptyList<String>(), PinOrder.decode(" \n "))
    }
}
