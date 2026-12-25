package com.acp.snakemath.feature.shop

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.acp.snakemath.core.model.SnakeSkin
import com.acp.snakemath.data.repository.CoinRepository
import com.acp.snakemath.data.repository.CoinsState
import com.acp.snakemath.data.repository.snake
import com.acp.snakemath.data.repository.totalOrNull
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

private const val SHOWN = "shop_shown_snake"

/** The shop's snakes. Only the card last tapped is kept here; the rest is the wallet's. */
class ShopViewModel(private val coins: CoinRepository, private val saved: SavedStateHandle) : ViewModel() {
    /** The id of the card last tapped, or null for the snake in use. */
    private val tapped = saved.getStateFlow<String?>(SHOWN, null)

    val uiState: StateFlow<ShopUiState> = combine(coins.state, tapped, ::shopUiState)
        .stateIn(viewModelScope, SharingStarted.Eagerly, shopUiState(coins.state.value, tapped.value))

    fun show(skin: SnakeSkin) {
        saved[SHOWN] = skin.id
    }

    /** The button says which snake it showed, so a second tap asks again for the same one. */
    fun buy(skin: SnakeSkin) = coins.buy(skin)

    fun use(skin: SnakeSkin) = coins.use(skin)
}

private fun shopUiState(state: CoinsState, tapped: String?): ShopUiState {
    val wallet = state as? CoinsState.Ready
    val inUse = state.snake
    val selected = SnakeSkin.entries.firstOrNull { it.id == tapped } ?: inUse
    fun status(skin: SnakeSkin) = when {
        skin == inUse -> ShopStatus.InUse
        skin.price == 0 || wallet?.owns(skin) == true -> ShopStatus.Owned
        else -> ShopStatus.Price(skin.price)
    }
    val total = state.totalOrNull()
    val action = when (status(selected)) {
        ShopStatus.InUse -> ShopAction.InUse
        ShopStatus.Owned -> ShopAction.Use
        is ShopStatus.Price -> when {
            total == null -> ShopAction.Locked(selected.price)
            total >= selected.price -> ShopAction.Buy(selected.price)
            else -> ShopAction.Missing(selected.price - total)
        }
    }
    return ShopUiState(total, state == CoinsState.Loading, selected,
        SnakeSkin.entries.map { ShopCard(it, status(it)) }, action)
}
