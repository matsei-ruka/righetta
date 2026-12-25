package dev.ruka.keyline.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.ruka.keyline.domain.gesture.GestureMap
import dev.ruka.keyline.domain.home.FrequentApps
import dev.ruka.keyline.domain.nav.HomePanel
import dev.ruka.keyline.domain.home.LaunchHistory
import dev.ruka.keyline.domain.input.KeyboardShortcuts
import dev.ruka.keyline.domain.model.Accent
import dev.ruka.keyline.domain.model.FontScale
import dev.ruka.keyline.domain.model.PinOrder
import dev.ruka.keyline.domain.model.ThemeMode
import dev.ruka.keyline.domain.model.UserPreferences
import dev.ruka.keyline.domain.model.cycled
import dev.ruka.keyline.domain.widget.PlacedWidget
import dev.ruka.keyline.domain.widget.WidgetLayout
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** True when 0.7.7 has not yet forced the lock-screen wallpaper on. */
internal fun lockWallpaperNeedsMigration(migrated: Boolean?): Boolean = migrated != true

internal val Context.keylineDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "keyline",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class PreferencesRepository internal constructor(
    private val dataStore: DataStore<Preferences>,
) {
    constructor(context: Context) : this(context.keylineDataStore)

    val preferences: Flow<UserPreferences> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { it.toModel() }
        .distinctUntilChanged()

    suspend fun setAccent(accent: Accent) {
        dataStore.edit { prefs -> prefs[Keys.ACCENT] = accent.name }
    }

    suspend fun cycleAccent(delta: Int) {
        dataStore.edit { prefs ->
            val current = Accent.entries.firstOrNull { it.name == prefs[Keys.ACCENT] } ?: Accent.Amber
            prefs[Keys.ACCENT] = current.cycled(delta).name
        }
    }

    suspend fun cycleFont(delta: Int) {
        dataStore.edit { prefs ->
            val current = FontScale.entries.firstOrNull { it.name == prefs[Keys.FONT] } ?: FontScale.Default
            prefs[Keys.FONT] = current.cycled(delta).name
        }
    }

    suspend fun cycleTheme(delta: Int) {
        dataStore.edit { prefs ->
            val current = ThemeMode.entries.firstOrNull { it.name == prefs[Keys.THEME] } ?: ThemeMode.Dark
            prefs[Keys.THEME] = current.cycled(delta).name
        }
    }

    suspend fun cycleHomeCount(delta: Int, max: Int = FrequentApps.MAX_COUNT) {
        dataStore.edit { prefs ->
            val cap = max.coerceIn(FrequentApps.MIN_COUNT, FrequentApps.MAX_COUNT)
            val stored = prefs[Keys.HOME_COUNT] ?: FrequentApps.DEFAULT_COUNT
            val current = stored.coerceAtMost(cap)
            prefs[Keys.HOME_COUNT] = FrequentApps.stepCount(current, delta, FrequentApps.MIN_COUNT, cap)
        }
    }

    suspend fun toggleIcons() {
        dataStore.edit { prefs ->
            prefs[Keys.ICONS] = !(prefs[Keys.ICONS] ?: false)
        }
    }

    suspend fun toggleWallpaper() {
        dataStore.edit { prefs ->
            prefs[Keys.WALLPAPER] = !(prefs[Keys.WALLPAPER] ?: true)
        }
    }

    suspend fun current(): UserPreferences = preferences.first()

    suspend fun setAutoUpdateCheck(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.AUTO_UPDATE] = enabled }
    }

    /**
     * 0.7.4 and earlier saved theme_system_wallpaper as false. The 0.7.5 default
     * only applies when the key is missing, so upgraded phones never pushed.
     * The first 0.7.7 launch turns the lock-screen wallpaper on once.
     */
    suspend fun migrateLockWallpaper(): Pair<UserPreferences, Boolean> {
        val already = !lockWallpaperNeedsMigration(dataStore.data.first()[Keys.LOCK_WALLPAPER_MIGRATED])
        if (!already) {
            dataStore.edit { prefs ->
                if (prefs[Keys.LOCK_WALLPAPER_MIGRATED] != true) {
                    prefs[Keys.SYSTEM_WALLPAPER] = true
                    prefs[Keys.LOCK_WALLPAPER_MIGRATED] = true
                }
            }
        }
        return current() to !already
    }

    suspend fun setInstallPing(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.INSTALL_PING] = enabled }
    }

    suspend fun installId(): String {
        current().installId.takeIf { it.isNotBlank() }?.let { return it }
        val created = java.util.UUID.randomUUID().toString()
        dataStore.edit { prefs ->
            if (prefs[Keys.INSTALL_ID].isNullOrBlank()) prefs[Keys.INSTALL_ID] = created
        }
        return current().installId.ifBlank { created }
    }

    suspend fun setTelemetryReported(versionCode: Int) {
        dataStore.edit { prefs -> prefs[Keys.TELEMETRY_REPORTED] = versionCode }
    }

    suspend fun toggleScrubHaptics() {
        dataStore.edit { prefs ->
            prefs[Keys.SCRUB_HAPTICS] = !(prefs[Keys.SCRUB_HAPTICS] ?: true)
        }
    }

    suspend fun toggleSearchAutoOpenSingle() {
        dataStore.edit { prefs ->
            prefs[Keys.SEARCH_AUTO_OPEN_SINGLE] = !(prefs[Keys.SEARCH_AUTO_OPEN_SINGLE] ?: true)
        }
    }

    suspend fun toggleSearchShowSettings() {
        dataStore.edit { prefs ->
            prefs[Keys.SEARCH_SHOW_SETTINGS] = !(prefs[Keys.SEARCH_SHOW_SETTINGS] ?: true)
        }
    }

    suspend fun toggleLaunchOnRelease() {
        dataStore.edit { prefs ->
            prefs[Keys.LAUNCH_ON_RELEASE] = !(prefs[Keys.LAUNCH_ON_RELEASE] ?: true)
        }
    }

    suspend fun toggleAutoUpdateCheck() {
        dataStore.edit { prefs ->
            prefs[Keys.AUTO_UPDATE] = !(prefs[Keys.AUTO_UPDATE] ?: true)
        }
    }

    suspend fun setSkippedUpdate(versionCode: Int) {
        dataStore.edit { prefs -> prefs[Keys.SKIPPED_UPDATE] = versionCode }
    }

    suspend fun setUpdateOffer(json: String?) {
        dataStore.edit { prefs ->
            if (json.isNullOrBlank()) prefs.remove(Keys.UPDATE_OFFER) else prefs[Keys.UPDATE_OFFER] = json
        }
    }

    suspend fun cycleGridCount(delta: Int) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.GRID_COUNT] ?: FrequentApps.GRID_DEFAULT
            prefs[Keys.GRID_COUNT] = FrequentApps.stepCount(
                current,
                delta,
                FrequentApps.GRID_MIN,
                FrequentApps.GRID_MAX,
            )
        }
    }

    suspend fun saveDeck(panel: HomePanel, widgets: List<PlacedWidget>, seeded: Boolean) {
        dataStore.edit { prefs ->
            when (panel) {
                HomePanel.Home -> {
                    prefs[Keys.WIDGETS] = WidgetLayout.encode(widgets)
                    prefs[Keys.SEEDED] = seeded
                }
                HomePanel.Feed -> prefs[Keys.FEED_WIDGETS] = WidgetLayout.encode(widgets)
                HomePanel.Apps -> prefs[Keys.APPS_WIDGETS] = WidgetLayout.encode(widgets)
            }
        }
    }

    suspend fun cycleGesture(index: Int, delta: Int) {
        dataStore.edit { prefs ->
            val map = GestureMap.decode(prefs[Keys.GESTURES]).toMutableMap()
            val id = dev.ruka.keyline.domain.gesture.GestureId.entries.getOrNull(index) ?: return@edit
            val current = map[id]?.action ?: dev.ruka.keyline.domain.gesture.GestureAction.None
            map[id] = dev.ruka.keyline.domain.gesture.GestureBinding(GestureMap.cycle(current, delta))
            prefs[Keys.GESTURES] = GestureMap.encode(map)
        }
    }

    suspend fun setGestureExplained() {
        dataStore.edit { prefs -> prefs[Keys.GESTURE_EXPLAINED] = true }
    }

    suspend fun removeFeed(index: Int) {
        dataStore.edit { prefs ->
            val urls = lines(prefs[Keys.FEEDS]).toMutableList()
            if (index in urls.indices) {
                urls.removeAt(index)
                prefs[Keys.FEEDS] = urls.joinToString("\n")
            }
        }
    }

    suspend fun addFeed(url: String) {
        dataStore.edit { prefs ->
            val urls = lines(prefs[Keys.FEEDS]).toMutableList()
            if (url !in urls) urls.add(url)
            prefs[Keys.FEEDS] = urls.joinToString("\n")
        }
    }

    suspend fun saveTheme(next: UserPreferences) {
        val look = dev.ruka.keyline.domain.theme.ThemePresets.resolve(next)
        dataStore.edit { prefs ->
            prefs[Keys.THEME_PRESET] = next.themePreset
            prefs[Keys.ICON_STYLE] = next.iconStyle
            prefs[Keys.ICON_PACK] = next.iconPack
            prefs[Keys.CHIP_SHAPE] = next.chipShape
            prefs[Keys.CHIP_COLOR] = next.chipColor
            prefs[Keys.CLOCK_FONT] = next.clockFont
            prefs[Keys.UI_FONT] = next.uiFont
            prefs[Keys.CLOCK_SCALE] = next.clockScale
            prefs[Keys.BG_KIND] = next.bgKind
            prefs[Keys.BG_ID] = next.bgId
            prefs[Keys.BG_COLOR] = next.bgColor
            prefs[Keys.BG_COLOR_2] = next.bgColor2
            prefs[Keys.THEME_DIM] = next.themeDim
            prefs[Keys.THEME_BLUR] = next.themeBlur
            prefs[Keys.AUTO_WALLPAPER] = next.autoWallpaper
            prefs[Keys.SYSTEM_WALLPAPER] = next.systemWallpaper
            prefs[Keys.ACCENT_OVERRIDE] = next.accentOverride
            prefs[Keys.THEME] = if (look.palette.dark) ThemeMode.Dark.name else ThemeMode.Light.name
            prefs[Keys.WALLPAPER] = look.bgKind != dev.ruka.keyline.domain.theme.BgKind.Solid
            prefs[Keys.ICONS] = look.iconStyle != dev.ruka.keyline.domain.theme.IconStyle.TextOnly
        }
    }

    suspend fun setCatalogEnabled(id: String, enabled: Boolean) {
        dataStore.edit { prefs ->
            val known = dev.ruka.keyline.domain.news.FeedCatalog.sources.map { it.id }.toSet()
            val disabled = lines(prefs[Keys.FEED_DISABLED]).filter { it in known }.toMutableSet()
            if (enabled) disabled.remove(id) else if (id in known) disabled.add(id)
            prefs[Keys.FEED_DISABLED] = disabled.joinToString("\n")
        }
    }

    suspend fun addTopic(topic: String) {
        dataStore.edit { prefs ->
            val topics = lines(prefs[Keys.TOPICS]).toMutableList()
            if (topic !in topics) topics.add(topic)
            prefs[Keys.TOPICS] = topics.joinToString("\n")
        }
    }

    suspend fun saveLayout(widgets: List<PlacedWidget>, seeded: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.WIDGETS] = WidgetLayout.encode(widgets)
            prefs[Keys.SEEDED] = seeded
        }
    }

    suspend fun recordLaunch(appKey: String, atMillis: Long) {
        dataStore.edit { prefs ->
            val current = LaunchHistory.decode(prefs[Keys.LAUNCHES])
            prefs[Keys.LAUNCHES] = LaunchHistory.encode(LaunchHistory.record(current, appKey, atMillis))
        }
    }

    suspend fun togglePin(key: String) {
        dataStore.edit { prefs ->
            val order = PinOrder.decode(prefs[Keys.PINS]).toMutableList()
            if (!order.remove(key)) order.add(key)
            prefs[Keys.PINS] = PinOrder.encode(order)
        }
    }

    suspend fun hide(key: String) {
        dataStore.edit { prefs ->
            val hidden = prefs[Keys.HIDDEN].orEmpty().toMutableSet()
            hidden.add(key)
            prefs[Keys.HIDDEN] = hidden.toSet()
        }
    }

    suspend fun unhide(key: String) {
        dataStore.edit { prefs ->
            val hidden = prefs[Keys.HIDDEN].orEmpty().toMutableSet()
            hidden.remove(key)
            prefs[Keys.HIDDEN] = hidden.toSet()
        }
    }

    suspend fun setKeyboardShortcut(letter: Char, appKey: String?) {
        val norm = KeyboardShortcuts.normalizeLetter(letter) ?: return
        dataStore.edit { prefs ->
            val map = KeyboardShortcuts.decode(prefs[Keys.KEYBOARD_SHORTCUTS]).toMutableMap()
            val clean = appKey?.trim().orEmpty()
            if (clean.isEmpty()) map.remove(norm) else map[norm] = clean
            prefs[Keys.KEYBOARD_SHORTCUTS] = KeyboardShortcuts.encode(map)
        }
    }

    suspend fun toggleSearchShowContacts() {
        dataStore.edit { prefs ->
            prefs[Keys.SEARCH_SHOW_CONTACTS] = !(prefs[Keys.SEARCH_SHOW_CONTACTS] ?: true)
        }
    }

    suspend fun setSearchShowContacts(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.SEARCH_SHOW_CONTACTS] = enabled
        }
    }

    suspend fun restoreBackup(next: UserPreferences) {
        val look = dev.ruka.keyline.domain.theme.ThemePresets.resolve(next)
        dataStore.edit { prefs ->
            prefs[Keys.ACCENT] = next.accent.name
            prefs[Keys.FONT] = next.fontScale.name
            prefs[Keys.THEME] = if (look.palette.dark) ThemeMode.Dark.name else ThemeMode.Light.name
            prefs[Keys.ICONS] = next.showIcons
            prefs[Keys.WALLPAPER] = next.wallpaper
            prefs[Keys.HOME_COUNT] = FrequentApps.clampCount(next.homeCount)
            prefs[Keys.GRID_COUNT] = FrequentApps.clampGrid(next.gridCount)
            prefs[Keys.PINS] = PinOrder.encode(next.pinnedOrder)
            prefs[Keys.HIDDEN] = next.hidden.toSet()
            prefs[Keys.KEYBOARD_SHORTCUTS] = KeyboardShortcuts.encode(next.keyboardShortcuts)
            prefs[Keys.GESTURES] = GestureMap.encode(next.gestures)
            prefs[Keys.FEEDS] = next.feedUrls.joinToString("\n")
            prefs[Keys.TOPICS] = next.feedTopics.joinToString("\n")
            prefs[Keys.FEED_DISABLED] = next.disabledFeeds.joinToString("\n")
            prefs[Keys.THEME_PRESET] = next.themePreset
            prefs[Keys.ICON_STYLE] = next.iconStyle
            prefs[Keys.ICON_PACK] = next.iconPack
            prefs[Keys.CHIP_SHAPE] = next.chipShape
            prefs[Keys.CHIP_COLOR] = next.chipColor
            prefs[Keys.CLOCK_FONT] = next.clockFont
            prefs[Keys.UI_FONT] = next.uiFont
            prefs[Keys.CLOCK_SCALE] = next.clockScale.coerceIn(80, 140)
            prefs[Keys.BG_KIND] = next.bgKind
            prefs[Keys.BG_ID] = next.bgId
            prefs[Keys.BG_COLOR] = next.bgColor
            prefs[Keys.BG_COLOR_2] = next.bgColor2
            prefs[Keys.THEME_DIM] = next.themeDim
            prefs[Keys.THEME_BLUR] = next.themeBlur
            prefs[Keys.AUTO_WALLPAPER] = next.autoWallpaper
            prefs[Keys.SYSTEM_WALLPAPER] = next.systemWallpaper
            prefs[Keys.ACCENT_OVERRIDE] = next.accentOverride
            prefs[Keys.AUTO_UPDATE] = next.autoUpdateCheck
            prefs[Keys.INSTALL_PING] = next.installPing
            prefs[Keys.SCRUB_HAPTICS] = next.scrubHaptics
            prefs[Keys.LAUNCH_ON_RELEASE] = next.launchOnRelease
            prefs[Keys.SEARCH_AUTO_OPEN_SINGLE] = next.searchAutoOpenSingle
            prefs[Keys.SEARCH_SHOW_SETTINGS] = next.searchShowSettings
            prefs[Keys.SEARCH_SHOW_CONTACTS] = next.searchShowContacts
        }
    }

    suspend fun removeMissing(pinKeys: Collection<String>, hiddenKeys: Collection<String>) {
        if (pinKeys.isEmpty() && hiddenKeys.isEmpty()) return
        dataStore.edit { prefs ->
            if (pinKeys.isNotEmpty()) {
                val drop = pinKeys.toSet()
                val order = PinOrder.decode(prefs[Keys.PINS]).filter { it !in drop }
                prefs[Keys.PINS] = PinOrder.encode(order)
            }
            if (hiddenKeys.isNotEmpty()) {
                val hidden = prefs[Keys.HIDDEN].orEmpty().toMutableSet()
                hidden.removeAll(hiddenKeys.toSet())
                prefs[Keys.HIDDEN] = hidden.toSet()
            }
        }
    }

    private fun Preferences.toModel(): UserPreferences = UserPreferences(
        accent = Accent.entries.firstOrNull { it.name == this[Keys.ACCENT] } ?: Accent.Amber,
        fontScale = FontScale.entries.firstOrNull { it.name == this[Keys.FONT] } ?: FontScale.Default,
        theme = ThemeMode.entries.firstOrNull { it.name == this[Keys.THEME] } ?: ThemeMode.Dark,
        showIcons = this[Keys.ICONS] ?: false,
        wallpaper = this[Keys.WALLPAPER] ?: true,
        homeCount = FrequentApps.clampCount(this[Keys.HOME_COUNT] ?: FrequentApps.DEFAULT_COUNT),
        pinnedOrder = PinOrder.decode(this[Keys.PINS]),
        hidden = this[Keys.HIDDEN]?.toSet().orEmpty(),
        widgets = WidgetLayout.decode(this[Keys.WIDGETS]),
        widgetsSeeded = this[Keys.SEEDED] ?: false,
        launches = LaunchHistory.decode(this[Keys.LAUNCHES]),
        autoUpdateCheck = this[Keys.AUTO_UPDATE] ?: true,
        installPing = this[Keys.INSTALL_PING] ?: true,
        installId = this[Keys.INSTALL_ID].orEmpty(),
        telemetryReportedVersion = this[Keys.TELEMETRY_REPORTED],
        skippedUpdateCode = this[Keys.SKIPPED_UPDATE] ?: 0,
        updateOfferJson = this[Keys.UPDATE_OFFER],
        gridCount = FrequentApps.clampGrid(this[Keys.GRID_COUNT] ?: FrequentApps.GRID_DEFAULT),
        feedWidgets = WidgetLayout.decode(this[Keys.FEED_WIDGETS]),
        appsWidgets = WidgetLayout.decode(this[Keys.APPS_WIDGETS]),
        gestures = GestureMap.decode(this[Keys.GESTURES]),
        feedUrls = lines(this[Keys.FEEDS]),
        feedTopics = lines(this[Keys.TOPICS]),
        gestureExplained = this[Keys.GESTURE_EXPLAINED] ?: false,
        disabledFeeds = lines(this[Keys.FEED_DISABLED]).toSet(),
        themePreset = this[Keys.THEME_PRESET].orEmpty(),
        iconStyle = this[Keys.ICON_STYLE].orEmpty(),
        iconPack = this[Keys.ICON_PACK].orEmpty(),
        chipShape = this[Keys.CHIP_SHAPE].orEmpty(),
        chipColor = this[Keys.CHIP_COLOR] ?: 0L,
        clockFont = this[Keys.CLOCK_FONT].orEmpty(),
        uiFont = this[Keys.UI_FONT].orEmpty(),
        clockScale = this[Keys.CLOCK_SCALE] ?: 100,
        bgKind = this[Keys.BG_KIND].orEmpty(),
        bgId = this[Keys.BG_ID].orEmpty(),
        bgColor = this[Keys.BG_COLOR] ?: 0L,
        bgColor2 = this[Keys.BG_COLOR_2] ?: 0L,
        themeDim = this[Keys.THEME_DIM] ?: -1,
        themeBlur = this[Keys.THEME_BLUR] ?: -1,
        autoWallpaper = this[Keys.AUTO_WALLPAPER] ?: false,
        systemWallpaper = this[Keys.SYSTEM_WALLPAPER] ?: true,
        accentOverride = this[Keys.ACCENT_OVERRIDE] ?: 0L,
        scrubHaptics = this[Keys.SCRUB_HAPTICS] ?: true,
        launchOnRelease = this[Keys.LAUNCH_ON_RELEASE] ?: true,
        searchAutoOpenSingle = this[Keys.SEARCH_AUTO_OPEN_SINGLE] ?: true,
        searchShowSettings = this[Keys.SEARCH_SHOW_SETTINGS] ?: true,
        searchShowContacts = this[Keys.SEARCH_SHOW_CONTACTS] ?: true,
        keyboardShortcuts = KeyboardShortcuts.decode(this[Keys.KEYBOARD_SHORTCUTS]),
    )

    private fun lines(raw: String?): List<String> =
        raw?.lineSequence()?.map { it.trim() }?.filter { it.isNotEmpty() }?.distinct()?.toList().orEmpty()

    private object Keys {
        val ACCENT = stringPreferencesKey("accent")
        val FONT = stringPreferencesKey("font_scale")
        val THEME = stringPreferencesKey("theme")
        val ICONS = booleanPreferencesKey("show_icons")
        val WALLPAPER = booleanPreferencesKey("wallpaper")
        val HOME_COUNT = intPreferencesKey("home_count")
        val PINS = stringPreferencesKey("pinned_order")
        val HIDDEN = stringSetPreferencesKey("hidden")
        val WIDGETS = stringPreferencesKey("widget_layout")
        val SEEDED = booleanPreferencesKey("widgets_seeded")
        val LAUNCHES = stringPreferencesKey("launch_history")
        val AUTO_UPDATE = booleanPreferencesKey("auto_update_check")
        val INSTALL_PING = booleanPreferencesKey("install_ping")
        val INSTALL_ID = stringPreferencesKey("install_id")
        val TELEMETRY_REPORTED = intPreferencesKey("telemetry_reported_version")
        val SKIPPED_UPDATE = intPreferencesKey("skipped_update_code")
        val UPDATE_OFFER = stringPreferencesKey("update_offer")
        val GRID_COUNT = intPreferencesKey("grid_count")
        val FEED_WIDGETS = stringPreferencesKey("feed_widgets")
        val APPS_WIDGETS = stringPreferencesKey("apps_widgets")
        val GESTURES = stringPreferencesKey("gestures")
        val FEEDS = stringPreferencesKey("feed_urls")
        val TOPICS = stringPreferencesKey("feed_topics")
        val FEED_DISABLED = stringPreferencesKey("feed_disabled")
        val THEME_PRESET = stringPreferencesKey("theme_preset")
        val ICON_STYLE = stringPreferencesKey("theme_icon_style")
        val ICON_PACK = stringPreferencesKey("theme_icon_pack")
        val CHIP_SHAPE = stringPreferencesKey("theme_chip_shape")
        val CHIP_COLOR = longPreferencesKey("theme_chip_color")
        val CLOCK_FONT = stringPreferencesKey("theme_clock_font")
        val UI_FONT = stringPreferencesKey("theme_ui_font")
        val CLOCK_SCALE = intPreferencesKey("theme_clock_scale")
        val BG_KIND = stringPreferencesKey("theme_bg_kind")
        val BG_ID = stringPreferencesKey("theme_bg_id")
        val BG_COLOR = longPreferencesKey("theme_bg_color")
        val BG_COLOR_2 = longPreferencesKey("theme_bg_color_2")
        val THEME_DIM = intPreferencesKey("theme_dim")
        val THEME_BLUR = intPreferencesKey("theme_blur")
        val AUTO_WALLPAPER = booleanPreferencesKey("theme_auto_wallpaper")
        val SYSTEM_WALLPAPER = booleanPreferencesKey("theme_system_wallpaper")
        val LOCK_WALLPAPER_MIGRATED = booleanPreferencesKey("lock_wallpaper_migrated_077")
        val ACCENT_OVERRIDE = longPreferencesKey("theme_accent_override")
        val GESTURE_EXPLAINED = booleanPreferencesKey("gesture_explained")
        val SCRUB_HAPTICS = booleanPreferencesKey("scrub_haptics")
        val LAUNCH_ON_RELEASE = booleanPreferencesKey("launch_on_release")
        val SEARCH_AUTO_OPEN_SINGLE = booleanPreferencesKey("search_auto_open_single")
        val SEARCH_SHOW_SETTINGS = booleanPreferencesKey("search_show_settings")
        val SEARCH_SHOW_CONTACTS = booleanPreferencesKey("search_show_contacts")
        val KEYBOARD_SHORTCUTS = stringPreferencesKey("keyboard_shortcuts")
    }
}
