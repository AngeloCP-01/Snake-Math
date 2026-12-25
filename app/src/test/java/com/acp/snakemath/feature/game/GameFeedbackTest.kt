package com.acp.snakemath.feature.game

import androidx.lifecycle.ViewModelStore
import com.acp.snakemath.core.game.ClassicEngine
import com.acp.snakemath.core.game.MdasEngine
import com.acp.snakemath.core.model.*
import com.acp.snakemath.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.*
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GameFeedbackTest {
    @get:Rule val main = MainDispatcherRule()
    private val stores = mutableListOf<ViewModelStore>()
    private fun gameTest(body: suspend TestScope.() -> Unit) = runTest {
        try { body() } finally { stores.forEach { it.clear() } }
    }
    private val clock = { main.dispatcher.scheduler.currentTime }

    private fun GameViewModel.startTestOwner(): GameViewModel {
        stores += ViewModelStore().apply { put("game", this@startTestOwner) }
        setForegroundEligible(true)
        return this
    }
    private fun GameViewModel.start(direction: Direction = Direction.RIGHT) = turn(direction, uiState.value.sessionId)

    private val someBoard = ClassicConfig.across(BoardSize(12, 16), headX = 7)

    private fun classic(config: ClassicConfig = someBoard, choose: (Int) -> Int = { 0 }) =
        GameViewModel(config, clock, choose).startTestOwner()

    /** One cricket one move ahead of the snake, and an apple far from it. */
    private fun cricketAhead(): GameViewModel {
        val config = someBoard
        val round = ClassicEngine.create(config, enableCrickets = true) { 0 }
            .copy(cricketGroup = CricketGroup(listOf(Cricket(1, GridPoint(8, 8), hopStep = 2))))
        val rules = object : RoundRules by ClassicRules(config, { 0 }, enableCrickets = true) {
            override fun create(): RoundState = round
        }
        return GameViewModel(rules, clock).startTestOwner()
    }

    /** A Hard round asking 5 + 3 × 2, with the apple worth [ahead] one move in front of the head. */
    private fun mdas(ahead: Int, lives: Int = 5): GameViewModel {
        val config = MdasConfig.phone(MdasDifficulty.HARD)
        val cells = listOf(GridPoint(8, 8), GridPoint(0, 0), GridPoint(0, 1))
        val round = MdasEngine.create(config, { 0 }, { 0 }).copy(
            question = MathQuestion(MathExpression(listOf(5, 3, 2), listOf(MathOperator.ADD, MathOperator.MULTIPLY)),
                11, listOf(16, 11, 13)),
            answers = listOf(11, 16, 13).sortedByDescending { it == ahead }
                .zip(cells) { value, cell -> AnswerApple(value, cell) },
            lives = lives)
        val rules = object : RoundRules by MdasRules(config, { 0 }, { 0 }) {
            override fun create(): RoundState = round
        }
        return GameViewModel(rules, clock).startTestOwner()
    }

    private fun TestScope.collect(owner: GameViewModel): MutableList<GameFeedback> {
        val heard = mutableListOf<GameFeedback>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            playFeedback(owner.uiState) { heard += it }
        }
        return heard
    }

    private fun TestScope.move() { advanceTimeBy(240); runCurrent() }

    @Test fun appleAndCricketDiffer() = gameTest {
        var selection = 0
        // Free-cell choice 101 puts the first apple directly ahead of the snake.
        val apple = classic(choose = { if (selection++ == 0) 101 else 0 })
        val appleHeard = collect(apple)
        apple.start(); move()
        assertEquals(10, apple.uiState.value.classic.score)
        assertEquals(listOf(GameFeedback.EAT), appleHeard)
        move()
        assertEquals(listOf(GameFeedback.EAT), appleHeard)

        val cricket = cricketAhead()
        val cricketHeard = collect(cricket)
        cricket.start(); move()
        assertEquals(20, cricket.uiState.value.classic.score)
        assertEquals(listOf(GameFeedback.CRICKET), cricketHeard)
        move()
        assertEquals(listOf(GameFeedback.CRICKET), cricketHeard)
    }

    /** A round whose gold coin lies one move ahead. */
    private fun coinAhead(rules: (ClassicConfig) -> RoundRules, round: RoundState) =
        GameViewModel(object : RoundRules by rules(someBoard) {
            override fun create(): RoundState = round
        }, clock).startTestOwner()

    @Test fun theGoldCoinSoundsLikeACricketInBothModes() = gameTest {
        val coin = CoinField(GoldCoin(GridPoint(8, 8), 60_000), 80_000)
        val config = someBoard
        val classic = coinAhead({ ClassicRules(it, { 0 }, chooseCoin = { 0 }) },
            ClassicEngine.create(config) { 0 }.copy(coinField = coin))
        val apart = listOf(GridPoint(0, 0), GridPoint(0, 1), GridPoint(0, 2))
        val random = kotlin.random.Random(1)
        val asked = MdasEngine.create(MdasConfig.phone(MdasDifficulty.EASY), random::nextInt, random::nextInt)
        val math = coinAhead({ MdasRules(MdasConfig.phone(MdasDifficulty.EASY), { 0 }, { 0 }, chooseCoin = { 0 }) },
            asked.copy(answers = asked.answers.zip(apart) { answer, cell -> AnswerApple(answer.value, cell) },
                coinField = coin))
        for (owner in listOf(classic, math)) {
            val heard = collect(owner)
            owner.start(); move()
            assertEquals(5, owner.uiState.value.round.coins)
            assertEquals(0, owner.uiState.value.round.score)
            assertEquals(listOf(GameFeedback.CRICKET), heard)
            move()
            assertEquals(listOf(GameFeedback.CRICKET), heard)
        }
    }

    @Test fun fatalMoveIsGameOver() = gameTest {
        val config = ClassicConfig(BoardSize(4, 4), listOf(GridPoint(1,1), GridPoint(0,1),
            GridPoint(0,0), GridPoint(1,0), GridPoint(2,0), GridPoint(2,1)), Direction.RIGHT)
        val owner = classic(config)
        val heard = collect(owner)
        owner.start(Direction.UP); move()
        assertEquals(GamePhase.GAME_OVER, owner.uiState.value.phase)
        assertEquals(listOf(GameFeedback.GAME_OVER), heard)
    }

    @Test fun fullBoardIsCompleted() = gameTest {
        val config = ClassicConfig(BoardSize(3,3), listOf(GridPoint(1,0), GridPoint(0,0),
            GridPoint(0,1), GridPoint(0,2), GridPoint(1,2), GridPoint(2,2), GridPoint(2,1), GridPoint(1,1)), Direction.RIGHT)
        val owner = classic(config)
        val heard = collect(owner)
        owner.start(); move()
        assertEquals(GamePhase.COMPLETED, owner.uiState.value.phase)
        assertEquals(listOf(GameFeedback.COMPLETED), heard)
    }

    @Test fun rightAndWrongAnswers() = gameTest {
        val right = mdas(ahead = 11)
        val rightHeard = collect(right)
        right.start(); move()
        assertEquals(listOf(GameFeedback.EAT), rightHeard)

        val wrong = mdas(ahead = 16)
        val wrongHeard = collect(wrong)
        wrong.start(); move()
        assertEquals(GamePhase.RUNNING, wrong.uiState.value.phase)
        assertEquals(listOf(GameFeedback.MISTAKE), wrongHeard)
    }

    @Test fun lastWrongAnswerIsOnlyGameOver() = gameTest {
        val owner = mdas(ahead = 16, lives = 1)
        val heard = collect(owner)
        owner.start(); move()
        assertEquals(listOf(GameFeedback.GAME_OVER), heard)
    }

    @Test fun turnsPauseResumeAndRestartAreSilent() = gameTest {
        var selection = 0
        val owner = classic(choose = { if (selection++ == 0) 101 else 0 })
        val heard = collect(owner)
        val id = owner.uiState.value.sessionId
        owner.start(); owner.start(Direction.UP)
        owner.pause(id); owner.resume(id)
        assertEquals(emptyList<GameFeedback>(), heard)

        move()
        assertEquals(10, owner.uiState.value.classic.score)
        heard.clear()
        owner.pause(id); owner.resume(id)
        owner.restart(id)
        assertEquals(0, owner.uiState.value.classic.score)
        move()
        assertEquals(emptyList<GameFeedback>(), heard)
    }

    @Test fun lateCollectorStaysSilent() = gameTest {
        var selection = 0
        val owner = classic(choose = { if (selection++ == 0) 101 else 0 })
        owner.start(); move()
        assertEquals(10, owner.uiState.value.classic.score)
        val heard = collect(owner)
        runCurrent()
        assertEquals(emptyList<GameFeedback>(), heard)
    }
}
