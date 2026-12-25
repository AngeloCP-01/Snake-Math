package com.acp.snakemath.core.ui.drawing

import android.graphics.Bitmap
import android.graphics.Color
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.*
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The gold coin on the board, under the renderer of ordinary play and under the reference one. */
class CoinBoardTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private val board = BoardSize(12, 16)
    private val cells = (4 downTo 2).map { GridPoint(it, 8) }
    private val pose = SnakeRenderPose(RenderHistoryReducer.reset(1, board, cells), Direction.RIGHT,
        PlannedMove(Direction.RIGHT, GridPoint(5, 8), false, false), false)
    private val coin = mutableStateOf<RenderCoin?>(null)
    private val fraction = mutableFloatStateOf(0f)
    private var records = 0
    private var hosted = 0

    /** A new board. A coin that is [there] from the start lies still, with its ring. */
    private fun host(ordinary: Boolean, there: RenderCoin?) {
        rule.runOnIdle {
            coin.value = there
            fraction.floatValue = 0f
        }
        records = 0
        val number = ++hosted
        rule.activity.setContent {
            val content: @Composable () -> Unit = {
                CompositionLocalProvider(LocalBoardEffects provides BoardEffects(onRecord = { records++ })) {
                    SnakeMathTheme {
                        GameBoard(pose, listOf(RenderApple(GridPoint(2, 2))), { fraction.floatValue },
                            Modifier.size(268.dp, 348.dp).testTag("coinBoard"), classicRunning = true,
                            coin = coin.value)
                    }
                }
            }
            key(number) {
                if (ordinary) WithClassicRendererExperiment(rule.activity.intent) { content() } else content()
            }
        }
        rule.waitForIdle()
    }

    private val full = RenderCoin(GridPoint(8, 11), millisLeft = 8_000, tickMillis = 240)

    private fun show(shown: RenderCoin?, at: Float = 0f) {
        rule.runOnIdle {
            coin.value = shown
            fraction.floatValue = at
        }
        rule.waitForIdle()
    }

    private fun capture(): Bitmap = rule.onNodeWithTag("coinBoard").captureToImage().asAndroidBitmap()

    /** 268 x 348 dp holds 20 dp cells, 14 dp in from the sides. */
    private fun Bitmap.gold(x: Double, y: Double): Boolean {
        val scale = width / 268.0
        val color = getPixel(((14 + x * 20) * scale).toInt(), ((14 + y * 20) * scale).toInt())
        return Color.red(color) > 215 && Color.green(color) > 175 && Color.blue(color) < 110
    }

    /** The coin lies in the cell at (8, 11). Its face, and its ring at the top right and at the left. */
    private fun Bitmap.face() = gold(8.53, 11.66)
    private fun Bitmap.ringTopRight() = gold(8.5 + .52 * .707, 11.5 - .52 * .707)
    private fun Bitmap.ringLeft() = gold(8.5 - .52, 11.5)

    @Test fun theCoinAndItsRingAreDrawnByBothRenderers() {
        for (ordinary in listOf(true, false)) {
            val name = if (ordinary) "ordinary" else "reference"
            host(ordinary, null)
            var seen = capture()
            assertEquals("$name: nothing there yet", listOf(false, false, false),
                listOf(seen.face(), seen.ringTopRight(), seen.ringLeft()))

            host(ordinary, full)
            seen = capture()
            assertEquals("$name: the coin's face", true, seen.face())

            show(null)
            seen = capture()
            assertEquals("$name: the coin is gone", false, seen.face())
        }
    }

    @Test fun theRingShowsTheTimeLeftAndTheGroundIsNotDrawnAgainForIt() {
        for (ordinary in listOf(true, false)) {
            val name = if (ordinary) "ordinary" else "reference"
            host(ordinary, full)
            var seen = capture()
            assertEquals("$name: a full ring", listOf(true, true), listOf(seen.ringTopRight(), seen.ringLeft()))
            val drawn = records
            for (step in 1..10) show(full, step / 10f)
            show(full.copy(millisLeft = 2_000))
            seen = capture()
            assertEquals("$name: a quarter of the ring", listOf(true, false),
                listOf(seen.ringTopRight(), seen.ringLeft()))
            assertEquals("$name: the ground layer was drawn again", drawn, records)
        }
    }
}
