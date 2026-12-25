package com.acp.snakemath.data.repository

import com.acp.snakemath.core.model.BoardTheme
import com.acp.snakemath.core.model.ShopItem
import com.acp.snakemath.core.model.ShopKind
import com.acp.snakemath.core.model.SnakeSkin
import kotlinx.coroutines.flow.StateFlow

sealed interface CoinsState {
    data object Loading : CoinsState
    data object Unavailable : CoinsState

    /**
     * The wallet: the coins, the things bought, and those in use. [bought] leaves out the free things and
     * [chosen] the sorts where the free one is in use.
     */
    data class Ready(
        val total: Int,
        val bought: Set<ShopItem> = emptySet(),
        val chosen: Map<ShopKind, ShopItem> = emptyMap(),
    ) : CoinsState {
        fun owns(item: ShopItem) = item.price == 0 || item in bought
        fun inUse(kind: ShopKind): ShopItem = chosen[kind] ?: kind.items.first()
    }
}

/** Non-null only once the stored coins have been read. */
fun CoinsState.totalOrNull(): Int? = (this as? CoinsState.Ready)?.total

/** The snake to play with: the free one until the file has been read. */
val CoinsState.snake: SnakeSkin
    get() = (this as? CoinsState.Ready)?.inUse(ShopKind.SNAKE) as? SnakeSkin ?: SnakeSkin.LEAFY

/** The board to play on: GRASS until the file has been read. */
val CoinsState.boardTheme: BoardTheme
    get() = (this as? CoinsState.Ready)?.inUse(ShopKind.BOARD) as? BoardTheme ?: BoardTheme.GRASS

/** The one owner of the coins and of what they bought, which are saved together. */
interface CoinRepository {
    val state: StateFlow<CoinsState>

    /** Adds coins that were just earned. Returns at once; safe on the main thread. */
    fun add(coins: Int)

    /**
     * Pays for [item] and owns it, in one step. Nothing happens unless the file has been read, the item is
     * not yet owned and the coins are enough, so asking twice pays once. It does not put the item in use.
     */
    fun buy(item: ShopItem)

    /** Puts an owned item in use. Nothing happens for one that is not owned. */
    fun use(item: ShopItem)
}
