package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.PlannedMove
import com.acp.snakemath.core.model.SnakeSkin
import com.acp.snakemath.core.ui.theme.GameDrawingTokens as Tokens
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/** Points of one mark, its four corners, in the order of drawBitmapMesh. */
internal const val MARK_POINTS = 4
private const val VALUES = MARK_POINTS * 2

/** The first mark's distance behind the head. */
private const val FIRST_MARK = .75

/** A mark faces as the body runs from this far behind its middle to this far ahead of it. */
private const val FACING_SPAN = .12

/** How far a band or a slanted stripe reaches along the body from its middle. */
private const val CROSSING_REACH = .26

/** How much wider the body is at a distance along it, for the bump after a bite. */
internal fun interface Swell {
    fun at(distance: Float): Float
}

/**
 * Where a patterned snake's marks lie, in the route's own cells. They keep their distance behind the head,
 * and each turns with the body at its middle without changing shape, as the design draws them: a corner is
 * tighter than the body is wide, so a mark bent along it would fold over itself. Slots run from the tail
 * to the head, so that the nearer the head lies on top.
 * Made once and filled again every frame: only a longer snake than before makes anything new.
 */
internal class SkinMarks(private val look: SkinLook) {
    var count = 0
        private set
    var points = FloatArray(0)
        private set
    var sprites = IntArray(0)
        private set
    /** Each mark's centre along the body. */
    var distances = FloatArray(0)
        private set
    /** Each mark's left, top, right and bottom. */
    var bounds = FloatArray(0)
        private set

    private var routeX = 0.0
    private var routeY = 0.0

    /** [boxes]: each sprite's left, top, right and bottom around its mark's centre. */
    fun prepare(geometry: SnakeGeometry, boxes: FloatArray, swell: Swell? = null) {
        count = 0
        if (look.sprites.isEmpty()) return
        val head = geometry.headDistance
        // The last mark may still be on the tail's tip.
        val end = geometry.tailDistance - .2
        var marks = 0
        while (head - FIRST_MARK - marks * look.spacing.toDouble() > end) marks++
        reserve(if (look.skin == SnakeSkin.GALAXY) marks + (marks + 2) / 3 else marks)
        for (index in marks - 1 downTo 0) {
            val distance = head - FIRST_MARK - index * look.spacing.toDouble()
            val wide = widthAt(geometry, distance, swell)
            val radius = SKIN_RADIUS * wide
            when (look.skin) {
                SnakeSkin.LEAFY -> {}
                SnakeSkin.BERRY -> put(geometry, boxes, 0, distance, tall = wide)
                // A mark that crosses the body must cover it where it is widest under the whole mark.
                SnakeSkin.LOLLY -> put(geometry, boxes, 0, distance, tall = widest(geometry, distance, swell))
                SnakeSkin.TIGER -> put(geometry, boxes, if (index % 2 == 1) 0 else 1, distance, tall = wide)
                SnakeSkin.CORAL -> put(geometry, boxes, 0, distance,
                    tall = max(1f, widest(geometry, distance, swell)))
                SnakeSkin.GALAXY -> {
                    // The design's own scatter, the same for a mark in every frame.
                    val seed = index * 31 + 9
                    var drawn = 0
                    if (index % 3 == 0) {
                        val across = (random(seed, ++drawn) - .5f) * radius
                        val turn = random(seed, ++drawn) * 3
                        put(geometry, boxes, if (index % 2 == 1) 2 else 3, distance, across = across, turn = turn)
                    }
                    val across = (random(seed, ++drawn) - .5f) * radius * 1.5f
                    val size = .05f + random(seed, ++drawn) * .07f
                    put(geometry, boxes, if (index % 4 != 0) 0 else 1, distance, across = across,
                        wide = size / STAR_SIZE, tall = size / STAR_SIZE)
                }
            }
        }
    }

    /** The body's width at [distance], as a share of its full width: less at the tail, more at a bump. */
    private fun widthAt(geometry: SnakeGeometry, distance: Double, swell: Swell?): Float {
        val progress = ((distance - geometry.tailDistance + Tokens.BODY_WIDTH * .5) /
            (Tokens.BODY_WIDTH * Tokens.TAPER_LENGTH)).coerceIn(0.0, 1.0)
        return sqrt(1 - (1 - progress) * (1 - progress)).toFloat() * (swell?.at(distance.toFloat()) ?: 1f)
    }

    private fun widest(geometry: SnakeGeometry, distance: Double, swell: Swell?) = max(
        widthAt(geometry, distance, swell),
        max(widthAt(geometry, distance - CROSSING_REACH, swell), widthAt(geometry, distance + CROSSING_REACH, swell)))

    private fun put(geometry: SnakeGeometry, boxes: FloatArray, sprite: Int, distance: Double,
        across: Float = 0f, wide: Float = 1f, tall: Float = 1f, turn: Float = 0f) {
        val box = sprite * 4
        val left = boxes[box]
        val top = boxes[box + 1]
        val right = boxes[box + 2]
        val bottom = boxes[box + 3]
        val c = if (turn == 0f) 1f else cos(turn)
        val s = if (turn == 0f) 0f else sin(turn)
        var at = count * VALUES
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        locate(geometry, distance - FACING_SPAN)
        val behindX = routeX
        val behindY = routeY
        locate(geometry, distance + FACING_SPAN)
        val length = hypot(routeX - behindX, routeY - behindY)
        val tx = if (length > 0) (routeX - behindX) / length else 1.0
        val ty = if (length > 0) (routeY - behindY) / length else 0.0
        locate(geometry, distance)
        for (row in 0..1) for (column in 0..1) {
            val x = if (column == 0) left else right
            val y = if (row == 0) top else bottom
            val along = (x * c - y * s) * wide
            val side = (x * s + y * c) * tall + across
            val px = (routeX + tx * along - ty * side).toFloat()
            val py = (routeY + ty * along + tx * side).toFloat()
            points[at++] = px
            points[at++] = py
            minX = minOf(minX, px)
            minY = minOf(minY, py)
            maxX = maxOf(maxX, px)
            maxY = maxOf(maxY, py)
        }
        val b = count * 4
        bounds[b] = minX
        bounds[b + 1] = minY
        bounds[b + 2] = maxX
        bounds[b + 3] = maxY
        sprites[count] = sprite
        distances[count] = distance.toFloat()
        count++
    }

    /** The point of [sampleRoute] at [distance], without making anything. */
    private fun locate(geometry: SnakeGeometry, distance: Double) {
        val samples = geometry.samples
        val first = samples[0]
        if (distance < 0 || samples.size == 1) {
            routeX = first.point.x + cos(first.tangentRadians) * distance
            routeY = first.point.y + sin(first.tangentRadians) * distance
            return
        }
        val d = if (distance > geometry.headDistance) geometry.headDistance else distance
        var low = 0
        var high = samples.size - 1
        while (low + 1 < high) {
            val middle = (low + high) / 2
            if (samples[middle].distance < d) low = middle else high = middle
        }
        val a = samples[low]
        val b = samples[high]
        val t = ((d - a.distance) / (b.distance - a.distance)).coerceIn(0.0, 1.0)
        routeX = a.point.x + (b.point.x - a.point.x) * t
        routeY = a.point.y + (b.point.y - a.point.y) * t
    }

    private fun reserve(marks: Int) {
        if (marks <= sprites.size) return
        val capacity = max(marks, sprites.size * 2)
        points = FloatArray(capacity * VALUES)
        sprites = IntArray(capacity)
        distances = FloatArray(capacity)
        bounds = FloatArray(capacity * 4)
    }

    /** The [n]th number of the design's generator for [seed]. */
    private fun random(seed: Int, n: Int): Float {
        val state = seed + n * 0x6D2B79F5
        var t = (state xor (state ushr 15)) * (1 or state)
        t = (t + ((t xor (t ushr 7)) * (61 or t))) xor t
        return ((t xor (t ushr 14)).toLong() and 0xFFFFFFFFL) / 4294967296f
    }
}

/**
 * Where along the body a crossing snake must be drawn in parts, so that the part nearer the head hides the
 * marks of the part below it. Empty when the body does not come back to a cell. Ascending.
 *
 * For a cell visited at `l` and later at `u`, one cut in `[l + .7, u - 2.05]` is enough: the lower marks
 * end before it, and the body drawn after it (from at most 1.35 past it) still reaches under the upper part.
 */
internal fun crossingCuts(history: RenderHistory, move: PlannedMove?, geometry: SnakeGeometry): FloatArray {
    val board = history.board
    val last = IntArray(board.columns * board.rows) { -1 }
    val visits = history.visits
    var windows: ArrayList<Pair<Float, Float>>? = null
    fun cell(x: Double, y: Double) = floor(y).toInt().mod(board.rows) * board.columns +
        floor(x).toInt().mod(board.columns)
    fun cross(earlier: Int, upper: Double) {
        val low = (distanceAt(geometry, visits[earlier].ordinal.toDouble()) + .7).toFloat()
        val high = (upper - 2.05).toFloat()
        (windows ?: ArrayList<Pair<Float, Float>>().also { windows = it }).add(low to max(low, high))
    }
    for (index in visits.indices) {
        val visit = visits[index]
        if (visit.ordinal < history.tailOrdinal) continue
        val at = cell(visit.point.x, visit.point.y)
        if (last[at] >= 0) cross(last[at], distanceAt(geometry, visit.ordinal.toDouble()))
        last[at] = index
    }
    if (move != null && !move.hitsBody) {
        // The head on its way: it gets there one cell on.
        val head = visits.last()
        val at = cell(head.point.x + move.direction.dx, head.point.y + move.direction.dy)
        if (last[at] >= 0) cross(last[at], distanceAt(geometry, head.ordinal.toDouble()) + 1)
    }
    val found = windows ?: return NO_CUTS
    found.sortBy { it.second }
    val cuts = ArrayList<Float>()
    for ((low, high) in found) if (cuts.isEmpty() || cuts.last() < low) cuts.add(high)
    return cuts.toFloatArray()
}

private val NO_CUTS = FloatArray(0)

private fun distanceAt(geometry: SnakeGeometry, ordinal: Double): Double {
    val samples = geometry.samples
    var low = 0
    var high = samples.size - 1
    while (low + 1 < high) {
        val middle = (low + high) / 2
        if (samples[middle].ordinal < ordinal) low = middle else high = middle
    }
    val a = samples[low]
    val b = samples[high]
    if (b.ordinal <= a.ordinal) return a.distance
    return a.distance + (b.distance - a.distance) * ((ordinal - a.ordinal) / (b.ordinal - a.ordinal)).coerceIn(0.0, 1.0)
}
