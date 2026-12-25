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
    const val COIN_EDGE = 0xFFC98A12.toInt()
    const val COIN_FACE = 0xFFF7D548.toInt()
    const val COIN_RIM = 0xFFDCA41E.toInt()
    const val COIN_SHINE = 0xFFFFF1A8.toInt()
    const val COIN_SHADOW = 0x40000000
    /** The gold coin's time ring, in cells. */
    const val COIN_RING_RADIUS = .52f
    const val COIN_RING_WIDTH = .07f
    /** The deeper shadow that gives a fruit its weight, on every board. */
    const val FRUIT_SHADOW = 0x6B06140C
    /** The lower jaw, outermost first: outline, lip, inside and tongue. */
    val jaw = intArrayOf(0xFF35520A.toInt(), 0xFFE9D65C.toInt(), 0xFF7C1024.toInt(), 0xFFE8505C.toInt())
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

/** The GRASS board, from the GRASS preview (DD-062). The other boards' colours are in [BoardTokens]. */
object GrassTokens {
    /** The frame belongs to the board's look; the pictures on other screens keep theirs. */
    const val FRAME = 0xFF8BD450.toInt()
    const val FRAME_HIGHLIGHT = 0xFF9EDD68.toInt()
    const val GROUND = 0xFF27863A.toInt()
    /** Soft patches of light and shade on the ground. */
    val blots = intArrayOf(0x9938A046.toInt(), 0x991D7031.toInt())
    val blades = intArrayOf(0xFF33993F.toInt(), 0xFF3BA244.toInt(), 0xFF47AF49.toInt(), 0xFF56BC4F.toInt(),
        0xFF2C8F3C.toInt())
    /** A flattened blade catches the light. */
    const val PRESSED = 0xFF8AD46A.toInt()
    /** Without alpha, which is [TRAIL_ALPHA] where the trail is fresh. */
    const val TRAIL = 0x0F5122
    const val TRAIL_ALPHA = .6f
    const val TRAIL_HALF_WIDTH = .33f
    /** The hollow a fruit presses into the ground. */
    const val HOLLOW = 0x990F5122.toInt()
    const val STEM = 0xFF4FAF4A.toInt()
    val petals = intArrayOf(0xFFFFFFFF.toInt(), 0xFFFFE27A.toInt(), 0xFFF3C6E6.toInt())
    const val FLOWER_HEART = 0xFFF2A81D.toInt()
}

/** The five bought snakes, from the shop design's SKINS. Their order here is the shop's. */
object SkinTokens {
    /** [shades] run from the body's edge to its middle. */
    class Body(val shades: IntArray, val line: Int) {
        val base get() = shades[1]
    }

    /** How far from the middle, from 0 to 1, each of the four shades is at its fullest. */
    val stops = floatArrayOf(.93f, .74f, .48f, .17f)
    val berry = Body(intArrayOf(0xFF1C58A0.toInt(), 0xFF2A71C2.toInt(), 0xFF3987DB.toInt(), 0xFF4F9DEC.toInt()),
        0xFF0D2F5C.toInt())
    val tiger = Body(intArrayOf(0xFFC7650C.toInt(), 0xFFE07A15.toInt(), 0xFFF08F25.toInt(), 0xFFFAA540.toInt()),
        0xFF4A2204.toInt())
    val lolly = Body(intArrayOf(0xFFD2457D.toInt(), 0xFFE65B93.toInt(), 0xFFF272A7.toInt(), 0xFFF98DBB.toInt()),
        0xFF6E1B3E.toInt())
    val coral = Body(intArrayOf(0xFFA01C22.toInt(), 0xFFBE282B.toInt(), 0xFFD63A36.toInt(), 0xFFE34E46.toInt()),
        0xFF3C0709.toInt())
    val galaxy = Body(intArrayOf(0xFF2A1760.toInt(), 0xFF38217C.toInt(), 0xFF472C97.toInt(), 0xFF5838B0.toInt()),
        0xFF120833.toInt())
    const val BERRY_LIGHT = 0xFFBFE3FF.toInt()
    const val BERRY_DARK = 0xFF1C58A0.toInt()
    const val TIGER_STRIPE = 0xFF3B1D08.toInt()
    const val LOLLY_STRIPE = 0xFFFFF3F8.toInt()
    const val CORAL_GOLD = 0xFFF7D548.toInt()
    const val CORAL_DARK = 0xFF1D1414.toInt()
    const val STAR_WHITE = 0xFFFFFFFF.toInt()
    const val STAR_GOLD = 0xFFFFE27A.toInt()
    const val CLOUD_PINK = 0x73E96ACD
    const val CLOUD_BLUE = 0x6B52C4F0
    /** Paints over the head picture's own spots, before its colour is changed. */
    const val HEAD_SPOT_COVER = 0xFFA6DA12.toInt()
    const val HEAD_STAR = 0xFFFFE9A0.toInt()
}
