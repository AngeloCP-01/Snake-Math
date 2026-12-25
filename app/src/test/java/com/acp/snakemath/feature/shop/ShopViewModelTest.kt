package com.acp.snakemath.feature.shop

import androidx.lifecycle.SavedStateHandle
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

    private fun wallet(total: Int, vararg bought: SnakeSkin, inUse: SnakeSkin? = null) =
        CoinsState.Ready(total, bought.toSet(), inUse?.let { mapOf(ShopKind.SNAKE to it) } ?: emptyMap())

    private fun TestScope.shop(coins: FakeCoinRepository, saved: SavedStateHandle = SavedStateHandle()) =
        ShopViewModel(coins, saved).also { runCurrent() }

    private fun ShopViewModel.statuses() = uiState.value.cards.map { it.status }

    @Test fun theSnakesAndPricesAreTheDesigns() {
        assertEquals(listOf("leafy" to 0, "berry" to 100, "tiger" to 150, "lolly" to 200, "coral" to 300,
            "galaxy" to 400), SnakeSkin.entries.map { it.id to it.price })
    }

    @Test fun itOpensOnTheSnakeInUse() = runTest {
        val owner = shop(FakeCoinRepository(wallet(240, SnakeSkin.BERRY, inUse = SnakeSkin.BERRY)))
        val state = owner.uiState.value
        assertEquals(SnakeSkin.BERRY, state.selected)
        assertEquals(240, state.coins)
        assertEquals(ShopAction.InUse, state.action)
        assertEquals(SnakeSkin.entries, state.cards.map { it.skin })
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

    @Test fun theSelectionIsKeptAndTheSnakeInUseArrivesLate() = runTest {
        val coins = FakeCoinRepository(CoinsState.Loading)
        val saved = SavedStateHandle()
        val owner = shop(coins, saved)
        assertEquals(SnakeSkin.LEAFY, owner.uiState.value.selected)
        coins.state.value = wallet(10, SnakeSkin.CORAL, inUse = SnakeSkin.CORAL); runCurrent()
        assertEquals(SnakeSkin.CORAL, owner.uiState.value.selected)
        owner.show(SnakeSkin.LOLLY); runCurrent()
        // As after the screen is made again from its saved state.
        assertEquals(SnakeSkin.LOLLY, shop(coins, saved).uiState.value.selected)
    }
}
