package com.acp.snakemath.feature.modes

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
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.acp.snakemath.R
import com.acp.snakemath.core.ui.components.EntryPrimaryButton
import com.acp.snakemath.core.ui.theme.SnakeMathTheme

@Composable
internal fun ModeInformationDialog(mdas: Boolean, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.safeDrawingPadding().padding(SnakeMathTheme.dimens.gutter), contentAlignment = Alignment.Center) {
            ModeInformationContent(mdas, onClose, Modifier.widthIn(max = 480.dp).fillMaxWidth())
        }
    }
}

/** Shared with finite-layout tests: the platform dialog supplies the actual safe window. */
@Composable
internal fun ModeInformationContent(mdas: Boolean, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val colors = SnakeMathTheme.colors
    val title = stringResource(if (mdas) R.string.mdas_mode else R.string.classic_mode)
    val shape = RoundedCornerShape(SnakeMathTheme.dimens.panelRadius)
    Column(modifier.semantics { paneTitle = title }.background(colors.panel, shape)
        .border(2.dp, colors.border, shape).padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BasicText(title, style = SnakeMathTheme.typography.title.copy(color = colors.cream))
        Box(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            BasicText(stringResource(if (mdas) R.string.mdas_mode_copy else R.string.classic_mode_copy),
                style = SnakeMathTheme.typography.body.copy(color = colors.cream))
        }
        EntryPrimaryButton(stringResource(R.string.close), onClose)
    }
}
