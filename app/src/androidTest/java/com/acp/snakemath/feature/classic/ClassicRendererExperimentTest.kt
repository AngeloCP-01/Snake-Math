package com.acp.snakemath.feature.classic

import android.content.Intent
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.swipeDown
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.core.model.PlannedMove
import com.acp.snakemath.core.ui.drawing.ClassicRendererIdentityKey
import com.acp.snakemath.core.ui.drawing.GameBoard
import com.acp.snakemath.core.ui.drawing.LocalStaticBoardRecordObserver
import com.acp.snakemath.core.ui.drawing.LocalShadingDrawObserver
import com.acp.snakemath.core.ui.drawing.RenderApple
import com.acp.snakemath.core.ui.drawing.RenderHistoryReducer
import com.acp.snakemath.core.ui.drawing.SnakeRenderPose
import com.acp.snakemath.core.ui.drawing.ShadingParityProbe
import com.acp.snakemath.core.ui.drawing.RestoreGroup
import com.acp.snakemath.core.ui.drawing.LocalShadingParityProbe
import com.acp.snakemath.core.ui.drawing.WithClassicRendererExperiment
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import java.util.concurrent.atomic.AtomicInteger
import java.io.File
import org.junit.Assume.assumeTrue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ClassicRendererExperimentTest {
    @get:Rule val rule = createEmptyComposeRule()

    @Test fun launchSelectionIsScopedToTheActivityAndClassicBoard() {
        launch("flat_clipped", "test-launch").use {
            openClassic()
            board().assert(SemanticsMatcher.expectValue(ClassicRendererIdentityKey, "run=test-launch mode=flat_clipped"))
        }
        try {
            launch().use {
                openClassic()
                board().assert(SemanticsMatcher.expectValue(ClassicRendererIdentityKey, "run=- mode=reference"))
                // The real route continues to request animation frames after the first swipe.
                rule.mainClock.autoAdvance = false
                board().performTouchInput { swipeDown() }
                rule.mainClock.advanceTimeBy(32)
                rule.onNodeWithText("SWIPE TO MOVE").assertDoesNotExist()
            }
        } finally {
            rule.mainClock.autoAdvance = true
        }
        launch("missing-mode", "test-fallback").use {
            openClassic()
            board().assert(SemanticsMatcher.expectValue(ClassicRendererIdentityKey, "run=test-fallback mode=reference"))
        }
    }

    @Test fun nonreferenceModeRequiresAValidRunId() {
        for (runId in listOf(null, "invalid run")) {
            launch("flat_clipped", runId).use {
                openClassic()
                board().assert(SemanticsMatcher.expectValue(ClassicRendererIdentityKey, "run=- mode=reference"))
            }
        }
    }

    @Test fun visibleShadingRequiresAnExplicitValidClassicLaunch() {
        launch("visible_shading", "test-visible").use {
            openClassic()
            board().assert(SemanticsMatcher.expectValue(ClassicRendererIdentityKey, "run=test-visible mode=visible_shading"))
        }
        for ((mode, id) in listOf("visible_shading" to null, "visible_shading" to "invalid run", null to null)) {
            launch(mode, id).use {
                openClassic()
                board().assert(SemanticsMatcher.expectValue(ClassicRendererIdentityKey, "run=- mode=reference"))
            }
        }
    }

    @Test fun ordinaryClassicMeshLaunchSurvivesBackgroundResumeAndRestart() {
        assumeTrue(android.os.Build.VERSION.SDK_INT >= 29)
        launch("canvas_mesh", "T020-ordinary").use { scenario ->
            openClassic()
            val requested = SemanticsMatcher.expectValue(ClassicRendererIdentityKey, "run=T020-ordinary mode=canvas_mesh")
            board().assert(requested)
            try {
                rule.mainClock.autoAdvance = false
                board().performTouchInput { swipeDown() }
                rule.mainClock.advanceTimeBy(32)
                rule.onNodeWithText("SWIPE TO MOVE").assertDoesNotExist()
                scenario.moveToState(Lifecycle.State.CREATED)
                scenario.moveToState(Lifecycle.State.RESUMED)
                rule.mainClock.advanceTimeBy(32)
                rule.onNodeWithText("PAUSED").assertIsDisplayed()
                rule.onNodeWithText("RESUME").performClick()
                rule.mainClock.advanceTimeBy(32)
                board().assert(requested)
                scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
                rule.mainClock.advanceTimeBy(32)
                rule.onNodeWithText("RESTART").performClick()
                rule.mainClock.advanceTimeBy(32)
                rule.onNodeWithText("SWIPE TO MOVE").assertIsDisplayed()
                board().assert(requested)
            } finally {
                rule.mainClock.autoAdvance = true
            }
        }
    }

    @Test fun retainedBoardMatchesReferenceAndRecordsAgainAfterResize() {
        val mode = mutableStateOf("reference")
        val profile = BoardSize(12, 16)
        val pose = mutableStateOf(pose(profile, 8, null))
        val phase = mutableFloatStateOf(.35f)
        val width = mutableStateOf(268.dp)
        val records = AtomicInteger()
        val onRecord: () -> Unit = { records.incrementAndGet() }
        launch().use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    val selected = mode.value
                    key(selected) {
                        val intent = remember {
                            Intent().putExtra("smRendererMode", selected).putExtra("smRunId", "test-board-parity")
                        }
                        WithClassicRendererExperiment(intent) {
                            CompositionLocalProvider(LocalStaticBoardRecordObserver provides onRecord) {
                                SnakeMathTheme {
                                    GameBoard(pose.value, listOf(RenderApple(GridPoint(0, 8))), { phase.floatValue },
                                        Modifier.size(width.value, 348.dp), classicRunning = true)
                                }
                            }
                        }
                    }
                }
            }
            val poses = listOf(
                pose(profile, 8, null), pose(profile, 8, Direction.DOWN),
                pose(profile, 8, Direction.RIGHT), pose(profile, 15, Direction.DOWN),
            )
            for (fixedPose in poses) {
                rule.runOnIdle { mode.value = "reference"; pose.value = fixedPose }
                val reference = board().captureToImage().asAndroidBitmap()
                rule.runOnIdle { mode.value = "retained_board" }
                val retained = board().captureToImage().asAndroidBitmap()
                assertTrue("Retained board differs for $fixedPose", reference.sameAs(retained))
            }
            val beforeMovement = records.get()
            for (amount in listOf(.45f, .7f, .95f)) {
                rule.runOnIdle { phase.floatValue = amount; pose.value = pose(profile, 8, Direction.DOWN) }
                board().captureToImage()
            }
            assertEquals("Moving poses must reuse static commands", beforeMovement, records.get())
            rule.runOnIdle { width.value = 248.dp }
            val resized = board().captureToImage().asAndroidBitmap()
            assertEquals("Resize must re-record exactly once", beforeMovement + 1, records.get())
            rule.runOnIdle { mode.value = "reference" }
            assertTrue("Resized retained board differs", board().captureToImage().asAndroidBitmap().sameAs(resized))
        }
    }

    private fun pose(board: BoardSize, row: Int, planned: Direction?): SnakeRenderPose {
        val head = GridPoint(6, row)
        val cells = (0..2).map { GridPoint(6, Math.floorMod(row - it, board.rows)) }
        val move = planned?.let { PlannedMove(it, board.neighbor(head, it), false, false) }
        return SnakeRenderPose(RenderHistoryReducer.reset(1, board, cells), Direction.DOWN, move, false)
    }

    @Test fun visibleShadingMatchesReferenceAcrossSeams() {
        val profile = BoardSize(12, 16)
        val shortPoses = listOf(
            pose(profile, 8, null),
            pose(profile, 8, Direction.DOWN),
            pose(profile, 15, Direction.DOWN),
            pose(profile, 1, Direction.RIGHT),
            pose(profile, 8, Direction.DOWN).let { it.copy(plannedMove = it.plannedMove!!.copy(grows = true)) },
        )
        val fixture = ShadingBoard(shortPoses.first())
        launch().use {
            fixture.show(it)
            for (width in listOf(252.dp, 268.dp)) {
                for (fixedPose in shortPoses + densePoses()) {
                    for (phase in if (fixedPose.plannedMove == null) listOf(0f) else listOf(0f, .35f, .5f, 1f)) {
                        rule.runOnIdle {
                            fixture.update("reference", fixedPose, phase, width)
                        }
                        val reference = board().captureToImage().asAndroidBitmap()
                        rule.runOnIdle { fixture.mode.value = "visible_shading" }
                        board().assert(SemanticsMatcher.expectValue(ClassicRendererIdentityKey, "run=test-shading mode=visible_shading"))
                        val candidate = board().captureToImage().asAndroidBitmap()
                        assertTrue("Pixel mismatch at width=$width head=${fixedPose.history.headOrdinal} phase=$phase",
                            reference.sameAs(candidate))
                    }
                }
            }
        }
    }

    @Test fun fourCopyDownSkipsAtLeastOneGroup() {
        val straightDown = densePoses(all = true).filter {
            it.plannedMove?.direction == Direction.DOWN && it.committedHeading == Direction.DOWN
        }
        var lastCount: Triple<Int, Int, Int>? = null
        val fixture = ShadingBoard(straightDown.first()) { copies, fixed, moving ->
            lastCount = Triple(copies, fixed, moving)
        }
        var reduced = false
        launch().use {
            fixture.show(it)
            for (fixedPose in straightDown) {
                rule.runOnIdle { fixture.update("reference", fixedPose, .5f, 268.dp) }
                board().captureToImage()
                val reference = rule.runOnIdle { checkNotNull(lastCount) }
                if (reference.first != 4) continue
                assertEquals(Triple(4, 112, 112), reference)
                rule.runOnIdle { fixture.mode.value = "visible_shading" }
                board().captureToImage()
                val (copies, fixed, moving) = rule.runOnIdle { checkNotNull(lastCount) }
                assertEquals(4, copies)
                assertTrue(fixed in 0..112 && moving in 0..112 && fixed % 28 == 0 && moving % 28 == 0)
                if (fixed + moving < 224) {
                    println("Four-copy DOWN shading paths reference=224 candidate=${fixed + moving} fixed=$fixed moving=$moving")
                    reduced = true
                    break
                }
            }
        }
        assertTrue("No four-copy DOWN shading group was skipped", reduced)
    }

    @Test fun verifyCorrectedShadingParity() {
        val id = InstrumentationRegistry.getArguments().getString("parityRunId")
        assumeTrue(id != null)
        require(checkNotNull(id).matches(Regex("[A-Za-z0-9]{1,32}")))
        val dir = File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "t017/$id")
        require(dir.mkdirs()) { "Run ID already used or unavailable" }
        val evidence = ParityEvidence(dir)
        val comparison = Diagnostic(evidence, comparisonOnly = true)
        try {
            comparison.run()
        } finally {
            evidence.finish()
        }
        assertTrue("Comparison entered investigation: ${evidence.outcomes}", evidence.outcomes.isEmpty())
        assertEquals(emptyList<String>(), comparison.failures)
    }

    @Test fun diagnoseVisibleShadingParity() {
        val id = InstrumentationRegistry.getArguments().getString("parityRunId")
        assumeTrue(id != null)
        require(checkNotNull(id).matches(Regex("[A-Za-z0-9]{1,32}")))
        val dir = File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "t016/$id")
        require(dir.mkdirs()) { "Run ID already used or unavailable" }
        val evidence = ParityEvidence(dir)
        try {
            val diagnostic = Diagnostic(evidence)
            diagnostic.run()
            if (InstrumentationRegistry.getArguments().getString("parityPlumbing") == "true") {
                diagnostic.verifyPlumbing()
            }
        } finally {
            evidence.finish()
        }
        for (history in listOf("sequence", "isolated")) {
            for (order in listOf("RC", "CR")) {
                for (pair in 1..2) for (mode in order) {
                    val file = File(dir, "$history$order$pair$mode.png")
                    assertTrue("Missing target $file", file.length() > 0)
                }
            }
        }
        assertTrue(File(dir, "manifest.json").length() > 0)
    }

    private inner class Diagnostic(
        private val evidence: ParityEvidence,
        private val comparisonOnly: Boolean = false,
    ) {
        val failures = mutableListOf<String>()

        private fun compare(a: Sample, b: Sample, samePose: Boolean = true) {
            val equal = evidence.compare(a, b)
            if (comparisonOnly && (equal != samePose ||
                    (!samePose && !compareBoards(a.image, b.image).comparable))) {
                failures += "${a.name} / ${b.name}"
            }
        }

        private val probe = ShadingParityProbe()
        private val profile = BoardSize(12, 16)
        private val short = listOf(
            pose(profile, 8, null), pose(profile, 8, Direction.DOWN), pose(profile, 15, Direction.DOWN),
            pose(profile, 1, Direction.RIGHT),
            pose(profile, 8, Direction.DOWN).let { it.copy(plannedMove = it.plannedMove!!.copy(grows = true)) },
        )
        private val course = short + densePoses()
        private val target = course.single { it.history.headOrdinal == 50L }
        private lateinit var fixture: ShadingBoard
        private var previous: Map<Char, Sample> = emptyMap()

        private fun take(name: String, kind: Char, pose: SnakeRenderPose = target, phase: Float = 0f,
            width: Int = 268, restore: RestoreGroup? = null, prior: Sample? = previous[kind]): Sample {
            val mode = if (kind == 'R') "reference" else "visible_shading"
            check(!comparisonOnly || restore == null)
            val start = rule.runOnIdle {
                val index = probe.draws.size
                fixture.update(mode, pose, phase, width.dp)
                probe.request(name, restore)
                index
            }
            board().assert(SemanticsMatcher.expectValue(ClassicRendererIdentityKey, "run=test-shading mode=$mode"))
            val image = board().captureToImage().asAndroidBitmap()
            val draws = rule.runOnIdle { probe.draws.drop(start) }
            val sample = evidence.capture(name, mode, pose, phase, width, restore, image, draws, prior)
            if (comparisonOnly) {
                if (!sample.valid || sample.decisions.any { it.original != it.returned || it.original == 0 }) {
                    failures += "Invalid draw $name"
                }
                if (prior != null) {
                    val expected = if (kind == 'R') listOf(3, 3, 3, 3) else listOf(2, 2, 3, 3)
                    if (sample.decisions.map { it.original } != expected ||
                        previous.values.any { image.sameAs(it.image) }) failures += "Invalid target $name"
                }
            }
            return sample
        }

        private fun leadIn(order: String) {
            var index = 0
            for (width in listOf(252, 268)) for (fixed in course) {
                if (width == 268 && fixed == target) return
                for (phase in if (fixed.plannedMove == null) listOf(0f) else listOf(0f, .35f, .5f, 1f)) {
                    val name = "lead$order${++index}"
                    val r = take(name + "R", 'R', fixed, phase, width, prior = null)
                    val c = take(name + "C", 'C', fixed, phase, width, prior = null)
                    compare(r, c)
                    if (width == 268 && fixed.history.headOrdinal == 41L && phase == 1f)
                        previous = mapOf('R' to r, 'C' to c)
                }
            }
            error("No target")
        }

        fun run() {
            val h = target.history
            check(target.location(h.headOrdinal) == listOf(0, 14))
            check(target.plannedMove?.destination == GridPoint(0, 15))
            check(target.location(h.tailOrdinal) == listOf(3, 0))
            check(target.location(h.tailOrdinal + 1) == listOf(3, 15))
            check(ClassicRendererReplayCourse.TWO_AXIS_WRAP.apple == GridPoint(6, 8))
            for (history in listOf("sequence", "isolated")) {
                val refs = mutableListOf<Sample>()
                val candidates = mutableListOf<Sample>()
                var controlsValid = true
                for (order in listOf("RC", "CR")) {
                    launch().use {
                        val sequence = history == "sequence"
                        fixture = ShadingBoard(if (sequence) short.first() else target, probe, probe::observe)
                        if (!sequence && order == "CR") fixture.mode.value = "visible_shading"
                        fixture.show(it)
                        if (sequence) leadIn(order)
                        check(previous.size == 2)
                        controlsValid = controlsValid && previous.values.all { s -> s.valid }
                        for (pair in 1..2) {
                            val samples = order.associateWith { k -> take("$history$order$pair$k", k) }
                            val r = samples.getValue('R')
                            val c = samples.getValue('C')
                            compare(r, c)
                            for ((k, sample) in samples) {
                                val prior = previous.getValue(k)
                                compare(prior, sample, samePose = false)
                                val list = if (k == 'R') refs else candidates
                                if (list.isNotEmpty()) compare(list.first(), sample)
                                list += sample
                            }
                        }
                        if (!comparisonOnly && order == "CR") evidence.outcomes[history] =
                            investigate(history, refs, candidates, controlsValid)
                    }
                }
            }
        }

        private fun investigate(history: String, refs: List<Sample>, candidates: List<Sample>,
            controlsValid: Boolean): String {
            val ref = refs.first()
            val base = candidates.first()
            if (!controlsValid || (refs + candidates).any { !it.valid }) return "invalid association or control"
            if (refs.any { !it.image.sameAs(ref.image) } || candidates.any { !it.image.sameAs(base.image) })
                return "same-mode variation"
            if (candidates.any { !it.changedOnly(null, base) }) return "copy decisions varied"
            if (compareBoards(ref.image, base.image).equal) return "not reproduced"
            if (!stableDifference(refs.map { it.image }, candidates.map { it.image })) return "unsupported comparison"
            if (base.skipped().isEmpty()) return "no skipped group"
            val all = RestoreGroup(null, 3)
            val forced = take(history + "All", 'C', restore = all)
            if (!forced.changedOnly(all, base) || !evidence.compare(ref, forced)) return "force-all did not recover"
            val triggers = mutableListOf<String>()
            for ((index, group) in base.skipped().withIndex()) {
                val cycles = mutableListOf<Pair<android.graphics.Bitmap, android.graphics.Bitmap>>()
                for (cycle in 1..2) {
                    val name = "${history}Group${index}Cycle$cycle"
                    val on = take(name + "On", 'C', restore = group)
                    val off = take(name + "Off", 'C')
                    val recovered = evidence.compare(ref, on)
                    val reinstated = evidence.compare(base, off)
                    evidence.compare(ref, off)
                    if (!on.changedOnly(group, base) || !off.changedOnly(null, base) || !reinstated)
                        return "unstable restoration control"
                    if (!recovered) break
                    cycles += on.image to off.image
                }
                if (recoveredTwice(ref.image, base.image, cycles)) triggers += group.toString()
            }
            return if (triggers.isEmpty()) "no repeatable single restoration" else triggers.joinToString()
        }

        fun verifyPlumbing() {
            val poses = densePoses(all = true).filter {
                it.plannedMove?.direction == Direction.DOWN && it.committedHeading == Direction.DOWN
            }
            launch().use {
                fixture = ShadingBoard(poses.first(), probe, probe::observe)
                fixture.show(it)
                for ((i, fixed) in poses.withIndex()) {
                    val base = take("control$i", 'C', fixed, .5f, prior = null)
                    if (base.decisions.size != 4 || base.skipped().isEmpty()) continue
                    val group = base.skipped().first()
                    val on = take("restore", 'C', fixed, .5f, restore = group, prior = null)
                    val off = take("reinstate", 'C', fixed, .5f, prior = null)
                    evidence.compare(base, on)
                    evidence.compare(base, off)
                    check(on.changedOnly(group, base) && on.decisions != base.decisions && off.changedOnly(null, base))
                    evidence.outcomes["plumbing"] = "verified $group"
                    return
                }
                error("No four-copy skipped group")
            }
        }
    }

    @Test fun probeRecordsTheActualDraw() {
        val probe = ShadingParityProbe()
        val fixture = ShadingBoard(densePoses().first { it.history.headOrdinal == 50L }, probe, probe::observe)
        launch().use {
            fixture.show(it)
            board().captureToImage()
            rule.runOnIdle {
                assertTrue("Missing draw probe", probe.copies.isNotEmpty())
                assertTrue(probe.draws.last().countsMatch())
                assertEquals("run=test-shading mode=reference", probe.draws.last().identity)
            }
        }
    }

    private fun densePoses(all: Boolean = false): List<SnakeRenderPose> {
        val course = ClassicRendererReplayCourse.TWO_AXIS_WRAP
        val profile = course.config.board
        var history = RenderHistoryReducer.reset(1, profile, course.config.initialSnake)
        var head = course.config.initialSnake.first()
        var heading = course.config.initialDirection
        return buildList {
            repeat(course.minimumCommits * 2) { index ->
                val nextHeading = course.headingAt(index)
                val next = profile.neighbor(head, nextHeading)
                val move = PlannedMove(nextHeading, next, false, false)
                val tail = history.visits.first { it.ordinal == history.tailOrdinal }.point
                val nextTail = history.visits.first { it.ordinal == history.tailOrdinal + 1 }.point
                val tailCrossing = kotlin.math.floor(tail.x / profile.columns) != kotlin.math.floor(nextTail.x / profile.columns) ||
                    kotlin.math.floor(tail.y / profile.rows) != kotlin.math.floor(nextTail.y / profile.rows)
                if (all || (index < course.minimumCommits && (index == 1 || heading != nextHeading ||
                        tailCrossing || head.x + nextHeading.dx != next.x || head.y + nextHeading.dy != next.y))) {
                    add(SnakeRenderPose(history, heading, move, index == 0))
                }
                history = RenderHistoryReducer.commit(history, move)
                head = next
                heading = nextHeading
            }
        }
    }

    private inner class ShadingBoard(initial: SnakeRenderPose,
        private val probe: ShadingParityProbe? = null,
        private val observer: ((Int, Int, Int) -> Unit)? = null) {
        val mode = mutableStateOf("reference")
        private val pose = mutableStateOf(initial)
        private val phase = mutableFloatStateOf(0f)
        private val width = mutableStateOf(268.dp)

        fun update(selected: String, fixedPose: SnakeRenderPose, fraction: Float, boardWidth: androidx.compose.ui.unit.Dp) {
            mode.value = selected
            pose.value = fixedPose
            phase.floatValue = fraction
            width.value = boardWidth
        }

        fun show(scenario: ActivityScenario<MainActivity>) {
            scenario.onActivity { activity ->
                activity.setContent {
                    val selection = mode.value
                    val intent = remember(selection) {
                        Intent().putExtra("smRendererMode", selection).putExtra("smRunId", "test-shading")
                    }
                    WithClassicRendererExperiment(intent) {
                        CompositionLocalProvider(LocalShadingDrawObserver provides observer,
                            LocalShadingParityProbe provides probe) {
                            SnakeMathTheme {
                                // Deliberately overlap the head to compare the existing layer order.
                                val phaseProvider = probe?.phaseProvider(phase.floatValue) ?: { phase.floatValue }
                                GameBoard(pose.value, listOf(RenderApple(GridPoint(6, 8))), phaseProvider,
                                    Modifier.size(width.value, 348.dp), classicRunning = pose.value.plannedMove != null)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun launch(mode: String? = null, run: String? = null): ActivityScenario<MainActivity> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = Intent(context, MainActivity::class.java)
        if (mode != null) intent.putExtra("smRendererMode", mode)
        if (run != null) intent.putExtra("smRunId", run)
        return ActivityScenario.launch(intent)
    }

    private fun openClassic() {
        rule.onNodeWithText("PLAY").performClick()
        rule.onNodeWithText("CLASSIC").performClick()
        rule.onNodeWithText("SWIPE TO MOVE").assertIsDisplayed()
    }

    private fun board() = rule.onNodeWithContentDescription("Snake game board")
}
