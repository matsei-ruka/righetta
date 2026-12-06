package dev.ruka.keyline.data.icons

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.core.graphics.PathParser
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.GZIPInputStream

/**
 * Lawnicons line art, packed by tools/pack_lawnicons.py.
 * Lookup is component, then package, then the launcher activity name.
 */
internal object Lawnicons {
    fun bitmap(context: Context, component: ComponentName, size: Int, color: Int): Bitmap? {
        val index = load(context) ?: return null
        val named = calendarDay(index, component)
        val glyph = named ?: find(index, component) ?: return null
        return draw(glyph, size, color)
    }

    private fun calendarDay(index: Index, component: ComponentName): Glyph? {
        val blob = (component.packageName + component.className).lowercase()
        if (!blob.contains("calendar")) return null
        val day = java.time.LocalDate.now().dayOfMonth
        val icon = index.drawable["themediconcalendar$day"] ?: index.drawable["themediconcalendar1"] ?: return null
        return index.glyphs[icon]
    }

    private fun find(index: Index, component: ComponentName): Glyph? {
        val exact = "${component.packageName}/${component.className}"
        index.component[exact]?.let { return index.glyphs[it] }
        index.packages[component.packageName]?.let { return index.glyphs[it] }
        val simple = normalize(component.className.substringAfterLast('.').substringAfterLast('$'))
        index.simple[simple]?.let { return index.glyphs[it] }
        val stripped = simple.removeSuffix("activity").removeSuffix("launcher")
        if (stripped.length >= 4) index.simple[stripped]?.let { return index.glyphs[it] }
        val tail = normalize(component.packageName.substringAfterLast('.'))
        if (tail.length >= 4) index.drawable[tail]?.let { return index.glyphs[it] }
        if (simple.length >= 5) index.drawable[simple]?.let { return index.glyphs[it] }
        if (simple.length >= 6) {
            fuzzy(index, simple)?.let { return index.glyphs[it] }
        }
        return null
    }

    private fun fuzzy(index: Index, needle: String): Int? {
        var hit: Int? = null
        for ((name, icon) in index.drawable) {
            if (name.length < 5) continue
            if (!name.contains(needle) && !needle.contains(name)) continue
            if (hit != null && hit != icon) return null
            hit = icon
        }
        return hit
    }

    private fun normalize(value: String): String = buildString(value.length) {
        for (ch in value) {
            if (ch in 'a'..'z' || ch in '0'..'9') append(ch)
            else if (ch in 'A'..'Z') append(ch.lowercaseChar())
        }
    }

    private fun draw(glyph: Glyph, size: Int, color: Int): Bitmap? {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val scale = size / glyph.viewBox
        if (scale <= 0f) return null
        canvas.scale(scale, scale)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        for (shape in glyph.shapes) {
            paint.strokeWidth = shape.stroke
            when (shape) {
                is Shape.Stroke -> {
                    val path = runCatching { PathParser.createPathFromPathData(shape.data) }.getOrNull() ?: continue
                    canvas.drawPath(path, paint)
                }
                is Shape.Circle -> canvas.drawCircle(shape.cx, shape.cy, shape.r, paint)
                is Shape.RoundRect -> canvas.drawRoundRect(
                    shape.x,
                    shape.y,
                    shape.x + shape.w,
                    shape.y + shape.h,
                    shape.rx,
                    shape.rx,
                    paint,
                )
                is Shape.Oval -> canvas.drawOval(
                    shape.cx - shape.rx,
                    shape.cy - shape.ry,
                    shape.cx + shape.rx,
                    shape.cy + shape.ry,
                    paint,
                )
            }
        }
        if (IconMask.alphaCoverage(pixels(bitmap)) < 0.01f) return null
        return bitmap
    }

    private fun pixels(bitmap: Bitmap): IntArray {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return pixels
    }

    @Volatile private var index: Index? = null
    @Volatile private var failed = false

    private fun load(context: Context): Index? {
        index?.let { return it }
        if (failed) return null
        synchronized(this) {
            index?.let { return it }
            val loaded = runCatching { read(context) }.getOrNull()
            if (loaded == null) {
                failed = true
                return null
            }
            index = loaded
            return loaded
        }
    }

    private fun read(context: Context): Index {
        val packed = context.assets.open("lawnicons.rgic").use { input ->
            GZIPInputStream(input).readBytes()
        }
        val buffer = ByteBuffer.wrap(packed).order(ByteOrder.LITTLE_ENDIAN)
        val magic = ByteArray(4)
        buffer.get(magic)
        if (!magic.contentEquals(MAGIC)) error("bad icon pack")
        val version = buffer.short.toInt() and 0xffff
        if (version != 1) error("bad icon pack")
        val iconCount = buffer.int
        val componentCount = buffer.int
        val packageCount = buffer.int
        val simpleCount = buffer.int
        val drawableCount = buffer.int
        if (iconCount !in 1..20000) error("bad icon pack")
        val glyphs = Array(iconCount) { readGlyph(buffer) }
        val component = HashMap<String, Int>(componentCount)
        val packages = HashMap<String, Int>(packageCount)
        val simple = HashMap<String, Int>(simpleCount)
        val drawable = HashMap<String, Int>(drawableCount)
        repeat(componentCount) { readMap(buffer, component, iconCount) }
        repeat(packageCount) { readMap(buffer, packages, iconCount) }
        repeat(simpleCount) { readMap(buffer, simple, iconCount) }
        repeat(drawableCount) { readMap(buffer, drawable, iconCount) }
        return Index(glyphs, component, packages, simple, drawable)
    }

    private fun readGlyph(buffer: ByteBuffer): Glyph {
        val viewBox = (buffer.short.toInt() and 0xffff) / 10f
        val count = buffer.short.toInt() and 0xffff
        val shapes = ArrayList<Shape>(count)
        repeat(count) {
            val kind = buffer.get().toInt() and 0xff
            val stroke = (buffer.short.toInt() and 0xffff) / 100f
            shapes += when (kind) {
                1 -> Shape.Stroke(stroke, readString(buffer))
                2 -> Shape.Circle(stroke, buffer.float, buffer.float, buffer.float)
                3 -> Shape.RoundRect(stroke, buffer.float, buffer.float, buffer.float, buffer.float, buffer.float)
                4 -> Shape.Oval(stroke, buffer.float, buffer.float, buffer.float, buffer.float)
                else -> error("bad icon pack")
            }
        }
        return Glyph(if (viewBox > 1f) viewBox else 192f, shapes)
    }

    private fun readMap(buffer: ByteBuffer, into: HashMap<String, Int>, iconCount: Int) {
        buffer.get()
        val icon = buffer.int
        val key = readString(buffer)
        if (icon in 0 until iconCount) into[key] = icon
    }

    private fun readString(buffer: ByteBuffer): String {
        val length = buffer.short.toInt() and 0xffff
        if (length > 20000) error("bad icon pack")
        val bytes = ByteArray(length)
        buffer.get(bytes)
        return String(bytes, Charsets.UTF_8)
    }

    private val MAGIC = byteArrayOf('R'.code.toByte(), 'G'.code.toByte(), 'I'.code.toByte(), 'C'.code.toByte())

    private class Index(
        val glyphs: Array<Glyph>,
        val component: HashMap<String, Int>,
        val packages: HashMap<String, Int>,
        val simple: HashMap<String, Int>,
        val drawable: HashMap<String, Int>,
    )

    private class Glyph(val viewBox: Float, val shapes: List<Shape>)

    private sealed class Shape(val stroke: Float) {
        class Stroke(stroke: Float, val data: String) : Shape(stroke)
        class Circle(stroke: Float, val cx: Float, val cy: Float, val r: Float) : Shape(stroke)
        class RoundRect(
            stroke: Float,
            val x: Float,
            val y: Float,
            val w: Float,
            val h: Float,
            val rx: Float,
        ) : Shape(stroke)
        class Oval(stroke: Float, val cx: Float, val cy: Float, val rx: Float, val ry: Float) : Shape(stroke)
    }
}
