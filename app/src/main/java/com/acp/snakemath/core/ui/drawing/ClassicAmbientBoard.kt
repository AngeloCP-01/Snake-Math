package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.Cricket
import com.acp.snakemath.core.model.CricketFacing

internal class ClassicCricketHop(private val cricket: Cricket) {
    val facingRight = cricket.facing == CricketFacing.RIGHT

    // A flight entirely in the top row has only the sprite's ground offset for clearance.
    private val maxLift = if (cricket.source.y == 0 && cricket.target.y == 0) {
        CRICKET_SPRITE_ORIGIN_Y
    } else 0.58f

    private fun progress(fraction: Float): Float =
        if (cricket.hopStep < 2) (cricket.hopStep + fraction) * 0.5f else 0f

    fun xAt(fraction: Float): Float =
        cricket.source.x + (cricket.target.x - cricket.source.x) * progress(fraction)

    fun yAt(fraction: Float): Float =
        cricket.source.y + (cricket.target.y - cricket.source.y) * progress(fraction)

    fun liftAt(fraction: Float): Float {
        val progress = progress(fraction)
        return maxLift * 4f * progress * (1f - progress)
    }
}

internal const val CRICKET_SPRITE_ORIGIN_Y = 0.355f

/** What lives on Classic's board besides the grass, which every board has. */
internal class ClassicAmbientBoard(val hops: List<ClassicCricketHop>)
