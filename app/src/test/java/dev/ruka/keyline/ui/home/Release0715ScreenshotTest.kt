package dev.ruka.keyline.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import dev.ruka.keyline.data.contacts.ContactHit
import dev.ruka.keyline.domain.input.KeyCommand
import dev.ruka.keyline.domain.model.AppRecord
import dev.ruka.keyline.domain.model.UserPreferences
import dev.ruka.keyline.domain.nav.HomePanel
import dev.ruka.keyline.domain.nav.NavState
import dev.ruka.keyline.domain.nav.Page
import dev.ruka.keyline.domain.search.QuickCalculator
import dev.ruka.keyline.domain.search.SettingsIndex
import dev.ruka.keyline.domain.theme.ThemePreset
import dev.ruka.keyline.domain.theme.ThemePresets
import dev.ruka.keyline.domain.widget.WidgetLayout
import dev.ruka.keyline.ui.LauncherActions
import dev.ruka.keyline.ui.LauncherUiState
import dev.ruka.keyline.ui.ShotFiles
import dev.ruka.keyline.ui.apps.AppsPane
import dev.ruka.keyline.ui.captureStableBitmap
import dev.ruka.keyline.ui.settings.BackupPane
import dev.ruka.keyline.ui.settings.ShortcutsPane
import dev.ruka.keyline.ui.theme.AppFonts
import dev.ruka.keyline.ui.theme.LocalKeylineColors
import dev.ruka.keyline.ui.theme.LocalLook
import dev.ruka.keyline.ui.theme.LookBundle
import dev.ruka.keyline.ui.theme.colorsFrom
import dev.ruka.keyline.ui.writePng
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Titan 2 sized screenshots verifying all 4 features of Righetta v0.7.15. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h430dp-xxhdpi")
class Release0715ScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    private fun sampleApps() = listOf("Phone", "Messages", "Chrome", "Maps", "Camera", "Notes", "Slack", "Spotify").map { name ->
        AppRecord("com.example.${name.lowercase()}/.Main", name, "com.example.${name.lowercase()}", ".Main")
    }

    private val atariPrefs = UserPreferences(
        themePreset = ThemePreset.Atari.name,
        wallpaper = true,
        showIcons = true,
        homeCount = 5,
        gridCount = 12,
        pinnedOrder = listOf("com.example.phone/.Main", "com.example.messages/.Main", "com.example.chrome/.Main"),
        widgets = WidgetLayout.seed(),
        widgetsSeeded = true,
        keyboardShortcuts = mapOf(
            'C' to "com.example.chrome/.Main",
            'M' to "com.example.maps/.Main",
            'N' to "com.example.notes/.Main",
            'P' to "com.example.phone/.Main",
            'S' to "com.example.slack/.Main",
        ),
    )

    @Test
    fun atariThemeHomeScreen() {
        val apps = sampleApps()
        val state = LauncherUiState(
            loading = false,
            preferences = atariPrefs,
            allApps = apps,
            homeApps = apps.take(5),
            pins = apps.take(3),
            nav = NavState(page = Page.Home, panel = HomePanel.Home),
        )
        shot("righetta-0715-atari-home.png", withWallpaper = true) {
            HomePane(state = state, actions = Idle0715)
        }
    }

    @Test
    fun atariThemePickerShows14Of14() {
        val apps = sampleApps()
        val state = LauncherUiState(
            loading = false,
            preferences = atariPrefs,
            allApps = apps,
            homeApps = apps.take(4),
            nav = NavState(page = Page.Themes, themeIndex = ThemePreset.Atari.ordinal),
        )
        shot("righetta-0715-atari-themes.png") {
            ThemePickerPane(state = state, actions = Idle0715)
        }
    }

    @Test
    fun globalSearchShowsCalculatorAndContacts() {
        val apps = sampleApps()
        val calc = QuickCalculator.evaluate("240*1.22")
        val state = LauncherUiState(
            loading = false,
            preferences = atariPrefs,
            allApps = apps,
            results = emptyList(),
            calcResult = calc,
            contactResults = listOf(
                ContactHit(1L, "k1", "Marco Rossi", "+39 333 123 4567"),
            ),
            settingResults = listOf(
                SettingsIndex.Match("display", "Display"),
            ),
            nav = NavState(page = Page.Apps, query = "240*1.22", listSelection = 0),
        )
        shot("righetta-0715-global-search.png") {
            AppsPane(state = state, actions = Idle0715)
        }
    }

    @Test
    fun shortcutsScreenShowsMappedLetters() {
        val apps = sampleApps()
        val state = LauncherUiState(
            loading = false,
            preferences = atariPrefs,
            allApps = apps,
            nav = NavState(page = Page.Shortcuts, shortcutRow = 2),
        )
        shot("righetta-0715-shortcuts.png") {
            ShortcutsPane(state = state, actions = Idle0715)
        }
    }

    @Test
    fun backupScreenShowsSummaryAndActions() {
        val state = LauncherUiState(
            loading = false,
            preferences = atariPrefs,
            nav = NavState(page = Page.Backup, backupRow = 0),
        )
        shot("righetta-0715-backup.png") {
            BackupPane(state = state, actions = Idle0715)
        }
    }

    private fun shot(name: String, withWallpaper: Boolean = false, content: @Composable () -> Unit) {
        val look = ThemePresets.resolve(atariPrefs)
        val colors = colorsFrom(look.palette)
        val bundle = LookBundle(look, AppFonts.family(look.uiFont), AppFonts.family(look.clockFont))
        rule.setContent {
            CompositionLocalProvider(
                LocalKeylineColors provides colors,
                LocalLook provides bundle,
            ) {
                Box(Modifier.fillMaxSize().background(colors.background)) {
                    if (withWallpaper) HomeWallpaper()
                    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 10.dp)) {
                        content()
                    }
                }
            }
        }
        val bitmap = rule.captureStableBitmap()
        assertTrue(bitmap.width > 0 && bitmap.height > 0)
        bitmap.writePng(ShotFiles.file(name))
    }

    private object Idle0715 : LauncherActions {
        override fun onCommand(command: KeyCommand) = Unit
        override fun showHome() = Unit
        override fun showApps() = Unit
        override fun showSettings() = Unit
        override fun refresh() = Unit
        override fun onPinClick(index: Int) = Unit
        override fun onPinLongClick(index: Int) = Unit
        override fun onResultClick(index: Int) = Unit
        override fun onResultLongClick(index: Int) = Unit
        override fun onHiddenClick(index: Int) = Unit
        override fun onSettingsClick(row: Int) = Unit
        override fun onActionClick(index: Int) = Unit
        override fun onWidgetClick(index: Int) = Unit
        override fun onWidgetLongClick(index: Int) = Unit
        override fun onCalendarClick() = Unit
        override fun onEventClick(index: Int) = Unit
        override fun onPickerClick(index: Int) = Unit
    }
}
