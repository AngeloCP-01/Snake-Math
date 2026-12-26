package com.acp.snakemath.core.ui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal object HomeDimens {
    val wideBreakpoint = 600.dp
    val maxPortraitWidth = 440.dp
    val columnGap = 24.dp
    val compactCardWidth = 320.dp
    val tabletCardWidth = 430.dp
    val phoneArtworkRoom = 235.dp
    val minMascot = 40.dp
    val logoGap = 6.dp
    val phoneLogo = 62.dp
    val smallLogo = 42.dp
    val tabletLogo = 84.dp
    val logoVerticalPadding = 8.dp
    val buttonsGap = 10.dp
    val buttonsTop = 16.dp
    val tileFrame = 3.dp
    val playIcon = 28.dp
    val shopIcon = 22.dp
    val settingsIcon = 26.dp
    val trophyGap = 7.dp

    val phone = HomeCardDimens(
        height = 116.dp, tile = 88.dp, play = 68.dp, radius = 24.dp, tileRadius = 16.dp,
        sides = 12.dp, innerGap = 10.dp, cardsGap = 12.dp, buttonHeight = 50.dp,
        nameLine = 24.dp, scoreLine = 30.dp, scoreTop = 8.dp, trophy = 26.dp,
        apple = 60.dp, fruit = 38.dp, guava = 36.dp, mascot = 215.dp,
    )
    val small = HomeCardDimens(
        height = 88.dp, tile = 68.dp, play = 56.dp, radius = 20.dp, tileRadius = 14.dp,
        sides = 10.dp, innerGap = 8.dp, cardsGap = 8.dp, buttonHeight = 48.dp,
        nameLine = 19.dp, scoreLine = 24.dp, scoreTop = 4.dp, trophy = 24.dp,
        apple = 44.dp, fruit = 28.dp, guava = 27.dp, mascot = 96.dp,
    )
    val tablet = HomeCardDimens(
        height = 148.dp, tile = 116.dp, play = 80.dp, radius = 24.dp, tileRadius = 16.dp,
        sides = 16.dp, innerGap = 14.dp, cardsGap = 16.dp, buttonHeight = 50.dp,
        nameLine = 32.dp, scoreLine = 30.dp, scoreTop = 8.dp, trophy = 26.dp,
        apple = 78.dp, fruit = 50.dp, guava = 47.dp, mascot = 290.dp,
    )
}

internal class HomeCardDimens(
    val height: Dp, val tile: Dp, val play: Dp, val radius: Dp, val tileRadius: Dp,
    val sides: Dp, val innerGap: Dp, val cardsGap: Dp, val buttonHeight: Dp,
    val nameLine: Dp, val scoreLine: Dp, val scoreTop: Dp, val trophy: Dp,
    val apple: Dp, val fruit: Dp, val guava: Dp, val mascot: Dp,
) {
    val actionsHeight: Dp get() = height * 2 + cardsGap + HomeDimens.buttonsTop + buttonHeight
}
