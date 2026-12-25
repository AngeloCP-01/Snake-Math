package com.acp.snakemath.core.ui.drawing

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

/**
 * What tests may set about the board's look. The app leaves it as it is.
 *
 * [animate]: null follows the system's animation setting. [fruitWeight]: off to measure a fruit's own
 * picture, without the ground giving way under it. [onBake]: told each time the still ground is drawn.
 * [layer]: off to draw the whole ground afresh each frame, as where it cannot be a layer. [onRecord]:
 * told each time the ground's layer is drawn again.
 */
internal data class BoardEffects(
    val animate: Boolean? = null,
    val fruitWeight: Boolean = true,
    val onBake: (() -> Unit)? = null,
    val layer: Boolean = true,
    val onRecord: (() -> Unit)? = null,
)

internal val LocalBoardEffects = staticCompositionLocalOf { BoardEffects() }

/** False when the system's "remove animations" is on, which sets the animator duration scale to zero. */
@Composable
internal fun rememberAnimationsOn(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
    }
}
