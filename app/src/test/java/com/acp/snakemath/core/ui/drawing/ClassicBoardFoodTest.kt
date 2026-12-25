package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.BoardTheme
import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.model.Cricket
import com.acp.snakemath.core.model.GridPoint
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
        val routes = listOf(
            GridPoint(0, 0) to GridPoint(1, 0),
            GridPoint(lastColumn, 0) to GridPoint(lastColumn, 1),
            GridPoint(0, lastRow - 1) to GridPoint(0, lastRow),
            GridPoint(lastColumn, lastRow) to GridPoint(lastColumn - 1, lastRow),
        )
        for (critter in ClassicCritter.entries) for ((start, end) in routes) for (step in 0..1) {
            val hop = ClassicCricketHop(Cricket(1, start, end, step))
            for (frame in 0..20) {
                val phase = frame / 20f
                val x = critterX(critter, hop, phase, board)
                val y = critterY(critter, hop, phase, board)
                assertTrue(x - critter.halfWidth >= 0f && x + critter.halfWidth <= board.columns)
                assertTrue(y + critter.top >= 0f && y + critter.bottom <= board.rows)
            }
        }
    }

    @Test fun everyCritterRisesVisiblyAtTheTopIncludingInPlace() {
        val source = GridPoint(3, 0)
        for (target in listOf(source, GridPoint(4, 0))) {
            val takeoff = ClassicCricketHop(Cricket(1, source, target, hopStep = 0))
            val landing = ClassicCricketHop(Cricket(1, source, target, hopStep = 1))
            for (critter in ClassicCritter.entries) {
                val rest = critterY(critter, takeoff, 0f, board)
                val apex = critterY(critter, takeoff, 1f, board)
                assertTrue("$critter rises above its takeoff", rest - apex >= .14f)
                assertTrue("$critter fits above the apex", apex + critter.top >= -.0001f)
                assertEquals(apex, critterY(critter, landing, 0f, board), .00001f)
                assertEquals(rest, critterY(critter, landing, 1f, board), .00001f)
            }
        }
    }
}
