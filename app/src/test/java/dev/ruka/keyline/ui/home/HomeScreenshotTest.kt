package dev.ruka.keyline.ui.home

import dev.ruka.keyline.ui.captureStableBitmap
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import dev.ruka.keyline.domain.home.CalendarEvent
import dev.ruka.keyline.domain.input.KeyCommand
import dev.ruka.keyline.domain.model.AppRecord
import dev.ruka.keyline.domain.model.ThemeMode
import dev.ruka.keyline.domain.model.UserPreferences
import dev.ruka.keyline.domain.widget.WidgetLayout
import dev.ruka.keyline.ui.LauncherActions
import dev.ruka.keyline.ui.LauncherUiState
import dev.ruka.keyline.domain.update.UpdateManifest
import dev.ruka.keyline.ui.theme.LocalKeylineColors
import dev.ruka.keyline.ui.update.UpdatePrompt
import dev.ruka.keyline.update.UpdateStatus
import dev.ruka.keyline.ui.theme.keylineColors
import dev.ruka.keyline.ui.theme.keylineText
import androidx.compose.ui.unit.sp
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
class HomeScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun darkHome() {
        capture(ThemeMode.Dark, icons = false, menu = false, dev.ruka.keyline.ui.ShotFiles.file("keyline-home-dark.png"))
    }

    @Test
    fun lightHome() {
        capture(ThemeMode.Light, icons = true, menu = false, dev.ruka.keyline.ui.ShotFiles.file("keyline-home-light.png"))
    }

    @Test
    fun darkMenu() {
        capture(ThemeMode.Dark, icons = false, menu = true, dev.ruka.keyline.ui.ShotFiles.file("keyline-menu-dark.png"))
    }

    @Test
    fun lightMenu() {
        capture(ThemeMode.Light, icons = true, menu = true, dev.ruka.keyline.ui.ShotFiles.file("keyline-menu-light.png"))
    }

    @Test
    fun darkUpdatePrompt() {
        capturePrompt(ThemeMode.Dark, dev.ruka.keyline.ui.ShotFiles.file("keyline-update-dark.png"))
    }

    @Test
    fun lightUpdatePrompt() {
        capturePrompt(ThemeMode.Light, dev.ruka.keyline.ui.ShotFiles.file("keyline-update-light.png"))
    }

    private fun capture(theme: ThemeMode, icons: Boolean, menu: Boolean, file: File) {
        val colors = keylineColors(accent = dev.ruka.keyline.domain.model.Accent.Amber, theme = theme)
        val state = sample(theme, icons)
        val icon = if (icons) solidIcon(colors.accent) else null
        rule.setContent {
            CompositionLocalProvider(LocalKeylineColors provides colors) {
                val homeMenu = remember { mutableStateOf<HomeMenuRequest?>(null) }
                val publishMenu = remember<(HomeMenuRequest?) -> Unit> { { homeMenu.value = it } }
                Box(Modifier.fillMaxSize().background(colors.background)) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .then(if (menu) Modifier.blur(16.dp) else Modifier),
                    ) {
                        if (state.preferences.wallpaper) HomeWallpaper()
                        Column(Modifier.fillMaxSize()) {
                            StatusBarShim(lightIcons = colors.dark)
                            Box(
                                Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp),
                            ) {
                                HomePane(
                                    state = state,
                                    actions = IdleActions,
                                    forcedIcon = icon,
                                    menuPreview = menu,
                                    onMenu = publishMenu,
                                )
                            }
                            Box(Modifier.fillMaxWidth().height(18.dp), contentAlignment = Alignment.Center) {
                                Box(
                                    Modifier
                                        .width(72.dp)
                                        .height(4.dp)
                                        .background(if (colors.dark) Color.White.copy(alpha = 0.7f) else Color.Black.copy(alpha = 0.45f), CircleShape),
                                )
                            }
                        }
                    }
                    if (menu) homeMenu.value?.let { HomeMenuOverlay(it) }
                }
            }
        }
        rule.waitForIdle()
        val bitmap = rule.captureStableBitmap()
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    private fun capturePrompt(theme: ThemeMode, file: File) {
        val colors = keylineColors(accent = dev.ruka.keyline.domain.model.Accent.Amber, theme = theme)
        val offer = UpdateManifest(
            versionCode = 7,
            versionName = "0.6.0",
            apkUrl = "https://github.com/matsei-ruka/keyline/releases/download/v0.6.0/keyline-0.6.0.apk",
            sha256 = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            minSdk = 35,
            releaseNotes = "A quieter home menu, and updates that install themselves after you accept once.",
        )
        rule.setContent {
            CompositionLocalProvider(LocalKeylineColors provides colors) {
                Box(Modifier.fillMaxSize().background(colors.background)) {
                    HomeWallpaper()
                    Column(Modifier.fillMaxSize()) {
                        StatusBarShim(lightIcons = colors.dark)
                        Spacer(Modifier.weight(1f))
                    }
                    UpdatePrompt(manifest = offer, status = UpdateStatus.Idle, actions = IdleActions)
                }
            }
        }
        rule.waitForIdle()
        val bitmap = rule.captureStableBitmap()
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    private fun sample(theme: ThemeMode, icons: Boolean): LauncherUiState {
        val now = System.currentTimeMillis()
        val apps = listOf("Phone", "Messages", "Chrome", "Maps", "Camera").map { name ->
            AppRecord(
                key = "com.example.${name.lowercase()}/.Main",
                label = name,
                packageName = "com.example.${name.lowercase()}",
                activityName = ".Main",
            )
        }
        return LauncherUiState(
            loading = false,
            preferences = UserPreferences(
                theme = theme,
                widgets = WidgetLayout.seed(),
                widgetsSeeded = true,
                homeCount = 5,
                showIcons = icons,
                pinnedOrder = if (icons) listOf(apps.first().key) else emptyList(),
            ),
            homeApps = apps,
            calendarGranted = true,
            upcoming = listOf(
                CalendarEvent("Design review", now + 2 * 60 * 60 * 1000L, false),
                CalendarEvent("Ship Righetta", now + 26 * 60 * 60 * 1000L, false),
            ),
        )
    }
}

private fun ImageBitmap.toBitmap(): Bitmap {
    val pixels = IntArray(width * height)
    readPixels(pixels)
    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
}

@Composable
private fun StatusBarShim(lightIcons: Boolean) {
    val tint = if (lightIcons) Color.White else Color.Black
    Row(
        Modifier
            .fillMaxWidth()
            .height(28.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText("9:41", style = TextStyle(color = tint, fontSize = 12.sp))
        Spacer(Modifier.weight(1f))
        Box(Modifier.size(7.dp).background(tint, CircleShape))
        Spacer(Modifier.width(5.dp))
        Box(Modifier.size(7.dp).background(tint, CircleShape))
    }
}

private fun solidIcon(color: Color): ImageBitmap {
    val image = ImageBitmap(48, 48)
    Canvas(image).drawRect(0f, 0f, 48f, 48f, Paint().apply { this.color = color })
    return image
}

private object IdleActions : LauncherActions {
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
