package dev.ruka.keyline.data.icons

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IconMaskTest {
    @Test
    fun aMarkOnAWhitePlateBecomesAMask() {
        val size = 32
        val pixels = IntArray(size * size) { 0xFFFFFFFF.toInt() }
        for (y in 10 until 22) {
            for (x in 10 until 22) {
                pixels[y * size + x] = 0xFF143C5A.toInt()
            }
        }
        val mask = IconMask.alphaMask(pixels, size, size)
        assertNotNull(mask)
        val ink = mask!!.count { it ushr 24 > 40 }
        assertTrue(ink in 100..200)
        assertTrue(mask[0] ushr 24 == 0)
        assertTrue(mask[16 * size + 16] ushr 24 > 40)
    }

    @Test
    fun aSolidPlateIsRejected() {
        val pixels = IntArray(32 * 32) { 0xFFFFFFFF.toInt() }
        assertNull(IconMask.alphaMask(pixels, 32, 32))
    }

    @Test
    fun aFullBleedPictureIsRejected() {
        val pixels = IntArray(32 * 32) { index ->
            val x = index % 32
            val y = index / 32
            0xFF000000.toInt() or (x * 8 shl 16) or (y * 8 shl 8) or 40
        }
        assertNull(IconMask.alphaMask(pixels, 32, 32))
    }
}
