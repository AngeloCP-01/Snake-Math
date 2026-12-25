package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.Cricket
import com.acp.snakemath.core.model.CricketFacing

internal class ClassicCricketHop(private val cricket: Cricket) {
    val id = cricket.id
    val facingRight = cricket.facing == CricketFacing.RIGHT
    val catchCell = cricket.catchCell

    // A flight entirely in the top row has only the sprite's ground offset for clearance.
    private val maxLift = if (cricket.source.y == 0 && cricket.target.y == 0) {
        CRICKET_SPRITE_ORIGIN_Y
    } else 0.58f

    private fun progress(fraction: Float): Float =
        if (cricket.hopStep < 2) (cricket.hopStep + fraction) * 0.5f else 0f

    fun cellAt(fraction: Float) = if (progress(fraction) < .5f) cricket.source else cricket.target

    fun xAt(fraction: Float): Float =
        cricket.source.x + (cricket.target.x - cricket.source.x) * progress(fraction)

    fun yAt(fraction: Float): Float =
        cricket.source.y + (cricket.target.y - cricket.source.y) * progress(fraction)

    fun liftAt(fraction: Float, clearance: Float = maxLift): Float {
        val progress = progress(fraction)
        return minOf(maxLift, clearance) * 4f * progress * (1f - progress)
    }
}

internal const val CRICKET_SPRITE_ORIGIN_Y = 0.355f
internal const val CRICKET_WIDTH_SCALE = .62f * 1.4f
internal const val CRICKET_HEIGHT_SCALE = .42f * 1.4f

internal fun critterX(critter: ClassicCritter, hop: ClassicCricketHop, phase: Float, board: BoardSize) =
    (hop.xAt(phase) + .5f).coerceIn(critter.boardHalfWidth, board.columns - critter.boardHalfWidth)

internal fun critterGroundY(critter: ClassicCritter, hop: ClassicCricketHop, phase: Float, board: BoardSize) =
    (hop.yAt(phase) + .5f).coerceIn(TOP_ROW_HOP - critter.top, board.rows - critter.boardBottom)

internal fun critterY(critter: ClassicCritter, hop: ClassicCricketHop, phase: Float, board: BoardSize): Float {
    val rest = critterGroundY(critter, hop, phase, board)
    return (rest - hop.liftAt(phase, rest + critter.top)).coerceAtLeast(-critter.top)
}

private const val TOP_ROW_HOP = .16f

/** What lives on Classic's board besides the grass, which every board has. */
internal class ClassicAmbientBoard(val hops: List<ClassicCricketHop>)
