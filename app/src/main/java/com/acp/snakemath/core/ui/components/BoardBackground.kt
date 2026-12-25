package com.acp.snakemath.core.ui.components

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import com.acp.snakemath.R
import com.acp.snakemath.core.model.BoardTheme
import com.acp.snakemath.core.ui.drawing.BackdropBox
import com.acp.snakemath.core.ui.drawing.BackdropRoom
import com.acp.snakemath.core.ui.drawing.backdropOf
import com.acp.snakemath.core.ui.drawing.renderBackdrop
import com.acp.snakemath.core.ui.drawing.renderNight
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Where the parts of a game screen are, so that the scenery fits between them. The screen marks them with
 * [boardPart], [hintPart] and, where the text stands beside the board, [railPart].
 */
@Stable
internal class BackdropLayout {
    var board by mutableStateOf<Rect?>(null)
        private set
    var hint by mutableStateOf<Rect?>(null)
        private set
    var rail by mutableStateOf<Rect?>(null)
        private set

    val boardPart = Modifier.onGloballyPositioned { board = it.inRoot() }
    val hintPart = Modifier.onGloballyPositioned { hint = it.inRoot() }
    val railPart = Modifier.onGloballyPositioned { rail = it.inRoot() }

    // Not the clipped bounds: a part keeps its size where its parent is larger than the window.
    private fun LayoutCoordinates.inRoot() = Rect(positionInRoot(), size.toSize())
}

/** Told of the scenery as it is made and drawn. Tests use it; the app leaves it unset. */
internal class BackdropObserver(val baked: (Bitmap, BackdropRoom?) -> Unit = { _, _ -> },
    val drawn: () -> Unit = {})

internal val LocalBackdropObserver = staticCompositionLocalOf<BackdropObserver?> { null }

/**
 * The background of a game screen on [theme]. GRASS has the forest of every other screen. NIGHT has the same
 * picture in its colours, shaded under the line below the board, and the other boards their own scenery, which
 * keeps clear of that line. [hints] are the longest texts it may show. The picture is made once for the
 * screen's size, off the main thread; until then the board's own dark colour shows.
 */
@Composable
internal fun BoardBackground(theme: BoardTheme, layout: BackdropLayout, hints: List<String>,
    content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(SnakeMathTheme.colors.forest)) {
        if (theme == BoardTheme.GRASS) {
            Image(painterResource(R.drawable.forest_background_v1), null,
                Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        } else {
            Scenery(theme, layout, hints, Modifier.matchParentSize())
            BehindNavigationBar()
        }
        // The same place whatever the board is, so that a change of board keeps what the screen remembers.
        content()
    }
}

/**
 * The green navigation bar would lie across the scenery, so it is clear while a board with scenery is shown.
 * From Android 15 it is clear anyway.
 */
@Suppress("DEPRECATION")
@Composable
private fun BehindNavigationBar() {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window) {
        val before = window.navigationBarColor
        window.navigationBarColor = AndroidColor.TRANSPARENT
        onDispose { window.navigationBarColor = before }
    }
}

@Composable
private fun Scenery(theme: BoardTheme, layout: BackdropLayout, hints: List<String>, modifier: Modifier) {
    val resources = LocalResources.current
    val density = LocalDensity.current
    val observer = LocalBackdropObserver.current
    var size by remember { mutableStateOf(IntSize.Zero) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    // Under a bar of buttons the scenery would be hidden: it stands on the bar instead.
    val buttons = WindowInsets.tappableElement.getBottom(density)
    val scene = backdropOf(theme)
    val room = roomFor(layout, hints, size, origin, buttons)
    val made by produceState<Pair<BoardTheme, Bitmap>?>(null, theme, size, room) {
        if (size.width == 0 || size.height == 0 || room == null) return@produceState
        val picture = withContext(Dispatchers.Default) {
            // The first thing to keep clear is the line under the board.
            if (scene == null) renderNight(resources, size.width, size.height, room.clear.first(), density.density)
            else renderBackdrop(scene, room, size.width, size.height, density.density)
        }
        value = theme to picture
        observer?.baked?.invoke(picture, room)
    }
    val image = remember(made) { made?.takeIf { it.first == theme }?.second?.asImageBitmap() }
    val deep = SnakeMathTheme.colors.forest
    // Its own layer: nothing that moves over it makes it draw again.
    Spacer(modifier.onSizeChanged { size = it }.onGloballyPositioned { origin = it.positionInRoot() }
        .graphicsLayer().drawBehind {
            if (image != null) drawImage(image)
            if (buttons > 0) drawRect(deep, Offset(0f, this.size.height - buttons),
                Size(this.size.width, buttons.toFloat()))
            observer?.drawn?.invoke()
        })
}

/** What the scenery has to fit, in dp from its own corner, or null until the screen is laid out. */
@Composable
private fun roomFor(layout: BackdropLayout, hints: List<String>, size: IntSize, origin: Offset,
    buttons: Int): BackdropRoom? {
    val density = LocalDensity.current
    val dims = SnakeMathTheme.dimens
    val style = SnakeMathTheme.typography.label
    val measurer = rememberTextMeasurer()
    val widest = remember(hints, style, density) { hints.maxOf { measurer.measure(it, style).size.width } }
    // The letters can stand above and below the box the screen gives their line.
    val tallest = remember(hints, style, density, size.width) {
        val inside = with(density) { size.width - dims.gutter.roundToPx() * 2 }.coerceAtLeast(0)
        hints.maxOf { measurer.measure(it, style, constraints = Constraints(maxWidth = inside)).size.height }
    }
    val board = layout.board?.translate(-origin) ?: return null
    val hint = layout.hint?.translate(-origin) ?: return null
    val rail = layout.rail?.translate(-origin)
    if (size.width == 0 || size.height == 0) return null
    with(density) {
        val width = size.width.toDp().value
        val boardBottom = board.bottom.toDp().value - dims.boardClearance.value
        // The line may fill the whole width inside the screen's edges, on two lines with large text.
        val half = minOf(widest.toDp().value, width - dims.gutter.value * 2) / 2 + dims.smallGap.value
        val middle = hint.center.x.toDp().value
        val tall = max(hint.height, tallest.toFloat()).toDp().value / 2
        val line = hint.center.y.toDp().value
        val clear = mutableListOf(BackdropBox(middle - half, line - tall, middle + half, line + tall))
        if (rail != null) clear += BackdropBox(0f, 0f, rail.right.toDp().value + dims.smallGap.value,
            rail.bottom.toDp().value)
        return BackdropRoom(width, (size.height - buttons).toDp().value, board.top.toDp().value,
            leftLimit = rail?.bottom?.toDp()?.value ?: boardBottom, rightLimit = boardBottom, clear = clear,
            rail = rail != null, beside = if (rail == null) 0f else width - board.right.toDp().value)
    }
}
