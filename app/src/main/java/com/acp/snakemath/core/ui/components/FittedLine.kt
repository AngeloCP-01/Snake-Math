package com.acp.snakemath.core.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * One line of [text] at the size of [style], made smaller, down to [smallest], only where that does not fit.
 * Automatic sizing alone can stop a step short of the full size at large system text.
 */
@Composable
internal fun FittedLine(text: String, style: TextStyle, smallest: TextUnit) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints {
        val size = measurer.measure(text, style, softWrap = false, maxLines = 1).size
        val fits = size.width <= constraints.maxWidth && size.height <= constraints.maxHeight
        BasicText(text, style = style, maxLines = 1, softWrap = false,
            autoSize = if (fits) null else TextAutoSize.StepBased(smallest, style.fontSize, .5.sp))
    }
}
