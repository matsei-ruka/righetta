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

    @Test
    fun theOriginalEightPresetsKeepTheirOrderAndIds() {
        assertEquals(
            listOf("DefaultDark", "DefaultLight", "Dusk", "Midnight", "Peach", "Forest", "Riviera", "Carbon"),
            ThemePreset.entries.take(8).map { it.name },
        )
        assertEquals(
            listOf("classic-dark", "classic-light", "dusk", "midnight", "peach", "forest", "riviera", "carbon"),
            ThemePresets.all.take(8).map { it.wallpaperId },
        )
    }

    @Test
    fun theModernPresetsAreAppendedAfterTheOriginalOnes() {
        assertEquals(
            listOf("Obsidian", "Aurora", "Atelier", "Ember"),
            ThemePreset.entries.drop(8).map { it.name },
        )
        assertEquals(ThemePreset.entries.size, ThemePresets.all.size)
        assertEquals(ThemePreset.entries.toList(), ThemePresets.all.map { it.preset })
    }

    @Test
    fun everyModernPresetResolvesToItsOwnLook() {
        val expected = mapOf(
            ThemePreset.Obsidian to "obsidian",
            ThemePreset.Aurora to "aurora",
            ThemePreset.Atelier to "swiss",
            ThemePreset.Ember to "ember",
        )
        expected.forEach { (preset, wallpaper) ->
            val look = ThemePresets.resolve(UserPreferences(themePreset = preset.name, wallpaper = true))
            assertEquals(preset, look.preset)
            assertEquals(wallpaper, look.wallpaperId)
            assertEquals(BgKind.BuiltIn, look.bgKind)
        }
        assertEquals(false, ThemePresets.spec(ThemePreset.Atelier).palette.dark)
        assertEquals(true, ThemePresets.spec(ThemePreset.Obsidian).palette.dark)
    }

    @Test
    fun aSavedOriginalPresetIsUnaffectedByTheNewOnes() {
        val look = ThemePresets.resolve(UserPreferences(themePreset = ThemePreset.Carbon.name, wallpaper = true))
        assertEquals(ThemePreset.Carbon, look.preset)
        assertEquals("carbon", look.wallpaperId)
        assertEquals(FontChoice.JetBrainsMono, look.clockFont)
    }
}
