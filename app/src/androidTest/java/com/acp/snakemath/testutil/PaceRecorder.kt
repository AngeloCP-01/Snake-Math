package com.acp.snakemath.testutil

import android.os.SystemClock
import android.util.Log
import com.acp.snakemath.core.model.RoundState
import com.acp.snakemath.feature.game.GameViewModel
import com.acp.snakemath.feature.game.RoundRules

/** Times each move from a test, without timing code in the app. Main thread only. */
internal class PaceRecorder(private val rules: RoundRules) : RoundRules by rules {
    lateinit var owner: GameViewModel
    private val rows = mutableListOf<LongArray>()
    private var awaitingCommit = false

    /** Give this to the owner as its clock. The first reading after a tick is the commit time. */
    fun now(): Long = SystemClock.elapsedRealtime().also {
        if (awaitingCommit) { awaitingCommit = false; rows.last()[3] = it }
    }

    override fun tick(round: RoundState, activeMillis: Long): RoundState {
        val woke = SystemClock.elapsedRealtime()
        val interval = owner.uiState.value.interval
        val due = checkNotNull(interval.startedAtMillis) + interval.tickMillis - interval.elapsedMillis
        val after = rules.tick(round, activeMillis)
        rows += longArrayOf(due, woke, SystemClock.elapsedRealtime(), 0L)
        awaitingCommit = true
        return after
    }

    /** Call after play has ended, because logging takes time. */
    fun log(tag: String, until: Long) = rows.filter { it[3] in 1..until }.forEach { (due, woke, ticked, committed) ->
        Log.i(tag, "pace due=$due woke=$woke ticked=$ticked committed=$committed")
    }
}
