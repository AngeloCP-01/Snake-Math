package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.BoardSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShadingVisibilityTest {
    @Test fun keepsMovingOnlyWhenBothGroupsWouldBeSkipped() {
        val board = BoardSize(12, 16)
        val inside = listOf(section(6.0, 8.0))
        val outside = listOf(section(20.0, 20.0))
        val visibility = ShadingVisibility(inside)
        visibility.prepare(outside, outside)
        assertEquals(2, visibility.groups(RoutePoint(-12.0, 0.0), board, 20.0))
        assertEquals(1, visibility.groups(RoutePoint(0.0, 0.0), board, 20.0))
    }

    @Test fun restorationOnlyAddsTheRequestedGroupOnOneCopy() {
        val board = BoardSize(12, 16)
        val origin = RoutePoint(0.0, 0.0)
        val left = RoutePoint(-12.0, 0.0)
        val middle = listOf(section(6.0, 8.0))
        val outside = listOf(section(20.0, 20.0))
        val probe = ShadingParityProbe()
        val visibility = ShadingVisibility(middle, probe)
        visibility.prepare(outside, outside)
        fun mask(offset: RoutePoint) = visibility.groups(offset, board, 20.0)
        assertEquals(1, mask(origin))
        probe.restore = RestoreGroup(origin, 2)
        assertEquals(3, mask(origin))
        assertEquals(2, mask(left))
        assertEquals(2, probe.copies.last().original)
        assertEquals(1, probe.copies[1].original)
        assertEquals(3, probe.copies[1].returned)
        assertEquals(-6.0, probe.copies.last().translated.middle!!.left, 0.0)
        assertEquals(20.0, probe.copies.last().cellPx, 0.0)
        probe.restore = null
        assertEquals(1, mask(origin))
        probe.restore = RestoreGroup(left, 1)
        assertEquals(3, mask(left))
        assertEquals(2, probe.copies.last().original)
        probe.restore = RestoreGroup(null, 3)
        assertEquals(3, mask(left))
        probe.restore = null
        assertEquals(2, mask(left))
        val headOnly = ShadingVisibility(outside, probe)
        headOnly.prepare(middle, outside)
        assertEquals(2, headOnly.groups(origin, board, 20.0))
        val reference = ClassicRendererOptions.Reference
        assertEquals(null, createShadingVisibility(reference, middle, null))
        val full = checkNotNull(createShadingVisibility(reference, middle, probe))
        full.prepare(outside, outside)
        assertEquals(3, full.groups(left, board, 20.0))
        assertEquals(3, probe.copies.last().original)
    }

    @Test fun translatedEdgeAndCornerRemainVisible() {
        for (board in listOf(BoardSize(12, 16), BoardSize(20, 16))) {
            for (scale in listOf(20.0, 19.75)) {
                val w = board.columns.toDouble()
                val h = board.rows.toDouble()
                for ((offset, visible, invisible) in listOf(
                    Triple(RoutePoint(-w, 0.0), RoutePoint(2 * w + .04, 8.0), RoutePoint(2 * w + .2, 8.0)),
                    Triple(RoutePoint(w, 0.0), RoutePoint(-w - .04, 8.0), RoutePoint(-w - .2, 8.0)),
                    Triple(RoutePoint(0.0, -h), RoutePoint(6.0, 2 * h + .04), RoutePoint(6.0, 2 * h + .2)),
                    Triple(RoutePoint(0.0, h), RoutePoint(6.0, -h - .04), RoutePoint(6.0, -h - .2)),
                    Triple(RoutePoint(-w, -h), RoutePoint(2 * w + .04, 2 * h + .04), RoutePoint(2 * w + .2, 2 * h + .2)),
                    Triple(RoutePoint(w, h), RoutePoint(-w - .04, -h - .04), RoutePoint(-w - .2, -h - .2)),
                )) {
                    assertTrue("Near edge at $visible", mayTouchBoard(pointBounds(visible), offset, board, scale))
                    assertFalse("Off board at $invisible", mayTouchBoard(pointBounds(invisible), offset, board, scale))
                }
            }
        }
    }

    @Test fun boundsIncludeBandOverlapAndConnectingSegments() {
        val sections = listOf(section(1.0, -2.0, -.5), section(3.0, 2.0, .2))
        val bounds = checkNotNull(shadingBounds(sections))
        assertEquals(.497, bounds.left, 1e-12)
        assertEquals(-2.503, bounds.top, 1e-12)
        assertEquals(3.2012, bounds.right, 1e-12)
        assertEquals(2.2012, bounds.bottom, 1e-12)
    }

    @Test fun movingGroupNeedsTwoMisses() {
        val board = BoardSize(12, 16)
        val middle = listOf(section(6.0, 8.0))
        val inside = listOf(section(1.0, 1.0))
        val outside = listOf(section(20.0, 20.0))
        val visibility = ShadingVisibility(middle)
        for ((head, tail) in listOf(inside to outside, outside to inside)) {
            visibility.prepare(head, tail)
            assertEquals(3, visibility.groups(RoutePoint(0.0, 0.0), board, 20.0))
        }
        visibility.prepare(outside, outside)
        assertEquals(1, visibility.groups(RoutePoint(0.0, 0.0), board, 20.0))
    }

    @Test fun uncertainOrChangingBoundsStaySafe() {
        val board = BoardSize(12, 16)
        val zero = RoutePoint(0.0, 0.0)
        val far = pointBounds(RoutePoint(20.0, 20.0))
        assertTrue(mayTouchBoard(null, zero, board, 20.0))
        assertTrue(mayTouchBoard(far, zero, board, 0.0))
        assertTrue(mayTouchBoard(far, RoutePoint(Double.NaN, 0.0), board, 20.0))
        assertTrue(mayTouchBoard(pointBounds(RoutePoint(1e16, 20.0)), RoutePoint(-1e16, 0.0), board, 20.0))
        val edge = pointBounds(RoutePoint(12.04, 8.0))
        assertTrue(mayTouchBoard(edge, zero, board, 20.0))
        assertFalse(mayTouchBoard(edge, zero, board, 40.0))
        val visibility = ShadingVisibility(listOf(section(6.0, 8.0)))
        val stationaryTail = listOf(section(20.0, 20.0))
        visibility.prepare(listOf(section(12.04, 8.0)), stationaryTail)
        assertEquals(3, visibility.groups(zero, board, 20.0))
        assertEquals(1, visibility.groups(zero, board, 40.0))
        visibility.prepare(listOf(section(11.5, 8.0)), stationaryTail)
        assertEquals(3, visibility.groups(zero, board, 40.0))
        visibility.prepare(listOf(section(20.0, 8.0)), stationaryTail)
        assertEquals(1, visibility.groups(zero, board, 40.0))
    }

    private fun pointBounds(point: RoutePoint) = BoardRect(point.x, point.y, point.x, point.y)

    private fun section(x: Double, y: Double, radius: Double = 0.0) =
        BodySection(RoutePoint(x, y), RoutePoint(1.0, 0.0), radius, 0.0)
}
