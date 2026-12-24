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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.acp.snakemath.R
import com.acp.snakemath.core.ui.components.ForestBackground
import com.acp.snakemath.core.ui.theme.SnakeMathTheme

private val CREDITS = listOf(R.string.credits_music, R.string.credits_jingle, R.string.credits_effects,
    R.string.credits_licence)

/** Who made the music and sounds. Plain text only: this is a children's game, and nothing here opens a browser. */
@Composable
fun CreditsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val shape = RoundedCornerShape(dims.panelRadius)
    ForestBackground {
        BoxWithConstraints(modifier.fillMaxSize().safeDrawingPadding().padding(dims.gutter)) {
            val wide = maxWidth >= 840.dp
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(dims.smallGap)) {
                ScreenTitle(stringResource(R.string.credits), stringResource(R.string.back_settings), onBack)
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = if (wide) Arrangement.Center else Arrangement.Top,
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Column(Modifier.widthIn(max = dims.settingsPanelWidth).fillMaxWidth()
                        .background(colors.panel, shape).border(dims.border, colors.border, shape)
                        .padding(dims.gutter), verticalArrangement = Arrangement.spacedBy(dims.gap)) {
                        for (line in CREDITS) {
                            BasicText(stringResource(line),
                                style = SnakeMathTheme.typography.body.copy(color = colors.cream))
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "Credits phone", widthDp = 390, heightDp = 844)
@Preview(name = "Credits compact maximum text", widthDp = 320, heightDp = 568, fontScale = 2f)
@Preview(name = "Credits tablet", widthDp = 1024, heightDp = 768)
@Composable
private fun CreditsPreview() {
    SnakeMathTheme { CreditsScreen({}) }
}
