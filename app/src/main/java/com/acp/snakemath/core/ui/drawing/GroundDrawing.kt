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
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.RenderNode
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.core.graphics.createBitmap
import com.acp.snakemath.core.model.BoardTheme
import com.acp.snakemath.core.ui.theme.BoardTokens
import com.acp.snakemath.core.ui.theme.GrassTokens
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
/** Corners of GRASS's dent, and of the other boards', whose bright rims would show twelve as corners. */
private const val GRASS_DENT_POINTS = 12
private const val DENT_POINTS = 20
private const val MAX_HOLLOWS = 8
/** A dent wider than this to one side reaches the cells beside its own. */
private const val WIDE_DENT = .55
private const val CRUMB_POINTS = 6
/** How far the temporary layer reaches past the cells where trails cross, for their offset layers. */
private const val CROSSING_MARGIN = .3f
/** A firefly's glow is in the texture at this many strengths, each this many pixels across. */
private const val FLY_LEVELS = 8
private const val FLY_SIZE = 32

/** A blade pressed less than this looks as if it stands. */
private const val BENT = .15f

/**
 * The living ground of one board, as its [look] says. The ground with its standing blades and flowers is
 * drawn once into one picture, and the bare ground into another. Where blades bend, the bare ground covers
 * the standing blades and they are drawn one by one, so a pressed blade is never seen standing as well. All
 * that lies under the snake goes in batches of triangles from arrays made here, textured from the bare ground
 * and a few spots of colour kept under it: separate draws cost far more than the triangles. Boards without
 * blades have only the trail and the fruits' dents on their ground.
 *
 * On Android 10 and later the whole ground is one layer, drawn again only when the snake moves or the
 * fruits change. A frame then draws only what moves within a move: the grass the head is bending, the
 * ground under a landing fruit and the swaying blades. Where there is no layer, as on a software canvas,
 * the frame draws all that is bent. Android's hardware canvas draws triangles from Android 10 (API 29),
 * and before that the grass stays still.
 */
internal class GroundDrawing(private val field: GrassField,
    private val look: BoardLook,
    /** For a picture drawn without the graphics hardware. */
    private val raster: Boolean = false) {
    private val board = field.board
    private val per = field.perCell
    private val bladed = look.blades != null
    /** The blade of a cell that may sway. */
    private val swaying = min(SWAYING, per - 1)
    /** GRASS's one narrow trail is drawn as it always was; the others are ribbons of several layers. */
    private val plainTrail = look.theme == BoardTheme.GRASS

    // Where each colour is in the rows below the ground: blades, pressed, the trail's layers each fading
    // over SHADES places, the dent's colours and the crumbs, fading in the same way.
    private val trailShades = PRESSED + 1
    private val dentShade = trailShades + look.trail.size * SHADES
    private val crumbShade = dentShade + look.dent.size
    private val palette = crumbShade + if (look.crumb != null) SHADES else 0
    private var layoutWidth = 0.0
    private var layoutHeight = 0.0
    private var cellPx = 0.0
    private val groundPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val batchPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    /** Draws in place of what is there, for trail pieces that cross within one layer. */
    private val replacePaint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC)
    }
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
        color = GrassTokens.STEM
        style = Paint.Style.STROKE
        strokeWidth = .04f
    }

    private val dentPoints = if (plainTrail) GRASS_DENT_POINTS else DENT_POINTS
    private val dentShapes = look.dent.map { layer ->
        FloatArray(dentPoints * 2) { i ->
            val angle = (i / 2) * 2 * PI / dentPoints
            (if (i % 2 == 0) cos(angle) * layer.halfWide else sin(angle) * layer.halfHigh).toFloat()
        }
    }
    private val dentSpreads = bladed && look.dent.any { it.halfWide > WIDE_DENT }
    /** The cells a fruit's dent reaches, filled by [dentCells]. */
    private val dentReach = IntArray(6)
    private val crumbs = if (look.crumb != null) Crumbs() else null
    private val crumbCircle = FloatArray(CRUMB_POINTS * 2) { i ->
        val angle = (i / 2) * 2 * PI / CRUMB_POINTS
        (if (i % 2 == 0) cos(angle) else sin(angle)).toFloat()
    }
    private val flies = if (look.fireflies) Fireflies(board.columns, board.rows) else null

    // Room for every cell covered and every blade, the longest trail with all its layers and crumbs, and
    // every dent.
    private val trailRoom = (MAX_TRAIL + TAIL_ROOM) * look.trail.size
    private val crumbRoom = if (crumbs == null) 0 else (MAX_TRAIL + TAIL_ROOM) * Crumbs.PER_CELL
    private val batch = Batch(cells * 4 + trailRoom * TRAIL_VERTICES + crumbRoom * CRUMB_POINTS +
        MAX_HOLLOWS * look.dent.size * dentPoints + field.size * VERTICES,
        cells * 6 + trailRoom * (RoutePiece.PIECE_POINTS - 1) * 6 + crumbRoom * (CRUMB_POINTS - 2) * 3 +
            MAX_HOLLOWS * look.dent.size * (dentPoints - 2) * 3 + field.size * VERTICES)
    private val front = Batch(field.size * VERTICES, field.size * VERTICES)
    private val glow = Batch((flies?.count ?: 0) * 4, (flies?.count ?: 0) * 6)
    /** Where in the texture the firefly glows are. */
    private var flyTop = 0f

    private val points = FloatArray(RoutePiece.PIECE_POINTS * 2)
    private val ribbon = FloatArray(RoutePiece.PIECE_POINTS * 4)
    // Which cells hold one trail piece and which more, in the look numbered trailLook, and the columns and
    // rows that the latter lie between.
    private val trailSeen = IntArray(cells)
    private val trailCrossed = IntArray(cells)
    private var trailLook = 0
    private val crossing = Rect()

    // A few flowers on GRASS, each wholly inside a cell that has no swaying blade.
    private val flowers = if (look.flowers) (board.columns * board.rows * 9 + 96) / 192 else 0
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
            val first = flowerCell[i] * per
            flowerBlade[i] = (first until first + per).minBy {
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
            replacePaint.shader = batchPaint.shader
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

    /** The blades just below the body, drawn over its edge after the snake, and the fireflies over all. */
    fun drawFront(canvas: Canvas, motion: BoardMotion, layered: Boolean) {
        if (!supports(canvas)) return
        // With a layer they were worked out when it was drawn, for the body as it is held.
        if (!layered) buildFront(motion)
        front.draw(canvas, batchPaint)
        drawFireflies(canvas, motion)
    }

    /** They stand still where animations are removed, and with the round's time when it is paused. */
    private fun drawFireflies(canvas: Canvas, motion: BoardMotion) {
        val flies = flies ?: return
        val seconds = if (motion.animate) motion.time * MOVE_SECONDS else 0f
        glow.clear()
        for (i in 0 until flies.count) {
            val level = (flies.alpha(i, seconds) * FLY_LEVELS).toInt().coerceAtMost(FLY_LEVELS) - 1
            if (level < 0) continue
            val x = flies.x(i, seconds)
            val y = flies.y(i, seconds)
            // A pixel in from each side, as filtering would mix in the colours that lie beside the glow.
            val left = level * FLY_SIZE + 1f
            val right = left + FLY_SIZE - 2
            val top = flyTop + 1
            val bottom = top + FLY_SIZE - 2
            val first = glow.vertexCount
            glow.corner(x - FLY_REACH, y - FLY_REACH, left, top)
            glow.corner(x + FLY_REACH, y - FLY_REACH, right, top)
            glow.corner(x - FLY_REACH, y + FLY_REACH, left, bottom)
            glow.corner(x + FLY_REACH, y + FLY_REACH, right, bottom)
            glow.triangle(first, first + 1, first + 2)
            glow.triangle(first + 1, first + 3, first + 2)
        }
        glow.draw(canvas, batchPaint)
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
        trails(canvas, motion, at, null)
        for (i in 0 until min(motion.fruitCount, MAX_HOLLOWS)) {
            if (motion.fruitWeightAt(i) > .5f) addDent(motion, i)
        }
        for (cell in 0 until cells) {
            val first = cell * per
            if (bent[cell]) {
                addCell(cell, seconds, sway)
                continue
            }
            // The tips that reach into a covered cell above are drawn again.
            if (cell >= board.columns && bent[cell - board.columns]) addTips(cell, seconds, sway)
            if (sways(first + swaying)) add(batch, first + swaying, 0f, seconds, sway, false)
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
            batch.clear()
            for (cell in 0 until cells) if (bent[cell]) addCover(cell)
            trails(canvas, motion, at, null)
            for (i in 0 until min(motion.fruitCount, MAX_HOLLOWS)) {
                if (!landing[i] && motion.fruitWeightAt(i) > .5f) addDent(motion, i)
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
                for (i in cell * per until (cell + 1) * per) {
                    val p = field.pressure(i, at)
                    if (p > pressed[i] + .02f && (p > BENT || bent[cell])) changes = true
                }
            }
            live[cell] = changes
        }
        // A fruit's dent reaches into the cells around, so they are drawn together.
        for (i in 0 until min(motion.fruitCount, MAX_HOLLOWS)) spread(live, motion, i, landing[i])
    }

    /** Marks all the cells the dent of [fruit] reaches if [marked] or any of them is marked already. */
    private fun spread(marks: BooleanArray, motion: BoardMotion, fruit: Int, marked: Boolean) {
        val count = dentCells(motion, fruit)
        var any = marked
        for (i in 0 until count) if (marks[dentReach[i]]) any = true
        if (any) for (i in 0 until count) marks[dentReach[i]] = true
    }

    /** Puts the cells the dent of [fruit] reaches into [dentReach] and returns how many there are. */
    private fun dentCells(motion: BoardMotion, fruit: Int): Int {
        val column = motion.fruitColumn(fruit)
        val cell = motion.fruitRow(fruit) * board.columns + column
        val below = if (cell + board.columns < cells) cell + board.columns else cell
        dentReach[0] = cell
        dentReach[1] = below
        if (!dentSpreads) return 2
        val left = if (column > 0) -1 else 0
        val right = if (column < board.columns - 1) 1 else 0
        dentReach[2] = cell + left
        dentReach[3] = cell + right
        dentReach[4] = below + left
        dentReach[5] = below + right
        return 6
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
                for (i in cell * per until (cell + 1) * per) {
                    // The blades drawn over the snake's edge stay as the body holds them.
                    if (!field.inFront(i)) press(i, at)
                    if (pressed[i] > BENT) covered = true
                }
            }
            drawn[cell] = covered
        }
        for (i in 0 until min(motion.fruitCount, MAX_HOLLOWS)) spread(drawn, motion, i, false)

        batch.clear()
        for (cell in 0 until cells) if (drawn[cell]) addCover(cell)
        trails(canvas, motion, at, drawn)
        for (i in 0 until min(motion.fruitCount, MAX_HOLLOWS)) {
            val cell = motion.fruitRow(i) * board.columns + motion.fruitColumn(i)
            if ((landing[i] || drawn[cell]) && motion.fruitWeightAt(i) > .5f) addDent(motion, i)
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
            val one = cell * per + swaying
            if (!bent[cell] && sways(one)) add(batch, one, 0f, seconds, sway, false)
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
                for (i in cell * per until (cell + 1) * per) {
                    press(i, at)
                    if (pressed[i] > BENT) any = true
                }
            }
            bent[cell] = any
        }
    }

    /** Whether the blade is one of those that sway: one in every other cell, in a chequered pattern. */
    private fun sways(i: Int): Boolean {
        val cell = i / per
        return bladed && i % per == swaying && (cell % board.columns + cell / board.columns) % 2 == 0
    }

    /** Every blade of a covered cell that shows beside the body. */
    private fun addCell(cell: Int, seconds: Float, sway: Float) {
        for (i in cell * per until (cell + 1) * per) {
            if (!field.hidden(i)) add(batch, i, pressed[i], seconds, sway, false)
        }
    }

    /** The standing blades of a cell that reach above it, but the swaying one. */
    private fun addTips(cell: Int, seconds: Float, sway: Float) {
        val top = (cell / board.columns).toFloat()
        for (i in cell * per until (cell + 1) * per) {
            if (!sways(i) && field.y[i] - field.height[i] < top) add(batch, i, 0f, seconds, sway, false)
        }
    }

    /** The blades of a bent cell that may reach above it. */
    private fun addReaching(cell: Int, seconds: Float, sway: Float) {
        val top = (cell / board.columns).toFloat()
        for (i in cell * per until (cell + 1) * per) {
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
            for (i in cell * per until (cell + 1) * per) {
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

    /** The ground giving way under a fruit, one oval over another. */
    private fun addDent(motion: BoardMotion, fruit: Int) {
        val x = motion.fruitColumn(fruit) + .5f
        for (layer in look.dent.indices) {
            val y = motion.fruitRow(fruit) + look.dent[layer].down
            addOval(x, y, dentShapes[layer], 1f, dentShade + layer + .5f)
        }
    }

    /** A filled outline of one colour around [x], [y]: [shape]'s points times [size]. */
    private fun addOval(x: Float, y: Float, shape: FloatArray, size: Float, shade: Float) {
        val first = batch.vertexCount
        val points = shape.size / 2
        for (i in 0 until points) batch.swatch(x + shape[i * 2] * size, y + shape[i * 2 + 1] * size, shade)
        for (i in 1 until points - 1) batch.triangle(first, first + i, first + i + 1)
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
        val left = 1 - (age - 1).coerceAtLeast(0f) / look.fadeMoves
        return left.coerceIn(0f, 1f)
    }

    /**
     * The trail as it was at [at], in the cells marked in [only], or in all of them. It joins the batch;
     * where pieces cross on a board with a ribbon trail, the batch is drawn onto [canvas] on the way.
     */
    private fun trails(canvas: Canvas, motion: BoardMotion, at: Float, only: BooleanArray?) {
        if (plainTrail) {
            addTrails(motion, at, only)
            return
        }
        val crosses = findCrossings(motion, only)
        for (layer in look.trail.indices) addRibbons(layer, motion, at, only, crossed = false)
        if (crosses) {
            // The cells where pieces cross, a layer of the trail at a time on its own, where a newer piece
            // replaces an older one instead of adding to it, so that a crossing is no darker than the trail.
            // The temporary layers are no larger than those cells.
            batch.draw(canvas, batchPaint)
            for (layer in look.trail.indices) {
                batch.clear()
                addRibbons(layer, motion, at, only, crossed = true)
                canvas.saveLayer(crossing.left - CROSSING_MARGIN, crossing.top - CROSSING_MARGIN,
                    crossing.right + CROSSING_MARGIN, crossing.bottom + CROSSING_MARGIN, null)
                batch.draw(canvas, replacePaint)
                canvas.restore()
            }
            batch.clear()
        }
        if (crumbs != null) addCrumbs(motion, at, only)
    }

    /** Marks the cells in which two of the pieces to be drawn lie, and says whether there are any. */
    private fun findCrossings(motion: BoardMotion, only: BooleanArray?): Boolean {
        trailLook++
        crossing.setEmpty()
        for (i in 0 until motion.trailCount + motion.tailCount) {
            val piece = if (i < motion.trailCount) motion.trail(i) else motion.tail(i - motion.trailCount)
            val cell = piece.row * board.columns + piece.column
            if (only != null && !only[cell]) continue
            if (trailSeen[cell] == trailLook) {
                trailCrossed[cell] = trailLook
                crossing.union(piece.column, piece.row, piece.column + 1, piece.row + 1)
            }
            trailSeen[cell] = trailLook
        }
        return !crossing.isEmpty
    }

    private inline fun forTrailPieces(motion: BoardMotion, at: Float, only: BooleanArray?,
        draw: (piece: RoutePiece, start: Float, end: Float) -> Unit) {
        val since = motion.time - at
        for (i in 0 until motion.trailCount) {
            val piece = motion.trail(i)
            if (only != null && !only[piece.row * board.columns + piece.column]) continue
            val age = motion.trailAge(i) - since
            // A wide trail would end in a square where it begins, so its oldest piece comes in from nothing.
            val start = if (i == 0) 0f else strength(age + 1)
            val end = strength(age)
            if (start > 0f || end > 0f) draw(piece, start, end)
        }
        for (i in 0 until motion.tailCount) {
            val piece = motion.tail(i)
            if (only != null && !only[piece.row * board.columns + piece.column]) continue
            // It shows beside the thin end of the body too, so there it thins out towards the head.
            draw(piece, if (i == 0 && motion.trailCount == 0) 0f else 1f,
                if (i > 0 && i == motion.tailCount - 1) 0f else 1f)
        }
    }

    /** One layer of the trail, in the cells where pieces cross if [crossed], and in all others if not. */
    private fun addRibbons(layer: Int, motion: BoardMotion, at: Float, only: BooleanArray?, crossed: Boolean) {
        val shape = look.trail[layer]
        val base = trailShades + layer * SHADES + .5f
        val last = RoutePiece.PIECE_POINTS - 1
        forTrailPieces(motion, at, only) { piece, start, end ->
            if ((trailCrossed[piece.row * board.columns + piece.column] == trailLook) != crossed) {
                return@forTrailPieces
            }
            piece.ribbon(shape.width / 2, ribbon)
            val x = piece.column + .5f + shape.dx
            val y = piece.row + .5f + shape.dy
            val first = batch.vertexCount
            for (i in 0..last) {
                val shade = base + (start + (end - start) * i / last) * (SHADES - 1)
                batch.swatch(x + ribbon[i * 4], y + ribbon[i * 4 + 1], shade)
                batch.swatch(x + ribbon[i * 4 + 2], y + ribbon[i * 4 + 3], shade)
            }
            for (i in 0 until last) {
                val from = first + i * 2
                batch.triangle(from, from + 1, from + 2)
                batch.triangle(from + 1, from + 3, from + 2)
            }
        }
    }

    private fun addCrumbs(motion: BoardMotion, at: Float, only: BooleanArray?) {
        val crumbs = crumbs ?: return
        forTrailPieces(motion, at, only) { piece, start, end ->
            val shade = crumbShade + .5f + (start + end) / 2 * (SHADES - 1)
            for (k in 0 until Crumbs.PER_CELL) {
                crumbs.place(piece, k)
                addOval(piece.column + .5f + crumbs.x, piece.row + .5f + crumbs.y, crumbCircle, crumbs.radius, shade)
            }
        }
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
            val nx = if (length == 0f) 0f else -dy / length * GrassTokens.TRAIL_HALF_WIDTH
            val ny = if (length == 0f) 0f else dx / length * GrassTokens.TRAIL_HALF_WIDTH
            val x = piece.column + .5f + points[i * 2]
            val y = piece.row + .5f + points[i * 2 + 1]
            val shade = trailShades + .5f + (start + (end - start) * i / last) * (SHADES - 1)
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
        paint.color = GrassTokens.petals[i % GrassTokens.petals.size]
        canvas.drawCircle(x + .06f, y, .045f, paint)
        canvas.drawCircle(x + .019f, y + .048f, .045f, paint)
        canvas.drawCircle(x - .049f, y + .029f, .045f, paint)
        canvas.drawCircle(x - .049f, y - .029f, .045f, paint)
        canvas.drawCircle(x + .019f, y - .048f, .045f, paint)
        paint.color = GrassTokens.FLOWER_HEART
        canvas.drawCircle(x, y, .035f, paint)
    }

    /** Colour, the board's own ground, and the blades in the ring between the cells and the frame. */
    private fun bakeGround(layout: BoardLayout): Bitmap {
        val area = layout.field
        val width = ceil(area.width).toInt().coerceAtLeast(if (flies == null) palette else FLY_LEVELS * FLY_SIZE)
        val height = ceil(area.height).toInt().coerceAtLeast(1)
        // The colours of what moves lie in a few rows below the ground, and below them the firefly glows.
        val bitmap = createBitmap(width, height + PALETTE_ROWS + if (flies == null) 0 else FLY_SIZE)
        val canvas = Canvas(bitmap)
        canvas.drawColor(look.ground)
        val swatch = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC) }
        for (i in 0 until palette) {
            swatch.color = paletteColor(i)
            canvas.drawRect(i.toFloat(), height.toFloat(), i + 1f, height + PALETTE_ROWS.toFloat(), swatch)
        }
        paletteRow = height + PALETTE_ROWS / 2 + .5f
        stillHeight = height
        if (flies != null) bakeGlows(canvas, height + PALETTE_ROWS)
        canvas.clipRect(0, 0, width, height)
        canvas.translate((layout.playable.left - area.left).toFloat(), (layout.playable.top - area.top).toFloat())
        canvas.scale(layout.cellPx.toFloat(), layout.cellPx.toFloat())
        val random = Random(GROUND_SEED)
        paintGround(canvas, look.theme, board.columns, board.rows, random)
        val blades = look.blades
        if (blades != null) {
            val blade = Paint(Paint.ANTI_ALIAS_FLAG)
            val path = Path()
            for (i in 0 until (board.columns + board.rows) * 2 * per) {
                val x = random.nextFloat() * (board.columns + 1) - .5f
                val y = random.nextFloat() * (board.rows + 1) - .2f
                if (x > .05f && x < board.columns - .05f && y > .1f && y < board.rows) continue
                blade.color = blades.colors[random.nextInt(blades.colors.size)]
                standing(path, x, y, blades.low + random.nextFloat() * blades.range, blades.wide,
                    (random.nextFloat() - .5f) * .22f)
                canvas.drawPath(path, blade)
            }
        }
        bitmap.prepareToDraw()
        return bitmap
    }

    private var stillHeight = 0

    private fun paletteColor(i: Int): Int {
        fun faded(rgb: Int, alpha: Float) = ((alpha * 255).toInt() shl 24) or rgb
        return when {
            i < PRESSED -> look.blades?.colors?.getOrNull(i) ?: 0
            i == PRESSED -> look.blades?.pressed ?: 0
            i < dentShade -> {
                val layer = look.trail[(i - trailShades) / SHADES]
                faded(layer.rgb, layer.alpha * ((i - trailShades) % SHADES) / (SHADES - 1))
            }
            i < crumbShade -> look.dent[i - dentShade].argb
            else -> faded(look.crumb ?: 0, (i - crumbShade).toFloat() / (SHADES - 1))
        }
    }

    /** The soft dot of a firefly at each strength, side by side from [top] of the texture. */
    private fun bakeGlows(canvas: Canvas, top: Int) {
        flyTop = top.toFloat()
        val clear = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
        canvas.drawRect(0f, flyTop, canvas.width.toFloat(), flyTop + FLY_SIZE, clear)
        val dot = Paint(Paint.ANTI_ALIAS_FLAG)
        val rgb = BoardTokens.Night.FIREFLY
        for (level in 0 until FLY_LEVELS) {
            val x = (level + .5f) * FLY_SIZE
            val y = flyTop + FLY_SIZE / 2
            val alpha = (.8f * (level + 1) / FLY_LEVELS * 255).toInt()
            dot.shader = RadialGradient(x, y, FLY_SIZE * .47f, (alpha shl 24) or rgb, rgb, Shader.TileMode.CLAMP)
            canvas.drawCircle(x, y, FLY_SIZE * .47f, dot)
        }
    }

    /** The bare ground with every standing blade and flower on it. */
    private fun bakeStill(layout: BoardLayout, bare: Bitmap): Bitmap {
        val bitmap = createBitmap(bare.width, stillHeight)
        val canvas = Canvas(bitmap)
        canvas.drawBitmap(bare, 0f, 0f, null)
        canvas.translate((layout.playable.left - layout.field.left).toFloat(),
            (layout.playable.top - layout.field.top).toFloat())
        canvas.scale(layout.cellPx.toFloat(), layout.cellPx.toFloat())
        val blade = Paint(Paint.ANTI_ALIAS_FLAG)
        val path = Path()
        val colors = look.blades?.colors
        if (colors != null) for (i in 0 until field.size) {
            if (sways(i)) continue
            blade.color = colors[field.color[i]]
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
        const val SHADES = 16
        const val PALETTE_ROWS = 4
        const val MAX_TRAIL = 24
        const val TAIL_ROOM = 2
        const val GROUND_SEED = 7
        const val FLOWER_SEED = 11
    }
}
