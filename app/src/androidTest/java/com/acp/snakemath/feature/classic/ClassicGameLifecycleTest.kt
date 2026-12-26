package com.acp.snakemath.feature.classic

import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.*
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.game.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class ClassicGameLifecycleTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private lateinit var vm: GameViewModel
    private var now = 0L
    private var exits = 0
    private val window = FakeWindow()
    private fun host(config: ClassicConfig = ClassicConfig.phone(), choose: (Int) -> Int = { 0 }) {
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread {
            vm = GameViewModel(config, { now }, choose)
            rule.activity.viewModelStore.put("clock-game",vm)
            install(rule.activity)
        }
        rule.mainClock.advanceTimeByFrame(); rule.waitForIdle()
    }
    @Test fun grownDefaultPauseRestartAndResultsRetryRestoreThreeCellsOnBothProfiles() {
        for (config in listOf(ClassicConfig.phone(), ClassicConfig.tablet())) {
            val choices = if (config.board.columns == 12) listOf(125, 116, 115, 0) else listOf(169, 152, 151, 0)
            var selection = 0
            now = 0L
            host(config) { choices.getOrElse(selection++) { 0 } }
            val initial = vm.uiState.value
            assertEquals(3, initial.classic.snake.size)
            rule.runOnUiThread {
                vm.turn(Direction.RIGHT, initial.sessionId)
                vm.turn(Direction.UP, initial.sessionId)
                now = 240
            }
            rule.waitUntil(10_000) { vm.uiState.value.classic.score == 10 }
            rule.runOnUiThread { vm.pause(vm.uiState.value.sessionId) }
            rule.mainClock.advanceTimeBy(32); rule.waitForIdle()
            val grown = vm.uiState.value
            assertEquals(4, grown.classic.snake.size)
            rule.onNodeWithText("RESTART").performClick()
            rule.mainClock.advanceTimeBy(32); rule.waitForIdle()
            assertFreshThreeCellRestart(initial, grown)
            // Grow through a three-apple square, then hit the retained body.
            // Start another seeded round for a deterministic results Retry.
            selection = 0
            rule.runOnUiThread { vm.restart(vm.uiState.value.sessionId) }
            rule.mainClock.advanceTimeBy(32)
            val fresh = vm.uiState.value
            rule.runOnUiThread {
                vm.turn(Direction.RIGHT, fresh.sessionId)
                vm.turn(Direction.UP, fresh.sessionId)
                now += 240
            }
            rule.waitUntil(10_000) { vm.uiState.value.classic.score == 10 }
            rule.runOnUiThread { vm.turn(Direction.LEFT, fresh.sessionId); now += 240 }
            rule.waitUntil(10_000) { vm.uiState.value.classic.score == 20 }
            rule.runOnUiThread { vm.turn(Direction.DOWN, fresh.sessionId); now += 240 }
            rule.waitUntil(10_000) { vm.uiState.value.classic.score == 30 }
            rule.runOnUiThread { now += 240 }
            rule.waitUntil(10_000) { vm.uiState.value.phase == GamePhase.GAME_OVER }
            rule.mainClock.advanceTimeBy(32); rule.waitForIdle()
            val terminal = vm.uiState.value
            rule.onNodeWithText("TRY AGAIN").performClick()
            rule.mainClock.advanceTimeBy(32); rule.waitForIdle()
            assertFreshThreeCellRestart(initial, terminal)
        }
    }
    private fun assertFreshThreeCellRestart(initial: GameUiState, previous: GameUiState) {
        val state = vm.uiState.value
        assertEquals(initial.classic.snake, state.classic.snake)
        assertEquals(3, state.classic.snake.size)
        assertEquals(0, state.classic.score)
        assertEquals(GamePhase.READY, state.phase)
        assertTrue(state.classic.pendingTurns.isEmpty())
        assertTrue(state.firstInterval)
        assertNull(state.interval.startedAtMillis)
        assertNotEquals(previous.sessionId, state.sessionId)
        assertNotSame(previous.history, state.history)
        assertEquals(state.sessionId, state.history.sessionId)
        rule.onNodeWithText("SWIPE TO MOVE").assertIsDisplayed()
    }
    private fun install(activity: MainActivity) {
        activity.setContent {
            CompositionLocalProvider(LocalWindowInfo provides window) {
                SnakeMathTheme { ClassicGameRoute(vm,{ exits++ },{ true }) }
            }
        }
    }
    private fun startAtNinety() {
        rule.runOnUiThread { vm.turn(Direction.UP,vm.uiState.value.sessionId); now = 90 }
        rule.mainClock.advanceTimeBy(32); rule.waitForIdle()
    }
    @Test fun actualBackgroundFreezesNonzeroPhaseUntilExplicitResume() {
        host(); startAtNinety()
        val before = vm.uiState.value
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        assertEquals(GamePhase.PAUSED,vm.uiState.value.phase)
        assertEquals(.375f,vm.uiState.value.interval.fractionAt(now),0f)
        now = 5090
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        rule.mainClock.advanceTimeBy(32); rule.waitForIdle()
        assertEquals(GamePhase.PAUSED,vm.uiState.value.phase)
        assertSame(before.classic,vm.uiState.value.classic)
        assertSame(before.history,vm.uiState.value.history)
        rule.onNodeWithText("RESUME").performClick()
        assertEquals(150L,240L - vm.uiState.value.interval.elapsedAt(now))
        rule.runOnUiThread { vm.pause(vm.uiState.value.sessionId) }
    }
    /** The notification shade takes the window's focus, but the activity stays resumed. */
    private class FakeWindow : WindowInfo { override var isWindowFocused by mutableStateOf(true) }

    @Test fun aRoundBehindTheNotificationShadeIsPausedUntilExplicitResume() {
        host()
        fun focus(focused: Boolean) {
            rule.runOnUiThread { window.isWindowFocused = focused }
            rule.mainClock.advanceTimeBy(64); rule.waitForIdle()
        }
        // Nothing moves before the first swipe, so there is nothing to pause.
        focus(false); focus(true)
        assertEquals(GamePhase.READY, vm.uiState.value.phase)

        startAtNinety()
        focus(false)
        val covered = vm.uiState.value
        assertEquals(GamePhase.PAUSED, covered.phase)
        rule.runOnUiThread { now += 5_000 }
        focus(true)
        assertEquals(GamePhase.PAUSED, vm.uiState.value.phase)
        assertEquals(covered.classic.snake, vm.uiState.value.classic.snake)
        rule.onNodeWithText("RESUME").performClick()
        rule.mainClock.advanceTimeBy(32); rule.waitForIdle()
        assertEquals(GamePhase.RUNNING, vm.uiState.value.phase)
    }
    @Test fun actualRecreationRetainsOwnerPlanProfileAndFrozenPhase() {
        host(); startAtNinety()
        val before = vm.uiState.value
        val oldActivity = rule.activity
        rule.activityRule.scenario.recreate()
        rule.activityRule.scenario.onActivity { activity ->
            val retained = ViewModelProvider(activity)["clock-game",GameViewModel::class.java]
            assertSame(vm,retained)
            install(activity)
        }
        rule.mainClock.advanceTimeBy(32); rule.waitForIdle()
        assertNotSame(oldActivity,rule.activity)
        assertSame(before.classic,vm.uiState.value.classic)
        assertSame(before.history,vm.uiState.value.history)
        assertEquals(before.sessionId,vm.uiState.value.sessionId)
        assertEquals(GamePhase.PAUSED,vm.uiState.value.phase)
        assertEquals(.375f,vm.uiState.value.interval.fractionAt(now),0f)
    }
    @Test fun queueOnlyPublicationAndPauseKeepExactDrawWhileRetryRejectsOldHome() {
        host(); startAtNinety()
        val before = rule.onNodeWithTag("classic_board").captureToImage().asAndroidBitmap()
        rule.runOnUiThread { vm.turn(Direction.LEFT,vm.uiState.value.sessionId) }
        rule.mainClock.advanceTimeBy(32)
        val queued = rule.onNodeWithTag("classic_board").captureToImage().asAndroidBitmap()
        assertTrue("Queue-only update cannot reset pose/phase",before.sameAs(queued))
        rule.runOnUiThread { vm.pause(vm.uiState.value.sessionId) }
        // The card's picture is made off the main thread: the frozen screen is the one that shows it.
        rule.waitUntil(20_000) {
            rule.mainClock.advanceTimeByFrame()
            rule.onAllNodesWithTag("pause_picture_leafy_grass", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        rule.mainClock.advanceTimeBy(32)
        val paused = rule.onRoot().captureToImage().asAndroidBitmap()
        now = 9000; rule.mainClock.advanceTimeBy(100)
        assertTrue("Paused draw must freeze",paused.sameAs(rule.onRoot().captureToImage().asAndroidBitmap()))
        val staleHome = rule.onNodeWithText("HOME").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        rule.onNodeWithText("RESTART").performClick()
        rule.runOnUiThread { staleHome() }
        assertEquals(0,exits)
        assertEquals(GamePhase.READY,vm.uiState.value.phase)
    }
    @Test fun readyInterruptionResumesReadyAndOverlayBlocksSwipes() {
        host()
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        rule.mainClock.advanceTimeBy(32)
        rule.onNodeWithText("PAUSED").assertIsDisplayed()
        rule.onRoot().performTouchInput { swipeUp() }
        assertEquals(GamePhase.PAUSED,vm.uiState.value.phase)
        rule.onNodeWithText("RESUME").performClick()
        rule.mainClock.advanceTimeBy(32)
        rule.onNodeWithText("SWIPE TO MOVE").assertIsDisplayed()
        assertNull(vm.uiState.value.interval.startedAtMillis)
    }
    @Test fun tickPublishesMatchingPoseIntervalAndFirstHeading() {
        host(); startAtNinety()
        val first = vm.uiState.value
        assertEquals(Direction.UP,first.classic.plannedMove!!.direction)
        assertTrue(first.firstInterval)
        now = 240
        Thread.sleep(300)
        rule.mainClock.advanceTimeBy(32)
        val committed = vm.uiState.value
        assertEquals(GridPoint(7,9),committed.classic.snake.first())
        assertEquals(com.acp.snakemath.core.ui.drawing.RoutePoint(7.5,9.5),committed.history.visits.last().point)
        assertEquals(0f,committed.interval.fractionAt(now),0f)
        assertFalse(committed.firstInterval)
        rule.runOnUiThread { vm.pause(committed.sessionId) }
    }
    @Test fun readyToRunningKeepsProductionBoardAndGestureOriginFixed() {
        host()
        val before = rule.onNodeWithTag("classic_board").fetchSemanticsNode().boundsInRoot
        val step = 24f * rule.activity.resources.displayMetrics.density
        rule.onNodeWithTag("classic_board").performTouchInput {
            down(center); moveBy(Offset(0f,-step))
        }
        assertEquals(GamePhase.RUNNING,vm.uiState.value.phase)
        val fingerRoot = before.center + Offset(0f,-step)
        rule.mainClock.advanceTimeBy(32); rule.waitForIdle()
        val running = rule.onNodeWithTag("classic_board").fetchSemanticsNode().boundsInRoot
        // Preserve physical screen position across the actual production re-layout.
        rule.onNodeWithTag("classic_board").performTouchInput {
            moveTo(fingerRoot - running.topLeft + Offset(1f,0f)); up()
        }
        assertTrue("Negligible physical movement must not queue a corner",vm.uiState.value.classic.pendingTurns.isEmpty())
        assertEquals("Starting play cannot move or resize the input surface",before,running)
        rule.runOnUiThread { vm.pause(vm.uiState.value.sessionId) }
    }
    private fun assertBoardDrawMatches(expected: GameUiState, fraction: Float) {
        val actual = rule.onNodeWithTag("classic_board").captureToImage().asAndroidBitmap()
        rule.activity.setContent { SnakeMathTheme {
            ClassicGameScreen(expected,{ fraction },{},{},{},{},{})
        } }
        rule.mainClock.advanceTimeBy(32); rule.waitForIdle()
        val reference = rule.onNodeWithTag("classic_board").captureToImage().asAndroidBitmap()
        assertTrue("Route pixels must match the trusted pose at phase $fraction",actual.sameAs(reference))
    }
    @Test fun terminalRetryRejectsCapturedHomeAndReturnsFreshReady() {
        val config = ClassicConfig(BoardSize(12,16),listOf(GridPoint(1,1),GridPoint(0,1),
            GridPoint(0,0),GridPoint(1,0),GridPoint(2,0),GridPoint(2,1)),Direction.RIGHT)
        host(config)
        rule.runOnUiThread { vm.turn(Direction.UP,vm.uiState.value.sessionId); now = 240 }
        rule.waitUntil(10_000) { vm.uiState.value.phase == GamePhase.GAME_OVER }
        rule.mainClock.advanceTimeBy(32); rule.waitForIdle()
        val oldSession = vm.uiState.value.sessionId
        val oldHome = rule.onNodeWithText("HOME").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        rule.onNodeWithText("TRY AGAIN").performClick()
        rule.mainClock.advanceTimeBy(32); rule.waitForIdle()
        rule.runOnUiThread { oldHome() }
        val ready = vm.uiState.value
        assertEquals(0,exits)
        assertNotEquals(oldSession,ready.sessionId)
        assertEquals(GamePhase.READY,ready.phase)
        assertSame(config,ready.classic.config)
        assertEquals(0,ready.classic.score)
        assertTrue(ready.firstInterval)
        assertNull(ready.classic.plannedMove)
        rule.onNodeWithText("SWIPE TO MOVE").assertIsDisplayed()
        val screenshot = rule.onRoot().captureToImage().asAndroidBitmap()
        val target = java.io.File(rule.activity.filesDir,"t009/retry-ready.png")
        target.parentFile?.mkdirs()
        target.outputStream().use { assertTrue(screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)) }
    }
    @Test fun firstPerpendicularHeadingDrawsImmediatelyAtEarlyPhase() {
        host()
        rule.runOnUiThread { vm.turn(Direction.UP,vm.uiState.value.sessionId); now = 12 }
        rule.mainClock.advanceTimeBy(32); rule.waitForIdle()
        val state = vm.uiState.value
        assertTrue(state.firstInterval)
        assertEquals(Direction.UP,state.classic.plannedMove!!.direction)
        assertBoardDrawMatches(state,.05f)
    }
    @Test fun committedPoseDrawsAgainstItsOwnNewInterval() {
        host(); startAtNinety()
        rule.runOnUiThread { vm.turn(Direction.LEFT,vm.uiState.value.sessionId); now = 240 }
        Thread.sleep(300)
        rule.runOnUiThread { now = 264 }
        rule.mainClock.advanceTimeBy(32); rule.waitForIdle()
        val state = vm.uiState.value
        assertEquals(GridPoint(7,9),state.classic.snake.first())
        assertEquals(Direction.LEFT,state.classic.plannedMove!!.direction)
        assertFalse(state.firstInterval)
        assertBoardDrawMatches(state,.1f)
    }
    @Test fun systemBackFromBothTerminalPhasesDepartsOnlyOnce() {
        val board = BoardSize(12,16)
        val filledSnake = classicCycle(board).dropLast(1).asReversed()
        val cases = listOf(
            ClassicConfig(board,listOf(GridPoint(1,1),GridPoint(0,1),GridPoint(0,0),
                GridPoint(1,0),GridPoint(2,0),GridPoint(2,1)),Direction.RIGHT) to GamePhase.GAME_OVER,
            ClassicConfig(board,filledSnake,directionBetween(board,filledSnake[1],filledSnake[0])) to GamePhase.COMPLETED)
        for ((config,phase) in cases) {
            now = 0
            host(config)
            rule.runOnUiThread {
                vm.turn(if (phase == GamePhase.GAME_OVER) Direction.UP else config.initialDirection,vm.uiState.value.sessionId)
                now = 240
            }
            Thread.sleep(300); rule.mainClock.advanceTimeBy(32); rule.waitForIdle()
            assertEquals(phase,vm.uiState.value.phase)
            val previous = exits
            rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
            rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
            assertEquals(previous+1,exits)
        }
    }
}
