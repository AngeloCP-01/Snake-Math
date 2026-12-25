package com.acp.snakemath.feature.shop

import com.acp.snakemath.core.model.SnakeSkin

/** What a card says below its snake. */
sealed interface ShopStatus {
    data object InUse : ShopStatus
    data object Owned : ShopStatus
    data class Price(val coins: Int) : ShopStatus
}

/** What the one button does, for the snake that is shown. */
sealed interface ShopAction {
    data class Buy(val price: Int) : ShopAction
    data object Use : ShopAction
    data object InUse : ShopAction
    /** Too few coins: [coins] more are needed. */
    data class Missing(val coins: Int) : ShopAction
    /** The coins are not known, so nothing can be bought. */
    data class Locked(val price: Int) : ShopAction
}

data class ShopCard(val skin: SnakeSkin, val status: ShopStatus)

/** While [coinsLoading] the count is blank; otherwise a missing one is a dash. */
data class ShopUiState(
    val coins: Int?,
    val coinsLoading: Boolean,
    val selected: SnakeSkin,
    val cards: List<ShopCard>,
    val action: ShopAction,
)
