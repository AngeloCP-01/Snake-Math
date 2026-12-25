package com.acp.snakemath.data.preferences

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.acp.snakemath.core.model.BestScores
import com.acp.snakemath.core.model.GameSettings
import com.acp.snakemath.core.model.ShopKind
import java.io.File
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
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

    @Test fun theWalletSurvivesClosingAndLeavesScoresAndSettingsAlone() = runTest {
        val first = open()
        BestScoreStore(first).raise(BestScores(120, 40))
        SettingsStore(first).write(GameSettings(sound = false, music = true, vibration = false))
        assertEquals(SavedWallet(), CoinStore(first).read())
        val wallet = SavedWallet(258, mapOf(ShopKind.SNAKE to setOf("tiger", "from_later")),
            mapOf(ShopKind.SNAKE to "tiger"))
        CoinStore(first).write(wallet)
        jobs.last().cancelAndJoin()

        val again = open()
        assertEquals(wallet, CoinStore(again).read())
        assertEquals(BestScores(120, 40), BestScoreStore(again).read())
        assertEquals(GameSettings(sound = false, music = true, vibration = false), SettingsStore(again).read())
    }

    /** The file as T-041 wrote it has no board keys. */
    @Test fun aFileWithoutBoardsKeepsItsCoinsAndSnakes() = runTest {
        val store = open()
        store.edit {
            it[intPreferencesKey("coins")] = 75
            it[stringSetPreferencesKey("owned_snakes")] = setOf("berry")
            it[stringPreferencesKey("snake_in_use")] = "berry"
        }
        assertEquals(SavedWallet(75, mapOf(ShopKind.SNAKE to setOf("berry")), mapOf(ShopKind.SNAKE to "berry")),
            CoinStore(store).read())
    }

    /** Only a test APK gives coins to start with, and only to a wallet that was never saved. */
    @Test fun startCoinsAreOnlyForAWalletThatWasNeverSaved() = runTest {
        val store = open()
        assertEquals(0, CoinStore(store).read().coins)
        assertEquals(3000, CoinStore(store, startCoins = 3000).read().coins)
        CoinStore(store, startCoins = 3000).write(SavedWallet(0))
        assertEquals(0, CoinStore(store, startCoins = 3000).read().coins)
    }

    @Test fun boardsAreSavedUnderTheirOwnKeys() = runTest {
        val store = open()
        val wallet = SavedWallet(40, mapOf(ShopKind.SNAKE to setOf("berry"), ShopKind.BOARD to setOf("snow")),
            mapOf(ShopKind.SNAKE to "berry", ShopKind.BOARD to "snow"))
        CoinStore(store).write(wallet)
        val saved = store.data.first()
        assertEquals(setOf("snow"), saved[stringSetPreferencesKey("owned_boards")])
        assertEquals("snow", saved[stringPreferencesKey("board_in_use")])
        assertEquals(wallet, CoinStore(store).read())
    }
}
