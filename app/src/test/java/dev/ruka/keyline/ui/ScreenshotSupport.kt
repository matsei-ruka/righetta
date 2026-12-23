package dev.ruka.keyline.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onRoot
import java.io.File
import java.io.FileOutputStream

/** Where screenshot tests drop their PNGs: RIGHETTA_SHOTS_DIR, else the CI artifacts folder, else build/. */
object ShotFiles {
    fun file(name: String): File {
        val wanted = System.getenv("RIGHETTA_SHOTS_DIR")?.takeIf { it.isNotBlank() } ?: "/opt/cursor/artifacts"
        val dir = File(wanted)
        if (dir.isDirectory || dir.mkdirs()) {
            if (dir.canWrite()) return File(dir, name)
        }
        return File("build/screenshots", name).also { it.parentFile?.mkdirs() }
    }
}

/**
 * Captures the root once layout has settled. A capture taken before the first frame is measured
 * comes back 0 px wide, which made the menu screenshot flaky; this waits for a real size and retries.
 */
fun ComposeContentTestRule.captureStableBitmap(): Bitmap {
    waitForIdle()
    waitUntil(timeoutMillis = 5_000) {
        val size = onRoot().fetchSemanticsNode().size
        size.width > 0 && size.height > 0
    }
    var last: Bitmap? = null
    repeat(5) {
        val image = onRoot().captureToImage()
        if (image.width > 0 && image.height > 0) {
            last = image.toArgbBitmap()
            return last!!
        }
        waitForIdle()
    }
    error("Screenshot stayed empty after layout settled")
}

fun ImageBitmap.toArgbBitmap(): Bitmap {
    val pixels = IntArray(width * height)
    readPixels(pixels)
    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
}

fun Bitmap.writePng(file: File) {
    file.parentFile?.mkdirs()
    FileOutputStream(file).use { compress(Bitmap.CompressFormat.PNG, 100, it) }
}
