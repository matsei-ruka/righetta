package dev.ruka.keyline.ui.home

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.runtime.CompositionLocalProvider
import dev.ruka.keyline.domain.model.Accent
import dev.ruka.keyline.domain.model.ThemeMode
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
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class HomeMenuScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    @Test fun darkMenu() = shot(ThemeMode.Dark, 0, false, "dark")
    @Test fun lightMenu() = shot(ThemeMode.Light, 1, false, "light")
    @Test fun darkMenuThemesSelected() = shot(ThemeMode.Dark, 2, false, "dark-themes")
    @Test fun lightMenuEditing() = shot(ThemeMode.Light, 1, true, "light-editing")

    private fun shot(theme: ThemeMode, selected: Int, editing: Boolean, name: String) {
        val colors = keylineColors(Accent.Amber, theme)
        rule.setContent {
            CompositionLocalProvider(LocalKeylineColors provides colors) {
                Box(Modifier.fillMaxSize().background(colors.background)) {
                    HomeMenuOverlay(
                        HomeMenuRequest(
                            editing = editing,
                            selected = selected,
                            onChoose = {},
                            onDismiss = {},
                            info = HomeMenuInfo(themeName = "Forest", themeCount = 12, widgetCount = 2),
                        ),
                    )
                }
            }
        }
        rule.waitForIdle()
        val image = rule.onRoot().captureToImage()
        val pixels = IntArray(image.width * image.height)
        image.readPixels(pixels)
        val bitmap = Bitmap.createBitmap(pixels, image.width, image.height, Bitmap.Config.ARGB_8888)
        val file = File("/opt/cursor/artifacts/righetta-menu-$name.png")
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
