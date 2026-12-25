package com.acp.snakemath.core.ui.drawing

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.annotation.WorkerThread
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.BoardTheme
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GOLD_COIN_STAY_MILLIS
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.core.model.PlannedMove
import com.acp.snakemath.core.model.SnakeSkin
import kotlin.math.ceil
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A cell of a picture, counted from the picture's own origin. It may lie outside what the picture shows. */
internal data class PictureCell(val column: Int, val row: Int)

/**
 * A moment on a board, in cells. [snake] lists its cells from the head, the head facing [heading] and [phase]
 * of the way into the next cell, its tail staying put meanwhile if it [grows]; [trail] cells behind the tail
 * still show where it passed. [view] is what
 * must be seen; the board fills the rest of the picture.
 */
internal class PictureScene(val view: BoardRect, val snake: List<PictureCell>, val trail: List<PictureCell>,
    val phase: Float = .1f, val apple: PictureCell? = null, val coin: PictureCell? = null,
    val heading: Direction = Direction.RIGHT, val grows: Boolean = false, val classicFood: PictureCell? = null)

/** How much of the ring around the picture's coin is left. */
private const val RING_LEFT = .75f

/**
 * One still picture of the game on a board, drawn once with the game's own drawing code into a
 * bitmap of [width] by [height] pixels. Takes a while, so it is made off the main thread.
 */
@WorkerThread
internal fun renderPicture(resources: Resources, skin: SnakeSkin, scene: PictureScene, width: Int,
    height: Int, theme: BoardTheme = BoardTheme.GRASS): Bitmap {
    val view = scene.view
    val cell = min(width / view.width, height / view.height)
    // Where the picture's origin cell starts, with the view in the middle.
    val left = (width - (view.left + view.right) * cell) / 2
    val top = (height - (view.top + view.bottom) * cell) / 2
    // The board holds the whole picture, the trail and a clear cell on each side, so that nothing wraps.
    val foodCell = scene.classicFood ?: scene.apple
    val all = scene.snake + scene.trail + listOfNotNull(foodCell, scene.coin)
    val shiftColumn = 2 + maxOf(ceil(left / cell).toInt(), -all.minOf { it.column })
    val shiftRow = 2 + maxOf(ceil(top / cell).toInt(), -all.minOf { it.row })
    val board = BoardSize(
        shiftColumn + maxOf(ceil((width - left) / cell).toInt(), all.maxOf { it.column }) + 2,
        shiftRow + maxOf(ceil((height - top) / cell).toInt(), all.maxOf { it.row }) + 2)
    fun PictureCell.onBoard() = GridPoint(column + shiftColumn, row + shiftRow)
    val playable = BoardRect(left - shiftColumn * cell, top - shiftRow * cell,
        left + (board.columns - shiftColumn) * cell, top + (board.rows - shiftRow) * cell)
    val whole = BoardRect(0.0, 0.0, width.toDouble(), height.toDouble())

    val motion = BoardMotion(board, look = BoardLook.of(theme)).apply { animate = false }
    val ground = GroundDrawing(motion.grass, motion.look, raster = true)
    ground.prepare(BoardLayout(cell, playable, whole, whole), 0f, null)

    // The snake arrives move by move, so that the ground keeps the trail it left.
    val path = (scene.snake + scene.trail).map { it.onBoard() }
    val length = scene.snake.size
    var history = RenderHistoryReducer.reset(0, board, path.takeLast(length))
    fun pose(next: Direction, target: GridPoint, grows: Boolean = false) =
        SnakeRenderPose(history, next, PlannedMove(next, target, grows, hitsBody = false), false)
    val apples = listOfNotNull(foodCell?.let { RenderApple(it.onBoard()) })
    val coin = scene.coin?.onBoard()
    for (step in scene.trail.size - 1 downTo 0) {
        val head = path[step + 1]
        val direction = Direction.entries.single { board.neighbor(head, it) == path[step] }
        motion.update(pose(direction, path[step]), apples, 0f, coin)
        history = RenderHistoryReducer.commit(history, PlannedMove(direction, path[step], false, false))
    }
    val last = pose(scene.heading, board.neighbor(path.first(), scene.heading), scene.grows)
    motion.update(last, apples, scene.phase, coin)

    val bitmap = createBitmap(width, height)
    val canvas = Canvas(bitmap)
    ground.drawGround(canvas)
    canvas.translate(playable.left.toFloat(), playable.top.toFloat())
    canvas.scale(cell.toFloat(), cell.toFloat())
    ground.draw(canvas, motion, layered = false)
    val options = ClassicRendererOptions.Reference
    val snake = SnakeDrawing(SkinHeads.of(resources, skin), last, options, skin = skin)
    val geometry = buildSnakeGeometry(last, scene.phase).also(snake::prepare)
    snake.shadow(canvas)
    snake.body(canvas, geometry, options, RoutePoint(0.0, 0.0), board, cell)
    val fruits = AppleDrawing(if (scene.classicFood == null) null else motion.look.food)
    val coins = CoinDrawing()
    for (apple in apples) fruits.draw(canvas, apple)
    if (coin != null) canvas.withTranslation(coin.x + .5f, coin.y + .5f) {
        coins.draw(this)
        coins.drawRing(this, RenderCoin(coin, (GOLD_COIN_STAY_MILLIS * RING_LEFT).toLong(), 1).ringAt(0f))
    }
    snake.head(canvas, geometry, options)
    ground.drawFront(canvas, motion, layered = false)
    bitmap.prepareToDraw()
    return bitmap
}

/**
 * Shows [scene] with the snake in [skin] on the board [theme], made off the main thread at its own size. The
 * last picture stays until the next is ready. [tag] is set, with the ids of the skin and the board, once the
 * picture of those is shown. [onDrawn] is told of each draw of a picture.
 */
@Composable
internal fun BoardPicture(skin: SnakeSkin, theme: BoardTheme, scene: PictureScene, modifier: Modifier = Modifier,
    tag: String? = null, onDrawn: (() -> Unit)? = null) {
    val resources = LocalResources.current
    var size by remember { mutableStateOf(IntSize.Zero) }
    val shown by produceState<Pair<String, Bitmap>?>(null, skin, theme, scene, size) {
        if (size.width > 0 && size.height > 0) value = withContext(Dispatchers.Default) {
            "${skin.id}_${theme.id}" to renderPicture(resources, skin, scene, size.width, size.height, theme)
        }
    }
    Box(modifier.onSizeChanged { size = it }) {
        val (of, bitmap) = shown ?: return@Box
        val image = remember(bitmap) { bitmap.asImageBitmap() }
        Image(image, null, Modifier.fillMaxSize()
            .then(if (tag != null) Modifier.testTag("${tag}_$of") else Modifier)
            .then(if (onDrawn != null) Modifier.drawWithContent { drawContent(); onDrawn() } else Modifier),
            contentScale = ContentScale.Crop)
    }
}
