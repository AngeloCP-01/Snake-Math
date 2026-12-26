package com.acp.snakemath.core.ui.drawing

import android.graphics.Canvas
import android.graphics.Paint
import com.acp.snakemath.core.model.BoardSize

/** Draws only the critter assigned to this board. */
internal class ClassicAmbientDrawing(private val critter: ClassicCritter, private val board: BoardSize,
    private val atlas: CritterAtlas) {
    private val frame = CritterFrame(critter, board)
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF060E10.toInt() }

    fun draw(canvas: Canvas, ambient: ClassicAmbientBoard, fraction: Float, motion: BoardMotion) {
        for (i in ambient.hops.indices) {
            val hop = ambient.hops[i]
            frame.set(hop, fraction)
            val x = frame.x
            val y = frame.shadowY
            val swallowed = i == motion.swallowedCritter
            val fade = if (swallowed) 1f - swallowPull(motion.swallowGap) else 1f
            shadow.alpha = (255 * frame.shadowAlpha * fade).toInt()
            canvas.drawOval(x - frame.shadowWidth, y - frame.shadowHeight,
                x + frame.shadowWidth, y + frame.shadowHeight, shadow)
            if (!swallowed) sprite(canvas, hop, x, frame.y, 1f)
        }
    }

    /** Travel from the current hop pose to the same point inside the mouth as a fruit. */
    fun drawSwallowed(canvas: Canvas, ambient: ClassicAmbientBoard, fraction: Float, motion: BoardMotion,
        headX: Float, headY: Float) {
        val index = motion.swallowedCritter
        if (index < 0) return
        val hop = ambient.hops[index]
        frame.set(hop, fraction)
        val pull = swallowPull(motion.swallowGap)
        val ahead = swallowAhead(motion.swallowGap, pull)
        val scale = swallowScale(pull)
        val dx = frame.x - (hop.catchCell.x + .5f)
        val dy = frame.y - (hop.catchCell.y + .5f)
        val x = wrap(headX + motion.direction.dx * ahead + dx * (1f - pull), board.columns)
        val y = wrap(headY + motion.direction.dy * ahead + dy * (1f - pull), board.rows)
        val extraX = when {
            x + frame.left * scale < 0f -> board.columns
            x + frame.right * scale > board.columns -> -board.columns
            else -> 0
        }
        val extraY = when {
            y + frame.top * scale < 0f -> board.rows
            y + frame.bottom * scale > board.rows -> -board.rows
            else -> 0
        }
        sprite(canvas, hop, x, y, scale)
        if (extraX != 0) sprite(canvas, hop, x + extraX, y, scale)
        if (extraY != 0) sprite(canvas, hop, x, y + extraY, scale)
        if (extraX != 0 && extraY != 0) sprite(canvas, hop, x + extraX, y + extraY, scale)
    }

    private fun sprite(canvas: Canvas, hop: ClassicCricketHop, x: Float, y: Float, size: Float) {
        val pivot = critter.shadowOffset
        val scale = size * frame.spriteScale
        canvas.save()
        canvas.translate(x, y + pivot * scale)
        canvas.scale(if (hop.facingRight) scale else -scale, scale)
        canvas.rotate(frame.tilt)
        canvas.scale(frame.wide, frame.tall)
        canvas.translate(0f, -pivot)
        atlas.draw(canvas, frame.pose)
        canvas.restore()
    }

    private fun wrap(point: Float, size: Int): Float {
        val wrapped = point % size
        return if (wrapped < 0f) wrapped + size else wrapped
    }
}
