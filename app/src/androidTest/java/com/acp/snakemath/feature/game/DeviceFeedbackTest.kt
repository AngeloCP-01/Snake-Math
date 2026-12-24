package com.acp.snakemath.feature.game

import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import kotlin.concurrent.thread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Test

/** The real sound and vibration devices. Whether they can be heard or felt needs a person. */
class DeviceFeedbackTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun everySoundLoads() {
        val sounds = DeviceSounds(context)
        try {
            sounds.load()
            val deadline = SystemClock.elapsedRealtime() + 5_000
            while (sounds.ready.size < GameFeedback.entries.size && SystemClock.elapsedRealtime() < deadline) {
                Thread.sleep(50)
            }
            assertEquals(GameFeedback.entries.toSet(), sounds.ready)
            GameFeedback.entries.forEach(sounds::play)
        } finally {
            sounds.release()
        }
        GameFeedback.entries.forEach(sounds::play)
        sounds.load()
        sounds.release()
    }

    @Test fun vibratorAcceptsBothEffects() {
        val vibration = DeviceVibration(context)
        assumeTrue("This device has no vibrator", vibration.available)
        var failure: Throwable? = null
        thread {
            try {
                vibration.play(GameFeedback.EAT)
                vibration.play(GameFeedback.MISTAKE)
            } catch (thrown: Throwable) {
                failure = thrown
            }
        }.join(5_000)
        assertNull(failure)
    }
}
