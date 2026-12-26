package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.Cricket
import com.acp.snakemath.core.model.CricketFacing

internal class ClassicCricketHop(private val cricket: Cricket, headOrdinal: Long = cricket.hopStep.toLong()) {
    val id = cricket.id
    val facingRight = cricket.facing == CricketFacing.RIGHT
    val catchCell = cricket.catchCell
    val dx = cricket.target.x - cricket.source.x
    val dy = cricket.target.y - cricket.source.y
    val startsAtTop = cricket.source.y == 0
    val endsAtTop = cricket.target.y == 0
    val bobOffset = (id and 1L) * .5f

    // Later snapshots keep the landing cell at both ends. The ordinal still advances each cycle.
    private val cycle = (headOrdinal - cricket.hopStep) / 4
    private val routePhase = (id xor (id ushr 5) xor (id ushr 11)) +
        2L * cricket.source.x + 7L * cricket.source.y + 5L * cricket.target.x + 2L * cricket.target.y
    val blink = (((cycle xor (cycle ushr 2) xor (cycle ushr 5)) + routePhase) and 3L) == 0L

    fun cycleTime(fraction: Float) = (cricket.hopStep + fraction) * CRITTER_STEP_MS

    private fun progress(fraction: Float): Float =
        if (cricket.hopStep < 2) (cricket.hopStep + fraction) * .5f else 0f

    fun cellAt(fraction: Float) = if (progress(fraction) < .5f) cricket.source else cricket.target

    fun xAt(fraction: Float): Float =
        cricket.source.x + dx * critterEase(progress(fraction))

    fun yAt(fraction: Float): Float =
        cricket.source.y + dy * critterEase(progress(fraction))
}

internal const val CRICKET_SPRITE_ORIGIN_Y = 0.355f
internal const val CRICKET_WIDTH_SCALE = .62f * 1.4f
internal const val CRICKET_HEIGHT_SCALE = .42f * 1.4f

/** What lives on Classic's board besides the grass, which every board has. */
internal class ClassicAmbientBoard(val hops: List<ClassicCricketHop>)
