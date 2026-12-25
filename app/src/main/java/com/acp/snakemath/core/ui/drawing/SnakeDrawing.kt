package com.acp.snakemath.core.ui.drawing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.ui.theme.GameDrawingTokens as Tokens

/** Reusable paths/paint, scoped to one board cache. Geometry is shared across every copy/layer. */
internal class SnakeDrawing(head: Bitmap, pose: SnakeRenderPose, options: ClassicRendererOptions,
    probe: BoardProbe? = null) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val silhouette = Path()
    private val ribbons = Array(Tokens.RIBBONS) { Path() }
    private val fixedSilhouette = Path()
    private val fixedRibbons = Array(Tokens.RIBBONS) { Path() }
    private val temporary = Path()
    private val sectionCache = SnakeBodySections(pose)
    private val shadingVisibility = createShadingVisibility(options, sectionCache.middle, probe)
    private val headArt = SnakeHead(head)
    /** Off while the mouth is open. */
    var tongue
        get() = headArt.tongue
        set(value) { headArt.tongue = value }
    private val spot = SnakeSpot()
    private val pathBuilder = SnakeRibbonPath()
    private var start = 0.0
    private var end = 0.0
    private val width = Tokens.BODY_WIDTH
    private var preparedHeadDistance = Double.NaN
    private var preparedTailDistance = Double.NaN

    init {
        pathBuilder.setSections(sectionCache.middle)
        pathBuilder.ribbon(-1f, 1f, fixedSilhouette)
        for (k in fixedRibbons.indices) pathBuilder.ribbon(-1f + k * 2f / Tokens.RIBBONS - .006f,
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
            pathBuilder.setSections(moving)
            pathBuilder.ribbon(-1f, 1f, temporary)
            silhouette.addPath(temporary)
            for (k in ribbons.indices) {
                pathBuilder.ribbon(-1f + k * 2f / Tokens.RIBBONS - .006f,
                    -1f + (k + 1) * 2f / Tokens.RIBBONS + .006f, temporary)
                ribbons[k].addPath(temporary)
            }
        }
    }

    fun shadow(canvas: Canvas, work: WrapDrawWork? = null) {
        if (end <= start) return
        canvas.save()
        canvas.translate(0f, Tokens.SHADOW_OFFSET.toFloat())
        paint.color = Tokens.SNAKE_SHADOW
        canvas.drawPath(silhouette, paint)
        work?.shadowDrawn()
        canvas.restore()
    }

    fun body(canvas: Canvas, geometry: SnakeGeometry, options: ClassicRendererOptions,
        translation: RoutePoint, board: BoardSize, cellPx: Double, work: WrapDrawWork? = null,
        meshWork: ClassicMeshWork? = null): Int {
        if (end <= start) return 0
        val groups = if (options.shadeBody) shadingVisibility?.groups(translation, board, cellPx) ?: 3 else 0
        paint.color = Tokens.SNAKE_BASE
        canvas.drawPath(silhouette, paint)
        work?.baseDrawn()
        if (options.clipBody) {
            canvas.save()
            canvas.clipPath(silhouette)
        }
        if (options.shadeBody) {
            for (k in ribbons.indices) {
                paint.color = Tokens.ribbonColors[k]
                if (groups and 1 != 0) {
                    canvas.drawPath(fixedRibbons[k], paint)
                    work?.ribbonDrawn()
                    meshWork?.pathDrawn()
                }
                if (groups and 2 != 0) {
                    canvas.drawPath(ribbons[k], paint)
                    work?.ribbonDrawn()
                    meshWork?.pathDrawn()
                }
            }
        }
        var distance = end - width * .75
        var index = 0
        while (distance > start + width * .85) {
            val prepareStart = if (work == null) 0L else System.nanoTime()
            spot.prepare(geometry, distance, index)
            work?.spotPrepared(prepareStart)
            meshWork?.spotPrepared()
            spot.draw(canvas, paint)
            work?.spotDrawn()
            distance -= width * .9
            index++
        }
        if (options.clipBody) canvas.restore()
        return groups
    }

    fun head(canvas: Canvas, geometry: SnakeGeometry, options: ClassicRendererOptions, work: WrapDrawWork? = null,
        meshWork: ClassicMeshWork? = null) {
        val prepareStart = if (work == null) 0L else System.nanoTime()
        headArt.prepare(geometry)
        work?.headPrepared(prepareStart)
        meshWork?.headPrepared()
        if (options.drawHead) {
            headArt.draw(canvas, paint)
            work?.headDrawn()
        }
    }

    fun artBounds(geometry: SnakeGeometry): BoardRect {
        // Conservative rotating-head/tongue extent, shadow and extrapolated tail tip.
        return BoardRect(geometry.samples.minOf { it.point.x }, geometry.samples.minOf { it.point.y },
            geometry.samples.maxOf { it.point.x }, geometry.samples.maxOf { it.point.y }).expanded(headArt.artExtent)
    }
}
