package com.acp.snakemath.feature.game

/**
 * A decoded tune that repeats without end. It keeps its place from one write to the next, also across a pause.
 * Call it from one thread only.
 */
internal class LoopingTune(private val samples: ShortArray) {
    private var next = 0

    init {
        require(samples.isNotEmpty()) { "Nothing to play" }
    }

    /**
     * Hands the tune to [write] in runs, from where it stopped, until [most] samples are taken or [write] takes
     * less than it was offered. Returns how many were taken, or [write]'s negative error.
     */
    fun write(most: Int, write: (samples: ShortArray, offset: Int, count: Int) -> Int): Int {
        var taken = 0
        while (taken < most) {
            val offered = minOf(most - taken, samples.size - next)
            val accepted = write(samples, next, offered)
            if (accepted < 0) return accepted
            next = (next + accepted) % samples.size
            taken += accepted
            if (accepted < offered) break
        }
        return taken
    }
}
