package com.acp.snakemath.core.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Gives a line of text the full width and exactly [height], centered in it. Compose keeps a single line at
 * the font's own height, 1.6 em for Baloo 2, whatever line height the style asks for. What reaches past
 * [height] is the font's empty space above and below the letters, so size the text to suit [height].
 */
internal fun Modifier.lineBox(height: Dp): Modifier =
    fillMaxWidth().height(height).wrapContentHeight(unbounded = true)

/** The same size at every system text size, for text that is part of a picture. */
@Composable
internal fun TextStyle.fixedSize(): TextStyle = with(LocalDensity.current) {
    copy(fontSize = fontSize.value.dp.toSp(), lineHeight = lineHeight.value.dp.toSp())
}
