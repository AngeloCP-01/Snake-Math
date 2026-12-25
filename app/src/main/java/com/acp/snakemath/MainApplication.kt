package com.acp.snakemath

import android.app.Application
import android.util.Log
import androidx.datastore.preferences.preferencesDataStoreFile
import com.acp.snakemath.data.preferences.BestScoreStore
import com.acp.snakemath.data.preferences.CoinStore
import com.acp.snakemath.data.preferences.SettingsStore
import com.acp.snakemath.data.preferences.createPreferencesStore
import com.acp.snakemath.data.repository.BestScoreRepository
import com.acp.snakemath.data.repository.CoinRepository
import com.acp.snakemath.data.repository.PreferencesBestScoreRepository
import com.acp.snakemath.data.repository.PreferencesCoinRepository
import com.acp.snakemath.data.repository.PreferencesSettingsRepository
import com.acp.snakemath.data.repository.SettingsRepository
import com.acp.snakemath.feature.game.DeviceMusic
import com.acp.snakemath.feature.game.DeviceSounds
import com.acp.snakemath.feature.game.DeviceVibration
import com.acp.snakemath.feature.game.GameDevices
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class MainApplication : Application() {
    lateinit var bestScores: BestScoreRepository
        private set
    lateinit var settings: SettingsRepository
        private set
    lateinit var coins: CoinRepository
        private set

    /** Nothing is opened until a screen asks for it. */
    val devices: GameDevices by lazy {
        GameDevices(DeviceVibration(this), openSounds = { DeviceSounds(this) }, openMusic = { DeviceMusic(this) })
    }

    override fun onCreate() {
        super.onCreate()
        // Loading starts before the first screen. The file path is resolved on the IO scope.
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        // Scores, settings and coins share one store: a file may have only one open at a time.
        val preferences = createPreferencesStore(scope) { preferencesDataStoreFile("snake_math") }
        bestScores = PreferencesBestScoreRepository(BestScoreStore(preferences), scope) {
            Log.w("BestScores", "Best score storage failed", it)
        }
        settings = PreferencesSettingsRepository(SettingsStore(preferences), scope) {
            Log.w("Settings", "Settings storage failed", it)
        }
        coins = PreferencesCoinRepository(CoinStore(preferences, BuildConfig.START_COINS), scope) {
            Log.w("Coins", "Coin storage failed", it)
        }
    }
}
