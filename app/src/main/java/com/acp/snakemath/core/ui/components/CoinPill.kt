package com.acp.snakemath.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.acp.snakemath.core.ui.drawing.CoinDrawing
import com.acp.snakemath.core.ui.theme.SnakeMathTheme

/** The same coin as on the board, in a square of [size]. It has no semantics: the text beside it speaks. */
@Composable
internal fun CoinIcon(size: Dp, modifier: Modifier = Modifier) {
    val drawing = remember { CoinDrawing() }
    Spacer(modifier.size(size).drawBehind {
        drawIntoCanvas { drawing.drawIcon(it.nativeCanvas, this.size.minDimension) }
    })
}

/** A coin beside [count] in a dark pill. TalkBack says [spoken] in its place. */
@Composable
internal fun CoinPill(count: String, spoken: String, iconSize: Dp, minHeight: Dp, modifier: Modifier = Modifier) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    Row(modifier.heightIn(min = minHeight).semantics(mergeDescendants = true) { contentDescription = spoken }
        .background(colors.questionCard, CircleShape).border(dims.border, colors.border, CircleShape)
        .padding(start = dims.coinPillStart, end = dims.coinPillEnd),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dims.coinPillGap)) {
        CoinIcon(iconSize)
        BasicText(count, style = SnakeMathTheme.typography.coinCount.copy(color = colors.gold), maxLines = 1,
            softWrap = false)
    }
}
