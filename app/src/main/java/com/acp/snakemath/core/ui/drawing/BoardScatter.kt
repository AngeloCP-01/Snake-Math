package com.acp.snakemath.core.ui.drawing

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/**
 * The small lumps thrown up beside a trail. Where each lies comes from its cell alone, so they do not swim
 * or jump while the snake moves. Positions are from the middle of the cell, in cells.
 */
internal class Crumbs {
    var x = 0f
        private set
    var y = 0f
        private set
    var radius = 0f
        private set

    private val ribbon = FloatArray(RoutePiece.PIECE_POINTS * 4)

    /** Crumb [k] of [piece], beside its route, on alternate sides. */
    fun place(piece: RoutePiece, k: Int) {
        val seed = piece.column * 73856093 xor (piece.row * 19349663) xor (k * 83492791)
        radius = .05f + share(seed) * .05f
        piece.ribbon(.44f + share(seed + 1) * .1f, ribbon)
        val at = (k * 2 + share(seed + 2) * .9f) * 4
        val from = at.toInt() / 4 * 4
        val part = (at - from) / 4
        val side = if ((piece.column + piece.row + k) % 2 == 0) 0 else 2
        x = ribbon[from + side] + (ribbon[from + side + 4] - ribbon[from + side]) * part
        y = ribbon[from + side + 1] + (ribbon[from + side + 5] - ribbon[from + side + 1]) * part
    }

    /** A number from 0 to 1 that is always the same for [seed]. */
    private fun share(seed: Int): Float {
        var h = seed * -1640531535
        h = h xor (h ushr 15)
        h *= -2048144789
        return ((h ushr 8) and 0xFFFF) / 65535f
    }

    companion object {
        const val PER_CELL = 3
    }
}

/** How far a firefly's glow reaches to each side, in cells. */
internal const val FLY_REACH = .3f

/**
 * The fireflies of NIGHT: each drifts around its own place and glows in turn. Time is the round's own, so
 * they stop with it. Positions are in cells.
 */
internal class Fireflies(columns: Int, rows: Int) {
    val count = max(3, 16 * columns * rows / 192)
    private val restX = FloatArray(count)
    private val restY = FloatArray(count)
    private val phase = FloatArray(count)

    init {
        val random = Random(SEED)
        for (i in 0 until count) {
            // Far enough in that the glow is never cut off at the frame.
            restX[i] = EDGE_X + random.nextFloat() * (columns - EDGE_X * 2)
            restY[i] = EDGE_Y + random.nextFloat() * (rows - EDGE_Y * 2)
            phase[i] = random.nextFloat() * 6
        }
    }

    fun x(i: Int, seconds: Float) = restX[i] + sin(seconds * .5f + phase[i]) * DRIFT_X
    fun y(i: Int, seconds: Float) = restY[i] + cos(seconds * .4f + phase[i]) * DRIFT_Y
    fun alpha(i: Int, seconds: Float) = (.5f + .5f * sin(seconds * 2 + phase[i])).coerceIn(0f, 1f)

    private companion object {
        const val SEED = 23
        const val DRIFT_X = .4f
        const val DRIFT_Y = .3f
        const val EDGE_X = DRIFT_X + FLY_REACH
        const val EDGE_Y = DRIFT_Y + FLY_REACH
    }
}
