package com.acp.snakemath.feature.difficulty

import androidx.compose.runtime.Composable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.acp.snakemath.R
import com.acp.snakemath.core.ui.components.EntryBackButton
import com.acp.snakemath.core.ui.components.EntryPrimaryButton
import com.acp.snakemath.core.ui.components.ForestBackground
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.core.model.MdasDifficulty
import com.acp.snakemath.feature.modes.labelResource

@Composable
fun DifficultyScreen(state: DifficultyUiState, onDifficultySelected: (MdasDifficulty) -> Unit,
    onPlay: () -> Unit, onBackToModes: () -> Unit, modifier: Modifier = Modifier) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    ForestBackground {
        BoxWithConstraints(modifier.fillMaxSize().safeDrawingPadding().padding(dims.gutter)) {
        val compact = maxHeight < 540.dp
        Column(Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 0.dp else dims.smallGap)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(dims.smallGap)) {
                EntryBackButton(stringResource(R.string.back_modes), onBackToModes)
                BasicText(stringResource(R.string.difficulty),
                    style = SnakeMathTheme.typography.title.copy(color = colors.cream))
            }
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else dims.smallGap)) {
                MdasDifficulty.entries.forEach { level ->
                    val selected = level == state.selectedDifficulty
                    Row(Modifier.size(dims.entryChoiceWidth, dims.entryChoiceHeight)
                        .background(colors.panel, RoundedCornerShape(dims.panelRadius))
                        .border(dims.border, if (selected) colors.lime else colors.border, RoundedCornerShape(dims.panelRadius))
                        .selectable(selected, role = Role.RadioButton, onClick = { onDifficultySelected(level) })
                        .padding(horizontal = dims.gutter), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(dims.smallGap)) {
                        BasicText(if (selected) "✓" else "○", Modifier.clearAndSetSemantics {},
                            style = SnakeMathTheme.typography.label.copy(color = colors.cream))
                        BasicText(stringResource(level.labelResource()),
                            style = SnakeMathTheme.typography.label.copy(color = colors.cream))
                    }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                BasicText(stringResource(when (state.selectedDifficulty) {
                    MdasDifficulty.EASY -> R.string.easy_guidance
                    MdasDifficulty.MEDIUM -> R.string.medium_guidance
                    MdasDifficulty.HARD -> R.string.hard_guidance
                }), style = SnakeMathTheme.typography.body.copy(color = colors.cream))
            }
            EntryPrimaryButton(stringResource(R.string.play), onPlay)
        }
        }
    }
}

@Preview(name = "Difficulty phone", widthDp = 390, heightDp = 844)
@Preview(name = "Difficulty compact large text", widthDp = 320, heightDp = 568, fontScale = 2f)
@Preview(name = "Difficulty tablet", widthDp = 1024, heightDp = 768)
@Composable
private fun DifficultyPreview() {
    SnakeMathTheme { DifficultyScreen(DifficultyUiState(MdasDifficulty.MEDIUM), {}, {}, {}) }
}

@Preview(name = "Difficulty Easy", widthDp = 390, heightDp = 844)
@Composable
private fun EasyDifficultyPreview() {
    SnakeMathTheme { DifficultyScreen(DifficultyUiState(MdasDifficulty.EASY), {}, {}, {}) }
}

@Preview(name = "Difficulty Hard", widthDp = 390, heightDp = 844)
@Composable
private fun HardDifficultyPreview() {
    SnakeMathTheme { DifficultyScreen(DifficultyUiState(MdasDifficulty.HARD), {}, {}, {}) }
}
