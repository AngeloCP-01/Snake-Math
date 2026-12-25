package com.acp.snakemath.core.ui.drawing

import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.util.Log
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.*
import com.acp.snakemath.core.ui.theme.GameDrawingTokens
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.classic.ClassicGameScreen
import com.acp.snakemath.feature.game.GameInterval
import com.acp.snakemath.feature.game.GamePhase
import com.acp.snakemath.feature.game.GameUiState
import com.acp.snakemath.feature.mdas.MdasGameScreen
import com.acp.snakemath.testutil.captureWindow
import java.io.File
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

/** The living ground as it plays: moves are made here and shown to the board one after another. */
class GrassBoardTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private class Moves(val board: BoardSize, cells: List<GridPoint>, var heading: Direction = Direction.RIGHT) {
        var history = RenderHistoryReducer.reset(1, board, cells)
        var cells = cells

        fun planned() = PlannedMove(heading, board.neighbor(cells.first(), heading), false, false)

        fun pose() = SnakeRenderPose(history, heading, planned(), false)

        fun move(grows: Boolean = false) {
            val next = board.neighbor(cells.first(), heading)
            history = RenderHistoryReducer.commit(history, PlannedMove(heading, next, grows, false))
            cells = listOf(next) + if (grows) cells else cells.dropLast(1)
        }
    }

    private val phone = BoardSize(12, 16)
    private val pose = mutableStateOf<SnakeRenderPose?>(null)
    private val apples = mutableStateOf<List<RenderApple>>(emptyList())
    private val fraction = mutableFloatStateOf(0f)

    private fun host(effects: BoardEffects) {
        rule.activity.setContent {
            // As the app does it, so that the board is drawn by the renderer of ordinary play.
            WithClassicRendererExperiment(rule.activity.intent) {
                CompositionLocalProvider(LocalBoardEffects provides effects) {
                    SnakeMathTheme {
                        val shown = pose.value ?: return@SnakeMathTheme
                        GameBoard(shown, apples.value, { fraction.floatValue },
                            Modifier.size(268.dp, 348.dp).testTag("grassBoard"), classicRunning = true)
                    }
                }
            }
        }
    }

    private fun show(moves: Moves, fruits: List<RenderApple>, at: Float) {
        rule.runOnIdle {
            pose.value = moves.pose()
            apples.value = fruits
            fraction.floatValue = at
        }
        rule.waitForIdle()
    }

    private fun capture(): Bitmap = rule.onNodeWithTag("grassBoard").captureToImage().asAndroidBitmap()

    /** 268 x 348 dp holds 20 dp cells, 14 dp in from the sides. */
    private fun Bitmap.cell(x: Double, y: Double): Int {
        val scale = width / 268.0
        return getPixel(((14 + x * 20) * scale).toInt(), ((14 + y * 20) * scale).toInt())
    }

    private fun red(color: Int) = Color.red(color) > 150 && Color.red(color) > Color.green(color) * 1.7

    @Test fun theStillGroundIsDrawnOnceAcrossMovesAndFrames() {
        var bakes = 0
        host(BoardEffects(animate = true, onBake = { bakes++ }))
        val moves = Moves(phone, (4 downTo 2).map { GridPoint(it, 8) })
        var apple = RenderApple(GridPoint(7, 8))
        repeat(24) { step ->
            for (at in listOf(0f, .5f, .9f)) show(moves, listOf(apple), at)
            val eats = moves.planned().destination == apple.cell
            moves.move(grows = eats)
            if (eats) apple = RenderApple(GridPoint((apple.cell.x + 4) % 12, 8))
            if (step % 9 == 8) moves.heading = if (moves.heading == Direction.RIGHT) Direction.DOWN else Direction.RIGHT
            capture()
        }
        assertEquals(1, bakes)
    }

    @Test fun aNewFruitFallsUnlessAnimationsAreRemoved() {
        for (animate in listOf(true, false)) {
            host(BoardEffects(animate = animate))
            val moves = Moves(phone, (4 downTo 2).map { GridPoint(it, 8) })
            rule.runOnIdle { pose.value = null }
            rule.waitForIdle()
            show(moves, listOf(RenderApple(GridPoint(5, 8))), 0f)
            moves.move()
            // The next apple appears two rows lower, far from the head.
            show(moves, listOf(RenderApple(GridPoint(9, 12))), 0f)
            val there = red(capture().cell(9.5, 12.55))
            assertEquals("animate=$animate", !animate, there)
            moves.move(); moves.move(); moves.move()
            show(moves, apples.value, 0f)
            assertTrue("Landed, animate=$animate", red(capture().cell(9.5, 12.55)))
        }
    }

    @Test fun theLayerIsDrawnAgainAfterAMoveAndNotBetweenItsFrames() {
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        var records = 0
        host(BoardEffects(animate = true, onRecord = { records++ }))
        val moves = Moves(phone, (4 downTo 2).map { GridPoint(it, 8) })
        val fruit = listOf(RenderApple(GridPoint(10, 3)))
        show(moves, fruit, 0f)
        repeat(6) {
            val before = rule.runOnIdle { records }
            for (at in listOf(.2f, .5f, .8f)) {
                show(moves, fruit, at)
                capture()
            }
            assertEquals("Frames of one move", before, rule.runOnIdle { records })
            moves.move()
            show(moves, fruit, 0f)
            capture()
            assertEquals("The frame after a move", before + 1, rule.runOnIdle { records })
        }
    }

    /**
     * At the start of a move the layer and the little drawn over it must look like the whole ground drawn
     * afresh: the trail, bent and covered grass, hollows and flowers, with a fruit just ahead.
     */
    @Test fun aLayeredFrameMatchesOneDrawnAfreshAtTheStartOfAMove() {
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        fun play(layer: Boolean): List<Bitmap> {
            val records = mutableListOf<Unit>()
            rule.runOnIdle { pose.value = null }
            host(BoardEffects(animate = true, layer = layer, onRecord = { records.add(Unit) }))
            val moves = Moves(phone, (6 downTo 2).map { GridPoint(it, 4) })
            val fruits = listOf(RenderApple(GridPoint(8, 12)), RenderApple(GridPoint(4, 9)),
                RenderApple(GridPoint(10, 2)))
            val frames = mutableListOf<Bitmap>()
            for (letter in "RRDDDDDLLLLDRRRRR") {
                moves.heading = heading(letter)
                show(moves, fruits, 0f)
                show(moves, fruits, .7f)
                moves.move()
                show(moves, fruits, 0f)
                frames += capture()
            }
            rule.runOnIdle { assertEquals("Layer drawn when allowed, and only then", layer, records.isNotEmpty()) }
            return frames
        }
        val layered = play(true)
        val afresh = play(false)
        var worst = 0
        for (step in layered.indices) {
            val a = layered[step]
            val b = afresh[step]
            val ours = IntArray(a.width * a.height).also { a.getPixels(it, 0, a.width, 0, 0, a.width, a.height) }
            val theirs = IntArray(ours.size).also { b.getPixels(it, 0, a.width, 0, 0, a.width, a.height) }
            val differing = ours.indices.count { i ->
                maxOf(abs(Color.red(ours[i]) - Color.red(theirs[i])), abs(Color.green(ours[i]) - Color.green(theirs[i])),
                    abs(Color.blue(ours[i]) - Color.blue(theirs[i]))) > 24
            }
            worst = maxOf(worst, differing)
        }
        val pixels = layered[0].width * layered[0].height
        Log.i("SM.grass", "layered against afresh: worst $worst of $pixels pixels differ")
        assertTrue("$worst of $pixels pixels differ", worst * 1000 < pixels)
    }

    /** Opt-in (t039Stills=true): the pictures kept with the task, on whatever screen the device has. */
    @Test fun saveStills() {
        val arguments = InstrumentationRegistry.getArguments()
        assumeTrue(arguments.getString("t039Stills") == "true")
        val screen = arguments.getString("t039Screen") ?: "phone"
        val folder = File(rule.activity.filesDir, "t039").apply { mkdirs() }
        val tablet = rule.activity.resources.configuration.smallestScreenWidthDp >= 600
        val state = mutableStateOf<Pair<GameUiState, Boolean>?>(null)
        rule.activity.setContent {
            WithClassicRendererExperiment(rule.activity.intent) {
                SnakeMathTheme {
                    val (shown, mdas) = state.value ?: return@SnakeMathTheme
                    if (mdas) MdasGameScreen(shown, { fraction.floatValue }, {}, {}, {}, {}, {})
                    else ClassicGameScreen(shown, { fraction.floatValue }, {}, {}, {}, {}, {})
                }
            }
        }
        fun save(name: String) {
            Thread.sleep(150)
            val image = rule.captureWindow(rule.onRoot())
            File(folder, "$name-$screen.png").outputStream().use {
                assertTrue(image.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        }

        val classicConfig = if (tablet) ClassicConfig.tablet() else ClassicConfig.phone()
        val board = classicConfig.board
        var session = 10L

        /** Plays [path] from a three-cell start and leaves the board [at] that far into the next move. */
        fun classic(start: List<GridPoint>, path: String, apple: (Int) -> GridPoint, at: Float,
            grows: (Int) -> Boolean = { false }) {
            val moves = Moves(board, start)
            session++
            moves.history = RenderHistoryReducer.reset(session, board, start)
            fun present(step: Int, part: Float) {
                val classic = ClassicState(classicConfig, moves.cells, moves.heading, emptyList(), apple(step), 40,
                    ClassicStatus.RUNNING, moves.planned())
                rule.runOnIdle {
                    fraction.floatValue = part
                    state.value = GameUiState(session, classic, GamePhase.RUNNING, moves.history, false,
                        GameInterval(240, 0, 0L), true, best = 120) to false
                }
                rule.waitForIdle()
            }
            for ((step, letter) in path.withIndex()) {
                moves.heading = heading(letter)
                present(step, 0f)
                present(step, .6f)
                moves.move(grows(step))
            }
            present(path.length, 0f)
            var part = .2f
            while (part < at) { present(path.length, part); part += .2f }
            present(path.length, at)
        }

        fun row(y: Int, from: Int, length: Int) = (0 until length).map { GridPoint(from - it, y) }
        val far = GridPoint(board.columns - 3, 3)
        // A turning trail behind the snake, and one apple far off.
        classic(row(12, 4, 5), "RRRRUUULLUULL", { far }, .3f)
        save("classic")

        // Two cells before the apple, the mouth open.
        classic(row(8, 4, 5), "RR", { GridPoint(8, 8) }, .4f)
        save("mouth")
        // The apple going in.
        classic(row(8, 4, 5), "RRR", { GridPoint(8, 8) }, .4f)
        save("swallow")

        // The bump on its way down the body, with the next apple landed elsewhere.
        classic(row(8, 6, 7), "RRRRUUU", { if (it < 4) GridPoint(10, 8) else far }, .2f, grows = { it == 3 })
        save("bump")

        // Across the right edge: head on one side, tail and trail on the other.
        classic(row(5, board.columns - 6, 4), "RRRRRRRDD", { GridPoint(2, 6) }, .5f)
        save("edge")

        // A long snake, filling rows.
        val longRows = buildList {
            var x = 0
            var y = 2
            var direction = 1
            repeat(if (tablet) 80 else 48) {
                add(GridPoint(x, y))
                val next = x + direction
                if (next < 1 || next > board.columns - 2) { y += 1; direction = -direction } else x = next
            }
        }.asReversed()
        // Head first: the path runs from the tail at the top to the head below.
        var headHeading = Direction.entries.single { board.neighbor(longRows[1], it) == longRows[0] }
        run {
            val moves = Moves(board, longRows, headHeading)
            session++
            moves.history = RenderHistoryReducer.reset(session, board, longRows)
            val classic = ClassicState(classicConfig, longRows, headHeading, emptyList(),
                GridPoint(board.columns / 2, board.rows - 2), 450, ClassicStatus.RUNNING, moves.planned())
            rule.runOnIdle {
                fraction.floatValue = .4f
                state.value = GameUiState(session, classic, GamePhase.RUNNING, moves.history, false,
                    GameInterval(240, 0, 0L), true, best = 500) to false
            }
            rule.waitForIdle()
        }
        save("long")

        // Math Fruits with its three answers, one of them two cells ahead.
        val mdasConfig = if (tablet) MdasConfig.tablet(MdasDifficulty.HARD) else MdasConfig.phone(MdasDifficulty.HARD)
        val question = MathQuestion(MathExpression(listOf(6, 7), listOf(MathOperator.MULTIPLY)), 42, listOf(36, 42, 48))
        val answers = listOf(AnswerApple(36, GridPoint(5, 9)), AnswerApple(42, GridPoint(3, 3)),
            AnswerApple(48, GridPoint(board.columns - 3, 13)))
        run {
            val moves = Moves(board, row(12, 5, 6))
            session++
            moves.history = RenderHistoryReducer.reset(session, board, moves.cells)
            fun present(part: Float) {
                val mdas = MdasState(mdasConfig, moves.cells, moves.heading, emptyList(), question, 3, answers, 4, 7,
                    MdasStatus.RUNNING, moves.planned(), null)
                rule.runOnIdle {
                    fraction.floatValue = part
                    state.value = GameUiState(session, mdas, GamePhase.RUNNING, moves.history, false,
                        GameInterval(240, 0, 0L), true, best = 25) to true
                }
                rule.waitForIdle()
            }
            for (letter in "RRRRUUULL") {
                moves.heading = heading(letter)
                present(0f); present(.6f)
                moves.move()
            }
            present(0f); present(.3f); present(.6f)
        }
        save("mdas")
    }

    private fun heading(letter: Char) = when (letter) {
        'R' -> Direction.RIGHT
        'L' -> Direction.LEFT
        'U' -> Direction.UP
        else -> Direction.DOWN
    }
}
