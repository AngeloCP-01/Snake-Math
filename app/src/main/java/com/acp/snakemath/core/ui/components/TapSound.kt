package com.acp.snakemath.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/** The tick for button taps. The app provides it; previews and tests are silent without it. */
val LocalTapSound = staticCompositionLocalOf<() -> Unit> { {} }

@Composable
internal fun withTapSound(onClick: () -> Unit): () -> Unit {
    val tick = LocalTapSound.current
    return {
        tick()
        onClick()
    }
}
