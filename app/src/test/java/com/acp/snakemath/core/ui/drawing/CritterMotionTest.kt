package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.model.Cricket
import com.acp.snakemath.core.model.CricketFacing
import com.acp.snakemath.core.model.GridPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CritterMotionTest {
    private val board = ClassicConfig.phone().board
    private val start = GridPoint(4, 7)
    private val landing = GridPoint(5, 7)

    @Test fun posesMatchTheDesignStripAndStepBoundaries() {
        val times = floatArrayOf(0f, 45f, 88f, 171f, 250f, 310f, 451f, 559f, 342f, 513f, 684f,
            85.5f, 256.5f, 427.5f, 598.5f)
        val expected = mapOf(
            ClassicCritter.CRICKET to intArrayOf(0, 1, 3, 4, 6, 7, 10, 10, 0, 11, 0, 3, 6, 9, 9),
            ClassicCritter.IGUANA to intArrayOf(0, 1, 3, 0, 5, 0, 9, 9, 0, 10, 0, 3, 6, 8, 8),
            ClassicCritter.FROG to intArrayOf(0, 1, 3, 4, 6, 7, 9, 11, 0, 10, 0, 3, 6, 9, 9),
            ClassicCritter.FIREFLY to intArrayOf(0, 2, 4, 3, 1, 4, 5, 5, 0, 3, 0, 4, 1, 4, 1),
            ClassicCritter.ANT to intArrayOf(0, 1, 3, 0, 5, 0, 9, 9, 0, 10, 0, 3, 6, 8, 8),
            ClassicCritter.SNAIL to intArrayOf(0, 0, 1, 4, 6, 0, 8, 8, 0, 9, 0, 1, 6, 7, 7),
        )
        for ((critter, indices) in expected) {
            val frame = CritterFrame(critter, board)
            for ((i, millis) in times.withIndex()) {
                val step = (millis / 171).toInt().coerceAtMost(3)
                val source = if (step < 2) start else landing
                frame.set(hop(step, source, landing, id = 2), (millis - step * 171) / 171f)
                assertEquals("$critter at $millis ms", indices[i], frame.pose)
            }
            frame.set(hop(3, landing, landing, id = 3), 46f / 171f)
            if (critter == ClassicCritter.FROG) assertEquals(9, frame.pose)
        }
    }

    @Test fun drawnPoseImmediatelyBeforeAndAfterEachStepMatchesTheDesign() {
        val expected = mapOf(
            ClassicCritter.CRICKET to intArrayOf(4, 4, 8, 0, 11, 11, 0, 0),
            ClassicCritter.IGUANA to intArrayOf(0, 0, 0, 0, 10, 10, 0, 0),
            ClassicCritter.FROG to intArrayOf(4, 4, 8, 0, 10, 10, 0, 0),
            ClassicCritter.FIREFLY to intArrayOf(2, 3, 5, 0, 2, 3, 5, 0),
            ClassicCritter.ANT to intArrayOf(0, 0, 0, 0, 10, 10, 0, 0),
            ClassicCritter.SNAIL to intArrayOf(3, 4, 0, 0, 9, 9, 0, 0),
        )
        val intervals = listOf(hop(0, start, landing, id = 1), hop(1, start, landing, id = 1),
            hop(2, landing, landing, id = 1), hop(3, landing, landing, id = 1))
        for ((critter, poses) in expected) {
            val frame = CritterFrame(critter, board)
            for (step in intervals.indices) {
                frame.set(intervals[step], 1f - .1f / 171f)
                assertEquals("$critter before end of step $step", poses[step * 2], frame.pose)
                frame.set(intervals[(step + 1) % 4], .1f / 171f)
                assertEquals("$critter after end of step $step", poses[step * 2 + 1], frame.pose)
            }
        }
    }

    @Test fun everyStepJoinsTheNextAndCanBeDrawnAgainExactly() {
        for (critter in ClassicCritter.entries) for (source in listOf(start, GridPoint(0, 0))) {
            val target = GridPoint(source.x + 1, source.y + 1)
            val intervals = listOf(hop(0, source, target), hop(1, source, target),
                hop(2, target, target), hop(3, target, target), hop(0, target, source))
            val frame = CritterFrame(critter, board)
            for (step in 0..3) {
                frame.set(intervals[step], 1f)
                val ending = values(frame)
                val pose = frame.pose
                frame.set(intervals[step + 1], 0f)
                assertEquals("$critter after step $step", ending, values(frame))
                assertEquals("$critter pose after step $step", pose, frame.pose)
                frame.set(intervals[step], .51f)
                frame.set(intervals[step], 1f)
                assertEquals(ending, values(frame))
                assertEquals(pose, frame.pose)
            }
        }
    }

    @Test fun fireflyIdsOffsetTheBobAndEachBobLoops() {
        val frame = CritterFrame(ClassicCritter.FIREFLY, board)
        val first = hop(2, landing, landing)
        val second = hop(2, landing, landing, id = 1)
        frame.set(first, .5f)
        assertEquals(.464f, frame.lift, .00001f)
        frame.set(second, .5f)
        assertEquals(.376f, frame.lift, .00001f)
        for (id in 0L..1L) {
            frame.set(hop(3, landing, landing, id), 1f)
            val end = values(frame)
            frame.set(hop(0, landing, start, id), 0f)
            assertEquals(end, values(frame))
        }
    }

    @Test fun frogAtTheSameLandingBlinksOncePerFourCycles() {
        val frame = CritterFrame(ClassicCritter.FROG, board)
        for (block in 0L..15L) for (id in 0L..3L) {
            var blinks = 0
            for (cycle in block * 4 until block * 4 + 4) {
                val frog = Cricket(id, landing, hopStep = 3)
                frame.set(ClassicCricketHop(frog, cycle * 4 + 3), .25f)
                if (frame.pose == 11) blinks++
            }
            assertEquals("frog $id, block $block", 1, blinks)
        }
    }

    @Test fun alternatingLandingsBothBlinkOverTime() {
        val frame = CritterFrame(ClassicCritter.FROG, board)
        val counts = IntArray(2)
        for (cycle in 0L until 128L) {
            val side = (cycle % 2).toInt()
            val cell = if (side == 0) start else landing
            frame.set(ClassicCricketHop(Cricket(15_000, cell, hopStep = 3), cycle * 4 + 3), .25f)
            if (frame.pose == 11) counts[side]++
        }
        assertEquals(16, counts[0])
        assertEquals(16, counts[1])
    }

    @Test fun crawlingHasNoLiftAndFireflyAlwaysHovers() {
        val crawlers = listOf(ClassicCritter.IGUANA, ClassicCritter.ANT, ClassicCritter.SNAIL)
        for (critter in crawlers + ClassicCritter.FIREFLY) {
            val frame = CritterFrame(critter, board)
            for (step in 0..3) for (i in 0..32) {
                val source = if (step < 2) start else landing
                frame.set(hop(step, source, landing), i / 32f)
                if (critter in crawlers) assertEquals(frame.groundY, frame.y, 0f)
                else assertTrue(frame.lift > .35f)
            }
        }
    }

    private fun hop(step: Int, source: GridPoint, target: GridPoint, id: Long = 0) =
        ClassicCricketHop(Cricket(id, source, target, step,
            if (target.x < source.x) CricketFacing.LEFT else CricketFacing.RIGHT))

    private fun values(frame: CritterFrame) =
        listOf(frame.x, frame.y, frame.lift, frame.tilt, frame.squat, frame.spriteScale)
}
