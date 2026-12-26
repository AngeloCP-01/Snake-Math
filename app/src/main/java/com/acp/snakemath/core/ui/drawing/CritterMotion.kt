package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.BoardSize
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

internal const val CRITTER_STEP_MS = 171
private const val MOVE_MS = 2 * CRITTER_STEP_MS
private const val CYCLE_MS = 2 * MOVE_MS
private const val TAU = 2 * PI
private const val EDGE_PAD = .005f
private const val ANCHOR_LIMIT = .299f
private const val SHADOW_WIDTH = .34f
private const val SHADOW_HEIGHT = .075f

internal fun critterEase(value: Float): Float {
    val t = value.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

internal class CritterBox(val left: Float, val top: Float, val right: Float, val bottom: Float)

/** Times are in the design's units, with one game tick equal to 171 design milliseconds. */
internal class CritterMotion(
    val poseCount: Int,
    val box: CritterBox,
    private val starts: IntArray? = null,
    private val idle: IntArray = intArrayOf(),
    private val gait: Int = 0,
    private val strides: Int = 0,
    private val wingMs: Int = 0,
    val clearance: Array<CritterBox> = arrayOf(box),
) {
    val jumps = starts != null

    fun poseAt(phase: Float, travel: Float, blink: Boolean): Int {
        if (wingMs > 0) return ((phase % wingMs) / wingMs * poseCount).toInt()
        if (phase < MOVE_MS) {
            return starts?.indexOfLast { phase >= it } ?: (travel * strides * gait).roundToInt() % gait
        }
        val rest = phase - MOVE_MS
        if (blink && rest >= 194f && rest < 238f) return 11
        return idle[(rest / MOVE_MS * idle.size).toInt().coerceAtMost(idle.lastIndex)]
    }
}

/** One reusable sample for the ground sprite, shadow and swallowed sprite. */
internal class CritterFrame(
    private val critter: ClassicCritter,
    private val board: BoardSize,
) {
    private val motion = critter.motion
    private val pivot = critter.shadowOffset
    private val minGroundY = when (critter) {
        ClassicCritter.CRICKET -> .66f
        ClassicCritter.FROG, ClassicCritter.FIREFLY -> .72f
        else -> .5f
    }

    var pose = 0
        private set
    var spriteScale = 1f
        private set
    var x = 0f
        private set
    var groundY = 0f
        private set
    val y get() = groundY - lift
    var lift = 0f
        private set
    var tilt = 0f
        private set
    var squat = 0f
        private set
    val wide get() = 1f + squat * .54f
    val tall get() = 1f - squat
    var left = 0f
        private set
    var right = 0f
        private set
    var top = 0f
        private set
    var bottom = 0f
        private set
    val shadowY get() = groundY + pivot
    val shadowWidth get() = (SHADOW_WIDTH - lift * .12f) * critter.scale
    val shadowHeight get() = (SHADOW_HEIGHT - lift * .025f) * critter.scale
    val shadowAlpha get() = .38f - lift * .22f

    fun set(hop: ClassicCricketHop, fraction: Float) {
        val t = if (fraction.isNaN()) 0f else fraction.coerceIn(0f, 1f)
        val phase = hop.cycleTime(t) % CYCLE_MS
        val u = (phase / MOVE_MS).coerceAtMost(1f)
        pose = motion.poseAt(phase, critterEase(u), critter == ClassicCritter.FROG && hop.blink)
        presentation(hop, phase, u)
        bounds(hop.facingRight)

        val centerX = hop.xAt(t) + .5f
        val centerY = hop.yAt(t) + .5f
        val below = maxOf(bottom, pivot + SHADOW_HEIGHT * critter.scale)
        groundY = centerY.coerceIn(maxOf(minGroundY, EDGE_PAD - top), board.rows - below - EDGE_PAD)
            .coerceIn(centerY - ANCHOR_LIMIT, centerY + ANCHOR_LIMIT)
        if (critter == ClassicCritter.FIREFLY) {
            lift *= ((groundY + top - EDGE_PAD) / .594f).coerceIn(0f, 1f)
        }

        // The rounded frame can cover tips. Only the straight grid edges constrain placement.
        val shiftY = groundY - centerY
        val shiftX = sqrt((ANCHOR_LIMIT * ANCHOR_LIMIT - shiftY * shiftY).coerceAtLeast(0f))
        val reach = maxOf(-left, right)
        val sideRoom = minOf(board.columns * .5f, minOf(centerX, board.columns - centerX) + shiftX) - EDGE_PAD
        val verticalScale = minOf((y - EDGE_PAD) / -top, (board.rows - y - EDGE_PAD) / bottom)
        spriteScale = minOf(1f, sideRoom / reach, verticalScale)
        left *= spriteScale
        right *= spriteScale
        top *= spriteScale
        bottom *= spriteScale
        val inset = maxOf(reach * spriteScale, shadowWidth) + EDGE_PAD
        x = centerX.coerceIn(inset, board.columns - inset).coerceIn(centerX - shiftX, centerX + shiftX)
    }

    private fun presentation(hop: ClassicCricketHop, phase: Float, u: Float) {
        squat = 0f
        when {
            critter == ClassicCritter.FIREFLY -> {
                val envelope = halfWave(u).pow(2)
                lift = .42f + .044f * sin((phase / CYCLE_MS * 2 + hop.bobOffset) * TAU).toFloat() + .13f * envelope
                tilt = envelope * (8f + hop.dy * 7f)
            }
            motion.jumps -> {
                val jump = halfWave((phase - 37f) / (MOVE_MS - 58))
                lift = jumpHeight(hop) * jump.pow(1.18f)
                val turn = ((phase - 37f) / 284f).coerceIn(0f, 1f)
                val degrees = if (critter == ClassicCritter.FROG) 14f else 19f
                tilt = if (turn == 0f || turn == 1f) 0f else -sin(TAU * turn).toFloat() * degrees
                squat = .16f * halfWave(phase / 67f) + .18f * halfWave((phase - 285f) / 57f)
            }
            else -> {
                val angle = Math.toDegrees(atan2(hop.dy.toDouble(), abs(hop.dx).toDouble())).toFloat()
                lift = 0f
                tilt = if (u == 0f || u == 1f) 0f else
                    angle.coerceIn(-25f, 25f) * critterEase(u / .22f) * critterEase((1f - u) / .21f)
            }
        }
    }

    // These caps fit the whole arc, including the upward reach as the sprite tips on descent.
    private fun jumpHeight(hop: ClassicCricketHop): Float = if (critter == ClassicCritter.FROG) {
        when {
            hop.startsAtTop && hop.endsAtTop -> .195f
            hop.startsAtTop -> .34f
            hop.endsAtTop -> .20f
            else -> .66f
        }
    } else {
        when {
            hop.startsAtTop && hop.endsAtTop -> CRICKET_SPRITE_ORIGIN_Y
            hop.startsAtTop -> .59f
            hop.endsAtTop -> .45f
            else -> .62f
        }
    }

    private fun halfWave(t: Float) = if (t <= 0f || t >= 1f) 0f else sin(PI * t).toFloat()

    private fun bounds(facingRight: Boolean) {
        val radians = tilt * (PI / 180)
        val cosine = cos(radians).toFloat()
        val sine = sin(radians).toFloat()
        val face = if (facingRight) 1f else -1f
        left = Float.POSITIVE_INFINITY
        right = Float.NEGATIVE_INFINITY
        top = Float.POSITIVE_INFINITY
        bottom = Float.NEGATIVE_INFINITY
        for (box in motion.clearance) {
            val centerX = (box.left + box.right) * .5f * wide
            val centerY = ((box.top + box.bottom) * .5f - pivot) * tall
            val halfWidth = (box.right - box.left) * .5f * wide
            val halfHeight = (box.bottom - box.top) * .5f * tall
            val midX = face * (centerX * cosine - centerY * sine)
            val midY = pivot + centerX * sine + centerY * cosine
            val reachX = halfWidth * abs(cosine) + halfHeight * abs(sine)
            val reachY = halfWidth * abs(sine) + halfHeight * abs(cosine)
            left = minOf(left, midX - reachX)
            right = maxOf(right, midX + reachX)
            top = minOf(top, midY - reachY)
            bottom = maxOf(bottom, midY + reachY)
        }
    }
}
