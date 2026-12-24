package com.acp.snakemath.feature.game

import androidx.lifecycle.ViewModelStore
import com.acp.snakemath.core.game.MdasEngine
import com.acp.snakemath.core.model.*
import com.acp.snakemath.core.ui.drawing.SnakeRenderPose
import com.acp.snakemath.core.ui.drawing.buildSnakeGeometry
import com.acp.snakemath.data.repository.BestScoreRepository
import com.acp.snakemath.data.repository.BestScoresState
import com.acp.snakemath.testutil.FakeBestScoreRepository
import com.acp.snakemath.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MdasGameViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private val stores = mutableListOf<ViewModelStore>()
    private fun gameTest(body: suspend TestScope.() -> Unit) = runTest {
        try { body() } finally { stores.forEach { it.clear() } }
    }
    private val clock = { main.dispatcher.scheduler.currentTime }

    private fun owner(rules: RoundRules = rules(), bestScores: BestScoreRepository? = null): GameViewModel =
        GameViewModel(rules, clock, bestScores = bestScores).startTestOwner()

    private fun GameViewModel.startTestOwner(): GameViewModel {
        stores += ViewModelStore().apply { put("game", this@startTestOwner) }
        setForegroundEligible(true)
        return this
    }
    private fun GameViewModel.start(direction: Direction = Direction.RIGHT) = turn(direction, uiState.value.sessionId)

    /** A Hard round asking 5 + 3 × 2, with the apple worth [ahead] one move in front of the head. */
    private fun rules(ahead: Int = 11, lives: Int = 5): RoundRules {
        val config = MdasConfig.phone(MdasDifficulty.HARD)
        val cells = listOf(GridPoint(8, 8), GridPoint(0, 0), GridPoint(0, 1))
        val round = MdasEngine.create(config, { 0 }, { 0 }).copy(
            question = MathQuestion(MathExpression(listOf(5, 3, 2), listOf(MathOperator.ADD, MathOperator.MULTIPLY)),
                11, listOf(16, 11, 13)),
            answers = listOf(11, 16, 13).sortedByDescending { it == ahead }
                .zip(cells) { value, cell -> AnswerApple(value, cell) },
            lives = lives)
        return object : RoundRules by MdasRules(config, { 0 }, { 0 }) {
            override fun create(): RoundState = round
        }
    }

    /** The prepared round once, then whatever the MDAS rules create. */
    private fun preparedFirst(ahead: Int, lives: Int): RoundRules {
        val prepared = rules(ahead, lives)
        val real = MdasRules(MdasConfig.phone(MdasDifficulty.HARD), { 0 }, { 0 })
        var used = false
        return object : RoundRules by real {
            override fun create(): RoundState = if (used) real.create() else prepared.create().also { used = true }
        }
    }

    @Test fun readyWaitsForTheFirstSwipe() = gameTest {
        for (difficulty in MdasDifficulty.entries) {
            for (config in listOf(MdasConfig.phone(difficulty), MdasConfig.tablet(difficulty))) {
                val vm = GameViewModel(config, clock, { 0 }, { 0 }).startTestOwner()
                val initial = vm.uiState.value
                val head = GridPoint(if (config.board.columns == 12) 7 else 11, 8)
                assertEquals(GamePhase.READY, initial.phase)
                assertEquals(difficulty, initial.mdas.config.difficulty)
                assertEquals(config.board, initial.mdas.board)
                assertEquals(head, initial.mdas.snake.first())
                assertEquals(5, initial.mdas.lives)
                assertNull(initial.best)
                assertNull(initial.grassSeed)
                assertNull(initial.interval.startedAtMillis)
                vm.start(Direction.LEFT)
                advanceTimeBy(1000); runCurrent()
                assertSame(initial, vm.uiState.value)
                vm.start()
                advanceTimeBy(239); runCurrent()
                assertEquals(head, vm.uiState.value.mdas.snake.first())
                advanceTimeBy(1); runCurrent()
                assertEquals(GridPoint(head.x + 1, 8), vm.uiState.value.mdas.snake.first())
                vm.leave(vm.uiState.value.sessionId)
            }
        }
    }

    @Test fun correctAnswerPublishesOnce() = gameTest {
        val vm = owner()
        val states = mutableListOf<GameUiState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect { states.add(it) } }
        vm.start()
        val before = vm.uiState.value
        val published = states.size
        advanceTimeBy(239); runCurrent()
        assertEquals(published, states.size)
        advanceTimeBy(1); runCurrent()
        assertEquals(published + 1, states.size)
        val after = states.last()
        assertEquals(10, after.mdas.score)
        assertEquals(4, after.mdas.snake.size)
        assertEquals(2, after.mdas.questionNumber)
        assertEquals(after.mdas.question.options, after.mdas.answers.map { it.value })
        assertNotEquals(before.mdas.answers, after.mdas.answers)
        assertEquals(240L, after.interval.startedAtMillis)
        assertEquals(0L, after.interval.elapsedAt(currentTime))
        assertEquals(before.history.headOrdinal + 1, after.history.headOrdinal)
    }

    @Test fun wrongAnswerKeepsPlaying() = gameTest {
        val vm = owner(rules(ahead = 16)); vm.start()
        advanceTimeBy(240); runCurrent()
        val after = vm.uiState.value
        assertEquals(4, after.mdas.lives)
        assertEquals(3, after.mdas.snake.size)
        assertEquals(0, after.mdas.score)
        assertEquals(GamePhase.RUNNING, after.phase)
        assertEquals(16, checkNotNull(after.mdas.lastAnswer).chosenValue)
        advanceTimeBy(239); runCurrent()
        assertSame(after, vm.uiState.value)
        advanceTimeBy(1); runCurrent()
        assertEquals(after.history.headOrdinal + 1, vm.uiState.value.history.headOrdinal)
    }

    @Test fun finalWrongAnswerIsCommitted() = gameTest {
        val vm = owner(rules(ahead = 16, lives = 1)); vm.start()
        val before = vm.uiState.value
        advanceTimeBy(240); runCurrent()
        val after = vm.uiState.value
        assertEquals(GamePhase.GAME_OVER, after.phase)
        assertEquals(GridPoint(8, 8), after.mdas.snake.first())
        assertEquals(before.history.headOrdinal + 1, after.history.headOrdinal)
        assertNull(after.mdas.plannedMove)
        fun drawn(state: GameUiState) = buildSnakeGeometry(SnakeRenderPose(state.history, state.mdas.direction,
            state.mdas.plannedMove, state.firstInterval), 1f)
        assertEquals(drawn(before).samples.last().point, drawn(after).samples.last().point)
        assertEquals(drawn(before).headAngleRadians, drawn(after).headAngleRadians, 1e-9)
        advanceTimeBy(1000); runCurrent()
        assertSame(after, vm.uiState.value)
    }

    @Test fun pauseAndBackgroundKeepTheRound() = gameTest {
        val vm = owner(); vm.start()
        advanceTimeBy(90); runCurrent()
        val before = vm.uiState.value
        val id = before.sessionId
        vm.pause(id)
        val paused = vm.uiState.value
        assertEquals(GamePhase.PAUSED, paused.phase)
        assertEquals(.375f, paused.interval.fractionAt(currentTime), 0f)
        assertSame(before.mdas, paused.mdas)
        assertSame(before.history, paused.history)
        vm.setForegroundEligible(false); advanceTimeBy(5000); runCurrent()
        vm.resume(id); assertEquals(GamePhase.PAUSED, vm.uiState.value.phase)
        vm.setForegroundEligible(true)
        assertEquals(GamePhase.PAUSED, vm.uiState.value.phase)
        vm.resume(id); advanceTimeBy(149); runCurrent()
        assertSame(before.mdas, vm.uiState.value.mdas)
        advanceTimeBy(1); runCurrent()
        assertEquals(10, vm.uiState.value.mdas.score)
    }

    @Test fun pauseBeforeTheFirstSwipeReturnsToReady() = gameTest {
        val vm = owner()
        val id = vm.uiState.value.sessionId
        vm.pause(id)
        assertEquals(GamePhase.PAUSED, vm.uiState.value.phase)
        vm.resume(id)
        assertEquals(GamePhase.READY, vm.uiState.value.phase)
        assertNull(vm.uiState.value.interval.startedAtMillis)
    }

    @Test fun restartKeepsTheLevel() = gameTest {
        for ((lives, ended) in listOf(5 to GamePhase.RUNNING, 1 to GamePhase.GAME_OVER)) {
            val vm = owner(preparedFirst(ahead = if (lives == 1) 16 else 11, lives = lives))
            vm.start()
            advanceTimeBy(240); runCurrent()
            assertEquals(ended, vm.uiState.value.phase)
            val id = vm.uiState.value.sessionId
            vm.restart(id)
            val fresh = vm.uiState.value
            assertNotEquals(id, fresh.sessionId)
            assertEquals(GamePhase.READY, fresh.phase)
            assertEquals(MdasDifficulty.HARD, fresh.mdas.config.difficulty)
            assertEquals(5, fresh.mdas.lives)
            assertEquals(0, fresh.mdas.score)
            assertNull(fresh.mdas.lastAnswer)
            vm.turn(Direction.RIGHT, id)
            advanceTimeBy(1000); runCurrent()
            assertSame(fresh, vm.uiState.value)
        }
    }

    @Test fun leavingStopsTheRound() = gameTest {
        val vm = owner(); vm.start()
        val id = vm.uiState.value.sessionId
        assertTrue(vm.leave(id))
        val left = vm.uiState.value
        advanceTimeBy(1000); runCurrent()
        vm.turn(Direction.UP, id)
        assertSame(left, vm.uiState.value)
    }

    @Test fun mdasBestIsSavedSeparately() = gameTest {
        for ((saved, expected) in listOf(0 to 10, 40 to 40)) {
            val scores = FakeBestScoreRepository(BestScoresState.Ready(BestScores(classic = 500, mdas = saved)))
            val vm = owner(bestScores = scores)
            assertEquals(saved, vm.uiState.value.best)
            assertEquals(saved, vm.uiState.value.previousBest)
            vm.start()
            advanceTimeBy(240); runCurrent()
            assertEquals(listOf(GameMode.MDAS to 10), scores.submissions)
            assertEquals(expected, vm.uiState.value.best)
            assertEquals(if (saved == 0) 0 else null, vm.uiState.value.beatenBest)
            vm.leave(vm.uiState.value.sessionId)
        }
    }
}
