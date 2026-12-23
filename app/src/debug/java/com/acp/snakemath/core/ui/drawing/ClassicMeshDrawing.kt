package com.acp.snakemath.core.ui.drawing

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.ui.theme.GameDrawingTokens as Tokens

internal class ClassicMeshDrawing(
    private val pose: SnakeRenderPose,
    private val bitmap: Bitmap,
    private val mode: String,
    /** Bounded copies then submit only the parts of the outline that can reach the board. */
    private val cullCopies: Boolean = false,
) : ClassicMeshLayer {
    override var boundedCopies = false
    private val culling get() = boundedCopies && cullCopies
    private val outlineBounds = RectF()
    private val headBounds = RectF()
    private val spotBounds = mutableListOf<RectF>()
    private val route by lazy(LazyThreadSafetyMode.NONE) { ClassicMeshRoute(pose) }
    private val sections by lazy(LazyThreadSafetyMode.NONE) { SnakeBodySections(route::at) }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val texturePaint by lazy(LazyThreadSafetyMode.NONE) { Paint().apply { shader = ribbonTexture } }
    private val headArt = SnakeHead(bitmap)
    private val spots = mutableListOf<SnakeSpot>()
    private var spotCount = 0
    private val outline = Path()
    private var outlineStale = false
    private val temporary = Path()
    private val pathBuilder = SnakeRibbonPath()
    private val tailOutline = Path()
    private val headOutline = Path()
    private val tailBounds = RectF()
    private val neckBounds = RectF()
    private val copyBounds = RectF()
    private val copyOutlines = mutableListOf<CopyOutline>()
    private var copyBoard: BoardSize? = null
    private var copyCellPx = 0.0
    private var outlineVersion = 0
    private val middle = ClassicMeshBuffer()
    private val tail = ClassicMeshBuffer()
    private val head = ClassicMeshBuffer()
    private val fixedOutline by lazy(LazyThreadSafetyMode.NONE) {
        middle.prepare(sections.middle)
        Path().also { addOutline(sections.middle, it) }
    }
    private val middleBounds by lazy(LazyThreadSafetyMode.NONE) {
        @Suppress("DEPRECATION") // Single-argument overload needs API 36.
        RectF().also { fixedOutline.computeBounds(it, true) }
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
            val frame = sections.at(geometry)
            addOutline(frame.tail, tailOutline)
            addOutline(frame.head, headOutline)
            outlineStale = true
            tail.prepare(frame.tail)
            head.prepare(frame.head)
            // Use the exact Float paths sent to Canvas, including the extrapolated tail.
            if (cullCopies) {
                @Suppress("DEPRECATION")
                tailOutline.computeBounds(tailBounds, true)
                @Suppress("DEPRECATION")
                headOutline.computeBounds(neckBounds, true)
                // The whole outline's bounds, without building it: culled copies never draw it.
                outlineBounds.set(middleBounds)
                outlineBounds.union(tailBounds)
                outlineBounds.union(neckBounds)
                outlineVersion++
            } else if (boundedCopies) {
                @Suppress("DEPRECATION")
                wholeOutline().computeBounds(outlineBounds, true)
            }
            preparedHead = geometry.headDistance
            preparedTail = geometry.tailDistance
        }
        spotCount = 0
        var distance = end - Tokens.BODY_WIDTH * .75
        while (distance > start + Tokens.BODY_WIDTH * .85) {
            if (spotCount == spots.size) spots.add(SnakeSpot())
            spots[spotCount].prepare(geometry, distance, spotCount)
            if (boundedCopies) {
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

    override fun shadow(canvas: Canvas, translation: RoutePoint, board: BoardSize, cellPx: Double) {
        val path = outlineFor(translation, board, cellPx, Tokens.SHADOW_OFFSET) ?: return
        canvas.save()
        canvas.translate(0f, Tokens.SHADOW_OFFSET.toFloat())
        paint.color = Tokens.SNAKE_SHADOW
        canvas.drawPath(path, paint)
        work?.shadowDrawn()
        if (culling) work?.culledDrawn()
        canvas.restore()
    }

    override fun body(canvas: Canvas, translation: RoutePoint, board: BoardSize, cellPx: Double) {
        val path = outlineFor(translation, board, cellPx) ?: return
        paint.color = Tokens.SNAKE_BASE
        canvas.drawPath(path, paint)
        work?.baseDrawn()
        if (culling) work?.culledDrawn()
        canvas.save()
        canvas.clipPath(path)
        val clip = BoardRect(-translation.x, -translation.y,
            board.columns - translation.x, board.rows - translation.y).expanded(1 / cellPx)
        // Tail first: where the body crosses itself, the part nearer the head stays on top as the tail passes.
        drawBuffer(canvas, tail, clip)
        drawBuffer(canvas, middle, clip)
        drawBuffer(canvas, head, clip)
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

    /** The path this copy submits, or null when it has nothing to show. */
    private fun outlineFor(translation: RoutePoint, board: BoardSize, cellPx: Double,
        offsetY: Double = 0.0): Path? {
        if (culling) return copyOutline(translation, board, cellPx).takeUnless { it.isEmpty }
        val whole = wholeOutline()
        return whole.takeUnless {
            it.isEmpty || boundedCopies && outlineBounds.outside(translation, board, cellPx, offsetY)
        }
    }

    /** Only what can reach the board from this copy. The middle's part is built once per pose. */
    private fun copyOutline(translation: RoutePoint, board: BoardSize, cellPx: Double): Path {
        if (board != copyBoard || cellPx != copyCellPx) {
            copyOutlines.clear()
            copyBoard = board
            copyCellPx = cellPx
        }
        val copy = copyOutlines.firstOrNull { it.translation == translation }
            ?: CopyOutline(translation).also { created ->
                middle.forEachVisibleRun(outlineClip(translation, board, cellPx)) { first, last ->
                    addOutline(sections.middle.subList(first, last + 1), temporary)
                    created.middle.addPath(temporary)
                }
                copyOutlines.add(created)
            }
        if (copy.version != outlineVersion) {
            copy.path.rewind()
            copy.path.addPath(copy.middle)
            if (tailBounds.reaches(translation, board, cellPx)) copy.path.addPath(tailOutline)
            if (neckBounds.reaches(translation, board, cellPx)) copy.path.addPath(headOutline)
            // Android picks its anti-aliasing method partly from the longer side of a path's bounds, and
            // the edges of a long body move by up to a pixel between methods. A culled copy keeps the whole
            // outline's longer side. It keeps its own shorter side, because the area of the bounds is what
            // costs time to draw.
            @Suppress("DEPRECATION")
            copy.path.computeBounds(copyBounds, true)
            if (!copy.path.isEmpty && copyBounds != outlineBounds) {
                if (outlineBounds.width() >= outlineBounds.height()) {
                    copy.path.addPoint(outlineBounds.left, copyBounds.top)
                    copy.path.addPoint(outlineBounds.right, copyBounds.bottom)
                } else {
                    copy.path.addPoint(copyBounds.left, outlineBounds.top)
                    copy.path.addPoint(copyBounds.right, outlineBounds.bottom)
                }
            }
            copy.version = outlineVersion
        }
        return copy.path
    }

    /** A segment of no length: it widens the bounds and fills nothing. */
    private fun Path.addPoint(x: Float, y: Float) {
        moveTo(x, y)
        lineTo(x, y)
    }

    /** Whether the body or its shadow can show on the board. */
    private fun RectF.reaches(translation: RoutePoint, board: BoardSize, cellPx: Double) =
        !outside(translation, board, cellPx) || !outside(translation, board, cellPx, Tokens.SHADOW_OFFSET)

    private fun addOutline(values: List<BodySection>, path: Path) {
        pathBuilder.setSections(values)
        pathBuilder.ribbon(-1f, 1f, path)
    }

    private fun drawBuffer(canvas: Canvas, buffer: ClassicMeshBuffer, clip: BoardRect) {
        for (chunk in buffer.chunks) {
            val visible = chunk.visibleRanges(clip)
            if (visible.isEmpty()) continue
            val count = visible.last - visible.first + 1
            val offset = visible.first * 4
            canvas.drawVertices(
                Canvas.VertexMode.TRIANGLES, (count + 1) * 4, chunk.vertices, offset,
                chunk.texture, offset, null, 0, chunk.indices, 0, count * 6, texturePaint,
            )
            work?.meshDrawn(count)
        }
    }

    private class CopyOutline(val translation: RoutePoint) {
        val middle = Path()
        val path = Path()
        var version = -1 // No outline version, so a new copy is always built.
    }

    private companion object {
        val ribbonTexture: BitmapShader by lazy(LazyThreadSafetyMode.NONE) {
            val bitmap = Bitmap.createBitmap(Tokens.ribbonColors, Tokens.RIBBONS, 1, Bitmap.Config.ARGB_8888)
            BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
    }
}
