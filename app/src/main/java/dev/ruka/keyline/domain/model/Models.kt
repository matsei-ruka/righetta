package dev.ruka.keyline.domain.model

import dev.ruka.keyline.domain.gesture.GestureBinding
import dev.ruka.keyline.domain.gesture.GestureId
import dev.ruka.keyline.domain.gesture.GestureMap
import dev.ruka.keyline.domain.home.LaunchEvent
import dev.ruka.keyline.domain.nav.HomePanel
import dev.ruka.keyline.domain.widget.PlacedWidget

/**
 * One thing Righetta can search for.
 *
 * Installed apps are the only source in this version. A contact, a setting,
 * or a shortcut can join the same list later: give it an id, a title, and any
 * extra words worth matching, then map the chosen id to a [LauncherAction].
 */
data class SearchItem(
    val id: String,
    val title: String,
    val keywords: List<String> = emptyList(),
)

/**
 * Something the launcher can do with a search result.
 * Today that is opening an activity. Later entries can place a call or run a shortcut.
 */
sealed interface LauncherAction {
    data class StartActivity(
        val packageName: String,
        val activityName: String,
    ) : LauncherAction
}

data class AppRecord(
    val key: String,
    val label: String,
    val packageName: String,
    val activityName: String,
    val subtitle: String? = null,
) {
    fun toSearchItem(): SearchItem = SearchItem(
        id = key,
        title = label,
        keywords = listOf(packageName.substringAfterLast('.')),
    )

    fun launchAction(): LauncherAction = LauncherAction.StartActivity(
        packageName = packageName,
        activityName = activityName,
    )
}

/** Stable id for a launcher activity. Package and class names do not contain newlines. */
fun componentKey(packageName: String, activityName: String): String = "$packageName/$activityName"

enum class Accent(val argb: Long, val inkArgb: Long) {
    Amber(0xFFE6A85C, 0xFF8A5A12),
    Ice(0xFFA9D4E8, 0xFF1E5F82),
    Lime(0xFFC5D68A, 0xFF4E6420),
    Rose(0xFFE7A8A1, 0xFF8A3E3A),
    Violet(0xFFD0C0F0, 0xFF5A4588),
}

enum class ThemeMode {
    Dark,
    Light,
}

enum class FontScale(val multiplier: Float) {
    Small(0.88f),
    Default(1f),
    Large(1.18f),
}

fun Accent.cycled(delta: Int): Accent = step(Accent.entries, ordinal, delta)

fun FontScale.cycled(delta: Int): FontScale = step(FontScale.entries, ordinal, delta)

fun ThemeMode.cycled(delta: Int): ThemeMode = step(ThemeMode.entries, ordinal, delta)

data class UserPreferences(
    val accent: Accent = Accent.Amber,
    val fontScale: FontScale = FontScale.Default,
    val theme: ThemeMode = ThemeMode.Dark,
    val showIcons: Boolean = false,
    val wallpaper: Boolean = true,
    val homeCount: Int = 5,
    val pinnedOrder: List<String> = emptyList(),
    val hidden: Set<String> = emptySet(),
    val widgets: List<PlacedWidget> = emptyList(),
    val widgetsSeeded: Boolean = false,
    val launches: List<LaunchEvent> = emptyList(),
    val autoUpdateCheck: Boolean = true,
    val installPing: Boolean = true,
    val installId: String = "",
    val telemetryReportedVersion: Int? = null,
    val skippedUpdateCode: Int = 0,
    val updateOfferJson: String? = null,
    val gridCount: Int = 12,
    val feedWidgets: List<PlacedWidget> = emptyList(),
    val appsWidgets: List<PlacedWidget> = emptyList(),
    val gestures: Map<GestureId, GestureBinding> = GestureMap.defaults(),
    val feedUrls: List<String> = emptyList(),
    val feedTopics: List<String> = emptyList(),
    val gestureExplained: Boolean = false,
    val disabledFeeds: Set<String> = emptySet(),
    val themePreset: String = "",
    val iconStyle: String = "",
    val iconPack: String = "",
    val chipShape: String = "",
    val chipColor: Long = 0L,
    val clockFont: String = "",
    val uiFont: String = "",
    val clockScale: Int = 100,
    val bgKind: String = "",
    val bgId: String = "",
    val bgColor: Long = 0L,
    val bgColor2: Long = 0L,
    val themeDim: Int = -1,
    val themeBlur: Int = -1,
    val autoWallpaper: Boolean = false,
    val systemWallpaper: Boolean = true,
    val accentOverride: Long = 0L,
    val scrubHaptics: Boolean = true,
    val launchOnRelease: Boolean = true,
    val searchAutoOpenSingle: Boolean = true,
    val searchShowSettings: Boolean = true,
    val searchShowContacts: Boolean = true,
    val keyboardShortcuts: Map<Char, String> = emptyMap(),
) {
    fun deck(panel: HomePanel): List<PlacedWidget> = when (panel) {
        HomePanel.Home -> widgets
        HomePanel.Feed -> feedWidgets
        HomePanel.Apps -> appsWidgets
    }

    fun withDeck(panel: HomePanel, next: List<PlacedWidget>): UserPreferences = when (panel) {
        HomePanel.Home -> copy(widgets = next)
        HomePanel.Feed -> copy(feedWidgets = next)
        HomePanel.Apps -> copy(appsWidgets = next)
    }
}

/**
 * Pin order is a single preference string so it survives as a sequence.
 * String sets in DataStore do not keep order.
 */
object PinOrder {
    fun encode(keys: List<String>): String = keys.joinToString("\n") { it.replace("\n", "") }

    fun decode(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        val seen = LinkedHashSet<String>()
        raw.lineSequence().forEach { line ->
            val key = line.trim()
            if (key.isNotEmpty()) seen.add(key)
        }
        return seen.toList()
    }
}

private fun <T> step(values: List<T>, ordinal: Int, delta: Int): T {
    val index = ((ordinal + delta) % values.size + values.size) % values.size
    return values[index]
}
