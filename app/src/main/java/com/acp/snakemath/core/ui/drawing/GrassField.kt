package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.BoardSize
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

internal const val BLADES_PER_CELL = 12
/** Pressed grass stands up again in about three seconds on GRASS. Times are counted in moves of 240 ms. */
internal const val GRASS_FADE_MOVES = 12.5f
internal const val GRASS_COLORS = 5
internal const val MOVE_SECONDS = .24f

/** The snake's route through one cell: in heading [inX], [inY] and out heading [outX], [outY]. */
internal class RoutePiece {
    var column = 0
    var row = 0
    var inX = 1
    var inY = 0
    var outX = 1
    var outY = 0

    fun set(column: Int, row: Int, inX: Int, inY: Int, outX: Int, outY: Int): RoutePiece {
        this.column = column
        this.row = row
        this.inX = inX
        this.inY = inY
        this.outX = outX
        this.outY = outY
        return this
    }

    /**
     * A ribbon [half] a cell wide to each side of the piece, for the wide trails: [PIECE_POINTS] sections,
     * each the two edges' x and y around the middle of the cell. A corner is a quarter circle about the
     * cell's corner, so that the inner edge never folds over itself while [half] is below half a cell.
     */
    fun ribbon(half: Float, out: FloatArray) {
        val turn = inX * outY - inY * outX
        for (i in 0 until PIECE_POINTS) {
            val at = i * 4
            val t = i / (PIECE_POINTS - 1f)
            if (turn == 0) {
                val x = -.5f * inX + t * inX
                val y = -.5f * inY + t * inY
                out[at] = x - inY * half
                out[at + 1] = y + inX * half
                out[at + 2] = x + inY * half
                out[at + 3] = y - inX * half
            } else {
                val angle = t * HALF_PI
                val ux = -outX * cos(angle) + inX * sin(angle)
                val uy = -outY * cos(angle) + inY * sin(angle)
                val cx = -.5f * inX + .5f * outX
                val cy = -.5f * inY + .5f * outY
                val first = .5f - turn * half
                val second = .5f + turn * half
                out[at] = cx + ux * first
                out[at + 1] = cy + uy * first
                out[at + 2] = cx + ux * second
                out[at + 3] = cy + uy * second
            }
        }
    }

    /**
     * The piece as points around the middle of its cell, from the side it comes in by to the side it
     * leaves by, rounded at a corner as the snake is. Writes [PIECE_POINTS] pairs into [out].
     */
    fun points(out: FloatArray) {
        val ax = -.36f * inX
        val ay = -.36f * inY
        val bx = .36f * outX
        val by = .36f * outY
        out[0] = -.5f * inX
        out[1] = -.5f * inY
        for (step in 0..4) {
            val t = step / 4f
            val u = 1 - t
            out[2 + step * 2] = u * u * ax + t * t * bx
            out[3 + step * 2] = u * u * ay + t * t * by
        }
        out[12] = .5f * outX
        out[13] = .5f * outY
    }

    companion object {
        const val PIECE_POINTS = 7
        private const val HALF_PI = (PI / 2).toFloat()
    }
}

/**
 * The blades of one board and how far each is pressed. It knows nothing of Android, and only drawing
 * uses it. Positions are in cells. A blade is pressed by the body (held until the next move), by a
 * stretch it has left (standing up again over [fadeMoves]) or for one frame (a fruit, or the head on
 * its way). All arrays are made once, so pressing allocates nothing. The defaults are GRASS's.
 */
internal class GrassField(val board: BoardSize, seed: Int = 7, val perCell: Int = BLADES_PER_CELL,
    val fadeMoves: Float = GRASS_FADE_MOVES, colors: Int = GRASS_COLORS, low: Float = .26f,
    range: Float = .16f, wide: Float = .1f) {
    private val cells = board.columns * board.rows
    val size = cells * perCell

    val x = FloatArray(size)
    val y = FloatArray(size)
    val height = FloatArray(size)
    val width = FloatArray(size)
    /** How far the tip of a standing blade leans. The tip stays inside its cell. */
    val lean = FloatArray(size)
    val color = IntArray(size)
    val phase = FloatArray(size)

    private val bodyPress = FloatArray(size)
    private val bodyX = FloatArray(size)
    private val bodyY = FloatArray(size)
    private val bodyPass = IntArray(size)
    private val frontPass = IntArray(size)
    private val underPass = IntArray(size)
    private val restPress = FloatArray(size)
    private val restSince = FloatArray(size)
    private val restX = FloatArray(size)
    private val restY = FloatArray(size)
    private val framePress = FloatArray(size)
    private val frameX = FloatArray(size)
    private val frameY = FloatArray(size)
    private val frameStamp = IntArray(size)
    private val cellBody = IntArray(cells)
    private val cellRestUntil = FloatArray(cells)
    private val cellFrame = IntArray(cells)
    private var pass = 1
    private var frame = 1
    /** The cells let go of by the latest change to the body. */
    private val letGoIn = IntArray(cells)
    private var change = 1

    private val points = FloatArray(RoutePiece.PIECE_POINTS * 2)

    /** Where the blade last asked about with [pressure] is pushed to. */
    var pushX = 0f
        private set
    var pushY = 0f
        private set

    init {
        val random = Random(seed)
        val raw = Array(perCell) { FloatArray(6) }
        for (cell in 0 until cells) {
            val column = cell % board.columns
            val row = cell / board.columns
            // Where the blades do not fill all four quarters, the quarter left empty differs from cell to cell.
            val turn = if (perCell % 4 == 0) 0 else cell % 4
            for (k in raw.indices) {
                val across = wide * (.8f + random.nextFloat() * .5f)
                // Each quarter of the cell holds its share of the blades.
                val quarter = k + turn
                val at = ((quarter % 2 + random.nextFloat()) / 2).coerceIn(across / 2, 1 - across / 2)
                val blade = raw[k]
                blade[0] = column + at
                blade[1] = row + (quarter / 2 % 2 + random.nextFloat()) / 2
                blade[2] = low + random.nextFloat() * range
                blade[3] = across
                blade[4] = ((random.nextFloat() - .5f) * .22f).coerceIn(across / 2 - at, 1 - across / 2 - at)
                blade[5] = random.nextFloat()
            }
            // Lower blades are drawn over higher ones.
            raw.sortBy { it[1] }
            for ((k, blade) in raw.withIndex()) {
                val i = cell * perCell + k
                x[i] = blade[0]
                y[i] = blade[1]
                height[i] = blade[2]
                width[i] = blade[3]
                lean[i] = blade[4]
                color[i] = random.nextInt(colors)
                phase[i] = blade[5] * 6.3f
            }
        }
    }

    fun clear() {
        bodyPass.fill(0)
        frontPass.fill(0)
        underPass.fill(0)
        restPress.fill(0f)
        restSince.fill(0f)
        frameStamp.fill(0)
        cellBody.fill(0)
        cellRestUntil.fill(0f)
        cellFrame.fill(0)
        letGoIn.fill(0)
        pass = 1
        frame = 1
        change = 1
    }

    /**
     * Called for each move, at its [time], before the body is held anew: everything the body holds starts
     * to stand up from then, and what it still covers stays held or is held again straight after.
     */
    fun release(time: Float) {
        for (cell in 0 until cells) {
            if (!held(cell)) continue
            for (i in cell * perCell until (cell + 1) * perCell) {
                if (bodyPass[i] == pass) rest(i, bodyPress[i], bodyX[i], bodyY[i], time)
            }
        }
    }

    /** Lets go of the whole body, every piece of which is then held with [holdBody]. */
    fun startBody() {
        pass++
    }

    /**
     * Lets go of less: only the cells given to [letGo] after this. Every piece that [reachesLetGo] is
     * then held there again with [holdAgain], in the same order as with [holdBody].
     */
    fun startChange() {
        change++
    }

    /** Lets go of the cells that a piece in this one reaches. */
    fun letGo(column: Int, row: Int) {
        forNeighbourCells(column, row) { cell ->
            if (letGoIn[cell] != change) {
                letGoIn[cell] = change
                cellBody[cell] = 0
                for (i in cell * perCell until (cell + 1) * perCell) {
                    bodyPass[i] = 0
                    frontPass[i] = 0
                    underPass[i] = 0
                }
            }
        }
    }

    fun reachesLetGo(column: Int, row: Int): Boolean {
        var reaches = false
        forNeighbourCells(column, row) { if (letGoIn[it] == change) reaches = true }
        return reaches
    }

    /** The body lies on [piece]. Under its thin end grass still shows. */
    fun holdBody(piece: RoutePiece, tailEnd: Boolean) = hold(piece, tailEnd, onlyLetGo = false)

    /** As [holdBody], in the cells let go of only; the others still have their hold. */
    fun holdAgain(piece: RoutePiece, tailEnd: Boolean) = hold(piece, tailEnd, onlyLetGo = true)

    private fun hold(piece: RoutePiece, tailEnd: Boolean, onlyLetGo: Boolean) {
        nearPiece(piece, onlyLetGo) { i, distance, alongX, alongY, awayX, awayY ->
            val p = falloff(distance, BODY_RADIUS, .9f)
            if (bodyPass[i] != pass) {
                bodyPass[i] = pass
                bodyPress[i] = 0f
                cellBody[i / perCell] = pass
            }
            if (p >= bodyPress[i]) {
                bodyPress[i] = p
                // Close under the body a blade lies along it, and further out it leans away.
                val along = if (distance < BODY_RADIUS * .8f) .75f else .1f
                val away = if (distance > .001f) (1 - along) / distance else 0f
                bodyX[i] = awayX * away + alongX * along
                bodyY[i] = awayY * away + alongY * along
            }
            if (awayY > BODY_RADIUS * .8f) frontPass[i] = pass
            if (distance < BODY_RADIUS * .92f && !tailEnd) underPass[i] = pass
        }
    }

    /** The body left [piece] at [time]. */
    fun leave(piece: RoutePiece, time: Float) {
        nearPiece(piece) { i, distance, alongX, alongY, _, _ ->
            rest(i, falloff(distance, BODY_RADIUS, .9f), alongX, alongY, time)
        }
    }

    /** Forgets what was pressed for the last frame only. */
    fun startFrame() {
        frame++
    }

    /** Presses the blades by [piece] for this frame, as the head does on its way into the next cell. */
    fun pressPiece(piece: RoutePiece, strength: Float) {
        nearPiece(piece) { i, distance, alongX, alongY, _, _ ->
            forFrame(i, falloff(distance, BODY_RADIUS, .9f) * strength, alongX, alongY)
        }
    }

    /** A fruit in the cell presses the grass around it, for this frame. */
    fun pressFruit(column: Int, row: Int, strength: Float) {
        nearFruit(column, row) { i, p, awayX, awayY -> forFrame(i, p * strength, awayX, awayY) }
    }

    /** The fruit of this cell is gone at [time], and its grass stands up again. */
    fun leaveFruit(column: Int, row: Int, time: Float) {
        nearFruit(column, row) { i, p, awayX, awayY -> rest(i, p, awayX, awayY, time) }
    }

    /** How far blade [i] is pressed at [time], from 0 to 1. Sets [pushX] and [pushY]. */
    fun pressure(i: Int, time: Float): Float {
        var p = 0f
        if (bodyPass[i] == pass) {
            p = bodyPress[i]
            pushX = bodyX[i]
            pushY = bodyY[i]
        }
        val resting = restPress[i] - max(0f, time - restSince[i]) / fadeMoves
        if (resting > p) {
            p = resting
            pushX = restX[i]
            pushY = restY[i]
        }
        if (frameStamp[i] == frame && framePress[i] > p) {
            p = framePress[i]
            pushX = frameX[i]
            pushY = frameY[i]
        }
        return p
    }

    /** Whether the body holds any blade of the cell. */
    fun held(cell: Int) = cellBody[cell] == pass

    /** Whether any blade of the cell is pressed for this frame only. */
    fun pressedForFrame(cell: Int) = cellFrame[cell] == frame

    /** Whether any blade of the cell may be away from standing. */
    fun live(cell: Int, time: Float) =
        cellBody[cell] == pass || cellFrame[cell] == frame || cellRestUntil[cell] > time

    /** Wholly under the body, so there is nothing to draw. */
    fun hidden(i: Int) = underPass[i] == pass

    /** Just below the body, so it is drawn over the snake's edge. */
    fun inFront(i: Int) = frontPass[i] == pass && underPass[i] != pass

    private fun rest(i: Int, p: Float, towardX: Float, towardY: Float, time: Float) {
        if (p <= 0f || p < restPress[i] - max(0f, time - restSince[i]) / fadeMoves) return
        restPress[i] = p
        restSince[i] = time
        restX[i] = towardX
        restY[i] = towardY
        val cell = i / perCell
        cellRestUntil[cell] = max(cellRestUntil[cell], time + p * fadeMoves)
    }

    private fun forFrame(i: Int, p: Float, towardX: Float, towardY: Float) {
        if (p <= 0f) return
        if (frameStamp[i] == frame && framePress[i] >= p) return
        frameStamp[i] = frame
        framePress[i] = p
        frameX[i] = towardX
        frameY[i] = towardY
        cellFrame[i / perCell] = frame
    }

    /**
     * Calls [press] for each blade within reach of the piece, also across an edge of the board, with its
     * distance, the heading of the nearest stretch and the way from that stretch to the blade.
     */
    private inline fun nearPiece(piece: RoutePiece, onlyLetGo: Boolean = false,
        press: (i: Int, distance: Float, alongX: Float, alongY: Float, awayX: Float, awayY: Float) -> Unit) {
        piece.points(points)
        val straight = piece.inX == piece.outX && piece.inY == piece.outY
        val step = if (straight) RoutePiece.PIECE_POINTS - 1 else 1
        val centerX = piece.column + .5f
        val centerY = piece.row + .5f
        // Nothing outside this box around the route can be reached, so most blades need no measuring.
        var left = 0f
        var right = 0f
        var top = 0f
        var bottom = 0f
        for (point in 0 until RoutePiece.PIECE_POINTS) {
            left = min(left, points[point * 2])
            right = max(right, points[point * 2])
            top = min(top, points[point * 2 + 1])
            bottom = max(bottom, points[point * 2 + 1])
        }
        val reach = BODY_RADIUS + REACH
        left -= reach
        right += reach
        top -= reach
        bottom += reach
        forNeighbourCells(piece.column, piece.row) cells@{ cell ->
          if (onlyLetGo && letGoIn[cell] != change) return@cells
          for (i in cell * perCell until (cell + 1) * perCell) {
            val bladeX = across(x[i] - centerX, board.columns)
            val bladeY = across(y[i] - .05f - centerY, board.rows)
            if (bladeX < left || bladeX > right || bladeY < top || bladeY > bottom) continue
            var best = Float.MAX_VALUE
            var alongX = 0f
            var alongY = 0f
            var awayX = 0f
            var awayY = 0f
            var from = 0
            while (from < RoutePiece.PIECE_POINTS - 1) {
                val ax = points[from * 2]
                val ay = points[from * 2 + 1]
                val dx = points[(from + step) * 2] - ax
                val dy = points[(from + step) * 2 + 1] - ay
                val length = dx * dx + dy * dy
                val t = if (length == 0f) 0f else (((bladeX - ax) * dx + (bladeY - ay) * dy) / length).coerceIn(0f, 1f)
                val ex = bladeX - ax - dx * t
                val ey = bladeY - ay - dy * t
                val square = ex * ex + ey * ey
                if (square < best && length > 0f) {
                    best = square
                    val inverse = 1 / sqrt(length)
                    alongX = dx * inverse
                    alongY = dy * inverse
                    awayX = ex
                    awayY = ey
                }
                from += step
            }
            if (best < (BODY_RADIUS + REACH) * (BODY_RADIUS + REACH)) {
                press(i, sqrt(best), alongX, alongY, awayX, awayY)
            }
          }
        }
    }

    private inline fun nearFruit(column: Int, row: Int, press: (i: Int, p: Float, awayX: Float, awayY: Float) -> Unit) {
        forNeighbours(column, row) { i ->
            val dx = across(x[i] - column - .5f, board.columns)
            val dy = across(y[i] - .1f - row - .82f, board.rows) * 1.4f
            val d = sqrt(dx * dx + dy * dy)
            if (d < .72f) {
                val p = if (d < .42f) 1f else (1 - (d - .42f) / .3f).toDouble().pow(.7).toFloat() * .95f
                val n = if (d > .001f) 1 / d else 0f
                press(i, p, dx * n, dy * n)
            }
        }
    }

    private inline fun forNeighbours(column: Int, row: Int, blade: (Int) -> Unit) {
        forNeighbourCells(column, row) { cell ->
            for (k in cell * perCell until (cell + 1) * perCell) blade(k)
        }
    }

    /** The cell and the eight around it, also across an edge of the board. */
    private inline fun forNeighbourCells(column: Int, row: Int, cell: (Int) -> Unit) {
        for (j in -1..1) {
            val y = wrap(row + j, board.rows)
            for (i in -1..1) cell(y * board.columns + wrap(column + i, board.columns))
        }
    }

    private fun falloff(distance: Float, radius: Float, edge: Float): Float = when {
        distance < radius -> 1f
        distance >= radius + REACH -> 0f
        else -> (1 - (distance - radius) / REACH).toDouble().pow(.7).toFloat() * edge
    }

    private fun across(difference: Float, size: Int): Float =
        difference - size * floor(difference / size + .5f)

    private fun wrap(value: Int, size: Int) = ((value % size) + size) % size

    private companion object {
        const val BODY_RADIUS = .35f
        /** How far beyond the body grass still bends. */
        const val REACH = .24f
    }
}
