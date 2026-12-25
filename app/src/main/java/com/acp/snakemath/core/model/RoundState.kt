package com.acp.snakemath.core.model

/** What the owner and board need from a round in either mode. */
sealed interface RoundState {
    val board: BoardSize
    val snake: List<GridPoint>
    val direction: Direction
    val plannedMove: PlannedMove?
    val score: Int
    /** Earned in this round so far. */
    val coins: Int
    val goldCoin: GoldCoin?
}
