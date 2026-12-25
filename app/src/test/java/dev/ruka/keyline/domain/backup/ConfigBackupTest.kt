package dev.ruka.keyline.domain.backup

import dev.ruka.keyline.domain.model.Accent
import dev.ruka.keyline.domain.model.FontScale
import dev.ruka.keyline.domain.model.ThemeMode
import dev.ruka.keyline.domain.model.UserPreferences
import dev.ruka.keyline.domain.theme.ThemePreset
import dev.ruka.keyline.domain.widget.WidgetLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigBackupTest {
    @Test
    fun roundTripPreservesAllPortablePreferencesAndWidgetMeta() {
        val original = UserPreferences(
            accent = Accent.Ice,
            fontScale = FontScale.Large,
            theme = ThemeMode.Dark,
            showIcons = true,
            wallpaper = true,
            homeCount = 6,
            gridCount = 16,
            pinnedOrder = listOf("com.a/.Main", "com.b/.Home"),
            hidden = setOf("com.hidden/.App"),
            widgets = WidgetLayout.seed(),
            themePreset = ThemePreset.Atari.name,
            keyboardShortcuts = mapOf('C' to "com.chrome/.Main", 'M' to "com.maps/.Main"),
            feedUrls = listOf("https://example.com/rss"),
            disabledFeeds = setOf("techcrunch"),
            searchAutoOpenSingle = false,
            searchShowSettings = true,
            searchShowContacts = true,
            scrubHaptics = false,
        )

        val json = ConfigBackup.encode(original, appVersion = "0.7.15", exportedAtMillis = 1_700_000_000_000L)
        val decoded = ConfigBackup.decode(json, current = UserPreferences())
        assertTrue(decoded is ConfigBackup.DecodeResult.Ok)
        val summary = (decoded as ConfigBackup.DecodeResult.Ok).summary
        assertEquals(ThemePreset.Atari.name, summary.preferences.themePreset)
        assertEquals(Accent.Ice, summary.preferences.accent)
        assertEquals(FontScale.Large, summary.preferences.fontScale)
        assertEquals(6, summary.preferences.homeCount)
        assertEquals(16, summary.preferences.gridCount)
        assertEquals(listOf("com.a/.Main", "com.b/.Home"), summary.preferences.pinnedOrder)
        assertEquals(setOf("com.hidden/.App"), summary.preferences.hidden)
        assertEquals(mapOf('C' to "com.chrome/.Main", 'M' to "com.maps/.Main"), summary.preferences.keyboardShortcuts)
        assertEquals(listOf("https://example.com/rss"), summary.preferences.feedUrls)
        assertEquals(setOf("techcrunch"), summary.preferences.disabledFeeds)
        assertEquals(false, summary.preferences.searchAutoOpenSingle)
        assertEquals(false, summary.preferences.scrubHaptics)
        assertEquals(2, summary.pinCount)
        assertEquals(2, summary.shortcutCount)
        assertEquals(1, summary.hiddenCount)
        assertTrue(summary.widgetMetaCount >= 1)
        assertTrue(summary.describe().contains("2 pins"))
        assertTrue(summary.describe().contains("2 shortcuts"))
    }

    @Test
    fun partialBackupFallsBackToCurrentValues() {
        val current = UserPreferences(
            themePreset = ThemePreset.Omarchy.name,
            pinnedOrder = listOf("com.keep/.Pin"),
            homeCount = 7,
        )
        val minimal = """{"schemaVersion": 1, "shortcuts": {"w": "com.whatsapp/.Main"}}"""
        val decoded = ConfigBackup.decode(minimal, current)
        assertTrue(decoded is ConfigBackup.DecodeResult.Ok)
        val prefs = (decoded as ConfigBackup.DecodeResult.Ok).summary.preferences
        assertEquals(ThemePreset.Omarchy.name, prefs.themePreset)
        assertEquals(listOf("com.keep/.Pin"), prefs.pinnedOrder)
        assertEquals(mapOf('W' to "com.whatsapp/.Main"), prefs.keyboardShortcuts)
    }

    @Test
    fun rejectsMalformedOrFutureBackups() {
        assertTrue(ConfigBackup.decode("") is ConfigBackup.DecodeResult.Error)
        assertTrue(ConfigBackup.decode("{not json") is ConfigBackup.DecodeResult.Error)
        assertTrue(ConfigBackup.decode("""{"foo": "bar"}""") is ConfigBackup.DecodeResult.Error)
        assertTrue(ConfigBackup.decode("""{"schemaVersion": 99, "theme": {}}""") is ConfigBackup.DecodeResult.Error)
        assertTrue(ConfigBackup.decode("""{"schemaVersion": 1}""") is ConfigBackup.DecodeResult.Error)
    }
}
