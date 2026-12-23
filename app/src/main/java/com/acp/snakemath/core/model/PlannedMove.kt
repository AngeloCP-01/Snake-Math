package com.acp.snakemath.core.model

/** Fixed outcome for one interval; cells and score change only at commit. */
data class PlannedMove(
    val direction: Direction,
    val destination: GridPoint,
    val grows: Boolean,
    val hitsBody: Boolean,
    val collectsApple: Boolean = grows,
    val cricketId: Long? = null,
)
