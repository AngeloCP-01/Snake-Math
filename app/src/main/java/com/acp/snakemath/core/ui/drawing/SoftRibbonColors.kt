package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.ui.theme.GameDrawingTokens as Tokens
import kotlin.math.roundToInt

/** Texels in each fading edge. */
internal const val SOFT_TEXELS = 32

/**
 * One row of texture across the body: a fading edge, the ribbons, the other fading edge. The edge texels
 * repeat what the outline drawing leaves on screen. Its base path is anti-aliased and its shading triangles
 * are not, so an edge pixel whose centre is outside the body (coverage `a` under one half) gets only the base
 * color at `a`. One whose centre is inside gets `background (1-a)² + base a (1-a) + ribbon a`. Not
 * premultiplied.
 */
internal fun softRibbonColors(ribbons: IntArray = Tokens.ribbonColors, base: Int = Tokens.SNAKE_BASE): IntArray =
    softRow({ ribbons[it] }, ribbons.first(), ribbons.last()) { ribbon, coverage ->
        if (coverage < .5) return@softRow argb(coverage, base)
        fun channel(shift: Int) = (((ribbon shr shift and 255) +
            (base shr shift and 255) * (1 - coverage)) / (2 - coverage)).roundToInt() shl shift
        argb(1 - (1 - coverage) * (1 - coverage), channel(16) or channel(8) or channel(0))
    }

/** The same row for the shadow: solid, fading to nothing by plain coverage. The layer gives the strength. */
internal fun softShadowColors(): IntArray {
    val rgb = Tokens.SNAKE_SHADOW and 0xFFFFFF
    return softRow({ (0xFF shl 24) or rgb }, 0, 0) { _, coverage -> argb(coverage, rgb) }
}

private fun argb(alpha: Double, rgb: Int) = ((255 * alpha).roundToInt() shl 24) or (rgb and 0xFFFFFF)

private inline fun softRow(middle: (Int) -> Int, first: Int, last: Int,
    edge: (ribbon: Int, coverage: Double) -> Int): IntArray {
    val colors = IntArray(SOFT_TEXELS * 2 + Tokens.RIBBONS)
    for (ribbon in 0 until Tokens.RIBBONS) colors[SOFT_TEXELS + ribbon] = middle(ribbon)
    for (i in 0 until SOFT_TEXELS) {
        val coverage = (i + .5) / SOFT_TEXELS
        colors[i] = edge(first, coverage)
        colors[colors.lastIndex - i] = edge(last, coverage)
    }
    return colors
}
