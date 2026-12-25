package dev.ruka.keyline.domain.nav

import dev.ruka.keyline.domain.input.KeyCommand

/**
 * Where the launcher is. The reducer owns transitions; the ViewModel performs effects.
 * A future per-key shortcut becomes a new [KeyCommand] handled here.
 */
enum class Page {
    Home,
    Apps,
    Settings,
    Hidden,
    Actions,
    Widgets,
    WidgetPicker,
    Gestures,
    Feeds,
    Themes,
    ThemeCustom,
    Shortcuts,
    Backup,
}

enum class HomePanel {
    Feed,
    Home,
    Apps,
}

object SettingsRows {
    const val ACCENT = 0
    const val FONT = 1
    const val HIDDEN = 2
    const val THEME = 3
    const val WALLPAPER = 4
    const val HOME_COUNT = 5
    const val ICONS = 6
    const val USAGE = 7
    const val AUTO_UPDATE = 8
    const val CHECK_UPDATE = 9
    const val INSTALL_PING = 10
    const val GRID_COUNT = 11
    const val GESTURES = 12
    const val FEEDS = 13
    const val THEMES = 14
    const val SCRUB_HAPTICS = 15
    const val LAUNCH_ON_RELEASE = 16
    const val AUTO_OPEN_SINGLE = 17
    const val SHOW_SETTINGS = 18
    const val SHOW_CONTACTS = 19
    const val SHORTCUTS = 20
    const val BACKUP = 21
    const val UPDATE_LOG = 22
    const val COUNT = 23
}

object ActionRows {
    const val PIN = 0
    const val HIDE = 1
    const val INFO = 2
    const val UNINSTALL = 3
    const val COUNT = 4
}

data class NavState(
    val page: Page = Page.Home,
    val pinSelection: Int = 0,
    val query: String = "",
    val listSelection: Int = 0,
    val settingsRow: Int = 0,
    val hiddenSelection: Int = 0,
    val actionSelection: Int = 0,
    val actionOrigin: Page = Page.Home,
    val widgetSelection: Int = 0,
    val pickerQuery: String = "",
    val pickerSelection: Int = 0,
    /** Where a new widget goes in the target panel's list; -1 is the bottom. */
    val pickerInsert: Int = -1,
    /** Index of the widget being replaced, or -1 when the picker is adding. */
    val pickerReplace: Int = -1,
    val eventFocus: Int = -1,
    val panel: HomePanel = HomePanel.Home,
    val gestureRow: Int = 0,
    val feedRow: Int = 0,
    /** Story the keyboard is on in the Stories panel. */
    val feedFocus: Int = 0,
    /** App tile the keyboard is on in the Apps panel. */
    val gridFocus: Int = 0,
    val feedQuery: String = "",
    val feedAdding: Boolean = false,
    val feedTopic: Boolean = false,
    val themeIndex: Int = 0,
    val themeCustomFocus: Boolean = false,
    val themeRow: Int = 0,
    val shortcutRow: Int = 0,
    val backupRow: Int = 0,
)

data class NavContext(
    val pinCount: Int,
    val resultCount: Int,
    val appResultCount: Int = -1,
    val hiddenCount: Int,
    val settingsRowCount: Int = SettingsRows.COUNT,
    val widgetCount: Int = 0,
    val pickerCount: Int = 0,
    val eventCount: Int = 0,
    val feedRowCount: Int = 1,
    val catalogCount: Int = 0,
    val customFeedCount: Int = 0,
    val storyCount: Int = 0,
    val gridCount: Int = 0,
)

sealed interface Effect {
    data object None : Effect
    data class LaunchPin(val index: Int) : Effect
    data class LaunchShortcut(val letter: Char) : Effect
    data class LaunchResult(val index: Int) : Effect
    data class OpenEvent(val index: Int) : Effect
    data class OpenStory(val index: Int) : Effect
    data class LaunchGrid(val index: Int) : Effect
    data object ShowActions : Effect
    data object TogglePin : Effect
    data object Hide : Effect
    data class Unhide(val index: Int) : Effect
    data object AppInfo : Effect
    data object Uninstall : Effect
    data class CycleAccent(val delta: Int) : Effect
    data class CycleFont(val delta: Int) : Effect
    data class CycleTheme(val delta: Int) : Effect
    data class CycleHomeCount(val delta: Int) : Effect
    data object ToggleIcons : Effect
    data object ToggleScrubHaptics : Effect
    data object ToggleLaunchOnRelease : Effect
    data object ToggleAutoOpenSingle : Effect
    data object ToggleShowSettings : Effect
    data object ToggleShowContacts : Effect
    data object ExportBackup : Effect
    data object ImportBackup : Effect
    data object ToggleWallpaper : Effect
    data object OpenUsageAccess : Effect
    data object ToggleAutoUpdate : Effect
    data object CheckForUpdate : Effect
    data object ToggleInstallPing : Effect
    data object ShowUpdateLog : Effect
    data class CycleGridCount(val delta: Int) : Effect
    data class CycleGesture(val delta: Int) : Effect
    data class CommitFeed(val text: String, val topic: Boolean) : Effect
    data class RemoveFeed(val index: Int) : Effect
    data class SetCatalogFeed(val index: Int, val enabled: Boolean?) : Effect
    data class ApplyPreset(val index: Int) : Effect
    data class AdjustTheme(val row: Int, val delta: Int) : Effect
    data object PickWallpaper : Effect
    data object PushSystemWallpaper : Effect
    data class MoveWidget(val index: Int, val delta: Int) : Effect
    data class RemoveWidget(val index: Int) : Effect
    data class ResizeWidget(val index: Int) : Effect
    /** Opens the picker to add a widget at [at] (0 is the top, -1 the bottom). */
    data class AddWidget(val at: Int = -1) : Effect
    data class ReplaceWidget(val index: Int) : Effect
    data class PickProvider(val index: Int) : Effect
}

data class NavOutcome(
    val state: NavState,
    val effect: Effect,
)

object NavReducer {
    const val MAX_QUERY_LENGTH = 48

    /** The Apps panel lays its tiles out four to a row. */
    const val GRID_COLUMNS = 4

    fun reduce(state: NavState, command: KeyCommand, context: NavContext): NavOutcome {
        if (command is KeyCommand.Unhandled) return NavOutcome(state, Effect.None)
        if (command is KeyCommand.Shortcut) {
            return if (state.page == Page.Home && state.panel == HomePanel.Home) {
                NavOutcome(state, Effect.LaunchShortcut(command.letter))
            } else {
                NavOutcome(state, Effect.None)
            }
        }
        return when (state.page) {
            Page.Home -> reduceHome(state, command, context)
            Page.Apps -> reduceApps(state, command, context)
            Page.Settings -> reduceSettings(state, command, context)
            Page.Hidden -> reduceHidden(state, command, context)
            Page.Actions -> reduceActions(state, command)
            Page.Widgets -> reduceWidgets(state, command, context)
            Page.WidgetPicker -> reducePicker(state, command, context)
            Page.Gestures -> reduceGestures(state, command)
            Page.Feeds -> reduceFeeds(state, command, context)
            Page.Themes -> reduceThemes(state, command)
            Page.ThemeCustom -> reduceThemeCustom(state, command)
            Page.Shortcuts -> reduceShortcuts(state, command)
            Page.Backup -> reduceBackup(state, command)
        }
    }

    private fun reduceThemes(state: NavState, command: KeyCommand): NavOutcome {
        val last = dev.ruka.keyline.domain.theme.ThemePreset.entries.lastIndex
        return when (command) {
            KeyCommand.Left -> NavOutcome(state.copy(themeIndex = (state.themeIndex - 1).coerceIn(0, last), themeCustomFocus = false), Effect.None)
            KeyCommand.Right -> NavOutcome(state.copy(themeIndex = (state.themeIndex + 1).coerceIn(0, last), themeCustomFocus = false), Effect.None)
            KeyCommand.Down -> NavOutcome(state.copy(themeCustomFocus = true), Effect.None)
            KeyCommand.Up -> NavOutcome(state.copy(themeCustomFocus = false), Effect.None)
            KeyCommand.Confirm -> if (state.themeCustomFocus) {
                NavOutcome(state.copy(page = Page.ThemeCustom, themeRow = 0), Effect.None)
            } else {
                NavOutcome(state, Effect.ApplyPreset(state.themeIndex))
            }
            KeyCommand.Back, KeyCommand.Menu -> NavOutcome(state.copy(page = Page.Settings, settingsRow = SettingsRows.THEMES), Effect.None)
            else -> NavOutcome(state, Effect.None)
        }
    }

    private fun reduceThemeCustom(state: NavState, command: KeyCommand): NavOutcome {
        val rows = 12
        return when (command) {
            KeyCommand.Up -> NavOutcome(state.copy(themeRow = (state.themeRow - 1).clampIndex(rows)), Effect.None)
            KeyCommand.Down -> NavOutcome(state.copy(themeRow = (state.themeRow + 1).clampIndex(rows)), Effect.None)
            KeyCommand.Left -> NavOutcome(state, Effect.AdjustTheme(state.themeRow, -1))
            KeyCommand.Right -> NavOutcome(state, Effect.AdjustTheme(state.themeRow, 1))
            KeyCommand.Confirm -> when (state.themeRow) {
                6 -> NavOutcome(state, Effect.PickWallpaper)
                10 -> NavOutcome(state, Effect.AdjustTheme(state.themeRow, 1))
                else -> NavOutcome(state, Effect.AdjustTheme(state.themeRow, 1))
            }
            KeyCommand.Back, KeyCommand.Menu -> NavOutcome(state.copy(page = Page.Themes), Effect.None)
            else -> NavOutcome(state, Effect.None)
        }
    }

    private fun reduceShortcuts(state: NavState, command: KeyCommand): NavOutcome {
        val rows = dev.ruka.keyline.domain.input.KeyboardShortcuts.LETTERS.size
        return when (command) {
            KeyCommand.Up -> NavOutcome(state.copy(shortcutRow = (state.shortcutRow - 1).clampIndex(rows)), Effect.None)
            KeyCommand.Down -> NavOutcome(state.copy(shortcutRow = (state.shortcutRow + 1).clampIndex(rows)), Effect.None)
            KeyCommand.Back, KeyCommand.Menu -> NavOutcome(state.copy(page = Page.Settings, settingsRow = SettingsRows.SHORTCUTS), Effect.None)
            else -> NavOutcome(state, Effect.None)
        }
    }

    private fun reduceBackup(state: NavState, command: KeyCommand): NavOutcome {
        return when (command) {
            KeyCommand.Up -> NavOutcome(state.copy(backupRow = (state.backupRow - 1).clampIndex(2)), Effect.None)
            KeyCommand.Down -> NavOutcome(state.copy(backupRow = (state.backupRow + 1).clampIndex(2)), Effect.None)
            KeyCommand.Confirm -> NavOutcome(state, if (state.backupRow == 0) Effect.ExportBackup else Effect.ImportBackup)
            KeyCommand.Back, KeyCommand.Menu -> NavOutcome(state.copy(page = Page.Settings, settingsRow = SettingsRows.BACKUP), Effect.None)
            else -> NavOutcome(state, Effect.None)
        }
    }

    private fun reduceHome(state: NavState, command: KeyCommand, context: NavContext): NavOutcome {
        return when (command) {
            is KeyCommand.Type -> {
                if (command.text.isBlank()) NavOutcome(state, Effect.None)
                else NavOutcome(
                    state.copy(page = Page.Apps, query = command.text.take(MAX_QUERY_LENGTH), listSelection = 0),
                    Effect.None,
                )
            }
            KeyCommand.Backspace -> NavOutcome(state, Effect.None)
            KeyCommand.Confirm -> when (state.panel) {
                HomePanel.Home -> confirmHome(state, context)
                HomePanel.Feed -> if (context.storyCount <= 0) NavOutcome(state, Effect.None)
                else NavOutcome(state, Effect.OpenStory(state.feedFocus.clampIndex(context.storyCount)))
                HomePanel.Apps -> if (context.gridCount <= 0) NavOutcome(state, Effect.None)
                else NavOutcome(state, Effect.LaunchGrid(state.gridFocus.clampIndex(context.gridCount)))
            }
            KeyCommand.Up -> NavOutcome(moveFocus(state, context, -1, vertical = true), Effect.None)
            KeyCommand.Down -> NavOutcome(moveFocus(state, context, 1, vertical = true), Effect.None)
            KeyCommand.Left -> NavOutcome(moveFocus(state, context, -1, vertical = false), Effect.None)
            KeyCommand.Right -> if (state.panel == HomePanel.Home) openActions(state, Page.Home, context.pinCount)
            else NavOutcome(moveFocus(state, context, 1, vertical = false), Effect.None)
            KeyCommand.OpenList -> NavOutcome(
                state.copy(page = Page.Apps, query = "", listSelection = 0),
                Effect.None,
            )
            KeyCommand.Menu -> NavOutcome(state.copy(page = Page.Settings, settingsRow = 0), Effect.None)
            KeyCommand.Back -> {
                if (state.panel == HomePanel.Home) NavOutcome(state, Effect.None)
                else NavOutcome(state.copy(panel = HomePanel.Home), Effect.None)
            }
            KeyCommand.PanelPrevious -> NavOutcome(state.copy(panel = state.panel.step(-1)), Effect.None)
            KeyCommand.PanelNext -> NavOutcome(state.copy(panel = state.panel.step(1)), Effect.None)
            KeyCommand.EditWidgets -> NavOutcome(state.copy(page = Page.Widgets, widgetSelection = 0), Effect.None)
            KeyCommand.Insert -> NavOutcome(
                state.copy(page = Page.Widgets, widgetSelection = 0),
                Effect.AddWidget(-1),
            )
            is KeyCommand.Shortcut, KeyCommand.Unhandled -> NavOutcome(state, Effect.None)
        }
    }

    private fun reduceApps(state: NavState, command: KeyCommand, context: NavContext): NavOutcome {
        return when (command) {
            is KeyCommand.Type -> {
                if (command.text.isEmpty() || (state.query.isEmpty() && command.text.isBlank())) {
                    NavOutcome(state, Effect.None)
                } else if (!state.query.canAppend(command.text)) {
                    NavOutcome(state, Effect.None)
                } else {
                    NavOutcome(state.copy(query = state.query + command.text, listSelection = 0), Effect.None)
                }
            }
            KeyCommand.Backspace -> {
                if (state.query.isEmpty()) NavOutcome(state.goHome(), Effect.None)
                else NavOutcome(state.copy(query = state.query.dropLastCodePoint(), listSelection = 0), Effect.None)
            }
            KeyCommand.Confirm -> {
                if (context.resultCount <= 0) NavOutcome(state, Effect.None)
                else NavOutcome(state, Effect.LaunchResult(state.listSelection.clampIndex(context.resultCount)))
            }
            KeyCommand.Up -> NavOutcome(
                state.copy(listSelection = (state.listSelection - 1).clampIndex(context.resultCount)),
                Effect.None,
            )
            KeyCommand.Down -> NavOutcome(
                state.copy(listSelection = (state.listSelection + 1).clampIndex(context.resultCount)),
                Effect.None,
            )
            KeyCommand.Left -> NavOutcome(state, Effect.None)
            KeyCommand.Right -> {
                val apps = context.appHits()
                if (apps <= 0 || state.listSelection >= apps) NavOutcome(state, Effect.None)
                else openActions(state, Page.Apps, apps)
            }
            KeyCommand.OpenList -> NavOutcome(state.goHome(), Effect.None)
            KeyCommand.Menu -> NavOutcome(state.copy(page = Page.Settings, settingsRow = 0), Effect.None)
            KeyCommand.Back -> NavOutcome(state.goHome(), Effect.None)
            KeyCommand.EditWidgets -> openWidgets(state)
            KeyCommand.Insert -> NavOutcome(state, Effect.None)
            KeyCommand.PanelPrevious, KeyCommand.PanelNext, is KeyCommand.Shortcut, KeyCommand.Unhandled -> NavOutcome(state, Effect.None)
        }
    }

    private fun reduceSettings(state: NavState, command: KeyCommand, context: NavContext): NavOutcome {
        return when (command) {
            is KeyCommand.Type, KeyCommand.Backspace -> NavOutcome(state, Effect.None)
            KeyCommand.Confirm -> when (state.settingsRow.clampIndex(context.settingsRowCount)) {
                SettingsRows.ACCENT -> NavOutcome(state, Effect.CycleAccent(1))
                SettingsRows.FONT -> NavOutcome(state, Effect.CycleFont(1))
                SettingsRows.THEME -> NavOutcome(state, Effect.CycleTheme(1))
                SettingsRows.WALLPAPER -> NavOutcome(state, Effect.ToggleWallpaper)
                SettingsRows.HOME_COUNT -> NavOutcome(state, Effect.CycleHomeCount(1))
                SettingsRows.ICONS -> NavOutcome(state, Effect.ToggleIcons)
                SettingsRows.USAGE -> NavOutcome(state, Effect.OpenUsageAccess)
                SettingsRows.AUTO_UPDATE -> NavOutcome(state, Effect.ToggleAutoUpdate)
                SettingsRows.CHECK_UPDATE -> NavOutcome(state, Effect.CheckForUpdate)
                SettingsRows.INSTALL_PING -> NavOutcome(state, Effect.ToggleInstallPing)
                SettingsRows.GRID_COUNT -> NavOutcome(state, Effect.CycleGridCount(1))
                SettingsRows.GESTURES -> NavOutcome(state.copy(page = Page.Gestures, gestureRow = 0), Effect.None)
                SettingsRows.FEEDS -> NavOutcome(state.copy(page = Page.Feeds, feedRow = 0, feedQuery = "", feedAdding = false), Effect.None)
                SettingsRows.THEMES -> NavOutcome(state.copy(page = Page.Themes, themeCustomFocus = false), Effect.None)
                SettingsRows.SCRUB_HAPTICS -> NavOutcome(state, Effect.ToggleScrubHaptics)
                SettingsRows.LAUNCH_ON_RELEASE -> NavOutcome(state, Effect.ToggleLaunchOnRelease)
                SettingsRows.AUTO_OPEN_SINGLE -> NavOutcome(state, Effect.ToggleAutoOpenSingle)
                SettingsRows.SHOW_SETTINGS -> NavOutcome(state, Effect.ToggleShowSettings)
                SettingsRows.SHOW_CONTACTS -> NavOutcome(state, Effect.ToggleShowContacts)
                SettingsRows.SHORTCUTS -> NavOutcome(state.copy(page = Page.Shortcuts, shortcutRow = 0), Effect.None)
                SettingsRows.BACKUP -> NavOutcome(state.copy(page = Page.Backup, backupRow = 0), Effect.None)
                SettingsRows.UPDATE_LOG -> NavOutcome(state, Effect.ShowUpdateLog)
                SettingsRows.HIDDEN -> NavOutcome(
                    state.copy(page = Page.Hidden, hiddenSelection = 0),
                    Effect.None,
                )
                else -> NavOutcome(state, Effect.None)
            }
            KeyCommand.Up -> NavOutcome(
                state.copy(settingsRow = (state.settingsRow - 1).clampIndex(context.settingsRowCount)),
                Effect.None,
            )
            KeyCommand.Down -> NavOutcome(
                state.copy(settingsRow = (state.settingsRow + 1).clampIndex(context.settingsRowCount)),
                Effect.None,
            )
            KeyCommand.Left -> cycleSettings(state, -1)
            KeyCommand.Right -> cycleSettings(state, 1)
            KeyCommand.OpenList -> NavOutcome(
                state.copy(page = Page.Apps, query = "", listSelection = 0),
                Effect.None,
            )
            KeyCommand.Menu, KeyCommand.Back -> NavOutcome(state.goHome(), Effect.None)
            KeyCommand.EditWidgets -> openWidgets(state)
            KeyCommand.Insert -> NavOutcome(state, Effect.None)
            KeyCommand.PanelPrevious, KeyCommand.PanelNext, is KeyCommand.Shortcut, KeyCommand.Unhandled -> NavOutcome(state, Effect.None)
        }
    }

    private fun reduceHidden(state: NavState, command: KeyCommand, context: NavContext): NavOutcome {
        return when (command) {
            is KeyCommand.Type, KeyCommand.Backspace, KeyCommand.Left, KeyCommand.Right -> {
                NavOutcome(state, Effect.None)
            }
            KeyCommand.Confirm -> {
                if (context.hiddenCount <= 0) NavOutcome(state, Effect.None)
                else NavOutcome(state, Effect.Unhide(state.hiddenSelection.clampIndex(context.hiddenCount)))
            }
            KeyCommand.Up -> NavOutcome(
                state.copy(hiddenSelection = (state.hiddenSelection - 1).clampIndex(context.hiddenCount)),
                Effect.None,
            )
            KeyCommand.Down -> NavOutcome(
                state.copy(hiddenSelection = (state.hiddenSelection + 1).clampIndex(context.hiddenCount)),
                Effect.None,
            )
            KeyCommand.OpenList -> NavOutcome(
                state.copy(page = Page.Apps, query = "", listSelection = 0),
                Effect.None,
            )
            KeyCommand.Menu, KeyCommand.Back -> NavOutcome(
                state.copy(page = Page.Settings, settingsRow = SettingsRows.HIDDEN),
                Effect.None,
            )
            KeyCommand.EditWidgets -> openWidgets(state)
            KeyCommand.Insert -> NavOutcome(state, Effect.None)
            KeyCommand.PanelPrevious, KeyCommand.PanelNext, is KeyCommand.Shortcut, KeyCommand.Unhandled -> NavOutcome(state, Effect.None)
        }
    }

    private fun reduceActions(state: NavState, command: KeyCommand): NavOutcome {
        return when (command) {
            is KeyCommand.Type, KeyCommand.Backspace, KeyCommand.Right -> NavOutcome(state, Effect.None)
            KeyCommand.Confirm -> {
                val effect = when (state.actionSelection.clampIndex(ActionRows.COUNT)) {
                    ActionRows.PIN -> Effect.TogglePin
                    ActionRows.HIDE -> Effect.Hide
                    ActionRows.INFO -> Effect.AppInfo
                    ActionRows.UNINSTALL -> Effect.Uninstall
                    else -> Effect.None
                }
                NavOutcome(state.atOrigin(), effect)
            }
            KeyCommand.Up -> NavOutcome(
                state.copy(actionSelection = (state.actionSelection - 1).clampIndex(ActionRows.COUNT)),
                Effect.None,
            )
            KeyCommand.Down -> NavOutcome(
                state.copy(actionSelection = (state.actionSelection + 1).clampIndex(ActionRows.COUNT)),
                Effect.None,
            )
            KeyCommand.Left, KeyCommand.Back -> NavOutcome(state.atOrigin(), Effect.None)
            KeyCommand.OpenList -> NavOutcome(
                state.copy(page = Page.Apps, query = "", listSelection = 0),
                Effect.None,
            )
            KeyCommand.Menu -> NavOutcome(state.copy(page = Page.Settings, settingsRow = 0), Effect.None)
            KeyCommand.EditWidgets -> openWidgets(state)
            KeyCommand.Insert -> NavOutcome(state, Effect.None)
            KeyCommand.PanelPrevious, KeyCommand.PanelNext, is KeyCommand.Shortcut, KeyCommand.Unhandled -> NavOutcome(state, Effect.None)
        }
    }

    private fun reduceWidgets(state: NavState, command: KeyCommand, context: NavContext): NavOutcome {
        val index = state.widgetSelection.clampIndex(context.widgetCount)
        return when (command) {
            is KeyCommand.Type -> widgetShortcut(state, command.text, index, context.widgetCount)
            KeyCommand.PanelPrevious -> NavOutcome(state.copy(panel = state.panel.step(-1), widgetSelection = 0), Effect.None)
            KeyCommand.PanelNext -> NavOutcome(state.copy(panel = state.panel.step(1), widgetSelection = 0), Effect.None)
            is KeyCommand.Shortcut, KeyCommand.Unhandled -> NavOutcome(state, Effect.None)
            KeyCommand.Up -> NavOutcome(
                state.copy(widgetSelection = (index - 1).clampIndex(context.widgetCount)),
                Effect.None,
            )
            KeyCommand.Down -> NavOutcome(
                state.copy(widgetSelection = (index + 1).clampIndex(context.widgetCount)),
                Effect.None,
            )
            KeyCommand.Left -> moveWidget(state, index, -1, context.widgetCount)
            KeyCommand.Right -> moveWidget(state, index, 1, context.widgetCount)
            KeyCommand.Confirm -> {
                if (context.widgetCount <= 0) NavOutcome(state, Effect.None)
                else NavOutcome(state, Effect.ResizeWidget(index))
            }
            KeyCommand.Backspace -> {
                if (context.widgetCount <= 0) NavOutcome(state, Effect.None)
                else NavOutcome(state, Effect.RemoveWidget(index))
            }
            KeyCommand.Insert -> NavOutcome(state, Effect.AddWidget(addAfter(index, context.widgetCount)))
            KeyCommand.EditWidgets, KeyCommand.Back, KeyCommand.OpenList -> NavOutcome(state.goHome(), Effect.None)
            KeyCommand.Menu -> NavOutcome(state.copy(page = Page.Settings, settingsRow = 0), Effect.None)
        }
    }

    /** New widgets go right below the selected one, or at the top of an empty list. */
    private fun addAfter(index: Int, count: Int): Int = if (count <= 0) 0 else (index + 1).coerceAtMost(count)

    private fun widgetShortcut(state: NavState, text: String, index: Int, count: Int): NavOutcome {
        val none = NavOutcome(state, Effect.None)
        return when (text.lowercase()) {
            "1" -> NavOutcome(state.copy(panel = HomePanel.Feed, widgetSelection = 0), Effect.None)
            "2" -> NavOutcome(state.copy(panel = HomePanel.Home, widgetSelection = 0), Effect.None)
            "3" -> NavOutcome(state.copy(panel = HomePanel.Apps, widgetSelection = 0), Effect.None)
            "a" -> NavOutcome(state, Effect.AddWidget(addAfter(index, count)))
            "t" -> NavOutcome(state, Effect.AddWidget(0))
            "b" -> NavOutcome(state, Effect.AddWidget(-1))
            "k", "u" -> moveWidget(state, index, -1, count)
            "j", "d" -> moveWidget(state, index, 1, count)
            "r" -> if (count <= 0) none else NavOutcome(state, Effect.ReplaceWidget(index))
            "x" -> if (count <= 0) none else NavOutcome(state, Effect.RemoveWidget(index))
            "s" -> if (count <= 0) none else NavOutcome(state, Effect.ResizeWidget(index))
            else -> none
        }
    }

    /** Where the picker will put a new widget, with the bottom (-1) resolved against [count]. */
    fun insertPosition(insert: Int, count: Int): Int = if (insert < 0) count else insert.coerceIn(0, count)

    private fun reducePicker(state: NavState, command: KeyCommand, context: NavContext): NavOutcome {
        return when (command) {
            is KeyCommand.Type -> {
                if (command.text.isEmpty() || (state.pickerQuery.isEmpty() && command.text.isBlank())) {
                    NavOutcome(state, Effect.None)
                } else if (state.pickerQuery.length >= MAX_QUERY_LENGTH) {
                    NavOutcome(state, Effect.None)
                } else {
                    NavOutcome(state.copy(pickerQuery = state.pickerQuery + command.text, pickerSelection = 0), Effect.None)
                }
            }
            KeyCommand.Backspace -> {
                if (state.pickerQuery.isEmpty()) NavOutcome(state.copy(page = Page.Widgets), Effect.None)
                else NavOutcome(state.copy(pickerQuery = state.pickerQuery.dropLastCodePoint(), pickerSelection = 0), Effect.None)
            }
            KeyCommand.Up -> NavOutcome(
                state.copy(pickerSelection = (state.pickerSelection - 1).clampIndex(context.pickerCount)),
                Effect.None,
            )
            KeyCommand.Down -> NavOutcome(
                state.copy(pickerSelection = (state.pickerSelection + 1).clampIndex(context.pickerCount)),
                Effect.None,
            )
            KeyCommand.Confirm, KeyCommand.Insert -> {
                if (context.pickerCount <= 0) NavOutcome(state, Effect.None)
                else NavOutcome(state, Effect.PickProvider(state.pickerSelection.clampIndex(context.pickerCount)))
            }
            KeyCommand.Back, KeyCommand.EditWidgets -> NavOutcome(
                state.copy(page = Page.Widgets, pickerQuery = "", pickerReplace = -1, pickerInsert = -1),
                Effect.None,
            )
            KeyCommand.Left, KeyCommand.Right -> {
                if (state.pickerReplace >= 0) {
                    NavOutcome(state, Effect.None)
                } else {
                    val delta = if (command == KeyCommand.Left) -1 else 1
                    val next = (insertPosition(state.pickerInsert, context.widgetCount) + delta).coerceIn(0, context.widgetCount)
                    NavOutcome(state.copy(pickerInsert = next), Effect.None)
                }
            }
            KeyCommand.PanelPrevious, KeyCommand.PanelNext -> {
                if (state.pickerReplace >= 0) {
                    NavOutcome(state, Effect.None)
                } else {
                    val delta = if (command == KeyCommand.PanelPrevious) -1 else 1
                    NavOutcome(state.copy(panel = state.panel.step(delta), pickerInsert = -1), Effect.None)
                }
            }
            KeyCommand.OpenList, KeyCommand.Menu, is KeyCommand.Shortcut, KeyCommand.Unhandled -> {
                NavOutcome(state, Effect.None)
            }
        }
    }

    private fun moveWidget(state: NavState, index: Int, delta: Int, count: Int): NavOutcome {
        if (count <= 0 || index !in 0 until count) return NavOutcome(state, Effect.None)
        val target = (index + delta).coerceIn(0, count - 1)
        return NavOutcome(
            state.copy(widgetSelection = target),
            Effect.MoveWidget(index, delta),
        )
    }

    private fun openWidgets(state: NavState): NavOutcome =
        NavOutcome(state.copy(page = Page.Widgets, widgetSelection = state.widgetSelection), Effect.None)

    private fun confirmHome(state: NavState, context: NavContext): NavOutcome {
        if (state.eventFocus >= 0 && context.eventCount > 0) {
            return NavOutcome(state, Effect.OpenEvent(state.eventFocus.clampIndex(context.eventCount)))
        }
        if (context.pinCount <= 0) return NavOutcome(state, Effect.None)
        return NavOutcome(state, Effect.LaunchPin(state.pinSelection.clampIndex(context.pinCount)))
    }

    /**
     * Arrow keys follow the panel on screen: stories go up and down, the app grid moves in
     * both directions, and the centre keeps its pinned apps and calendar events.
     */
    private fun moveFocus(state: NavState, context: NavContext, delta: Int, vertical: Boolean): NavState =
        when (state.panel) {
            HomePanel.Home -> if (vertical) moveHomeFocus(state, context, delta) else state
            HomePanel.Feed -> if (vertical) {
                state.copy(feedFocus = (state.feedFocus.clampIndex(context.storyCount) + delta).clampIndex(context.storyCount))
            } else {
                state
            }
            HomePanel.Apps -> {
                val step = if (vertical) delta * GRID_COLUMNS else delta
                val current = state.gridFocus.clampIndex(context.gridCount)
                val next = current + step
                // Moving past an edge stays put instead of jumping to the far end.
                when {
                    next < 0 -> state
                    next < context.gridCount -> state.copy(gridFocus = next)
                    // A shorter last row: drop to its final tile rather than ignore the key.
                    vertical && delta > 0 && current / GRID_COLUMNS < (context.gridCount - 1) / GRID_COLUMNS ->
                        state.copy(gridFocus = context.gridCount - 1)
                    else -> state
                }
            }
        }

    private fun moveHomeFocus(state: NavState, context: NavContext, delta: Int): NavState {
        val events = context.eventCount
        val apps = context.pinCount
        if (state.eventFocus >= 0) {
            val next = state.eventFocus + delta
            return when {
                next in 0 until events -> state.copy(eventFocus = next)
                delta > 0 && apps > 0 -> state.copy(eventFocus = -1, pinSelection = 0)
                else -> state
            }
        }
        if (delta < 0 && state.pinSelection == 0 && events > 0) {
            return state.copy(eventFocus = events - 1)
        }
        return state.copy(pinSelection = (state.pinSelection + delta).clampIndex(apps))
    }

    private fun openActions(state: NavState, origin: Page, count: Int): NavOutcome {
        if (count <= 0) return NavOutcome(state, Effect.None)
        return NavOutcome(
            state.copy(page = Page.Actions, actionOrigin = origin, actionSelection = 0),
            Effect.ShowActions,
        )
    }

    private fun cycleSettings(state: NavState, delta: Int): NavOutcome {
        val effect = when (state.settingsRow) {
            SettingsRows.ACCENT -> Effect.CycleAccent(delta)
            SettingsRows.FONT -> Effect.CycleFont(delta)
            SettingsRows.THEME -> Effect.CycleTheme(delta)
            SettingsRows.WALLPAPER -> if (delta == 0) Effect.None else Effect.ToggleWallpaper
            SettingsRows.HOME_COUNT -> Effect.CycleHomeCount(delta)
            SettingsRows.ICONS -> if (delta == 0) Effect.None else Effect.ToggleIcons
            SettingsRows.SCRUB_HAPTICS -> if (delta == 0) Effect.None else Effect.ToggleScrubHaptics
            SettingsRows.LAUNCH_ON_RELEASE -> if (delta == 0) Effect.None else Effect.ToggleLaunchOnRelease
            SettingsRows.AUTO_OPEN_SINGLE -> if (delta == 0) Effect.None else Effect.ToggleAutoOpenSingle
            SettingsRows.SHOW_SETTINGS -> if (delta == 0) Effect.None else Effect.ToggleShowSettings
            SettingsRows.AUTO_UPDATE -> if (delta == 0) Effect.None else Effect.ToggleAutoUpdate
            SettingsRows.INSTALL_PING -> if (delta == 0) Effect.None else Effect.ToggleInstallPing
            SettingsRows.GRID_COUNT -> Effect.CycleGridCount(delta)
            else -> Effect.None
        }
        return NavOutcome(state, effect)
    }

    private fun String.canAppend(extra: String): Boolean {
        val next = codePointCount(0, length) + extra.codePointCount(0, extra.length)
        return next <= MAX_QUERY_LENGTH
    }
}

private fun NavContext.appHits(): Int =
    if (appResultCount < 0) resultCount else appResultCount.coerceIn(0, resultCount)

internal fun NavState.goHome(): NavState = copy(
    page = Page.Home,
    query = "",
    listSelection = 0,
    pickerQuery = "",
    pickerInsert = -1,
    pickerReplace = -1,
    eventFocus = -1,
    panel = HomePanel.Home,
)

private fun HomePanel.step(delta: Int): HomePanel {
    val next = (ordinal + delta).coerceIn(0, HomePanel.entries.lastIndex)
    return HomePanel.entries[next]
}

private fun NavReducer.reduceGestures(state: NavState, command: KeyCommand): NavOutcome {
    val rows = dev.ruka.keyline.domain.gesture.GestureId.entries.size
    return when (command) {
        is KeyCommand.Type -> openSearch(state, command)
        KeyCommand.Up -> NavOutcome(state.copy(gestureRow = (state.gestureRow - 1).clampIndex(rows)), Effect.None)
        KeyCommand.Down -> NavOutcome(state.copy(gestureRow = (state.gestureRow + 1).clampIndex(rows)), Effect.None)
        KeyCommand.Left -> NavOutcome(state, Effect.CycleGesture(-1))
        KeyCommand.Right, KeyCommand.Confirm -> NavOutcome(state, Effect.CycleGesture(1))
        KeyCommand.Back, KeyCommand.Menu -> NavOutcome(state.copy(page = Page.Settings, settingsRow = SettingsRows.GESTURES), Effect.None)
        else -> NavOutcome(state, Effect.None)
    }
}

private fun NavReducer.reduceFeeds(state: NavState, command: KeyCommand, context: NavContext): NavOutcome {
    if (state.feedAdding) {
        return when (command) {
            is KeyCommand.Type -> {
                val next = state.feedQuery + command.text
                if (next.length > 180) NavOutcome(state, Effect.None)
                else NavOutcome(state.copy(feedQuery = next), Effect.None)
            }
            KeyCommand.Backspace -> {
                if (state.feedQuery.isEmpty()) NavOutcome(state.copy(feedAdding = false), Effect.None)
                else NavOutcome(state.copy(feedQuery = state.feedQuery.dropLastCodePoint()), Effect.None)
            }
            KeyCommand.Confirm -> NavOutcome(
                state.copy(feedAdding = false, feedQuery = "", feedTopic = false),
                Effect.CommitFeed(state.feedQuery, state.feedTopic),
            )
            KeyCommand.Back -> NavOutcome(state.copy(feedAdding = false, feedQuery = ""), Effect.None)
            else -> NavOutcome(state, Effect.None)
        }
    }
    val rows = context.feedRowCount.coerceAtLeast(1)
    val catalog = context.catalogCount.coerceAtLeast(0)
    val custom = context.customFeedCount.coerceAtLeast(0)
    val addUrlRow = (context.feedRowCount - 2).coerceAtLeast(0)
    return when (command) {
        is KeyCommand.Type -> openSearch(state, command)
        KeyCommand.Up -> NavOutcome(state.copy(feedRow = (state.feedRow - 1).clampIndex(rows)), Effect.None)
        KeyCommand.Down -> NavOutcome(state.copy(feedRow = (state.feedRow + 1).clampIndex(rows)), Effect.None)
        KeyCommand.Left -> if (state.feedRow < catalog) {
            NavOutcome(state, Effect.SetCatalogFeed(state.feedRow, false))
        } else {
            NavOutcome(state, Effect.None)
        }
        KeyCommand.Right -> if (state.feedRow < catalog) {
            NavOutcome(state, Effect.SetCatalogFeed(state.feedRow, true))
        } else {
            NavOutcome(state, Effect.None)
        }
        KeyCommand.Confirm -> when {
            state.feedRow < catalog -> NavOutcome(state, Effect.SetCatalogFeed(state.feedRow, null))
            state.feedRow < catalog + custom -> NavOutcome(state, Effect.RemoveFeed(state.feedRow - catalog))
            state.feedRow == addUrlRow -> NavOutcome(
                state.copy(feedAdding = true, feedTopic = false, feedQuery = "https://"),
                Effect.None,
            )
            state.feedRow > addUrlRow -> NavOutcome(
                state.copy(feedAdding = true, feedTopic = true, feedQuery = ""),
                Effect.None,
            )
            else -> NavOutcome(state, Effect.None)
        }
        KeyCommand.Back, KeyCommand.Menu -> NavOutcome(state.copy(page = Page.Settings, settingsRow = SettingsRows.FEEDS), Effect.None)
        else -> NavOutcome(state, Effect.None)
    }
}

private fun openSearch(state: NavState, command: KeyCommand.Type): NavOutcome {
    if (command.text.isBlank()) return NavOutcome(state, Effect.None)
    return NavOutcome(
        state.copy(page = Page.Apps, query = command.text.take(NavReducer.MAX_QUERY_LENGTH), listSelection = 0),
        Effect.None,
    )
}

internal fun NavState.atOrigin(): NavState = copy(page = actionOrigin, actionSelection = 0)

internal fun String.dropLastCodePoint(): String {
    if (isEmpty()) return this
    return substring(0, offsetByCodePoints(length, -1))
}

internal fun Int.clampIndex(count: Int): Int = if (count <= 0) 0 else coerceIn(0, count - 1)
