package dev.ruka.keyline.ui.update

import dev.ruka.keyline.ui.captureStableBitmap
import android.graphics.Bitmap
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.captureToImage
import dev.ruka.keyline.domain.gesture.GestureId
import dev.ruka.keyline.domain.input.KeyCommand
import dev.ruka.keyline.domain.nav.HomePanel
import dev.ruka.keyline.domain.update.UpdateManifest
import dev.ruka.keyline.ui.LauncherActions
import dev.ruka.keyline.ui.LauncherUiState
import dev.ruka.keyline.ui.UpdateConsoleMode
import dev.ruka.keyline.ui.theme.LocalKeylineColors
import dev.ruka.keyline.ui.theme.keylineColors
import dev.ruka.keyline.update.UpdateLog
import dev.ruka.keyline.update.UpdateStatus
import java.io.File
import java.io.FileOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

class UpdateConsoleLogicTest {
    private val offer = sampleOffer()

    @Test
    fun offerInCheckLogInstalls() {
        val state = LauncherUiState(
            updateOffer = offer,
            updateConsole = UpdateConsoleMode.Check,
            updateStatus = UpdateStatus.Idle,
        )
        assertEquals(ConsolePrimary.Install, consolePrimary(state))
        assertFalse(consoleConfirmCloses(state))
    }

    @Test
    fun offerInReviewLogInstalls() {
        val state = LauncherUiState(
            updateOffer = offer,
            updateConsole = UpdateConsoleMode.Review,
            updateStatus = UpdateStatus.Idle,
        )
        assertEquals(ConsolePrimary.Install, consolePrimary(state))
    }

    @Test
    fun upToDateCloses() {
        val state = LauncherUiState(
            updateOffer = null,
            updateConsole = UpdateConsoleMode.Check,
            updateStatus = UpdateStatus.UpToDate,
        )
        assertEquals(ConsolePrimary.Close, consolePrimary(state))
        assertTrue(consoleConfirmCloses(state))
    }

    @Test
    fun failureRetriesAndDownloadStaysOpen() {
        val failed = LauncherUiState(
            updateOffer = offer,
            updateConsole = UpdateConsoleMode.Install,
            updateStatus = UpdateStatus.Failed,
        )
        assertEquals(ConsolePrimary.Retry, consolePrimary(failed))
        val downloading = LauncherUiState(
            updateOffer = offer,
            updateConsole = UpdateConsoleMode.Install,
            updateStatus = UpdateStatus.Downloading,
        )
        assertEquals(ConsolePrimary.Close, consolePrimary(downloading))
        assertFalse(consoleConfirmCloses(downloading))
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w430dp-h640dp-xhdpi")
class UpdateConsoleScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun offerShowsInstallAndEnterAccepts() {
        UpdateLog.clear()
        UpdateLog.line("check", "decision update available 0.7.6")
        val actions = RecordingActions()
        val state = LauncherUiState(
            updateOffer = sampleOffer(),
            updateConsole = UpdateConsoleMode.Check,
            updateStatus = UpdateStatus.Idle,
        )
        rule.setContent {
            CompositionLocalProvider(
                LocalKeylineColors provides keylineColors(
                    accent = dev.ruka.keyline.domain.model.Accent.Amber,
                    theme = dev.ruka.keyline.domain.model.ThemeMode.Dark,
                ),
            ) {
                androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
                    UpdateConsole(state, actions)
                }
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("Update available: 0.7.6").assertIsDisplayed()
        rule.onNodeWithText("Install").assertIsDisplayed()
        val bitmap = rule.captureStableBitmap()
        val file = dev.ruka.keyline.ui.ShotFiles.file("righetta-update-install.png")
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
        rule.onNodeWithText("Install").performClick()
        assertTrue(actions.installed)
        actions.installed = false
        assertTrue(actions.overlay?.invoke(KeyCommand.Confirm) == true)
        assertTrue(actions.installed)
        assertFalse(actions.closed)
        actions.overlay?.invoke(KeyCommand.Back)
        assertTrue(actions.closed)
    }
}

private fun sampleOffer() = UpdateManifest(
    versionCode = 18,
    versionName = "0.7.6",
    apkUrl = "https://github.com/matsei-ruka/righetta/releases/download/v0.7.6/righetta-0.7.6.apk",
    sha256 = "ab".repeat(32),
    minSdk = 35,
    releaseNotes = "Install button in the update log.",
)

private fun ImageBitmap.toBitmap(): Bitmap {
    val pixels = IntArray(width * height)
    readPixels(pixels)
    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
}

private class RecordingActions : LauncherActions {
    var overlay: ((KeyCommand) -> Boolean)? = null
    var installed = false
    var closed = false

    override fun onCommand(command: KeyCommand) = Unit
    override fun setKeyOverlay(handler: ((KeyCommand) -> Boolean)?) {
        overlay = handler
    }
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
    override fun acceptUpdate() {
        installed = true
    }
    override fun closeUpdateConsole() {
        closed = true
    }
    override fun showPanel(panel: HomePanel) = Unit
    override fun performGesture(id: GestureId) = Unit
}
