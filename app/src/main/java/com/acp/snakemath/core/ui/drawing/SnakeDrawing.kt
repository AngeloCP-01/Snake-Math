package com.acp.snakemath.core.ui.drawing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.ui.theme.GameDrawingTokens as Tokens
import kotlin.math.*

/** Reusable paths/paint, scoped to one board cache. Geometry is shared across every copy/layer. */
internal class SnakeDrawing(private val head: Bitmap, pose: SnakeRenderPose, options: ClassicRendererOptions,
    probe: BoardProbe? = null) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val silhouette = Path()
    private val ribbons = Array(Tokens.RIBBONS) { Path() }
    private val fixedSilhouette = Path()
    private val fixedRibbons = Array(Tokens.RIBBONS) { Path() }
    private val temporary = Path()
    private val sectionCache = SnakeBodySections(pose)
    private val shadingVisibility = createShadingVisibility(options, sectionCache.middle, probe)
    private val headRect = RectF()
    private var sections = FloatArray(0)
    private var count = 0
    private var start = 0.0
    private var end = 0.0
    private val width = Tokens.BODY_WIDTH
    private var preparedHeadDistance = Double.NaN
    private var preparedTailDistance = Double.NaN

    init {
        setSections(sectionCache.middle)
        ribbon(-1f, 1f, fixedSilhouette)
        for (k in fixedRibbons.indices) ribbon(-1f + k * 2f / Tokens.RIBBONS - .006f,
            -1f + (k + 1) * 2f / Tokens.RIBBONS + .006f, fixedRibbons[k])
    }

    fun prepare(geometry: SnakeGeometry) {
        if (geometry.headDistance == preparedHeadDistance && geometry.tailDistance == preparedTailDistance) return
        preparedHeadDistance = geometry.headDistance
        preparedTailDistance = geometry.tailDistance
        start = geometry.tailDistance - width * .5
        end = geometry.headDistance - width * .2
        val frame = sectionCache.at(geometry)
        shadingVisibility?.prepare(frame.head, frame.tail)
        silhouette.rewind()
        silhouette.addPath(fixedSilhouette)
        ribbons.forEach { it.rewind() }
        for (moving in listOf(frame.tail, frame.head)) {
            setSections(moving)
            ribbon(-1f, 1f, temporary)
            silhouette.addPath(temporary)
            for (k in ribbons.indices) {
                ribbon(-1f + k * 2f / Tokens.RIBBONS - .006f,
                    -1f + (k + 1) * 2f / Tokens.RIBBONS + .006f, temporary)
                ribbons[k].addPath(temporary)
            }
        }
    }

    private fun setSections(values: List<BodySection>) {
        count = values.size
        if (sections.size < count * 5) sections = FloatArray(count * 5)
        for ((i, section) in values.withIndex()) {
            val index = i * 5
            sections[index] = section.point.x.toFloat(); sections[index + 1] = section.point.y.toFloat()
            sections[index + 2] = section.normal.x.toFloat(); sections[index + 3] = section.normal.y.toFloat()
            sections[index + 4] = section.radius.toFloat()
        }
    }

    private fun ribbon(low: Float, high: Float, path: Path) {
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

    fun shadow(canvas: Canvas) {
        if (end <= start) return
        canvas.save()
        canvas.translate(0f, Tokens.SHADOW_OFFSET.toFloat())
        paint.color = Tokens.SNAKE_SHADOW
        canvas.drawPath(silhouette, paint)
        canvas.restore()
    }

    fun body(canvas: Canvas, geometry: SnakeGeometry, options: ClassicRendererOptions,
        translation: RoutePoint, board: BoardSize, cellPx: Double): Int {
        if (end <= start) return 0
        val groups = if (options.shadeBody) shadingVisibility?.groups(translation, board, cellPx) ?: 3 else 0
        paint.color = Tokens.SNAKE_BASE
        canvas.drawPath(silhouette, paint)
        if (options.clipBody) {
            canvas.save()
            canvas.clipPath(silhouette)
        }
        if (options.shadeBody) {
            for (k in ribbons.indices) {
                paint.color = Tokens.ribbonColors[k]
                if (groups and 1 != 0) canvas.drawPath(fixedRibbons[k], paint)
                if (groups and 2 != 0) canvas.drawPath(ribbons[k], paint)
            }
        }
        var distance = end - width * .75
        var index = 0
        while (distance > start + width * .85) {
            val p = sampleRoute(geometry, distance)
            val lane = (if (index % 2 == 0) -.24 else .23) * width
            val radius = width * (.18 + .025 * sin(index * 2.1))
            canvas.save()
            canvas.translate((p.point.x - sin(p.tangentRadians) * lane).toFloat(),
                (p.point.y + cos(p.tangentRadians) * lane).toFloat())
            canvas.rotate(Math.toDegrees(p.tangentRadians + .22 * sin(index * 1.7)).toFloat())
            paint.color = if (index % 3 == 0) Tokens.DARK_SPOT else Tokens.SPOT
            canvas.drawOval((-radius * 1.24).toFloat(), (-radius * .85).toFloat(),
                (radius * 1.24).toFloat(), (radius * .85).toFloat(), paint)
            canvas.restore()
            distance -= width * .9
            index++
        }
        if (options.clipBody) canvas.restore()
        return groups
    }

    fun head(canvas: Canvas, geometry: SnakeGeometry, options: ClassicRendererOptions) {
        val p = sampleRoute(geometry, geometry.headDistance).point
        val height = (width * Tokens.HEAD_HEIGHT).toFloat()
        val headWidth = height * head.width / head.height
        canvas.save()
        canvas.translate(p.x.toFloat(), p.y.toFloat())
        canvas.rotate(Math.toDegrees(geometry.headAngleRadians).toFloat())
        headRect.set((-headWidth * Tokens.HEAD_ANCHOR).toFloat(), -height / 2,
            (headWidth * (1 - Tokens.HEAD_ANCHOR)).toFloat(), height / 2)
        paint.color = android.graphics.Color.WHITE
        if (options.drawHead) canvas.drawBitmap(head, null, headRect, paint)
        canvas.restore()
    }

    fun artBounds(geometry: SnakeGeometry): BoardRect {
        // Conservative rotating-head/tongue extent, shadow and extrapolated tail tip.
        val extent = max(width, width * Tokens.HEAD_HEIGHT * max(1.0, head.width.toDouble() / head.height)) + .5
        return BoardRect(geometry.samples.minOf { it.point.x }, geometry.samples.minOf { it.point.y },
            geometry.samples.maxOf { it.point.x }, geometry.samples.maxOf { it.point.y }).expanded(extent)
    }
}
