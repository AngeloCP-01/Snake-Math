package com.acp.snakemath.core.model

/** Every amount of coins the game gives (T-040). Crickets and wrong answers give none. */
object CoinValues {
    const val APPLE = 1
    const val GOLD_COIN = 5

    fun rightAnswer(difficulty: MdasDifficulty) = when (difficulty) {
        MdasDifficulty.EASY -> 1
        MdasDifficulty.MEDIUM -> 2
        MdasDifficulty.HARD -> 3
    }
}
