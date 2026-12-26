package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.model.Cricket
import com.acp.snakemath.core.model.CricketFacing
import com.acp.snakemath.core.model.GridPoint
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClassicAmbientBoardTest {
    @Test
    fun flightSharesTheIntervalAcrossTakeoffMidpointAndLanding() {
        val first = ClassicCricketHop(Cricket(1, GridPoint(3, 4), GridPoint(2, 5),
            hopStep = 0, facing = CricketFacing.LEFT))
        val second = ClassicCricketHop(Cricket(1, GridPoint(3, 4), GridPoint(2, 5),
            hopStep = 1, facing = CricketFacing.LEFT))
        val landed = ClassicCricketHop(Cricket(1, GridPoint(2, 5), hopStep = 2,
            facing = CricketFacing.LEFT))

        assertEquals(3f, first.xAt(0f), 0f)
        assertEquals(4f, first.yAt(0f), 0f)
        assertEquals(2.5f, first.xAt(1f), 0f)
        assertEquals(4.5f, first.yAt(1f), 0f)
        assertEquals(GridPoint(3, 4), first.cellAt(.999f))
        assertEquals(GridPoint(2, 5), first.cellAt(1f))
        assertEquals(first.cellAt(1f), second.cellAt(0f))
        assertEquals(first.xAt(1f), second.xAt(0f), 0f)
        assertEquals(first.yAt(1f), second.yAt(0f), 0f)
        assertEquals(second.xAt(1f), landed.xAt(0f), 0f)
        assertEquals(second.yAt(1f), landed.yAt(0f), 0f)
        assertFalse(landed.facingRight)
    }

    @Test
    fun verticalHopPreservesItsExistingFacing() {
        val hop = ClassicCricketHop(Cricket(1, GridPoint(0, 0), GridPoint(0, 1),
            hopStep = 1, facing = CricketFacing.LEFT))

        assertFalse(hop.facingRight)
        assertEquals(0f, hop.xAt(0.5f), 0f)
        assertEquals(0.84375f, hop.yAt(0.5f), 0f)
    }

    @Test
    fun topRowHorizontalAndInPlaceHopsKeepTheSpriteInsideTheGrid() {
        val source = GridPoint(4, 0)
        for (target in listOf(GridPoint(3, 0), source, GridPoint(5, 0))) {
            val flight = ClassicCricketHop(Cricket(1, source, target))

            val pose = CritterFrame(ClassicCritter.CRICKET, ClassicConfig.phone().board)
            pose.set(flight, 1f)
            assertTrue(pose.y + pose.top >= 0f)
            assertTrue(pose.lift in .14f..CRICKET_SPRITE_ORIGIN_Y)
            pose.set(flight, 0f)
            assertEquals(0f, pose.lift, 0f)
        }
    }

    @Test
    fun topEdgeAdjustmentScalesTheWholeArcAndInteriorRoutesKeepFullLift() {
        val top = GridPoint(4, 0)
        val interior = GridPoint(4, 1)
        val angles = listOf(top to GridPoint(5, 0), top to interior, interior to top,
            top to GridPoint(5, 1), GridPoint(5, 1) to top, interior to GridPoint(5, 2))
        for (critter in listOf(ClassicCritter.CRICKET, ClassicCritter.FROG)) {
            val expectedHeights = if (critter == ClassicCritter.CRICKET) {
                listOf(.355f, .59f, .45f, .59f, .45f, .62f)
            } else listOf(.195f, .34f, .20f, .34f, .20f, .66f)
            val frame = CritterFrame(critter, ClassicConfig.phone().board)
            for ((route, height) in angles.zip(expectedHeights)) {
                val (source, target) = route
                for (step in 0..1) {
                    val flight = ClassicCricketHop(Cricket(1, source, target, step))
                    for (ms in 0..171) {
                        frame.set(flight, ms / 171f)
                        val phase = step * 171 + ms
                        val arc = sin(PI * ((phase - 37) / 284.0).coerceIn(0.0, 1.0)).pow(1.18)
                        assertEquals("$critter at $phase ms", height * arc.toFloat(), frame.lift, .0001f)
                        assertTrue("$critter fits the full arc at $phase ms", frame.y + frame.top >= 0f)
                    }
                }
            }
        }
    }
}
