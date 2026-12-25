package com.acp.snakemath.testutil

import com.acp.snakemath.core.model.ShopItem
import com.acp.snakemath.data.repository.CoinRepository
import com.acp.snakemath.data.repository.CoinsState
import kotlinx.coroutines.flow.MutableStateFlow

class FakeCoinRepository(initial: CoinsState = CoinsState.Ready(0)) : CoinRepository {
    override val state = MutableStateFlow(initial)
    val added = mutableListOf<Int>()
    val boughtAsked = mutableListOf<ShopItem>()
    val used = mutableListOf<ShopItem>()

    override fun add(coins: Int) {
        added += coins
        val wallet = state.value as? CoinsState.Ready ?: return
        state.value = wallet.copy(total = wallet.total + coins)
    }

    override fun buy(item: ShopItem) {
        boughtAsked += item
        val wallet = state.value as? CoinsState.Ready ?: return
        if (wallet.owns(item) || wallet.total < item.price) return
        state.value = wallet.copy(total = wallet.total - item.price, bought = wallet.bought + item)
    }

    override fun use(item: ShopItem) {
        used += item
        val wallet = state.value as? CoinsState.Ready ?: return
        if (!wallet.owns(item)) return
        state.value = wallet.copy(chosen = if (item.price == 0) wallet.chosen - item.kind
            else wallet.chosen + (item.kind to item))
    }
}
