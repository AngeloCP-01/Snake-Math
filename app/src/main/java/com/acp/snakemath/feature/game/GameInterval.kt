package com.acp.snakemath.feature.game

data class GameInterval(val tickMillis: Long, val elapsedMillis: Long, val startedAtMillis: Long?) {
    init { require(tickMillis > 0); require(elapsedMillis in 0..tickMillis) }
    fun elapsedAt(nowMillis: Long): Long {
        val remaining = tickMillis - elapsedMillis
        val segment = startedAtMillis?.let { (nowMillis - it).coerceIn(0, remaining) } ?: 0L
        return elapsedMillis + segment
    }
    fun fractionAt(nowMillis: Long): Float = elapsedAt(nowMillis).toFloat() / tickMillis
    fun pause(nowMillis: Long): GameInterval =
        if (startedAtMillis == null) this else copy(elapsedMillis = elapsedAt(nowMillis), startedAtMillis = null)
    fun resume(nowMillis: Long): GameInterval =
        if (startedAtMillis != null) this else copy(startedAtMillis = nowMillis)
    /** When the next move starts counting. A short delay is absorbed. After a longer one the next move gets its full time. */
    fun nextStartAt(committedAtMillis: Long): Long {
        val due = checkNotNull(startedAtMillis) + tickMillis - elapsedMillis
        return if (committedAtMillis - due in 0..tickMillis / 4) due else committedAtMillis
    }
}
