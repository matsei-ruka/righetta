package dev.ruka.keyline.domain.theme

import dev.ruka.keyline.domain.model.ThemeMode
import dev.ruka.keyline.domain.model.UserPreferences
import org.junit.Assert.assertEquals
import org.junit.Test

class LookTest {
    @Test
    fun aSavedDarkThemeWithoutAPresetStaysTextOnly() {
        val look = ThemePresets.resolve(UserPreferences(theme = ThemeMode.Dark, showIcons = false))
        assertEquals(ThemePreset.DefaultDark, look.preset)
        assertEquals(IconStyle.TextOnly, look.iconStyle)
    }

    @Test
    fun anAppliedPresetUsesItsOwnIconStyle() {
        val look = ThemePresets.resolve(UserPreferences(themePreset = ThemePreset.Dusk.name, showIcons = false))
        assertEquals(ThemePreset.Dusk, look.preset)
        assertEquals(IconStyle.OutlineChip, look.iconStyle)
        assertEquals(FontChoice.Fredoka, look.clockFont)
    }
}