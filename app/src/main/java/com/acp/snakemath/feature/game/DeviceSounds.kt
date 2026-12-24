package com.acp.snakemath.feature.game

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log
import com.acp.snakemath.R
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

private class Effect(val resource: Int, val volume: Float)

/** Each sound's file and volume. They load in this order, so the tap is ready first. */
private val EFFECTS = mapOf(
    GameFeedback.TAP to Effect(R.raw.sfx_tap, 1f),
    GameFeedback.EAT to Effect(R.raw.sfx_apple, 1f),
    GameFeedback.CRICKET to Effect(R.raw.sfx_cricket, 1f),
    GameFeedback.MISTAKE to Effect(R.raw.sfx_wrong, 1f),
    GameFeedback.GAME_OVER to Effect(R.raw.sfx_game_over, 1f),
    GameFeedback.COMPLETED to Effect(R.raw.sfx_completed, 1f),
)

/** The short effects, decoded once into a [SoundPool]. */
class DeviceSounds(context: Context) : GameSounds {
    private val context = context.applicationContext
    private var pool: SoundPool? = null
    private var released = false
    private val samples = mutableMapOf<GameFeedback, Int>()

    // Filled by the load callback on the main thread, which must not wait for this object's lock.
    private val loaded: MutableSet<Int> = Collections.newSetFromMap(ConcurrentHashMap<Int, Boolean>())
    @Volatile private var failureLogged = false

    internal val ready: Set<GameFeedback>
        @Synchronized get() = samples.filterValues { it in loaded }.keys.toSet()

    @Synchronized
    override fun load() {
        if (released || pool != null) return
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val opened = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(attributes).build()
        opened.setOnLoadCompleteListener { _, sample, status ->
            if (status == 0) loaded.add(sample) else logFailure("Sound $sample failed to load: $status")
        }
        EFFECTS.forEach { (feedback, effect) -> samples[feedback] = opened.load(context, effect.resource, 1) }
        pool = opened
    }

    @Synchronized
    override fun play(feedback: GameFeedback) {
        val sample = samples[feedback]?.takeIf { it in loaded } ?: return
        val volume = EFFECTS.getValue(feedback).volume
        pool?.play(sample, volume, volume, 1, 0, 1f)
    }

    @Synchronized
    override fun release() {
        released = true
        pool?.release()
        pool = null
        samples.clear()
        loaded.clear()
    }

    private fun logFailure(message: String) {
        if (failureLogged) return
        failureLogged = true
        Log.w("Sounds", message)
    }
}
