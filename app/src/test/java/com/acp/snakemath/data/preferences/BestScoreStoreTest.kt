package com.acp.snakemath.data.preferences

import com.acp.snakemath.core.model.BestScores
import java.io.File
import java.io.IOException
import kotlinx.coroutines.*
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BestScoreStoreTest {
    @get:Rule val folder = TemporaryFolder()
    private val jobs = mutableListOf<Job>()
    private val file by lazy { File(folder.root, "scores.preferences_pb") }

    @After fun closeStores() = runBlocking { jobs.forEach { it.cancelAndJoin() } }

    private fun open(): BestScoreStore {
        val job = Job().also { jobs += it }
        return BestScoreStore(createPreferencesStore(CoroutineScope(Dispatchers.IO + job)) { file })
    }

    /** Two open stores on one file are an error, so close the last one first. */
    private suspend fun reopen(): BestScoreStore {
        jobs.last().cancelAndJoin()
        return open()
    }

    @Test fun missingFileReadsZeroForBothModes() = runTest {
        assertEquals(BestScores(0, 0), open().read())
    }

    @Test fun scoresSurviveReopening() = runTest {
        val store = open()
        store.raise(BestScores(classic = 120))
        store.raise(BestScores(mdas = 40))
        assertEquals(BestScores(120, 40), reopen().read())
    }

    @Test fun lowerScoreNeverReplacesHigher() = runTest {
        val store = open()
        store.raise(BestScores(classic = 120))
        assertEquals(BestScores(classic = 120), store.raise(BestScores(classic = 30)))
        assertEquals(BestScores(classic = 120), reopen().read())
    }

    @Test fun concurrentRaisesKeepTheHighest() = runTest {
        val store = open()
        (1..100).shuffled(java.util.Random(7))
            .map { score -> async(Dispatchers.Default) { store.raise(BestScores(classic = score)) } }
            .awaitAll()
        assertEquals(100, store.read().classic)
    }

    @Test fun damagedFileRestartsAtZeroAndSavesAgain() = runTest {
        file.writeBytes(byteArrayOf(0x0A, 0x7F))
        val store = open()
        assertEquals(BestScores(), store.read())
        store.raise(BestScores(classic = 40))
        assertEquals(40, reopen().read().classic)
    }

    @Test fun unreadableFileThrowsAndRecovers() = runTest {
        assertTrue(file.mkdir())
        val store = open()
        assertIoFailure { store.read() }
        assertIoFailure { store.raise(BestScores(classic = 40)) }
        assertTrue(file.isDirectory)
        assertTrue(file.delete())
        assertEquals(40, store.raise(BestScores(classic = 40)).classic)
    }

    private suspend fun assertIoFailure(block: suspend () -> Unit) {
        try {
            block()
            fail("Expected an IOException")
        } catch (_: IOException) {
        }
    }
}
