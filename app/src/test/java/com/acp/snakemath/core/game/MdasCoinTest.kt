package com.acp.snakemath.core.game

import com.acp.snakemath.core.model.*
import com.acp.snakemath.core.model.Direction.RIGHT
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class MdasCoinTest {
    private val noDraws: (Int) -> Int = { error("No draw expected") }
    private val question = MathQuestion(
        MathExpression(listOf(5, 3, 2), listOf(MathOperator.ADD, MathOperator.MULTIPLY)), 11, listOf(16, 11, 13))
    private val ahead = GridPoint(8, 8)
    private val away = listOf(GridPoint(0, 1), GridPoint(0, 2))

    /** A ready round with the fruit worth [underTest] at [at] and the other two out of the way. */
    private fun round(underTest: Int = 11, at: GridPoint = ahead, difficulty: MdasDifficulty = MdasDifficulty.HARD,
        lives: Int = 5): MdasState {
        val random = Random(25)
        val config = MdasConfig(MdasConfig.phone(difficulty).start, difficulty, startingLives = lives)
        val others = (question.options - underTest).zip(away) { value, cell -> AnswerApple(value, cell) }
        return MdasEngine.create(config, random::nextInt, random::nextInt, enableGoldCoins = true)
            .copy(question = question, answers = listOf(AnswerApple(underTest, at)) + others)
    }

    private fun MdasState.withCoin(cell: GridPoint) =
        copy(coinField = CoinField(GoldCoin(cell, 28_000), 40_000))

    private fun tick(state: MdasState, millis: Long = 240, coin: (Int) -> Int = noDraws): MdasState {
        val random = Random(25)
        return MdasEngine.tick(state, millis, random::nextInt, random::nextInt, coin)
    }

    @Test fun aRightAnswerGivesCoinsByLevel() {
        for ((difficulty, coins) in listOf(MdasDifficulty.EASY to 1, MdasDifficulty.MEDIUM to 2,
            MdasDifficulty.HARD to 3)) {
            val after = tick(MdasEngine.turn(round(difficulty = difficulty), RIGHT))
            assertEquals("$difficulty", coins, after.coins)
            assertEquals(10, after.score)
        }
    }

    @Test fun aWrongAnswerGivesNone() {
        assertEquals(0, tick(MdasEngine.turn(round(underTest = 16), RIGHT)).coins)
        val last = tick(MdasEngine.turn(round(underTest = 16, lives = 1).copy(coins = 4), RIGHT))
        assertEquals(MdasStatus.GAME_OVER, last.status)
        assertEquals(4, last.coins)
    }

    @Test fun goldCoinsAreOffUnlessAskedFor() {
        val random = Random(25)
        val state = MdasEngine.create(MdasConfig.phone(MdasDifficulty.EASY), random::nextInt, random::nextInt)
        assertNull(state.coinField)
        assertEquals(CoinField(), round().coinField)
    }

    @Test fun theGoldCoinGivesFiveAndChangesNothingElse() {
        val state = round(at = GridPoint(2, 2)).withCoin(ahead)
        val running = MdasEngine.turn(state, RIGHT)
        assertEquals(PlannedMove(RIGHT, ahead, grows = false, hitsBody = false, collectsApple = false),
            running.plannedMove)
        val after = MdasEngine.tick(running, 240, noDraws, noDraws, noDraws)
        assertEquals(5, after.coins)
        assertEquals(0, after.score)
        assertEquals(5, after.lives)
        assertEquals(3, after.snake.size)
        assertEquals(state.question, after.question)
        assertEquals(1, after.questionNumber)
        assertEquals(state.answers, after.answers)
        assertNull(after.lastAnswer)
        assertNull(after.goldCoin)
    }

    @Test fun newAnswersAvoidTheCoin() {
        val coin = GridPoint(5, 5)
        for (seed in 1..300) {
            val random = Random(seed)
            val running = MdasEngine.turn(round().withCoin(coin), RIGHT)
            val after = MdasEngine.tick(running, 240, random::nextInt, random::nextInt, noDraws)
            assertEquals(2, after.questionNumber)
            assertEquals(coin, after.goldCoin!!.cell)
            assertFalse("Seed $seed put an answer on the coin", after.answers.any { it.cell == coin })
        }
    }

    @Test fun theCoinComesToACellFreeOfSnakeAnswersAndTheNextCell() {
        val running = MdasEngine.turn(round(at = GridPoint(2, 2)), RIGHT)
        var offered = 0
        var index = 0
        do {
            val after = MdasEngine.tick(running, 20_000, noDraws, noDraws) {
                if (it == 100) 0 else { offered = it; index }
            }
            val taken = after.snake.toSet() + after.answers.map { it.cell } +
                after.board.neighbor(after.snake.first(), RIGHT)
            assertFalse(after.goldCoin!!.cell in taken)
        } while (++index < offered)
        // 192 cells less three of snake, three answers and the next cell.
        assertEquals(185, offered)
    }

    @Test fun theOldTickStillWorksWithoutAClock() {
        val random = Random(25)
        val after = MdasEngine.tick(MdasEngine.turn(round().withCoin(GridPoint(4, 4)), RIGHT),
            random::nextInt, random::nextInt)
        assertEquals(3, after.coins)
        assertEquals(GridPoint(4, 4), after.goldCoin!!.cell)
    }
}
