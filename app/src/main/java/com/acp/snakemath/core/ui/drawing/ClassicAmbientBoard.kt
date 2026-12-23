package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.Cricket
import com.acp.snakemath.core.model.CricketFacing
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.core.model.PlannedMove
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

internal data class ClassicGrassTuft(val cell: GridPoint, val speed: Double, val phase: Double) {
    fun swayAt(timeMillis: Double): Float =
        if (speed == 0.0) 0f else (0.081 * sin(2 * PI * (timeMillis / 1680 * speed + phase))).toFloat()
}

internal fun classicGrass(board: BoardSize, seed: Long): List<ClassicGrassTuft> {
    val random = Random(seed)
    val count = if (board.columns >= 20) 24 else 12
    val edgeCells = buildList {
        for (y in 0 until board.rows) {
            for (x in 0 until board.columns) {
                if (minOf(x, y, board.columns - 1 - x, board.rows - 1 - y) < 2) {
                    add(GridPoint(x, y))
                }
            }
        }
    }
    return edgeCells.shuffled(random).take(count).mapIndexed { index, cell ->
        if (index % 3 == 2) ClassicGrassTuft(cell, random.nextInt(60, 101) / 100.0, random.nextDouble())
        else ClassicGrassTuft(cell, 0.0, 0.0)
    }
}

internal fun visibleClassicGrass(
    grass: List<ClassicGrassTuft>,
    snake: List<GridPoint>,
    plannedMove: PlannedMove?,
    apple: GridPoint?,
    crickets: List<Cricket>,
): List<ClassicGrassTuft> {
    val occupied = snake.toMutableSet()
    // The engine destination is already wrapped, including on an interval that crosses a seam.
    plannedMove?.takeUnless { it.hitsBody }?.let { occupied.add(it.destination) }
    apple?.let(occupied::add)
    for (cricket in crickets) occupied.addAll(cricket.reservedCells)
    return grass.filter { it.cell !in occupied }
}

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

internal class ClassicAmbientBoard(
    val grass: List<ClassicGrassTuft>,
    val hops: List<ClassicCricketHop>,
    val grassTimeMillis: (Float) -> Double,
)
