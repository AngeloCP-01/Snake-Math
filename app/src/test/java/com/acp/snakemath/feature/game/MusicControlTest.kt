package com.acp.snakemath.feature.game

import org.junit.Assert.assertEquals
import org.junit.Test

class MusicControlTest {
    private class Recording : MusicOutput {
        val calls = mutableListOf<String>()
        var grant = true
        override fun requestFocus(): Boolean { calls += "request"; return grant }
        override fun abandonFocus() { calls += "abandon" }
        override fun start() { calls += "start" }
        override fun stop() { calls += "stop" }

        /** The calls since the last look. */
        fun take() = calls.toList().also { calls.clear() }
    }

    private val output = Recording()
    private val control = MusicControl(output)

    private fun playing() = control.also { it.play(); output.take() }

    @Test fun refusedFocusStaysSilent() {
        output.grant = false
        control.play()
        assertEquals(listOf("request"), output.take())
        output.grant = true
        control.play()
        assertEquals(listOf("request", "start"), output.take())
    }

    @Test fun shortInterruptionContinues() {
        playing()
        control.focusChanged(FocusChange.PAUSED)
        assertEquals(listOf("stop"), output.take())
        control.focusChanged(FocusChange.GAINED)
        assertEquals(listOf("start"), output.take())
    }

    @Test fun pausedRoundDoesNotContinue() {
        playing()
        control.focusChanged(FocusChange.PAUSED)
        control.pause()
        output.take()
        control.focusChanged(FocusChange.GAINED)
        assertEquals(emptyList<String>(), output.take())
    }

    @Test fun lostFocusStaysSilentUntilTheNextPlay() {
        playing()
        control.focusChanged(FocusChange.LOST)
        assertEquals(listOf("stop", "abandon"), output.take())
        control.focusChanged(FocusChange.GAINED)
        assertEquals(emptyList<String>(), output.take())
        control.play()
        assertEquals(listOf("request", "start"), output.take())
    }

    @Test fun repeatedCallsDoNothing() {
        control.play(); control.play()
        assertEquals(listOf("request", "start"), output.take())
        control.pause(); control.pause()
        assertEquals(listOf("stop", "abandon"), output.take())
    }
}
