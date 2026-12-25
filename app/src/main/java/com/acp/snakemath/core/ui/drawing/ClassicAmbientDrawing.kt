package com.acp.snakemath.core.ui.drawing

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.core.graphics.withTranslation

/** V5 cricket from P-023, in logical cell coordinates. The grass is the board's own (GrassDrawing). */
internal class ClassicAmbientDrawing {
    private val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xffe3bd59.toInt() }
    private val brown = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xff64402a.toInt() }
    private val antennaPaint = Paint(gold).apply {
        style = Paint.Style.STROKE
        strokeWidth = .04f
    }
    private val legPaint = Paint(brown).apply {
        style = Paint.Style.STROKE
        strokeWidth = .058f
    }
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66071611 }
    private val antennas = Path().apply {
        moveTo(.66f, .41f)
        lineTo(.48f, .065f)
        moveTo(.75f, .44f)
        lineTo(.94f, .095f)
    }
    private val legs = Path().apply {
        moveTo(.47f, .69f)
        lineTo(.24f, .33f)
        lineTo(.075f, .9f)
        moveTo(.61f, .69f)
        lineTo(.79f, .905f)
    }

    fun draw(canvas: Canvas, ambient: ClassicAmbientBoard, fraction: Float) {
        for (hop in ambient.hops) drawCricket(canvas, hop, fraction)
    }

    private fun drawCricket(canvas: Canvas, hop: ClassicCricketHop, fraction: Float) {
        canvas.withTranslation(hop.xAt(fraction), hop.yAt(fraction)) {
            drawOval(.2148f, .75432f, .7852f, .84168f, shadow)
            translate(if (hop.facingRight) .19f else .81f,
                CRICKET_SPRITE_ORIGIN_Y - hop.liftAt(fraction))
            scale(if (hop.facingRight) .62f else -.62f, .42f)
            drawPath(antennas, antennaPaint)
            drawOval(.12f, .39f, .74f, .79f, gold)
            drawCircle(.73f, .47f, .19f, gold)
            drawCircle(.79f, .42f, .061f, brown)
            drawOval(.17f, .44f, .58f, .64f, brown)
            drawPath(legs, legPaint)
        }
    }
}
