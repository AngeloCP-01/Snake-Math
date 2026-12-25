package com.acp.snakemath.core.ui.drawing

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.RenderNode
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.core.graphics.createBitmap
import com.acp.snakemath.core.ui.theme.GrassTokens as Tokens
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** One blade in every other cell sways all the time, so it is not part of the still picture. */
private const val SWAYING = 5
private const val VERTICES = 3
/** A blade drawn by itself is a triangle, a little wider than the curved one of the still picture. */
private const val HALF_SHARE = .6f
private const val TRAIL_VERTICES = RoutePiece.PIECE_POINTS * 2
private const val HOLLOW_POINTS = 12
private const val MAX_HOLLOWS = 8

/** A blade pressed less than this looks as if it stands. */
private const val BENT = .15f

/**
 * The living ground. The ground with its standing blades and flowers is drawn once into one picture, and
 * the bare ground into another. Where grass bends, the bare ground covers the standing blades and they
 * are drawn one by one, so a pressed blade is never seen standing as well. All that lies under the snake
 * goes in batches of triangles from arrays made here, textured from the bare ground and a few spots of
 * colour kept under it: separate draws cost far more than the triangles.
 *
 * On Android 10 and later the whole ground is one layer, drawn again only when the snake moves or the
 * fruits change. A frame then draws only what moves within a move: the grass the head is bending, the
 * ground under a landing fruit and the swaying blades. Where there is no layer, as on a software canvas,
 * the frame draws all that is bent. Android's hardware canvas draws triangles from Android 10 (API 29),
 * and before that the grass stays still.
 */
internal class GrassDrawing(private val field: GrassField,
    /** For a picture drawn without the graphics hardware. */
    private val raster: Boolean = false) {
    private val board = field.board
    private var layoutWidth = 0.0
    private var layoutHeight = 0.0
    private var cellPx = 0.0
    private val groundPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val batchPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    /** Where in the texture each colour is. */
    private var paletteRow = 0f
    private val groundRect = RectF()

    private val cells = board.columns * board.rows
    private val bent = BooleanArray(cells)
    private val pressed = FloatArray(field.size)
    private val awayX = FloatArray(field.size)
    private val awayY = FloatArray(field.size)

    /** Cells that may change before the next move, and those of them drawn in this frame. */
    private val live = BooleanArray(cells)
    private val drawn = BooleanArray(cells)
    private val landing = BooleanArray(MAX_HOLLOWS)
    private var recordedVersion = -1
    /** The time the layer shows: the trail and the rising grass step once a move. */
    private var recordedTime = 0f
    private var layer: GroundLayer? = null
    /** Told each time the layer is drawn again. */
    var onRecord: (() -> Unit)? = null
    /** Off only in a test that compares the layer with the whole ground drawn afresh. */
    var layerAllowed = true

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stem = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Tokens.STEM
        style = Paint.Style.STROKE
        strokeWidth = .04f
    }

    // Room for every cell covered and every blade, the longest trail and every hollow.
    private val batch = Batch(cells * 4 + MAX_TRAIL * TRAIL_VERTICES + MAX_HOLLOWS * HOLLOW_POINTS +
        field.size * VERTICES, cells * 6 + MAX_TRAIL * (RoutePiece.PIECE_POINTS - 1) * 6 +
        MAX_HOLLOWS * (HOLLOW_POINTS - 2) * 3 + field.size * VERTICES)
    private val front = Batch(field.size * VERTICES, field.size * VERTICES)

    private val points = FloatArray(RoutePiece.PIECE_POINTS * 2)
    private val hollowShape = FloatArray(HOLLOW_POINTS * 2) { i ->
        val angle = (i / 2) * 2 * PI / HOLLOW_POINTS
        (if (i % 2 == 0) cos(angle) * .52 else sin(angle) * .27).toFloat()
    }

    // A few flowers on every board, each wholly inside a cell that has no swaying blade.
    private val flowers = (board.columns * board.rows * 9 + 96) / 192
    private val flowerX = FloatArray(flowers)
    private val flowerY = FloatArray(flowers)
    private val flowerPhase = FloatArray(flowers)
    private val flowerCell = IntArray(flowers)
    private val flowerBlade = IntArray(flowers)

    init {
        val random = Random(FLOWER_SEED)
        for (i in 0 until flowers) {
            val row = random.nextInt(board.rows)
            val any = random.nextInt(board.columns)
            val column = if ((any + row) % 2 == 1) any else (any + 1) % board.columns
            flowerX[i] = column + .12f + random.nextFloat() * .74f
            flowerY[i] = row + .45f + random.nextFloat() * .53f
            flowerPhase[i] = random.nextFloat() * 6
            flowerCell[i] = row * board.columns + column
            val first = flowerCell[i] * BLADES_PER_CELL
            flowerBlade[i] = (first until first + BLADES_PER_CELL).minBy {
                hypot(field.x[it] - flowerX[i], field.y[it] - flowerY[i])
            }
        }
    }

    /** Bakes the two pictures for this size. Nothing happens while the size stays. */
    fun prepare(layout: BoardLayout, cornerRadius: Float, baked: (() -> Unit)?) {
        val ground = layout.field
        // A layer is placed where the ground is, so a board that moves needs it drawn again.
        if (groundRect.left != ground.left.toFloat() || groundRect.top != ground.top.toFloat() ||
            groundCorner != cornerRadius) recordedVersion = -1
        groundRect.set(ground.left.toFloat(), ground.top.toFloat(), ground.right.toFloat(), ground.bottom.toFloat())
        groundCorner = cornerRadius
        if (layout.cellPx != cellPx || ground.width != layoutWidth || ground.height != layoutHeight) {
            cellPx = layout.cellPx
            layoutWidth = ground.width
            layoutHeight = ground.height
            val bare = bakeGround(layout)
            batchPaint.shader = BitmapShader(bare, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            groundPaint.shader = BitmapShader(bakeStill(layout, bare), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            offsetLeft = (layout.playable.left - ground.left).toFloat()
            offsetTop = (layout.playable.top - ground.top).toFloat()
            recordedVersion = -1
            baked?.invoke()
        }
        val shader = groundPaint.shader ?: return
        shaderPlace.setTranslate(groundRect.left, groundRect.top)
        shader.setLocalMatrix(shaderPlace)
        groundPaint.shader = shader
    }

    private var offsetLeft = 0f
    private var offsetTop = 0f
    private var groundCorner = 0f
    private val shaderPlace = Matrix()

    /** The ground with its standing grass, over the whole field, in the canvas's own pixels. */
    fun drawGround(canvas: Canvas) {
        canvas.drawRoundRect(groundRect, groundCorner, groundCorner, groundPaint)
    }

    /** Whether this canvas can show the ground as a layer of its own. */
    fun layers(canvas: Canvas) = layerAllowed && Build.VERSION.SDK_INT >= 29 && canvas.isHardwareAccelerated

    /** The whole ground as it lies for this move, in the canvas's own pixels. */
    @RequiresApi(29)
    fun drawLayer(canvas: Canvas, motion: BoardMotion) {
        val ground = layer ?: GroundLayer().also { layer = it }
        // The system may throw a layer's drawing away while it is not shown.
        if (recordedVersion != motion.version || !ground.node.hasDisplayList()) record(ground.node, motion)
        canvas.drawRenderNode(ground.node)
    }

    /** What moves on the ground, in cells. [layered]: the rest is already in the layer. */
    fun draw(canvas: Canvas, motion: BoardMotion, layered: Boolean) {
        if (!supports(canvas)) return
        if (layered) drawMoving(canvas, motion) else drawAll(canvas, motion)
    }

    /** The blades just below the body, drawn over its edge after the snake. */
    fun drawFront(canvas: Canvas, motion: BoardMotion, layered: Boolean) {
        if (!supports(canvas)) return
        // With a layer they were worked out when it was drawn, for the body as it is held.
        if (!layered) buildFront(motion)
        front.draw(canvas, batchPaint)
    }

    private fun supports(canvas: Canvas) = !canvas.isHardwareAccelerated || Build.VERSION.SDK_INT >= 29

    /** Bent grass, the trail and the fruits' hollows, all of them as they are in this frame. */
    private fun drawAll(canvas: Canvas, motion: BoardMotion) {
        val at = motion.time
        val sway = if (motion.animate) 1f else 0f
        val seconds = at * MOVE_SECONDS
        findBent(at)
        batch.clear()
        for (cell in 0 until cells) if (bent[cell]) addCover(cell)
        addTrails(motion, at, null)
        for (i in 0 until min(motion.fruitCount, MAX_HOLLOWS)) {
            if (motion.fruitWeightAt(i) > .5f) addHollow(motion, i)
        }
        for (cell in 0 until cells) {
            val first = cell * BLADES_PER_CELL
            if (bent[cell]) {
                addCell(cell, seconds, sway)
                continue
            }
            // The tips that reach into a covered cell above are drawn again.
            if (cell >= board.columns && bent[cell - board.columns]) addTips(cell, seconds, sway)
            if (sways(first + SWAYING)) add(batch, first + SWAYING, 0f, seconds, sway, false)
        }
        batch.draw(canvas, batchPaint)
        for (i in 0 until flowers) {
            val cell = flowerCell[i]
            if (bent[cell]) drawBentFlower(canvas, i, pressed[flowerBlade[i]])
            else if (cell >= board.columns && bent[cell - board.columns]) drawBentFlower(canvas, i, 0f)
        }
    }

    /**
     * Draws the layer again: everything that stays as it is until the next move. A cell that may change
     * before then is left for [drawMoving]: untouched if its grass still stands, covered if it is bent.
     */
    @RequiresApi(29)
    private fun record(node: RenderNode, motion: BoardMotion) {
        val at = motion.time
        recordedTime = at
        // The fruits still landing move within the move. The settled ones lie in the layer.
        for (i in 0 until min(motion.fruitCount, MAX_HOLLOWS)) {
            landing[i] = motion.fruitWeight && motion.fruitWeightAt(i) < 1f
        }
        motion.pressGround(ahead = 0f, landing = 0f)
        pressed.fill(0f)
        findBent(at)
        // Then as far as anything can press before the next move, to see which cells that reaches.
        motion.pressGround(ahead = 1f, landing = 1f)
        findLive(motion, at)
        buildFront(motion)

        batch.clear()
        for (cell in 0 until cells) if (bent[cell]) addCover(cell)
        addTrails(motion, at, null)
        for (i in 0 until min(motion.fruitCount, MAX_HOLLOWS)) {
            if (!landing[i] && motion.fruitWeightAt(i) > .5f) addHollow(motion, i)
        }
        val seconds = at * MOVE_SECONDS
        val sway = if (motion.animate) 1f else 0f
        for (cell in 0 until cells) {
            if (bent[cell]) {
                if (!live[cell]) addCell(cell, seconds, sway)
            } else if (cell >= board.columns && bent[cell - board.columns]) {
                addTips(cell, seconds, sway)
            }
        }

        val left = floor(groundRect.left).toInt()
        val top = floor(groundRect.top).toInt()
        node.setPosition(left, top, ceil(groundRect.right).toInt(), ceil(groundRect.bottom).toInt())
        val canvas = node.beginRecording()
        try {
            canvas.translate(-left.toFloat(), -top.toFloat())
            drawGround(canvas)
            val gridLeft = groundRect.left + offsetLeft
            val gridTop = groundRect.top + offsetTop
            val size = cellPx.toFloat()
            canvas.clipRect(gridLeft, gridTop, gridLeft + board.columns * size, gridTop + board.rows * size)
            canvas.translate(gridLeft, gridTop)
            canvas.scale(size, size)
            batch.draw(canvas, batchPaint)
            for (i in 0 until flowers) {
                val cell = flowerCell[i]
                if (bent[cell]) {
                    if (!live[cell]) drawBentFlower(canvas, i, pressed[flowerBlade[i]])
                } else if (cell >= board.columns && bent[cell - board.columns]) {
                    drawBentFlower(canvas, i, 0f)
                }
            }
        } finally {
            node.endRecording()
        }
        recordedVersion = motion.version
        onRecord?.invoke()
    }

    /** Marks the cells where the grass, pressed as far as it can be before the next move, would change. */
    private fun findLive(motion: BoardMotion, at: Float) {
        for (cell in 0 until cells) {
            var changes = false
            // Only what was pressed for this frame can lie lower than [findBent] just found it.
            if (field.pressedForFrame(cell)) {
                for (i in cell * BLADES_PER_CELL until (cell + 1) * BLADES_PER_CELL) {
                    val p = field.pressure(i, at)
                    if (p > pressed[i] + .02f && (p > BENT || bent[cell])) changes = true
                }
            }
            live[cell] = changes
        }
        // A fruit's hollow reaches into the cell below, so the two are drawn together.
        for (i in 0 until min(motion.fruitCount, MAX_HOLLOWS)) {
            val cell = motion.fruitRow(i) * board.columns + motion.fruitColumn(i)
            val below = if (cell + board.columns < cells) cell + board.columns else cell
            if (landing[i] || live[cell] || live[below]) {
                live[cell] = true
                live[below] = true
            }
        }
    }

    /** What moves within a move, over the layer. */
    private fun drawMoving(canvas: Canvas, motion: BoardMotion) {
        val at = recordedTime
        val seconds = motion.time * MOVE_SECONDS
        val sway = if (motion.animate) 1f else 0f
        motion.pressGround(near = live)
        for (cell in 0 until cells) {
            var covered = false
            if (live[cell]) {
                covered = bent[cell]
                for (i in cell * BLADES_PER_CELL until (cell + 1) * BLADES_PER_CELL) {
                    // The blades drawn over the snake's edge stay as the body holds them.
                    if (!field.inFront(i)) press(i, at)
                    if (pressed[i] > BENT) covered = true
                }
            }
            drawn[cell] = covered
        }
        for (i in 0 until min(motion.fruitCount, MAX_HOLLOWS)) {
            val cell = motion.fruitRow(i) * board.columns + motion.fruitColumn(i)
            val below = if (cell + board.columns < cells) cell + board.columns else cell
            if (drawn[cell] || drawn[below]) {
                drawn[cell] = true
                drawn[below] = true
            }
        }

        batch.clear()
        for (cell in 0 until cells) if (drawn[cell]) addCover(cell)
        addTrails(motion, at, drawn)
        for (i in 0 until min(motion.fruitCount, MAX_HOLLOWS)) {
            val cell = motion.fruitRow(i) * board.columns + motion.fruitColumn(i)
            if ((landing[i] || drawn[cell]) && motion.fruitWeightAt(i) > .5f) addHollow(motion, i)
        }
        for (cell in 0 until cells) {
            if (drawn[cell]) {
                addCell(cell, seconds, sway)
                continue
            }
            if (cell >= board.columns && drawn[cell - board.columns]) {
                // What the cover above took from this cell: its bent blades from the layer, or its tips.
                if (bent[cell]) addReaching(cell, seconds, sway) else addTips(cell, seconds, sway)
            }
            val swaying = cell * BLADES_PER_CELL + SWAYING
            if (!bent[cell] && sways(swaying)) add(batch, swaying, 0f, seconds, sway, false)
        }
        batch.draw(canvas, batchPaint)
        for (i in 0 until flowers) {
            val cell = flowerCell[i]
            if (drawn[cell]) drawBentFlower(canvas, i, pressed[flowerBlade[i]])
            else if (cell >= board.columns && drawn[cell - board.columns]) {
                drawBentFlower(canvas, i, if (bent[cell]) pressed[flowerBlade[i]] else 0f)
            }
        }
    }

    private fun press(i: Int, at: Float) {
        val p = field.pressure(i, at)
        pressed[i] = p
        if (p > 0f) {
            awayX[i] = field.pushX
            awayY[i] = field.pushY
        }
    }

    private fun findBent(at: Float) {
        for (cell in 0 until cells) {
            var any = false
            if (field.live(cell, at)) {
                for (i in cell * BLADES_PER_CELL until (cell + 1) * BLADES_PER_CELL) {
                    press(i, at)
                    if (pressed[i] > BENT) any = true
                }
            }
            bent[cell] = any
        }
    }

    /** Whether the blade is one of those that sway: one in every other cell, in a chequered pattern. */
    private fun sways(i: Int): Boolean {
        val cell = i / BLADES_PER_CELL
        return i % BLADES_PER_CELL == SWAYING && (cell % board.columns + cell / board.columns) % 2 == 0
    }

    /** Every blade of a covered cell that shows beside the body. */
    private fun addCell(cell: Int, seconds: Float, sway: Float) {
        for (i in cell * BLADES_PER_CELL until (cell + 1) * BLADES_PER_CELL) {
            if (!field.hidden(i)) add(batch, i, pressed[i], seconds, sway, false)
        }
    }

    /** The standing blades of a cell that reach above it, but the swaying one. */
    private fun addTips(cell: Int, seconds: Float, sway: Float) {
        val top = (cell / board.columns).toFloat()
        for (i in cell * BLADES_PER_CELL until (cell + 1) * BLADES_PER_CELL) {
            if (!sways(i) && field.y[i] - field.height[i] < top) add(batch, i, 0f, seconds, sway, false)
        }
    }

    /** The blades of a bent cell that may reach above it. */
    private fun addReaching(cell: Int, seconds: Float, sway: Float) {
        val top = (cell / board.columns).toFloat()
        for (i in cell * BLADES_PER_CELL until (cell + 1) * BLADES_PER_CELL) {
            if (!field.hidden(i) && field.y[i] - field.height[i] < top) {
                add(batch, i, pressed[i], seconds, sway, false)
            }
        }
    }

    private fun buildFront(motion: BoardMotion) {
        val seconds = motion.time * MOVE_SECONDS
        val sway = if (motion.animate) 1f else 0f
        front.clear()
        for (cell in 0 until cells) {
            if (!bent[cell] || !field.held(cell)) continue
            for (i in cell * BLADES_PER_CELL until (cell + 1) * BLADES_PER_CELL) {
                if (field.inFront(i) && pressed[i] > .05f && !nearFruit(motion, i)) {
                    add(front, i, pressed[i], seconds, sway, true)
                }
            }
        }
    }

    /** The bare ground over the standing grass of one cell. */
    private fun addCover(cell: Int) {
        val column = cell % board.columns
        val row = cell / board.columns
        val size = cellPx.toFloat()
        val left = offsetLeft + column * size
        val top = offsetTop + row * size
        val first = batch.vertexCount
        batch.corner(column.toFloat(), row.toFloat(), left, top)
        batch.corner(column + 1f, row.toFloat(), left + size, top)
        batch.corner(column.toFloat(), row + 1f, left, top + size)
        batch.corner(column + 1f, row + 1f, left + size, top + size)
        batch.triangle(first, first + 1, first + 2)
        batch.triangle(first + 1, first + 3, first + 2)
    }

    private fun addHollow(motion: BoardMotion, fruit: Int) {
        val x = motion.fruitColumn(fruit) + .5f
        val y = motion.fruitRow(fruit) + .88f
        val first = batch.vertexCount
        for (i in 0 until HOLLOW_POINTS) {
            batch.swatch(x + hollowShape[i * 2], y + hollowShape[i * 2 + 1], HOLLOW + .5f)
        }
        for (i in 1 until HOLLOW_POINTS - 1) batch.triangle(first, first + i, first + i + 1)
    }

    /** A corner of a triangle of one colour, taken from below the ground. */
    private fun Batch.swatch(x: Float, y: Float, shade: Float) {
        if (!raster) {
            corner(x, y, shade, paletteRow)
            return
        }
        // Drawn without the hardware, a triangle whose texture places are all one is left out. These lie
        // on a small circle, so no three of them are in a line, and stay inside the colour.
        val turn = vertexCount * 2.4f
        corner(x, y, shade + .1f * cos(turn), paletteRow + .1f * sin(turn))
    }

    private fun nearFruit(motion: BoardMotion, i: Int): Boolean {
        for (fruit in 0 until motion.fruitCount) {
            val dx = field.x[i] - motion.fruitColumn(fruit) - .5f
            val dy = field.y[i] - motion.fruitRow(fruit) - .9f
            if (dx > -.6f && dx < .6f && dy > -.7f && dy < .7f) return true
        }
        return false
    }

    /** One blade, bent by how far it is pressed. */
    private fun add(into: Batch, i: Int, p: Float, seconds: Float, sway: Float, front: Boolean) {
        val e = p * p * (3 - 2 * p)
        // Standing grass is still, except the few that sway.
        val shift = if (sway == 0f || !sways(i)) 0f else
            .05f * (1 - e) * sin(seconds * 1.7f + field.phase[i] + field.x[i] * .6f)
        val pushX = if (p > 0f) awayX[i] * e else 0f
        val pushY = if (p > 0f) awayY[i] * e else 0f
        val x = field.x[i]
        val y = field.y[i]
        val half = field.width[i] * HALF_SHARE
        val high = field.height[i] * (1 - e * .72f)
        val tipX = x + field.lean[i] * (1 - e) + shift + pushX * .34f
        val tipY = y - high + pushY * .2f
        val shade = (if (e > .3f && !front) PRESSED else field.color[i]) + .5f
        val first = into.vertexCount
        into.swatch(x - half, y, shade)
        into.swatch(tipX, tipY, shade)
        into.swatch(x + half, y, shade)
        into.triangle(first, first + 1, first + 2)
    }

    private fun strength(age: Float): Float {
        val left = 1 - (age - 1).coerceAtLeast(0f) / GRASS_FADE_MOVES
        return left.coerceIn(0f, 1f)
    }

    /** The trail as it was at [at], in the cells marked in [only], or in all of them. */
    private fun addTrails(motion: BoardMotion, at: Float, only: BooleanArray?) {
        val since = motion.time - at
        for (i in 0 until motion.trailCount) {
            val piece = motion.trail(i)
            if (only != null && !only[piece.row * board.columns + piece.column]) continue
            val age = motion.trailAge(i) - since
            addTrail(piece, strength(age + 1), strength(age))
        }
        for (i in 0 until motion.tailCount) {
            val piece = motion.tail(i)
            if (only == null || only[piece.row * board.columns + piece.column]) addTrail(piece, 1f, 1f)
        }
    }

    /** A stretch of the darker ground behind the tail, fading as the grass stands up. */
    private fun addTrail(piece: RoutePiece, start: Float, end: Float) {
        if (start <= 0f && end <= 0f) return
        piece.points(points)
        val first = batch.vertexCount
        val last = RoutePiece.PIECE_POINTS - 1
        for (i in 0..last) {
            val before = maxOf(0, i - 1)
            val after = minOf(last, i + 1)
            val dx = points[after * 2] - points[before * 2]
            val dy = points[after * 2 + 1] - points[before * 2 + 1]
            val length = hypot(dx, dy)
            val nx = if (length == 0f) 0f else -dy / length * Tokens.TRAIL_HALF_WIDTH
            val ny = if (length == 0f) 0f else dx / length * Tokens.TRAIL_HALF_WIDTH
            val x = piece.column + .5f + points[i * 2]
            val y = piece.row + .5f + points[i * 2 + 1]
            val shade = SHADE + .5f + (start + (end - start) * i / last) * (SHADES - 1)
            batch.swatch(x + nx, y + ny, shade)
            batch.swatch(x - nx, y - ny, shade)
        }
        for (i in 0 until last) {
            val at = first + i * 2
            batch.triangle(at, at + 1, at + 2)
            batch.triangle(at + 1, at + 3, at + 2)
        }
    }

    private fun drawBentFlower(canvas: Canvas, i: Int, p: Float) {
        val e = p * p * (3 - 2 * p)
        drawFlower(canvas, i, e, if (p > 0f) awayX[flowerBlade[i]] * e * .34f else 0f)
    }

    private fun drawFlower(canvas: Canvas, i: Int, e: Float, shift: Float) {
        val x = flowerX[i] + shift
        val y = flowerY[i] - .32f * (1 - e * .72f)
        canvas.drawLine(flowerX[i], flowerY[i], x, y, stem)
        paint.color = Tokens.petals[i % Tokens.petals.size]
        canvas.drawCircle(x + .06f, y, .045f, paint)
        canvas.drawCircle(x + .019f, y + .048f, .045f, paint)
        canvas.drawCircle(x - .049f, y + .029f, .045f, paint)
        canvas.drawCircle(x - .049f, y - .029f, .045f, paint)
        canvas.drawCircle(x + .019f, y - .048f, .045f, paint)
        paint.color = Tokens.FLOWER_HEART
        canvas.drawCircle(x, y, .035f, paint)
    }

    /** Colour, patches of light and shade, and the blades in the ring between the cells and the frame. */
    private fun bakeGround(layout: BoardLayout): Bitmap {
        val area = layout.field
        val width = ceil(area.width).toInt().coerceAtLeast(PALETTE)
        val height = ceil(area.height).toInt().coerceAtLeast(1)
        // The colours of the blades, the trail and the hollows lie in a few rows below the ground.
        val bitmap = createBitmap(width, height + PALETTE_ROWS)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Tokens.GROUND)
        val swatch = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC) }
        for (i in 0 until PALETTE) {
            swatch.color = when {
                i < GRASS_COLORS -> Tokens.blades[i]
                i == PRESSED -> Tokens.PRESSED
                i == HOLLOW -> Tokens.HOLLOW
                else -> Tokens.trail(Tokens.TRAIL_ALPHA * (i - SHADE) / (SHADES - 1))
            }
            canvas.drawRect(i.toFloat(), height.toFloat(), i + 1f, height + PALETTE_ROWS.toFloat(), swatch)
        }
        paletteRow = height + PALETTE_ROWS / 2 + .5f
        canvas.clipRect(0, 0, width, height)
        canvas.translate((layout.playable.left - area.left).toFloat(), (layout.playable.top - area.top).toFloat())
        canvas.scale(layout.cellPx.toFloat(), layout.cellPx.toFloat())
        val random = Random(GROUND_SEED)
        val blot = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 30 * board.columns * board.rows / 192) {
            val x = random.nextFloat() * board.columns
            val y = random.nextFloat() * board.rows
            val radius = 1 + random.nextFloat() * 2
            val tone = Tokens.blots[i % Tokens.blots.size]
            blot.shader = RadialGradient(x, y, radius, tone, tone and 0x00FFFFFF, Shader.TileMode.CLAMP)
            canvas.drawCircle(x, y, radius, blot)
        }
        val blade = Paint(Paint.ANTI_ALIAS_FLAG)
        val path = Path()
        for (i in 0 until (board.columns + board.rows) * 2 * BLADES_PER_CELL) {
            val x = random.nextFloat() * (board.columns + 1) - .5f
            val y = random.nextFloat() * (board.rows + 1) - .2f
            if (x > .05f && x < board.columns - .05f && y > .1f && y < board.rows) continue
            blade.color = Tokens.blades[random.nextInt(GRASS_COLORS)]
            standing(path, x, y, .26f + random.nextFloat() * .16f, .1f, (random.nextFloat() - .5f) * .22f)
            canvas.drawPath(path, blade)
        }
        bitmap.prepareToDraw()
        return bitmap
    }

    /** The bare ground with every standing blade and flower on it. */
    private fun bakeStill(layout: BoardLayout, bare: Bitmap): Bitmap {
        val bitmap = createBitmap(bare.width, bare.height - PALETTE_ROWS)
        val canvas = Canvas(bitmap)
        canvas.drawBitmap(bare, 0f, 0f, null)
        canvas.translate((layout.playable.left - layout.field.left).toFloat(),
            (layout.playable.top - layout.field.top).toFloat())
        canvas.scale(layout.cellPx.toFloat(), layout.cellPx.toFloat())
        val blade = Paint(Paint.ANTI_ALIAS_FLAG)
        val path = Path()
        for (i in 0 until field.size) {
            if (sways(i)) continue
            blade.color = Tokens.blades[field.color[i]]
            standing(path, field.x[i], field.y[i], field.height[i], field.width[i], field.lean[i])
            canvas.drawPath(path, blade)
        }
        for (i in 0 until flowers) drawFlower(canvas, i, 0f, 0f)
        bitmap.prepareToDraw()
        return bitmap
    }

    private fun standing(path: Path, x: Float, y: Float, high: Float, wide: Float, lean: Float) {
        path.rewind()
        path.moveTo(x - wide / 2, y)
        path.quadTo(x - wide / 2, y - high * .6f, x + lean, y - high)
        path.quadTo(x + wide / 2, y - high * .6f, x + wide / 2, y)
        path.close()
    }

    /** Triangles for one draw, in arrays made once. */
    private class Batch(vertexRoom: Int, indexRoom: Int) {
        private val vertices = FloatArray(vertexRoom * 2)
        private val places = FloatArray(vertexRoom * 2)
        private val triangles = ShortArray(indexRoom)
        var vertexCount = 0
            private set
        private var indexCount = 0

        fun clear() {
            vertexCount = 0
            indexCount = 0
        }

        fun corner(x: Float, y: Float, textureX: Float, textureY: Float) {
            val at = vertexCount * 2
            vertices[at] = x
            vertices[at + 1] = y
            places[at] = textureX
            places[at + 1] = textureY
            vertexCount++
        }

        fun triangle(a: Int, b: Int, c: Int) {
            triangles[indexCount] = a.toShort()
            triangles[indexCount + 1] = b.toShort()
            triangles[indexCount + 2] = c.toShort()
            indexCount += 3
        }

        fun draw(canvas: Canvas, paint: Paint) {
            if (indexCount == 0) return
            canvas.drawVertices(Canvas.VertexMode.TRIANGLES, vertexCount * 2, vertices, 0, places, 0, null, 0,
                triangles, 0, indexCount, paint)
        }
    }

    /** The ground kept as a picture of its own by the graphics hardware. */
    @RequiresApi(29)
    private class GroundLayer {
        val node = RenderNode("ground").apply { setUseCompositingLayer(true, null) }
    }

    private companion object {
        const val PRESSED = GRASS_COLORS
        const val SHADE = PRESSED + 1
        const val SHADES = 16
        const val HOLLOW = SHADE + SHADES
        const val PALETTE = HOLLOW + 1
        const val PALETTE_ROWS = 4
        const val MAX_TRAIL = 24
        const val GROUND_SEED = 7
        const val FLOWER_SEED = 11
    }
}
