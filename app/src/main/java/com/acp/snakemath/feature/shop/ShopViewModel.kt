package com.acp.snakemath.feature.shop

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.acp.snakemath.core.model.BoardTheme
import com.acp.snakemath.core.model.ShopItem
import com.acp.snakemath.core.model.ShopKind
import com.acp.snakemath.core.model.SnakeSkin
import com.acp.snakemath.data.repository.CoinRepository
import com.acp.snakemath.data.repository.CoinsState
import com.acp.snakemath.data.repository.boardTheme
import com.acp.snakemath.data.repository.snake
import com.acp.snakemath.data.repository.totalOrNull
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

private const val TAB = "shop_tab"
private const val SHOWN_SNAKE = "shop_shown_snake"
private const val SHOWN_BOARD = "shop_shown_board"

/** The shop. Only the tab and the cards last tapped are kept here; the rest is the wallet's. */
class ShopViewModel(private val coins: CoinRepository, private val saved: SavedStateHandle) : ViewModel() {
    /** The tab's name, and the id of the card last tapped on each, or null for the one in use. */
    private val tab = saved.getStateFlow(TAB, ShopKind.SNAKE.name)
    private val snake = saved.getStateFlow<String?>(SHOWN_SNAKE, null)
    private val board = saved.getStateFlow<String?>(SHOWN_BOARD, null)

    val uiState: StateFlow<ShopUiState> = combine(coins.state, tab, snake, board, ::shopUiState)
        .stateIn(viewModelScope, SharingStarted.Eagerly,
            shopUiState(coins.state.value, tab.value, snake.value, board.value))

    fun showTab(kind: ShopKind) {
        saved[TAB] = kind.name
    }

    fun show(item: ShopItem) {
        saved[if (item.kind == ShopKind.SNAKE) SHOWN_SNAKE else SHOWN_BOARD] = item.id
    }

    /** The button says which thing it showed, so a second tap asks again for the same one. */
    fun buy(item: ShopItem) = coins.buy(item)

    fun use(item: ShopItem) = coins.use(item)
}

private fun shopUiState(state: CoinsState, tab: String, snake: String?, board: String?): ShopUiState {
    val wallet = state as? CoinsState.Ready
    val kind = ShopKind.entries.firstOrNull { it.name == tab } ?: ShopKind.SNAKE
    val inUse: ShopItem = if (kind == ShopKind.SNAKE) state.snake else state.boardTheme
    val tapped = if (kind == ShopKind.SNAKE) snake else board
    val selected = kind.items.firstOrNull { it.id == tapped } ?: inUse
    fun status(item: ShopItem) = when {
        item == inUse -> ShopStatus.InUse
        item.price == 0 || wallet?.owns(item) == true -> ShopStatus.Owned
        else -> ShopStatus.Price(item.price)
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
    return ShopUiState(total, state == CoinsState.Loading, kind, selected,
        selected as? SnakeSkin ?: state.snake, selected as? BoardTheme ?: state.boardTheme,
        kind.items.map { ShopCard(it, status(it)) }, action)
}
