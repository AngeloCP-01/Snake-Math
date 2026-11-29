package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.*
import org.junit.Assert.*
import org.junit.Test

class SnakeBodySectionsTest {
    private fun pose(length: Int = 40, grows: Boolean = false): SnakeRenderPose {
        val board = BoardSize(12, 16)
        val cells = (0 until length).map { GridPoint((11 - it % 12), 8) }
        return SnakeRenderPose(RenderHistoryReducer.reset(1, board, cells), Direction.RIGHT,
            PlannedMove(Direction.UP, GridPoint(11, 7), grows, false), false)
    }
    @Test fun interiorIsPreparedOnceWhileHeadAndTailStayOnTheSharedRoute() {
        val p = pose()
        val cache = SnakeBodySections(p)
        val first = cache.at(buildSnakeGeometry(p, 0f))
        assertTrue(first.middle.size > 500)
        for (phase in listOf(0f, .25f, .35f, .5f, .75f, 1f)) {
            val geometry = buildSnakeGeometry(p, phase)
            val frame = cache.at(geometry)
            assertSame(first.middle, frame.middle)
            for (section in frame.middle) {
                val expected = sampleRoute(geometry, section.distance).point
                assertEquals(expected.x, section.point.x, 1e-7)
                assertEquals(expected.y, section.point.y, 1e-7)
                assertEquals(.35, section.radius, 1e-7)
            }
            assertTrue(frame.tail.last().distance > frame.middle.first().distance)
            assertTrue(frame.head.first().distance < frame.middle.last().distance)
            assertEquals(0.0, frame.tail.first().radius, 1e-7)
            assertEquals(geometry.headDistance - .14, frame.head.last().distance, 1e-7)
            assertTrue(frame.tail.size + frame.head.size < 150)
        }
    }
    @Test fun shortSnakeFallsBackToOneContinuousTaperAndGrowthKeepsTail() {
        val short = pose(2)
        val cache = SnakeBodySections(short)
        val frame = cache.at(buildSnakeGeometry(short, .5f))
        assertTrue(frame.middle.isEmpty())
        assertTrue(frame.head.isEmpty())
        assertEquals(0.0, frame.tail.first().radius, 1e-7)
        val growth = pose(grows = true)
        val growingCache = SnakeBodySections(growth)
        val start = growingCache.at(buildSnakeGeometry(growth, 0f)).tail.first().point
        val end = growingCache.at(buildSnakeGeometry(growth, 1f)).tail.first().point
        assertEquals(start, end)
    }
    @Test fun repeatedCornersKeepCacheCoordinatesAlignedAcrossAllPhases() {
        val board = BoardSize(20, 16)
        val loop = listOf(GridPoint(3, 8), GridPoint(4, 8), GridPoint(4, 9), GridPoint(3, 9))
        val cells = (0 until 385).map { loop[it % 4] }
        val p = SnakeRenderPose(RenderHistoryReducer.reset(1, board, cells), Direction.LEFT,
            PlannedMove(Direction.LEFT, GridPoint(2, 8), false, false), false)
        val cache = SnakeBodySections(p)
        val middle = cache.at(buildSnakeGeometry(p, 0f)).middle
        for (phase in listOf(0f, .25f, .35f, .5f, .75f, 1f)) {
            val g = buildSnakeGeometry(p, phase)
            val frame = cache.at(g)
            assertSame(middle, frame.middle)
            for (section in middle) {
                val expected = sampleRoute(g, section.distance).point
                assertEquals(expected.x, section.point.x, 1e-6)
                assertEquals(expected.y, section.point.y, 1e-6)
            }
        }
    }
}
