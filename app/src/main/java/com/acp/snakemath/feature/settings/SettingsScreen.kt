package com.acp.snakemath.feature.settings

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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.acp.snakemath.R
import com.acp.snakemath.core.ui.components.EntryBackButton
import com.acp.snakemath.core.ui.components.ForestBackground
import com.acp.snakemath.core.ui.components.PillButton
import com.acp.snakemath.core.ui.components.SettingSwitchRow
import com.acp.snakemath.core.ui.components.SettingsGear
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(state: SettingsUiState, onSound: (Boolean) -> Unit, onMusic: (Boolean) -> Unit,
    onVibration: (Boolean) -> Unit, onCredits: () -> Unit, onBackHome: () -> Unit, modifier: Modifier = Modifier) {
    val dims = SnakeMathTheme.dimens
    ForestBackground {
        BoxWithConstraints(modifier.fillMaxSize().safeDrawingPadding().padding(dims.gutter)) {
            val wide = maxWidth >= 840.dp
            // The heading is extra: on a short phone or with large text the switches get its room.
            val showHeading = maxHeight >= 640.dp && LocalDensity.current.fontScale <= 1.2f
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(dims.smallGap)) {
                ScreenTitle(stringResource(R.string.settings), stringResource(R.string.back_home), onBackHome)
                val content = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                val credits = @Composable { PillButton(stringResource(R.string.credits), onCredits) }
                if (wide) {
                    CentredWithBelow(content, main = {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(dims.gap)) {
                            Heading(Modifier.weight(1f))
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                Choices(state, onSound, onMusic, onVibration,
                                    Modifier.widthIn(max = dims.settingsPanelWidth).fillMaxWidth())
                            }
                        }
                    }, below = {
                        // Under the switches, in the right column.
                        Row(Modifier.fillMaxWidth().padding(top = dims.smallGap),
                            horizontalArrangement = Arrangement.spacedBy(dims.gap)) {
                            Spacer(Modifier.weight(1f))
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { credits() }
                        }
                    })
                } else {
                    Column(content, horizontalAlignment = Alignment.CenterHorizontally) {
                        if (showHeading) Heading(Modifier.fillMaxWidth().padding(vertical = dims.gap))
                        Choices(state, onSound, onMusic, onVibration, Modifier.fillMaxWidth())
                        Box(Modifier.padding(top = dims.smallGap)) { credits() }
                    }
                }
            }
        }
    }
}

/** The back button and the screen's name, as Settings and Credits show them. */
@Composable
internal fun ScreenTitle(title: String, backDescription: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SnakeMathTheme.dimens.smallGap)) {
        EntryBackButton(backDescription, onBack)
        BasicText(title, Modifier.semantics { heading() },
            style = SnakeMathTheme.typography.title.copy(color = SnakeMathTheme.colors.cream))
    }
}

/**
 * Centres [main] in the height there is and puts [below] after it, so that [below] does not move [main].
 * [modifier] gives the height and the scrolling.
 */
@Composable
private fun CentredWithBelow(modifier: Modifier, main: @Composable () -> Unit, below: @Composable () -> Unit) {
    Layout(listOf(main, below), modifier) { (mains, belows), constraints ->
        val free = constraints.copy(minHeight = 0)
        val top = mains.single().measure(free)
        val after = belows.single().measure(free)
        val y = ((constraints.minHeight - top.height) / 2f).roundToInt().coerceAtLeast(0)
        layout(constraints.maxWidth, maxOf(constraints.minHeight, y + top.height + after.height)) {
            top.place(0, y)
            after.place(0, y + top.height)
        }
    }
}

@Composable
private fun Heading(modifier: Modifier) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val shape = RoundedCornerShape(dims.panelRadius)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(dims.gap)) {
        Box(Modifier.size(dims.settingsBadge).background(colors.panel, shape)
            .border(dims.border, colors.border, shape), contentAlignment = Alignment.Center) {
            SettingsGear(Modifier.size(dims.settingsGear))
        }
        BasicText(stringResource(R.string.settings_heading),
            style = SnakeMathTheme.typography.title.copy(color = colors.cream, textAlign = TextAlign.Center))
    }
}

/** The panel of switches, then what applies to all of them. */
@Composable
private fun Choices(state: SettingsUiState, onSound: (Boolean) -> Unit, onMusic: (Boolean) -> Unit,
    onVibration: (Boolean) -> Unit, modifier: Modifier) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val shape = RoundedCornerShape(dims.panelRadius)
    val note = SnakeMathTheme.typography.gameHelp.copy(color = colors.cream, textAlign = TextAlign.Center)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(dims.smallGap)) {
        Column(Modifier.fillMaxWidth().background(colors.panel, shape).border(dims.border, colors.border, shape)
            .padding(dims.smallGap)) {
            SettingSwitchRow(stringResource(R.string.settings_sound), stringResource(R.string.settings_sound_help),
                state.settings.sound, onSound)
            RowDivider()
            SettingSwitchRow(stringResource(R.string.settings_music), stringResource(R.string.settings_music_help),
                state.settings.music, onMusic)
            RowDivider()
            if (state.vibrationAvailable) {
                SettingSwitchRow(stringResource(R.string.settings_vibration),
                    stringResource(R.string.settings_vibration_help), state.settings.vibration, onVibration)
            } else {
                Column(Modifier.fillMaxWidth().heightIn(min = dims.touchMin).padding(dims.smallGap)) {
                    BasicText(stringResource(R.string.settings_vibration),
                        style = SnakeMathTheme.typography.title.copy(color = colors.cream))
                    BasicText(stringResource(R.string.settings_vibration_missing),
                        style = SnakeMathTheme.typography.gameHelp.copy(color = colors.cream))
                }
            }
        }
        BasicText(stringResource(R.string.settings_note), Modifier.fillMaxWidth(), style = note)
        if (state.saveFailed) {
            BasicText(stringResource(R.string.settings_save_failed),
                Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, style = note)
        }
    }
}

@Composable
private fun RowDivider() {
    Box(Modifier.fillMaxWidth().padding(horizontal = SnakeMathTheme.dimens.smallGap).height(1.dp)
        .background(SnakeMathTheme.colors.border))
}

@Preview(name = "Settings phone", widthDp = 390, heightDp = 844)
@Preview(name = "Settings compact maximum text", widthDp = 320, heightDp = 568, fontScale = 2f)
@Preview(name = "Settings tablet", widthDp = 1024, heightDp = 768)
@Composable
private fun SettingsPreview() {
    SnakeMathTheme { SettingsScreen(SettingsUiState(), {}, {}, {}, {}, {}) }
}

@Preview(name = "Settings without vibrator, save failed", widthDp = 390, heightDp = 844)
@Composable
private fun SettingsProblemsPreview() {
    SnakeMathTheme {
        SettingsScreen(SettingsUiState(vibrationAvailable = false, saveFailed = true), {}, {}, {}, {}, {})
    }
}
