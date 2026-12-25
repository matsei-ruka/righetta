package dev.ruka.keyline.ui

import dev.ruka.keyline.domain.gesture.GestureId
import dev.ruka.keyline.domain.home.CalendarEvent
import dev.ruka.keyline.domain.nav.HomePanel
import dev.ruka.keyline.domain.news.Article
import dev.ruka.keyline.domain.input.KeyCommand
import dev.ruka.keyline.domain.model.AppRecord
import dev.ruka.keyline.data.contacts.ContactHit
import dev.ruka.keyline.domain.search.QuickCalculator
import dev.ruka.keyline.domain.search.SettingsIndex
import dev.ruka.keyline.domain.model.UserPreferences
import dev.ruka.keyline.domain.nav.NavState
import dev.ruka.keyline.domain.update.UpdateManifest
import dev.ruka.keyline.domain.widget.WidgetChoice
import dev.ruka.keyline.update.UpdateStatus

enum class UpdateConsoleMode { Check, Install, Review }

enum class Notice {
    OpenFailed,
    SaveFailed,
    WallpaperApplied,
    WallpaperRefused,
    BackupExported,
    BackupRestored,
    BackupFailed,
}

data class LauncherUiState(
    val nav: NavState = NavState(),
    val loading: Boolean = true,
    val loadFailed: Boolean = false,
    val notice: Notice? = null,
    val noticeDetail: String? = null,
    val preferences: UserPreferences = UserPreferences(),
    val pins: List<AppRecord> = emptyList(),
    val homeApps: List<AppRecord> = emptyList(),
    val allApps: List<AppRecord> = emptyList(),
    val results: List<AppRecord> = emptyList(),
    val calcResult: QuickCalculator.Result? = null,
    val contactResults: List<ContactHit> = emptyList(),
    val contactsGranted: Boolean = false,
    val settingResults: List<SettingsIndex.Match> = emptyList(),
    val hidden: List<AppRecord> = emptyList(),
    val upcoming: List<CalendarEvent> = emptyList(),
    val calendarGranted: Boolean = false,
    val usageGranted: Boolean = false,
    val providers: List<WidgetChoice> = emptyList(),
    val pickerResults: List<WidgetChoice> = emptyList(),
    val actionKey: String? = null,
    val actionApp: AppRecord? = null,
    val pinFlashPinned: Boolean? = null,
    val updateOffer: UpdateManifest? = null,
    val updateStatus: UpdateStatus = UpdateStatus.Idle,
    val updateConsole: UpdateConsoleMode? = null,
    val gridApps: List<AppRecord> = emptyList(),
    val articles: List<Article> = emptyList(),
    val newsOffline: Boolean = false,
    val newsLoading: Boolean = false,
    val newsFailed: Int = 0,
    val gestureHint: Boolean = false,
    val homeFit: Int = dev.ruka.keyline.domain.home.FrequentApps.MAX_COUNT,
    val iconPacks: List<dev.ruka.keyline.data.icons.IconPackInfo> = emptyList(),
)

interface LauncherActions {
    fun onCommand(command: KeyCommand)

    /**
     * While set, [onCommand] offers the key here first.
     * Return true to consume it. Used by the home long-press menu.
     */
    fun setKeyOverlay(handler: ((KeyCommand) -> Boolean)?) {}
    fun showHome()
    fun showApps()
    fun showSettings()
    fun refresh()
    fun onPinClick(index: Int)
    fun onPinLongClick(index: Int)
    fun onHomeSelect(index: Int) {}
    fun onResultClick(index: Int)
    fun onResultSelect(index: Int) {}
    fun onResultLongClick(index: Int)
    fun onHiddenClick(index: Int)
    fun onSettingsClick(row: Int)
    fun onSettingsAdjust(row: Int, delta: Int) {}
    fun onActionClick(index: Int)
    fun onWidgetClick(index: Int)
    fun onWidgetLongClick(index: Int)
    fun onWidgetMove(index: Int, delta: Int) {}
    fun onWidgetReplace(index: Int) {}
    fun onWidgetRemove(index: Int) {}
    fun onWidgetResize(index: Int) {}
    fun onWidgetAdd(at: Int) {}
    fun onWidgetPanel(panel: HomePanel) {}
    fun onPickerPlace(delta: Int) {}
    fun onCalendarClick()
    fun onEventClick(index: Int)
    fun onPickerClick(index: Int)
    fun acceptUpdate() {}
    fun openUpdateCheck() {}
    fun openUpdateLog() {}
    fun closeUpdateConsole() {}
    fun retryUpdateConsole() {}
    fun resumeInstallPermission() {}
    fun deferUpdate() {}
    fun skipUpdate() {}
    fun showPanel(panel: HomePanel) {}
    fun onGridClick(index: Int) {}
    fun onGridLongClick(index: Int) {}
    fun openClock() {}
    fun openCalendar() {}
    fun performGesture(id: GestureId) {}
    fun openArticle(link: String) {}
    fun refreshNews(force: Boolean) {}
    fun cycleGesture(index: Int, delta: Int) {}
    fun onFeedRow(index: Int) {}
    fun dismissGestureHint() {}
    fun openAccessibilitySettings() {}
    fun reportHomeFit(count: Int) {}
    fun showThemes() {}
    fun showThemeCustom() {}
    fun onThemeFocused(index: Int) {}
    fun applyTheme(index: Int) {}
    fun onThemeAdjust(row: Int, delta: Int) {}
    fun onBuiltinWallpaper(id: String) {}
    fun showShortcuts() {}
    fun setKeyboardShortcut(letter: Char, appKey: String?) {}
    fun copyCalcResult() {}
    fun callContact(contact: ContactHit) {}
    fun smsContact(contact: ContactHit) {}
    fun openContact(contact: ContactHit) {}
    fun showBackup() {}
    fun exportBackup() {}
    fun importBackup() {}
}
