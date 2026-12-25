package com.acp.snakemath.core.ui.drawing

import android.graphics.Canvas
import android.graphics.Paint
import androidx.core.graphics.withTranslation
import com.acp.snakemath.core.model.BoardSize

/** Draws only the critter assigned to this board. */
internal class ClassicAmbientDrawing(private val critter: ClassicCritter, private val board: BoardSize) {
    private val art = CollectibleArt(critter.halfWidth, critter.top, critter.bottom) {
        CollectiblePainter(it).critter(critter)
    }
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66060E10 }

    fun draw(canvas: Canvas, ambient: ClassicAmbientBoard, fraction: Float, motion: BoardMotion) {
        for (i in ambient.hops.indices) {
            val hop = ambient.hops[i]
            val x = critterX(critter, hop, fraction, board)
            val y = critterGroundY(critter, hop, fraction, board) + critter.shadowOffset
            val swallowed = i == motion.swallowedCritter
            shadow.alpha = if (swallowed) (0x66 * (1f - swallowPull(motion.swallowGap))).toInt() else 0x66
            canvas.drawOval(x - critter.shadowWidth, y - critter.shadowHeight,
                x + critter.shadowWidth, y + critter.shadowHeight, shadow)
            if (!swallowed) sprite(canvas, hop, x, critterY(critter, hop, fraction, board), 1f)
        }
    }

    /** Travel from the current hop pose to the same point inside the mouth as a fruit. */
    fun drawSwallowed(canvas: Canvas, ambient: ClassicAmbientBoard, fraction: Float, motion: BoardMotion,
        headX: Float, headY: Float) {
        val index = motion.swallowedCritter
        if (index < 0) return
        val hop = ambient.hops[index]
        val pull = swallowPull(motion.swallowGap)
        val ahead = swallowAhead(motion.swallowGap, pull)
        val scale = swallowScale(pull)
        val dx = critterX(critter, hop, fraction, board) - (hop.catchCell.x + .5f)
        val dy = critterY(critter, hop, fraction, board) - (hop.catchCell.y + .5f)
        val x = wrap(headX + motion.direction.dx * ahead + dx * (1f - pull), board.columns)
        val y = wrap(headY + motion.direction.dy * ahead + dy * (1f - pull), board.rows)
        val extraX = when {
            x - critter.halfWidth * scale < 0f -> board.columns
            x + critter.halfWidth * scale > board.columns -> -board.columns
            else -> 0
        }
        val extraY = when {
            y + critter.top * scale < 0f -> board.rows
            y + critter.bottom * scale > board.rows -> -board.rows
            else -> 0
        }
        sprite(canvas, hop, x, y, scale)
        if (extraX != 0) sprite(canvas, hop, x + extraX, y, scale)
        if (extraY != 0) sprite(canvas, hop, x, y + extraY, scale)
        if (extraX != 0 && extraY != 0) sprite(canvas, hop, x + extraX, y + extraY, scale)
    }

    private fun sprite(canvas: Canvas, hop: ClassicCricketHop, x: Float, y: Float, size: Float) {
        canvas.withTranslation(x, y) {
            scale(if (hop.facingRight) size else -size, size)
            art.draw(this)
        }
    }

    private fun wrap(point: Float, size: Int): Float {
        val wrapped = point % size
        return if (wrapped < 0f) wrapped + size else wrapped
    }
}
