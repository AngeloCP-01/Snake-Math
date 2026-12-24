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
    @Test fun shortDelayIsAbsorbed() {
        val interval = GameInterval(240, 0, 1000)
        for (committedAt in listOf(1240L, 1241L, 1300L)) assertEquals(1240L, interval.nextStartAt(committedAt))
    }
    @Test fun longDelayGivesTheNextMoveItsFullTime() {
        val interval = GameInterval(240, 0, 1000)
        assertEquals(1301L, interval.nextStartAt(1301))
        assertEquals(5000L, interval.nextStartAt(5000))
    }
    @Test fun resumedMoveUsesItsOwnDueTime() {
        val resumed = GameInterval(240, 90, 6090)
        assertEquals(6240L, resumed.nextStartAt(6250))
        assertEquals(6301L, resumed.nextStartAt(6301))
    }
    @Test(expected = IllegalArgumentException::class) fun rejectsZeroDuration() { GameInterval(0, 0, null) }
}
