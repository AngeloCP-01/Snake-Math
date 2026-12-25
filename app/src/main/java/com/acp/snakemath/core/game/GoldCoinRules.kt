package com.acp.snakemath.core.game

import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.CoinField
import com.acp.snakemath.core.model.GOLD_COIN_CHECK_INTERVAL_MILLIS
import com.acp.snakemath.core.model.GOLD_COIN_STAY_MILLIS
import com.acp.snakemath.core.model.GoldCoin
import com.acp.snakemath.core.model.GridPoint

/** The gold coin's clock, the same for both modes. */
internal object GoldCoinRules {
    private const val PERCENT_ROLL_BOUND = 100
    private const val APPEARANCE_PERCENT = 50

    /**
     * Ends a coin whose time is up and, when a check is due, maybe brings one to a cell outside [taken].
     * Call after resolving the move, so that a coin caught at its last moment still counts. [activeMillis]
     * is the time the round has been played.
     */
    fun advanceWindow(field: CoinField, activeMillis: Long, board: BoardSize, taken: Set<GridPoint>,
        chooseIndex: (Int) -> Int): CoinField {
        if (activeMillis < field.nextCheckMillis) {
            val coin = field.coin
            return if (coin != null && activeMillis >= coin.expiresAtMillis) field.copy(coin = null) else field
        }

        // As with crickets, a late check opens only the stretch now being played.
        val windowAge = activeMillis % GOLD_COIN_CHECK_INTERVAL_MILLIS
        val windowStart = activeMillis - windowAge
        val nextCheck = windowStart + GOLD_COIN_CHECK_INTERVAL_MILLIS
        if (windowAge >= GOLD_COIN_STAY_MILLIS ||
            chooseBounded(PERCENT_ROLL_BOUND, chooseIndex) >= APPEARANCE_PERCENT
        ) {
            return CoinField(null, nextCheck)
        }

        val free = buildList {
            for (y in 0 until board.rows) for (x in 0 until board.columns) {
                val point = GridPoint(x, y)
                if (point !in taken) add(point)
            }
        }
        if (free.isEmpty()) return CoinField(null, nextCheck)
        val cell = free[chooseBounded(free.size, chooseIndex)]
        return CoinField(GoldCoin(cell, windowStart + GOLD_COIN_STAY_MILLIS), nextCheck)
    }

    private fun chooseBounded(bound: Int, chooseIndex: (Int) -> Int): Int {
        val index = chooseIndex(bound)
        require(index in 0 until bound) { "Coin choice must be in 0 until $bound" }
        return index
    }
}
