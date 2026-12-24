package com.acp.snakemath.feature.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.acp.snakemath.data.repository.SettingsRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Plays effects for the whole app. One for each activity, kept through recreation. */
class SoundsViewModel(
    private val settings: SettingsRepository,
    private val sounds: GameSounds,
    private val worker: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private var loadAsked = false

    /**
     * Decodes the effects, once. Call it on the main thread when the first screen has been drawn, so that the
     * decoding does not slow the start of the app. Until a sound is ready, playing it is silent.
     */
    fun load() {
        if (loadAsked) return
        loadAsked = true
        viewModelScope.launch(worker) { sounds.load() }
    }

    /** Returns at once. The saved choice is read at each call. */
    fun play(feedback: GameFeedback) {
        val saved = settings.state.value
        if (saved.loaded && saved.settings.sound) viewModelScope.launch(worker) { sounds.play(feedback) }
    }

    override fun onCleared() {
        // viewModelScope is already cancelled here, and release must not run on the main thread.
        CoroutineScope(worker).launch { sounds.release() }
    }
}
