package com.acp.snakemath.core.model

/** A gold coin lying on [cell] until the round has been played for [expiresAtMillis]. */
data class GoldCoin(val cell: GridPoint, val expiresAtMillis: Long)

/** The gold coin of a round and its check clock. A round without one has gold coins off. */
data class CoinField(val coin: GoldCoin? = null, val nextCheckMillis: Long = GOLD_COIN_CHECK_INTERVAL_MILLIS)

/** One check in each of these stretches of active play (T-040). */
const val GOLD_COIN_CHECK_INTERVAL_MILLIS = 20_000L
/** How long a gold coin stays, counted from the start of its stretch. */
const val GOLD_COIN_STAY_MILLIS = 8_000L
