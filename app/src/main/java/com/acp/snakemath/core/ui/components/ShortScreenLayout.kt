package com.acp.snakemath.core.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The safe part of the screen, less [gutter]. When it is short, very large system text is held back so that
 * every button and the board keep their room. [content] gets the size the player asked for.
 */
@Composable
internal fun ShortScreenLayout(modifier: Modifier, gutter: Dp,
    content: @Composable BoxWithConstraintsScope.(systemFontScale: Float) -> Unit) {
    BoxWithConstraints(modifier.safeDrawingPadding().padding(gutter)) {
        val safeHeight = maxHeight + gutter * 2
        val density = LocalDensity.current
        val scale = when {
            safeHeight <= 420.dp -> density.fontScale.coerceAtMost(1.1f)
            safeHeight < 520.dp -> density.fontScale.coerceAtMost(1.25f)
            else -> density.fontScale
        }
        if (scale < density.fontScale) {
            CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
                content(density.fontScale)
            }
        } else content(density.fontScale)
    }
}
