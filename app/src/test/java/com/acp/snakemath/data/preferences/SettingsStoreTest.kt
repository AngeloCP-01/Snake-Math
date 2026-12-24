package com.acp.snakemath.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.acp.snakemath.core.model.BestScores
import com.acp.snakemath.core.model.GameSettings
import java.io.File
import kotlinx.coroutines.*
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsStoreTest {
    @get:Rule val folder = TemporaryFolder()
    private val jobs = mutableListOf<Job>()
    private val file by lazy { File(folder.root, "settings.preferences_pb") }

    @After fun closeStores() = runBlocking { jobs.forEach { it.cancelAndJoin() } }

    private fun open(): DataStore<Preferences> {
        val job = Job().also { jobs += it }
        return createPreferencesStore(CoroutineScope(Dispatchers.IO + job)) { file }
    }

    /** Two open stores on one file are an error, so close the last one first. */
    private suspend fun reopen(): DataStore<Preferences> {
        jobs.last().cancelAndJoin()
        return open()
    }

    @Test fun missingFileReadsDefaults() = runTest {
        assertEquals(GameSettings(sound = true, music = true, vibration = false), SettingsStore(open()).read())
    }

    @Test fun choicesSurviveReopening() = runTest {
        val opposite = GameSettings(sound = false, music = false, vibration = true)
        SettingsStore(open()).write(opposite)
        assertEquals(opposite, SettingsStore(reopen()).read())
    }

    @Test fun settingsAndScoresKeepEachOther() = runTest {
        val preferences = open()
        val scores = BestScoreStore(preferences)
        val settings = SettingsStore(preferences)
        val last = GameSettings(sound = true, music = false, vibration = true)
        scores.raise(BestScores(classic = 120))
        settings.write(GameSettings(sound = false))
        scores.raise(BestScores(mdas = 40))
        settings.write(last)

        val reopened = reopen()
        assertEquals(BestScores(120, 40), BestScoreStore(reopened).read())
        assertEquals(last, SettingsStore(reopened).read())
    }
}
