package com.acp.snakemath.data.repository

import com.acp.snakemath.core.model.GameSettings
import com.acp.snakemath.data.preferences.SettingsStore
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private val RETRY_DELAYS_MILLIS = longArrayOf(1_000, 5_000, 30_000)

class PreferencesSettingsRepository(
    private val store: SettingsStore,
    scope: CoroutineScope,
    private val onFailure: (IOException) -> Unit = {},
) : SettingsRepository {
    private val current = MutableStateFlow(SettingsState())
    override val state: StateFlow<SettingsState> = current.asStateFlow()

    private val lock = Any()

    /** Choices made before the file was read, to apply on top of it. Null once it has been. */
    private var earlyEdits: MutableList<(GameSettings) -> GameSettings>? = mutableListOf()

    /** One pending signal is enough: the writer always saves the newest choices. */
    private val saves = Channel<Unit>(Channel.CONFLATED)

    init {
        scope.launch {
            load()
            for (signal in saves) save()
        }
    }

    override fun change(edit: (GameSettings) -> GameSettings) {
        synchronized(lock) {
            earlyEdits?.add(edit)
            current.update {
                it.copy(settings = edit(it.settings), saveFailed = it.saveFailed || (it.loaded && earlyEdits != null))
            }
            saves.trySend(Unit)
        }
    }

    private suspend fun load() {
        var retries = 0
        while (true) {
            val saved = try {
                store.read()
            } catch (failure: IOException) {
                onFailure(failure)
                synchronized(lock) {
                    current.update { it.copy(loaded = true, saveFailed = !earlyEdits.isNullOrEmpty()) }
                }
                val wait = RETRY_DELAYS_MILLIS.getOrNull(retries++)
                if (wait == null) {
                    saves.receive()
                    retries = 0
                } else {
                    withTimeoutOrNull(wait) { saves.receive() }
                }
                continue
            }
            synchronized(lock) {
                val edits = checkNotNull(earlyEdits)
                earlyEdits = null
                current.update { state ->
                    state.copy(settings = edits.fold(saved) { settings, edit -> edit(settings) }, loaded = true)
                }
                // A choice may have woken a read retry and used its signal.
                if (edits.isNotEmpty()) saves.trySend(Unit)
            }
            return
        }
    }

    private suspend fun save() {
        try {
            store.write(current.value.settings)
            current.update { it.copy(saveFailed = false) }
        } catch (failure: IOException) {
            onFailure(failure)
            current.update { it.copy(saveFailed = true) }
        }
    }
}
