package com.acp.snakemath.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavBackStackEntry
import androidx.navigation.toRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.acp.snakemath.feature.settings.CreditsScreen
import com.acp.snakemath.feature.settings.SettingsScreen
import com.acp.snakemath.feature.settings.SettingsViewModel
import com.acp.snakemath.core.ui.drawing.classicRendererSession
import com.acp.snakemath.feature.home.HomeScreen
import com.acp.snakemath.feature.home.HomeViewModel
import com.acp.snakemath.feature.modes.ModesScreen
import com.acp.snakemath.feature.modes.ModesViewModel
import com.acp.snakemath.MainApplication
import com.acp.snakemath.data.repository.BestScoreRepository
import com.acp.snakemath.data.repository.CoinRepository
import com.acp.snakemath.data.repository.SettingsRepository
import com.acp.snakemath.core.ui.components.LocalTapSound
import com.acp.snakemath.feature.game.GameDevices
import com.acp.snakemath.feature.game.GameFeedback
import com.acp.snakemath.feature.game.PauseAudio
import com.acp.snakemath.feature.game.RoundFeedbackViewModel
import com.acp.snakemath.feature.game.SoundsViewModel
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import com.acp.snakemath.core.model.SnakeSkin
import com.acp.snakemath.core.ui.drawing.SkinHeads
import com.acp.snakemath.data.repository.snake
import com.acp.snakemath.feature.shop.ShopScreen
import com.acp.snakemath.feature.shop.ShopViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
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
    bestScores: BestScoreRepository = applicationBestScores(),
    settings: SettingsRepository = applicationSettings(), devices: GameDevices = applicationDevices(),
    coins: CoinRepository = applicationCoins()) {
    // Renderer experiment launches stay silent and never open a sound device.
    val sounds: SoundsViewModel? = if (classicRendererSession(true).runId != null) null else
        viewModel<SoundsViewModel>(key = "sounds-${System.identityHashCode(devices)}",
            factory = viewModelFactory { initializer { SoundsViewModel(settings, devices.openSounds()) } })
    LaunchedEffect(sounds) {
        // Two frames on, the first screen has been drawn, so decoding the effects cannot hold it back.
        withFrameNanos {}
        withFrameNanos {}
        sounds?.load()
    }
    // The head of a bought snake takes a moment to colour, so it is made before a round asks for it.
    val resources = LocalResources.current
    LaunchedEffect(coins, resources) {
        coins.state.map { it.snake }.distinctUntilChanged().collect { skin ->
            if (skin != SnakeSkin.LEAFY) withContext(Dispatchers.Default) { SkinHeads.of(resources, skin) }
        }
    }
    val tap: () -> Unit = remember(sounds) { { sounds?.play(GameFeedback.TAP) } }
    CompositionLocalProvider(LocalTapSound provides tap) {
        NavHost(navController, startDestination = Home, modifier = modifier) {
            composable<Home> { entry ->
                val isCurrent = currentEntryGuard(navController, entry)
                val owner: HomeViewModel = viewModel(viewModelStoreOwner = entry,
                    factory = viewModelFactory { initializer { HomeViewModel(bestScores, coins) } })
                val state by owner.uiState.collectAsStateWithLifecycle()
                HomeScreen(state,
                    onPlay = {
                        if (isCurrent()) {
                            navController.navigate(Modes) { launchSingleTop = true }
                        }
                    },
                    onShop = {
                        if (isCurrent()) {
                            navController.navigate(Shop) { launchSingleTop = true }
                        }
                    },
                    onSettings = {
                        if (isCurrent()) {
                            navController.navigate(Settings) { launchSingleTop = true }
                        }
                    })
            }
            composable<Shop> { entry ->
                val isCurrent = currentEntryGuard(navController, entry)
                val owner: ShopViewModel = viewModel(viewModelStoreOwner = entry,
                    factory = viewModelFactory { initializer { ShopViewModel(coins, entry.savedStateHandle) } })
                val state by owner.uiState.collectAsStateWithLifecycle()
                ShopScreen(state,
                    onTab = { if (isCurrent()) owner.showTab(it) },
                    onShow = { if (isCurrent()) owner.show(it) },
                    onBuy = { if (isCurrent()) owner.buy(it) },
                    onUse = { if (isCurrent()) owner.use(it) },
                    onBackHome = { if (isCurrent()) navController.popBackStack<Home>(inclusive = false) })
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
                                    val coinRandom = Random(Random.nextLong())
                                    GameViewModel(roundConfig, SystemClock::elapsedRealtime, appleRandom::nextInt,
                                        enableCrickets = true, chooseCricket = cricketRandom::nextInt,
                                        chooseHop = hopRandom::nextInt,
                                        bestScores = bestScores, coins = coins, chooseCoin = coinRandom::nextInt)
                                } else {
                                    GameViewModel(roundConfig, SystemClock::elapsedRealtime, { bound -> Random.nextInt(bound) })
                                }
                            }
                        })
                    RoundFeedback(entry, owner, sounds, settings, devices)
                    ClassicGameRoute(owner,
                        onHome = { navController.popBackStack<Home>(inclusive = false) }, isCurrent = isCurrent,
                        audio = pauseAudio(entry, settings, devices, isCurrent))
                } else {
                    val configuration = LocalConfiguration.current
                    val difficulty = checkNotNull(config.difficulty)
                    // Renderer experiment launches keep their rounds out of the saved scores, as in Classic,
                    // and have no coins.
                    val saveScores = classicRendererSession(true).runId == null
                    val owner: GameViewModel = viewModel(viewModelStoreOwner = entry,
                        factory = viewModelFactory {
                            initializer {
                                val roundConfig = if (configuration.smallestScreenWidthDp >= 600) MdasConfig.tablet(difficulty)
                                    else MdasConfig.phone(difficulty)
                                val mathRandom = Random(Random.nextLong())
                                val cellRandom = Random(Random.nextLong())
                                val coinRandom = Random(Random.nextLong())
                                val chooseCoin: ((Int) -> Int)? = if (saveScores) coinRandom::nextInt else null
                                GameViewModel(roundConfig, SystemClock::elapsedRealtime, mathRandom::nextInt,
                                    cellRandom::nextInt, bestScores = bestScores.takeIf { saveScores },
                                    coins = coins.takeIf { saveScores }, chooseCoin = chooseCoin)
                            }
                        })
                    RoundFeedback(entry, owner, sounds, settings, devices)
                    MdasGameRoute(owner,
                        onHome = { navController.popBackStack<Home>(inclusive = false) }, isCurrent = isCurrent,
                        audio = pauseAudio(entry, settings, devices, isCurrent))
                }
            }
            composable<Settings> { entry ->
                val isCurrent = currentEntryGuard(navController, entry)
                val owner: SettingsViewModel = viewModel(viewModelStoreOwner = entry,
                    factory = viewModelFactory { initializer { SettingsViewModel(settings, devices.vibration) } })
                val state by owner.uiState.collectAsStateWithLifecycle()
                SettingsScreen(state,
                    onSound = { if (isCurrent()) owner.setSound(it) },
                    onMusic = { if (isCurrent()) owner.setMusic(it) },
                    onVibration = { if (isCurrent()) owner.setVibration(it) },
                    onCredits = { if (isCurrent()) navController.navigate(Credits) { launchSingleTop = true } },
                    onBackHome = {
                        if (isCurrent()) {
                            navController.popBackStack<Home>(inclusive = false)
                        }
                    })
            }
            composable<Credits> { entry ->
                val isCurrent = currentEntryGuard(navController, entry)
                CreditsScreen(onBack = { if (isCurrent()) navController.popBackStack<Settings>(inclusive = false) })
            }
        }
    }
}

/** Sound and vibration for one visit to a game, kept with its entry. None without [sounds]. */
@Composable
private fun RoundFeedback(entry: NavBackStackEntry, owner: GameViewModel, sounds: SoundsViewModel?,
    settings: SettingsRepository, devices: GameDevices) {
    if (sounds == null) return
    viewModel<RoundFeedbackViewModel>(viewModelStoreOwner = entry, factory = viewModelFactory {
        initializer {
            RoundFeedbackViewModel(owner.uiState, settings, sounds::play, devices.vibration, devices.openMusic)
        }
    })
}

/** The pause card's switches. They read and save the choices the same way as the Settings screen. */
@Composable
private fun pauseAudio(entry: NavBackStackEntry, settings: SettingsRepository, devices: GameDevices,
    isCurrent: () -> Boolean): PauseAudio {
    val owner: SettingsViewModel = viewModel(viewModelStoreOwner = entry,
        factory = viewModelFactory { initializer { SettingsViewModel(settings, devices.vibration) } })
    val state by owner.uiState.collectAsStateWithLifecycle()
    return PauseAudio(state.settings.sound, state.settings.music,
        onSound = { if (isCurrent()) owner.setSound(it) },
        onMusic = { if (isCurrent()) owner.setMusic(it) })
}

@Composable
private fun application(): MainApplication = LocalContext.current.applicationContext as MainApplication

@Composable
private fun applicationBestScores(): BestScoreRepository = application().bestScores

@Composable
private fun applicationCoins(): CoinRepository = application().coins

@Composable
private fun applicationSettings(): SettingsRepository = application().settings

@Composable
private fun applicationDevices(): GameDevices = application().devices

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
