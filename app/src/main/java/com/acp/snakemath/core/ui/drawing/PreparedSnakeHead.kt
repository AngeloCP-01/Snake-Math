package com.acp.snakemath.core.ui.drawing

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalResources
import com.acp.snakemath.R
import kotlin.math.roundToInt

/** The head picture and where its top left lies in the atlas. */
internal class PreparedHead(val bitmap: Bitmap, val left: Int, val top: Int)

/** Extracts the approved right-facing face without mutating the atlas. Call outside drawing. */
fun prepareSnakeHead(source: Bitmap): Bitmap = prepareHead(source).bitmap

internal fun prepareHead(source: Bitmap): PreparedHead {
    require(source.width >= 683 && source.height >= 600)
    val pixels = IntArray(653 * 445)
    source.getPixels(pixels, 0, 653, 30, 155, 653, 445)
    var left = 653; var top = 445; var right = -1; var bottom = -1
    for (y in 0 until 445) for (x in 0 until 653) {
        val alpha = Color.alpha(pixels[y * 653 + x])
        if (alpha < 70) pixels[y * 653 + x] = 0
        if (alpha > 150) {
            left = minOf(left, x); top = minOf(top, y)
            right = maxOf(right, x); bottom = maxOf(bottom, y)
        }
    }
    if (right < left) return PreparedHead(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888), 30, 155)
    val width = right - left + 1
    val height = bottom - top + 1
    val output = IntArray(width * height)
    for (y in 0 until height) for (x in 0 until width) {
        val original = pixels[(top + y) * 653 + left + x]
        val mask = ((x.toDouble() / width - .0504) / (.42 - .0504)).coerceIn(0.0, 1.0)
        val alpha = (Color.alpha(original) * mask).roundToInt()
        output[y * width + x] = (original and 0x00FFFFFF) or (alpha shl 24)
    }
    return PreparedHead(Bitmap.createBitmap(output, width, height, Bitmap.Config.ARGB_8888), 30 + left, 155 + top)
}

@Composable
fun rememberPreparedSnakeHead(): ImageBitmap {
    val resources = LocalResources.current
    return remember(resources) {
        val source = BitmapFactory.decodeResource(resources, R.drawable.snake_path_parts_v1,
            BitmapFactory.Options().apply { inScaled = false })
        prepareSnakeHead(source).asImageBitmap().also { source.recycle() }
    }
}
