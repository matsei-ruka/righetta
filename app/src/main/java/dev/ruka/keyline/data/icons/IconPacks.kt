package dev.ruka.keyline.data.icons

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.Xml
import org.xmlpull.v1.XmlPullParser

data class IconPackInfo(val packageName: String, val label: String)

object IconPacks {
    fun installed(context: Context): List<IconPackInfo> = runCatching {
        val pm = context.packageManager
        val found = linkedMapOf<String, String>()
        val actions = listOf("org.adw.launcher.THEMES", "com.novalauncher.THEME")
        for (action in actions) {
            val intent = Intent(action)
            val resolved = pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            for (info in resolved) {
                val pkg = info.activityInfo?.packageName ?: continue
                val label = info.loadLabel(pm)?.toString().orEmpty().ifBlank { pkg }
                found.putIfAbsent(pkg, label)
            }
        }
        found.map { IconPackInfo(it.key, it.value) }
    }.getOrDefault(emptyList())

    fun icon(context: Context, packPackage: String, component: ComponentName, size: Int): Bitmap? = runCatching {
        val pack = context.createPackageContext(packPackage, 0)
        val mapped = drawableName(pack, component)
        val drawable = if (mapped != null) {
            val id = pack.resources.getIdentifier(mapped, "drawable", packPackage)
            if (id != 0) pack.resources.getDrawable(id, pack.theme) else null
        } else {
            null
        }
        val base = drawable ?: composeFallback(context, pack, component, size) ?: return null
        base.toBitmap(size)
    }.getOrNull()

    fun monochrome(context: Context, component: ComponentName, size: Int): Bitmap? = runCatching {
        val drawable = context.packageManager.getActivityIcon(component)
        val mono = (drawable as? AdaptiveIconDrawable)?.monochrome
        (mono ?: drawable).toBitmap(size)
    }.getOrNull()

    private fun composeFallback(context: Context, pack: Context, component: ComponentName, size: Int): Drawable? {
        val original = runCatching { context.packageManager.getActivityIcon(component) }.getOrNull() ?: return null
        val backName = firstAttr(pack, "iconback", "img1") ?: return original
        val id = pack.resources.getIdentifier(backName, "drawable", pack.packageName)
        if (id == 0) return original
        val back = pack.resources.getDrawable(id, pack.theme)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        back.setBounds(0, 0, size, size)
        back.draw(canvas)
        val inset = (size * 0.18f).toInt()
        original.setBounds(inset, inset, size - inset, size - inset)
        original.draw(canvas)
        return BitmapDrawable(context.resources, bitmap)
    }

    private fun drawableName(pack: Context, component: ComponentName): String? = runCatching {
        val parser = pack.assets.open("appfilter.xml").use { input ->
            Xml.newPullParser().apply {
                setInput(input, "utf-8")
            }
        }
        val wanted = "ComponentInfo{${component.packageName}/${component.className}}"
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType != XmlPullParser.START_TAG || parser.name != "item") continue
            val comp = parser.getAttributeValue(null, "component") ?: continue
            if (comp == wanted) return parser.getAttributeValue(null, "drawable")
        }
        null
    }.getOrNull()

    private fun firstAttr(pack: Context, tag: String, attr: String): String? = runCatching {
        pack.assets.open("appfilter.xml").use { input ->
            val parser = Xml.newPullParser().apply { setInput(input, "utf-8") }
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == XmlPullParser.START_TAG && parser.name == tag) {
                    return parser.getAttributeValue(null, attr)
                }
            }
        }
        null
    }.getOrNull()

    private fun Drawable.toBitmap(size: Int): Bitmap {
        if (this is BitmapDrawable && bitmap != null && bitmap.width == size) return bitmap
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        setBounds(0, 0, size, size)
        draw(canvas)
        return bitmap
    }
}
