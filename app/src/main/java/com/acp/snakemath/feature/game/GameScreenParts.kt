package com.acp.snakemath.feature.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.acp.snakemath.R
import com.acp.snakemath.core.ui.theme.SnakeMathTheme

/** Logo, score, best and Pause, as both game screens show them. */
@Composable
internal fun GameHeader(score: Int, best: Int?, logo: Boolean, onPause: () -> Unit) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val type = SnakeMathTheme.typography
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dims.smallGap)) {
        if (logo) BasicText(stringResource(R.string.logo_snake) + "\n" + stringResource(R.string.logo_math),
            style = type.gameLogo.copy(color = colors.lime))
        Row(Modifier.weight(1f).heightIn(min = dims.gameHudHeight)
            .background(colors.panel,RoundedCornerShape(dims.panelRadius))
            .border(dims.border,colors.border,RoundedCornerShape(dims.panelRadius)).padding(dims.smallGap),
            horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                BasicText(stringResource(R.string.current_score),style = type.gameLabel.copy(color = colors.cream))
                BasicText(score.toString(),style = type.gameScore.copy(color = colors.gold))
            }
            val label = stringResource(R.string.game_best_label)
            val bestDescription = if (best == null) stringResource(R.string.score_unavailable, label)
                else stringResource(R.string.score_description, label, best)
            Column(Modifier.clearAndSetSemantics { contentDescription = bestDescription },horizontalAlignment = Alignment.CenterHorizontally) {
                BasicText(stringResource(R.string.game_best),style = type.gameLabel.copy(color = colors.cream))
                BasicText(best?.toString() ?: stringResource(R.string.unavailable_value),
                    style = type.gameScore.copy(color = colors.gold))
            }
        }
        val description = stringResource(R.string.game_pause)
        Box(Modifier.size(dims.touchMin).background(colors.panel,CircleShape)
            .border(dims.border,colors.leaf,CircleShape).semantics { contentDescription = description }
            .clickable(role = Role.Button,onClick = onPause),contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(dims.gamePauseGlyph)) {
                drawRect(colors.cream,Offset(size.width * .22f,size.height * .2f),Size(size.width * .18f,size.height * .6f))
                drawRect(colors.cream,Offset(size.width * .6f,size.height * .2f),Size(size.width * .18f,size.height * .6f))
            }
        }
    }
}

/** The scrim over a stopped round. It swallows outside touches and centers its card. */
@Composable
internal fun GameOverlayHost(sessionId: Long, content: @Composable () -> Unit) {
    val dims = SnakeMathTheme.dimens
    Box(Modifier.fillMaxSize(),contentAlignment = Alignment.Center) {
        // A sibling catches outside touches without competing with the card's scroll detector.
        Box(Modifier.matchParentSize().background(SnakeMathTheme.colors.gameScrim)
            .pointerInput(sessionId) {
                awaitEachGesture {
                    awaitFirstDown().consume()
                    do { val event = awaitPointerEvent(); event.changes.forEach { it.consume() } }
                    while (event.changes.any { it.pressed })
                }
            })
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(dims.gutter),contentAlignment = Alignment.Center) {
            content()
        }
    }
}
