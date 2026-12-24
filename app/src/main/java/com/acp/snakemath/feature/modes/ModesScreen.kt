package com.acp.snakemath.feature.modes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acp.snakemath.R
import com.acp.snakemath.core.model.MdasDifficulty
import com.acp.snakemath.core.ui.components.*
import com.acp.snakemath.core.ui.drawing.rememberPreparedSnakeHead
import com.acp.snakemath.core.ui.theme.SnakeMathTheme

@Composable
fun ModesScreen(state: ModesUiState, onClassic: () -> Unit, onMdas: () -> Unit, onBackHome: () -> Unit,
    modifier: Modifier = Modifier) {
    val dims = SnakeMathTheme.dimens
    var information by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val classicFocus = remember { FocusRequester() }
    val mdasFocus = remember { FocusRequester() }
    var restoreFocus by remember { mutableStateOf<FocusRequester?>(null) }
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(information, restoreFocus, windowFocused) {
        if (information == null && windowFocused) {
            restoreFocus?.requestFocus()
            restoreFocus = null
        }
    }
    // Prepared once for both pictures.
    val head = rememberPreparedSnakeHead()
    ForestBackground {
        BoxWithConstraints(modifier.fillMaxSize().safeDrawingPadding()) {
            val wide = maxWidth >= dims.modeWideBreakpoint
            val tight = maxHeight < dims.modeTightHeight
            Column(Modifier.fillMaxSize().padding(horizontal = dims.gutter, vertical = if (tight) 12.dp else dims.gutter),
                verticalArrangement = Arrangement.spacedBy(if (tight) 8.dp else 12.dp)) {
                Header(onBackHome)
                val classic: @Composable (Modifier) -> Unit = {
                    ModeCard(false, state.classicBest, onClassic, { information = false }, classicFocus, head,
                        wide, tight, it)
                }
                val mdas: @Composable (Modifier) -> Unit = {
                    ModeCard(true, state.mdasBest, onMdas, { information = true }, mdasFocus, head, wide, tight, it)
                }
                if (wide) {
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(dims.gap)) {
                        classic(Modifier.weight(1f).fillMaxHeight())
                        mdas(Modifier.weight(1f).fillMaxHeight())
                    }
                } else {
                    Column(Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(if (tight) 10.dp else dims.gap)) {
                        classic(Modifier.weight(1f).fillMaxWidth())
                        mdas(Modifier.weight(1f).fillMaxWidth())
                    }
                }
            }
        }
    }
    information?.let { mdas ->
        ModeInformationDialog(mdas) {
            restoreFocus = if (mdas) mdasFocus else classicFocus
            information = null
        }
    }
}

@Composable
private fun Header(onBackHome: () -> Unit) {
    val dims = SnakeMathTheme.dimens
    val style = SnakeMathTheme.typography.modeName
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        EntryBackButton(stringResource(R.string.back_home), onBackHome)
        BasicText(stringResource(R.string.choose_mode), Modifier.weight(1f).lineBox(dims.touchMin),
            style = style.copy(color = SnakeMathTheme.colors.cream), maxLines = 1, softWrap = false,
            autoSize = TextAutoSize.StepBased(12.sp, style.fontSize, 1.sp))
    }
}

/**
 * One mode: its picture, its name, then the best score beside PLAY. The text and the button keep their
 * size. When space is short the description goes first, then the answers in the picture, then the
 * whole picture.
 */
@Composable
private fun ModeCard(mdas: Boolean, score: Int?, start: () -> Unit, information: () -> Unit,
    focus: FocusRequester, head: ImageBitmap, wide: Boolean, tight: Boolean, modifier: Modifier) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val type = SnakeMathTheme.typography
    val shape = RoundedCornerShape(dims.modeCardRadius)
    val shade = Color.Black.copy(alpha = .3f)
    val name = stringResource(if (mdas) R.string.mdas_mode else R.string.classic_mode)
    val about = stringResource(if (mdas) R.string.mdas_mode_about else R.string.classic_mode_about)
    val nameStyle = if (wide) type.modeNameWide else type.modeName
    val aboutStyle = if (wide) type.modeAboutWide else type.modeAbout
    BoxWithConstraints(modifier.testTag(if (mdas) "mode_card_mdas" else "mode_card_classic")
        .shadow(6.dp, shape, clip = false, ambientColor = shade, spotColor = shade)
        .background(colors.panel, shape).border(dims.border, colors.border, shape).padding(dims.modeCardPadding)) {
        val density = LocalDensity.current
        fun line(style: TextStyle) = with(density) { style.lineHeight.toDp() }
        val nameHeight = line(nameStyle)
        val textTop = if (tight) 2.dp else dims.smallGap
        val actionsTop = if (tight) 0.dp else dims.smallGap
        val actionsBottom = if (tight) 4.dp else 6.dp
        val bestHeight = line(type.modeBest) + line(type.modeScore)

        // What the picture would get, without and with the description.
        val measurer = rememberTextMeasurer()
        val aboutWidth = maxWidth - dims.smallGap - dims.touchMin
        val aboutHeight = with(density) {
            measurer.measure(about, aboutStyle,
                constraints = Constraints(maxWidth = aboutWidth.roundToPx().coerceAtLeast(0))).size.height.toDp()
        }
        val actions = actionsTop + actionsBottom + max(dims.entryPrimaryHeight, bestHeight)
        val room = maxHeight - actions - textTop - max(dims.touchMin, nameHeight)
        val roomWithAbout = maxHeight - actions - textTop - max(dims.touchMin, nameHeight + 2.dp + aboutHeight)
        val showAbout = roomWithAbout >= dims.modePictureAnswersMin
        val showAnswers = showAbout || room >= dims.modePictureAnswersMin
        val showPicture = room >= dims.modePictureMin
        val rowWidth = maxWidth - dims.gutter
        val playWidth = when {
            wide -> dims.entryPrimaryWidth
            rowWidth >= dims.modePlayWideRow -> dims.modePlayWidth
            // On a narrow card, large text takes some of the button's width for the score.
            density.fontScale > 1f -> dims.modePlayWidthLargeText
            else -> dims.modePlayWidthNarrow
        }

        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
            if (showPicture) ModePicture(mdas, showAnswers, wide, head, Modifier.weight(1f).fillMaxWidth())
            Row(Modifier.fillMaxWidth().padding(start = dims.smallGap, top = textTop),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    // One text, so that the name is read as one phrase.
                    BasicText(buildAnnotatedString {
                        append(name.substringBefore(' '))
                        append(' ')
                        withStyle(SpanStyle(color = colors.lime)) { append(name.substringAfter(' ')) }
                    }, Modifier.lineBox(nameHeight), style = nameStyle.copy(color = colors.cream), maxLines = 1,
                        softWrap = false, autoSize = TextAutoSize.StepBased(12.sp, nameStyle.fontSize, 1.sp))
                    if (showAbout) BasicText(about, Modifier.padding(top = 2.dp),
                        style = aboutStyle.copy(color = colors.cream))
                }
                EntryInfoButton(stringResource(if (mdas) R.string.about_mdas else R.string.about_classic),
                    information, Modifier.focusRequester(focus))
            }
            Row(Modifier.fillMaxWidth().padding(start = dims.smallGap, end = dims.smallGap, top = actionsTop,
                bottom = actionsBottom), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(dims.smallGap)) {
                BestScore(mdas, score, Modifier.weight(1f))
                val play = stringResource(if (mdas) R.string.play_mdas else R.string.play_classic)
                EntryPrimaryButton(stringResource(R.string.play), start,
                    Modifier.width(playWidth).semantics { contentDescription = play }, playIcon = true)
            }
        }
    }
}

private fun max(first: Dp, second: Dp) = if (first > second) first else second

/** The trophy, BEST and the score. TalkBack reads them as "Classic best, 120". */
@Composable
private fun BestScore(mdas: Boolean, score: Int?, modifier: Modifier) {
    val colors = SnakeMathTheme.colors
    val type = SnakeMathTheme.typography
    val density = LocalDensity.current
    val scoreLabel = stringResource(if (mdas) R.string.mdas_best else R.string.classic_best)
    val description = if (score == null) stringResource(R.string.score_unavailable, scoreLabel)
        else stringResource(R.string.score_description, scoreLabel, score)
    Row(modifier, verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Trophy(Modifier.size(SnakeMathTheme.dimens.modeTrophy))
        Column(Modifier.weight(1f)) {
            BasicText(stringResource(R.string.game_best), Modifier.semantics { hideFromAccessibility() }
                .lineBox(with(density) { type.modeBest.lineHeight.toDp() }),
                style = type.modeBest.copy(color = colors.cream, textAlign = TextAlign.Start), maxLines = 1,
                softWrap = false, autoSize = TextAutoSize.StepBased(8.sp, type.modeBest.fontSize, 1.sp))
            BasicText(score?.toString() ?: stringResource(R.string.unavailable_value),
                Modifier.semantics { contentDescription = description }
                    .lineBox(with(density) { type.modeScore.lineHeight.toDp() }),
                style = type.modeScore.copy(color = colors.gold, textAlign = TextAlign.Start), maxLines = 1,
                softWrap = false, autoSize = TextAutoSize.StepBased(10.sp, type.modeScore.fontSize, 1.sp))
        }
    }
}

internal fun MdasDifficulty.labelResource(): Int = when (this) {
    MdasDifficulty.EASY -> R.string.easy
    MdasDifficulty.MEDIUM -> R.string.medium
    MdasDifficulty.HARD -> R.string.hard
}

@Preview(name = "Modes phone", widthDp = 390, heightDp = 844)
@Preview(name = "Modes small phone", widthDp = 320, heightDp = 568)
@Preview(name = "Modes compact maximum text", widthDp = 320, heightDp = 568, fontScale = 2f)
@Preview(name = "Modes tablet", widthDp = 1024, heightDp = 768)
@Composable
private fun ModesPreview() {
    SnakeMathTheme { ModesScreen(ModesUiState(120, 340), {}, {}, {}) }
}

@Preview(name = "Modes unavailable scores", widthDp = 390, heightDp = 844)
@Preview(name = "Modes tablet unavailable scores", widthDp = 1024, heightDp = 768)
@Composable
private fun UnavailableModesPreview() {
    SnakeMathTheme { ModesScreen(ModesUiState(), {}, {}, {}) }
}
