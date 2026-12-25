package com.acp.snakemath.data.repository

import com.acp.snakemath.data.preferences.CoinStore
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

/**
 * The coin total is what the file held when it was first read, plus what has been earned since launch.
 * Each write puts that whole total, so a repeated write, or one that failed after reaching the disk,
 * cannot count a coin twice. Nothing is written before the file has been read.
 */
class PreferencesCoinRepository(
    private val store: CoinStore,
    scope: CoroutineScope,
    private val onFailure: (IOException) -> Unit = {},
) : CoinRepository {
    /** The file as it was first read. */
    private val atLaunch = MutableStateFlow<CoinsState>(CoinsState.Loading)
    private val earned = MutableStateFlow(0)

    /** What the file is known to hold. Only the writer uses it. */
    private var written = 0

    override val state: StateFlow<CoinsState> = combine(atLaunch, earned) { file, since ->
        if (file is CoinsState.Ready) CoinsState.Ready(file.total + since) else file
    }.stateIn(scope, SharingStarted.Eagerly, CoinsState.Loading)

    init {
        // One writer: coins that arrive during a write are picked up by the next one.
        scope.launch { earned.collect { save() } }
    }

    override fun add(coins: Int) {
        if (coins > 0) earned.update { it + coins }
    }

    private suspend fun save() {
        var retries = 0
        while (true) {
            try {
                val base = atLaunch.value.totalOrNull() ?: store.read().also {
                    written = it
                    atLaunch.value = CoinsState.Ready(it)
                }
                val total = base + earned.value
                if (total != written) {
                    store.write(total)
                    written = total
                }
                return
            } catch (failure: IOException) {
                onFailure(failure)
                if (atLaunch.value !is CoinsState.Ready) atLaunch.value = CoinsState.Unavailable
                delay(RETRY_DELAYS_MILLIS.getOrNull(retries++) ?: return)
            }
        }
    }
}
