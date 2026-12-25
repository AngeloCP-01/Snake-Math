package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.model.Cricket
import com.acp.snakemath.core.model.CricketFacing
import com.acp.snakemath.core.model.GridPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClassicAmbientBoardTest {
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

            val pose = critterY(ClassicCritter.CRICKET, flight, 1f, ClassicConfig.phone().board)
            assertTrue(pose + ClassicCritter.CRICKET.top >= 0f)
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
