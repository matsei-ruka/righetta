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
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.ruka.keyline.domain.input.KeyCommand
import dev.ruka.keyline.domain.model.AppRecord
import dev.ruka.keyline.domain.model.UserPreferences
import dev.ruka.keyline.domain.nav.HomePanel
import dev.ruka.keyline.domain.nav.NavState
import dev.ruka.keyline.domain.nav.Page
import dev.ruka.keyline.domain.news.Article
import dev.ruka.keyline.domain.theme.ThemePreset
import dev.ruka.keyline.domain.theme.ThemePresets
import dev.ruka.keyline.domain.widget.PlacedWidget
import dev.ruka.keyline.domain.widget.WidgetKind
import dev.ruka.keyline.domain.widget.WidgetLayout
import dev.ruka.keyline.domain.widget.WidgetSpan
import dev.ruka.keyline.ui.LauncherActions
import dev.ruka.keyline.ui.LauncherUiState
import dev.ruka.keyline.ui.ShotFiles
import dev.ruka.keyline.ui.captureStableBitmap
import dev.ruka.keyline.ui.theme.AppFonts
import dev.ruka.keyline.ui.theme.LocalKeylineColors
import dev.ruka.keyline.ui.theme.LocalLook
import dev.ruka.keyline.ui.theme.LookBundle
import dev.ruka.keyline.ui.theme.colorsFrom
import dev.ruka.keyline.ui.writePng
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Titan 2 sized shots of the 0.7.14 polish: theme picker, keyboard focus on Stories and Apps. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h430dp-xxhdpi")
class PolishScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    private val prefs = UserPreferences(
        themePreset = ThemePreset.Omarchy.name,
        wallpaper = true,
        showIcons = false,
        homeCount = 5,
        gridCount = 12,
        widgets = WidgetLayout.seed(),
        widgetsSeeded = true,
    )

    private fun apps() = listOf("Phone", "Messages", "Chrome", "Maps", "Camera", "Photos", "Clock", "Settings", "Notes", "Files").map { name ->
        AppRecord("com.example.${name.lowercase()}/.Main", name, "com.example.${name.lowercase()}", ".Main")
    }

    private fun stories(): List<Article> {
        val now = System.currentTimeMillis()
        return listOf(
            Article("Titan 2 Elite gets a physical-keyboard launcher update", "https://example.com/a", "The Verge", now - 12 * 60_000L),
            Article("Android 16 QPR2 widens the launcher widget host", "https://example.com/b", "Ars Technica", now - 2 * 3_600_000L),
            Article("Why small screens are back", "https://example.com/c", "TechCrunch", now - 5 * 3_600_000L),
            Article("Sky News: markets open higher on chip rally", "https://example.com/d", "Sky News", now - 26 * 3_600_000L),
        )
    }

    @Test
    fun themePickerShowsSwatchesDotsAndActiveBadge() {
        val state = LauncherUiState(
            loading = false,
            preferences = prefs,
            homeApps = apps().take(4),
            nav = NavState(page = Page.Themes, themeIndex = ThemePreset.Omarchy.ordinal),
        )
        shot("righetta-v0714-themes.png") { ThemePickerPane(state, Idle) }
    }

    @Test
    fun themePickerTintsItsControlsForTheFocusedTheme() {
        val state = LauncherUiState(
            loading = false,
            preferences = prefs,
            homeApps = apps().take(4),
            nav = NavState(page = Page.Themes, themeIndex = ThemePreset.Peach.ordinal),
        )
        shot("righetta-v0714-themes-peach.png") { ThemePickerPane(state, Idle) }
    }

    @Test
    fun storiesShowKeyboardFocusAndSourceBadges() {
        val state = LauncherUiState(
            loading = false,
            preferences = prefs,
            articles = stories(),
            nav = NavState(panel = HomePanel.Feed, feedFocus = 2),
        )
        shot("righetta-v0714-feed.png") { FeedPane(state, Idle, {}, {}) }
    }

    @Test
    fun appsShowKeyboardFocus() {
        val state = LauncherUiState(
            loading = false,
            preferences = prefs,
            gridApps = apps(),
            nav = NavState(panel = HomePanel.Apps, gridFocus = 5),
        )
        shot("righetta-v0714-apps.png") { AppGridPane(state, Idle, {}, {}) }
    }

    @Test
    fun holdingTheClockOnHomeEditsThatWidget() {
        var held = -1
        val widgets = WidgetLayout.seed()
        val state = LauncherUiState(
            loading = false,
            preferences = prefs.copy(widgets = widgets),
            homeApps = apps().take(3),
        )
        val actions = object : LauncherActions by Idle {
            override fun onWidgetLongClick(index: Int) { held = index }
        }
        rule.setContent { Frame { Box(Modifier.testTag("home")) { HomePane(state, actions) } } }
        rule.onNodeWithTag("home").performTouchInput { longClick(center.copy(y = 40f)) }
        rule.waitForIdle()
        assertEquals(0, held)
    }

    @Test
    fun presetPreviewDropsPersonalTweaks() {
        val tweaked = prefs.copy(accentOverride = 0xFFFF0000L, iconStyle = "Tinted", themeDim = 40, uiFont = "Fredoka")
        val preview = themePreviewPrefs(tweaked, ThemePreset.Peach)
        assertEquals(ThemePreset.Peach.name, preview.themePreset)
        assertEquals(0L, preview.accentOverride)
        assertEquals("", preview.iconStyle)
        assertEquals(-1, preview.themeDim)
        assertEquals("", preview.uiFont)
        assertTrue(ThemePresets.resolve(preview).palette.accent != 0xFFFF0000L)
    }

    private fun shot(name: String, content: @Composable () -> Unit) {
        rule.setContent { Frame(content) }
        rule.captureStableBitmap().writePng(ShotFiles.file(name))
    }

    @Composable
    private fun Frame(content: @Composable () -> Unit) {
        val look = ThemePresets.resolve(prefs)
        val colors = colorsFrom(look.palette)
        val bundle = LookBundle(look, AppFonts.family(look.uiFont), AppFonts.family(look.clockFont))
        CompositionLocalProvider(LocalKeylineColors provides colors, LocalLook provides bundle) {
            Box(Modifier.fillMaxSize().background(colors.background)) {
                HomeWallpaper()
                Column(Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 44.dp)) { content() }
            }
        }
    }

    private object Idle : LauncherActions {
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
