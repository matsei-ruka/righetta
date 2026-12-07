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
data class WallpaperWrite(val ok: Boolean, val detail: String)

object LockWallpaper {
    private const val MAX_SIDE = 2048

    fun apply(app: Application, prefs: UserPreferences): WallpaperWrite {
        val manager = WallpaperManager.getInstance(app)
        val supported = runCatching { manager.isWallpaperSupported }.getOrDefault(false)
        val allowed = runCatching { manager.isSetWallpaperAllowed }.getOrDefault(false)
        dev.ruka.keyline.update.UpdateLog.line(
            "wallpaper",
            "supported=$supported allowed=$allowed",
        )
        val beforeSystem = wallpaperId(manager, WallpaperManager.FLAG_SYSTEM)
        val beforeLock = wallpaperId(manager, WallpaperManager.FLAG_LOCK)
        if (!supported || !allowed) {
            val reason = if (!supported) "wallpaper not supported" else "set wallpaper not allowed"
            dev.ruka.keyline.update.UpdateLog.line("wallpaper", "refused $reason")
            dev.ruka.keyline.update.UpdateLog.persist(app)
            return WallpaperWrite(false, reason)
        }
        val bitmap = render(app, prefs)
        val lock = bitmap.copy(bitmap.config ?: Bitmap.Config.ARGB_8888, false)
        return try {
            val systemOk = setBitmap(manager, bitmap, WallpaperManager.FLAG_SYSTEM, beforeSystem)
            val lockOk = setBitmap(manager, lock, WallpaperManager.FLAG_LOCK, beforeLock)
            val afterSystem = wallpaperId(manager, WallpaperManager.FLAG_SYSTEM)
            val afterLock = wallpaperId(manager, WallpaperManager.FLAG_LOCK)
            val changed = afterSystem != beforeSystem || afterLock != beforeLock
            dev.ruka.keyline.update.UpdateLog.line(
                "wallpaper",
                "system $beforeSystem -> $afterSystem lock $beforeLock -> $afterLock changed=$changed",
            )
            dev.ruka.keyline.update.UpdateLog.persist(app)
            if (systemOk && lockOk) {
                WallpaperWrite(true, "applied")
            } else {
                WallpaperWrite(false, "setBitmap did not finish")
            }
        } catch (error: Throwable) {
            val reason = error.message?.take(180) ?: error.javaClass.simpleName
            dev.ruka.keyline.update.UpdateLog.error("wallpaper", error)
            dev.ruka.keyline.update.UpdateLog.persist(app)
            WallpaperWrite(false, reason)
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
            if (!lock.isRecycled) lock.recycle()
        }
    }

    private fun setBitmap(manager: WallpaperManager, bitmap: Bitmap, which: Int, before: Int): Boolean {
        val exec = java.util.concurrent.Executors.newSingleThreadExecutor()
        val future = exec.submit<Unit> {
            manager.setBitmap(bitmap, null, true, which)
        }
        return try {
            future.get(8, java.util.concurrent.TimeUnit.SECONDS)
            true
        } catch (_: java.util.concurrent.TimeoutException) {
            // The image is often installed before the completion callback returns.
            wallpaperId(manager, which) != before
        } catch (error: java.util.concurrent.ExecutionException) {
            throw error.cause ?: error
        } finally {
            exec.shutdown()
        }
    }

    private fun wallpaperId(manager: WallpaperManager, which: Int): Int {
        val exec = java.util.concurrent.Executors.newSingleThreadExecutor()
        return try {
            exec.submit<Int> { manager.getWallpaperId(which) }.get(2, java.util.concurrent.TimeUnit.SECONDS)
        } catch (_: Throwable) {
            -1
        } finally {
            exec.shutdownNow()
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
