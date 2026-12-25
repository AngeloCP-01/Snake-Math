package com.acp.snakemath.core.ui.drawing

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.graphics.withTranslation
import com.acp.snakemath.core.ui.theme.GameDrawingTokens as Tokens

/**
 * The gold coin of the approved shop preview, in cell units. The board, the coin counts and the results
 * card all draw it from here.
 */
internal class CoinDrawing {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val mark = Path().apply {
        moveTo(-.12f, .1f)
        cubicTo(-.16f, -.12f, .02f, -.2f, .15f, -.19f)
        cubicTo(.17f, -.03f, .08f, .13f, -.12f, .1f)
        close()
    }
    private val shine = Path().apply {
        moveTo(-.2f, -.2f)
        quadTo(-.12f, -.29f, 0f, -.3f)
    }
    private val ring = RectF(-Tokens.COIN_RING_RADIUS, -Tokens.COIN_RING_RADIUS,
        Tokens.COIN_RING_RADIUS, Tokens.COIN_RING_RADIUS)

    /** The coin on the ground, centred on the origin. */
    fun draw(canvas: Canvas) {
        fill.color = Tokens.COIN_SHADOW
        canvas.drawOval(-.28f, .25f, .32f, .43f, fill)
        face(canvas)
    }

    /** How long the coin stays: [left] is the part of the ring still showing, from the top. */
    fun drawRing(canvas: Canvas, left: Float) {
        line.color = Tokens.COIN_FACE
        line.strokeWidth = Tokens.COIN_RING_WIDTH
        canvas.drawArc(ring, -90f, 360f * left, false, line)
    }

    /** The coin without its shadow, fitted into a square of [size] pixels at the origin. */
    fun drawIcon(canvas: Canvas, size: Float) {
        val scale = size / ICON_HEIGHT
        canvas.withTranslation(size / 2, size / 2 - ICON_MIDDLE * scale) {
            scale(scale, scale)
            face(this)
        }
    }

    private fun face(canvas: Canvas) {
        fill.color = Tokens.COIN_EDGE
        canvas.drawCircle(0f, 0f, .36f, fill)
        fill.color = Tokens.COIN_FACE
        canvas.drawCircle(0f, -.03f, .34f, fill)
        line.color = Tokens.COIN_RIM
        line.strokeWidth = .045f
        canvas.drawCircle(0f, -.03f, .25f, line)
        fill.color = Tokens.COIN_EDGE
        canvas.drawPath(mark, fill)
        line.color = Tokens.COIN_SHINE
        line.strokeWidth = .05f
        canvas.drawPath(shine, line)
    }

    private companion object {
        const val ICON_HEIGHT = .8f
        const val ICON_MIDDLE = -.02f
    }
}
