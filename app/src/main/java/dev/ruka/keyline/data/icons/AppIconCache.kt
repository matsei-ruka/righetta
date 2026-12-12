package dev.ruka.keyline.data.icons

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.runtime.mutableIntStateOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Official and icon-pack bitmaps. The key is the component, its version, and
 * the pixel size. Missing icons load on a background thread.
 */
object AppIconCache {
    val generation = mutableIntStateOf(0)

    fun bump() {
        generation.intValue++
        memory.evictAll()
        synchronized(slots) { slots.clear() }
    }

    fun peek(slot: String): Bitmap? {
        val key = synchronized(slots) { slots[slot] } ?: return null
        return memory.get(key)
    }

    suspend fun load(
        context: Context,
        component: ComponentName,
        size: Int,
        pack: String,
        slot: String,
    ): Bitmap = withContext(Dispatchers.IO) {
        val version = versionOf(context, component.packageName)
        val key = "$slot|$version|$size"
        memory.get(key)?.let { hit ->
            synchronized(slots) { slots[slot] = key }
            return@withContext hit
        }
        val bitmap = render(context, component, size, pack)
        memory.put(key, bitmap)
        synchronized(slots) { slots[slot] = key }
        bitmap
    }

    private fun render(context: Context, component: ComponentName, size: Int, pack: String): Bitmap {
        if (pack.isNotEmpty()) {
            IconPacks.icon(context, pack, component, size)?.let { return it }
        }
        val drawable = runCatching { context.packageManager.getActivityIcon(component) }.getOrNull()
        return raster(drawable, size)
    }

    private fun raster(drawable: Drawable?, size: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        if (drawable == null) return bitmap
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(canvas)
        return bitmap
    }

    private fun versionOf(context: Context, packageName: String): Long =
        runCatching {
            context.packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0)).longVersionCode
        }.getOrDefault(0L)

    private val slots = HashMap<String, String>()

    private val memory = object : LruCache<String, Bitmap>(4 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount.coerceAtLeast(1)
    }
}
