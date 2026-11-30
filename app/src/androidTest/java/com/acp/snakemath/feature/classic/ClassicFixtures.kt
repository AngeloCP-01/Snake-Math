package com.acp.snakemath.feature.classic

import com.acp.snakemath.core.game.ClassicEngine
import com.acp.snakemath.core.model.*
import com.acp.snakemath.core.ui.drawing.RenderHistoryReducer
import com.acp.snakemath.feature.game.*

internal fun classicFixture(phase: GamePhase = GamePhase.READY,
    config: ClassicConfig = ClassicConfig.phone()): GameUiState {
    var classic = ClassicEngine.create(config) { 0 }
    var history = RenderHistoryReducer.reset(1, config.board, classic.snake)
    if (phase == GamePhase.GAME_OVER || phase == GamePhase.COMPLETED) {
        val fixtureConfig = if (phase == GamePhase.COMPLETED) {
            val snake = classicCycle(config.board).dropLast(1).asReversed()
            ClassicConfig(config.board,snake,directionBetween(config.board,snake[1],snake[0]))
        } else ClassicConfig(config.board, listOf(GridPoint(1,1), GridPoint(0,1), GridPoint(0,0),
            GridPoint(1,0), GridPoint(2,0), GridPoint(2,1)), Direction.RIGHT)
        classic = ClassicEngine.turn(ClassicEngine.create(fixtureConfig) { 0 },
            if (phase == GamePhase.COMPLETED) fixtureConfig.initialDirection else Direction.UP)
        history = RenderHistoryReducer.reset(1, fixtureConfig.board, classic.snake)
        history = RenderHistoryReducer.commit(history, classic.plannedMove!!)
        classic = ClassicEngine.tick(classic) { 0 }
    } else if (phase == GamePhase.RUNNING || phase == GamePhase.PAUSED) {
        classic = ClassicEngine.turn(classic,config.initialDirection)
    }
    return GameUiState(1, classic, phase, history, true, GameInterval(240, 0, null), true)
}
