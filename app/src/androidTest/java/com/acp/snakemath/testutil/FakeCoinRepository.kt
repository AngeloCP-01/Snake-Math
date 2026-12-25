package com.acp.snakemath.testutil

import com.acp.snakemath.data.repository.CoinRepository
import com.acp.snakemath.data.repository.CoinsState
import kotlinx.coroutines.flow.MutableStateFlow

class FakeCoinRepository(initial: CoinsState = CoinsState.Ready(0)) : CoinRepository {
    override val state = MutableStateFlow(initial)
    val added = mutableListOf<Int>()

    override fun add(coins: Int) {
        added += coins
        val total = (state.value as? CoinsState.Ready)?.total ?: return
        state.value = CoinsState.Ready(total + coins)
    }
}
