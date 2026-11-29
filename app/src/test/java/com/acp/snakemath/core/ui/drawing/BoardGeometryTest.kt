package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.BoardSize
import org.junit.Assert.*
import org.junit.Test

class BoardGeometryTest {
    @Test fun phoneFitsSquareCellsWithUnclippedCorners() {
        val fit = fitBoard(BoardSize(12, 16), 148.0, 188.0, 6.0, 8.0)!!
        assertEquals(10.0, fit.cellPx, 1e-8)
        assertEquals(BoardRect(14.0, 14.0, 134.0, 174.0), fit.playable)
        assertEquals(BoardRect(6.0, 6.0, 142.0, 182.0), fit.field)
        assertEquals(BoardRect(0.0, 0.0, 148.0, 188.0), fit.frame)
    }
    @Test fun tabletAndDensityScalePreserveSquares() {
        val fit = fitBoard(BoardSize(20, 16), 456.0, 376.0, 12.0, 16.0)!!
        assertEquals(20.0, fit.cellPx, 1e-8)
        assertEquals(BoardRect(28.0, 28.0, 428.0, 348.0), fit.playable)
    }
    @Test fun noPositiveOrFiniteAreaReturnsNull() {
        for (width in listOf(0.0, 27.0, 28.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertNull(fitBoard(BoardSize(12, 16), width, 188.0, 6.0, 8.0))
        }
        assertNotNull(fitBoard(BoardSize(12, 16), 28.01, 188.0, 6.0, 8.0))
    }
}
