package com.acp.snakemath.feature.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.acp.snakemath.core.game.ClassicEngine
import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.model.ClassicStatus
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.ui.drawing.ClassicTrace
import com.acp.snakemath.core.ui.drawing.RenderHistoryReducer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class GameViewModel(private val config: ClassicConfig, private val nowMillis: () -> Long,
    private val chooseIndex: (Int) -> Int, private val tickMillis: Long = 240L) : ViewModel() {
    private val state = MutableStateFlow(freshState(1L, false))
    val uiState: StateFlow<GameUiState> = state.asStateFlow()
    private var tickJob: Job? = null
    private var generation = 0L
    private var departed = false
    private var attachmentGeneration = 0L

    /** Only the latest route attachment may change eligibility after recreation. */
    internal fun attachForegroundOwner(): (Boolean) -> Unit {
        if (attachmentGeneration > 0) setForegroundEligible(false)
        val token = ++attachmentGeneration
        return { eligible -> if (token == attachmentGeneration) setForegroundEligible(eligible) }
    }

    private fun freshState(id: Long, eligible: Boolean): GameUiState {
        val classic = ClassicEngine.create(config, chooseIndex)
        return GameUiState(id, classic, GamePhase.READY,
            RenderHistoryReducer.reset(id, config.board, classic.snake), true,
            GameInterval(tickMillis, 0, null), eligible)
    }
    fun currentTimeMillis(): Long = nowMillis()
    private fun owns(id: Long) = !departed && state.value.sessionId == id

    /** Commands and due commits are serialized by the caller's Main dispatcher. */
    fun turn(direction: Direction, expectedSessionId: Long) {
        if (!owns(expectedSessionId)) return
        val before = state.value
        if (!before.foregroundEligible || before.phase !in listOf(GamePhase.READY, GamePhase.RUNNING)) {
            ClassicTrace.swipeOutcome(before, direction, null)
            return
        }
        val classic = ClassicEngine.turn(before.classic, direction)
        if (classic === before.classic) {
            ClassicTrace.swipeOutcome(before, direction, classic)
            return
        }
        if (before.phase == GamePhase.READY) {
            val running = before.copy(classic = classic, phase = GamePhase.RUNNING,
                interval = before.interval.resume(nowMillis()))
            state.value = running
            ClassicTrace.swipeOutcome(before, direction, classic)
            ClassicTrace.plan(running)
            startLoop()
        } else {
            state.value = before.copy(classic = classic)
            ClassicTrace.swipeOutcome(before, direction, classic)
        }
    }
    fun pause(expectedSessionId: Long) {
        if (!owns(expectedSessionId)) return
        val before = state.value
        if (before.phase != GamePhase.READY && before.phase != GamePhase.RUNNING) return
        invalidateLoop()
        state.value = before.copy(phase = GamePhase.PAUSED, interval = before.interval.pause(nowMillis()))
        ClassicTrace.paused(before)
    }
    fun resume(expectedSessionId: Long) {
        if (!owns(expectedSessionId)) return
        val before = state.value
        if (!before.foregroundEligible || before.phase != GamePhase.PAUSED) return
        val running = before.classic.status == ClassicStatus.RUNNING
        state.value = before.copy(phase = if (running) GamePhase.RUNNING else GamePhase.READY,
            interval = if (running) before.interval.resume(nowMillis()) else before.interval)
        if (running) startLoop()
    }
    fun restart(expectedSessionId: Long) {
        if (!owns(expectedSessionId) || !state.value.foregroundEligible) return
        invalidateLoop()
        state.value = freshState(expectedSessionId + 1, true)
    }
    fun leave(expectedSessionId: Long): Boolean {
        if (!owns(expectedSessionId)) return false
        pause(expectedSessionId)
        departed = true
        invalidateLoop()
        return true
    }
    fun setForegroundEligible(eligible: Boolean) {
        if (departed) return
        if (!eligible && state.value.foregroundEligible) pause(state.value.sessionId)
        if (state.value.foregroundEligible != eligible) state.value = state.value.copy(foregroundEligible = eligible)
    }
    private fun invalidateLoop() {
        generation++
        tickJob?.cancel()
        tickJob = null
    }
    private fun startLoop() {
        invalidateLoop()
        val token = generation
        val id = state.value.sessionId
        tickJob = viewModelScope.launch {
            while (isActive && owns(id) && token == generation) {
                val before = state.value
                if (before.phase != GamePhase.RUNNING || !before.foregroundEligible) break
                val now = nowMillis()
                val remaining = tickMillis - before.interval.elapsedAt(now)
                if (remaining > 0) {
                    delay(remaining)
                    continue
                }
                // One trusted plan advances rules and ordered presentation in the same publication.
                val plan = checkNotNull(before.classic.plannedMove)
                val classic = ClassicEngine.tick(before.classic, chooseIndex)
                val phase = when (classic.status) {
                    ClassicStatus.GAME_OVER -> GamePhase.GAME_OVER
                    ClassicStatus.COMPLETED -> GamePhase.COMPLETED
                    else -> GamePhase.RUNNING
                }
                val history = RenderHistoryReducer.commit(before.history, plan)
                // Transition work must not consume the following interval or trigger a catch-up commit.
                val committedAt = nowMillis()
                val after = before.copy(classic = classic, phase = phase,
                    history = history, firstInterval = false,
                    interval = if (phase == GamePhase.RUNNING) GameInterval(tickMillis, 0, committedAt)
                        else before.interval.pause(committedAt))
                state.value = after
                ClassicTrace.commit(before, after)
                if (phase == GamePhase.RUNNING) ClassicTrace.plan(after)
                if (phase != GamePhase.RUNNING) break
            }
        }
    }
    override fun onCleared() {
        departed = true
        invalidateLoop()
    }
}
