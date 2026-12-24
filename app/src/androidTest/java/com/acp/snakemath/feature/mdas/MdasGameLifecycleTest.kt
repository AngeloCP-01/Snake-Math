package com.acp.snakemath.feature.mdas

import androidx.activity.compose.setContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.game.MdasEngine
import com.acp.snakemath.core.model.*
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.game.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** The real owner and route with a clock the test moves. */
class MdasGameLifecycleTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private lateinit var vm: GameViewModel
    private var now = 0L
    private var exits = 0

    /** A Hard phone round whose apple [ahead] is eaten by the first move right. A new round is ordinary. */
    private fun rules(ahead: Int = 11, lives: Int = 5): RoundRules {
        val config = MdasConfig.phone(MdasDifficulty.HARD)
        val cells = listOf(GridPoint(8, 8), GridPoint(0, 0), GridPoint(0, 1))
        val round = MdasEngine.create(config, { 0 }, { 0 }).copy(
            question = MathQuestion(MIXED, 11, listOf(16, 11, 13)),
            answers = listOf(11, 16, 13).sortedByDescending { it == ahead }
                .zip(cells) { value, cell -> AnswerApple(value, cell) },
            lives = lives)
        val ordinary = MdasRules(config, { 0 }, { 0 })
        var first = true
        return object : RoundRules by ordinary {
            override fun create(): RoundState = if (first) round.also { first = false } else ordinary.create()
        }
    }

    private fun host(rules: RoundRules) {
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread {
            vm = GameViewModel(rules, { now })
            rule.activity.viewModelStore.put("clock-game", vm)
            install(rule.activity)
        }
        settle()
    }

    private fun install(activity: MainActivity) {
        activity.setContent { SnakeMathTheme { MdasGameRoute(vm, { exits++ }, { true }) } }
    }

    private fun settle() {
        rule.mainClock.advanceTimeBy(32)
        rule.waitForIdle()
    }

    private fun turnAtNinety() {
        rule.runOnUiThread { vm.turn(Direction.UP, vm.uiState.value.sessionId); now = 90 }
        settle()
    }

    private fun assertFrozen(before: GameUiState) {
        val state = vm.uiState.value
        assertEquals(GamePhase.PAUSED, state.phase)
        assertEquals(before.sessionId, state.sessionId)
        assertSame(before.mdas, state.mdas)
        assertSame(before.history, state.history)
        assertEquals(.375f, state.interval.fractionAt(now), 0f)
    }

    @Test fun backgroundFreezesUntilResume() {
        host(rules()); turnAtNinety()
        val before = vm.uiState.value
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        assertFrozen(before)
        now = 5090
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        settle()
        assertFrozen(before)
        rule.onNodeWithText("RESUME").performClick()
        assertEquals(150L, 240L - vm.uiState.value.interval.elapsedAt(now))
        rule.runOnUiThread { vm.pause(vm.uiState.value.sessionId) }
    }

    @Test fun recreationKeepsTheRound() {
        host(rules()); turnAtNinety()
        val before = vm.uiState.value
        val oldActivity = rule.activity
        rule.activityRule.scenario.recreate()
        rule.activityRule.scenario.onActivity { activity ->
            assertSame(vm, ViewModelProvider(activity)["clock-game", GameViewModel::class.java])
            install(activity)
        }
        settle()
        assertNotSame(oldActivity, rule.activity)
        assertFrozen(before)
        rule.onNodeWithText("PAUSED").assertIsDisplayed()
    }

    @Test fun realSwipeAnswersAQuestion() {
        host(rules())
        val step = 24f * rule.activity.resources.displayMetrics.density
        rule.onNodeWithTag("mdas_board").performTouchInput { down(center); moveBy(Offset(step, 0f)); up() }
        assertEquals(GamePhase.RUNNING, vm.uiState.value.phase)
        rule.runOnUiThread { now = 240 }
        rule.waitUntil(10_000) { vm.uiState.value.mdas.score == 10 }
        settle()
        rule.onNodeWithText("Correct! 5 + 3 × 2 = 11").assertIsDisplayed()
        assertEquals(GamePhase.RUNNING, vm.uiState.value.phase)
        rule.runOnUiThread { vm.pause(vm.uiState.value.sessionId) }
    }

    private fun loseTheLastLife() {
        host(rules(ahead = 16, lives = 1))
        rule.runOnUiThread { vm.turn(Direction.RIGHT, vm.uiState.value.sessionId); now = 240 }
        rule.waitUntil(10_000) { vm.uiState.value.phase == GamePhase.GAME_OVER }
        settle()
    }

    @Test fun lastMistakeShowsResultsAndRetryKeepsTheLevel() {
        loseTheLastLife()
        rule.onNodeWithText("GAME OVER").assertIsDisplayed()
        rule.onNodeWithContentDescription("You ate, orange, 16").assertIsDisplayed()
        rule.onNodeWithContentDescription("Right answer, guava, 11").assertIsDisplayed()
        // The last wrong answer is a committed move: the head stands on that apple's cell.
        assertEquals(GridPoint(8, 8), vm.uiState.value.mdas.snake.first())
        assertEquals(com.acp.snakemath.core.ui.drawing.RoutePoint(8.5, 8.5),
            vm.uiState.value.history.visits.last().point)
        val ended = vm.uiState.value.sessionId
        rule.onNodeWithText("TRY AGAIN").performClick()
        settle()
        val state = vm.uiState.value
        assertNotEquals(ended, state.sessionId)
        assertEquals(GamePhase.READY, state.phase)
        assertEquals(MdasDifficulty.HARD, state.mdas.config.difficulty)
        assertEquals(5, state.mdas.lives)
        assertEquals(0, state.mdas.score)
        rule.onNodeWithText("SWIPE TO MOVE").assertIsDisplayed()
        rule.onNodeWithContentDescription("5 of 5 lives left").assertIsDisplayed()
    }

    @Test fun backFromResultsGoesHomeOnce() {
        loseTheLastLife()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        assertEquals(1, exits)
    }
}
