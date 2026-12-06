package dev.ruka.keyline.data.icons

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.runtime.mutableIntStateOf
import dev.ruka.keyline.domain.theme.IconStyle
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Glyphs for Monochrome, Outline-in-chip, and Tinted.
 * Lawnicons when the app is mapped, otherwise the system monochrome layer,
 * otherwise a luminance mask of the official icon.
 */
object ThemedIconCache {
    val generation = mutableIntStateOf(0)

    fun bump() {
        generation.intValue++
        memory.evictAll()
    }

    fun peek(key: String): Bitmap? = memory.get(key)

    suspend fun load(
        context: Context,
        component: ComponentName,
        style: IconStyle,
        glyphColor: Int,
        chipColor: Int,
        key: String,
    ): Bitmap = withContext(Dispatchers.Default) {
        memory.get(key)?.let { return@withContext it }
        val version = versionOf(context, component.packageName)
        val file = fileFor(context, "$key|$version")
        decode(file)?.let {
            memory.put(key, it)
            return@withContext it
        }
        val rendered = render(context, component, style, glyphColor)
        memory.put(key, rendered)
        runCatching {
            file.parentFile?.mkdirs()
            file.outputStream().use { rendered.compress(Bitmap.CompressFormat.PNG, 100, it) }
            trim(file.parentFile)
        }.getOrNull()
        rendered
    }

    fun key(
        component: ComponentName,
        style: IconStyle,
        glyphColor: Int,
        chipColor: Int,
        generationValue: Int,
    ): String = "$generationValue|${style.name}|${component.flattenToShortString()}|$glyphColor|$chipColor"

    private fun render(
        context: Context,
        component: ComponentName,
        style: IconStyle,
        glyphColor: Int,
    ): Bitmap {
        val size = 128
        if (style == IconStyle.Monochrome || style == IconStyle.OutlineChip || style == IconStyle.Tinted) {
            Lawnicons.bitmap(context, component, size, glyphColor)?.let { return it }
            monochrome(context, component, size, glyphColor)?.let { return it }
            filtered(context, component, size, glyphColor)?.let { return it }
        }
        return original(context, component, size)
    }

    private fun monochrome(context: Context, component: ComponentName, size: Int, color: Int): Bitmap? {
        val drawable = icon(context, component) as? AdaptiveIconDrawable ?: return null
        val layer = drawable.monochrome ?: return null
        val bitmap = raster(layer, size, 0)
        val pixels = pixels(bitmap)
        val coverage = IconMask.alphaCoverage(pixels)
        if (coverage < 0.05f || coverage > 0.90f) return null
        return tint(bitmap, pixels, color)
    }

    private fun filtered(context: Context, component: ComponentName, size: Int, color: Int): Bitmap? {
        val drawable = icon(context, component) ?: return null
        val bitmap = if (drawable is AdaptiveIconDrawable) {
            val foreground = drawable.foreground ?: return null
            raster(foreground, size, (size * 0.06f).toInt())
        } else {
            raster(drawable, size, 0)
        }
        val masked = IconMask.alphaMask(pixels(bitmap), size, size) ?: return null
        bitmap.setPixels(masked, 0, size, 0, 0, size, size)
        return tint(bitmap, masked, color)
    }

    private fun original(context: Context, component: ComponentName, size: Int): Bitmap {
        val drawable = icon(context, component)
        if (drawable == null) {
            return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        }
        return raster(drawable, size, 0)
    }

    private fun icon(context: Context, component: ComponentName): Drawable? =
        runCatching { context.packageManager.getActivityIcon(component) }.getOrNull()

    private fun raster(drawable: Drawable, size: Int, inset: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(inset, inset, size - inset, size - inset)
        drawable.draw(canvas)
        return bitmap
    }

    private fun tint(bitmap: Bitmap, pixels: IntArray, color: Int): Bitmap {
        val red = color shr 16 and 0xff
        val green = color shr 8 and 0xff
        val blue = color and 0xff
        for (i in pixels.indices) {
            val alpha = pixels[i] ushr 24
            pixels[i] = (alpha shl 24) or (red shl 16) or (green shl 8) or blue
        }
        bitmap.setPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return bitmap
    }

    private fun pixels(bitmap: Bitmap): IntArray {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return pixels
    }

    private fun versionOf(context: Context, packageName: String): Long =
        runCatching {
            context.packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0)).longVersionCode
        }.getOrDefault(0L)

    private fun fileFor(context: Context, key: String): File {
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(File(context.cacheDir, "themed-icons"), digest.take(40) + ".png")
    }

    private fun decode(file: File): Bitmap? {
        if (!file.isFile) return null
        return runCatching { android.graphics.BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }

    private fun trim(dir: File?) {
        val files = dir?.listFiles()?.filter { it.isFile } ?: return
        if (files.size <= 400) return
        files.sortedBy { it.lastModified() }.take(files.size - 200).forEach { it.delete() }
    }

    private val memory = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount.coerceAtLeast(1)
    }
}
