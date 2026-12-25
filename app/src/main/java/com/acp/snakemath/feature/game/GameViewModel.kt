package com.acp.snakemath.feature.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GameMode
import com.acp.snakemath.core.model.MdasConfig
import com.acp.snakemath.data.repository.BestScoreRepository
import com.acp.snakemath.core.model.BoardTheme
import com.acp.snakemath.core.model.SnakeSkin
import com.acp.snakemath.data.repository.CoinRepository
import com.acp.snakemath.data.repository.CoinsState
import com.acp.snakemath.data.repository.boardTheme
import com.acp.snakemath.data.repository.snake
import com.acp.snakemath.data.repository.scoresOrNull
import com.acp.snakemath.data.repository.totalOrNull
import com.acp.snakemath.core.ui.drawing.ClassicTrace
import com.acp.snakemath.core.ui.drawing.RenderHistoryReducer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Owns one round's clock, pause and lifecycle for either mode. The rules decide what a move does. */
class GameViewModel internal constructor(
    private val rules: RoundRules,
    private val nowMillis: () -> Long,
    private val tickMillis: Long = 240L,
    private val bestScores: BestScoreRepository? = null,
    private val coins: CoinRepository? = null,
) : ViewModel() {
    constructor(config: ClassicConfig, nowMillis: () -> Long, chooseIndex: (Int) -> Int,
        tickMillis: Long = 240L, enableCrickets: Boolean, chooseCricket: (Int) -> Int, chooseHop: (Int) -> Int,
        bestScores: BestScoreRepository? = null, coins: CoinRepository? = null,
        chooseCoin: ((Int) -> Int)? = null) : this(
        ClassicRules(config, chooseIndex, enableCrickets, chooseCricket, chooseHop, chooseCoin),
        nowMillis, tickMillis, bestScores, coins)
    constructor(config: ClassicConfig, nowMillis: () -> Long, chooseIndex: (Int) -> Int,
        tickMillis: Long = 240L) : this(ClassicRules(config, chooseIndex), nowMillis, tickMillis)
    constructor(config: MdasConfig, nowMillis: () -> Long, chooseMath: (Int) -> Int, chooseCell: (Int) -> Int,
        tickMillis: Long = 240L, bestScores: BestScoreRepository? = null, coins: CoinRepository? = null,
        chooseCoin: ((Int) -> Int)? = null) :
        this(MdasRules(config, chooseMath, chooseCell, chooseCoin), nowMillis, tickMillis, bestScores, coins)

    /** Null until the wallet has been read. */
    private var skin: SnakeSkin? = (coins?.state?.value as? CoinsState.Ready)?.snake
    private var boardTheme: BoardTheme? = (coins?.state?.value as? CoinsState.Ready)?.boardTheme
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
                val current = state.value
                // Scores that arrive before the first point are still those from before the round.
                state.value = current.copy(best = bestFor(current.round.score),
                    previousBest = current.previousBest ?: savedBest().takeIf { current.round.score == 0 })
            }
        }
        // The same for the coin total. The snake and the board are taken once, so that neither can change
        // under a round.
        if (coins != null) viewModelScope.launch {
            coins.state.collect {
                if (skin == null && it is CoinsState.Ready) {
                    skin = it.snake
                    boardTheme = it.boardTheme
                }
                state.value = state.value.copy(coinTotal = it.totalOrNull(), skin = skin ?: SnakeSkin.LEAFY,
                    boardTheme = boardTheme ?: BoardTheme.GRASS)
            }
        }
    }

    private fun savedBest(): Int? = bestScores?.state?.value?.scoresOrNull()?.let {
        when (rules.mode) { GameMode.CLASSIC -> it.classic; GameMode.MDAS -> it.mdas }
    }
    private fun bestFor(score: Int): Int? = savedBest()?.let { maxOf(it, score) }

    /** The trace reads Classic state, so no other mode may reach it. */
    private inline fun trace(record: ClassicTrace.() -> Unit) {
        if (rules.mode == GameMode.CLASSIC) ClassicTrace.record()
    }

    /** Only the latest route attachment may change eligibility after recreation. */
    internal fun attachForegroundOwner(): (Boolean) -> Unit {
        if (attachmentGeneration > 0) setForegroundEligible(false)
        val token = ++attachmentGeneration
        return { eligible -> if (token == attachmentGeneration) setForegroundEligible(eligible) }
    }

    private fun freshState(id: Long, eligible: Boolean): GameUiState {
        val round = rules.create()
        return GameUiState(id, round, GamePhase.READY,
            RenderHistoryReducer.reset(id, round.board, round.snake), true,
            GameInterval(tickMillis, 0, null), eligible,
            best = bestFor(round.score), previousBest = savedBest(), coinTotal = coins?.state?.value?.totalOrNull(),
            skin = skin ?: SnakeSkin.LEAFY, boardTheme = boardTheme ?: BoardTheme.GRASS)
    }
    fun currentTimeMillis(): Long = nowMillis()
    private fun owns(id: Long) = !departed && state.value.sessionId == id

    /** Commands and due commits are serialized by the caller's Main dispatcher. */
    fun turn(direction: Direction, expectedSessionId: Long) {
        if (!owns(expectedSessionId)) return
        val before = state.value
        if (!before.foregroundEligible || before.phase !in listOf(GamePhase.READY, GamePhase.RUNNING)) {
            trace { swipeOutcome(before, direction, null) }
            return
        }
        val round = rules.turn(before.round, direction)
        if (round === before.round) {
            trace { swipeOutcome(before, direction, before.classic) }
            return
        }
        if (before.phase == GamePhase.READY) {
            val running = before.copy(round = round, phase = GamePhase.RUNNING,
                interval = before.interval.resume(nowMillis()))
            state.value = running
            trace { swipeOutcome(before, direction, running.classic) }
            trace { plan(running) }
            startLoop()
        } else {
            val queued = before.copy(round = round)
            state.value = queued
            trace { swipeOutcome(before, direction, queued.classic) }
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
        trace { paused(before) }
    }
    fun resume(expectedSessionId: Long) {
        if (!owns(expectedSessionId)) return
        val before = state.value
        if (!before.foregroundEligible || before.phase != GamePhase.PAUSED) return
        val running = before.round.phase() == GamePhase.RUNNING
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
                val plan = checkNotNull(before.round.plannedMove)
                val activeMillis = before.activeMillisAt(now)
                val round = rules.tick(before.round, activeMillis)
                val phase = round.phase()
                val history = RenderHistoryReducer.commit(before.history, plan)
                // A short delay, transition work included, is absorbed into the next interval.
                // A longer one is not caught up, so moves never rush (DD-049).
                val committedAt = nowMillis()
                val nextStartAt = before.interval.nextStartAt(committedAt)
                val after = before.copy(round = round, phase = phase,
                    history = history, firstInterval = false,
                    interval = if (phase == GamePhase.RUNNING) GameInterval(tickMillis, 0, nextStartAt)
                        else before.interval.pause(committedAt),
                    activeMillisAtSegmentStart = if (phase == GamePhase.RUNNING) before.activeMillisAt(nextStartAt)
                        else activeMillis, best = bestFor(round.score))
                state.value = after
                if (round.score > before.round.score) bestScores?.submit(rules.mode, round.score)
                // Saved as they are earned, so leaving or losing the round keeps them.
                if (round.coins > before.round.coins) coins?.add(round.coins - before.round.coins)
                trace { commit(before, after) }
                if (phase == GamePhase.RUNNING) trace { plan(after) }
                if (phase != GamePhase.RUNNING) break
            }
        }
    }
    override fun onCleared() {
        departed = true
        invalidateLoop()
    }
}
