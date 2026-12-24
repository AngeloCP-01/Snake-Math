package com.acp.snakemath.feature.game

import android.media.AudioManager
import android.os.Looper
import android.os.SystemClock
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.platform.app.InstrumentationRegistry
import com.acp.snakemath.R
import com.acp.snakemath.app.MainActivity
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val RATE = 32_000

/** The real music player. Newer Android gives audio focus only to the app in front, so one is. */
class DeviceMusicTest {
    @get:Rule val rule = ActivityScenarioRule(MainActivity::class.java)

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val made = mutableListOf<DeviceMusic>()

    private fun music() = DeviceMusic(context).also { made += it }

    private fun music(read: (android.content.Context) -> DecodedTune) = DeviceMusic(context, read).also { made += it }

    @After fun release() = made.forEach { it.release() }

    private fun DeviceMusic.awaitPlaying(expected: Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 5_000
        while (playing != expected && SystemClock.elapsedRealtime() < deadline) Thread.sleep(50)
        assertEquals(expected, playing)
    }

    private fun DeviceMusic.assertStaysSilent() {
        val deadline = SystemClock.elapsedRealtime() + 2_000
        while (SystemClock.elapsedRealtime() < deadline) {
            assertFalse(playing)
            Thread.sleep(50)
        }
    }

    private fun DeviceMusic.awaitFramesAbove(frames: Int) {
        val deadline = SystemClock.elapsedRealtime() + 10_000
        while (playedFrames() <= frames && SystemClock.elapsedRealtime() < deadline) Thread.sleep(100)
        val played = playedFrames()
        assertTrue("Only $played frames played, wanted more than $frames", played > frames)
    }

    @Test fun playsPausesAndContinuesFromTheSamePlace() {
        val music = music()
        music.play()
        music.awaitPlaying(true)
        music.awaitFramesAbove(RATE)
        music.pause()
        music.awaitPlaying(false)
        val paused = music.playedFrames()
        Thread.sleep(1_000)
        assertEquals(paused, music.playedFrames())
        music.play()
        music.awaitPlaying(true)
        // The same track goes on counting. A restart would begin again near zero.
        music.awaitFramesAbove(paused + RATE / 2)
    }

    @Test fun aTuneShorterThanTheBufferKeepsLooping() {
        // A tenth of a second of silence.
        val music = music { DecodedTune(ShortArray(RATE / 10 * 2), RATE, 2) }
        music.play()
        music.awaitPlaying(true)
        music.awaitFramesAbove(3 * RATE)
        assertTrue(music.playing)
    }

    @Test fun theTuneIsReadOnTheMusicThreadAndTheCallerDoesNotWait() {
        val release = CountDownLatch(1)
        var reader: Thread? = null
        val music = music {
            reader = Thread.currentThread()
            release.await(5, TimeUnit.SECONDS)
            it.readTune(R.raw.music_round)
        }
        music.play()
        // Both calls returned while the read is still held.
        release.countDown()
        music.awaitPlaying(true)
        assertEquals("music", reader?.name)
        assertNotEquals(Looper.getMainLooper().thread, reader)
    }

    @Suppress("DEPRECATION") // The older call is enough to stand in for another app.
    @Test fun anotherRequestStopsIt() {
        val music = music()
        music.play()
        music.awaitPlaying(true)
        val audio = context.getSystemService(AudioManager::class.java)
        val other = AudioManager.OnAudioFocusChangeListener {}
        assertEquals(AudioManager.AUDIOFOCUS_REQUEST_GRANTED,
            audio.requestAudioFocus(other, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN))
        try {
            music.awaitPlaying(false)
        } finally {
            audio.abandonAudioFocus(other)
        }
        music.assertStaysSilent()
        music.pause()
        music.play()
        music.awaitPlaying(true)
    }

    @Test fun releaseIsSafe() {
        val music = music()
        music.play()
        music.release()
        music.release()
        music.play()
        music.assertStaysSilent()
    }

    @Test fun releaseWhileDecodingStaysSilent() {
        val reading = CountDownLatch(1)
        val music = music {
            reading.countDown()
            Thread.sleep(1_000)
            it.readTune(R.raw.music_round)
        }
        music.play()
        assertTrue(reading.await(5, TimeUnit.SECONDS))
        music.release()
        music.assertStaysSilent()
        assertEquals(0, music.playedFrames())
    }

    @Test fun aSecondVisitPlaysFromTheStartAgain() {
        val first = music()
        first.play()
        first.awaitPlaying(true)
        first.release()
        val second = music()
        second.play()
        second.awaitPlaying(true)
        second.awaitFramesAbove(RATE / 2)
        assertFalse(first.playing)
    }

    @Test fun aFileThatCannotLoadStaysSilent() {
        val music = music { it.readTune(R.drawable.snake_path_parts_v1) }
        music.play()
        music.assertStaysSilent()
        music.pause()
        music.play()
        music.assertStaysSilent()
    }
}
