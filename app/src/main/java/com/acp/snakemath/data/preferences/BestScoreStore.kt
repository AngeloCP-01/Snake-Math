package com.acp.snakemath.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import com.acp.snakemath.core.model.BestScores
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first

private val CLASSIC_BEST = intPreferencesKey("classic_best_score")
private val MDAS_BEST = intPreferencesKey("mdas_best_score")

/** Only one store may be open on a file at a time. A damaged file is replaced with an empty one. */
fun createPreferencesStore(scope: CoroutineScope, produceFile: () -> File): DataStore<Preferences> =
    PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        scope = scope,
        produceFile = produceFile,
    )

class BestScoreStore(private val preferences: DataStore<Preferences>) {
    suspend fun read(): BestScores = preferences.data.first().bestScores()

    /** Compares and writes in one transaction, so a lower score can never replace a higher one. */
    suspend fun raise(candidate: BestScores): BestScores = preferences.edit {
        val best = it.bestScores().raisedTo(candidate)
        it[CLASSIC_BEST] = best.classic
        it[MDAS_BEST] = best.mdas
    }.bestScores()

    private fun Preferences.bestScores() = BestScores(this[CLASSIC_BEST] ?: 0, this[MDAS_BEST] ?: 0)
}
