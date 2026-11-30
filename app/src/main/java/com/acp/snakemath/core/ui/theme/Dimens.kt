package com.acp.snakemath.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class SnakeMathDimens(
    val gameSwipeThreshold: Dp = 16.dp,
    val gameRailWidth: Dp = 224.dp,
    val gameRailBreakpoint: Dp = 700.dp,
    val gameDetailsMinHeight: Dp = 620.dp,
    val gameLogoMinWidth: Dp = 360.dp,
    val gameOverlayWidth: Dp = 360.dp,
    val gameHudHeight: Dp = 60.dp,
    val gamePauseGlyph: Dp = 24.dp,
    val entryPrimaryWidth: Dp = 224.dp,
    val entryPrimaryHeight: Dp = 56.dp,
    val entryChoiceWidth: Dp = 224.dp,
    val entryChoiceHeight: Dp = 48.dp,
    val entryBackSize: Dp = 48.dp,
    val gutter: Dp = 16.dp,
    val gap: Dp = 16.dp,
    val smallGap: Dp = 8.dp,
    val touchMin: Dp = 48.dp,
    val buttonWidth: Dp = 296.dp,
    val buttonHeight: Dp = 64.dp,
    val panelWidth: Dp = 270.dp,
    val panelRadius: Dp = 16.dp,
    val border: Dp = 2.dp,
    val boardFrame: Dp = 6.dp,
    val boardFieldRadius: Dp = 18.dp,
    val boardFrameRadius: Dp = 24.dp,
    val boardClearance: Dp = 8.dp,
    val boardGridStroke: Dp = 1.dp,
)
