package com.acp.snakemath.debug.renderer

data class PlaybackPosition(val intervalIndex: Int, val fraction: Float)
data class InspectionPlaybackState(val position: PlaybackPosition, val playing: Boolean,
    val intervalMillis: Long, val lastFrameNanos: Long?)

fun pause(state: InspectionPlaybackState) = state.copy(playing = false, lastFrameNanos = null)
fun reset(state: InspectionPlaybackState) = pause(state).copy(position = PlaybackPosition(0, 0f))
fun seek(state: InspectionPlaybackState, position: PlaybackPosition, intervalCount: Int) = pause(state).copy(
    position = PlaybackPosition(position.intervalIndex.coerceIn(0, intervalCount - 1),
        if (position.fraction.isNaN()) 0f else position.fraction.coerceIn(0f, 1f)))
fun changeSpeed(state: InspectionPlaybackState, intervalMillis: Long): InspectionPlaybackState {
    require(intervalMillis in listOf(240L, 480L, 960L))
    return pause(state).copy(intervalMillis = intervalMillis)
}
fun play(state: InspectionPlaybackState, intervalCount: Int): InspectionPlaybackState {
    if (state.playing) return state
    val position = if (state.position.intervalIndex == intervalCount - 1 && state.position.fraction >= 1f)
        PlaybackPosition(0, 0f) else state.position
    return state.copy(position = position, playing = true, lastFrameNanos = null)
}

/** One display callback advances at most one interval; missed time is deliberately discarded. */
fun advancePlayback(state: InspectionPlaybackState, frameTimeNanos: Long, intervalCount: Int): InspectionPlaybackState {
    if (!state.playing) return state
    val previous = state.lastFrameNanos ?: return state.copy(lastFrameNanos = frameTimeNanos)
    if (frameTimeNanos <= previous) return state
    val fraction = state.position.fraction + (frameTimeNanos - previous) / (state.intervalMillis * 1_000_000f)
    val position = if (fraction >= 1f) {
        if (state.position.intervalIndex == intervalCount - 1) PlaybackPosition(intervalCount - 1, 1f)
        else PlaybackPosition(state.position.intervalIndex + 1, 0f)
    } else state.position.copy(fraction = fraction)
    return if (position.intervalIndex == intervalCount - 1 && position.fraction == 1f)
        state.copy(position = position, playing = false, lastFrameNanos = null)
    else state.copy(position = position, lastFrameNanos = frameTimeNanos)
}
