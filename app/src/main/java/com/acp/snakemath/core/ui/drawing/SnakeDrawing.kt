package com.acp.snakemath.core.ui.drawing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Region
import android.os.Build
import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.SnakeSkin
import com.acp.snakemath.core.ui.theme.GameDrawingTokens as Tokens

/** Keeps what follows off [path]. */
internal fun Canvas.clipOut(path: Path) {
    if (Build.VERSION.SDK_INT >= 26) clipOutPath(path)
    else @Suppress("DEPRECATION") clipPath(path, Region.Op.DIFFERENCE)
}

/** Reusable paths/paint, scoped to one board cache. Geometry is shared across every copy/layer. */
internal class SnakeDrawing(head: Bitmap, private val pose: SnakeRenderPose, options: ClassicRendererOptions,
    probe: BoardProbe? = null, skin: SnakeSkin = SnakeSkin.LEAFY) {
    private val look = SkinLook.of(skin)
    /** A patterned skin's marks, instead of LEAFY's spots. */
    private val marks = if (look.sprites.isEmpty()) null else SkinMarks(look)
    private var atlas: SkinAtlas? = null
    private var markPoints = FloatArray(MARK_POINTS * 2)
    private val markPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    /** Where the body crosses itself, the outline of what is nearer the head than each cut. */
    private val above = mutableListOf<Path>()
    private var cuts = FloatArray(0)
    private var frame: BodySectionsFrame? = null
    private var bump: SnakeBump? = null
    private var includeFoodWidth = true
    private val markSwell = Swell { bump?.widthAt(it, includeFoodWidth) ?: 1f }
    private val swollenOutline = Path()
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
    private var atlasCellPx = 0.0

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
        this.frame = frame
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

    fun prepareBump(bump: SnakeBump, includeFoodWidth: Boolean) {
        this.bump = bump
        this.includeFoodWidth = includeFoodWidth
        if (bump.hasCritters) {
            swollenOutline.set(silhouette)
            bump.appendCritterOutline(swollenOutline)
        }
    }

    fun body(canvas: Canvas, geometry: SnakeGeometry, options: ClassicRendererOptions,
        translation: RoutePoint, board: BoardSize, cellPx: Double, work: WrapDrawWork? = null,
        meshWork: ClassicMeshWork? = null): Int {
        if (end <= start) return 0
        val groups = if (options.shadeBody) shadingVisibility?.groups(translation, board, cellPx) ?: 3 else 0
        paint.color = look.base
        canvas.drawPath(silhouette, paint)
        work?.baseDrawn()
        if (options.clipBody) {
            canvas.save()
            canvas.clipPath(if (bump?.hasCritters == true) swollenOutline else silhouette)
        }
        if (options.shadeBody) {
            for (k in ribbons.indices) {
                paint.color = look.ribbons[k]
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
        if (bump?.hasCritters == true) bump?.drawCritters(canvas)
        if (marks != null) drawMarks(canvas, geometry, cellPx)
        var distance = end - width * .75
        var index = 0
        while (marks == null && distance > start + width * .85) {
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

    /** Tail first. A mark below a crossing is kept off the part of the body that lies over it. */
    private fun drawMarks(canvas: Canvas, geometry: SnakeGeometry, cellPx: Double) {
        val marks = marks ?: return
        val art = atlas?.takeIf { atlasCellPx == cellPx } ?: SkinAtlas.of(look, cellPx).also {
            atlas = it
            atlasCellPx = cellPx
        }
        marks.prepare(geometry, art.boxes, markSwell)
        prepareCuts(geometry)
        var next = 0
        for (part in 0..cuts.size) {
            val until = if (part < cuts.size) cuts[part] else Float.POSITIVE_INFINITY
            if (next < marks.count && marks.distances[next] < until) {
                canvas.save()
                for (higher in part until cuts.size) canvas.clipOut(above[higher])
                while (next < marks.count && marks.distances[next] < until) {
                    System.arraycopy(marks.points, next * MARK_POINTS * 2, markPoints, 0, MARK_POINTS * 2)
                    canvas.drawBitmapMesh(art.sprites[marks.sprites[next]], 1, 1, markPoints, 0, null, 0, markPaint)
                    next++
                }
                canvas.restore()
            }
        }
    }

    private fun prepareCuts(geometry: SnakeGeometry) {
        val frame = frame ?: return
        cuts = crossingCuts(pose.history, pose.plannedMove, geometry)
        while (above.size < cuts.size) above.add(Path())
        for (index in cuts.indices) {
            val from = cuts[index] + .35
            above[index].rewind()
            for (sections in listOf(frame.tail, sectionCache.middle, frame.head)) {
                pathBuilder.setSections(sections.filter { it.distance >= from })
                pathBuilder.ribbon(-1f, 1f, temporary)
                above[index].addPath(temporary)
            }
        }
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
