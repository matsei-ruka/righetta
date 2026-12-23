package dev.ruka.keyline.ui.widget

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ruka.keyline.domain.home.CalendarEvent
import dev.ruka.keyline.domain.input.KeyCommand
import dev.ruka.keyline.domain.model.AppRecord
import dev.ruka.keyline.domain.model.UserPreferences
import dev.ruka.keyline.domain.nav.HomePanel
import dev.ruka.keyline.domain.nav.NavState
import dev.ruka.keyline.domain.nav.Page
import dev.ruka.keyline.domain.theme.ThemePreset
import dev.ruka.keyline.domain.theme.ThemePresets
import dev.ruka.keyline.domain.widget.PlacedWidget
import dev.ruka.keyline.domain.widget.WidgetChoice
import dev.ruka.keyline.domain.widget.WidgetKind
import dev.ruka.keyline.domain.widget.WidgetLayout
import dev.ruka.keyline.domain.widget.WidgetSpan
import dev.ruka.keyline.ui.LauncherActions
import dev.ruka.keyline.ui.LauncherUiState
import dev.ruka.keyline.ui.home.HomePane
import dev.ruka.keyline.ui.home.HomeWallpaper
import dev.ruka.keyline.ui.theme.AppFonts
import dev.ruka.keyline.ui.theme.LocalKeylineColors
import dev.ruka.keyline.ui.theme.LocalLook
import dev.ruka.keyline.ui.theme.LookBundle
import dev.ruka.keyline.ui.theme.colorsFrom
import dev.ruka.keyline.ui.theme.keylineText
import dev.ruka.keyline.widget.WidgetPreview
import dev.ruka.keyline.widget.WidgetPreviewLoader
import java.io.File
import java.io.FileOutputStream
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draws the Omarchy home, the widget picker with previews, and the widget editor on a Titan 2
 * sized screen. Images go to RIGHETTA_SHOTS_DIR (default build/righetta-shots).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h430dp-xxhdpi")
class WidgetScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    private val prefs = UserPreferences(
        themePreset = ThemePreset.Omarchy.name,
        wallpaper = true,
        showIcons = false,
        homeCount = 5,
        widgets = WidgetLayout.seed(),
        widgetsSeeded = true,
    )

    private fun apps() = listOf("Phone", "Messages", "Chrome", "Maps", "Camera").map { name ->
        AppRecord("com.example.${name.lowercase()}/.Main", name, "com.example.${name.lowercase()}", ".Main")
    }

    private fun events(): List<CalendarEvent> {
        val now = System.currentTimeMillis()
        return listOf(
            CalendarEvent("Design review", now + 2 * 3_600_000L, false),
            CalendarEvent("Ship Righetta", now + 26 * 3_600_000L, false),
        )
    }

    @Test
    fun omarchyHome() {
        val state = LauncherUiState(loading = false, preferences = prefs, homeApps = apps(), calendarGranted = true, upcoming = events())
        capture("righetta-omarchy-home.png", wallpaper = true) { HomePane(state, Idle) }
    }

    @Test
    fun widgetPickerWithPreviews() {
        val choices = listOf(
            WidgetLayout.catalog(emptyList())[0],
            WidgetChoice("w/Forecast", "Forecast · Weather", WidgetKind.App, "w/Forecast", "Forecast", "Weather", 4, 2),
            WidgetChoice("w/Notes", "Notes · Keep", WidgetKind.App, "w/Notes", "Notes", "Keep", 2, 2),
            WidgetChoice("w/Bare", "Battery · System", WidgetKind.App, "w/Bare", "Battery", "System", 1, 1),
        )
        val state = LauncherUiState(
            loading = false,
            preferences = prefs,
            nav = NavState(page = Page.WidgetPicker, pickerInsert = 1, pickerSelection = 1),
            providers = choices,
            pickerResults = choices,
        )
        val loader = object : WidgetPreviewLoader {
            override fun cached(provider: String): WidgetPreview? = null
            override suspend fun load(provider: String): WidgetPreview = when (provider) {
                "w/Forecast" -> WidgetPreview(mock(0xFF3A5BA0, 0xFF7AA2F7), null, WidgetPreview.Source.Image)
                "w/Notes" -> WidgetPreview(mock(0xFF8A6A1E, 0xFFE0AF68), null, WidgetPreview.Source.Layout)
                else -> WidgetPreview(null, mock(0xFF2F7D5C, 0xFF9ECE6A, 48), WidgetPreview.Source.Icon)
            }
        }
        capture("righetta-widget-picker-preview.png", wallpaper = false) {
            CompositionLocalProvider(LocalWidgetPreviews provides loader) { WidgetPickerPane(state, Idle) }
        }
    }

    @Test
    fun widgetEditor() {
        val deck = listOf(
            WidgetLayout.seed()[0],
            PlacedWidget("w-weather", WidgetKind.App, appWidgetId = 41, provider = "w/Forecast", span = WidgetSpan.Regular),
            WidgetLayout.seed()[1],
        )
        val state = LauncherUiState(
            loading = false,
            preferences = prefs.copy(widgets = deck),
            nav = NavState(page = Page.Widgets, widgetSelection = 1),
            calendarGranted = true,
            upcoming = events(),
        )
        capture("righetta-widget-edit-mode.png", wallpaper = false) {
            WidgetEditorPane(state, Idle, hostedWidget = { MockHosted() })
        }
    }

    @Test
    fun editorIsNotBlankOnAnEmptyPanel() {
        val state = LauncherUiState(
            loading = false,
            preferences = prefs.copy(feedWidgets = emptyList()),
            nav = NavState(page = Page.Widgets, panel = HomePanel.Feed),
        )
        capture("righetta-widget-edit-empty.png", wallpaper = false) { WidgetEditorPane(state, Idle, hostedWidget = {}) }
    }

    @Composable
    private fun MockHosted() {
        Box(
            Modifier.fillMaxWidth().height(110.dp).background(Color(0xFF24283B)).padding(12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicText("21°  Istanbul · Sunny", style = keylineText(Color(0xFF7DCFFF), 22.sp))
        }
    }

    private fun mock(base: Long, accent: Long, size: Int = 160): ImageBitmap {
        val w = if (size == 160) 240 else size
        val image = ImageBitmap(w, size)
        val canvas = Canvas(image)
        canvas.drawRect(0f, 0f, w.toFloat(), size.toFloat(), Paint().apply { color = Color(base) })
        canvas.drawRect(w * 0.08f, size * 0.12f, w * 0.62f, size * 0.30f, Paint().apply { color = Color(accent) })
        canvas.drawRect(w * 0.08f, size * 0.42f, w * 0.88f, size * 0.54f, Paint().apply { color = Color(accent).copy(alpha = 0.6f) })
        canvas.drawRect(w * 0.08f, size * 0.66f, w * 0.70f, size * 0.78f, Paint().apply { color = Color(accent).copy(alpha = 0.35f) })
        return image
    }

    private fun capture(name: String, wallpaper: Boolean, content: @Composable () -> Unit) {
        val look = ThemePresets.resolve(prefs)
        val colors = colorsFrom(look.palette)
        val bundle = LookBundle(look, AppFonts.family(look.uiFont), AppFonts.family(look.clockFont))
        rule.setContent {
            CompositionLocalProvider(LocalKeylineColors provides colors, LocalLook provides bundle) {
                Box(Modifier.fillMaxSize().background(colors.background)) {
                    if (wallpaper) HomeWallpaper()
                    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 14.dp)) { content() }
                }
            }
        }
        rule.waitForIdle()
        val image = rule.onRoot().captureToImage()
        val pixels = IntArray(image.width * image.height)
        image.readPixels(pixels)
        val bitmap = Bitmap.createBitmap(pixels, image.width, image.height, Bitmap.Config.ARGB_8888)
        val dir = File(System.getenv("RIGHETTA_SHOTS_DIR") ?: "build/righetta-shots")
        dir.mkdirs()
        val file = File(dir, name)
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(file.length() > 2_000)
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
