package com.acp.snakemath.core.ui.drawing

import android.os.Build
import android.os.Trace
import com.acp.snakemath.core.model.ClassicState
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.ui.theme.GameDrawingTokens
import com.acp.snakemath.feature.game.GamePhase
import com.acp.snakemath.feature.game.GameUiState

/** These hooks run on Main and use the renderer and owner's already-selected state. */
internal object ClassicTrace {
    private var lastCopies = -1
    private var swipeSequence = 0L
    private data class RecognizedSwipe(val order: Long, val session: Long, val direction: Direction, val tracing: Boolean)
    private var recognizedSwipe: RecognizedSwipe? = null
    internal var swipeOutcomeObserver: ((ClassicTraceFacts.SwipeOutcome) -> Unit)? = null

    fun swipe(runId: String?, session: Long, direction: Direction, callback: () -> Unit) {
        val tracing = runId != null && enabled()
        if (!tracing && swipeOutcomeObserver == null) {
            callback()
            return
        }
        val origin = RecognizedSwipe(++swipeSequence, session, direction, tracing)
        if (tracing) instant("SM.swipe i=${origin.order} s=$session d=$direction run=$runId")
        val previous = recognizedSwipe
        recognizedSwipe = origin
        try {
            callback()
        } finally {
            recognizedSwipe = previous
        }
    }

    fun swipeOutcome(before: GameUiState, direction: Direction, after: ClassicState?) {
        val origin = recognizedSwipe ?: return
        if (origin.session != before.sessionId || origin.direction != direction) return
        val fact = ClassicTraceFacts.swipeOutcome(before, direction, after)
        if (origin.tracing) instant(
            "SM.swipe.out i=${origin.order} s=${origin.session} h=${before.history.headOrdinal}" +
                " d=$direction n=${before.classic.snake.size} q=${fact.queueDepth}" +
                " o=${fact.outcome} p=${fact.affectedPlan ?: "-"}",
        )
        swipeOutcomeObserver?.invoke(fact)
    }

    fun paused(state: GameUiState) {
        if (enabled()) instant("SM.classic.pause s=${state.sessionId}")
    }

    fun plan(state: GameUiState) {
        if (!enabled()) return
        val facts = ClassicTraceFacts.plan(state) ?: return
        event("SM.classic.plan", "SM.plan.facts ${facts.fields()}")
    }

    fun commit(before: GameUiState, after: GameUiState) {
        if (!enabled()) return
        val facts = ClassicTraceFacts.commit(before, after)
        if (facts != null) {
            val plan = facts.plan
            event("SM.classic.commit",
                "SM.move.facts s=${plan.session} h=${plan.head} r=${facts.head} n=${facts.length}" +
                    " d=${plan.direction} t=${plan.turn.bit} w=${facts.headWrap.bit} tw=${facts.tailWrap.bit}" +
                    " x=${plan.destination.x} y=${plan.destination.y}")
        } else if (after.phase == GamePhase.GAME_OVER && before.classic.plannedMove?.hitsBody == true) {
            val plan = ClassicTraceFacts.plan(before) ?: return
            event("SM.classic.terminal", "SM.plan.facts ${plan.fields()}")
        }
    }

    inline fun draw(running: Boolean?, drawBoard: (Boolean) -> Unit) {
        if (running == null || !enabled()) {
            lastCopies = -1
            drawBoard(false)
            return
        }
        Trace.beginSection("SM.board.draw")
        try {
            drawBoard(true)
        } finally {
            Trace.endSection()
        }
    }

    inline fun <T> prepare(tracing: Boolean, work: () -> T): T {
        if (!tracing) return work()
        Trace.beginSection("SM.board.prepare")
        try {
            return work()
        } finally {
            Trace.endSection()
        }
    }

    fun pose(tracing: Boolean, pose: SnakeRenderPose, running: Boolean, copies: Int) {
        if (!tracing) return
        val history = pose.history
        val plan = pose.plannedMove
        val length = history.headOrdinal - history.tailOrdinal + 1
        instant("SM.board.pose s=${history.sessionId} h=${history.headOrdinal} n=$length" +
            " d=${plan?.direction ?: pose.committedHeading} t=${(plan != null && plan.direction != pose.committedHeading).bit}" +
            " e=${running.bit} c=$copies")
        if (Build.VERSION.SDK_INT >= 29 && lastCopies != copies) {
            Trace.setCounter("SM.board.copies", copies.toLong())
            lastCopies = copies
        }
    }

    fun shading(tracing: Boolean, options: ClassicRendererOptions, copies: Int, fixed: Int, moving: Int) {
        if (!tracing || (options.mode != "reference" && !options.cullShading)) return
        val attempted = copies * GameDrawingTokens.RIBBONS
        instant("SM.shading a=$attempted f=$fixed m=$moving fs=${attempted - fixed} ms=${attempted - moving}")
    }

    private fun enabled() = Build.VERSION.SDK_INT >= 29 && Trace.isEnabled()

    private fun event(name: String, payload: String) {
        Trace.beginSection(name)
        try {
            instant(payload)
        } finally {
            Trace.endSection()
        }
    }

    private fun instant(name: String) {
        Trace.beginSection(name)
        Trace.endSection()
    }

    private fun ClassicTraceFacts.Plan.fields() =
        "s=$session h=$head n=$length d=$direction t=${turn.bit} w=${headWrap.bit} x=${destination.x} y=${destination.y}"

    private val Boolean.bit get() = if (this) 1 else 0
}
