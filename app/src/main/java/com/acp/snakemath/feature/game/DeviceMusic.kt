package com.acp.snakemath.feature.game

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import com.acp.snakemath.R
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

private const val VOLUME = 0.5f

/** About how much of the tune the track holds. */
private const val BUFFER_MILLIS = 1_000

/** How often the track is topped up: often enough that one late turn of the music thread is not heard. */
private const val FEED_MILLIS = 250L

/** Reads one of the app's IMA ADPCM tunes into memory. */
internal fun Context.readTune(resource: Int): DecodedTune =
    decodeImaAdpcm(resources.openRawResource(resource).use { it.readBytes() })

/**
 * The looping tune of one visit to a game. It is decoded once, as soon as this is made, and then played from
 * memory, which costs far less than decoding it all the time. Decoding, track and focus calls all run on the
 * music thread, so the public methods return at once. After [release] they do nothing.
 */
class DeviceMusic internal constructor(context: Context, read: (Context) -> DecodedTune) : MusicPlayer {
    constructor(context: Context) : this(context, { it.readTune(R.raw.music_round) })

    private val context = context.applicationContext
    private val audio = this.context.getSystemService(AudioManager::class.java)
    private val musicThread = HandlerThread("music").apply { start() }
    private val handler = Handler(musicThread.looper)

    /** Whether the track is sounding, as last seen on the music thread. */
    @Volatile
    internal var playing = false
        private set

    /** Set by [release] at once: a play still waiting behind the decoding must not sound. */
    @Volatile
    private var releaseAsked = false

    // Everything below belongs to the music thread.
    private var tune: DecodedTune? = null
    private var loop: LoopingTune? = null
    private var track: AudioTrack? = null
    private var startWanted = false
    private var failed = false
    private var released = false

    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        handler.post { focusChanged(change) }
    }

    /** Null below Android 8, which has no request object. One object asks for focus and gives it back. */
    private val focusRequest by lazy {
        if (Build.VERSION.SDK_INT < 26) null else AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener(focusListener, handler)
            .build()
    }

    private val control = MusicControl(object : MusicOutput {
        @Suppress("DEPRECATION") // The older call is the only one below Android 8.
        override fun requestFocus(): Boolean = AudioManager.AUDIOFOCUS_REQUEST_GRANTED ==
            if (Build.VERSION.SDK_INT >= 26) audio.requestAudioFocus(focusRequest!!)
            else audio.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)

        @Suppress("DEPRECATION")
        override fun abandonFocus() {
            if (Build.VERSION.SDK_INT >= 26) audio.abandonAudioFocusRequest(focusRequest!!)
            else audio.abandonAudioFocus(focusListener)
        }

        override fun start() {
            startWanted = true
            startTrack()
        }

        override fun stop() {
            startWanted = false
            handler.removeCallbacks(feeding)
            // A paused track keeps what it holds, and the loop its place.
            track?.pause()
            playing = false
        }
    })

    private val feeding = object : Runnable {
        override fun run() {
            val current = track ?: return
            try {
                if (fill(current)) handler.postDelayed(this, FEED_MILLIS)
            } catch (failure: Exception) {
                fail(failure)
            }
        }
    }

    // Last, as it uses what is above. It is first in the music thread's queue, so every call waits for it.
    init {
        handler.post { load(read) }
    }

    override fun play() {
        handler.post { if (!releaseAsked && !failed) control.play() }
    }

    override fun pause() {
        handler.post { control.pause() }
    }

    override fun release() {
        releaseAsked = true
        handler.post {
            if (released) return@post
            control.pause()
            released = true
            closeTrack()
            forgetTune()
            musicThread.quitSafely()
        }
    }

    /** Frames the current track has played. For tests; call it off the music thread. */
    internal fun playedFrames(): Int {
        val done = CountDownLatch(1)
        var frames = 0
        val asked = handler.post {
            frames = track?.playbackHeadPosition ?: 0
            done.countDown()
        }
        if (asked) done.await(2, TimeUnit.SECONDS)
        return frames
    }

    private fun load(read: (Context) -> DecodedTune) {
        if (releaseAsked) return
        val started = SystemClock.elapsedRealtime()
        try {
            val decoded = read(context)
            loop = LoopingTune(decoded.samples)
            tune = decoded
            Log.d("Music", "Decoded ${decoded.samples.size / decoded.channels} frames of ${decoded.channels} " +
                "channels at ${decoded.sampleRate} Hz in ${SystemClock.elapsedRealtime() - started} ms")
        } catch (failure: Exception) {
            fail(failure)
        }
    }

    private fun focusChanged(change: Int) {
        val focus = when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> FocusChange.GAINED
            AudioManager.AUDIOFOCUS_LOSS -> FocusChange.LOST
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> FocusChange.PAUSED
            else -> return
        }
        if (!released) control.focusChanged(focus)
    }

    private fun startTrack() {
        val decoded = tune ?: return
        try {
            val current = track ?: openTrack(decoded).also { track = it }
            handler.removeCallbacks(feeding)
            // Filled before it is started, so that it sounds at once.
            if (!fill(current)) return
            current.play()
            playing = current.playState == AudioTrack.PLAYSTATE_PLAYING
            handler.postDelayed(feeding, FEED_MILLIS)
        } catch (failure: Exception) {
            fail(failure)
        }
    }

    private fun openTrack(decoded: DecodedTune): AudioTrack {
        val channelMask = if (decoded.channels == 1) AudioFormat.CHANNEL_OUT_MONO else AudioFormat.CHANNEL_OUT_STEREO
        val format = AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(decoded.sampleRate).setChannelMask(channelMask).build()
        val smallest = AudioTrack.getMinBufferSize(decoded.sampleRate, channelMask, AudioFormat.ENCODING_PCM_16BIT)
        val wanted = decoded.sampleRate * decoded.channels * Short.SIZE_BYTES * BUFFER_MILLIS / 1_000
        val opened = AudioTrack.Builder().setAudioAttributes(attributes).setAudioFormat(format)
            .setTransferMode(AudioTrack.MODE_STREAM).setBufferSizeInBytes(maxOf(wanted, smallest)).build()
        opened.setVolume(VOLUME)
        return opened
    }

    /** Tops the track up with as much as it has room for. False when it takes no more at all. */
    private fun fill(current: AudioTrack): Boolean {
        val source = loop ?: return false
        val result = source.write(current.bufferSizeInFrames * checkNotNull(tune).channels) { samples, offset, count ->
            current.write(samples, offset, count, AudioTrack.WRITE_NON_BLOCKING)
        }
        if (result >= 0) return true
        if (result == AudioTrack.ERROR_DEAD_OBJECT) {
            // The audio system dropped the track, as it may when the output changes. A new one carries on.
            closeTrack()
            handler.postDelayed({ if (startWanted && !released) startTrack() }, FEED_MILLIS)
        } else {
            fail(IllegalStateException("AudioTrack write error $result"))
        }
        return false
    }

    /** The visit stays silent from here, and the sound goes back to whoever had it. */
    private fun fail(cause: Exception) {
        if (failed || released) return
        failed = true
        Log.w("Music", "The music cannot play", cause)
        closeTrack()
        forgetTune()
        control.pause()
    }

    private fun closeTrack() {
        handler.removeCallbacks(feeding)
        track?.let {
            if (Build.VERSION.SDK_INT >= 24) {
                Log.d("Music", "Track closed after ${it.playbackHeadPosition} frames, ${it.underrunCount} underruns")
            }
            it.release()
        }
        track = null
        playing = false
    }

    private fun forgetTune() {
        tune = null
        loop = null
    }
}
