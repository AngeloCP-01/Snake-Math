package com.acp.snakemath.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.acp.snakemath.core.model.GameSettings
import kotlinx.coroutines.flow.first

private val SOUND = booleanPreferencesKey("sound_enabled")
private val MUSIC = booleanPreferencesKey("music_enabled")
private val VIBRATION = booleanPreferencesKey("vibration_enabled")

/** Shares the best scores' store, so it only ever touches its own three keys. */
class SettingsStore(private val preferences: DataStore<Preferences>) {
    suspend fun read(): GameSettings = preferences.data.first().let {
        val defaults = GameSettings()
        GameSettings(it[SOUND] ?: defaults.sound, it[MUSIC] ?: defaults.music, it[VIBRATION] ?: defaults.vibration)
    }

    suspend fun write(settings: GameSettings) {
        preferences.edit {
            it[SOUND] = settings.sound
            it[MUSIC] = settings.music
            it[VIBRATION] = settings.vibration
        }
    }
}
