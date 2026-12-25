package com.acp.snakemath.feature.shop

import com.acp.snakemath.core.model.BoardTheme
import com.acp.snakemath.core.model.ShopItem
import com.acp.snakemath.core.model.ShopKind
import com.acp.snakemath.core.model.SnakeSkin

/** What a card says below its picture. */
sealed interface ShopStatus {
    data object InUse : ShopStatus
    data object Owned : ShopStatus
    data class Price(val coins: Int) : ShopStatus
}

/** What the one button does, for the thing that is shown. */
sealed interface ShopAction {
    data class Buy(val price: Int) : ShopAction
    data object Use : ShopAction
    data object InUse : ShopAction
    /** Too few coins: [coins] more are needed. */
    data class Missing(val coins: Int) : ShopAction
    /** The coins are not known, so nothing can be bought. */
    data class Locked(val price: Int) : ShopAction
}

data class ShopCard(val item: ShopItem, val status: ShopStatus)

/**
 * [tab] is the sort on show, [cards] its things and [selected] the one the button is about. The preview shows
 * [skin] on [board]: the one of the tab's sort is the selected one, the other the one in use. While
 * [coinsLoading] the count is blank; otherwise a missing one is a dash.
 */
data class ShopUiState(
    val coins: Int?,
    val coinsLoading: Boolean,
    val tab: ShopKind,
    val selected: ShopItem,
    val skin: SnakeSkin,
    val board: BoardTheme,
    val cards: List<ShopCard>,
    val action: ShopAction,
)
