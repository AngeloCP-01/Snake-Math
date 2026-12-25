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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.acp.snakemath.R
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

/** All the player's coins: blank while they load, a dash if their file cannot be read. */
@Composable
internal fun WalletPill(coins: Int?, loading: Boolean, modifier: Modifier = Modifier, shrink: Boolean = false) {
    val dims = SnakeMathTheme.dimens
    val spoken = when {
        coins != null -> pluralStringResource(R.plurals.coins_total_spoken, coins, coins)
        loading -> stringResource(R.string.coins_loading)
        else -> stringResource(R.string.coins_unavailable)
    }
    val shown = coins?.toString() ?: if (loading) "" else stringResource(R.string.unavailable_value)
    CoinPill(shown, spoken, dims.coinIconHome, dims.coinPillHeight, modifier, shrink)
}

/** A coin beside [count] in a dark pill. TalkBack says [spoken] in its place. */
@Composable
internal fun CoinPill(count: String, spoken: String, iconSize: Dp, minHeight: Dp, modifier: Modifier = Modifier,
    /** Shrinks the number where the pill is narrower than it needs. */
    shrink: Boolean = false) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    Row(modifier.heightIn(min = minHeight).semantics(mergeDescendants = true) { contentDescription = spoken }
        .background(colors.questionCard, CircleShape).border(dims.border, colors.border, CircleShape)
        .padding(start = dims.coinPillStart, end = dims.coinPillEnd),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dims.coinPillGap)) {
        CoinIcon(iconSize)
        val style = SnakeMathTheme.typography.coinCount.copy(color = colors.gold)
        if (shrink) FittedLine(count, style, smallest = 6.sp)
        else BasicText(count, style = style, maxLines = 1, softWrap = false)
    }
}
