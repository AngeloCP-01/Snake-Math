package com.acp.snakemath.data.preferences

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

class CoinStoreTest {
    @get:Rule val folder = TemporaryFolder()
    private val jobs = mutableListOf<Job>()
    private val file by lazy { File(folder.root, "coins.preferences_pb") }

    @After fun closeStores() = runBlocking { jobs.forEach { it.cancelAndJoin() } }

    private fun open() = Job().also { jobs += it }.let {
        createPreferencesStore(CoroutineScope(Dispatchers.IO + it)) { file }
    }

    @Test fun coinsSurviveClosingAndLeaveScoresAndSettingsAlone() = runTest {
        val first = open()
        BestScoreStore(first).raise(BestScores(120, 40))
        SettingsStore(first).write(GameSettings(sound = false, music = true, vibration = false))
        assertEquals(0, CoinStore(first).read())
        CoinStore(first).write(258)
        jobs.last().cancelAndJoin()

        val again = open()
        assertEquals(258, CoinStore(again).read())
        assertEquals(BestScores(120, 40), BestScoreStore(again).read())
        assertEquals(GameSettings(sound = false, music = true, vibration = false), SettingsStore(again).read())
    }
}
