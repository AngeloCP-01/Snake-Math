package com.acp.snakemath.core.ui.drawing

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.acp.snakemath.core.model.BoardTheme
import com.acp.snakemath.core.ui.theme.BoardTokens
import com.acp.snakemath.core.ui.theme.GrassTokens
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Everything on a board's ground that never moves, over its ground colour, from `build()` of the shop design.
 * [canvas] is in cells, with the origin at the first cell. It is drawn once into a picture.
 */
internal fun paintGround(canvas: Canvas, theme: BoardTheme, columns: Int, rows: Int, random: Random) {
    val cells = columns * rows
    /** The design counts things for a board of 192 cells. */
    fun count(of: Int) = of * cells / 192
    fun x() = random.nextFloat() * columns
    fun y() = random.nextFloat() * rows
    val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    fun oval(x: Float, y: Float, wide: Float, high: Float, color: Int) {
        fill.color = color
        canvas.drawOval(x - wide, y - high, x + wide, y + high, fill)
    }
    /** Soft patches of light and shade, from [small] to [large] cells across the middle. */
    fun blots(tones: IntArray, number: Int, small: Float, large: Float) {
        val blot = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until number) {
            val x = x()
            val y = y()
            val radius = small + random.nextFloat() * (large - small)
            val tone = tones[i % tones.size]
            blot.shader = RadialGradient(x, y, radius, tone, tone and 0x00FFFFFF, Shader.TileMode.CLAMP)
            canvas.drawCircle(x, y, radius, blot)
        }
    }
    when (theme) {
        BoardTheme.GRASS -> blots(GrassTokens.blots, count(30), 1f, 3f)
        BoardTheme.SNOW -> with(BoardTokens.Snow) {
            blots(blots, count(44), .8f, 2.6f)
            for (i in 0 until count(70)) {
                fill.color = if (i % 3 != 0) FLAKE else FLAKE_SHADE
                canvas.drawCircle(x(), y(), .02f + random.nextFloat() * .035f, fill)
            }
            line.color = TWIG
            line.strokeWidth = .05f
            for (i in 0 until count(7)) {
                val x = x()
                val y = y()
                canvas.drawLine(x, y, x + .05f, y - .3f, line)
                canvas.drawLine(x + .03f, y - .14f, x + .17f, y - .26f, line)
                canvas.drawLine(x + .02f, y - .1f, x - .12f, y - .2f, line)
                oval(x + .02f, y + .03f, .2f, .07f, DRIFT)
            }
        }
        BoardTheme.DESERT -> with(BoardTokens.Desert) {
            blots(blots, count(36), 1f, 3f)
            line.strokeWidth = .05f
            val ripple = Path()
            for (i in 0 until count(60)) {
                val x = x()
                val y = y()
                val long = .5f + random.nextFloat() * .9f
                line.color = ripples[i % ripples.size]
                ripple.rewind()
                ripple.moveTo(x, y)
                ripple.cubicTo(x + long * .3f, y - .14f, x + long * .6f, y + .14f, x + long, y)
                canvas.drawPath(ripple, line)
            }
            for (i in 0 until count(8)) {
                val x = x()
                val y = y()
                oval(x, y, .12f, .08f, PEBBLE)
                oval(x - .01f, y - .02f, .1f, .055f, PEBBLE_TOP)
            }
        }
        BoardTheme.NIGHT -> blots(BoardTokens.Night.blots, count(36), 1f, 3f)
        BoardTheme.CANDY -> with(BoardTokens.Candy) {
            blots(blots, count(34), 1f, 3f)
            line.strokeWidth = .07f
            for (i in 0 until count(70)) {
                val x = x()
                val y = y()
                val turn = random.nextFloat() * 3.14f
                line.color = sprinkles[i % sprinkles.size]
                canvas.drawLine(x, y, x + cos(turn) * .17f, y + sin(turn) * .17f, line)
            }
        }
        BoardTheme.STONE -> with(BoardTokens.Stone) {
            blots(blots, count(40), .8f, 2.4f)
            for (i in 0 until count(46)) {
                val x = x()
                val y = y()
                val wide = .1f + random.nextFloat() * .2f
                oval(x, y + .04f, wide, wide * .7f, STONE_SHADOW)
                oval(x, y, wide, wide * .68f, stones[i % stones.size])
            }
            blots(intArrayOf(MOSS), count(9), .4f, 1f)
        }
    }
}
