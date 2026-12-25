package com.acp.snakemath.data.repository

import kotlinx.coroutines.flow.StateFlow

sealed interface CoinsState {
    data object Loading : CoinsState
    data object Unavailable : CoinsState
    data class Ready(val total: Int) : CoinsState
}

/** Non-null only once the stored coins have been read. */
fun CoinsState.totalOrNull(): Int? = (this as? CoinsState.Ready)?.total

interface CoinRepository {
    val state: StateFlow<CoinsState>

    /** Adds coins that were just earned. Returns at once; safe on the main thread. */
    fun add(coins: Int)
}
