package com.acp.snakemath.core.game

import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.CoinField
import com.acp.snakemath.core.model.GoldCoin
import com.acp.snakemath.core.model.GridPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class GoldCoinRulesTest {
    private val board = BoardSize(3, 2)
    private val noDraw: (Int) -> Int = { error("Unexpected draw with bound $it") }
    /** The roll comes first, then the cell. */
    private fun draws(roll: Int, cell: Int = 0): (Int) -> Int = { bound -> if (bound == 100) roll else cell }

    private fun advance(field: CoinField, millis: Long, taken: Set<GridPoint> = emptySet(),
        choose: (Int) -> Int = noDraw) = GoldCoinRules.advanceWindow(field, millis, board, taken, choose)

    @Test fun nothingHappensBeforeTheFirstCheck() {
        val field = CoinField()
        assertSame(field, advance(field, 0))
        assertSame(field, advance(field, 19_999))
    }

    @Test fun oneInTwoChecksBringsACoinForEightSeconds() {
        val won = advance(CoinField(), 20_000, choose = draws(49, 4))
        assertEquals(CoinField(GoldCoin(GridPoint(1, 1), 28_000), 40_000), won)
        assertEquals(CoinField(null, 40_000), advance(CoinField(), 20_000, choose = draws(50)))
    }

    @Test fun theCoinStaysUntilItsEightSecondsArePlayed() {
        val field = CoinField(GoldCoin(GridPoint(1, 1), 28_000), 40_000)
        assertSame(field, advance(field, 27_999))
        assertEquals(CoinField(null, 40_000), advance(field, 28_000))
    }

    @Test fun aLateCheckOpensOnlyTheCurrentStretchAndNeverCatchesUp() {
        // 23 s is still inside the first coin's time, so it comes and keeps its end at 28 s.
        assertEquals(CoinField(GoldCoin(GridPoint(0, 0), 28_000), 40_000),
            advance(CoinField(), 23_000, choose = draws(0)))
        // 29 s is past it: no roll, no coin.
        assertEquals(CoinField(null, 40_000), advance(CoinField(), 29_000))
        // Two missed checks give one coin, for the stretch now being played.
        assertEquals(CoinField(GoldCoin(GridPoint(0, 0), 68_000), 80_000),
            advance(CoinField(), 65_000, choose = draws(0)))
    }

    @Test fun theCoinOnlyComesToAFreeCell() {
        val taken = setOf(GridPoint(0, 0), GridPoint(1, 0), GridPoint(2, 0), GridPoint(0, 1))
        var bound = 0
        val field = advance(CoinField(), 20_000, taken) { if (it == 100) 0 else { bound = it; it - 1 } }
        assertEquals(2, bound)
        assertEquals(GridPoint(2, 1), field.coin!!.cell)
    }

    @Test fun aFullBoardGetsNoCoin() {
        val all = (0..2).flatMap { x -> (0..1).map { GridPoint(x, it) } }.toSet()
        val field = advance(CoinField(), 20_000, all, draws(0))
        assertNull(field.coin)
        assertEquals(40_000, field.nextCheckMillis)
    }
}
