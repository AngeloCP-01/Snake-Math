package com.acp.snakemath.feature.game

import org.junit.Assert.assertEquals
import org.junit.Test

class LoopingTuneTest {
    /** Each sample is its own position, so what was taken shows where it came from. */
    private val samples = ShortArray(10) { it.toShort() }
    private val heard = mutableListOf<Int>()

    /** Takes at most [room] samples in all, like a buffer with that much free space. */
    private fun LoopingTune.fill(most: Int, room: Int = most): Int {
        var free = room
        return write(most) { from, offset, count ->
            val taken = minOf(count, free)
            for (index in offset until offset + taken) heard += from[index].toInt()
            free -= taken
            taken
        }
    }

    private fun assertHeard(vararg expected: Int) {
        assertEquals(expected.toList(), heard.toList())
        heard.clear()
    }

    @Test fun wrapsInTheMiddleOfAPiece() {
        val tune = LoopingTune(samples)
        assertEquals(8, tune.fill(8))
        assertHeard(0, 1, 2, 3, 4, 5, 6, 7)
        assertEquals(5, tune.fill(5))
        assertHeard(8, 9, 0, 1, 2)
    }

    @Test fun aPieceLongerThanTheRestWrapsAgainAndAgain() {
        val tune = LoopingTune(samples)
        tune.fill(7)
        heard.clear()
        assertEquals(25, tune.fill(25))
        assertEquals(List(25) { (7 + it) % 10 }, heard.toList())
    }

    @Test fun continuesExactlyWhereAShortWriteStopped() {
        val tune = LoopingTune(samples)
        assertEquals(6, tune.fill(most = 100, room = 6))
        assertHeard(0, 1, 2, 3, 4, 5)
        // A paused track with no free room takes nothing, and the place stays.
        assertEquals(0, tune.fill(most = 100, room = 0))
        assertHeard()
        assertEquals(6, tune.fill(most = 100, room = 6))
        assertHeard(6, 7, 8, 9, 0, 1)
        assertEquals(2, tune.fill(2))
        assertHeard(2, 3)
    }

    @Test fun aFailedWriteKeepsThePlaceAndReturnsTheError() {
        val tune = LoopingTune(samples)
        tune.fill(4)
        heard.clear()
        assertEquals(-6, tune.write(100) { _, _, _ -> -6 })
        tune.fill(2)
        assertHeard(4, 5)
    }

    @Test(expected = IllegalArgumentException::class)
    fun anEmptyTuneIsRefused() {
        LoopingTune(ShortArray(0))
    }
}
