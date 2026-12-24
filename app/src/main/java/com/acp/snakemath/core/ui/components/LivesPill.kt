package com.acp.snakemath.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import com.acp.snakemath.R
import com.acp.snakemath.core.ui.theme.SnakeMathTheme

/** A filled heart for each life left and an outline for each one lost. [compact] drops the pill. */
@Composable
internal fun LivesPill(lives: Int, total: Int, compact: Boolean, modifier: Modifier = Modifier) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val heart = if (compact) dims.heartSizeCompact else dims.heartSize
    val spoken = stringResource(R.string.mdas_lives, lives, total)
    val frame = if (compact) Modifier.height(dims.livesRowHeight)
        else Modifier.height(dims.livesPillHeight).background(colors.questionCard, CircleShape)
            .border(dims.border, colors.border, CircleShape).padding(horizontal = dims.livesPillPadding)
    Box(modifier.then(frame).clearAndSetSemantics { contentDescription = spoken },
        contentAlignment = Alignment.Center) {
        Hearts(lives, total, heart, dims.heartGap)
    }
}

/** The row of hearts, each [side] high. It has no words of its own. */
@Composable
internal fun Hearts(lives: Int, total: Int, side: Dp, gap: Dp, modifier: Modifier = Modifier) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    Spacer(modifier.size(side * total + gap * (total - 1), side).drawWithCache {
        val path = heartPath(size.height)
        val outline = Stroke(dims.heartStroke.toPx())
        val step = size.height + gap.toPx()
        onDrawBehind {
            for (index in 0 until total) translate(left = index * step) {
                if (index < lives) drawPath(path, colors.heart)
                else drawPath(path, colors.heartLost, style = outline)
            }
        }
    })
}

/** A heart in a square of [side] pixels, inset far enough for its outline to stay inside. */
private fun heartPath(side: Float) = Path().apply {
    fun x(at: Float) = at * side
    moveTo(x(.5f), x(.92f))
    cubicTo(x(.14f), x(.66f), x(.05f), x(.5f), x(.05f), x(.34f))
    cubicTo(x(.05f), x(.18f), x(.16f), x(.09f), x(.28f), x(.09f))
    cubicTo(x(.38f), x(.09f), x(.46f), x(.15f), x(.5f), x(.25f))
    cubicTo(x(.54f), x(.15f), x(.62f), x(.09f), x(.72f), x(.09f))
    cubicTo(x(.84f), x(.09f), x(.95f), x(.18f), x(.95f), x(.34f))
    cubicTo(x(.95f), x(.5f), x(.86f), x(.66f), x(.5f), x(.92f))
    close()
}
