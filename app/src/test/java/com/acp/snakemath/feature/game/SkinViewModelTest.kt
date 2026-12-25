package com.acp.snakemath.feature.game

import androidx.lifecycle.ViewModelStore
import com.acp.snakemath.core.model.*
import com.acp.snakemath.data.repository.CoinsState
import com.acp.snakemath.testutil.FakeCoinRepository
import com.acp.snakemath.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SkinViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val config = ClassicConfig(BoardSize(12, 16), (7 downTo 5).map { GridPoint(it, 8) }, Direction.RIGHT)

    private fun owner(coins: FakeCoinRepository?) = GameViewModel(config, { 0L }, { 0 },
        enableCrickets = false, chooseCricket = { 0 }, chooseHop = { 0 }, coins = coins)

    private fun wallet(skin: SnakeSkin) =
        CoinsState.Ready(10, setOf(skin), mapOf(ShopKind.SNAKE to skin))

    @Test fun aRoundTakesTheSnakeInUseWhenItOpensAndKeepsIt() = runTest {
        val coins = FakeCoinRepository(wallet(SnakeSkin.TIGER))
        val owner = owner(coins)
        val store = ViewModelStore().apply { put("game", owner) }
        runCurrent()
        assertEquals(SnakeSkin.TIGER, owner.uiState.value.skin)
        coins.state.value = wallet(SnakeSkin.CORAL); runCurrent()
        assertEquals(SnakeSkin.TIGER, owner.uiState.value.skin)
        owner.restart(owner.uiState.value.sessionId); runCurrent()
        assertEquals(SnakeSkin.TIGER, owner.uiState.value.skin)
        store.clear()
    }

    @Test fun aWalletReadAfterTheRoundOpenedStillGivesItsSnake() = runTest {
        val coins = FakeCoinRepository(CoinsState.Loading)
        val owner = owner(coins)
        val store = ViewModelStore().apply { put("game", owner) }
        runCurrent()
        assertEquals(SnakeSkin.LEAFY, owner.uiState.value.skin)
        coins.state.value = wallet(SnakeSkin.BERRY); runCurrent()
        assertEquals(SnakeSkin.BERRY, owner.uiState.value.skin)
        store.clear()
    }

    @Test fun aRoundWithoutAWalletIsLeafy() = runTest {
        assertEquals(SnakeSkin.LEAFY, owner(null).uiState.value.skin)
        assertEquals(BoardTheme.GRASS, owner(null).uiState.value.boardTheme)
    }

    private fun boardWallet(theme: BoardTheme) =
        CoinsState.Ready(10, setOf(theme), mapOf(ShopKind.BOARD to theme))

    @Test fun aRoundTakesTheBoardInUseWhenItOpensAndKeepsIt() = runTest {
        val coins = FakeCoinRepository(boardWallet(BoardTheme.NIGHT))
        val owner = owner(coins)
        val store = ViewModelStore().apply { put("game", owner) }
        runCurrent()
        assertEquals(BoardTheme.NIGHT, owner.uiState.value.boardTheme)
        coins.state.value = boardWallet(BoardTheme.CANDY); runCurrent()
        assertEquals(BoardTheme.NIGHT, owner.uiState.value.boardTheme)
        owner.restart(owner.uiState.value.sessionId); runCurrent()
        assertEquals(BoardTheme.NIGHT, owner.uiState.value.boardTheme)
        store.clear()
    }

    @Test fun aWalletReadAfterTheRoundOpenedStillGivesItsBoard() = runTest {
        val coins = FakeCoinRepository(CoinsState.Loading)
        val owner = owner(coins)
        val store = ViewModelStore().apply { put("game", owner) }
        runCurrent()
        assertEquals(BoardTheme.GRASS, owner.uiState.value.boardTheme)
        coins.state.value = boardWallet(BoardTheme.SNOW); runCurrent()
        assertEquals(BoardTheme.SNOW, owner.uiState.value.boardTheme)
        store.clear()
    }
}
