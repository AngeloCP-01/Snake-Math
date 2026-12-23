package com.acp.snakemath.data.preferences

import android.os.Build
import android.os.StrictMode
import android.os.strictmode.Violation
import androidx.test.platform.app.InstrumentationRegistry
import com.acp.snakemath.core.model.BestScores
import com.acp.snakemath.core.model.GameMode
import com.acp.snakemath.data.repository.PreferencesBestScoreRepository
import java.io.File
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class BestScoreStoreDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val file = File(instrumentation.targetContext.cacheDir, "${UUID.randomUUID()}.preferences_pb")
    private val jobs = mutableListOf<Job>()

    @After fun cleanUp() {
        runBlocking { jobs.forEach { it.cancelAndJoin() } }
        file.delete()
    }

    private fun scope() = CoroutineScope(Dispatchers.IO + Job().also { jobs += it })

    private fun open(scope: CoroutineScope = scope()) = BestScoreStore(createPreferencesStore(scope) { file })

    @Test fun scoresSurviveReopeningOnAndroid() = runBlocking {
        val store = open()
        store.raise(BestScores(classic = 10))
        // The second write proves that Android replaces an existing file.
        store.raise(BestScores(classic = 20))
        jobs.last().cancelAndJoin()
        assertEquals(20, open().read().classic)
    }

    @Test fun mainThreadNeverTouchesTheDisk() {
        assumeTrue(Build.VERSION.SDK_INT >= 28)
        val violations = CopyOnWriteArrayList<Violation>()
        val scope = scope()
        lateinit var previous: StrictMode.ThreadPolicy
        lateinit var store: BestScoreStore
        instrumentation.runOnMainSync {
            previous = StrictMode.getThreadPolicy()
            StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder().detectDiskReads().detectDiskWrites()
                .penaltyListener({ it.run() }) { violations += it }.build())
        }
        try {
            instrumentation.runOnMainSync {
                store = open(scope)
                PreferencesBestScoreRepository(store, scope).submit(GameMode.CLASSIC, 10)
            }
            runBlocking { withTimeout(10_000) { while (store.read().classic != 10) delay(20) } }
            // Violations are delivered after the offending message, so let the main queue drain.
            instrumentation.waitForIdleSync()
            assertEquals(emptyList<Violation>(), violations.toList())
            // The same policy does report a deliberate read, so the empty list above means something.
            instrumentation.runOnMainSync { file.exists() }
            instrumentation.waitForIdleSync()
            assertTrue(violations.isNotEmpty())
        } finally {
            instrumentation.runOnMainSync { StrictMode.setThreadPolicy(previous) }
        }
    }
}
