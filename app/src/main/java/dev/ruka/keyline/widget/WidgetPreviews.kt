package dev.ruka.keyline.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What a picker card shows for one widget provider. Never blank: at worst it has an icon, or nothing but text. */
data class WidgetPreview(
    val image: ImageBitmap?,
    val icon: ImageBitmap?,
    val source: Source,
) {
    enum class Source { Image, Layout, Icon, None }

    companion object {
        val None = WidgetPreview(null, null, Source.None)
    }
}

/** Loads picker thumbnails. [cached] answers instantly so scrolling never waits. */
interface WidgetPreviewLoader {
    fun cached(provider: String): WidgetPreview?
    suspend fun load(provider: String): WidgetPreview
    fun clear() {}
}

/**
 * Reads the preview the widget's own app ships: its preview image, or on Android 12+ its preview
 * layout drawn off screen. Falls back to the app icon. Results are cached per provider.
 */
class SystemWidgetPreviews(
    context: Context,
    private val manager: AppWidgetManager = AppWidgetManager.getInstance(context.applicationContext),
) : WidgetPreviewLoader {
    private val appContext = context.applicationContext
    private val cache = LruCache<String, WidgetPreview>(64)
    private var infos: Map<String, AppWidgetProviderInfo>? = null

    override fun cached(provider: String): WidgetPreview? = synchronized(cache) { cache.get(provider) }

    override fun clear() {
        synchronized(cache) { cache.evictAll() }
        infos = null
    }

    override suspend fun load(provider: String): WidgetPreview {
        cached(provider)?.let { return it }
        val info = lookup(provider)
        val result = if (info == null) WidgetPreview.None else render(info)
        synchronized(cache) { cache.put(provider, result) }
        return result
    }

    private suspend fun lookup(provider: String): AppWidgetProviderInfo? {
        val known = infos ?: withContext(Dispatchers.IO) {
            runCatching { manager.installedProviders.associateBy { it.provider.flattenToString() } }
                .getOrDefault(emptyMap())
        }.also { infos = it }
        return known[provider] ?: run {
            val component = ComponentName.unflattenFromString(provider) ?: return null
            known.values.firstOrNull { it.provider == component }
        }
    }

    private suspend fun render(info: AppWidgetProviderInfo): WidgetPreview {
        val dpi = appContext.resources.displayMetrics.densityDpi
        val image = withContext(Dispatchers.IO) {
            runCatching { info.loadPreviewImage(appContext, dpi)?.let { drawableBitmap(it) } }.getOrNull()
        }
        if (image != null) return WidgetPreview(image.asImageBitmap(), null, WidgetPreview.Source.Image)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.previewLayout != 0) {
            val layout = withContext(Dispatchers.Main) { runCatching { layoutBitmap(info) }.getOrNull() }
            if (layout != null) return WidgetPreview(layout.asImageBitmap(), null, WidgetPreview.Source.Layout)
        }

        val icon = withContext(Dispatchers.IO) {
            runCatching { info.loadIcon(appContext, dpi)?.let { drawableBitmap(it, ICON_PX) } }.getOrNull()
        }
        return if (icon != null) WidgetPreview(null, icon.asImageBitmap(), WidgetPreview.Source.Icon) else WidgetPreview.None
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.S)
    private fun layoutBitmap(info: AppWidgetProviderInfo): Bitmap? {
        val density = appContext.resources.displayMetrics.density
        val owner = appContext.createPackageContext(info.provider.packageName, 0)
        val widthDp = (WidgetSizesDp.cellDp(info.targetCellWidth, info.minWidth, density)).coerceIn(80, 360)
        val heightDp = (WidgetSizesDp.cellDp(info.targetCellHeight, info.minHeight, density)).coerceIn(48, 300)
        val width = (widthDp * density).toInt()
        val height = (heightDp * density).toInt()
        val view: View = LayoutInflater.from(owner).inflate(info.previewLayout, FrameLayout(owner), false)
        view.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, width, height)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        return scaled(bitmap, MAX_PX)
    }

    private fun drawableBitmap(drawable: Drawable, maxPx: Int = MAX_PX): Bitmap? {
        val w = drawable.intrinsicWidth.takeIf { it > 0 } ?: DEFAULT_W
        val h = drawable.intrinsicHeight.takeIf { it > 0 } ?: DEFAULT_H
        val scale = minOf(1f, maxPx.toFloat() / maxOf(w, h))
        val width = (w * scale).toInt().coerceAtLeast(1)
        val height = (h * scale).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, width, height)
        drawable.draw(Canvas(bitmap))
        return bitmap
    }

    private fun scaled(bitmap: Bitmap, maxPx: Int): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= maxPx) return bitmap
        val scale = maxPx.toFloat() / longest
        return Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt().coerceAtLeast(1), (bitmap.height * scale).toInt().coerceAtLeast(1), true)
    }

    private object WidgetSizesDp {
        fun cellDp(targetCells: Int, minPx: Int, density: Float): Int =
            if (targetCells > 0) 70 * targetCells - 30 else (minPx / density).toInt().coerceAtLeast(110)
    }

    private companion object {
        const val MAX_PX = 480
        const val ICON_PX = 128
        const val DEFAULT_W = 320
        const val DEFAULT_H = 200
    }
}
