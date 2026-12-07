package dev.ruka.keyline.ui.home

import android.app.Application
import android.app.WallpaperManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.view.WindowManager
import dev.ruka.keyline.domain.model.UserPreferences
import dev.ruka.keyline.domain.theme.BgKind
import dev.ruka.keyline.domain.theme.ThemePresets
import java.io.File
import kotlin.math.max

/**
 * Renders the home background, without the dim or scrim drawn over it, and
 * sets it as both the system and lock-screen wallpaper.
 */
object LockWallpaper {
    private const val MAX_SIDE = 2048

    fun apply(app: Application, prefs: UserPreferences) {
        val bitmap = render(app, prefs)
        val lock = bitmap.copy(bitmap.config ?: Bitmap.Config.ARGB_8888, false)
        try {
            val manager = WallpaperManager.getInstance(app)
            // One combined call leaves the lock record on the fallback image.
            manager.setBitmap(bitmap, null, true, WallpaperManager.FLAG_SYSTEM)
            manager.setBitmap(lock, null, true, WallpaperManager.FLAG_LOCK)
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
            if (!lock.isRecycled) lock.recycle()
        }
    }

    fun render(app: Application, prefs: UserPreferences): Bitmap {
        val look = ThemePresets.resolve(prefs)
        val (width, height) = displaySize(app)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        when (look.bgKind) {
            BgKind.Solid -> canvas.drawColor(look.bgColor.toInt())
            BgKind.Gradient -> {
                val paint = Paint().apply {
                    shader = LinearGradient(
                        0f,
                        0f,
                        0f,
                        height.toFloat(),
                        look.bgColor.toInt(),
                        look.bgColor2.toInt(),
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
            }
            BgKind.Gallery -> {
                val decoded = decodeFile(File(app.filesDir, "wallpapers/custom.jpg"), width, height)
                if (decoded == null) {
                    canvas.drawColor(look.bgColor.toInt())
                } else {
                    drawCenterCrop(canvas, decoded, width, height, alignEnd = false)
                    decoded.recycle()
                }
            }
            BgKind.BuiltIn -> {
                val id = artworkId(app, look.autoWallpaper, look.wallpaperId)
                val decoded = decodeResource(app, wallpaperRes(id), width, height)
                if (decoded == null) {
                    canvas.drawColor(look.bgColor.toInt())
                } else {
                    val alignEnd = id == "classic-dark" || id == "classic-light"
                    drawCenterCrop(canvas, decoded, width, height, alignEnd)
                    decoded.recycle()
                }
            }
        }
        return bitmap
    }

    fun displaySize(app: Application): Pair<Int, Int> {
        val raw = runCatching {
            val bounds = app.getSystemService(WindowManager::class.java).currentWindowMetrics.bounds
            bounds.width() to bounds.height()
        }.getOrElse {
            val metrics = app.resources.displayMetrics
            metrics.widthPixels to metrics.heightPixels
        }
        return raw.first.coerceIn(1, MAX_SIDE) to raw.second.coerceIn(1, MAX_SIDE)
    }

    internal fun sampleSize(width: Int, height: Int, reqWidth: Int, reqHeight: Int): Int {
        var sample = 1
        if (width <= 0 || height <= 0) return 1
        while (width / (sample * 2) >= reqWidth && height / (sample * 2) >= reqHeight) sample *= 2
        return sample
    }

    private fun artworkId(app: Application, auto: Boolean, wallpaperId: String): String {
        if (!auto) return wallpaperId
        val night = app.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return if (night == Configuration.UI_MODE_NIGHT_YES) "classic-dark" else "classic-light"
    }

    private fun decodeFile(file: File, reqWidth: Int, reqHeight: Int): Bitmap? {
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, reqWidth, reqHeight)
        }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    private fun decodeResource(app: Application, res: Int, reqWidth: Int, reqHeight: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(app.resources, res, bounds)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, reqWidth, reqHeight)
        }
        return BitmapFactory.decodeResource(app.resources, res, opts)
    }

    private fun drawCenterCrop(canvas: Canvas, src: Bitmap, width: Int, height: Int, alignEnd: Boolean) {
        if (src.width <= 0 || src.height <= 0) return
        val scale = max(width.toFloat() / src.width, height.toFloat() / src.height)
        val drawnW = src.width * scale
        val drawnH = src.height * scale
        val left = if (alignEnd) width - drawnW else (width - drawnW) / 2f
        val top = (height - drawnH) / 2f
        canvas.drawBitmap(src, null, RectF(left, top, left + drawnW, top + drawnH), Paint(Paint.FILTER_BITMAP_FLAG))
    }
}
