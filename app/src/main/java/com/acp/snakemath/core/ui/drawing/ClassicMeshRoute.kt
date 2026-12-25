package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.Direction
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/** Retains committed samples through the last stable tangent. Only the head bend changes with travel. */
internal class ClassicMeshRoute(private val pose: SnakeRenderPose) {
    private val stationary = buildSnakeGeometry(pose, 0f)
    private val visits = pose.history.visits
    private val head = visits.last()
    private val fixedCount = (stationary.samples.size - 2).coerceAtLeast(0)
    private val tailIndex = visits.indexOfFirst { it.ordinal == pose.history.tailOrdinal }
    private val tail = visits[tailIndex]
    private val nextTail = visits.getOrNull(tailIndex + 1)?.point ?: tail.point
    private val plan = pose.plannedMove
    private val oldAngle = angle(pose.committedHeading)
    private val newAngle = plan?.let { angle(it.direction) } ?: oldAngle
    private val angleDelta = atan2(sin(newAngle - oldAngle), cos(newAngle - oldAngle))
    private val fixedBounds = bounds(stationary.samples, 0, fixedCount)
    private val stationaryBounds = bounds(stationary.samples, 0, stationary.samples.size)

    fun at(fraction: Float): SnakeGeometry {
        val phase = if (fraction.isNaN()) 0.0 else fraction.coerceIn(0f, 1f).toDouble()
        val facing = if (pose.firstInterval) newAngle else oldAngle + angleDelta * min(1.0, phase / .35)
        if (phase == 0.0 || plan == null || plan.hitsBody) {
            return SnakeGeometry.fromOwnedSamples(stationary.samples, stationary.tailDistance, facing)
        }
        val samples = movingSamples(phase, plan.direction)
        val tailDistance = projectTail(samples, if (plan.grows) 0.0 else phase)
        return SnakeGeometry.fromOwnedSamples(samples, tailDistance, facing)
    }

    fun bounds(geometry: SnakeGeometry): BoardRect {
        if (geometry.samples === stationary.samples) return stationaryBounds
        val moving = bounds(geometry.samples, fixedCount, geometry.samples.size)
        return BoardRect(
            minOf(fixedBounds.left, moving.left), minOf(fixedBounds.top, moving.top),
            maxOf(fixedBounds.right, moving.right), maxOf(fixedBounds.bottom, moving.bottom),
        )
    }

    private fun movingSamples(travel: Double, direction: Direction): List<RouteSample> {
        val fixed = stationary.samples
        val points = ArrayList<Pair<RoutePoint, Double>>(13)
        val focus = head.point
        val target = RoutePoint(focus.x + direction.dx * travel, focus.y + direction.dy * travel)
        fun add(point: RoutePoint, ordinal: Double) {
            val previous = points.lastOrNull()?.first ?: fixed.getOrNull(fixedCount - 1)?.point
            if (previous == null || distance(previous, point) > 1e-9) points.add(point to ordinal)
        }
        if (fixed.size > 1) {
            val previous = fixed[fixed.lastIndex - 1]
            add(previous.point, previous.ordinal)
            val before = visits[visits.lastIndex - 1].point
            val incoming = distance(before, focus)
            val outgoing = distance(focus, target)
            val radius = min(.36, min(incoming * .45, outgoing * .45))
            val a = lerp(focus, before, radius / incoming)
            val b = lerp(focus, target, radius / outgoing)
            add(a, head.ordinal - radius)
            for (step in 1..10) {
                val t = step / 10.0
                val u = 1 - t
                add(RoutePoint(
                    u * u * a.x + 2 * u * t * focus.x + t * t * b.x,
                    u * u * a.y + 2 * u * t * focus.y + t * t * b.y,
                ), head.ordinal - radius + 2 * radius * t)
            }
        } else {
            add(focus, head.ordinal.toDouble())
        }
        add(target, head.ordinal + travel)
        var previousSample = fixed.getOrNull(fixedCount - 1)
        val suffix = points.mapIndexed { index, (point, ordinal) ->
            val previous = previousSample?.point ?: point
            val next = points.getOrNull(index + 1)?.first ?: point
            val tangent = if (previous == next) oldAngle else atan2(next.y - previous.y, next.x - previous.x)
            val distance = (previousSample?.distance ?: 0.0) + distance(previous, point)
            RouteSample(point, tangent, distance, ordinal).also { previousSample = it }
        }
        return object : AbstractList<RouteSample>() {
            override val size = fixedCount + suffix.size
            override fun get(index: Int) = if (index < fixedCount) fixed[index] else suffix[index - fixedCount]
        }
    }

    private fun projectTail(samples: List<RouteSample>, travel: Double): Double {
        val desired = tail.ordinal + travel
        val target = lerp(tail.point, nextTail, travel)
        var low = 1
        var high = samples.size
        while (low < high) {
            val mid = (low + high) / 2
            if (samples[mid].ordinal < desired - .45) low = mid + 1 else high = mid
        }
        var nearest = Double.POSITIVE_INFINITY
        var projectedDistance = 0.0
        for (index in low until samples.size) {
            val a = samples[index - 1]
            if (a.ordinal > desired + .45) break
            val b = samples[index]
            val dx = b.point.x - a.point.x
            val dy = b.point.y - a.point.y
            val t = (((target.x - a.point.x) * dx + (target.y - a.point.y) * dy) /
                (dx * dx + dy * dy)).coerceIn(0.0, 1.0)
            val deviation = distance(lerp(a.point, b.point, t), target)
            if (deviation < nearest) {
                nearest = deviation
                projectedDistance = a.distance + (b.distance - a.distance) * t
            }
        }
        return projectedDistance
    }

    private fun bounds(samples: List<RouteSample>, start: Int, end: Int): BoardRect {
        var left = Double.POSITIVE_INFINITY
        var top = Double.POSITIVE_INFINITY
        var right = Double.NEGATIVE_INFINITY
        var bottom = Double.NEGATIVE_INFINITY
        for (index in start until end) {
            val point = samples[index].point
            left = minOf(left, point.x)
            top = minOf(top, point.y)
            right = maxOf(right, point.x)
            bottom = maxOf(bottom, point.y)
        }
        return BoardRect(left, top, right, bottom)
    }

    private fun angle(direction: Direction) = atan2(direction.dy.toDouble(), direction.dx.toDouble())
    private fun distance(a: RoutePoint, b: RoutePoint) = hypot(b.x - a.x, b.y - a.y)
    private fun lerp(a: RoutePoint, b: RoutePoint, t: Double) =
        RoutePoint(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
}
