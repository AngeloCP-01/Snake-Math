package com.acp.snakemath.core.ui.drawing

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.test.platform.app.InstrumentationRegistry
import com.acp.snakemath.R
import org.junit.Assert.*
import org.junit.Test

class PreparedSnakeHeadTest {
    @Test fun approvedCropPreservesSourceAndFaceWhileFeatheringOnlyRear() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val source = BitmapFactory.decodeResource(context.resources, R.drawable.snake_path_parts_v1,
            BitmapFactory.Options().apply { inScaled = false })
        val before = IntArray(source.width * source.height)
        source.getPixels(before, 0, source.width, 0, 0, source.width, source.height)
        var left = 653; var top = 445; var right = -1; var bottom = -1
        for (y in 0 until 445) for (x in 0 until 653) {
            if (Color.alpha(source.getPixel(30 + x, 155 + y)) > 150) {
                left = minOf(left, x); top = minOf(top, y)
                right = maxOf(right, x); bottom = maxOf(bottom, y)
            }
        }
        val head = prepareSnakeHead(source)
        assertNotSame(source, head)
        assertEquals(right - left + 1, head.width)
        assertEquals(bottom - top + 1, head.height)
        val after = IntArray(before.size)
        source.getPixels(after, 0, source.width, 0, 0, source.width, source.height)
        assertArrayEquals(before, after)
        var preservedFace = 0; var feathered = 0; var cleaned = 0
        for (y in 0 until head.height) for (x in 0 until head.width) {
            val original = source.getPixel(30 + left + x, 155 + top + y)
            val alpha = Color.alpha(original)
            val actual = Color.alpha(head.getPixel(x, y))
            val position = x.toDouble() / head.width
            when {
                alpha < 70 -> { assertEquals(0, actual); cleaned++ }
                position <= .0504 -> assertEquals(0, actual)
                position >= .42 -> {
                    assertEquals(alpha, actual)
                    if (alpha > 150) preservedFace++
                }
                position in .20.. .25 && alpha > 150 -> {
                    assertTrue(actual in 40..145)
                    feathered++
                }
            }
        }
        assertTrue("Compare actual visible face/snout/eye/tongue pixels", preservedFace > 1000)
        assertTrue(feathered > 50)
        assertTrue(cleaned > 50)
    }
    @Test fun fullyTransparentCropReturnsTransparentImageWithoutMutatingInput() {
        val source = Bitmap.createBitmap(2172, 724, Bitmap.Config.ARGB_8888)
        val head = prepareSnakeHead(source)
        assertEquals(0, Color.alpha(head.getPixel(0, 0)))
        assertEquals(0, Color.alpha(source.getPixel(30, 155)))
    }
}
