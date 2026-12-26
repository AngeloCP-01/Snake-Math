package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.BoardTheme
import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.model.Cricket
import com.acp.snakemath.core.model.CricketFacing
import com.acp.snakemath.core.model.GridPoint
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClassicBoardFoodTest {
    private val board = ClassicConfig.phone().board
    @Test fun everyBoardHasItsApprovedPair() {
        assertEquals(mapOf(
            BoardTheme.GRASS to (ClassicFood.APPLE to ClassicCritter.CRICKET),
            BoardTheme.DESERT to (ClassicFood.ORANGE to ClassicCritter.IGUANA),
            BoardTheme.SNOW to (ClassicFood.CARROT to ClassicCritter.FROG),
            BoardTheme.NIGHT to (ClassicFood.GREEN_APPLE to ClassicCritter.FIREFLY),
            BoardTheme.CANDY to (ClassicFood.CANDY to ClassicCritter.ANT),
            BoardTheme.STONE to (ClassicFood.DRAGON_FRUIT to ClassicCritter.SNAIL),
        ), BoardTheme.entries.associateWith { BoardLook.of(it).run { food to critter } })
    }

    @Test fun cricketKeepsBothOriginalAxesAtFortyPercentLarger() {
        assertEquals(.62f * 1.4f, CRICKET_WIDTH_SCALE, .00001f)
        assertEquals(.42f * 1.4f, CRICKET_HEIGHT_SCALE, .00001f)
    }

    @Test fun critterArtworkHasRoomOnAllEdgesDuringFlight() {
        val lastColumn = board.columns - 1
        val lastRow = board.rows - 1
        val edges = listOf(GridPoint(0, 0), GridPoint(lastColumn, 0),
            GridPoint(0, lastRow), GridPoint(lastColumn, lastRow),
            GridPoint(0, 9), GridPoint(lastColumn, 9), GridPoint(5, 0), GridPoint(5, lastRow))
        for (critter in ClassicCritter.entries) {
            val frame = CritterFrame(critter, board)
            val poses = mutableSetOf<Int>()
            for (edge in edges) for (x in -1..1) for (y in -1..1) {
                val neighbor = GridPoint(edge.x + x, edge.y + y)
                if (!board.contains(neighbor)) continue
                for ((start, end) in listOf(edge to neighbor, neighbor to edge)) {
                    for (facing in CricketFacing.entries) for (step in 0..3) {
                        val source = if (step < 2) start else end
                        val id = (-7L * end.x - 9L * end.y) and 3L // Include the blink.
                        val hop = ClassicCricketHop(Cricket(id, source, end, step, facing))
                        for (i in 0..64) {
                            val fraction = i / 64f
                            frame.set(hop, fraction)
                            poses += frame.pose
                            val dx = frame.x - (hop.xAt(fraction) + .5f)
                            val dy = frame.groundY - (hop.yAt(fraction) + .5f)
                            assertTrue("$critter anchor shifted by $dx, $dy", dx.pow(2) + dy.pow(2) <= .3f.pow(2))
                            val cell = hop.cellAt(fraction)
                            assertTrue(frame.x in cell.x.toFloat()..cell.x + 1f)
                            assertTrue(frame.groundY in cell.y.toFloat()..cell.y + 1f)
                            assertInside(frame.x + frame.left, frame.y + frame.top)
                            assertInside(frame.x + frame.right, frame.y + frame.top)
                            assertInside(frame.x + frame.left, frame.y + frame.bottom)
                            assertInside(frame.x + frame.right, frame.y + frame.bottom)
                            assertInside(frame.x - frame.shadowWidth, frame.shadowY - frame.shadowHeight)
                            assertInside(frame.x + frame.shadowWidth, frame.shadowY + frame.shadowHeight)
                        }
                    }
                }
            }
            assertEquals((0 until critter.motion.poseCount).toSet(), poses)
        }
    }

    private fun assertInside(x: Float, y: Float) {
        assertTrue("outside grid at $x, $y", x in 0f..board.columns.toFloat() && y in 0f..board.rows.toFloat())
    }

    @Test fun topRowJumpsStillRiseVisiblyIncludingInPlace() {
        val source = GridPoint(3, 0)
        for (target in listOf(source, GridPoint(4, 0))) {
            val takeoff = ClassicCricketHop(Cricket(1, source, target, hopStep = 0))
            val landing = ClassicCricketHop(Cricket(1, source, target, hopStep = 1))
            for (critter in listOf(ClassicCritter.CRICKET, ClassicCritter.FROG)) {
                val frame = CritterFrame(critter, board)
                frame.set(takeoff, 0f)
                val rest = frame.y
                frame.set(takeoff, 1f)
                val apex = frame.y
                assertTrue("$critter rises above its takeoff", rest - apex >= .14f)
                assertTrue("$critter fits above the apex", apex + frame.top >= 0f)
                frame.set(landing, 0f)
                assertEquals(apex, frame.y, .00001f)
                frame.set(landing, 1f)
                assertEquals(rest, frame.y, .00001f)
            }
        }
    }

    @Test fun fireflyStillHoversAtTheTopWithLessLift() {
        val frame = CritterFrame(ClassicCritter.FIREFLY, board)
        val top = GridPoint(0, 0)
        val inside = GridPoint(3, 5)
        frame.set(ClassicCricketHop(Cricket(1, inside)), .5f)
        val fullLift = frame.lift
        frame.set(ClassicCricketHop(Cricket(1, top)), .5f)
        assertTrue(frame.lift > 0f && frame.lift < fullLift)
        assertTrue(frame.y + frame.top >= 0f)
    }
}
