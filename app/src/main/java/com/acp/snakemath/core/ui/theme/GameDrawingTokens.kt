package com.acp.snakemath.core.ui.theme

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

/** Cell-relative illustration values; frame/grid dimensions remain density-based. */
object GameDrawingTokens {
    const val BODY_WIDTH = .70
    const val HEAD_HEIGHT = 1.1
    const val HEAD_ANCHOR = .59
    const val TAPER_LENGTH = 1.5
    const val SAMPLE_STEP = .04
    const val RIBBONS = 28
    const val SHADOW_OFFSET = .08
    const val SNAKE_BASE = 0xFF8ABA16.toInt()
    const val SPOT = 0xFF72A71A.toInt()
    const val DARK_SPOT = 0xFF649A16.toInt()
    const val SNAKE_SHADOW = 0x66071611
    const val APPLE = 0xFFD83D26.toInt()
    const val APPLE_HIGHLIGHT = 0xFFF17D54.toInt()
    const val APPLE_LEAF = 0xFF749B36.toInt()
    const val APPLE_SHADOW = 0x66092019
    const val APPLE_LABEL = 0xFFFFF4D3.toInt()
    const val APPLE_LABEL_OUTLINE = 0xFF9A271E.toInt()
    /** An apple with a label is drawn this much larger. Text size and width are per 50-unit cell. */
    const val LABELLED_APPLE_SCALE = 1.15f
    const val APPLE_LABEL_SIZE = 30f
    const val APPLE_LABEL_MAX_WIDTH = 34f

    val ribbonColors: IntArray = IntArray(RIBBONS) { k ->
        val t = -1 + (k + .5) * 2 / RIBBONS
        val volume = max(0.0, 1 - t * t).pow(.6)
        val light = max(0.0, 1 - abs(t + .27) / 1.15)
        val red = (115 + 39 * volume + 9 * light).roundToInt()
        val green = (157 + 46 * volume + 7 * light).roundToInt()
        val blue = (13 + 9 * volume).roundToInt()
        (0xFF shl 24) or (red shl 16) or (green shl 8) or blue
    }
}
