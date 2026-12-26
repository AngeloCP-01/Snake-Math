package com.acp.snakemath.feature.classic

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.lifecycle.ViewModelStore
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.*
import com.acp.snakemath.core.ui.drawing.ClassicTrace
import com.acp.snakemath.core.ui.drawing.ClassicTraceFacts
import com.acp.snakemath.feature.game.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class ClassicGestureTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val store = ViewModelStore()
    private lateinit var vm: GameViewModel
    private val boardOffset = mutableStateOf(0.dp)
    private val boardSize = mutableStateOf(240.dp)
    private val gestureStep get() = 24f * rule.activity.resources.displayMetrics.density
    @After fun clear() { rule.runOnUiThread { ClassicTrace.swipeOutcomeObserver = null; store.clear() } }
    private fun host() {
        rule.runOnUiThread {
            vm = GameViewModel(ClassicConfig.phone(), { 0L }, { 0 })
            store.put("game",vm); vm.setForegroundEligible(true)
        }
        rule.activity.setContent {
            val state by vm.uiState.collectAsState()
            Box(Modifier.offset { IntOffset(boardOffset.value.roundToPx(),0) }.size(boardSize.value).testTag("input").boardSwipeInput(state.sessionId,
                state.phase == GamePhase.READY || state.phase == GamePhase.RUNNING,16.dp) {
                vm.turn(it,state.sessionId)
            })
        }
    }
    @Test fun continuousContactSurvivesReadyTransitionAndQueuesCorner() {
        host()
        rule.onNodeWithTag("input").performTouchInput { down(center); moveBy(Offset(gestureStep,0f)) }
        rule.runOnIdle { assertEquals(GamePhase.RUNNING,vm.uiState.value.phase) }
        rule.onNodeWithTag("input").performTouchInput { moveBy(Offset(0f,-gestureStep)); up() }
        rule.runOnIdle { assertEquals(listOf(Direction.UP),vm.uiState.value.classic.pendingTurns) }
    }
    @Test fun subthresholdAndRejectedReversalDoNotStart() {
        host()
        val subthresholdPixels = 12f * rule.activity.resources.displayMetrics.density
        rule.onNodeWithTag("input").performTouchInput { down(center); moveBy(Offset(subthresholdPixels,0f)); up() }
        rule.runOnIdle { assertEquals(GamePhase.READY,vm.uiState.value.phase) }
        rule.onNodeWithTag("input").performTouchInput { down(center); moveBy(Offset(-gestureStep,0f)); up() }
        rule.runOnIdle { assertEquals(GamePhase.READY,vm.uiState.value.phase) }
    }
    @Test fun releaseBeyondThresholdTurnsOnce() {
        host()
        val observed = mutableListOf<ClassicTraceFacts.SwipeOutcome>()
        rule.runOnIdle { ClassicTrace.swipeOutcomeObserver = { observed.add(it) } }
        rule.onNodeWithTag("input").performTouchInput {
            down(center)
            moveBy(Offset(0f, -gestureStep / 2))
            updatePointerTo(0, center + Offset(0f, -gestureStep))
            up()
        }
        rule.runOnIdle {
            assertEquals(Direction.UP, vm.uiState.value.classic.plannedMove!!.direction)
            assertEquals(listOf("ready"), observed.map { it.outcome })
        }
    }
    @Test fun cancellationBeyondThresholdDoesNotTurn() {
        host()
        rule.onNodeWithTag("input").performTouchInput {
            down(center)
            moveBy(Offset(0f, -gestureStep / 2))
            updatePointerTo(0, center + Offset(0f, -gestureStep))
            cancel()
        }
        rule.runOnIdle { assertEquals(GamePhase.READY, vm.uiState.value.phase) }
    }
    @Test fun verticalTieAndQueueLimitUseEngineRules() {
        host()
        val observed = mutableListOf<ClassicTraceFacts.SwipeOutcome>()
        rule.runOnIdle { ClassicTrace.swipeOutcomeObserver = { observed.add(it) } }
        rule.onNodeWithTag("input").performTouchInput {
            down(center); moveBy(Offset(gestureStep,gestureStep)); moveBy(Offset(-gestureStep,0f))
            moveBy(Offset(gestureStep,0f)); moveBy(Offset(0f,-gestureStep)); moveBy(Offset(gestureStep,0f)); up()
        }
        rule.runOnIdle {
            assertEquals(Direction.DOWN,vm.uiState.value.classic.plannedMove!!.direction)
            assertEquals(listOf(Direction.LEFT,Direction.UP),vm.uiState.value.classic.pendingTurns)
            assertEquals(listOf("ready", "queued", "rejected", "queued", "rejected"),
                observed.map { it.outcome })
            assertEquals(listOf(2L, 3L, null, 4L, null), observed.map { it.affectedPlan })
        }
    }
    @Test fun secondaryPointerNeverTakesOwnership() {
        host()
        rule.onNodeWithTag("input").performTouchInput {
            down(0,center); down(1,center + Offset(20f,20f)); moveBy(1,Offset(gestureStep,0f))
            up(0); moveBy(1,Offset(0f,gestureStep)); up(1)
        }
        rule.runOnIdle { assertEquals(GamePhase.READY,vm.uiState.value.phase) }
    }
    @Test fun pauseAndRetryDiscardActiveContact() {
        host()
        rule.onNodeWithTag("input").performTouchInput { down(center); moveBy(Offset(gestureStep,0f)) }
        rule.runOnIdle { vm.pause(vm.uiState.value.sessionId) }
        rule.onNodeWithTag("input").performTouchInput { moveBy(Offset(0f,-gestureStep)) }
        rule.runOnIdle { vm.restart(vm.uiState.value.sessionId) }
        rule.onNodeWithTag("input").performTouchInput { moveBy(Offset(gestureStep,0f)); up() }
        rule.runOnIdle { assertEquals(GamePhase.READY,vm.uiState.value.phase) }
        rule.onNodeWithTag("input").performTouchInput { down(center); moveBy(Offset(0f,-gestureStep)); up() }
        rule.runOnIdle { assertEquals(Direction.UP,vm.uiState.value.classic.plannedMove!!.direction) }
    }
    @Test fun cancellationRequiresFreshContact() {
        host()
        rule.onNodeWithTag("input").performTouchInput { down(center); cancel() }
        rule.onNodeWithTag("input").performTouchInput { down(center); moveBy(Offset(0f,gestureStep)); up() }
        rule.runOnIdle { assertEquals(Direction.DOWN,vm.uiState.value.classic.plannedMove!!.direction) }
    }
    @Test fun movingAndResizingBoardDoesNotTurnWithoutPhysicalMovement() {
        host()
        val before = rule.onNodeWithTag("input").fetchSemanticsNode().boundsInRoot
        val step = gestureStep
        rule.onNodeWithTag("input").performTouchInput { down(center); moveBy(Offset(0f,-step)) }
        rule.runOnIdle { assertEquals(GamePhase.RUNNING,vm.uiState.value.phase) }
        val fingerRoot = before.center + Offset(0f,-step)
        rule.runOnIdle { boardOffset.value = 64.dp; boardSize.value = 200.dp }
        val moved = rule.onNodeWithTag("input").fetchSemanticsNode().boundsInRoot
        assertNotEquals(before,moved)
        rule.onNodeWithTag("input").performTouchInput { moveTo(fingerRoot - moved.topLeft + Offset(1f,0f)) }
        rule.runOnIdle {
            assertTrue("Board movement alone cannot queue a turn",vm.uiState.value.classic.pendingTurns.isEmpty())
        }
        rule.onNodeWithTag("input").performTouchInput { moveBy(Offset(-step,0f)); up() }
        rule.runOnIdle { assertEquals(listOf(Direction.LEFT),vm.uiState.value.classic.pendingTurns) }
    }
}
