package com.acp.snakemath.feature.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.acp.snakemath.core.game.ClassicEngine
import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.model.ClassicStatus
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GameMode
import com.acp.snakemath.data.repository.BestScoreRepository
import com.acp.snakemath.data.repository.scoresOrNull
import com.acp.snakemath.core.ui.drawing.ClassicTrace
import com.acp.snakemath.core.ui.drawing.RenderHistoryReducer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class GameViewModel(
    private val config: ClassicConfig,
    private val nowMillis: () -> Long,
    private val chooseIndex: (Int) -> Int,
    private val tickMillis: Long = 240L,
    private val enableCrickets: Boolean,
    private val chooseCricket: (Int) -> Int,
    private val chooseHop: (Int) -> Int,
    private val nextGrassSeed: () -> Long,
    private val bestScores: BestScoreRepository? = null,
) : ViewModel() {
    constructor(config: ClassicConfig, nowMillis: () -> Long, chooseIndex: (Int) -> Int,
        tickMillis: Long = 240L) : this(config, nowMillis, chooseIndex, tickMillis, false, { 0 }, { 0 }, { 0L })

    private val state = MutableStateFlow(freshState(1L, false))
    val uiState: StateFlow<GameUiState> = state.asStateFlow()
    private var tickJob: Job? = null
    private var generation = 0L
    private var departed = false
    private var attachmentGeneration = 0L

    init {
        // A best score that loads or changes mid-move touches nothing else in the round.
        if (bestScores != null) viewModelScope.launch {
            bestScores.state.collect {
                state.value = state.value.copy(best = bestFor(state.value.classic.score))
            }
        }
    }

    private fun bestFor(score: Int): Int? =
        bestScores?.state?.value?.scoresOrNull()?.let { maxOf(it.classic, score) }

    /** Only the latest route attachment may change eligibility after recreation. */
    internal fun attachForegroundOwner(): (Boolean) -> Unit {
        if (attachmentGeneration > 0) setForegroundEligible(false)
        val token = ++attachmentGeneration
        return { eligible -> if (token == attachmentGeneration) setForegroundEligible(eligible) }
    }

    private fun freshState(id: Long, eligible: Boolean): GameUiState {
        val classic = ClassicEngine.create(config, enableCrickets, chooseIndex)
        return GameUiState(id, classic, GamePhase.READY,
            RenderHistoryReducer.reset(id, config.board, classic.snake), true,
            GameInterval(tickMillis, 0, null), eligible,
            grassSeed = if (enableCrickets) nextGrassSeed() else null, best = bestFor(classic.score))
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
        pauseRound(before, before.foregroundEligible)
    }
    private fun pauseRound(before: GameUiState, foregroundEligible: Boolean) {
        if (before.phase != GamePhase.READY && before.phase != GamePhase.RUNNING) {
            if (foregroundEligible != before.foregroundEligible) {
                state.value = before.copy(foregroundEligible = foregroundEligible)
            }
            return
        }
        invalidateLoop()
        val now = nowMillis()
        state.value = before.copy(phase = GamePhase.PAUSED, interval = before.interval.pause(now),
            foregroundEligible = foregroundEligible, activeMillisAtSegmentStart = before.activeMillisAt(now))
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
        val before = state.value
        if (departed || before.foregroundEligible == eligible) return
        if (eligible) state.value = before.copy(foregroundEligible = true)
        else pauseRound(before, foregroundEligible = false)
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
                val activeMillis = before.activeMillisAt(now)
                val classic = if (enableCrickets) {
                    ClassicEngine.tick(before.classic, activeMillis, chooseIndex, chooseCricket, chooseHop)
                } else ClassicEngine.tick(before.classic, chooseIndex)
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
                        else before.interval.pause(committedAt),
                    activeMillisAtSegmentStart = if (phase == GamePhase.RUNNING) before.activeMillisAt(committedAt)
                        else activeMillis, best = bestFor(classic.score))
                state.value = after
                if (classic.score > before.classic.score) bestScores?.submit(GameMode.CLASSIC, classic.score)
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
