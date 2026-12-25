package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.Direction
import kotlin.math.*

data class RouteSample(val point: RoutePoint, val tangentRadians: Double, val distance: Double, val ordinal: Double)
class SnakeGeometry private constructor(val samples: List<RouteSample>, val tailDistance: Double,
    val headDistance: Double, val headAngleRadians: Double, @Suppress("UNUSED_PARAMETER") owned: Boolean) {
    constructor(samples: List<RouteSample>, tailDistance: Double, headDistance: Double, headAngleRadians: Double) :
        this(samples.toList(), tailDistance, headDistance, headAngleRadians, true)

    companion object {
        /** The renderer owns an immutable view over its retained samples and frame-local suffix. */
        internal fun fromOwnedSamples(samples: List<RouteSample>, tailDistance: Double, headAngleRadians: Double) =
            SnakeGeometry(samples, tailDistance, samples.last().distance, headAngleRadians, true)
    }
}

private fun angle(direction: Direction) = atan2(direction.dy.toDouble(), direction.dx.toDouble())
private fun lerp(a: RoutePoint, b: RoutePoint, t: Double) = RoutePoint(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
private fun length(a: RoutePoint, b: RoutePoint) = hypot(b.x - a.x, b.y - a.y)

/** A rounded *visited* route. Ordinals disambiguate crossings when projecting the tail. */
fun buildSnakeGeometry(pose: SnakeRenderPose, fraction: Float): SnakeGeometry {
    val phase = if (fraction.isNaN()) 0.0 else fraction.coerceIn(0f, 1f).toDouble()
    val plan = pose.plannedMove
    val travel = if (plan == null || plan.hitsBody) 0.0 else phase
    val raw = pose.history.visits.map { it.point to it.ordinal.toDouble() }.toMutableList()
    if (travel > 0 && plan != null) {
        val head = raw.last()
        raw.add(RoutePoint(head.first.x + plan.direction.dx * travel,
            head.first.y + plan.direction.dy * travel) to head.second + travel)
    }
    val rounded = mutableListOf<Pair<RoutePoint, Double>>()
    fun add(point: RoutePoint, ordinal: Double) {
        if (rounded.isEmpty() || length(rounded.last().first, point) > 1e-9) rounded.add(point to ordinal)
    }
    add(raw.first().first, raw.first().second)
    for (i in 1 until raw.lastIndex) {
        val (v, ordinal) = raw[i]
        val before = raw[i - 1].first
        val after = raw[i + 1].first
        val incoming = length(before, v)
        val outgoing = length(v, after)
        val radius = min(.36, min(incoming * .45, outgoing * .45))
        val a = lerp(v, before, radius / incoming)
        val b = lerp(v, after, radius / outgoing)
        add(a, ordinal - radius)
        for (j in 1..10) {
            val t = j / 10.0
            val u = 1 - t
            add(RoutePoint(u * u * a.x + 2 * u * t * v.x + t * t * b.x,
                u * u * a.y + 2 * u * t * v.y + t * t * b.y), ordinal - radius + 2 * radius * t)
        }
    }
    if (raw.size > 1) add(raw.last().first, raw.last().second)
    var distance = 0.0
    val samples = rounded.mapIndexed { i, (point, ordinal) ->
        if (i > 0) distance += length(rounded[i - 1].first, point)
        val previous = rounded[if (i > 0) i - 1 else i].first
        val next = rounded[if (i < rounded.lastIndex) i + 1 else i].first
        RouteSample(point, if (previous == next) angle(pose.committedHeading)
            else atan2(next.y - previous.y, next.x - previous.x), distance, ordinal)
    }
    val tailOrdinal = pose.history.tailOrdinal.toDouble()
    val tailMove = if (plan?.grows == false) travel else 0.0
    val tailIndex = pose.history.visits.indexOfFirst { it.ordinal == pose.history.tailOrdinal }
    val tail = pose.history.visits[tailIndex].point
    val nextTail = pose.history.visits.getOrNull(tailIndex + 1)?.point ?: tail
    val target = lerp(tail, nextTail, tailMove)
    var nearest = Double.POSITIVE_INFINITY
    var tailDistance = 0.0
    for (i in 1 until samples.size) {
        val a = samples[i - 1]
        val b = samples[i]
        // Only this visit's local interval can own the tail, even when positions repeat.
        val desired = tailOrdinal + tailMove
        if (b.ordinal < desired - .45 || a.ordinal > desired + .45) continue
        val dx = b.point.x - a.point.x
        val dy = b.point.y - a.point.y
        val t = (((target.x - a.point.x) * dx + (target.y - a.point.y) * dy) /
            (dx * dx + dy * dy)).coerceIn(0.0, 1.0)
        val projected = lerp(a.point, b.point, t)
        val deviation = length(projected, target)
        if (deviation < nearest) {
            nearest = deviation
            tailDistance = a.distance + (b.distance - a.distance) * t
        }
    }
    val oldAngle = angle(pose.committedHeading)
    val newAngle = plan?.let { angle(it.direction) } ?: oldAngle
    val delta = atan2(sin(newAngle - oldAngle), cos(newAngle - oldAngle))
    val facing = if (pose.firstInterval) newAngle else oldAngle + delta * min(1.0, phase / .35)
    return SnakeGeometry(samples, tailDistance, samples.last().distance, facing)
}

/** Arc-length lookup shared by silhouette, local normals, spots and head attachment. */
fun sampleRoute(geometry: SnakeGeometry, distance: Double): RouteSample =
    withRouteSample(geometry, distance) { x, y, tangent, at, ordinal ->
        RouteSample(RoutePoint(x, y), tangent, at, ordinal)
    }

internal inline fun <T> withRouteSample(geometry: SnakeGeometry, distance: Double,
    sample: (x: Double, y: Double, tangent: Double, at: Double, ordinal: Double) -> T): T {
    val samples = geometry.samples
    if (samples.size == 1) {
        val first = samples.first()
        return sample(first.point.x, first.point.y, first.tangentRadians, first.distance, first.ordinal)
    }
    if (distance < 0) {
        val first = samples.first()
        return sample(first.point.x + cos(first.tangentRadians) * distance,
            first.point.y + sin(first.tangentRadians) * distance, first.tangentRadians, distance, first.ordinal)
    }
    val d = distance.coerceAtMost(geometry.headDistance)
    var low = 0
    var high = samples.lastIndex
    while (low + 1 < high) {
        val middle = (low + high) / 2
        if (samples[middle].distance < d) low = middle else high = middle
    }
    val a = samples[low]
    val b = samples[high]
    val t = ((d - a.distance) / (b.distance - a.distance)).coerceIn(0.0, 1.0)
    val dx = b.point.x - a.point.x
    val dy = b.point.y - a.point.y
    return sample(a.point.x + dx * t, a.point.y + dy * t, atan2(dy, dx), d, a.ordinal + (b.ordinal - a.ordinal) * t)
}

/** All board-period copies intersecting the rectangular grid, including distant lifted routes. */
fun wrapTranslations(bounds: BoardRect, board: BoardSize): List<RoutePoint> {
    val columns = board.columns.toDouble()
    val rows = board.rows.toDouble()
    val minX = floor(-bounds.right / columns).toInt() + 1
    val maxX = ceil((columns - bounds.left) / columns).toInt() - 1
    val minY = floor(-bounds.bottom / rows).toInt() + 1
    val maxY = ceil((rows - bounds.top) / rows).toInt() - 1
    return (minY..maxY).flatMap { y -> (minX..maxX).map { x -> RoutePoint(x * columns, y * rows) } }
}
