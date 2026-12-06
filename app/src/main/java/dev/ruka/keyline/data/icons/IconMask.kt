package dev.ruka.keyline.data.icons

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Turns a raster icon into a luminance mask.
 * A flat border color is cleared from the edges so a legacy plate does not
 * become a solid square. Coverage outside 5%..90% means the mark is missing
 * or full-bleed, and the caller should keep the original icon.
 */
object IconMask {
    fun alphaMask(pixels: IntArray, width: Int, height: Int): IntArray? {
        if (width <= 0 || height <= 0 || pixels.size != width * height) return null
        val work = pixels.copyOf()
        clearEdgeBackground(work, width, height)
        val ink = FloatArray(work.size)
        var counted = 0
        for (i in work.indices) {
            val alpha = work[i] ushr 24
            if (alpha < 20) continue
            val red = work[i] shr 16 and 0xff
            val green = work[i] shr 8 and 0xff
            val blue = work[i] and 0xff
            val lum = (0.2126f * red + 0.7152f * green + 0.0722f * blue) / 255f
            val peak = max(red, max(green, blue))
            val floor = min(red, min(green, blue))
            val sat = if (peak == 0) 0f else (peak - floor) / peak.toFloat()
            val darkness = 1f - lum
            ink[i] = (alpha / 255f) * max(darkness, sat * 0.85f + darkness * 0.15f)
            counted++
        }
        val coverage = counted.toFloat() / work.size
        if (counted == 0 || coverage < 0.05f || coverage > 0.90f) return null
        val samples = FloatArray(counted)
        var cursor = 0
        for (value in ink) {
            if (value > 0f) samples[cursor++] = value
        }
        samples.sort()
        val low = samples[(counted * 0.10f).toInt().coerceIn(0, counted - 1)]
        val high = samples[(counted * 0.90f).toInt().coerceIn(0, counted - 1)]
        val flat = high - low < 0.08f
        val out = IntArray(work.size)
        for (i in work.indices) {
            if (ink[i] <= 0f) continue
            val alpha = if (flat) {
                230
            } else {
                val span = ((ink[i] - low) / (high - low)).coerceIn(0f, 1f)
                (70 + 185f * span).toInt()
            }
            out[i] = (alpha.coerceIn(0, 255) shl 24) or 0x00ffffff
        }
        return out
    }

    fun alphaCoverage(pixels: IntArray): Float {
        if (pixels.isEmpty()) return 0f
        var ink = 0
        for (pixel in pixels) {
            if (pixel ushr 24 > 40) ink++
        }
        return ink.toFloat() / pixels.size
    }

    private fun clearEdgeBackground(pixels: IntArray, width: Int, height: Int) {
        val counts = HashMap<Int, Int>()
        fun tally(index: Int) {
            val pixel = pixels[index]
            val key = if (pixel ushr 24 < 24) TRANSPARENT else quantize(pixel)
            counts[key] = (counts[key] ?: 0) + 1
        }
        for (x in 0 until width) {
            tally(x)
            tally((height - 1) * width + x)
        }
        for (y in 0 until height) {
            tally(y * width)
            tally(y * width + width - 1)
        }
        val border = (width + height) * 2
        val dominant = counts.maxByOrNull { it.value } ?: return
        if (dominant.value < border * 0.35f) return
        if (dominant.key == TRANSPARENT) return
        val seen = BooleanArray(pixels.size)
        val queue = ArrayDeque<Int>()
        fun consider(index: Int) {
            if (index < 0 || index >= pixels.size || seen[index]) return
            if (!near(pixels[index], dominant.key)) return
            seen[index] = true
            queue.add(index)
        }
        for (x in 0 until width) {
            consider(x)
            consider((height - 1) * width + x)
        }
        for (y in 0 until height) {
            consider(y * width)
            consider(y * width + width - 1)
        }
        while (queue.isNotEmpty()) {
            val index = queue.removeFirst()
            pixels[index] = 0
            val x = index % width
            val y = index / width
            if (x > 0) consider(index - 1)
            if (x + 1 < width) consider(index + 1)
            if (y > 0) consider(index - width)
            if (y + 1 < height) consider(index + width)
        }
    }

    private fun quantize(pixel: Int): Int {
        val red = (pixel shr 16 and 0xff) and 0xF0
        val green = (pixel shr 8 and 0xff) and 0xF0
        val blue = (pixel and 0xff) and 0xF0
        return (red shl 16) or (green shl 8) or blue
    }

    private fun near(pixel: Int, quantized: Int): Boolean {
        if (pixel ushr 24 < 24) return false
        val red = (pixel shr 16 and 0xff) and 0xF0
        val green = (pixel shr 8 and 0xff) and 0xF0
        val blue = (pixel and 0xff) and 0xF0
        return abs(red - (quantized shr 16 and 0xff)) <= 32 &&
            abs(green - (quantized shr 8 and 0xff)) <= 32 &&
            abs(blue - (quantized and 0xff)) <= 32
    }

    private const val TRANSPARENT = -1
}
