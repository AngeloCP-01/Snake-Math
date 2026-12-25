package com.acp.snakemath.core.ui.theme

import kotlin.math.sqrt
import org.junit.Assert.assertTrue
import org.junit.Test

class DimensTest {
    /** Cells are painted square: a corner of the outer ones must not stick out of the frame's rounded corner. */
    @Test fun theCellsStayInsideTheFramesRoundedCorner() {
        val dims = SnakeMathDimens()
        for (clearance in listOf(dims.boardClearance, dims.classicPhoneClearance)) {
            // From the centre of the frame's corner arc to the corner of the cells.
            val reach = sqrt(2f) * (dims.boardFrameRadius - dims.boardFrame - clearance).value
            assertTrue("A clearance of $clearance leaves the cells $reach out from a radius of " +
                "${dims.boardFrameRadius}", reach <= dims.boardFrameRadius.value - .5f)
        }
    }
}
