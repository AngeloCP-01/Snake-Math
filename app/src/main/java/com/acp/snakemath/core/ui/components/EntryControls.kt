package com.acp.snakemath.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acp.snakemath.core.ui.theme.SnakeMathTheme

/**
 * [playIcon] gives the larger label with the play triangle, and [icon] the same
 * label with another mark. [labelStyle] is that label's style.
 */
@Composable
fun EntryPrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    playIcon: Boolean = false, labelStyle: TextStyle = SnakeMathTheme.typography.modeAction,
    icon: (@Composable () -> Unit)? = null) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    PrimaryFace(onClick, modifier.size(dims.entryPrimaryWidth, dims.entryPrimaryHeight)) { face ->
        if (playIcon || icon != null) {
            Row(face.padding(horizontal = dims.smallGap), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(dims.smallGap, Alignment.CenterHorizontally)) {
                if (icon != null) icon() else PlayIcon(Modifier.size(dims.entryPlayIcon))
                BasicText(text, style = labelStyle.copy(color = colors.onPrimary), maxLines = 1, softWrap = false,
                    autoSize = TextAutoSize.StepBased(12.sp, labelStyle.fontSize, 1.sp))
            }
        } else BasicText(text, style = SnakeMathTheme.typography.entryAction.copy(color = colors.onPrimary))
    }
}

/**
 * The raised lime pill of a main action. [content] gets the modifier of its face, which sinks when pressed.
 * When not [enabled] it cannot be pressed and TalkBack says so.
 */
@Composable
internal fun PrimaryFace(onClick: () -> Unit, modifier: Modifier, enabled: Boolean = true,
    content: @Composable BoxScope.(face: Modifier) -> Unit) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    RaisedPrimaryFace(modifier
        .clickable(interactions, indication = null, enabled = enabled, role = Role.Button,
            onClick = withTapSound(onClick))
        .then(if (focused) Modifier.border(dims.border, colors.cream, CircleShape) else Modifier),
        interactions, content)
}

/** A lime face that sinks with the press of its owning control. */
@Composable
internal fun RaisedPrimaryFace(modifier: Modifier, interactions: MutableInteractionSource,
    content: @Composable BoxScope.(face: Modifier) -> Unit) {
    val colors = SnakeMathTheme.colors
    val pressed by interactions.collectIsPressedAsState()
    Box(modifier.background(colors.lip, CircleShape), contentAlignment = Alignment.Center) {
        val face = Modifier.fillMaxSize().padding(top = if (pressed) 4.dp else 0.dp,
            bottom = if (pressed) 2.dp else 6.dp)
        Box(face.background(Brush.verticalGradient(listOf(colors.primaryTop, colors.primaryMiddle, colors.primaryBottom)), CircleShape))
        content(face)
    }
}

/** A round button with the secondary face and no raised edge. */
@Composable
internal fun SecondaryCircleButton(contentDescription: String, onClick: () -> Unit, modifier: Modifier,
    content: @Composable BoxScope.() -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    Box(modifier.clip(CircleShape).secondaryFace(focused)
        .semantics { this.contentDescription = contentDescription }
        .clickable(interactions, LocalIndication.current, role = Role.Button, onClick = withTapSound(onClick)),
        contentAlignment = Alignment.Center, content = content)
}

@Composable
fun EntryBackButton(contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = SnakeMathTheme.colors
    SecondaryCircleButton(contentDescription, onClick, modifier.size(SnakeMathTheme.dimens.entryBackSize)) {
        Canvas(Modifier.size(24.dp)) {
            val arrow = Path().apply {
                moveTo(size.width * .8f, size.height * .43f)
                lineTo(size.width * .35f, size.height * .43f)
                lineTo(size.width * .58f, size.height * .2f)
                lineTo(size.width * .48f, size.height * .1f)
                lineTo(size.width * .08f, size.height * .5f)
                lineTo(size.width * .48f, size.height * .9f)
                lineTo(size.width * .58f, size.height * .8f)
                lineTo(size.width * .35f, size.height * .57f)
                lineTo(size.width * .8f, size.height * .57f)
                close()
            }
            drawPath(arrow, colors.cream)
        }
    }
}

@Composable
fun EntryInfoButton(contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = SnakeMathTheme.colors
    Box(modifier.size(SnakeMathTheme.dimens.entryBackSize)
        .semantics { this.contentDescription = contentDescription }
        .clickable(role = Role.Button, onClick = withTapSound(onClick)), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(24.dp)) {
            drawCircle(colors.cream, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
            drawCircle(colors.cream, radius = 1.5.dp.toPx(), center = Offset(size.width / 2, size.height * .3f))
            drawLine(colors.cream, Offset(size.width / 2, size.height * .45f),
                Offset(size.width / 2, size.height * .75f), strokeWidth = 2.dp.toPx())
        }
    }
}

/** Back and the screen's title, which shrinks rather than wraps. With [heading] TalkBack calls it one. */
@Composable
internal fun ScreenHeader(title: String, backDescription: String, onBack: () -> Unit,
    heading: Boolean = false, trailing: (@Composable () -> Unit)? = null) {
    val dims = SnakeMathTheme.dimens
    val style = SnakeMathTheme.typography.modeName
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        EntryBackButton(backDescription, onBack)
        BasicText(title, Modifier.weight(1f).lineBox(dims.touchMin)
            .then(if (heading) Modifier.semantics { heading() } else Modifier),
            style = style.copy(color = SnakeMathTheme.colors.cream), maxLines = 1, softWrap = false,
            autoSize = TextAutoSize.StepBased(12.sp, style.fontSize, 1.sp))
        trailing?.invoke()
    }
}

/** The soft shadow under a large card. */
internal fun Modifier.cardShadow(shape: Shape): Modifier {
    val shade = Color.Black.copy(alpha = .3f)
    return shadow(6.dp, shape, clip = false, ambientColor = shade, spotColor = shade)
}
