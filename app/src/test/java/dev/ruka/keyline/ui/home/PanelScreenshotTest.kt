package dev.ruka.keyline.ui.home

import dev.ruka.keyline.ui.captureStableBitmap
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import dev.ruka.keyline.domain.gesture.GestureId
import dev.ruka.keyline.domain.gesture.GestureMap
import dev.ruka.keyline.domain.input.KeyCommand
import dev.ruka.keyline.domain.model.Accent
import dev.ruka.keyline.domain.model.AppRecord
import dev.ruka.keyline.domain.model.FontScale
import dev.ruka.keyline.domain.model.ThemeMode
import dev.ruka.keyline.domain.model.UserPreferences
import dev.ruka.keyline.domain.nav.HomePanel
import dev.ruka.keyline.domain.nav.NavState
import dev.ruka.keyline.domain.nav.Page
import dev.ruka.keyline.domain.widget.WidgetLayout
import dev.ruka.keyline.domain.news.Article
import dev.ruka.keyline.ui.LauncherActions
import dev.ruka.keyline.ui.LauncherUiState
import dev.ruka.keyline.ui.settings.GesturesPane
import dev.ruka.keyline.ui.theme.LocalKeylineColors
import dev.ruka.keyline.ui.theme.keylineColors
import java.io.File
import java.io.FileOutputStream
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w430dp-h480dp-xhdpi")
class PanelScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    @Test fun darkFeed() = shot(ThemeMode.Dark, "feed") { FeedPane(sample(it), ShotActions, {}, {}) }
    @Test fun lightFeed() = shot(ThemeMode.Light, "feed") { FeedPane(sample(it), ShotActions, {}, {}) }
    @Test fun darkApps() = shot(ThemeMode.Dark, "apps") { AppGridPane(sample(it), ShotActions, {}, {}, previewIcon(it)) }
    @Test fun lightApps() = shot(ThemeMode.Light, "apps") { AppGridPane(sample(it), ShotActions, {}, {}, previewIcon(it)) }
    @Test fun darkGestures() = shot(ThemeMode.Dark, "gestures") { GesturesPane(sample(it), ShotActions) }
    @Test fun lightGestures() = shot(ThemeMode.Light, "gestures") { GesturesPane(sample(it), ShotActions) }
    @Test fun darkCenter() = shot(ThemeMode.Dark, "center") { HomePane(sample(it), ShotActions) }
    @Test fun lightCenter() = shot(ThemeMode.Light, "center") { HomePane(sample(it), ShotActions) }
    @Test fun darkCenterLarge() = shot(ThemeMode.Dark, "center-max-large", large = true) { HomePane(sample(it, large = true), ShotActions) }
    @Test fun lightCenterLarge() = shot(ThemeMode.Light, "center-max-large", large = true) { HomePane(sample(it, large = true), ShotActions) }

    private fun shot(
        theme: ThemeMode,
        name: String,
        large: Boolean = false,
        content: @androidx.compose.runtime.Composable (ThemeMode) -> Unit,
    ) {
        val colors = keylineColors(Accent.Amber, theme)
        val file = dev.ruka.keyline.ui.ShotFiles.file("keyline-$name-${theme.name.lowercase()}.png")
        rule.setContent {
            val base = LocalDensity.current
            val system = if (large) 1.3f else base.fontScale
            val preference = if (large) FontScale.Large.multiplier else 1f
            CompositionLocalProvider(
                LocalKeylineColors provides colors,
                LocalDensity provides Density(base.density, fontScale = system * preference),
            ) {
                Box(Modifier.fillMaxSize().background(colors.background)) {
                    if (name != "gestures") HomeWallpaper()
                    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
                        content(theme)
                    }
                }
            }
        }
        rule.waitForIdle()
        val bitmap = rule.captureStableBitmap()
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun sample(theme: ThemeMode, large: Boolean = false): LauncherUiState {
        val names = listOf(
            "Phone",
            "Messages",
            "Chrome",
            "Maps",
            "Camera",
            "Photos",
            "Clock",
            if (large) "Settings and notifications for every room" else "Settings",
        )
        val apps = names.map { name ->
            AppRecord("com.example.${name.lowercase()}/.Main", name, "com.example.${name.lowercase()}", ".Main")
        }
        return LauncherUiState(
            loading = false,
            nav = NavState(page = Page.Gestures),
            preferences = UserPreferences(
                theme = theme,
                fontScale = if (large) FontScale.Large else FontScale.Default,
                gestures = GestureMap.defaults(),
                gridCount = 12,
                homeCount = if (large) 8 else 5,
                widgets = WidgetLayout.seed(),
                widgetsSeeded = true,
            ),
            homeApps = if (large) apps else apps.take(5),
            gridApps = apps,
            articles = listOf(
                Article("Ship Righetta", "https://example.com/a", "Example", System.currentTimeMillis() - 3_600_000L),
                Article("Titan 2 notes", "https://example.com/b", "Notes", System.currentTimeMillis() - 86_400_000L),
            ),
        )
    }
}

private fun previewIcon(theme: ThemeMode): ImageBitmap {
    val image = ImageBitmap(48, 48)
    val paint = Paint().apply { color = if (theme == ThemeMode.Dark) Color(0xFFE6A85C) else Color(0xFF8A5A12) }
    Canvas(image).drawRect(0f, 0f, 48f, 48f, paint)
    return image
}

private fun ImageBitmap.toBitmap(): Bitmap {
    val pixels = IntArray(width * height)
    readPixels(pixels)
    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
}

private object ShotActions : LauncherActions {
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
