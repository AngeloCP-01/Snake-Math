package com.acp.snakemath.feature.game

import org.junit.Assert.*
import org.junit.Test

class GameIntervalTest {
    @Test fun pauseAndResumePreserveActiveTime() {
        val active = GameInterval(240, 0, 1000)
        assertEquals(.375f, active.fractionAt(1090), 0f)
        val paused = active.pause(1090)
        assertEquals(90L, paused.elapsedAt(6090))
        assertEquals(paused, paused.pause(6090))
        val resumed = paused.resume(6090)
        assertEquals(resumed, resumed.resume(6100))
        assertEquals(239L, resumed.elapsedAt(6239))
        assertEquals(240L, resumed.elapsedAt(6240))
    }
    @Test fun clampsNegativeAndOverdueSamples() {
        val interval = GameInterval(240, 40, 100)
        assertEquals(40L, interval.elapsedAt(50))
        assertEquals(1f, interval.fractionAt(5000), 0f)
    }
    @Test(expected = IllegalArgumentException::class) fun rejectsZeroDuration() { GameInterval(0, 0, null) }
}
