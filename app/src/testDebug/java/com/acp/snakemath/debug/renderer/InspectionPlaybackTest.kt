package com.acp.snakemath.debug.renderer

import org.junit.Assert.*
import org.junit.Test

class InspectionPlaybackTest {
    private fun initial() = InspectionPlaybackState(PlaybackPosition(0, 0f), false, 240, null)
    @Test fun firstFrameEstablishesBaselineThenHalfIntervalAdvances() {
        val first = advancePlayback(play(initial(), 4), 1_000_000_000, 4)
        assertEquals(PlaybackPosition(0, 0f), first.position)
        val next = advancePlayback(first, 1_120_000_000, 4)
        assertEquals(PlaybackPosition(0, .5f), next.position)
    }
    @Test fun missedTimeAdvancesAtMostOneIntervalAndDiscardsExcess() {
        val first = advancePlayback(play(initial(), 4), 1_000_000_000, 4)
        val next = advancePlayback(first, 2_000_000_000, 4)
        assertEquals(PlaybackPosition(1, 0f), next.position)
        assertEquals(PlaybackPosition(1, .5f), advancePlayback(next, 2_120_000_000, 4).position)
    }
    @Test fun pauseClearsBaselineAndReturnCannotCatchUp() {
        val moving = advancePlayback(play(initial(), 4), 1_000_000_000, 4)
        val paused = pause(moving)
        assertNull(paused.lastFrameNanos)
        assertEquals(paused, advancePlayback(paused, 60_000_000_000, 4))
        val resumed = advancePlayback(play(paused, 4), 60_000_000_000, 4)
        assertEquals(paused.position, resumed.position)
    }
    @Test fun repeatedPlayIsIdempotentAndFinalEndpointRequiresExplicitReplay() {
        val moving = advancePlayback(play(initial(), 2), 1_000_000_000, 2)
        assertEquals(moving, play(moving, 2))
        val last = advancePlayback(advancePlayback(moving, 1_240_000_000, 2), 1_480_000_000, 2)
        assertFalse(last.playing)
        assertEquals(PlaybackPosition(1, 1f), last.position)
        assertNull(last.lastFrameNanos)
        assertEquals(PlaybackPosition(0, 0f), play(last, 2).position)
    }
    @Test fun seekResetAndSpeedChangesPauseAndClearBaseline() {
        val moving = advancePlayback(play(initial(), 4), 1_000_000_000, 4)
        val sought = seek(moving, PlaybackPosition(2, .75f), 4)
        assertFalse(sought.playing)
        assertNull(sought.lastFrameNanos)
        assertEquals(PlaybackPosition(2, .75f), sought.position)
        assertEquals(PlaybackPosition(0, 0f), reset(sought).position)
        assertFalse(changeSpeed(moving, 960).playing)
        assertEquals(960L, changeSpeed(moving, 960).intervalMillis)
    }
}
