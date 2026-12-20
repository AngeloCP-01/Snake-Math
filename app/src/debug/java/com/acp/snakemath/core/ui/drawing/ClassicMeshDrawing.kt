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
) : ClassicMeshLayer {
    override var boundedCopies = false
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
    private val temporary = Path()
    private val pathBuilder = SnakeRibbonPath()
    private val middle = ClassicMeshBuffer()
    private val tail = ClassicMeshBuffer()
    private val head = ClassicMeshBuffer()
    private val fixedOutline by lazy(LazyThreadSafetyMode.NONE) {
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
            val frame = sections.at(geometry)
            outline.rewind()
            outline.addPath(fixedOutline)
            addOutline(frame.tail, temporary)
            outline.addPath(temporary)
            addOutline(frame.head, temporary)
            outline.addPath(temporary)
            tail.prepare(frame.tail)
            head.prepare(frame.head)
            if (boundedCopies) {
                // Use the exact Float path sent to Canvas, including the extrapolated tail.
                @Suppress("DEPRECATION") // Single-argument overload needs API 36.
                outline.computeBounds(outlineBounds, true)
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
        if (outline.isEmpty || boundedCopies &&
            outlineBounds.outside(translation, board, cellPx, Tokens.SHADOW_OFFSET)) return
        canvas.save()
        canvas.translate(0f, Tokens.SHADOW_OFFSET.toFloat())
        paint.color = Tokens.SNAKE_SHADOW
        canvas.drawPath(outline, paint)
        work?.shadowDrawn()
        canvas.restore()
    }

    override fun body(canvas: Canvas, translation: RoutePoint, board: BoardSize, cellPx: Double) {
        if (outline.isEmpty || boundedCopies && outlineBounds.outside(translation, board, cellPx)) return
        paint.color = Tokens.SNAKE_BASE
        canvas.drawPath(outline, paint)
        work?.baseDrawn()
        canvas.save()
        canvas.clipPath(outline)
        val clip = BoardRect(-translation.x, -translation.y,
            board.columns - translation.x, board.rows - translation.y).expanded(1 / cellPx)
        drawBuffer(canvas, middle, clip)
        drawBuffer(canvas, tail, clip)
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

    private companion object {
        val ribbonTexture: BitmapShader by lazy(LazyThreadSafetyMode.NONE) {
            val bitmap = Bitmap.createBitmap(Tokens.ribbonColors, Tokens.RIBBONS, 1, Bitmap.Config.ARGB_8888)
            BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
    }
}
