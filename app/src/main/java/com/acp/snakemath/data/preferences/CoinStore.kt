package com.acp.snakemath.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import kotlinx.coroutines.flow.first

private val COINS = intPreferencesKey("coins")

/** Shares the best scores' store, so it only ever touches its own key. */
class CoinStore(private val preferences: DataStore<Preferences>) {
    suspend fun read(): Int = preferences.data.first()[COINS] ?: 0

    /** Writes the whole total, never an amount to add, so that writing twice is harmless. */
    suspend fun write(total: Int) {
        preferences.edit { it[COINS] = total }
    }
}
