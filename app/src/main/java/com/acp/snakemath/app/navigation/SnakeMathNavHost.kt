package com.acp.snakemath.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavHostController
import androidx.navigation.NavBackStackEntry
import androidx.navigation.toRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.acp.snakemath.R
import com.acp.snakemath.core.ui.components.FoundationDestinationScreen
import com.acp.snakemath.core.ui.drawing.classicRendererSession
import com.acp.snakemath.feature.home.HomeScreen
import com.acp.snakemath.feature.home.HomeViewModel
import com.acp.snakemath.feature.modes.ModesScreen
import com.acp.snakemath.feature.modes.ModesViewModel
import com.acp.snakemath.MainApplication
import com.acp.snakemath.data.repository.BestScoreRepository
import androidx.compose.ui.platform.LocalContext
import com.acp.snakemath.feature.mdas.MdasGameRoute
import com.acp.snakemath.feature.difficulty.DifficultyScreen
import com.acp.snakemath.feature.difficulty.DifficultyUiState
import com.acp.snakemath.core.model.MdasDifficulty
import com.acp.snakemath.core.model.parseGameEntry
import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.model.GameMode
import com.acp.snakemath.core.model.MdasConfig
import com.acp.snakemath.feature.game.ClassicGameRoute
import com.acp.snakemath.feature.game.GameViewModel
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import android.os.SystemClock
import kotlin.random.Random

@Composable
fun SnakeMathNavHost(navController: NavHostController, modifier: Modifier = Modifier,
    bestScores: BestScoreRepository = applicationBestScores()) {
    NavHost(navController, startDestination = Home, modifier = modifier) {
        composable<Home> { entry ->
            val isCurrent = currentEntryGuard(navController, entry)
            val owner: HomeViewModel = viewModel(viewModelStoreOwner = entry,
                factory = viewModelFactory { initializer { HomeViewModel(bestScores) } })
            val state by owner.uiState.collectAsStateWithLifecycle()
            HomeScreen(state,
                onPlay = {
                    if (isCurrent()) {
                        navController.navigate(Modes) { launchSingleTop = true }
                    }
                },
                onSettings = {
                    if (isCurrent()) {
                        navController.navigate(Settings) { launchSingleTop = true }
                    }
                })
        }
        composable<Modes> { entry ->
            val isCurrent = currentEntryGuard(navController, entry)
            remember(entry) { entry.entryDifficulty() }
            val owner: ModesViewModel = viewModel(viewModelStoreOwner = entry,
                factory = viewModelFactory { initializer { ModesViewModel(bestScores) } })
            val state by owner.uiState.collectAsStateWithLifecycle()
            ModesScreen(state,
                onClassic = { if (isCurrent()) navController.navigate(Game("CLASSIC")) },
                onMdas = { if (isCurrent()) navController.navigate(Difficulty) },
                onBackHome = {
                    if (isCurrent()) {
                        navController.popBackStack<Home>(inclusive = false)
                    }
                })
        }
        composable<Difficulty> { entry ->
            val isCurrent = currentEntryGuard(navController, entry)
            val parent = remember(entry) {
                try { navController.getBackStackEntry<Modes>() }
                catch (_: IllegalArgumentException) { null }
            }
            if (parent == null) {
                LaunchedEffect(entry) { if (isCurrent()) navController.returnToModes() }
            } else {
                val difficulty = remember(parent) { parent.entryDifficulty() }
                val selected by difficulty.collectAsStateWithLifecycle()
                DifficultyScreen(DifficultyUiState(selected),
                    onDifficultySelected = { if (isCurrent()) parent.savedStateHandle[MDAS_ENTRY_DIFFICULTY] = it },
                    // Read the authoritative flow now, including selection in this same UI turn.
                    onPlay = { if (isCurrent()) navController.navigate(Game("MDAS", difficulty.value.name)) },
                    onBackToModes = { if (isCurrent()) navController.returnToModes() })
            }
        }
        composable<Game> { entry ->
            val isCurrent = currentEntryGuard(navController, entry)
            val route = entry.toRoute<Game>()
            val config = parseGameEntry(route.mode, route.difficulty)
            if (config == null) {
                LaunchedEffect(entry) {
                    if (isCurrent()) {
                        navController.returnToModes()
                    }
                }
            } else if (config.mode == GameMode.CLASSIC) {
                val configuration = LocalConfiguration.current
                val enableCrickets = classicRendererSession(true).runId == null
                val owner: GameViewModel = viewModel(viewModelStoreOwner = entry,
                    factory = viewModelFactory {
                        initializer {
                            val roundConfig = if (configuration.smallestScreenWidthDp >= 600) ClassicConfig.tablet()
                                else ClassicConfig.phone()
                            if (enableCrickets) {
                                val appleRandom = Random(Random.nextLong())
                                val cricketRandom = Random(Random.nextLong())
                                val hopRandom = Random(Random.nextLong())
                                val grassRandom = Random(Random.nextLong())
                                GameViewModel(roundConfig, SystemClock::elapsedRealtime, appleRandom::nextInt,
                                    enableCrickets = true, chooseCricket = cricketRandom::nextInt,
                                    chooseHop = hopRandom::nextInt, nextGrassSeed = grassRandom::nextLong,
                                    bestScores = bestScores)
                            } else {
                                GameViewModel(roundConfig, SystemClock::elapsedRealtime, { bound -> Random.nextInt(bound) })
                            }
                        }
                    })
                ClassicGameRoute(owner,
                    onHome = { navController.popBackStack<Home>(inclusive = false) }, isCurrent = isCurrent)
            } else {
                val configuration = LocalConfiguration.current
                val difficulty = checkNotNull(config.difficulty)
                // Renderer experiment launches keep their rounds out of the saved scores, as in Classic.
                val saveScores = classicRendererSession(true).runId == null
                val owner: GameViewModel = viewModel(viewModelStoreOwner = entry,
                    factory = viewModelFactory {
                        initializer {
                            val roundConfig = if (configuration.smallestScreenWidthDp >= 600) MdasConfig.tablet(difficulty)
                                else MdasConfig.phone(difficulty)
                            val mathRandom = Random(Random.nextLong())
                            val cellRandom = Random(Random.nextLong())
                            GameViewModel(roundConfig, SystemClock::elapsedRealtime, mathRandom::nextInt,
                                cellRandom::nextInt, bestScores = bestScores.takeIf { saveScores })
                        }
                    })
                MdasGameRoute(owner,
                    onHome = { navController.popBackStack<Home>(inclusive = false) }, isCurrent = isCurrent)
            }
        }
        composable<Settings> { entry ->
            val isCurrent = currentEntryGuard(navController, entry)
            FoundationDestinationScreen(stringResource(R.string.settings), stringResource(R.string.settings_unavailable),
                onBack = {
                    if (isCurrent()) {
                        navController.popBackStack<Home>(inclusive = false)
                    }
                })
        }
    }
}

@Composable
private fun applicationBestScores(): BestScoreRepository =
    (LocalContext.current.applicationContext as MainApplication).bestScores

private const val MDAS_ENTRY_DIFFICULTY = "mdas_entry_difficulty"

private fun NavBackStackEntry.entryDifficulty() =
    savedStateHandle.getStateFlow(MDAS_ENTRY_DIFFICULTY, MdasDifficulty.EASY)

private fun NavHostController.returnToModes() {
    if (!popBackStack<Modes>(inclusive = false)) {
        navigate(Modes) { popUpTo<Home> { inclusive = false }; launchSingleTop = true }
    }
}

/** Disposed compositions cannot issue actions, even if their entry is restored later. */
@Composable
private fun currentEntryGuard(controller: NavHostController, entry: NavBackStackEntry): () -> Boolean {
    val active = remember(entry) { booleanArrayOf(true) }
    DisposableEffect(entry) { onDispose { active[0] = false } }
    return { active[0] && controller.currentBackStackEntry === entry }
}
