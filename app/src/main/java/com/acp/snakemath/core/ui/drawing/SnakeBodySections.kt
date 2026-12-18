package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.ui.theme.GameDrawingTokens as Tokens
import kotlin.math.*

internal data class BodySection(val point: RoutePoint, val normal: RoutePoint, val radius: Double, val distance: Double)
internal data class BodySectionsFrame(val tail: List<BodySection>, val middle: List<BodySection>, val head: List<BodySection>)

/** Pose-lifetime interior sampling. Only the moving ends need new sections during an interval. */
internal class SnakeBodySections(geometryAt: (Float) -> SnakeGeometry) {
    constructor(pose: SnakeRenderPose) : this({ buildSnakeGeometry(pose, it) })

    private val initial = geometryAt(0f)
    private val final = geometryAt(1f)
    private val fixedStart = max(initial.tailDistance, final.tailDistance) + Tokens.BODY_WIDTH
    // A rounded head corner reaches at most .36 cells backward; leave room for tangent probes.
    private val fixedEnd = min(initial.headDistance, final.headDistance) - .5
    val middle: List<BodySection> = if (fixedEnd > fixedStart + Tokens.SAMPLE_STEP)
        sections(initial, fixedStart, fixedEnd) else emptyList()

    fun at(geometry: SnakeGeometry): BodySectionsFrame {
        val start = geometry.tailDistance - Tokens.BODY_WIDTH * .5
        val end = geometry.headDistance - Tokens.BODY_WIDTH * .2
        if (middle.isEmpty()) return BodySectionsFrame(sections(geometry, start, end), middle, emptyList())
        // Small identical-material overlaps hide antialias edges where cached and moving paths meet.
        return BodySectionsFrame(sections(geometry, start, fixedStart + Tokens.SAMPLE_STEP), middle,
            sections(geometry, fixedEnd - Tokens.SAMPLE_STEP, end))
    }

    private fun sections(geometry: SnakeGeometry, start: Double, end: Double): List<BodySection> {
        if (end <= start) return emptyList()
        val fullStart = geometry.tailDistance - Tokens.BODY_WIDTH * .5
        val fullEnd = geometry.headDistance - Tokens.BODY_WIDTH * .2
        val intervals = max(12, ceil((end - start) / Tokens.SAMPLE_STEP).toInt())
        return List(intervals + 1) { i ->
            val distance = start + (end - start) * i / intervals
            val p = sampleRoute(geometry, distance)
            val a = sampleRoute(geometry, max(fullStart, distance - .02)).point
            val b = sampleRoute(geometry, min(fullEnd, distance + .02)).point
            val angle = atan2(b.y - a.y, b.x - a.x)
            val progress = ((distance - fullStart) / (Tokens.BODY_WIDTH * Tokens.TAPER_LENGTH)).coerceIn(0.0, 1.0)
            BodySection(p.point, RoutePoint(-sin(angle), cos(angle)),
                Tokens.BODY_WIDTH * .5 * sqrt(1 - (1 - progress).pow(2)), distance)
        }
    }
}
