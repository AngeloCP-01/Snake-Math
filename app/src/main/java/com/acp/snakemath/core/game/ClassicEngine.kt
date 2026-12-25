package com.acp.snakemath.core.game

import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.model.ClassicState
import com.acp.snakemath.core.model.ClassicStatus
import com.acp.snakemath.core.model.CoinField
import com.acp.snakemath.core.model.CoinValues
import com.acp.snakemath.core.model.CricketGroup
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.core.model.PlannedMove

/** Stateless Classic rules. The caller owns the snapshot, clock and random source. */
object ClassicEngine {
    fun turn(state: ClassicState, direction: Direction): ClassicState = when (state.status) {
        ClassicStatus.READY -> {
            if (direction == state.direction.opposite()) state
            else state.copy(status = ClassicStatus.RUNNING, plannedMove = plan(state, direction))
        }
        ClassicStatus.RUNNING -> {
            val turns = queueTurn(state.pendingTurns, checkNotNull(state.plannedMove).direction, direction)
            if (turns === state.pendingTurns) state else state.copy(pendingTurns = turns)
        }
        ClassicStatus.GAME_OVER, ClassicStatus.COMPLETED -> state
    }

    fun tick(state: ClassicState, chooseIndex: (Int) -> Int): ClassicState =
        tick(state, 0L, chooseIndex, { 0 }, { 0 })

    fun tick(
        state: ClassicState,
        activeMillis: Long,
        chooseApple: (Int) -> Int,
        chooseCricket: (Int) -> Int,
        chooseHop: (Int) -> Int,
        chooseCoin: (Int) -> Int = { 0 },
    ): ClassicState {
        if (state.status != ClassicStatus.RUNNING) return state
        val move = checkNotNull(state.plannedMove)
        // Decided before the coin's time runs out, so one caught at its last moment counts.
        val collectsCoin = move.destination == state.goldCoin?.cell
        if (move.hitsBody) return state.copy(
            direction = move.direction,
            pendingTurns = emptyList(),
            status = ClassicStatus.GAME_OVER,
            plannedMove = null,
            pendingGrowth = 0,
        )

        val snake = listOf(move.destination) + if (move.grows) state.snake else state.snake.dropLast(1)
        val score = state.score + when {
            move.collectsApple -> SCORE_PER_APPLE
            move.cricketId != null -> SCORE_PER_CRICKET
            else -> 0
        }
        val coins = state.coins + (if (move.collectsApple) CoinValues.APPLE else 0) +
            (if (collectsCoin) CoinValues.GOLD_COIN else 0)
        var coinField = if (collectsCoin) state.coinField?.copy(coin = null) else state.coinField
        // Completion precedes replacement selection and all other draws.
        if (snake.size == state.config.board.columns * state.config.board.rows) return state.copy(
            snake = snake,
            direction = move.direction,
            pendingTurns = emptyList(),
            apple = null,
            score = score,
            status = ClassicStatus.COMPLETED,
            plannedMove = null,
            cricketGroup = state.cricketGroup?.copy(crickets = emptyList(), expiresAtMillis = null),
            pendingGrowth = 0,
            coins = coins,
            coinField = coinField?.copy(coin = null),
        )

        val growth = state.pendingGrowth + when {
            move.collectsApple -> 1
            move.cricketId != null -> GROWTH_PER_CRICKET
            else -> 0
        }
        val board = state.config.board
        var coinCell = coinField?.coin?.cell
        val apple = if (move.collectsApple) {
            val clear = coinCell?.let { ClassicAppleSpawner.spawn(board, snake + it, chooseApple) }
            // With no other cell left the apple wins and the coin goes.
            clear ?: checkNotNull(ClassicAppleSpawner.spawn(board, snake, chooseApple)).also { apple ->
                if (apple == coinCell) {
                    coinField = coinField?.copy(coin = null)
                    coinCell = null
                }
            }
        } else checkNotNull(state.apple)
        val nextDirection = state.pendingTurns.firstOrNull() ?: move.direction
        val group = state.cricketGroup?.let { group ->
            val survivors = group.crickets.filterNot {
                it.id == move.cricketId || (move.collectsApple && apple in it.reservedCells)
            }
            val advanced = CricketRules.advanceHops(group.copy(crickets = survivors))
            val taken = coinCell?.let { snake + it } ?: snake
            val window = CricketRules.advanceWindow(advanced, activeMillis, board, taken, apple, chooseCricket)
            CricketRules.planHops(window, board, taken, apple, board.neighbor(snake.first(), nextDirection), chooseHop)
        }
        // After the crickets, so that the coin keeps off every cell they have reserved.
        coinField = coinField?.let { field ->
            val taken = snake.toMutableSet()
            taken.add(apple)
            taken.add(board.neighbor(snake.first(), nextDirection))
            group?.crickets?.forEach { taken.addAll(it.reservedCells) }
            GoldCoinRules.advanceWindow(field, activeMillis, board, taken, chooseCoin)
        }
        val moved = state.copy(
            snake = snake,
            direction = move.direction,
            apple = apple,
            score = score,
            cricketGroup = group,
            pendingGrowth = growth - if (move.grows) 1 else 0,
            coins = coins,
            coinField = coinField,
        )
        return moved.copy(
            pendingTurns = moved.pendingTurns.drop(1),
            plannedMove = plan(moved, nextDirection),
        )
    }

    private fun plan(state: ClassicState, direction: Direction): PlannedMove {
        val destination = state.config.board.neighbor(state.snake.first(), direction)
        val collectsApple = destination == state.apple
        val cricketId = state.cricketGroup?.crickets?.firstOrNull { it.catchCell == destination }?.id
        val grows = state.pendingGrowth > 0 || collectsApple || cricketId != null
        return PlannedMove(direction, destination, grows, hitsClassicBody(state.snake, destination, grows),
            collectsApple, cricketId)
    }

    fun create(config: ClassicConfig, chooseIndex: (Int) -> Int): ClassicState =
        create(config, enableCrickets = false, chooseIndex)

    fun create(config: ClassicConfig, enableCrickets: Boolean, enableGoldCoins: Boolean,
        chooseIndex: (Int) -> Int): ClassicState = create(config, enableCrickets, chooseIndex)
        .copy(coinField = if (enableGoldCoins) CoinField() else null)

    fun create(config: ClassicConfig, enableCrickets: Boolean, chooseIndex: (Int) -> Int): ClassicState = ClassicState(
        config = config,
        snake = config.initialSnake,
        direction = config.initialDirection,
        pendingTurns = emptyList(),
        apple = checkNotNull(ClassicAppleSpawner.spawn(config.board, config.initialSnake, chooseIndex)),
        score = 0,
        status = ClassicStatus.READY,
        plannedMove = null,
        cricketGroup = if (enableCrickets) CricketGroup() else null,
    )

    private const val SCORE_PER_APPLE = 10
    private const val SCORE_PER_CRICKET = 20
    private const val GROWTH_PER_CRICKET = 2
}

/** The current tail vacates only on a non-growing move. */
internal fun hitsClassicBody(snake: List<GridPoint>, destination: GridPoint, grows: Boolean): Boolean {
    val occupiedCount = snake.size - if (grows) 0 else 1
    return (0 until occupiedCount).any { snake[it] == destination }
}
