package com.acp.snakemath.core.model

data class BestScores(val classic: Int = 0, val mdas: Int = 0) {
    /** Never lowers a value. */
    fun raised(mode: GameMode, score: Int): BestScores = raisedTo(when (mode) {
        GameMode.CLASSIC -> BestScores(classic = score)
        GameMode.MDAS -> BestScores(mdas = score)
    })

    /** The higher value for each mode. */
    fun raisedTo(other: BestScores) = BestScores(maxOf(classic, other.classic), maxOf(mdas, other.mdas))
}
