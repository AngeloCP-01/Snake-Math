package com.acp.snakemath.feature.game

import androidx.lifecycle.ViewModelStore
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.MdasConfig
import com.acp.snakemath.core.model.MdasDifficulty
import com.acp.snakemath.core.ui.drawing.ClassicTrace
import com.acp.snakemath.core.ui.drawing.ClassicTraceFacts
import com.acp.snakemath.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The trace facts read Classic state, so an MDAS round must never reach them. */
@OptIn(ExperimentalCoroutinesApi::class)
class MdasTraceTest {
    @get:Rule val main = MainDispatcherRule()

    @Test fun anMdasRoundNeverReachesTheClassicTrace() = runTest {
        val observed = mutableListOf<ClassicTraceFacts.SwipeOutcome>()
        val store = ViewModelStore()
        ClassicTrace.swipeOutcomeObserver = { observed.add(it) }
        try {
            val vm = GameViewModel(MdasConfig.phone(MdasDifficulty.EASY), { main.dispatcher.scheduler.currentTime },
                { 0 }, { 0 })
            store.put("game", vm)
            vm.setForegroundEligible(true)
            val id = vm.uiState.value.sessionId
            fun swipe(direction: Direction) = ClassicTrace.swipe(null, id, direction) { vm.turn(direction, id) }
            swipe(Direction.RIGHT) // Accepted.
            swipe(Direction.LEFT) // Rejected.
            vm.pause(id)
            swipe(Direction.UP) // While paused.
            assertEquals(emptyList<ClassicTraceFacts.SwipeOutcome>(), observed)
        } finally {
            ClassicTrace.swipeOutcomeObserver = null
            store.clear()
        }
    }
}
