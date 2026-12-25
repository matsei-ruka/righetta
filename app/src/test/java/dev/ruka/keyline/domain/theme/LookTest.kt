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
            listOf("Obsidian", "Aurora", "Atelier", "Ember", "Omarchy", "Atari"),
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
            ThemePreset.Omarchy to "omarchy",
            ThemePreset.Atari to "atari",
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
    fun thereAreFourteenThemesAndAtariIsLast() {
        assertEquals(14, ThemePreset.entries.size)
        assertEquals(14, ThemePresets.all.size)
        assertEquals(ThemePreset.Atari, ThemePreset.entries.last())
        assertEquals(14, ThemePresets.all.map { it.wallpaperId }.distinct().size)
    }

    @Test
    fun atariIsVcsCharcoalWithCrtAmberAndLegibleContrast() {
        val spec = ThemePresets.spec(ThemePreset.Atari)
        assertEquals(true, spec.palette.dark)
        assertEquals(0xFF141210, spec.palette.background)
        assertEquals(0xFFF58220, spec.palette.accent)
        assertEquals(0xFF241C16, spec.palette.chip)
        assertEquals(FontChoice.JetBrainsMono, spec.clockFont)
        assertEquals(FontChoice.JetBrainsMono, spec.uiFont)
        assertEquals("atari", spec.wallpaperId)
        assertEquals(true, contrast(spec.palette.foreground, spec.palette.background) >= 7.0)
        assertEquals(true, contrast(spec.palette.secondary, spec.palette.background) >= 7.0)
        assertEquals(true, contrast(spec.palette.tertiary, spec.palette.background) >= 4.5)
        assertEquals(true, contrast(spec.palette.accent, spec.palette.background) >= 6.0)
    }

    @Test
    fun omarchyIsTokyoNightSlateWithHyprlandBlue() {
        val spec = ThemePresets.spec(ThemePreset.Omarchy)
        assertEquals(true, spec.palette.dark)
        assertEquals(0xFF1A1B26, spec.palette.background)
        assertEquals(0xFF7AA2F7, spec.palette.accent)
        assertEquals(0xFF24283B, spec.palette.chip)
        assertEquals(0xFF414868, spec.palette.hairline)
        assertEquals(0xFFC0CAF5, spec.palette.foreground)
        assertEquals(FontChoice.JetBrainsMono, spec.clockFont)
        assertEquals(FontChoice.JetBrainsMono, spec.uiFont)
        assertEquals("omarchy", spec.wallpaperId)
        val look = ThemePresets.resolve(UserPreferences(themePreset = ThemePreset.Omarchy.name, wallpaper = true))
        assertEquals(ThemePreset.Omarchy, look.preset)
        assertEquals(BgKind.BuiltIn, look.bgKind)
        assertEquals(0xFF7AA2F7, look.palette.accent)
    }

    @Test
    fun omarchyTextIsLegibleOnItsSlate() {
        val palette = ThemePresets.spec(ThemePreset.Omarchy).palette
        assertEquals(true, contrast(palette.foreground, palette.background) >= 7.0)
        assertEquals(true, contrast(palette.secondary, palette.background) >= 7.0)
        assertEquals(true, contrast(palette.tertiary, palette.background) >= 4.5)
        assertEquals(true, contrast(palette.accent, palette.background) >= 6.0)
    }

    private fun luminance(argb: Long): Double {
        fun channel(shift: Int): Double {
            val v = ((argb shr shift) and 0xFF) / 255.0
            return if (v <= 0.03928) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }

    private fun contrast(a: Long, b: Long): Double {
        val hi = maxOf(luminance(a), luminance(b))
        val lo = minOf(luminance(a), luminance(b))
        return (hi + 0.05) / (lo + 0.05)
    }

    @Test
    fun aSavedOriginalPresetIsUnaffectedByTheNewOnes() {
        val look = ThemePresets.resolve(UserPreferences(themePreset = ThemePreset.Carbon.name, wallpaper = true))
        assertEquals(ThemePreset.Carbon, look.preset)
        assertEquals("carbon", look.wallpaperId)
        assertEquals(FontChoice.JetBrainsMono, look.clockFont)
    }
}
