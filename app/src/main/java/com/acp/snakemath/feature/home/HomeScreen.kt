package com.acp.snakemath.feature.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acp.snakemath.R
import com.acp.snakemath.core.ui.components.*
import com.acp.snakemath.core.ui.theme.SnakeMathTheme

@Composable
fun HomeScreen(state: HomeUiState, onPlay: () -> Unit, onShop: () -> Unit, onSettings: () -> Unit,
    modifier: Modifier = Modifier) {
    val baseDimens = SnakeMathTheme.dimens
    val baseType = SnakeMathTheme.typography
    ForestBackground {
        ShortScreenLayout(modifier.fillMaxSize(), baseDimens.gutter) { systemFontScale ->
            val wide = maxWidth >= 600.dp && maxWidth > maxHeight
            val fontScale = LocalDensity.current.fontScale
            val compact = maxHeight < 640.dp || systemFontScale > 1.2f
            val tight = maxHeight < 560.dp && systemFontScale > 1.2f
            val showSubtitle = maxHeight + baseDimens.gutter * 2 > 420.dp || systemFontScale <= 1.2f
            // Counter-scale the decorative title to leave room for the actions.
            val logoSize = minOf(64f, maxHeight.value * (if (compact) .14f else .18f) / 2 / fontScale,
                maxWidth.value / (4.6f * fontScale))
            val type = baseType.copy(
                logo = baseType.logo.copy(fontSize = logoSize.sp, lineHeight = (logoSize * .94f).sp),
                button = if (compact) baseType.button.copy(fontSize = 30.sp, lineHeight = 32.sp) else baseType.button,
                label = if (compact) baseType.label.copy(fontSize = (if (tight) 12 else 14).sp,
                    lineHeight = (if (tight) 16 else 18).sp) else baseType.label,
                title = if (compact) baseType.title.copy(fontSize = (if (tight) 12 else 14).sp,
                    lineHeight = (if (tight) 16 else 18).sp) else baseType.title,
                number = if (compact) baseType.number.copy(fontSize = (if (tight) 22 else 26).sp,
                    lineHeight = (if (tight) 24 else 28).sp) else baseType.number,
                body = if (compact) baseType.body.copy(fontSize = 15.sp, lineHeight = 18.sp) else baseType.body,
            )
            val dims = if (compact) baseDimens.copy(gutter = 8.dp, gap = 4.dp, smallGap = 4.dp,
                buttonHeight = 48.dp) else baseDimens.copy(gap = 12.dp)
            SnakeMathTheme(typography = type, dimens = dims) {
                Column(Modifier.fillMaxSize()) {
                    WalletPill(state.coins, state.coinsLoading, Modifier.align(Alignment.End).testTag("home_coins"))
                    if (wide) {
                        Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(baseDimens.gap)) {
                            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(dims.gap, Alignment.CenterVertically)) {
                                HomeHeading(showSubtitle)
                                HomeMascot(Modifier.weight(1f, fill = false))
                            }
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(dims.gap)) {
                                HomeActions(state, onPlay, onShop, onSettings)
                            }
                        }
                    } else {
                        Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(dims.gap, Alignment.CenterVertically)) {
                            HomeHeading(showSubtitle)
                            // Controls measure first. Artwork uses only the remaining height.
                            HomeMascot(Modifier.weight(1f, fill = false))
                            HomeActions(state, onPlay, onShop, onSettings)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeHeading(showSubtitle: Boolean) {
    HomeLogo()
    if (showSubtitle) BasicText(stringResource(R.string.home_subtitle), style = SnakeMathTheme.typography.body.copy(
        color = SnakeMathTheme.colors.cream, textAlign = TextAlign.Center))
}

@Composable
private fun HomeMascot(modifier: Modifier) {
    Image(painterResource(R.drawable.snake_mascot_v1), null,
        modifier.widthIn(max = 300.dp).fillMaxWidth().heightIn(max = 240.dp).testTag("home_mascot"),
        contentScale = ContentScale.Fit)
}

@Composable
private fun HomeActions(state: HomeUiState, onPlay: () -> Unit, onShop: () -> Unit, onSettings: () -> Unit) {
    PrimaryButton(stringResource(R.string.play), onPlay)
    BestScoresPanel(state.classicBest, state.mdasBest, state.loading)
    // Side by side, sharing the width, at every text size.
    Row(Modifier.widthIn(max = 320.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PillButton(stringResource(R.string.shop), onShop, Modifier.weight(1f), icon = { CoinIcon(22.dp) },
            sides = SnakeMathTheme.dimens.smallGap, shrink = true)
        PillButton(stringResource(R.string.settings), onSettings, Modifier.weight(1f),
            icon = { SettingsGear(Modifier.size(26.dp)) }, sides = SnakeMathTheme.dimens.smallGap, shrink = true)
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Preview(widthDp = 320, heightDp = 568)
@Preview(widthDp = 390, heightDp = 844, fontScale = 1.5f)
@Preview(widthDp = 1024, heightDp = 768)
@Composable
private fun HomePreview() {
    SnakeMathTheme { HomeScreen(HomeUiState(120, 340, coins = 240), {}, {}, {}) }
}
