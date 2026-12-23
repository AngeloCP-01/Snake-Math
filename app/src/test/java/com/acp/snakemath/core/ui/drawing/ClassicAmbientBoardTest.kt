package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.Cricket
import com.acp.snakemath.core.model.CricketFacing
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.core.model.PlannedMove
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClassicAmbientBoardTest {
    @Test
    fun roundSeedKeepsDistinctEdgeTuftsAndMotionStableOnBothProfiles() {
        for ((board, count) in listOf(BoardSize(12, 16) to 12, BoardSize(20, 16) to 24)) {
            val grass = classicGrass(board, seed = 42L)
            assertEquals(grass, classicGrass(board, seed = 42L))
            assertNotEquals(grass.map { it.cell }, classicGrass(board, seed = 43L).map { it.cell })
            assertEquals(count, grass.map { it.cell }.toSet().size)
            assertTrue(grass.all { board.contains(it.cell) })
            assertTrue(grass.all { (cell) ->
                minOf(cell.x, cell.y, board.columns - 1 - cell.x, board.rows - 1 - cell.y) < 2
            })
            val moving = grass.filter { it.speed > 0.0 }
            assertEquals(count / 3, moving.size)
            assertTrue(moving.all { it.speed in 0.6..1.0 })
            assertTrue(moving.map { it.phase }.distinct().size > 1)
            assertTrue(moving.map { it.swayAt(750.0) }.all { it in -0.081f..0.081f })
            assertTrue(moving.any { it.swayAt(750.0) != it.swayAt(0.0) })
            assertTrue(grass.filter { it.speed == 0.0 }.all { it.swayAt(750.0) == 0f })
        }
    }

    @Test
    fun grassClearsOccupiedCellsAndWrappedDestinationThenRestoresItsOriginalTufts() {
        val snake = listOf(GridPoint(0, 3), GridPoint(1, 3))
        val apple = GridPoint(0, 4)
        val destination = GridPoint(11, 3)
        val plan = PlannedMove(Direction.LEFT, destination, grows = false, hitsBody = false)
        val cricket = Cricket(1, GridPoint(1, 0), GridPoint(2, 1))
        val free = GridPoint(0, 6)
        val candidates = (snake + apple + destination +
            listOf(GridPoint(1, 0), GridPoint(1, 1), GridPoint(2, 0), GridPoint(2, 1), free))
            .map { ClassicGrassTuft(it, speed = 0.7, phase = 0.2) }

        assertEquals(listOf(free), visibleClassicGrass(candidates, snake, plan, apple,
            listOf(cricket)).map { it.cell })
        assertEquals(candidates, visibleClassicGrass(candidates, emptyList(), null, null, emptyList()))
    }

    @Test
    fun collisionPoseKeepsGrassInTheUnsweptCell() {
        val destination = GridPoint(11, 3)
        val tuft = ClassicGrassTuft(destination, speed = 0.7, phase = 0.2)
        val collision = PlannedMove(Direction.LEFT, destination, grows = false, hitsBody = true)

        assertEquals(listOf(tuft), visibleClassicGrass(listOf(tuft),
            listOf(GridPoint(0, 3)), collision, null, emptyList()))
    }

    @Test
    fun v5FlightSharesTheIntervalAcrossTakeoffMidpointAndLanding() {
        val first = ClassicCricketHop(Cricket(1, GridPoint(3, 4), GridPoint(2, 5),
            hopStep = 0, facing = CricketFacing.LEFT))
        val second = ClassicCricketHop(Cricket(1, GridPoint(3, 4), GridPoint(2, 5),
            hopStep = 1, facing = CricketFacing.LEFT))
        val landed = ClassicCricketHop(Cricket(1, GridPoint(2, 5), hopStep = 2,
            facing = CricketFacing.LEFT))

        assertEquals(3f, first.xAt(0f), 0f)
        assertEquals(4f, first.yAt(0f), 0f)
        assertEquals(0f, first.liftAt(0f), 0f)
        assertEquals(2.5f, first.xAt(1f), 0f)
        assertEquals(4.5f, first.yAt(1f), 0f)
        assertEquals(0.58f, first.liftAt(1f), 0.0001f)
        assertEquals(first.xAt(1f), second.xAt(0f), 0f)
        assertEquals(first.yAt(1f), second.yAt(0f), 0f)
        assertEquals(first.liftAt(1f), second.liftAt(0f), 0f)
        assertEquals(second.xAt(1f), landed.xAt(0f), 0f)
        assertEquals(second.yAt(1f), landed.yAt(0f), 0f)
        assertEquals(second.liftAt(1f), landed.liftAt(0f), 0f)
        assertFalse(landed.facingRight)
    }

    @Test
    fun verticalHopPreservesItsExistingFacing() {
        val hop = ClassicCricketHop(Cricket(1, GridPoint(0, 0), GridPoint(0, 1),
            hopStep = 1, facing = CricketFacing.LEFT))

        assertFalse(hop.facingRight)
        assertEquals(0f, hop.xAt(0.5f), 0f)
        assertEquals(0.75f, hop.yAt(0.5f), 0f)
    }

    @Test
    fun topRowHorizontalAndInPlaceHopsKeepTheSpriteInsideTheGrid() {
        val source = GridPoint(4, 0)
        for (target in listOf(GridPoint(3, 0), source, GridPoint(5, 0))) {
            val flight = ClassicCricketHop(Cricket(1, source, target))

            // At the apex, the sprite's local origin must stay on or below the grid edge.
            assertTrue(0.355f + flight.yAt(1f) - flight.liftAt(1f) >= 0f)
            assertEquals(0.355f, flight.liftAt(1f), 0.0001f)
            assertEquals(0f, flight.liftAt(0f), 0f)
        }
    }

    @Test
    fun topEdgeAdjustmentPreservesFullLiftOnRoutesThatLeaveTheRow() {
        val top = GridPoint(4, 0)
        for ((source, target) in listOf(
            top to GridPoint(4, 1),
            GridPoint(4, 1) to top,
            top to GridPoint(5, 1),
            GridPoint(5, 1) to top,
            GridPoint(4, 2) to GridPoint(5, 2),
        )) {
            val flight = ClassicCricketHop(Cricket(1, source, target))
            assertEquals(0.58f, flight.liftAt(1f), 0.0001f)
        }
    }
}
