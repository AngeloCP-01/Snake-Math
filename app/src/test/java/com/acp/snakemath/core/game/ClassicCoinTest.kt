package com.acp.snakemath.core.game

import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.model.ClassicState
import com.acp.snakemath.core.model.ClassicStatus
import com.acp.snakemath.core.model.CoinField
import com.acp.snakemath.core.model.Cricket
import com.acp.snakemath.core.model.CricketGroup
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GoldCoin
import com.acp.snakemath.core.model.GridPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ClassicCoinTest {
    private val noDraw: (Int) -> Int = { error("Unexpected draw with bound $it") }
    /** Head at (7, 8) heading right, apple at (0, 0). */
    // A board of its own: these rules do not depend on the profile.
    private val config = ClassicConfig.across(BoardSize(12, 16), headX = 7)
    private val ahead = GridPoint(8, 8)

    private fun ready(crickets: Boolean = false, coins: Boolean = true): ClassicState =
        ClassicEngine.create(config, enableCrickets = crickets, enableGoldCoins = coins) { 0 }

    private fun run(state: ClassicState, direction: Direction = state.direction) =
        ClassicEngine.turn(state, direction)

    private fun tick(state: ClassicState, millis: Long = 240, apple: (Int) -> Int = { 0 },
        cricket: (Int) -> Int = { 99 }, coin: (Int) -> Int = noDraw) =
        ClassicEngine.tick(state, millis, apple, cricket, { 0 }, coin)

    private fun ClassicState.withCoin(cell: GridPoint, expires: Long = 28_000) =
        copy(coinField = CoinField(GoldCoin(cell, expires), 40_000))

    @Test fun goldCoinsAreOffUnlessAskedFor() {
        assertNull(ready(coins = false).coinField)
        assertNull(ClassicEngine.create(config) { 0 }.coinField)
        assertEquals(CoinField(), ready().coinField)
        assertEquals(0, ready().coins)
        // Without them a round runs on past a check and draws nothing.
        assertNull(tick(run(ready(coins = false)), millis = 20_000).goldCoin)
    }

    @Test fun anAppleGivesOneCoin() {
        val after = tick(run(ready().copy(apple = ahead)))
        assertEquals(1, after.coins)
        assertEquals(10, after.score)
    }

    @Test fun aCricketGivesNoCoin() {
        val state = ready().copy(cricketGroup = CricketGroup(listOf(Cricket(1, ahead))))
        val after = tick(run(state))
        assertEquals(20, after.score)
        assertEquals(0, after.coins)
    }

    @Test fun theGoldCoinGivesFiveAndNothingElse() {
        val state = ready().withCoin(ahead)
        val running = run(state)
        val plain = checkNotNull(run(ready()).plannedMove)
        assertEquals(plain, running.plannedMove)
        val after = tick(running)
        assertEquals(5, after.coins)
        assertEquals(0, after.score)
        assertEquals(0, after.pendingGrowth)
        assertEquals(3, after.snake.size)
        assertEquals(state.apple, after.apple)
        assertNull(after.goldCoin)
        assertEquals(40_000, after.coinField!!.nextCheckMillis)
    }

    @Test fun coinsAddUpOverARound() {
        var state = tick(run(ready().copy(apple = ahead).withCoin(GridPoint(9, 8))), apple = { 0 })
        state = tick(state, millis = 480)
        assertEquals(6, state.coins)
    }

    @Test fun aCoinCaughtAtItsLastMomentCounts() {
        val after = tick(run(ready().withCoin(ahead, expires = 28_000)), millis = 28_000)
        assertEquals(5, after.coins)
        val missed = tick(run(ready().withCoin(GridPoint(2, 2), expires = 28_000)), millis = 28_000)
        assertNull(missed.goldCoin)
        assertEquals(0, missed.coins)
    }

    @Test fun theCoinIsCaughtAcrossAnEdge() {
        val snake = (11 downTo 9).map { GridPoint(it, 8) }
        val edge = ClassicConfig(config.board, snake, Direction.RIGHT)
        val state = ClassicEngine.create(edge, enableCrickets = false, enableGoldCoins = true) { 0 }
            .withCoin(GridPoint(0, 8))
        assertEquals(5, tick(run(state)).coins)
    }

    @Test fun theCoinComesToAFreeCellAwayFromSnakeAppleCricketsAndTheNextCell() {
        val board = config.board
        val hopping = Cricket(1, GridPoint(2, 2), target = GridPoint(3, 3), hopStep = 0)
        val state = ready(crickets = true).copy(cricketGroup = CricketGroup(listOf(hopping),
            nextCheckMillis = 30_000, expiresAtMillis = 40_000))
        var offered = 0
        // Every free cell in turn, so none that is taken can be among them.
        val seen = mutableListOf<GridPoint>()
        var index = 0
        do {
            val after = ClassicEngine.tick(run(state), 20_000, noDraw, { 0 }, { 0 }) {
                if (it == 100) 0 else { offered = it; index }
            }
            val coin = checkNotNull(after.goldCoin).cell
            val taken = after.snake.toSet() + after.apple!! + board.neighbor(after.snake.first(), Direction.RIGHT) +
                after.cricketGroup!!.crickets.flatMap { it.reservedCells }
            assertEquals("Coin on a taken cell $coin", false, coin in taken)
            seen += coin
        } while (++index < offered)
        assertEquals(offered, seen.toSet().size)
    }

    @Test fun aNewAppleAvoidsTheCoin() {
        val state = ready().copy(apple = ahead).withCoin(GridPoint(0, 0))
        val after = tick(run(state))
        assertEquals(GridPoint(1, 0), after.apple)
        assertEquals(GridPoint(0, 0), after.goldCoin!!.cell)
    }

    @Test fun newCricketsAndHopsAvoidTheCoin() {
        // The apple is at (0, 0), so without the coin the first free cell is (1, 0).
        val coin = GridPoint(1, 0)
        val spawned = ClassicEngine.tick(run(ready(crickets = true)
            .copy(coinField = CoinField(GoldCoin(coin, 48_000), 60_000))), 15_000, noDraw, { 0 }, { 0 }, noDraw)
        assertEquals(GridPoint(2, 0), spawned.cricketGroup!!.crickets.single().source)
        // Around a cricket at (1, 1) the first open hop is up to (1, 0), which is now the coin's.
        val grounded = ready(crickets = true).withCoin(coin).copy(cricketGroup =
            CricketGroup(listOf(Cricket(1, GridPoint(1, 1), hopStep = 3)), nextCheckMillis = 90_000, expiresAtMillis = 80_000))
        val hopped = ClassicEngine.tick(run(grounded), 240, noDraw, noDraw, { 0 }, noDraw)
        assertEquals(GridPoint(0, 1), hopped.cricketGroup!!.crickets.single().target)
    }

    @Test fun theLastFreeCellGoesToTheAppleAndTheCoinLeaves() {
        // Three of four cells are the snake after eating, so only the coin's cell is left for the new apple.
        val board = BoardSize(2, 2)
        val config = ClassicConfig(board, listOf(GridPoint(1, 0), GridPoint(0, 0)), Direction.RIGHT)
        val state = ClassicEngine.create(config, enableCrickets = false, enableGoldCoins = true) { 0 }
            .copy(apple = GridPoint(1, 1)).withCoin(GridPoint(0, 1))
        val after = tick(run(state, Direction.DOWN))
        assertEquals(GridPoint(0, 1), after.apple)
        assertNull(after.goldCoin)
        assertEquals(1, after.coins)
    }

    @Test fun aFullBoardStillCompletes() {
        val board = BoardSize(2, 2)
        val config = ClassicConfig(board, listOf(GridPoint(1, 0), GridPoint(0, 0), GridPoint(0, 1)),
            Direction.RIGHT)
        val state = ClassicEngine.create(config, enableCrickets = false, enableGoldCoins = true) { 0 }
        assertEquals(GridPoint(1, 1), state.apple)
        val after = tick(run(state, Direction.DOWN))
        assertEquals(ClassicStatus.COMPLETED, after.status)
        assertNull(after.goldCoin)
        assertEquals(1, after.coins)
    }

    @Test fun aLostRoundKeepsItsCoins() {
        val snake = listOf(GridPoint(1, 1), GridPoint(0, 1), GridPoint(0, 0), GridPoint(1, 0), GridPoint(2, 0),
            GridPoint(2, 1))
        val state = ClassicEngine.create(ClassicConfig(config.board, snake, Direction.RIGHT), enableCrickets = false,
            enableGoldCoins = true) { 5 }.copy(coins = 7)
        val lost = tick(run(state, Direction.UP))
        assertEquals(ClassicStatus.GAME_OVER, lost.status)
        assertEquals(7, lost.coins)
    }

    @Test fun theRunningRoundBringsItsFirstCoinAfterTwentySeconds() {
        val before = tick(run(ready()), millis = 19_999)
        assertNull(before.goldCoin)
        val after = tick(before, millis = 20_000, coin = { 0 })
        assertNotNull(after.goldCoin)
        assertEquals(28_000, after.goldCoin!!.expiresAtMillis)
    }
}
