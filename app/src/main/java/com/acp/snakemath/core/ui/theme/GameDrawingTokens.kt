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
    const val ORANGE = 0xFFF28A1B.toInt()
    const val ORANGE_HIGHLIGHT = 0xFFFFC05C.toInt()
    const val ORANGE_DOT = 0xFFC9650C.toInt()
    const val GUAVA_SKIN = 0xFFC5DC5A.toInt()
    const val GUAVA_FLESH = 0xFFF58A94.toInt()
    const val GUAVA_CORE = 0xFFFBC3BE.toInt()
    const val GUAVA_SEED = 0xFFFFF4D3.toInt()
    /** The MDAS answer fruits are drawn this much larger than Classic's apple. */
    const val ANSWER_FRUIT_SCALE = 1.15f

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
