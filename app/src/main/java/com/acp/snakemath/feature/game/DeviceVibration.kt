package com.acp.snakemath.feature.game

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator

/** Android's vibrator, used directly so that it still works when touch feedback is off. */
class DeviceVibration(context: Context) : GameVibration {
    private val vibrator: Vibrator? = context.getSystemService(Vibrator::class.java)
    private val gameAudio by lazy {
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build()
    }

    override val available: Boolean get() = vibrator?.hasVibrator() == true

    @Suppress("DEPRECATION") // The older calls are the only ones below Android 13.
    override fun play(feedback: GameFeedback) {
        if (!available || feedback == GameFeedback.TAP) return
        val twice = feedback == GameFeedback.MISTAKE || feedback == GameFeedback.GAME_OVER
        if (Build.VERSION.SDK_INT >= 29) {
            val effect = VibrationEffect.createPredefined(
                if (twice) VibrationEffect.EFFECT_DOUBLE_CLICK else VibrationEffect.EFFECT_CLICK)
            if (Build.VERSION.SDK_INT >= 33) {
                vibrator?.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_MEDIA))
            } else vibrator?.vibrate(effect, gameAudio)
        } else vibrator?.vibrate(if (twice) longArrayOf(0, 40, 80, 40) else longArrayOf(0, 20), -1, gameAudio)
    }
}
