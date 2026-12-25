package com.acp.snakemath.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.acp.snakemath.R

private val display = FontFamily(Font(R.font.baloo2_extra_bold, FontWeight.ExtraBold))
private val bodyFamily = FontFamily(Font(R.font.nunito_bold, FontWeight.Bold))

private fun displayStyle(size: Int, height: Int) = TextStyle(
    fontFamily = display, fontWeight = FontWeight.ExtraBold, fontSize = size.sp, lineHeight = height.sp,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
)

@Immutable
data class SnakeMathTypography(
    val gameLogo: TextStyle = displayStyle(20, 18),
    val gameScore: TextStyle = displayStyle(26, 28),
    val gameLabel: TextStyle = displayStyle(13, 16),
    val gameHelp: TextStyle = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Bold,
        fontSize = 14.sp, lineHeight = 18.sp),
    val entryAction: TextStyle = displayStyle(20, 24),
    val modeName: TextStyle = displayStyle(22, 28),
    val modeNameWide: TextStyle = displayStyle(28, 34),
    val modeAbout: TextStyle = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Bold,
        fontSize = 16.sp, lineHeight = 20.sp),
    val modeAboutWide: TextStyle = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Bold,
        fontSize = 18.sp, lineHeight = 24.sp),
    val modeBest: TextStyle = displayStyle(14, 16),
    val modeScore: TextStyle = displayStyle(26, 28),
    val modeAction: TextStyle = displayStyle(24, 28),
    // The question inside the MDAS picture.
    val modeAsk: TextStyle = displayStyle(26, 30),
    val modeAskSmall: TextStyle = displayStyle(22, 24),
    val modeAskWide: TextStyle = displayStyle(36, 44),
    val modeChoice: TextStyle = displayStyle(16, 22),
    val modeChoiceWide: TextStyle = displayStyle(22, 32),
    // The level cards. Their question keeps its size, like the one in the MDAS picture.
    val levelName: TextStyle = displayStyle(24, 30),
    val levelNameTight: TextStyle = displayStyle(20, 26),
    val levelNameWide: TextStyle = displayStyle(30, 36),
    val levelAges: TextStyle = displayStyle(14, 16),
    val levelSummary: TextStyle = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Bold,
        fontSize = 16.sp, lineHeight = 20.sp),
    val levelSummaryWide: TextStyle = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Bold,
        fontSize = 18.sp, lineHeight = 24.sp),
    val levelAsk: TextStyle = displayStyle(28, 34),
    val levelAskTight: TextStyle = displayStyle(24, 28),
    val levelAskWide: TextStyle = displayStyle(38, 44),
    val levelSign: TextStyle = displayStyle(20, 24),
    val levelSignTight: TextStyle = displayStyle(17, 20),
    val levelSignWide: TextStyle = displayStyle(28, 34),
    val levelPlay: TextStyle = displayStyle(28, 32),
    // The cards over a stopped round.
    val cardTitle: TextStyle = displayStyle(32, 36),
    val cardTitleTight: TextStyle = displayStyle(26, 28),
    val cardChip: TextStyle = displayStyle(16, 20),
    val cardLabel: TextStyle = displayStyle(15, 18),
    val cardScore: TextStyle = displayStyle(48, 50),
    val cardScoreTight: TextStyle = displayStyle(38, 40),
    val cardBest: TextStyle = displayStyle(32, 50),
    val cardBestTight: TextStyle = displayStyle(28, 40),
    val cardNote: TextStyle = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Bold,
        fontSize = 16.sp, lineHeight = 20.sp),
    val cardAsk: TextStyle = displayStyle(30, 34),
    val cardAskTight: TextStyle = displayStyle(24, 26),
    val cardFruitLabel: TextStyle = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Bold,
        fontSize = 14.sp, lineHeight = 18.sp),
    val cardFruit: TextStyle = displayStyle(22, 30),
    val cardAction: TextStyle = displayStyle(26, 28),
    val cardSecondary: TextStyle = displayStyle(18, 22),
    val coinCount: TextStyle = displayStyle(20, 24),
    // The results card's coin line.
    val cardCoins: TextStyle = displayStyle(26, 28),
    val cardCoinsTight: TextStyle = displayStyle(22, 24),
    val cardCoinsTotal: TextStyle = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Bold,
        fontSize = 15.sp, lineHeight = 19.sp),
    // The cards of Settings.
    val settingName: TextStyle = displayStyle(22, 26),
    val settingNameTight: TextStyle = displayStyle(20, 24),
    val settingNameWide: TextStyle = displayStyle(26, 32),
    val settingState: TextStyle = displayStyle(14, 18),
    val settingHelp: TextStyle = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Bold,
        fontSize = 16.sp, lineHeight = 20.sp),
    val settingHelpTight: TextStyle = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Bold,
        fontSize = 15.sp, lineHeight = 18.sp),
    val settingHelpWide: TextStyle = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Bold,
        fontSize = 18.sp, lineHeight = 24.sp),
    // The sound and music switches of the pause card.
    val cardSwitch: TextStyle = displayStyle(16, 20),
    val cardSwitchState: TextStyle = displayStyle(15, 18),
    val cardSwitchTight: TextStyle = displayStyle(14, 18),
    val logo: TextStyle = displayStyle(64, 60),
    val button: TextStyle = displayStyle(38, 40),
    val number: TextStyle = displayStyle(34, 36),
    val label: TextStyle = displayStyle(17, 20),
    val title: TextStyle = displayStyle(20, 24),
    // Line heights in em follow the text size, so autosizing can shrink these two.
    val mathExpression: TextStyle = displayStyle(50, 54).copy(lineHeight = 1.1.em),
    val mathChoice: TextStyle = displayStyle(24, 28).copy(lineHeight = 1.1.em),
    val body: TextStyle = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 22.sp),
)
