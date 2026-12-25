package com.acp.snakemath.feature.game

import com.acp.snakemath.core.model.ClassicState
import com.acp.snakemath.core.model.MdasState
import com.acp.snakemath.core.model.RoundState
import com.acp.snakemath.core.ui.drawing.RenderHistory

enum class GamePhase { READY, RUNNING, PAUSED, GAME_OVER, COMPLETED }

data class GameUiState(
    val sessionId: Long,
    val round: RoundState,
    val phase: GamePhase,
    val history: RenderHistory,
    val firstInterval: Boolean,
    val interval: GameInterval,
    val foregroundEligible: Boolean,
    /** The higher of the saved best and this round's score. Null means "show a dash". */
    val best: Int? = null,
    /** The saved best from before this round, or null if it was not known before the first point. */
    val previousBest: Int? = null,
    internal val activeMillisAtSegmentStart: Long = 0L,
) {
    /** The round as its own mode. Asking a round for the other mode is a programming error. */
    val classic: ClassicState get() = round as ClassicState
    val mdas: MdasState get() = round as MdasState

    /** The old best, if this round's score is higher than it. An equal score does not beat it. */
    val beatenBest: Int? get() = previousBest?.takeIf { round.score > it }

    /** Accumulates running foreground time, including overdue time before a loop wake. */
    internal fun activeMillisAt(nowMillis: Long): Long {
        val segmentMillis = interval.startedAtMillis?.let { (nowMillis - it).coerceAtLeast(0L) } ?: 0L
        return activeMillisAtSegmentStart + segmentMillis
    }
}
