package com.acp.snakemath.core.ui.drawing

import android.graphics.Bitmap
import androidx.test.platform.app.InstrumentationRegistry
import com.acp.snakemath.core.model.SnakeSkin
import com.acp.snakemath.core.ui.theme.GrassTokens
import com.acp.snakemath.testutil.keepScreenshot
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Test

/** The still pictures are drawn without the graphics hardware, and must show the grass as a round does. */
class GrassPictureTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    /** The snake along the upper row, having come up from the row below. */
    private val scene = PictureScene(BoardRect(0.0, 0.0, 6.0, 3.0),
        listOf(PictureCell(4, 1), PictureCell(3, 1), PictureCell(2, 1)),
        listOf(PictureCell(1, 1), PictureCell(1, 2), PictureCell(0, 2)))

    @Test fun theGrassBesideTheSnakeLiesPressedRatherThanGone() {
        val picture = renderPicture(context.resources, SnakeSkin.LEAFY, scene, 600, 300)
        context.keepScreenshot(picture, "grass-picture")
        val pressed = count(picture, GrassTokens.PRESSED)
        assertTrue("$pressed pixels of pressed grass", pressed > 100)
    }

    private fun count(bitmap: Bitmap, color: Int): Int {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return pixels.count { pixel ->
            listOf(0, 8, 16).all { abs((pixel shr it and 255) - (color shr it and 255)) <= 10 }
        }
    }
}
