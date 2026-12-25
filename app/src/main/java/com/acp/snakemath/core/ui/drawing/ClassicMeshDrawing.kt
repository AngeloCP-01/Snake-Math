package com.acp.snakemath.core.ui.drawing

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.SnakeSkin
import com.acp.snakemath.core.ui.theme.GameDrawingTokens as Tokens

/**
 * Whole copies are drawn as outline paths with the shading clipped to them. Culled copies, which ordinary
 * play uses, draw only triangles with a soft edge and ovals, on one layer for the shadows and one for the
 * bodies, because Android makes a new mask for every changed path (DD-054).
 */
internal class ClassicMeshDrawing(
    private val pose: SnakeRenderPose,
    private val bitmap: Bitmap,
    private val mode: String,
    /** Bounded copies then draw only the parts that can reach the board. */
    private val cullCopies: Boolean = false,
    skin: SnakeSkin = SnakeSkin.LEAFY,
) : ClassicMeshLayer {
    private val look = SkinLook.of(skin)
    /** A patterned skin's marks, instead of LEAFY's spots. */
    private val marks = if (look.sprites.isEmpty()) null else SkinMeshMarks(look)
    private var marksStale = true
    private var marksCellPx = 0.0
    /** Where the body is drawn in parts, so that the part nearer the head hides the marks below it. */
    private val cuts by lazy(LazyThreadSafetyMode.NONE) {
        if (marks == null) FloatArray(0) else crossingCuts(pose.history, pose.plannedMove, route.at(0f))
    }
    override var boundedCopies = false
    private val culling get() = boundedCopies && cullCopies
    private val outlineBounds = RectF()
    private val headBounds = RectF()
    private val spotBounds = mutableListOf<RectF>()
    private val route by lazy(LazyThreadSafetyMode.NONE) { ClassicMeshRoute(pose) }
    private val sections by lazy(LazyThreadSafetyMode.NONE) { SnakeBodySections(route::at) }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val texturePaint by lazy(LazyThreadSafetyMode.NONE) { Paint().apply { shader = ribbonTexture(look) } }
    private val softBodyPaint by lazy(LazyThreadSafetyMode.NONE) { Paint().apply { shader = softBodyTexture(look) } }
    private val softShadowPaint by lazy(LazyThreadSafetyMode.NONE) { Paint().apply { shader = softShadowTexture } }
    private val shadowLayer = Paint().apply { alpha = Tokens.SNAKE_SHADOW ushr 24 }
    /** Spots only show where there is body. */
    private val spotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
    }
    private val headArt = SnakeHead(bitmap)
    override var tongue
        get() = headArt.tongue
        set(value) { headArt.tongue = value }
    override var bump: SnakeBump? = null
    private val spots = mutableListOf<SnakeSpot>()
    private var spotCount = 0
    private val outline = Path()
    private var outlineStale = false
    private val pathBuilder = SnakeRibbonPath()
    private val tailOutline = Path()
    private val headOutline = Path()
    private val middle = ClassicMeshBuffer()
    private val tail = ClassicMeshBuffer()
    private val head = ClassicMeshBuffer()
    private val softMiddle = ClassicMeshBuffer(soft = true)
    private val softTail = ClassicMeshBuffer(soft = true)
    private val softHead = ClassicMeshBuffer(soft = true)
    private val shapes = ArrayList<BodySection>()
    /** Copies repeat from frame to frame, so a warm frame makes no new clip. */
    private val clips = HashMap<RoutePoint, BoardRect>()
    private var softBoard: BoardSize? = null
    private var softCellPx = 0.0
    private var softStale = true
    private var wholeStale = true
    private lateinit var frame: BodySectionsFrame
    private val fixedOutline by lazy {
        middle.prepare(sections.middle)
        Path().also { addOutline(sections.middle, it) }
    }
    private lateinit var geometry: SnakeGeometry
    private var preparedHead = Double.NaN
    private var preparedTail = Double.NaN
    private var work: ClassicMeshWork? = null

    override fun supports(canvas: Canvas) =
        useClassicMesh(mode, true, Build.VERSION.SDK_INT, canvas.isHardwareAccelerated)

    override fun prepare(fraction: Float, work: ClassicMeshWork?): SnakeGeometry {
        this.work = work
        geometry = route.at(fraction)
        val start = geometry.tailDistance - Tokens.BODY_WIDTH * .5
        val end = geometry.headDistance - Tokens.BODY_WIDTH * .2
        if (preparedHead != geometry.headDistance || preparedTail != geometry.tailDistance) {
            frame = sections.at(geometry)
            wholeStale = true
            softStale = true
            preparedHead = geometry.headDistance
            preparedTail = geometry.tailDistance
        }
        if (!culling) prepareWhole()
        spotCount = 0
        marksStale = true
        var distance = end - Tokens.BODY_WIDTH * .75
        while (marks == null && distance > start + Tokens.BODY_WIDTH * .85) {
            if (spotCount == spots.size) spots.add(SnakeSpot())
            spots[spotCount].prepare(geometry, distance, spotCount)
            // Also while culling is still off, so that it can be turned on after this frame is prepared.
            if (boundedCopies || cullCopies) {
                if (spotCount == spotBounds.size) spotBounds.add(RectF())
                spots[spotCount].bounds(spotBounds[spotCount])
            }
            work?.spotPrepared()
            spotCount++
            distance -= Tokens.BODY_WIDTH * .9
        }
        headArt.prepare(geometry)
        if (boundedCopies) headArt.bounds(headBounds)
        work?.headPrepared()
        return geometry
    }

    override fun artBounds() = route.bounds(geometry).expanded(headArt.artExtent)

    override fun shadows(canvas: Canvas, copies: List<RoutePoint>, board: BoardSize, cellPx: Double) {
        if (!culling) return super.shadows(canvas, copies, board, cellPx)
        prepareSoft(board, cellPx)
        canvas.saveLayer(0f, 0f, board.columns.toFloat(), board.rows.toFloat(), shadowLayer)
        canvas.translate(0f, Tokens.SHADOW_OFFSET.toFloat())
        for (index in copies.indices) {
            val copy = copies[index]
            canvas.at(copy) {
                if (softParts(canvas, copy, board, cellPx, softShadowPaint, body = false)) {
                    work?.shadowDrawn()
                    work?.culledDrawn()
                }
                bump?.shadow(canvas)
            }
        }
        canvas.restore()
    }

    override fun bodies(canvas: Canvas, copies: List<RoutePoint>, board: BoardSize, cellPx: Double) {
        if (!culling) return super.bodies(canvas, copies, board, cellPx)
        prepareSoft(board, cellPx)
        prepareMarks(cellPx)
        canvas.saveLayer(0f, 0f, board.columns.toFloat(), board.rows.toFloat(), null)
        for (index in copies.indices) {
            val copy = copies[index]
            canvas.at(copy) {
                val clip = clips.getOrPut(copy) { outlineClip(copy, board, cellPx) }
                var shown = false
                inParts { from, until, bodyFrom, bodyUntil ->
                    if (softParts(canvas, copy, board, cellPx, softBodyPaint, body = true, bodyFrom, bodyUntil)) {
                        shown = true
                    }
                    // Before the spots and marks, so that they lie on the swelling too.
                    bump?.draw(canvas, from, until)
                    marks?.draw(canvas, clip, atop = true, from, until)
                }
                if (shown) {
                    work?.baseDrawn()
                    work?.culledDrawn()
                }
                for (spot in 0 until spotCount) {
                    if (spotBounds[spot].outside(copy, board, cellPx)) continue
                    spots[spot].draw(canvas, spotPaint)
                    work?.spotDrawn()
                }
            }
        }
        canvas.restore()
    }

    /**
     * Calls [part] for each part of the body between the cuts, tail first: the marks and the bump centred in
     * `from until until`, and the body from [part]'s third to its fourth distance. One part without cuts.
     */
    private inline fun inParts(part: (from: Float, until: Float, bodyFrom: Float, bodyUntil: Float) -> Unit) {
        var from = Float.NEGATIVE_INFINITY
        var bodyFrom = Float.NEGATIVE_INFINITY
        for (index in 0..cuts.size) {
            val until = if (index < cuts.size) cuts[index] else Float.POSITIVE_INFINITY
            // Past the cut far enough that the marks just below it have body under all of them.
            val bodyUntil = until + .35f
            part(from, until, bodyFrom, bodyUntil)
            from = until
            bodyFrom = bodyUntil
        }
    }

    /** Only the draw calls know a pixel's size, which the marks' pictures need. */
    private fun prepareMarks(cellPx: Double) {
        if (marks == null || !marksStale && cellPx == marksCellPx) return
        marks.prepare(geometry, cellPx, bump)
        marksStale = false
        marksCellPx = cellPx
    }

    /** One whole copy's shadow. Culled copies are drawn by [shadows] instead. */
    override fun shadow(canvas: Canvas, translation: RoutePoint, board: BoardSize, cellPx: Double) {
        val path = outlineFor(translation, board, cellPx, Tokens.SHADOW_OFFSET) ?: return
        canvas.save()
        canvas.translate(0f, Tokens.SHADOW_OFFSET.toFloat())
        paint.color = Tokens.SNAKE_SHADOW
        canvas.drawPath(path, paint)
        work?.shadowDrawn()
        canvas.restore()
    }

    /** One whole copy's body. Culled copies are drawn by [bodies] instead. */
    override fun body(canvas: Canvas, translation: RoutePoint, board: BoardSize, cellPx: Double) {
        val path = outlineFor(translation, board, cellPx) ?: return
        paint.color = look.base
        canvas.drawPath(path, paint)
        work?.baseDrawn()
        prepareMarks(cellPx)
        bump?.draw(canvas)
        canvas.save()
        canvas.clipPath(path)
        val clip = BoardRect(-translation.x, -translation.y,
            board.columns - translation.x, board.rows - translation.y).expanded(1 / cellPx)
        // Tail first: where the body crosses itself, the part nearer the head stays on top as the tail passes.
        inParts { from, until, bodyFrom, bodyUntil ->
            drawBuffer(canvas, tail, clip, bodyFrom, bodyUntil)
            drawBuffer(canvas, middle, clip, bodyFrom, bodyUntil)
            drawBuffer(canvas, head, clip, bodyFrom, bodyUntil)
            marks?.draw(canvas, clip, atop = false, from, until)
        }
        for (index in 0 until spotCount) {
            if (boundedCopies && spotBounds[index].outside(translation, board, cellPx)) continue
            spots[index].draw(canvas, paint)
            work?.spotDrawn()
        }
        canvas.restore()
    }

    override fun head(canvas: Canvas, translation: RoutePoint, board: BoardSize, cellPx: Double) {
        if (boundedCopies && headBounds.outside(translation, board, cellPx)) return
        headArt.draw(canvas, paint)
        work?.headDrawn()
    }

    /** Strict separation only. Reserve two device pixels for AA, filtering and clip rounding. */
    private fun RectF.outside(translation: RoutePoint, board: BoardSize, cellPx: Double,
        offsetY: Double = 0.0): Boolean {
        if (isEmpty || !left.isFinite() || !top.isFinite() || !right.isFinite() || !bottom.isFinite() ||
            !cellPx.isFinite() || cellPx <= 0 || !translation.x.isFinite() || !translation.y.isFinite()) return false
        val margin = 2.0 / cellPx
        val dy = translation.y + offsetY
        return right + translation.x < -margin || left + translation.x > board.columns + margin ||
            bottom + dy < -margin || top + dy > board.rows + margin
    }

    /** Whole copies' paths, their bounds and their mesh. Culled copies need none of these. */
    private fun prepareWhole() {
        if (!wholeStale) return
        // Use the exact Float paths sent to Canvas, including the extrapolated tail.
        addOutline(frame.tail, tailOutline)
        addOutline(frame.head, headOutline)
        outlineStale = true
        tail.prepare(frame.tail)
        head.prepare(frame.head)
        if (boundedCopies) {
            @Suppress("DEPRECATION") // Single-argument overload needs API 36.
            wholeOutline().computeBounds(outlineBounds, true)
        }
        wholeStale = false
    }

    /** Brings the soft buffers up to date. Only the draw calls know a pixel's size, which the edge needs. */
    private fun prepareSoft(board: BoardSize, cellPx: Double) {
        val edge = (.5 / cellPx).toFloat()
        if (board != softBoard || cellPx != softCellPx) {
            softBoard = board
            softCellPx = cellPx
            fill(softMiddle, sections.middle, edge)
            softStale = true
            clips.clear()
        }
        if (softStale) {
            fill(softTail, frame.tail, edge)
            fill(softHead, frame.head, edge)
            softStale = false
        }
    }

    private fun fill(buffer: ClassicMeshBuffer, values: List<BodySection>, edge: Float) {
        values.withoutStraightRepeats(shapes)
        buffer.prepare(shapes, edge)
    }

    /** Tail first, as [body] does, each visible run once. True if any part of this copy can show. */
    private fun softParts(canvas: Canvas, copy: RoutePoint, board: BoardSize, cellPx: Double, paint: Paint,
        body: Boolean, from: Float = Float.NEGATIVE_INFINITY, until: Float = Float.POSITIVE_INFINITY): Boolean {
        val clip = clips.getOrPut(copy) { outlineClip(copy, board, cellPx) }
        val tailDrawn = drawRuns(canvas, softTail, clip, paint, body, from, until)
        val middleDrawn = drawRuns(canvas, softMiddle, clip, paint, body, from, until)
        val headDrawn = drawRuns(canvas, softHead, clip, paint, body, from, until)
        return tailDrawn || middleDrawn || headDrawn
    }

    private fun drawRuns(canvas: Canvas, buffer: ClassicMeshBuffer, clip: BoardRect, paint: Paint,
        body: Boolean, from: Float, until: Float): Boolean {
        var drawn = false
        val low = buffer.intervalsBefore(from)
        val high = buffer.intervalsBefore(until)
        buffer.forEachVisibleRun(clip) { first, last ->
            buffer.forEachPart(maxOf(first, low), minOf(last, high)) { chunk, start, count ->
                val stride = chunk.verticesPerSection * 2
                val offset = start * stride
                canvas.drawVertices(
                    Canvas.VertexMode.TRIANGLES, (count + 1) * stride, chunk.vertices, offset,
                    chunk.texture, offset, null, 0, chunk.indices, 0, count * (chunk.verticesPerSection - 1) * 6,
                    paint,
                )
                // Counted once per frame, with the body.
                if (body) work?.meshDrawn(count)
                drawn = true
            }
        }
        return drawn
    }

    private fun wholeOutline(): Path {
        if (outlineStale) {
            outline.rewind()
            outline.addPath(fixedOutline)
            outline.addPath(tailOutline)
            outline.addPath(headOutline)
            outlineStale = false
        }
        return outline
    }

    /** The path a whole copy submits, or null when it has nothing to show. */
    private fun outlineFor(translation: RoutePoint, board: BoardSize, cellPx: Double,
        offsetY: Double = 0.0): Path? {
        prepareWhole()
        return wholeOutline().takeUnless {
            it.isEmpty || boundedCopies && outlineBounds.outside(translation, board, cellPx, offsetY)
        }
    }

    private fun addOutline(values: List<BodySection>, path: Path) {
        pathBuilder.setSections(values)
        pathBuilder.ribbon(-1f, 1f, path)
    }

    private fun drawBuffer(canvas: Canvas, buffer: ClassicMeshBuffer, clip: BoardRect, from: Float,
        until: Float) {
        val low = buffer.intervalsBefore(from)
        val high = buffer.intervalsBefore(until)
        var before = 0
        for (chunk in buffer.chunks) {
            val visible = chunk.visibleRanges(clip)
            val start = before
            before += chunk.intervalCount
            val first = maxOf(visible.first, low - start)
            val count = minOf(visible.last + 1, high - start) - first
            if (visible.isEmpty() || count <= 0) continue
            val offset = first * 4
            canvas.drawVertices(
                Canvas.VertexMode.TRIANGLES, (count + 1) * 4, chunk.vertices, offset,
                chunk.texture, offset, null, 0, chunk.indices, 0, count * 6, texturePaint,
            )
            work?.meshDrawn(count)
        }
    }

    private companion object {
        /** Each skin's rows of texture, made once. */
        private val ribbons = HashMap<SnakeSkin, BitmapShader>()
        private val softBodies = HashMap<SnakeSkin, BitmapShader>()
        fun ribbonTexture(look: SkinLook) = ribbons.getOrPut(look.skin) { row(look.ribbons) }
        fun softBodyTexture(look: SkinLook) =
            softBodies.getOrPut(look.skin) { row(softRibbonColors(look.ribbons, look.base)) }
        val softShadowTexture: BitmapShader by lazy(LazyThreadSafetyMode.NONE) { row(softShadowColors()) }

        fun row(colors: IntArray): BitmapShader {
            val bitmap = Bitmap.createBitmap(colors, colors.size, 1, Bitmap.Config.ARGB_8888)
            return BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
    }
}
