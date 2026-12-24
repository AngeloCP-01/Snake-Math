package com.acp.snakemath.feature.game

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.acp.snakemath.R
import com.acp.snakemath.core.ui.components.EntryPrimaryButton
import com.acp.snakemath.core.ui.components.GameOverlayCard
import com.acp.snakemath.core.ui.components.HomeIcon
import com.acp.snakemath.core.ui.components.PillButton
import com.acp.snakemath.core.ui.components.RestartIcon
import com.acp.snakemath.core.ui.theme.SnakeMathTheme

@Composable
fun PauseOverlay(onResume: () -> Unit, onRestart: () -> Unit, onHome: () -> Unit,
    modifier: Modifier = Modifier) {
    GameOverlayCard(stringResource(R.string.game_paused), modifier) {
        EntryPrimaryButton(stringResource(R.string.game_resume), onResume)
        val card = Modifier.width(SnakeMathTheme.dimens.entryPrimaryWidth)
        PillButton(stringResource(R.string.game_restart), onRestart, card,
            icon = { RestartIcon(Modifier.size(SnakeMathTheme.dimens.secondaryIcon)) })
        PillButton(stringResource(R.string.game_home), onHome, card,
            icon = { HomeIcon(Modifier.size(SnakeMathTheme.dimens.secondaryIcon)) })
    }
}
