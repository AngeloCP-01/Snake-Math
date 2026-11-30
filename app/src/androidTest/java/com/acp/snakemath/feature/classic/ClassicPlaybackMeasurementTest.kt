package com.acp.snakemath.feature.classic

import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.*
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.game.*
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Opt-in evidence fixture: production owner/renderer at 240 ms, deterministic safe steering. */
class ClassicPlaybackMeasurementTest {
    @Test fun productionPlaybackFixture() {
        val arguments = InstrumentationRegistry.getArguments()
        assumeTrue("Opt-in measurement, not a normal regression",arguments.getString("measure") == "true")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
        lateinit var activity: MainActivity
        scenario.onActivity { activity = it }
        val board = if (activity.resources.configuration.smallestScreenWidthDp >= 600) BoardSize(20,16) else BoardSize(12,16)
        val cycle = classicCycle(board)
        val length = if (arguments.getString("length") == "long") cycle.size / 2 else 6
        val snake = cycle.take(length).asReversed()
        val config = ClassicConfig(board,snake,directionBetween(board,snake[1],snake[0]))
        val random = Random(9)
        val playbackStarted = CountDownLatch(1)
        lateinit var vm: GameViewModel
        scenario.onActivity {
            vm = GameViewModel(config,SystemClock::elapsedRealtime,{ random.nextInt(it) })
            activity.viewModelStore.put("measurement",vm)
            activity.setContent {
                SnakeMathTheme {
                    ClassicGameRoute(vm,{}, { true })
                    LaunchedEffect(vm) {
                        vm.uiState.collect { state ->
                            if (state.phase == GamePhase.READY && state.foregroundEligible) {
                                vm.turn(directionBetween(board,snake[0],cycle[length]),state.sessionId)
                            }
                            if (state.phase == GamePhase.RUNNING) {
                                playbackStarted.countDown()
                                val destination = state.classic.plannedMove!!.destination
                                val next = cycle[(cycle.indexOf(destination) + 1) % cycle.size]
                                vm.turn(directionBetween(board,destination,next),state.sessionId)
                            }
                        }
                    }
                }
            }
        }
        // Wait for the actual route attachment, not merely an idle message queue:
        // setContent can return before its lifecycle effect has been composed.
        assertTrue("Route did not start foreground playback",playbackStarted.await(30,TimeUnit.SECONDS))
        // No Compose test rule/clock: Android's real frame clock and production owner drive playback.
        val started = SystemClock.elapsedRealtime()
        val output = File(activity.filesDir,"t009").apply { mkdirs() }
        File(output,"measurement-start.json").writeText("""{"runId":"${arguments.getString("runId")}","startedAtMillis":$started,"initialLength":$length}""")
        Thread.sleep(60_000)
        // onActivity first waits for UI idle; continuous drawing can starve that
        // wait on a slow emulator. Pause directly on Main before waiting for idle.
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            vm.pause(vm.uiState.value.sessionId)
        }
        val state = vm.uiState.value
        assertEquals(GamePhase.PAUSED,state.phase)
        assertEquals(ClassicStatus.RUNNING,state.classic.status)
        assertTrue(state.history.headOrdinal > length + 30)
        File(output,"measurement.json").writeText("""{"initialLength":$length,"finalLength":${state.classic.snake.size},"columns":${board.columns},"rows":16,"tickMillis":240,"elapsedMillis":${SystemClock.elapsedRealtime()-started},"committedMoves":${state.history.headOrdinal - length + 1}}""")
        File(output,"measurement.png").outputStream().use { stream ->
            InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
                .compress(android.graphics.Bitmap.CompressFormat.PNG,100,stream)
        }
        }
    }
}

internal fun classicCycle(board: BoardSize): List<GridPoint> = buildList {
    add(GridPoint(0,0))
    for (x in 1 until board.columns) add(GridPoint(x,0))
    for (y in 1 until board.rows) {
        val xs = if (y % 2 == 1) (board.columns-1 downTo 1) else (1 until board.columns)
        for (x in xs) add(GridPoint(x,y))
    }
    add(GridPoint(0,board.rows-1))
    for (y in board.rows-2 downTo 1) add(GridPoint(0,y))
}

internal fun directionBetween(board: BoardSize, from: GridPoint, to: GridPoint) =
    Direction.entries.single { board.neighbor(from,it) == to }
