package com.acp.snakemath.data.repository

import com.acp.snakemath.core.model.BestScores
import com.acp.snakemath.core.model.GameMode
import com.acp.snakemath.data.preferences.BestScoreStore
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val RETRY_DELAYS_MILLIS = longArrayOf(1_000, 5_000, 30_000)

class PreferencesBestScoreRepository(
    private val store: BestScoreStore,
    scope: CoroutineScope,
    private val onFailure: (IOException) -> Unit = {},
) : BestScoreRepository {
    /** What the file holds. */
    private val stored = MutableStateFlow<BestScoresState>(BestScoresState.Loading)

    /** The highest scores submitted since launch. */
    private val submitted = MutableStateFlow(BestScores())

    // No number is shown before the file is read, so a small new score cannot hide a stored best.
    override val state: StateFlow<BestScoresState> = combine(stored, submitted) { file, latest ->
        if (file is BestScoresState.Ready) BestScoresState.Ready(file.scores.raisedTo(latest)) else file
    }.stateIn(scope, SharingStarted.Eagerly, BestScoresState.Loading)

    init {
        // One writer: scores that arrive during a write are conflated to the latest.
        scope.launch { submitted.collect { save() } }
    }

    override fun submit(mode: GameMode, score: Int) {
        submitted.update { it.raised(mode, score) }
    }

    private suspend fun save() {
        var retries = 0
        while (true) {
            try {
                val file = stored.value.scoresOrNull()
                    ?: store.read().also { stored.value = BestScoresState.Ready(it) }
                val latest = submitted.value
                if (file.raisedTo(latest) != file) stored.value = BestScoresState.Ready(store.raise(latest))
                return
            } catch (failure: IOException) {
                onFailure(failure)
                if (stored.value !is BestScoresState.Ready) stored.value = BestScoresState.Unavailable
                delay(RETRY_DELAYS_MILLIS.getOrNull(retries++) ?: return)
            }
        }
    }
}
