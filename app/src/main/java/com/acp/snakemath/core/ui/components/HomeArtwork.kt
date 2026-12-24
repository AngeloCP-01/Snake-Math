package com.acp.snakemath.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import kotlin.math.cos
import kotlin.math.sin

/** Decorative native vectors; labels on their containing components provide semantics. */
@Composable
internal fun SettingsGear(modifier: Modifier) {
    val cream = SnakeMathTheme.colors.cream
    Canvas(modifier.testTag("settings_gear")) {
        val radius = size.minDimension / 2
        val gear = Path().apply {
            // The hole shows whatever the button is painted with.
            fillType = PathFillType.EvenOdd
            repeat(32) { i ->
                val angle = i * Math.PI * 2 / 32
                val r = radius * if (i % 4 in 1..2) .96f else .76f
                val x = center.x + cos(angle).toFloat() * r
                val y = center.y + sin(angle).toFloat() * r
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
            addOval(Rect(center, radius * .35f))
        }
        drawPath(gear, cream)
    }
}

@Composable
internal fun HomeIcon(modifier: Modifier) {
    val cream = SnakeMathTheme.colors.cream
    Canvas(modifier.testTag("home_icon")) {
        val w = size.width
        val h = size.height
        val house = Path().apply {
            moveTo(w * .5f, h * .08f); lineTo(w * .95f, h * .48f); lineTo(w * .83f, h * .48f)
            lineTo(w * .83f, h * .92f); lineTo(w * .61f, h * .92f); lineTo(w * .61f, h * .63f)
            lineTo(w * .39f, h * .63f); lineTo(w * .39f, h * .92f); lineTo(w * .17f, h * .92f)
            lineTo(w * .17f, h * .48f); lineTo(w * .05f, h * .48f)
            close()
        }
        drawPath(house, cream)
        // Rounds the corners to match the gear and the lettering.
        drawPath(house, cream, style = Stroke(w * .08f, join = StrokeJoin.Round))
    }
}

@Composable
internal fun RestartIcon(modifier: Modifier, color: Color = SnakeMathTheme.colors.cream) {
    Canvas(modifier.testTag("restart_icon")) {
        val radius = size.minDimension * .34f
        val middle = Offset(size.width / 2, size.height * .53f)
        drawArc(color, startAngle = -20f, sweepAngle = 300f, useCenter = false,
            topLeft = middle - Offset(radius, radius), size = Size(radius * 2, radius * 2),
            style = Stroke(size.minDimension * .15f, cap = StrokeCap.Round))
        // The arrowhead points on from the upper end of the arc.
        val end = Math.toRadians(280.0)
        val out = Offset(cos(end).toFloat(), sin(end).toFloat())
        val ahead = Offset(-out.y, out.x)
        val at = middle + out * radius
        val head = Path().apply {
            (at + ahead * (radius * .72f)).let { moveTo(it.x, it.y) }
            (at + out * (radius * .5f)).let { lineTo(it.x, it.y) }
            (at - out * (radius * .5f)).let { lineTo(it.x, it.y) }
            close()
        }
        drawPath(head, color)
        drawPath(head, color, style = Stroke(size.minDimension * .06f, join = StrokeJoin.Round))
    }
}

/** A speaker with two waves, on a 24 by 24 grid. */
@Composable
internal fun SoundIcon(modifier: Modifier, color: Color = SnakeMathTheme.colors.cream) {
    Canvas(modifier.testTag("sound_icon")) {
        val unit = size.minDimension / 24
        val line = Stroke(unit * 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val speaker = Path().apply {
            moveTo(unit * 3, unit * 9.5f); lineTo(unit * 7, unit * 9.5f); lineTo(unit * 12, unit * 5)
            lineTo(unit * 12, unit * 19); lineTo(unit * 7, unit * 14.5f); lineTo(unit * 3, unit * 14.5f)
            close()
        }
        drawPath(speaker, color)
        drawPath(speaker, color, style = line)
        // Each wave is an arc about a point left of it.
        fun wave(middle: Float, radius: Float, half: Float) = drawArc(color, -half, half * 2, useCenter = false,
            topLeft = Offset(unit * (middle - radius), unit * (12 - radius)),
            size = Size(unit * radius * 2, unit * radius * 2), style = line)
        wave(12.854f, 4f, 48.6f)
        wave(12.691f, 8f, 43.4f)
    }
}

/** Two joined notes, on a 24 by 24 grid. */
@Composable
internal fun MusicIcon(modifier: Modifier, color: Color = SnakeMathTheme.colors.cream) {
    Canvas(modifier.testTag("music_icon")) { drawNotes(color, size.minDimension / 24) }
}

/** The two notes of [MusicIcon], with [unit] as one step of their 24 step grid. */
internal fun DrawScope.drawNotes(color: Color, unit: Float) {
    val stems = Path().apply {
        moveTo(unit * 9, unit * 17.5f); lineTo(unit * 9, unit * 5); lineTo(unit * 19, unit * 3)
        lineTo(unit * 19, unit * 15.5f)
    }
    drawPath(stems, color, style = Stroke(unit * 2.4f, join = StrokeJoin.Round))
    // The heads: 2.6 in radius and half of the line around them.
    drawCircle(color, unit * 3.8f, Offset(unit * 6.5f, unit * 17.5f))
    drawCircle(color, unit * 3.8f, Offset(unit * 16.5f, unit * 15.5f))
}

/** A phone that shakes, on a 24 by 24 grid. */
@Composable
internal fun VibrationIcon(modifier: Modifier, color: Color = SnakeMathTheme.colors.cream) {
    Canvas(modifier.testTag("vibration_icon")) {
        val unit = size.minDimension / 24
        val line = Stroke(unit * 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(color, Offset(unit * 8, unit * 3.5f), Size(unit * 8, unit * 17),
            androidx.compose.ui.geometry.CornerRadius(unit * 2), style = line)
        for ((x, half) in listOf(4.5f to 4f, 1.5f to 2f, 19.5f to 4f, 22.5f to 2f)) {
            drawLine(color, Offset(unit * x, unit * (12 - half)), Offset(unit * x, unit * (12 + half)),
                unit * 2.4f, StrokeCap.Round)
        }
    }
}

/** The triangle on a PLAY button. */
@Composable
internal fun PlayIcon(modifier: Modifier) {
    val ink = SnakeMathTheme.colors.onPrimary
    Canvas(modifier) {
        val triangle = Path().apply {
            moveTo(size.width * .2f, size.height * .17f)
            quadraticTo(size.width * .2f, size.height * .07f, size.width * .3f, size.height * .13f)
            lineTo(size.width * .85f, size.height * .44f)
            quadraticTo(size.width * .95f, size.height * .5f, size.width * .85f, size.height * .56f)
            lineTo(size.width * .3f, size.height * .87f)
            quadraticTo(size.width * .2f, size.height * .93f, size.width * .2f, size.height * .83f)
            close()
        }
        drawPath(triangle, ink)
    }
}

@Composable
internal fun Trophy(modifier: Modifier) {
    val colors = SnakeMathTheme.colors
    Canvas(modifier.testTag("best_scores_trophy")) {
        val w = size.width
        val h = size.height
        val gold = Brush.verticalGradient(listOf(colors.trophyHighlight, colors.trophyGold, colors.trophyShade))
        val cup = Path().apply {
            moveTo(w * .25f, h * .1f); lineTo(w * .75f, h * .1f)
            cubicTo(w * .77f, h * .65f, w * .23f, h * .65f, w * .25f, h * .1f)
            close()
        }
        drawOval(gold, Offset(w * .07f, h * .17f), Size(w * .4f, h * .36f), style = Stroke(w * .07f))
        drawOval(gold, Offset(w * .53f, h * .17f), Size(w * .4f, h * .36f), style = Stroke(w * .07f))
        drawRect(gold, Offset(w * .44f, h * .5f), Size(w * .12f, h * .3f))
        drawRoundRect(gold, Offset(w * .28f, h * .8f), Size(w * .44f, h * .12f),
            androidx.compose.ui.geometry.CornerRadius(w * .04f))
        drawPath(cup, gold)
        drawPath(Path().apply {
            moveTo(w * .31f, h * .15f); lineTo(w * .42f, h * .15f)
            lineTo(w * .42f, h * .49f); quadraticTo(w * .3f, h * .45f, w * .31f, h * .15f)
        }, colors.trophyHighlight.copy(alpha = .5f))
    }
}

@Composable
internal fun LogoLeaves(modifier: Modifier) {
    val colors = SnakeMathTheme.colors
    Canvas(modifier) {
        fun cluster(x: Float, y: Float, angle: Float) {
            val leaf = size.width * .055f
            rotate(angle, Offset(x, y)) {
                val path = Path().apply {
                    moveTo(x, y)
                    quadraticTo(x - leaf, y - leaf * 1.3f, x, y - leaf * 2)
                    quadraticTo(x + leaf, y - leaf, x, y)
                    close()
                }
                drawPath(path, Brush.verticalGradient(listOf(colors.titleLimeTop, colors.leaf)))
                drawLine(colors.leafVein, Offset(x, y), Offset(x, y - leaf * 1.7f), leaf * .08f)
            }
        }
        cluster(size.width * -.02f, size.height * .33f, -35f)
        cluster(size.width * .01f, size.height * .32f, -75f)
        cluster(size.width * 1.02f, size.height * .35f, 40f)
        cluster(size.width * .99f, size.height * .38f, 80f)
        cluster(size.width * -.025f, size.height * .82f, -45f)
    }
}

@Preview(name = "Home vector artwork", widthDp = 320, heightDp = 240)
@Composable
private fun HomeArtworkPreview() {
    SnakeMathTheme {
        Column(Modifier.fillMaxSize().background(SnakeMathTheme.colors.forest).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                SettingsGear(Modifier.size(26.dp))
                HomeIcon(Modifier.size(22.dp))
                RestartIcon(Modifier.size(22.dp))
                Trophy(Modifier.size(48.dp))
            }
            LogoLeaves(Modifier.fillMaxWidth().height(120.dp))
        }
    }
}
