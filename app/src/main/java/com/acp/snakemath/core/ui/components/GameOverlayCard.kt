package com.acp.snakemath.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.acp.snakemath.core.ui.theme.SnakeMathTheme

@Composable
internal fun GameOverlayCard(title: String, modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit) {
    val dims = SnakeMathTheme.dimens
    val colors = SnakeMathTheme.colors
    val shape = RoundedCornerShape(dims.panelRadius)
    Column(modifier.widthIn(max = dims.gameOverlayWidth).fillMaxWidth()
        .clip(shape).background(colors.panel).border(dims.border, colors.border, shape)
        .semantics { paneTitle = title }
        .verticalScroll(rememberScrollState()).padding(dims.gutter),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(dims.gap)) {
        BasicText(title, style = SnakeMathTheme.typography.gameScore.copy(color = colors.cream,
            textAlign = TextAlign.Center))
        content()
    }
}
