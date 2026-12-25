package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.ui.theme.GameDrawingTokens as Tokens
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class SoftRibbonColorsTest {
    /**
     * What the outline drawing leaves on screen. Its base path is anti-aliased. Its shading triangles are not,
     * so they only reach a pixel whose centre is inside the body, which is a coverage of one half or more.
     */
    @Test fun bodyEdgeBlendsLikeTheOldOutline() {
        val colors = softRibbonColors()
        assertEquals(SOFT_TEXELS * 2 + Tokens.RIBBONS, colors.size)
        assertArrayEquals(Tokens.ribbonColors, colors.copyOfRange(SOFT_TEXELS, SOFT_TEXELS + Tokens.RIBBONS))
        val background = 0xFF023E21.toInt()
        forEachEdgeTexel { texel, coverage, ribbon ->
            val alpha = (colors[texel] ushr 24) / 255.0
            for (shift in listOf(16, 8, 0)) {
                val blend = channel(background, shift) * (1 - alpha) + channel(colors[texel], shift) * alpha
                val base = channel(background, shift) * (1 - coverage) + channel(Tokens.SNAKE_BASE, shift) * coverage
                val outline = if (coverage < .5) base
                else base * (1 - coverage) + channel(ribbon, shift) * coverage
                assertTrue("texel $texel shift $shift: $blend for $outline", abs(blend - outline) <= 2)
            }
        }
    }

    @Test fun shadowEdgeIsPlainCoverage() {
        val colors = softShadowColors()
        assertEquals(SOFT_TEXELS * 2 + Tokens.RIBBONS, colors.size)
        assertTrue(colors.all { it and 0xFFFFFF == 0x071611 })
        for (texel in SOFT_TEXELS until SOFT_TEXELS + Tokens.RIBBONS) assertEquals(255, colors[texel] ushr 24)
        forEachEdgeTexel { texel, coverage, _ ->
            assertTrue("texel $texel", abs((colors[texel] ushr 24) - 255 * coverage) <= 1)
        }
    }

    /** Both fading edges, outermost texel first on the left and last on the right. */
    private fun forEachEdgeTexel(check: (Int, Double, Int) -> Unit) {
        for (i in 0 until SOFT_TEXELS) {
            val coverage = (i + .5) / SOFT_TEXELS
            check(i, coverage, Tokens.ribbonColors.first())
            check(SOFT_TEXELS * 2 + Tokens.RIBBONS - 1 - i, coverage, Tokens.ribbonColors.last())
        }
    }

    private fun channel(color: Int, shift: Int) = color shr shift and 255
}
