package com.acp.snakemath.feature.game

import com.acp.snakemath.core.game.ClassicEngine
import com.acp.snakemath.core.game.MdasEngine
import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.model.ClassicState
import com.acp.snakemath.core.model.ClassicStatus
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GameMode
import com.acp.snakemath.core.model.MdasConfig
import com.acp.snakemath.core.model.MdasState
import com.acp.snakemath.core.model.MdasStatus
import com.acp.snakemath.core.model.RoundState

/** One mode's engine, with its configuration and random sources. The owner keeps time and pause. */
internal interface RoundRules {
    val mode: GameMode
    fun create(): RoundState
    /** Returns the same instance when the turn is rejected. */
    fun turn(round: RoundState, direction: Direction): RoundState
    fun tick(round: RoundState, activeMillis: Long): RoundState
    fun grassSeed(): Long? = null
}

internal class ClassicRules(
    private val config: ClassicConfig,
    private val chooseIndex: (Int) -> Int,
    private val enableCrickets: Boolean = false,
    private val chooseCricket: (Int) -> Int = { 0 },
    private val chooseHop: (Int) -> Int = { 0 },
    private val nextGrassSeed: () -> Long = { 0L },
) : RoundRules {
    override val mode = GameMode.CLASSIC
    override fun create(): RoundState = ClassicEngine.create(config, enableCrickets, chooseIndex)
    override fun turn(round: RoundState, direction: Direction): RoundState =
        ClassicEngine.turn(round as ClassicState, direction)
    override fun tick(round: RoundState, activeMillis: Long): RoundState {
        val state = round as ClassicState
        return if (enableCrickets) ClassicEngine.tick(state, activeMillis, chooseIndex, chooseCricket, chooseHop)
            else ClassicEngine.tick(state, chooseIndex)
    }
    override fun grassSeed(): Long? = if (enableCrickets) nextGrassSeed() else null
}

internal class MdasRules(
    private val config: MdasConfig,
    private val chooseMath: (Int) -> Int,
    private val chooseCell: (Int) -> Int,
) : RoundRules {
    override val mode = GameMode.MDAS
    override fun create(): RoundState = MdasEngine.create(config, chooseMath, chooseCell)
    override fun turn(round: RoundState, direction: Direction): RoundState =
        MdasEngine.turn(round as MdasState, direction)
    override fun tick(round: RoundState, activeMillis: Long): RoundState =
        MdasEngine.tick(round as MdasState, chooseMath, chooseCell)
}

/** READY, RUNNING, GAME_OVER or COMPLETED. Never PAUSED, which belongs to the owner. */
internal fun RoundState.phase(): GamePhase = when (this) {
    is ClassicState -> when (status) {
        ClassicStatus.READY -> GamePhase.READY
        ClassicStatus.RUNNING -> GamePhase.RUNNING
        ClassicStatus.GAME_OVER -> GamePhase.GAME_OVER
        ClassicStatus.COMPLETED -> GamePhase.COMPLETED
    }
    is MdasState -> when (status) {
        MdasStatus.READY -> GamePhase.READY
        MdasStatus.RUNNING -> GamePhase.RUNNING
        MdasStatus.GAME_OVER -> GamePhase.GAME_OVER
    }
}
