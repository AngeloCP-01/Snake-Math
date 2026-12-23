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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.*
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acp.snakemath.R
import com.acp.snakemath.core.model.MdasDifficulty
import com.acp.snakemath.core.ui.components.*
import com.acp.snakemath.core.ui.theme.SnakeMathTheme

@Composable
fun ModesScreen(state: ModesUiState, onClassic: () -> Unit, onMdas: () -> Unit, onBackHome: () -> Unit,
    modifier: Modifier = Modifier) {
    val colors = SnakeMathTheme.colors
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
    ForestBackground {
        BoxWithConstraints(modifier.fillMaxSize().safeDrawingPadding().padding(SnakeMathTheme.dimens.gutter)) {
            val wide = maxWidth >= 840.dp
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EntryBackButton(stringResource(R.string.back_home), onBackHome)
                    BasicText(stringResource(R.string.modes), style = SnakeMathTheme.typography.title.copy(color = colors.cream))
                }
                if (wide) {
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        ModeCard(false, state.classicBest, onClassic, { information = false }, classicFocus, Modifier.weight(1f).fillMaxHeight())
                        ModeCard(true, state.mdasBest, onMdas, { information = true }, mdasFocus, Modifier.weight(1f).fillMaxHeight())
                    }
                } else {
                    ModeCard(false, state.classicBest, onClassic, { information = false }, classicFocus, Modifier.weight(1f).fillMaxWidth())
                    ModeCard(true, state.mdasBest, onMdas, { information = true }, mdasFocus, Modifier.weight(1f).fillMaxWidth())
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
private fun ModeCard(mdas: Boolean, score: Int?, start: () -> Unit, information: () -> Unit,
    focus: FocusRequester, modifier: Modifier) {
    val colors = SnakeMathTheme.colors
    val shape = RoundedCornerShape(SnakeMathTheme.dimens.panelRadius)
    val scoreLabel = stringResource(if (mdas) R.string.mdas_best else R.string.classic_best)
    val scoreDescription = if (score == null) stringResource(R.string.score_unavailable, scoreLabel)
        else stringResource(R.string.score_description, scoreLabel, score)
    Column(modifier.background(colors.panel, shape).border(2.dp, colors.border, shape).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)) {
        BasicText(stringResource(if (mdas) R.string.mdas_mode else R.string.classic_mode),
            style = SnakeMathTheme.typography.title.copy(color = colors.cream))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            BasicText("$scoreLabel: ${score?.toString() ?: stringResource(R.string.unavailable_value)}",
                Modifier.weight(1f, fill = false).semantics { contentDescription = scoreDescription },
                style = SnakeMathTheme.typography.label.copy(color = colors.gold), maxLines = 1,
                // A second line would squeeze the button below its touch size on the smallest phone.
                autoSize = TextAutoSize.StepBased(12.sp, SnakeMathTheme.typography.label.fontSize))
            EntryInfoButton(stringResource(if (mdas) R.string.about_mdas else R.string.about_classic),
                information, Modifier.focusRequester(focus))
        }
        EntryPrimaryButton(stringResource(if (mdas) R.string.mdas_action else R.string.classic_action), start)
    }
}

internal fun MdasDifficulty.labelResource(): Int = when (this) {
    MdasDifficulty.EASY -> R.string.easy
    MdasDifficulty.MEDIUM -> R.string.medium
    MdasDifficulty.HARD -> R.string.hard
}

@Preview(name = "Bounded Modes phone", widthDp = 390, heightDp = 844)
@Preview(name = "Bounded Modes compact maximum text", widthDp = 320, heightDp = 568, fontScale = 2f)
@Preview(name = "Bounded Modes tablet", widthDp = 1024, heightDp = 768)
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
