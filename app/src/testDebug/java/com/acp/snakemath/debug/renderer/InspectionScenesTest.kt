package com.acp.snakemath.debug.renderer

import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.ui.drawing.buildSnakeGeometry
import org.junit.Assert.*
import org.junit.Test

class InspectionScenesTest {
    @Test fun completedFullBoardClassicFixtureHasNoApple() {
        val scene = inspectionScenes(BoardSize(12, 16)).first { it.id == "full-board" }
        assertTrue(frameAt(scene, 0).apples.isEmpty())
    }
    @Test fun repeatedFixturesStartFacingTheirIncomingRouteAndNeverReverseTheActiveHeading() {
        val scenes = inspectionScenes(BoardSize(12, 16))
        for (id in listOf("crossing-fruits", "repeated")) {
            val frame = frameAt(scenes.first { it.id == id }, 0)
            assertEquals(com.acp.snakemath.core.model.Direction.LEFT, frame.pose.committedHeading)
            assertNotEquals(frame.pose.committedHeading.opposite(), frame.pose.plannedMove!!.direction)
        }
    }
    @Test fun crossingFixtureStartsWithThreeDifferentFruitsAwayFromTheHead() {
        val scene = inspectionScenes(BoardSize(12, 16)).first { it.id == "crossing-fruits" }
        val first = frameAt(scene, 0)
        assertEquals(3, first.apples.size)
        assertEquals(com.acp.snakemath.core.ui.drawing.Fruit.entries.toList(), first.apples.map { it.fruit })
        assertFalse(first.apples.any { it.cell == com.acp.snakemath.core.model.GridPoint(3, 8) })
    }
    @Test fun negativeLiftedHeadsKeepTrustedDestinationsOnTheCorrectWrappedCell() {
        val scenes = inspectionScenes(BoardSize(12, 16))
        val up = frameAt(scenes.first { it.id == "straight-up" }, 10)
        assertEquals(com.acp.snakemath.core.model.GridPoint(6, 13), up.pose.plannedMove!!.destination)
        val left = frameAt(scenes.first { it.id == "straight-left" }, 10)
        assertEquals(com.acp.snakemath.core.model.GridPoint(7, 8), left.pose.plannedMove!!.destination)
    }
    @Test fun reverseSeekAndResetSelectPrecomputedHistoryWithoutAppending() {
        val scene = inspectionScenes(BoardSize(12, 16)).first { it.id == "clockwise" }
        val before = frameAt(scene, 0)
        val original = before.pose.history.visits.toList()
        frameAt(scene, scene.frames.lastIndex)
        assertSame(before, frameAt(scene, 0))
        assertEquals(original, frameAt(scene, 0).pose.history.visits)
        val fresh = frameAt(inspectionScenes(BoardSize(12, 16)).first { it.id == "clockwise" }, 0)
        assertEquals(original, fresh.pose.history.visits)
    }
    @Test fun requiredCatalogRendersBothProfilesAtEveryReviewPhase() {
        for (board in listOf(BoardSize(12, 16), BoardSize(20, 16))) {
            val scenes = inspectionScenes(board)
            assertTrue(scenes.map { it.id }.containsAll(listOf("ready", "first-up", "straight-right", "straight-up",
                "straight-left", "straight-down", "clockwise", "counterclockwise", "short", "long", "growth",
                "lethal", "terminal", "head-right", "head-left", "head-up", "head-down", "tail-right",
                "tail-left", "tail-up", "tail-down", "corner-wrap", "crossing-fruits", "full-board", "repeated")))
            assertEquals(scenes.size, scenes.map { it.id }.toSet().size)
            for (scene in scenes) for (frame in scene.frames) for (f in listOf(0f, .25f, .35f, .5f, .75f, 1f)) {
                assertEquals(board, frame.pose.history.board)
                val geometry = buildSnakeGeometry(frame.pose, f)
                assertTrue(geometry.headDistance.isFinite())
                assertTrue(geometry.samples.all { it.point.x.isFinite() && it.point.y.isFinite() })
                assertTrue(frame.apples.map { it.cell }.distinct().size == frame.apples.size)
            }
            assertEquals(board.columns * board.rows,
                scenes.first { it.id == "full-board" }.frames.first().pose.history.visits.size)
            assertTrue(scenes.first { it.id == "repeated" }.frames.first().pose.history.visits.size > board.columns * board.rows)
        }
    }
}
