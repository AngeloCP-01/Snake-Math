package com.acp.snakemath.core.ui.drawing

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import com.acp.snakemath.core.ui.theme.GameDrawingTokens as Tokens

/** Where the snout of the head picture ends, as a share of the picture's width and in cells from the head. */
internal const val SNOUT_SHARE = .858f
private const val SNOUT = .306f
/** Half the width of the snout. */
private const val HALF_WIDTH = .195f
/** How far the open jaw shows beyond the snout. */
private const val SHOWS = .3f
/** The mouth counts as shut below this. */
internal const val MOUTH_SHUT = .04f

/**
 * The lower jaw, drawn under the head picture so that the head keeps its shape. It has the width of the
 * snout and ends in a soft, rounded point. The shape is the preview's, in cells from the head's point,
 * with the head facing right.
 */
internal class MouthDrawing(
    /** The outline, which is the skin's own line colour. */
    private val line: Int = Tokens.jaw[0],
) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val layers = Array(Tokens.jaw.size) { Path() }
    private var built = -1f

    /** [open] runs from 0 to 1. The canvas is already at the head and turned with it. */
    fun draw(canvas: Canvas, open: Float) {
        if (open <= MOUTH_SHUT) return
        if (open != built) build(open)
        for (i in layers.indices) {
            paint.color = if (i == 0) line else Tokens.jaw[i]
            canvas.drawPath(layers[i], paint)
        }
    }

    private fun build(open: Float) {
        built = open
        val tip = SNOUT + .04f + (SHOWS - .04f) * open
        layer(layers[0], tip, HALF_WIDTH * 1.09f)
        layer(layers[1], tip - .019f, HALF_WIDTH)
        layer(layers[2], tip - .073f, HALF_WIDTH * .78f)
        layer(layers[3], tip - .133f, HALF_WIDTH * .36f)
    }

    private fun layer(path: Path, end: Float, half: Float) {
        val base = -.01f
        val flare = .079f
        val shoulder = end - .149f
        val round = half * .3f
        path.rewind()
        path.moveTo(base, -half)
        path.lineTo(flare, -half)
        path.cubicTo(shoulder, -half * .98f, end - .066f, -half * .62f, end - .0245f, -round)
        path.quadTo(end, -round * .45f, end, 0f)
        path.quadTo(end, round * .45f, end - .0245f, round)
        path.cubicTo(end - .066f, half * .62f, shoulder, half * .98f, flare, half)
        path.lineTo(base, half)
        path.close()
    }
}
