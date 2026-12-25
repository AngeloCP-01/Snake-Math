package com.acp.snakemath.feature.shop

import androidx.lifecycle.SavedStateHandle
import com.acp.snakemath.core.model.BoardTheme
import com.acp.snakemath.core.model.ShopItem
import com.acp.snakemath.core.model.ShopKind
import com.acp.snakemath.core.model.SnakeSkin
import com.acp.snakemath.data.repository.CoinsState
import com.acp.snakemath.testutil.FakeCoinRepository
import com.acp.snakemath.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ShopViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private fun wallet(total: Int, vararg bought: ShopItem, inUse: List<ShopItem> = emptyList()) =
        CoinsState.Ready(total, bought.toSet(), inUse.associateBy { it.kind })

    private fun TestScope.shop(coins: FakeCoinRepository, saved: SavedStateHandle = SavedStateHandle()) =
        ShopViewModel(coins, saved).also { runCurrent() }

    private fun ShopViewModel.statuses() = uiState.value.cards.map { it.status }

    @Test fun theSnakesAndPricesAreTheDesigns() {
        assertEquals(listOf("leafy" to 0, "berry" to 100, "tiger" to 150, "lolly" to 200, "coral" to 300,
            "galaxy" to 400), SnakeSkin.entries.map { it.id to it.price })
    }

    @Test fun theBoardsAndPricesAreTheDesigns() {
        assertEquals(listOf("grass" to 0, "snow" to 100, "desert" to 150, "night" to 200, "candy" to 250,
            "stone" to 300), BoardTheme.entries.map { it.id to it.price })
        assertEquals(BoardTheme.entries, ShopKind.BOARD.items)
    }

    @Test fun itOpensOnTheSnakeInUse() = runTest {
        val owner = shop(FakeCoinRepository(wallet(240, SnakeSkin.BERRY, inUse = listOf(SnakeSkin.BERRY))))
        val state = owner.uiState.value
        assertEquals(ShopKind.SNAKE, state.tab)
        assertEquals(SnakeSkin.BERRY, state.selected)
        assertEquals(SnakeSkin.BERRY, state.skin)
        assertEquals(BoardTheme.GRASS, state.board)
        assertEquals(240, state.coins)
        assertEquals(ShopAction.InUse, state.action)
        assertEquals(SnakeSkin.entries, state.cards.map { it.item })
        assertEquals(listOf(ShopStatus.Owned, ShopStatus.InUse, ShopStatus.Price(150), ShopStatus.Price(200),
            ShopStatus.Price(300), ShopStatus.Price(400)), owner.statuses())
    }

    @Test fun aTapOnlyShowsTheSnake() = runTest {
        val coins = FakeCoinRepository(wallet(240))
        val owner = shop(coins)
        owner.show(SnakeSkin.TIGER); runCurrent()
        assertEquals(SnakeSkin.TIGER, owner.uiState.value.selected)
        assertEquals(ShopAction.Buy(150), owner.uiState.value.action)
        owner.show(SnakeSkin.GALAXY); runCurrent()
        assertEquals(ShopAction.Missing(160), owner.uiState.value.action)
        assertEquals(emptyList<Any>(), coins.boughtAsked)
        assertEquals(emptyList<Any>(), coins.used)
    }

    @Test fun buyingThenUsingChangesTheButton() = runTest {
        val coins = FakeCoinRepository(wallet(240))
        val owner = shop(coins)
        owner.show(SnakeSkin.TIGER); runCurrent()
        owner.buy(SnakeSkin.TIGER); runCurrent()
        assertEquals(90, owner.uiState.value.coins)
        assertEquals(ShopAction.Use, owner.uiState.value.action)
        assertEquals(ShopStatus.Owned, owner.statuses()[2])
        assertEquals(ShopStatus.InUse, owner.statuses()[0])
        owner.use(SnakeSkin.TIGER); runCurrent()
        assertEquals(ShopAction.InUse, owner.uiState.value.action)
        assertEquals(ShopStatus.InUse, owner.statuses()[2])
        assertEquals(ShopStatus.Owned, owner.statuses()[0])
    }

    @Test fun theBoardsTabOpensOnTheBoardInUseWithTheSnakeInUse() = runTest {
        val owner = shop(FakeCoinRepository(wallet(90, SnakeSkin.BERRY, BoardTheme.SNOW,
            inUse = listOf(SnakeSkin.BERRY, BoardTheme.SNOW))))
        owner.showTab(ShopKind.BOARD); runCurrent()
        val state = owner.uiState.value
        assertEquals(ShopKind.BOARD, state.tab)
        assertEquals(BoardTheme.SNOW, state.selected)
        assertEquals(BoardTheme.SNOW, state.board)
        assertEquals(SnakeSkin.BERRY, state.skin)
        assertEquals(BoardTheme.entries, state.cards.map { it.item })
        assertEquals(listOf(ShopStatus.Owned, ShopStatus.InUse, ShopStatus.Price(150), ShopStatus.Price(200),
            ShopStatus.Price(250), ShopStatus.Price(300)), owner.statuses())
        assertEquals(ShopAction.InUse, state.action)
    }

    @Test fun boardsAreBoughtAndUsedByTheSameRules() = runTest {
        val coins = FakeCoinRepository(wallet(160))
        val owner = shop(coins)
        owner.showTab(ShopKind.BOARD)
        owner.show(BoardTheme.NIGHT); runCurrent()
        assertEquals(ShopAction.Missing(40), owner.uiState.value.action)
        owner.show(BoardTheme.DESERT); runCurrent()
        assertEquals(ShopAction.Buy(150), owner.uiState.value.action)
        assertEquals(emptyList<Any>(), coins.boughtAsked)
        owner.buy(BoardTheme.DESERT); runCurrent()
        assertEquals(10, owner.uiState.value.coins)
        assertEquals(ShopAction.Use, owner.uiState.value.action)
        owner.use(BoardTheme.DESERT); runCurrent()
        assertEquals(ShopAction.InUse, owner.uiState.value.action)
        assertEquals(ShopStatus.Owned, owner.statuses()[0])
        assertEquals(listOf(BoardTheme.DESERT), coins.used)
    }

    /** On SNAKES the preview is the snake last tapped on the board in use, and the other way round. */
    @Test fun thePreviewMixesTheShownThingWithTheOneInUse() = runTest {
        val owner = shop(FakeCoinRepository(wallet(900, SnakeSkin.BERRY, BoardTheme.STONE,
            inUse = listOf(SnakeSkin.BERRY, BoardTheme.STONE))))
        fun preview() = owner.uiState.value.skin to owner.uiState.value.board
        owner.show(SnakeSkin.TIGER); runCurrent()
        assertEquals(SnakeSkin.TIGER to BoardTheme.STONE, preview())
        owner.showTab(ShopKind.BOARD); runCurrent()
        assertEquals(SnakeSkin.BERRY to BoardTheme.STONE, preview())
        owner.show(BoardTheme.SNOW); runCurrent()
        assertEquals(SnakeSkin.BERRY to BoardTheme.SNOW, preview())
        owner.showTab(ShopKind.SNAKE); runCurrent()
        assertEquals(SnakeSkin.TIGER to BoardTheme.STONE, preview())
        assertEquals(SnakeSkin.TIGER, owner.uiState.value.selected)
        owner.showTab(ShopKind.BOARD); runCurrent()
        assertEquals(BoardTheme.SNOW, owner.uiState.value.selected)
    }

    @Test fun exactlyEnoughCoinsBuys() = runTest {
        val owner = shop(FakeCoinRepository(wallet(150)))
        owner.show(SnakeSkin.TIGER); runCurrent()
        assertEquals(ShopAction.Buy(150), owner.uiState.value.action)
    }

    @Test fun unknownCoinsShowNoCountAndSellNothing() = runTest {
        for (state in listOf(CoinsState.Loading, CoinsState.Unavailable)) {
            val owner = shop(FakeCoinRepository(state))
            owner.show(SnakeSkin.BERRY); runCurrent()
            assertEquals(null, owner.uiState.value.coins)
            assertEquals(state == CoinsState.Loading, owner.uiState.value.coinsLoading)
            assertEquals(ShopAction.Locked(100), owner.uiState.value.action)
        }
    }

    @Test fun theTabAndBothSelectionsAreKeptAndWhatIsInUseArrivesLate() = runTest {
        val coins = FakeCoinRepository(CoinsState.Loading)
        val saved = SavedStateHandle()
        val owner = shop(coins, saved)
        assertEquals(SnakeSkin.LEAFY, owner.uiState.value.selected)
        coins.state.value = wallet(10, SnakeSkin.CORAL, BoardTheme.CANDY,
            inUse = listOf(SnakeSkin.CORAL, BoardTheme.CANDY))
        runCurrent()
        assertEquals(SnakeSkin.CORAL, owner.uiState.value.selected)
        assertEquals(BoardTheme.CANDY, owner.uiState.value.board)
        owner.show(SnakeSkin.LOLLY)
        owner.showTab(ShopKind.BOARD)
        owner.show(BoardTheme.NIGHT); runCurrent()
        // As after the screen is made again from its saved state.
        val again = shop(coins, saved)
        assertEquals(ShopKind.BOARD, again.uiState.value.tab)
        assertEquals(BoardTheme.NIGHT, again.uiState.value.selected)
        again.showTab(ShopKind.SNAKE); runCurrent()
        assertEquals(SnakeSkin.LOLLY, again.uiState.value.selected)
    }
}
