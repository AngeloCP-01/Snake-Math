package com.acp.snakemath.core.ui.theme

import androidx.compose.runtime.*
import com.acp.snakemath.core.model.BoardTheme

private val LocalColors = staticCompositionLocalOf { SnakeMathColors() }
private val LocalTypography = staticCompositionLocalOf { SnakeMathTypography() }
private val LocalDimens = staticCompositionLocalOf { SnakeMathDimens() }

object SnakeMathTheme {
    val colors: SnakeMathColors @Composable get() = LocalColors.current
    val typography: SnakeMathTypography @Composable get() = LocalTypography.current
    val dimens: SnakeMathDimens @Composable get() = LocalDimens.current
}

@Composable
fun SnakeMathTheme(
    typography: SnakeMathTypography = SnakeMathTypography(),
    dimens: SnakeMathDimens = SnakeMathDimens(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalColors provides SnakeMathColors(),
        LocalTypography provides typography,
        LocalDimens provides dimens,
        content = content,
    )
}

/** The colours of [theme] for [content] alone: the game screen with its cards. */
@Composable
internal fun BoardColorTheme(theme: BoardTheme, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalColors provides remember(theme) { boardColors(theme) }, content = content)
}
