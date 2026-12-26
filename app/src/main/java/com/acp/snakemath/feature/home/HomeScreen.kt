package com.acp.snakemath.feature.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.acp.snakemath.R
import com.acp.snakemath.core.ui.components.*
import com.acp.snakemath.core.ui.theme.HomeCardDimens
import com.acp.snakemath.core.ui.theme.HomeDimens
import com.acp.snakemath.core.ui.theme.SnakeMathTheme

@Composable
fun HomeScreen(state: HomeUiState, onClassic: () -> Unit, onMdas: () -> Unit, onShop: () -> Unit,
    onSettings: () -> Unit, modifier: Modifier = Modifier) {
    val dims = SnakeMathTheme.dimens
    var information by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val classicInfo = remember { FocusRequester() }
    val mdasInfo = remember { FocusRequester() }
    var restoreFocus by remember { mutableStateOf<FocusRequester?>(null) }
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(information, restoreFocus, windowFocused) {
        if (information == null && windowFocused) {
            restoreFocus?.requestFocus()
            restoreFocus = null
        }
    }

    ForestBackground {
        ShortScreenLayout(modifier.fillMaxSize(), dims.gutter) {
            val wide = maxWidth >= HomeDimens.wideBreakpoint && maxWidth > maxHeight
            val width = if (wide) maxWidth else minOf(maxWidth, HomeDimens.maxPortraitWidth)
            val cardWidth = if (wide) (width - HomeDimens.columnGap) / 2 else width
            val bodyHeight = maxHeight - dims.coinPillHeight - HomeDimens.logoGap
            // The large cards are for phones that also have room for the whole logo and the snake.
            val artworkHeight = if (wide) 0.dp else HomeDimens.phoneArtworkRoom + HomeDimens.phone.cardsGap
            val card = when {
                wide && cardWidth >= HomeDimens.tabletCardWidth &&
                    bodyHeight >= HomeDimens.tablet.actionsHeight -> HomeDimens.tablet
                cardWidth < HomeDimens.compactCardWidth ||
                    bodyHeight < HomeDimens.phone.actionsHeight + artworkHeight -> HomeDimens.small
                else -> HomeDimens.phone
            }
            val actions: @Composable () -> Unit = {
                Column(Modifier.fillMaxWidth()) {
                    HomeModeCard(false, state.classicBest, state.loading, card, classicInfo, onClassic) {
                        information = false
                    }
                    Spacer(Modifier.height(card.cardsGap))
                    HomeModeCard(true, state.mdasBest, state.loading, card, mdasInfo, onMdas) {
                        information = true
                    }
                    Spacer(Modifier.height(HomeDimens.buttonsTop))
                    HomeButtons(card, onShop, onSettings)
                }
            }
            Column(Modifier.width(width).fillMaxHeight().align(Alignment.TopCenter),
                horizontalAlignment = Alignment.CenterHorizontally) {
                WalletPill(state.coins, state.coinsLoading,
                    Modifier.align(Alignment.End).height(dims.coinPillHeight).testTag("home_coins"), shrink = true)
                Spacer(Modifier.height(HomeDimens.logoGap))
                if (wide) {
                    Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(HomeDimens.columnGap)) {
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            HomeTitle(HomeDimens.tabletLogo, cardWidth, bodyHeight)
                            Spacer(Modifier.height(HomeDimens.columnGap))
                            HomeMascot(card.mascot, Modifier.weight(1f, fill = false))
                        }
                        Box(Modifier.weight(1f)) { actions() }
                    }
                } else {
                    val logoRoom = bodyHeight - card.actionsHeight - card.cardsGap
                    val logoSize = if (card == HomeDimens.small) HomeDimens.smallLogo else HomeDimens.phoneLogo
                    HomeTitle(logoSize, width, logoRoom)
                    // The artwork uses the height left by the controls and title, and goes before it is a speck.
                    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        if (maxHeight >= HomeDimens.minMascot) HomeMascot(card.mascot)
                    }
                    Spacer(Modifier.height(card.cardsGap))
                    actions()
                }
            }
        }
    }
    information?.let { mdas ->
        ModeInformationDialog(mdas) {
            restoreFocus = if (mdas) mdasInfo else classicInfo
            information = null
        }
    }
}

@Composable
private fun HomeTitle(preferredSize: Dp, width: Dp, room: Dp) {
    val type = SnakeMathTheme.typography
    // Fit the decorative two-line logo before taking height away from the controls.
    val size = minOf(preferredSize, width / 4.6f, (room - HomeDimens.logoVerticalPadding) / 2.5f).coerceAtLeast(1.dp)
    val fontSize = with(LocalDensity.current) { size.toSp() }
    SnakeMathTheme(typography = type.copy(logo = type.logo.copy(fontSize = fontSize))) { HomeLogo() }
}

@Composable
private fun HomeMascot(limit: Dp, modifier: Modifier = Modifier) {
    Image(painterResource(R.drawable.snake_mascot_v1), null,
        modifier.size(limit).testTag("home_mascot"), contentScale = ContentScale.Fit)
}

@Composable
private fun HomeButtons(card: HomeCardDimens, onShop: () -> Unit, onSettings: () -> Unit) {
    val dims = SnakeMathTheme.dimens
    val type = SnakeMathTheme.typography
    val style = if (card == HomeDimens.small) type.homeActionSmall else type.homeAction
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(HomeDimens.buttonsGap)) {
        PillButton(stringResource(R.string.shop), onShop, Modifier.weight(1f).height(card.buttonHeight),
            icon = { CoinIcon(HomeDimens.shopIcon) }, labelStyle = style, sides = dims.smallGap, shrink = true)
        PillButton(stringResource(R.string.settings), onSettings, Modifier.weight(1f).height(card.buttonHeight),
            icon = { SettingsGear(Modifier.size(HomeDimens.settingsIcon)) },
            labelStyle = style, sides = dims.smallGap, shrink = true)
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Preview(widthDp = 320, heightDp = 568)
@Preview(widthDp = 320, heightDp = 480, fontScale = 2f)
@Preview(widthDp = 1024, heightDp = 768)
@Composable
private fun HomePreview() {
    SnakeMathTheme { HomeScreen(HomeUiState(890, 750, coins = 240), {}, {}, {}, {}) }
}
