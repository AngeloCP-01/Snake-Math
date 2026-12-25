package com.acp.snakemath.core.ui.drawing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.core.graphics.createBitmap
import com.acp.snakemath.core.model.SnakeSkin
import kotlin.math.ceil

/**
 * A skin's marks, drawn once with soft edges at the size of one board's cells: each on its own, for the
 * older drawing, and side by side in one picture, so that one call draws many of them.
 */
internal class SkinAtlas private constructor(
    val bitmap: Bitmap,
    val sprites: List<Bitmap>,
    /** Each sprite's left edge in [bitmap]. */
    val starts: IntArray,
    /** Each sprite's left, top, right and bottom around its mark's centre, in cells. */
    val boxes: FloatArray,
) {
    companion object {
        /** The board, the shop's two picture sizes and a change of board size, without keeping old ones. */
        private const val KEPT = 6
        private val cache = object : LinkedHashMap<Pair<SnakeSkin, Double>, SkinAtlas>(KEPT, .75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Pair<SnakeSkin, Double>, SkinAtlas>?) =
                size > KEPT
        }

        @Synchronized
        fun of(look: SkinLook, cellPx: Double): SkinAtlas = cache.getOrPut(look.skin to cellPx) { make(look, cellPx) }

        private fun make(look: SkinLook, cellPx: Double): SkinAtlas {
            // Room for the soft edge, and a clear rim so that filtering finds nothing of a neighbour.
            val pad = (1.5 / cellPx).toFloat()
            val boxes = FloatArray(look.sprites.size * 4)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val sprites = look.sprites.mapIndexed { index, sprite ->
                var left = Float.POSITIVE_INFINITY
                var top = Float.POSITIVE_INFINITY
                var right = Float.NEGATIVE_INFINITY
                var bottom = Float.NEGATIVE_INFINITY
                for (shape in sprite.shapes) for (i in shape.points.indices step 2) {
                    left = minOf(left, shape.points[i])
                    top = minOf(top, shape.points[i + 1])
                    right = maxOf(right, shape.points[i])
                    bottom = maxOf(bottom, shape.points[i + 1])
                }
                left -= pad
                top -= pad
                val width = ceil((right + pad - left) * cellPx).toInt().coerceAtLeast(1)
                val height = ceil((bottom + pad - top) * cellPx).toInt().coerceAtLeast(1)
                boxes[index * 4] = left
                boxes[index * 4 + 1] = top
                boxes[index * 4 + 2] = left + (width / cellPx).toFloat()
                boxes[index * 4 + 3] = top + (height / cellPx).toFloat()
                createBitmap(width, height).also { bitmap ->
                    val canvas = Canvas(bitmap)
                    canvas.scale(cellPx.toFloat(), cellPx.toFloat())
                    canvas.translate(-left, -top)
                    val path = Path()
                    for (shape in sprite.shapes) {
                        path.rewind()
                        path.moveTo(shape.points[0], shape.points[1])
                        for (i in 2 until shape.points.size step 2) path.lineTo(shape.points[i], shape.points[i + 1])
                        path.close()
                        paint.color = shape.color
                        canvas.drawPath(path, paint)
                    }
                }
            }
            val starts = IntArray(sprites.size)
            var across = 0
            for (i in sprites.indices) {
                starts[i] = across
                across += sprites[i].width
            }
            val atlas = createBitmap(across, sprites.maxOf { it.height })
            Canvas(atlas).let { canvas ->
                for (i in sprites.indices) canvas.drawBitmap(sprites[i], starts[i].toFloat(), 0f, null)
            }
            return SkinAtlas(atlas, sprites, starts, boxes)
        }
    }
}
