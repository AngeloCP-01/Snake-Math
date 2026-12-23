package com.acp.snakemath.core.ui.drawing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation

/** V4 grass and V5 cricket from P-023, in logical cell coordinates. */
internal class ClassicAmbientDrawing {
    private val grass = prepareGrass()
    private val grassBounds = RectF(0f, 0f, 1f, 1f)
    private val grassPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply { alpha = 204 }
    private val swayMatrix = Matrix()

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
        val grassTime = ambient.grassTimeMillis(fraction)
        for (tuft in ambient.grass) drawGrass(canvas, tuft, grassTime)
        for (hop in ambient.hops) drawCricket(canvas, hop, fraction)
    }

    private fun drawGrass(canvas: Canvas, tuft: ClassicGrassTuft, timeMillis: Double) {
        canvas.withTranslation(tuft.cell.x + .19f, tuft.cell.y + .24f) {
            if (tuft.speed > 0.0) {
                // Pivot on the shared blade root line in scaled cell coordinates.
                swayMatrix.setSkew(-tuft.swayAt(timeMillis) / GRASS_SCALE_Y, 0f, 0f,
                    GRASS_ROOT_Y * GRASS_SCALE_Y)
                concat(swayMatrix)
            }
            scale(.62f, GRASS_SCALE_Y)
            drawBitmap(grass, null, grassBounds, grassPaint)
        }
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

private const val GRASS_ROOT_Y = .94f
private const val GRASS_SCALE_Y = .56f
private const val GRASS_BITMAP_SIZE = 128

/** Bake all five blades together for a single 80% opacity composite at draw time. */
private fun prepareGrass(): Bitmap {
    val bitmap = createBitmap(GRASS_BITMAP_SIZE, GRASS_BITMAP_SIZE, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap).apply { scale(GRASS_BITMAP_SIZE.toFloat(), GRASS_BITMAP_SIZE.toFloat()) }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val path = Path()
    val heights = floatArrayOf(.48f, .23f, .05f, .23f, .48f)
    for ((index, height) in heights.withIndex()) {
        val root = .32f + index * .09f
        val tip = .035f + index * .23f
        path.rewind()
        path.moveTo(root - .08f, GRASS_ROOT_Y)
        path.quadTo(root - .065f, .58f, tip, height)
        path.quadTo(root + .13f, .54f, root + .08f, GRASS_ROOT_Y)
        path.close()
        paint.color = if (index % 2 == 0) 0xff1b6d35.toInt() else 0xff2b8243.toInt()
        canvas.drawPath(path, paint)
    }
    return bitmap
}
