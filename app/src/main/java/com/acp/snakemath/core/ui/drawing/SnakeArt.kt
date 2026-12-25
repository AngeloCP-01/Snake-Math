package com.acp.snakemath.core.ui.drawing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import com.acp.snakemath.core.ui.theme.GameDrawingTokens as Tokens
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

internal class SnakeRibbonPath {
    private var sections = FloatArray(0)
    private var count = 0

    fun setSections(values: List<BodySection>) {
        count = values.size
        if (sections.size < count * 5) sections = FloatArray(count * 5)
        for ((i, section) in values.withIndex()) {
            val index = i * 5
            sections[index] = section.point.x.toFloat()
            sections[index + 1] = section.point.y.toFloat()
            sections[index + 2] = section.normal.x.toFloat()
            sections[index + 3] = section.normal.y.toFloat()
            sections[index + 4] = section.radius.toFloat()
        }
    }

    fun ribbon(low: Float, high: Float, path: Path) {
        path.rewind()
        if (count == 0) return
        fun point(i: Int, side: Float, first: Boolean = false) {
            val index = i * 5
            val x = sections[index] + sections[index + 2] * sections[index + 4] * side
            val y = sections[index + 1] + sections[index + 3] * sections[index + 4] * side
            if (first) path.moveTo(x, y) else path.lineTo(x, y)
        }
        for (i in 0 until count) point(i, low, i == 0)
        for (i in count - 1 downTo 0) point(i, high)
        path.close()
    }
}

internal class SnakeSpot {
    private var x = 0f
    private var y = 0f
    private var angle = 0f
    private var radiusX = 0f
    private var radiusY = 0f
    private var color = 0

    /** A circle of the major radius encloses the ellipse at every rotation. */
    fun bounds(out: RectF) {
        val extent = maxOf(radiusX, radiusY)
        out.set(x - extent, y - extent, x + extent, y + extent)
    }

    fun prepare(geometry: SnakeGeometry, distance: Double, index: Int) {
        val p = sampleRoute(geometry, distance)
        val lane = (if (index % 2 == 0) -.24 else .23) * Tokens.BODY_WIDTH
        val radius = Tokens.BODY_WIDTH * (.18 + .025 * sin(index * 2.1))
        x = (p.point.x - sin(p.tangentRadians) * lane).toFloat()
        y = (p.point.y + cos(p.tangentRadians) * lane).toFloat()
        angle = Math.toDegrees(p.tangentRadians + .22 * sin(index * 1.7)).toFloat()
        radiusX = (radius * 1.24).toFloat()
        radiusY = (radius * .85).toFloat()
        color = if (index % 3 == 0) Tokens.DARK_SPOT else Tokens.SPOT
    }

    fun draw(canvas: Canvas, paint: Paint) {
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(angle)
        paint.color = color
        canvas.drawOval(-radiusX, -radiusY, radiusX, radiusY, paint)
        canvas.restore()
    }
}

internal class SnakeHead(private val bitmap: Bitmap) {
    private val height = (Tokens.BODY_WIDTH * Tokens.HEAD_HEIGHT).toFloat()
    private val width = height * bitmap.width / bitmap.height
    private val rect = RectF((-width * Tokens.HEAD_ANCHOR).toFloat(), -height / 2,
        (width * (1 - Tokens.HEAD_ANCHOR)).toFloat(), height / 2)
    private var x = 0f
    private var y = 0f
    private var angle = 0f
    /** Off while the mouth is open: the picture then ends at the snout. */
    var tongue = true
    private val snoutSource = Rect(0, 0, (bitmap.width * SNOUT_SHARE).toInt(), bitmap.height)
    private val snoutRect = RectF(rect.left, rect.top, rect.left + width * snoutSource.width() / bitmap.width,
        rect.bottom)
    val artExtent = maxOf(Tokens.BODY_WIDTH,
        Tokens.BODY_WIDTH * Tokens.HEAD_HEIGHT * maxOf(1.0, bitmap.width.toDouble() / bitmap.height)) + .5

    /** Enclose the entire anchored atlas, including the tongue, even mid-turn. */
    fun bounds(out: RectF) {
        val extent = hypot(maxOf(-rect.left, rect.right), maxOf(-rect.top, rect.bottom))
        out.set(x - extent, y - extent, x + extent, y + extent)
    }

    fun prepare(geometry: SnakeGeometry) {
        val point = sampleRoute(geometry, geometry.headDistance).point
        x = point.x.toFloat()
        y = point.y.toFloat()
        angle = Math.toDegrees(geometry.headAngleRadians).toFloat()
    }

    fun draw(canvas: Canvas, paint: Paint) {
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(angle)
        paint.color = Color.WHITE
        if (tongue) canvas.drawBitmap(bitmap, null, rect, paint)
        else canvas.drawBitmap(bitmap, snoutSource, snoutRect, paint)
        canvas.restore()
    }
}
