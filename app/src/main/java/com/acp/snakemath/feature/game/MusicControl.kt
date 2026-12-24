package com.acp.snakemath.feature.game

internal enum class FocusChange { GAINED, PAUSED, LOST }

internal interface MusicOutput {
    fun requestFocus(): Boolean
    fun abandonFocus()

    /** Opens the file on first use. */
    fun start()

    /** Keeps the place in the tune. */
    fun stop()
}

/** Decides when the tune sounds. Call it from one thread only. */
internal class MusicControl(private val output: MusicOutput) {
    private var wanted = false

    fun play() {
        if (wanted) return
        wanted = output.requestFocus()
        if (wanted) output.start()
    }

    fun pause() {
        if (!wanted) return
        wanted = false
        output.stop()
        output.abandonFocus()
    }

    fun focusChanged(change: FocusChange) {
        if (!wanted) return
        when (change) {
            FocusChange.GAINED -> output.start()
            FocusChange.PAUSED -> output.stop()
            FocusChange.LOST -> pause() // only a new play() starts it again
        }
    }
}
