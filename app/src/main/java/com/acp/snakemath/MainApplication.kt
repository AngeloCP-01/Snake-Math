package com.acp.snakemath

import android.app.Application
import android.util.Log
import androidx.datastore.preferences.preferencesDataStoreFile
import com.acp.snakemath.data.preferences.BestScoreStore
import com.acp.snakemath.data.preferences.createPreferencesStore
import com.acp.snakemath.data.repository.BestScoreRepository
import com.acp.snakemath.data.repository.PreferencesBestScoreRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class MainApplication : Application() {
    lateinit var bestScores: BestScoreRepository
        private set

    override fun onCreate() {
        super.onCreate()
        // Loading starts before the first screen. The file path is resolved on the IO scope.
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val store = BestScoreStore(createPreferencesStore(scope) { preferencesDataStoreFile("snake_math") })
        bestScores = PreferencesBestScoreRepository(store, scope) {
            Log.w("BestScores", "Best score storage failed", it)
        }
    }
}
