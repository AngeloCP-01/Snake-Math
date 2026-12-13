package com.acp.snakemath.core.ui.drawing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import com.acp.snakemath.core.model.BoardSize
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

internal val LocalShadingDrawObserver =
    staticCompositionLocalOf<((copies: Int, fixed: Int, moving: Int) -> Unit)?> { null }

@Composable
internal fun shadingDrawObserver() = LocalShadingDrawObserver.current

internal fun createShadingVisibility(options: ClassicRendererOptions, middle: List<BodySection>, probe: BoardProbe?) =
    if (options.cullShading || probe != null) ShadingVisibility(middle, probe, options.cullShading) else null

internal fun shadingBounds(sections: List<BodySection>): BoardRect? {
    if (sections.isEmpty()) return null
    var left = Double.POSITIVE_INFINITY
    var top = Double.POSITIVE_INFINITY
    var right = Double.NEGATIVE_INFINITY
    var bottom = Double.NEGATIVE_INFINITY
    for ((point, normal, radius) in sections) {
        if (!point.x.isFinite() || !point.y.isFinite() || !radius.isFinite() ||
            !normal.x.isFinite() || !normal.y.isFinite()) return null
        val extent = abs(radius) * 1.006 * maxOf(1.0, abs(normal.x), abs(normal.y))
        left = min(left, point.x - extent)
        top = min(top, point.y - extent)
        right = max(right, point.x + extent)
        bottom = max(bottom, point.y + extent)
    }
    // Every ribbon segment is straight, so bounding its vertices encloses it.
    return BoardRect(left, top, right, bottom)
}

internal fun mayTouchBoard(bounds: BoardRect?, translation: RoutePoint, board: BoardSize, cellPx: Double): Boolean {
    bounds ?: return true
    val scale = cellPx.toFloat()
    if (!scale.isFinite() || scale < java.lang.Float.MIN_NORMAL) return true
    fun separated(low: Double, high: Double, offset: Double, cells: Int): Boolean? {
        if (low > high) return null
        val shifted = offset.toFloat().toDouble()
        val magnitude = maxOf(abs(low), abs(high), abs(offset), cells.toDouble()).toFloat()
        val pixelMagnitude = magnitude * scale
        if (!magnitude.isFinite() || !pixelMagnitude.isFinite()) return null
        // Budget rounding of the vertex arithmetic and Canvas matrix, including translation cancellation.
        val roundingPx = 16 * (Math.ulp(magnitude).toDouble() * scale + Math.ulp(pixelMagnitude))
        if (roundingPx >= 1.0) return null
        val pad = (1.01 + roundingPx) / scale
        return low + shifted > cells + pad || high + shifted < -pad
    }
    val x = separated(bounds.left, bounds.right, translation.x, board.columns) ?: return true
    val y = separated(bounds.top, bounds.bottom, translation.y, board.rows) ?: return true
    return !x && !y
}

internal class ShadingVisibility(
    middle: List<BodySection>, private val probe: BoardProbe? = null, private val cull: Boolean = true,
) {
    private class Group(sections: List<BodySection>) {
        private val hasSections = sections.isNotEmpty()
        val bounds = shadingBounds(sections)

        fun mayTouch(translation: RoutePoint, board: BoardSize, cellPx: Double) =
            hasSections && mayTouchBoard(bounds, translation, board, cellPx)
    }

    private val fixed = Group(middle)
    private var head = Group(emptyList())
    private var tail = Group(emptyList())

    fun prepare(head: List<BodySection>, tail: List<BodySection>) {
        this.head = Group(head)
        this.tail = Group(tail)
    }

    fun groups(translation: RoutePoint, board: BoardSize, cellPx: Double): Int {
        val fixedGroup = if (fixed.mayTouch(translation, board, cellPx)) 1 else 0
        val movingGroup = if (head.mayTouch(translation, board, cellPx) ||
            tail.mayTouch(translation, board, cellPx)) 2 else 0
        val mask = fixedGroup or movingGroup
        // Skipping both groups on a translated copy changed a Vivo seam pixel (DD-029).
        val original = when {
            !cull -> 3
            mask == 0 -> 2
            else -> mask
        }
        return probe?.decide(translation, original, cellPx, BandBounds(fixed.bounds, head.bounds, tail.bounds))
            ?: original
    }
}
