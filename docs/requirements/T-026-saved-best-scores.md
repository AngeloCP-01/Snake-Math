# T-026 Save best scores

**Owner:** Dev with Claude · **Created:** 2026-12-23 · **Source:** [P-026](P-026-saved-best-scores.md), tracker M4.6 · [DD-043](../decisions/DD-043-save-best-during-play.md) · [DD-044](../decisions/DD-044-best-score-repository.md) · [DD-045](../decisions/DD-045-datastore-version.md)

**Approval:** agreed on 2026-12-23 by Dev in advance, not yet read by Dev. The controlling session reviews this plan before implementation, then reviews and tests the result and writes the worklog.

**Status:** Done on 2026-12-23. [Worklog](../worklog/T-026-2026-12-23.md)

**Complexity:** Tasks 1 and 3 are complex (concurrent writes, game loop owner). Task 2 is simple.

**Execution profile:** One subagent per task, in order, using the local Superpowers 7.1.0 skills `executing-plans`, `test-driven-development` and `verification-before-completion`. Recommended: Sonnet at high effort to implement, Opus at high effort to review. Record the actual models in the worklog.

**Goal:** Best scores survive closing the app and appear on Home, Modes, the Classic header and Classic results.

**Architecture:** `MainApplication` owns one repository backed by one DataStore file. The repository keeps the scores in memory as a `StateFlow` and writes in the background. ViewModels turn that state into screen state. The game engine is untouched.

## Requirement

A player's best Classic score is saved while they play and shown wherever the app has a best-score slot. A best MDAS score has its own stored value and slot, ready for MDAS play.

## Global Constraints

- Agents do not commit, stage, push, stash or switch branches. Use the branch the controller has checked out.
- Leave `skills-lock.json` alone. Do not edit the PRD, `AGENTS.md` or the tracker.
- Use only `emulator-5554`. Never wipe, restart or start an emulator. One agent uses it at a time.
- Gameplay stays unchanged: rules, scoring, 240 ms moves, crickets, pause, resume, restart. Do not edit `core/game` or `core/ui/drawing`.
- `minSdk` stays 23. The only new library is `androidx.datastore:datastore-preferences:1.2.1`. The only version change is `coroutines` to `1.9.0`. No dependency-injection library.
- Screens and ViewModels never see DataStore types. No disk work on the main thread or in the tick or frame loop.
- Keep screen styling, sizes and colors. New text goes in `strings.xml`.
- Tests never write to the app's real score file. Use a temporary file or a fake.
- Record exact failures. [ISS-024](../issues/ISS-024-tablet-visible-shading-pixel-parity.md) is a known tablet-only failure.

## Review Focus

- A score earned before the file has loaded must be kept and must not hide a higher stored score. (Task 1)
- A failed read must never lead to overwriting the stored score with a lower one. (Task 1)
- A best score that loads in the middle of a move must not disturb that move. (Task 3)
- Four-digit scores must fit at large text sizes. (Tasks 2 and 3)
- Returning Home after a record round must show the new best at once. (Task 3)

## Steps

Paths use `<main>`, `<test>` and `<androidTest>` for `app/src/<source set>/java/com/acp/snakemath`. Run commands in PowerShell from the repository root. The first Gradle run needs the network to download DataStore, so do not pass `--offline`.

### Task 1: Store and repository

Delivers tested storage. Nothing in the app uses it yet.

**Files:**
- Modify: `gradle/libs.versions.toml`, `app/build.gradle.kts`
- Create: `<main>/core/model/BestScores.kt`
- Create: `<main>/data/preferences/BestScoreStore.kt`
- Create: `<main>/data/repository/BestScoreRepository.kt`, `<main>/data/repository/PreferencesBestScoreRepository.kt`
- Test: `<test>/data/preferences/BestScoreStoreTest.kt`, `<test>/data/repository/PreferencesBestScoreRepositoryTest.kt`
- Test: `<androidTest>/data/preferences/BestScoreStoreDeviceTest.kt`

**Interfaces:**
- Consumes: `GameMode { CLASSIC, MDAS }` from `core/model`.
- Produces:

```kotlin
// core/model/BestScores.kt
data class BestScores(val classic: Int = 0, val mdas: Int = 0) {
    fun raised(mode: GameMode, score: Int): BestScores   // never lowers a value
    fun raisedTo(other: BestScores): BestScores          // the higher value for each mode
}

// data/preferences/BestScoreStore.kt
fun createPreferencesStore(scope: CoroutineScope, produceFile: () -> File): DataStore<Preferences>
class BestScoreStore(private val preferences: DataStore<Preferences>) {
    suspend fun read(): BestScores                       // throws IOException
    suspend fun raise(candidate: BestScores): BestScores // returns what is stored; throws IOException
}

// data/repository/BestScoreRepository.kt
sealed interface BestScoresState {
    data object Loading : BestScoresState
    data object Unavailable : BestScoresState
    data class Ready(val scores: BestScores) : BestScoresState
}
fun BestScoresState.scoresOrNull(): BestScores?          // non-null only for Ready
interface BestScoreRepository {
    val state: StateFlow<BestScoresState>
    fun submit(mode: GameMode, score: Int)               // returns at once, safe on the main thread
}

// data/repository/PreferencesBestScoreRepository.kt
class PreferencesBestScoreRepository(
    private val store: BestScoreStore,
    scope: CoroutineScope,
    private val onFailure: (IOException) -> Unit = {},
) : BestScoreRepository
```

- [x] **Step 1: Add the dependency.** In the catalog set `coroutines = "1.9.0"`, add `datastore = "1.2.1"` and the library `datastore-preferences = { module = "androidx.datastore:datastore-preferences", version.ref = "datastore" }`. Add `implementation(libs.datastore.preferences)`. Run `.\gradlew.bat :app:testDebugUnitTest --console=plain`. Expected: all existing tests pass. Stop and report if not.
- [x] **Step 2: Write `BestScoreStoreTest`** with JUnit's `TemporaryFolder`, a file named `scores.preferences_pb` and `runTest`. To reopen a file, cancel and join the first store's `Job`, then call `createPreferencesStore` again. Two open stores on one file are an error.
  - `missingFileReadsZeroForBothModes`: `read() == BestScores(0, 0)`.
  - `scoresSurviveReopening`: `raise(BestScores(classic = 120))`, then `raise(BestScores(mdas = 40))`, reopen, `read() == BestScores(120, 40)`.
  - `lowerScoreNeverReplacesHigher`: after 120, `raise(BestScores(classic = 30))` returns and stores 120.
  - `concurrentRaisesKeepTheHighest`: raise 1 to 100 in shuffled order from `Dispatchers.Default`, wait for all, `read().classic == 100`.
  - `damagedFileRestartsAtZeroAndSavesAgain`: write bytes `0x0A, 0x7F` to the file first. `read() == BestScores()`. After `raise(BestScores(classic = 40))` and reopening, classic is 40.
  - `unreadableFileThrowsAndRecovers`: create a directory at the file's path. `read()` and `raise(...)` both throw `IOException` and the directory is still there. Delete it. `raise(BestScores(classic = 40))` then returns 40.
- [x] **Step 3: Run** `.\gradlew.bat :app:testDebugUnitTest --tests "*BestScore*" --console=plain`. Expected: fails to compile because the types are missing.
- [x] **Step 4: Implement `BestScores` and `BestScoreStore`.** Keys: `intPreferencesKey("classic_best_score")` and `intPreferencesKey("mdas_best_score")`. A missing key reads as 0. Build the store with `PreferenceDataStoreFactory.create`, the given scope and `ReplaceFileCorruptionHandler { emptyPreferences() }`. `raise` compares and writes inside one `edit` block. Rerun Step 3. Expected: PASS.
- [x] **Step 5: Write `PreferencesBestScoreRepositoryTest`** with `runTest` and `backgroundScope`. Put a private fake `DataStore<Preferences>` in this file. It holds preferences in memory, counts `updateData` calls, can fail the next N reads or N updates with `IOException`, and can hold an update at a gate.
  - `firstLaunchGoesFromLoadingToZero`: `Loading` before the scheduler runs, then `Ready(BestScores(0, 0))`.
  - `higherScoreShowsAndSaves`: stored 50, submit 60. State and stored value are 60, with 1 update.
  - `lowerScoreWritesNothing`: stored 50, submit 30. State stays 50, with 0 updates.
  - `modesStaySeparate`: submit Classic 10 and MDAS 20. State is `BestScores(10, 20)`.
  - `scoreEarnedBeforeLoadingIsMerged`: submit 30 before the scheduler runs. With stored 50 the state becomes 50. With stored 10 it becomes 30 and is saved.
  - `burstDuringAWriteSavesOnlyTheLatest`: hold the write of 10 at the gate, submit 20 and 30, open the gate. Stored is 30 after exactly 2 updates.
  - `failedWriteKeepsTheBestAndRetries`: fail 1 update, submit 10. State is `Ready` with 10, stored is 0 and `onFailure` ran once. After 1,000 ms of virtual time, stored is 10.
  - `unreadableFileIsUnavailableAndNotOverwritten`: stored 50, fail 4 reads. After 36,000 ms the state is `Unavailable`, with 0 updates. Submit 30, which now reads successfully. State is 50, still 0 updates.
- [x] **Step 6: Implement the repository.** Run Step 3's command first and confirm the new tests fail. Rules:
  - Keep two in-memory flows: what the file holds (`Loading`, `Unavailable` or `Ready`) and the highest scores submitted since launch. `submit` only raises the second one.
  - `state` combines them with `stateIn(scope, SharingStarted.Eagerly, BestScoresState.Loading)`. A number is shown only when the file has been read. It is then the higher of the two values.
  - One coroutine in `scope` collects the submitted scores, starting with the initial zeros. Each time it reads the file if it has not been read yet, then calls `raise` only if a submitted score is higher than the stored one.
  - On `IOException`, call `onFailure`. If the file has never been read, set `Unavailable`. Retry after 1,000, 5,000 and 30,000 ms using the latest submitted scores. Then wait for the next higher submitted score. Let other exceptions, including cancellation, pass through.
  - Rerun. Expected: PASS.
- [x] **Step 7: Write and run `BestScoreStoreDeviceTest`** with a unique file under the target context's `cacheDir`, deleted afterwards.
  - `scoresSurviveReopeningOnAndroid`: two raises (10, then 20), reopen, classic is 20. The second write proves that Android replaces an existing file.
  - `mainThreadNeverTouchesTheDisk` (API 28 and newer): on the main thread, set a StrictMode thread policy with `detectDiskReads().detectDiskWrites().penaltyListener(...)`, build the store and repository with an IO scope and submit 10. Wait off the main thread until the file holds 10. Restore the old policy. Assert no violations.

```powershell
$env:ANDROID_SERIAL = 'emulator-5554'
.\gradlew.bat :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.acp.snakemath.data.preferences.BestScoreStoreDeviceTest" --console=plain
```

Expected: 2 tests pass.

- [x] **Step 8: Verify the task.** Run `.\gradlew.bat :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:lintDebug --console=plain`. Expected: success and 0 lint errors. Report red and green results and changed files to the controller for review.

### Task 2: Show saved scores on Home and Modes

Delivers one app-wide repository and real numbers on both screens.

**Files:**
- Create: `<main>/MainApplication.kt`, `<main>/feature/home/HomeViewModel.kt`, `<main>/feature/modes/ModesViewModel.kt`
- Modify: `app/src/main/AndroidManifest.xml`, `app/src/main/res/values/strings.xml`
- Modify: `<main>/app/navigation/SnakeMathNavHost.kt:37-64`
- Modify: `<main>/feature/home/HomeUiState.kt:3`, `<main>/feature/home/HomeScreen.kt:94`, `<main>/core/ui/components/BestScoresPanel.kt:27-65`
- Test: create `<test>/testutil/FakeBestScoreRepository.kt`, `<androidTest>/testutil/FakeBestScoreRepository.kt`, `<test>/feature/home/HomeViewModelTest.kt`, `<test>/feature/modes/ModesViewModelTest.kt`, `<androidTest>/app/navigation/BestScoreNavigationTest.kt`
- Test: modify `<androidTest>/feature/home/HomeScreenTest.kt`, `<androidTest>/feature/modes/ModesLayoutTest.kt`

**Interfaces:**
- Consumes: Task 1's `BestScoreRepository`, `BestScoresState`, `scoresOrNull()`, `PreferencesBestScoreRepository`, `BestScoreStore` and `createPreferencesStore`.
- Produces:

```kotlin
class MainApplication : Application() { lateinit var bestScores: BestScoreRepository; private set }

data class HomeUiState(val classicBest: Int? = null, val mdasBest: Int? = null, val loading: Boolean = false)
class HomeViewModel(bestScores: BestScoreRepository) : ViewModel() { val uiState: StateFlow<HomeUiState> }
class ModesViewModel(bestScores: BestScoreRepository) : ViewModel() { val uiState: StateFlow<ModesUiState> }

@Composable fun BestScoresPanel(classicBest: Int?, mdasBest: Int?, loading: Boolean = false)
@Composable fun SnakeMathNavHost(navController: NavHostController, modifier: Modifier = Modifier,
    bestScores: BestScoreRepository = applicationBestScores())

// Both test source sets, same shape
class FakeBestScoreRepository(initial: BestScoresState = BestScoresState.Ready(BestScores())) : BestScoreRepository {
    override val state: MutableStateFlow<BestScoresState>
    val submissions: MutableList<Pair<GameMode, Int>>    // submit() records here and raises a Ready state
}
```

- [x] **Step 1: Write the ViewModel tests** using `MainDispatcherRule`.
  - `readyScoresAreInTheFirstState`: with a fake holding `Ready(BestScores(120, 340))`, `uiState.value` equals `HomeUiState(120, 340)` right after construction, without running the scheduler. Same for `ModesUiState(120, 340)`.
  - `loadingThenReady`: `Loading` gives `HomeUiState(loading = true)`. After the fake changes to `Ready(BestScores(120, 0))` and `runCurrent()`, it is `HomeUiState(120, 0)`.
  - `unavailableShowsNoScores`: `HomeUiState()` and `ModesUiState()`.
  - `modesTreatsLoadingAsUnavailable`: `ModesUiState()`.
- [x] **Step 2: Run** `.\gradlew.bat :app:testDebugUnitTest --tests "*HomeViewModelTest" --tests "*ModesViewModelTest" --console=plain`. Expected: fails to compile. Implement both ViewModels by mapping `bestScores.state` with `stateIn(viewModelScope, SharingStarted.Eagerly, <mapping of bestScores.state.value>)`. Expected: PASS.
- [x] **Step 3: Write the screen tests.**
  - `HomeScreenTest.loadingScoresAreBlankAndKeepThePanelSize`: `HomeUiState(loading = true)` shows no `—`. Descriptions are `Classic best, loading` and `MDAS best, loading`. The `best_scores_panel` bounds equal those of `HomeUiState(120, 340)`.
  - Give `HomeScreenTest.assertFits` the scores as parameters and run every existing size with `120, 340` and with `3170, 3170`. When both scores are equal, check both matching nodes.
  - Add `ModesUiState(3170, 3170)` to the score list in `ModesLayoutTest.boundedModesFitAllNineProfiles`.
  - `BestScoreNavigationTest`, hosting `SnakeMathNavHost` with a fake, as `ModeEntryNavigationTest.host()` does. `homeAndModesShowSavedScores`: `Ready(BestScores(120, 340))` gives `Classic best, 120` and `MDAS best, 340` on Home and, after PLAY, on Modes. `homeUpdatesWhenScoresLoad`: start at `Loading`, switch to `Ready(BestScores(120, 0))`, Home shows `Classic best, 120`.
  - `BestScoreNavigationTest.recreationKeepsTheSameRepository`: on the real `MainActivity`, wait for the application's `Ready` state, recreate the activity, `assertSame` the application's repository and check that Home shows that Classic score. Write nothing.
- [x] **Step 4: Compile the device tests** with `.\gradlew.bat :app:assembleDebugAndroidTest --console=plain`. Expected: fails on the missing parameters and class.
- [x] **Step 5: Implement.**
  - `MainApplication.onCreate` creates `CoroutineScope(SupervisorJob() + Dispatchers.IO)`, one store at `preferencesDataStoreFile("snake_math")` and the repository, so loading starts before the first screen. Compute the file path inside `produceFile`. `onFailure` writes a warning to the log. Register `android:name=".MainApplication"` in the manifest.
  - `applicationBestScores()` is a private composable in `SnakeMathNavHost.kt` that casts `LocalContext.current.applicationContext` to `MainApplication`. `SnakeMathApp` does not change.
  - Home and Modes obtain their ViewModels in the nav host with `viewModel(viewModelStoreOwner = entry, factory = viewModelFactory { initializer { ... } })` and collect with `collectAsStateWithLifecycle()`. Keep the Modes `entryDifficulty()` line and all navigation guards.
  - While loading, `ScoreRow` draws an empty string in the number style and uses the new string `score_loading` = `%1$s, loading`.
- [x] **Step 6: Run the device tests.** Expected: PASS. If a four-digit case fails, report the size, text scale and overflow. Do not restyle the screen.

```powershell
$env:ANDROID_SERIAL = 'emulator-5554'
.\gradlew.bat :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.acp.snakemath.app.MainActivityTest,com.acp.snakemath.app.navigation.BestScoreNavigationTest,com.acp.snakemath.app.navigation.ModeEntryNavigationTest,com.acp.snakemath.app.navigation.NavigationRecreationTest,com.acp.snakemath.app.navigation.SnakeMathNavigationTest,com.acp.snakemath.core.ui.components.HomeComponentsTest,com.acp.snakemath.feature.home.HomeScreenTest,com.acp.snakemath.feature.modes.ModesLayoutTest,com.acp.snakemath.feature.modes.ModesScreenTest" --console=plain
```

- [x] **Step 7: Verify the task.** Run Task 1 Step 8's command. Expected: success and 0 lint errors. Report to the controller for review.

### Task 3: Save Classic scores and show the best in play

Delivers the full feature.

**Files:**
- Modify: `<main>/feature/game/GameUiState.kt:8-18`, `<main>/feature/game/GameViewModel.kt:19-52,145-166`
- Modify: `<main>/app/navigation/SnakeMathNavHost.kt:101-108`
- Modify: `<main>/feature/classic/ClassicGameScreen.kt` (two `GameHeader` calls, the results call and `GameHeader`), `<main>/feature/results/ClassicResultsOverlay.kt:17-30`, `app/src/main/res/values/strings.xml:4-5`
- Test: modify `<test>/feature/game/GameViewModelTest.kt`, `<androidTest>/feature/classic/ClassicGameScreenTest.kt`, `<androidTest>/feature/classic/ClassicGameLayoutTest.kt`
- Test: create `<androidTest>/feature/classic/ClassicBestScoreTest.kt`

**Interfaces:**
- Consumes: `BestScoreRepository`, `scoresOrNull()`, `FakeBestScoreRepository` and the `bestScores` parameter of `SnakeMathNavHost`.
- Produces:

```kotlin
// GameViewModel: new last parameter of the primary constructor. The secondary constructor is unchanged.
private val bestScores: BestScoreRepository? = null
// GameUiState: new property after grassSeed. Null means "show a dash".
val best: Int? = null
@Composable fun ClassicResultsOverlay(score: Int, best: Int?, completed: Boolean,
    onRetry: () -> Unit, onHome: () -> Unit, modifier: Modifier = Modifier)
@Composable private fun GameHeader(score: Int, best: Int?, logo: Boolean, onPause: () -> Unit)
```

- [x] **Step 1: Extend `GameViewModelTest`.** Give the `owner(...)` helper a `bestScores: BestScoreRepository? = null` parameter. Free-cell choice 101 puts the apple directly ahead of the default phone snake.
  - `scoreIncreaseIsSubmittedOnce`: choices 101, then 0. After one move the submissions are `[CLASSIC to 10]` and `best` is 10. After one more move the submissions are unchanged.
  - `lowerScoreKeepsTheSavedBest`: with `Ready(BestScores(classic = 500))`, `best` is 500 before the first swipe and after scoring 10.
  - `gameOverKeepsEverySubmittedScore`: reuse the choices and turns from `resultsRetryAfterGrowthRestoresDefaultPoseOnBothProfiles` on the phone. At `GAME_OVER` the submissions are 10, 20, 30 and `best` is 30. After `restart`, score is 0 and `best` is 30.
  - `completedBoardSubmitsItsFinalScore`: reuse the 3 × 3 board from `completionPublishesResultsWithoutApple`. Submissions are `[CLASSIC to 10]` and `best` is 10.
  - `leavingKeepsTheScoreAlreadySubmitted`: score 10, call `leave`. Submissions stay `[CLASSIC to 10]`.
  - `bestLoadedDuringAMoveDoesNotDisturbIt`: start with `Loading`, swipe, advance 90 ms and check `best` is null. Switch to `Ready(BestScores(classic = 40))` and `runCurrent()`. `best` is 40, with the same `classic` and `history` instances and an equal `interval`. The move still commits at 240 ms.
- [x] **Step 2: Run** `.\gradlew.bat :app:testDebugUnitTest --tests "*GameViewModelTest" --console=plain`. Expected: fails to compile. Then implement:
  - `best` is the higher of the saved Classic score and the current score, or null when `scoresOrNull()` is null. Set it in `freshState` and in the tick's single state publication.
  - After that publication, if the score rose, call `bestScores?.submit(GameMode.CLASSIC, classic.score)`.
  - When a repository is present, collect its state in `viewModelScope` and copy only `best` into the current state. Place this `init` block after `state` is declared.
  - Expected: PASS, including every existing test unchanged.
- [x] **Step 3: Write the screen tests.**
  - `ClassicGameScreenTest`: a READY fixture copied with `best = 120` shows `Best, 120`. A GAME_OVER fixture with `best = 120` shows `Best score, 120`. The two existing `unavailable` tests stay as they are.
  - `ClassicGameLayoutTest.scoresFitTheHeader`: at every size and text scale in `phoneTabletAndResizedTabletKeepControlsAndSquareBoard`, score 550 with best 990 keeps Pause and the board inside the viewport. The `Best, 990` node is inside the viewport and exactly as tall as `Best, 0` at the same size and scale, so the number did not wrap. The slot hides its child text from tests, so check the node, not the text. Repeat with score 1890 and best 3170, except 320 × 504 at 2× text, where two four-digit numbers may not fit. Record what happens there.
  - `ClassicBestScoreTest.scoreIsOnDiskWhileTheRoundIsStillRunning`: use an owner with a controlled clock, as in `ClassicGameLifecycleTest.host`, choices 101 then 0, and a real repository on a temporary file. After one move the phase is RUNNING. Wait until `BestScoreStore.read()` on the same store gives 10. Cancel and join the storage scope, reopen the file and read 10 again. This stands in for the app being killed.
  - `ClassicBestScoreTest.homeShowsTheNewBestAfterLeaving`: host `SnakeMathNavHost` with a fake at `Ready(BestScores(classic = 20))`. Open Classic, check `Best, 20`, call `submit(GameMode.CLASSIC, 30)` on the fake, check `Best, 30`, leave through Pause and HOME. Home shows `Classic best, 30`.
- [x] **Step 4: Compile the device tests** with `.\gradlew.bat :app:assembleDebugAndroidTest --console=plain` and confirm they fail on missing behavior or parameters. Then implement:
  - Pass `bestScores = bestScores` only to the ordinary `GameViewModel` in the nav host. The renderer experiment owner stays without it.
  - The header and results show `best`, or `—` when null. Replace the two fixed descriptions in `strings.xml` with the labels `game_best_label` = `Best` and `result_best_label` = `Best score`, used with the existing `score_description` and `score_unavailable`.
- [x] **Step 5: Run the device tests.** Expected: PASS, except tests that skip themselves by design.

```powershell
$env:ANDROID_SERIAL = 'emulator-5554'
.\gradlew.bat :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.acp.snakemath.feature.classic.ClassicBestScoreTest,com.acp.snakemath.feature.classic.ClassicGameScreenTest,com.acp.snakemath.feature.classic.ClassicGameLayoutTest,com.acp.snakemath.feature.classic.ClassicGameLifecycleTest,com.acp.snakemath.feature.classic.ClassicCricketScreenTest,com.acp.snakemath.feature.classic.ClassicGestureTest,com.acp.snakemath.app.navigation.BestScoreNavigationTest,com.acp.snakemath.data.preferences.BestScoreStoreDeviceTest" --console=plain
```

- [x] **Step 6: Run the full checks.** Expected: success and 0 lint errors.

```powershell
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:assembleRelease :app:testDebugUnitTest :app:lintDebug --console=plain
.\gradlew.bat -PsmPacing=true :app:assemblePacing :app:assemblePacingAndroidTest :app:testPacingUnitTest --console=plain
```

- [x] **Step 7: Check the real app on `emulator-5554`.** Reinstall with `.\gradlew.bat :app:installDebug`, because the connected tests normally remove the app.
  1. Open the app. Home shows 0 for both modes.
  2. Play Classic until the score is above 0. While the round is running, run `adb -s emulator-5554 shell am force-stop com.acp.snakemath`. Reopen. Home and Modes show that score.
  3. Play a lower-scoring round to game over. The results show the higher best.
  4. Record one cold launch with `adb shell screenrecord`. Home may show a blank number briefly, but never a dash.

  Save screenshots and command results in `docs/verification/T-026/README.md`. Leave the app installed for Dev.
- [x] **Step 8: Report.** Add an **Implementation report** under Steps: base revision, changed files, red and green results, skips, failures, models used and open points. The controller then reviews the whole diff, reruns checks and writes the worklog.

### Implementation report

2026-12-23, Claude Sonnet 5.6 (`claude-sonnet-5-6`), one session, no subagents. Base `a36c778`, changes uncommitted. Evidence: [docs/verification/T-026](../verification/T-026/README.md).

**Result:** all three tasks are built. One device test fails: Modes does not fit four-digit scores on the smallest phone at 2× text.

**Red, then green**

| Task | Red | Green |
|---|---|---|
| 1 | Store tests, then repository tests, failed to compile on the missing types | 6 store and 8 repository unit tests. 2 device tests, written after the code as planned. |
| 2 | ViewModel tests and device tests failed to compile on the missing classes and parameters | ViewModel tests pass. Device list passes except the Modes case. |
| 3 | `GameViewModelTest` failed to compile. Four new device tests failed before the UI change. | 30 `GameViewModelTest` tests and the device list pass |

`scoreIsOnDiskWhileTheRoundIsStillRunning` already passed in the Task 3 red run, because the submit call came with the unit tests of Step 2.

**Totals:** 228 debug and 193 pacing unit tests, no failures or skips. Lint 0 errors. Device: 85 passed, 1 failed, 1 opt-in skip. Force-stop and cold-launch checks passed.

**Miss:** `ModesLayoutTest.boundedModesFitAllNineProfiles` fails at 320 × 568, 2× text, scores 3170: the CLASSIC button is squeezed to 40 dp. The test is left failing and the screen is not restyled.

**Differences from the plan**
- Device tests ran with `am instrument`, and the app was installed with `adb install`, to save memory.
- `ClassicCricketScreenTest` now passes a fake repository. It plays rounds through the real nav host, so it would have written to the real score file.
- The header test also covers 1890/3170 at 320 × 504 with 2× text, because it fits.
- Added `assertOneLine` to `HomeFitAssertions.kt`, used by the Home and header tests. A wrapped number passes `assertTextFits`.
- The StrictMode test also makes one deliberate main-thread read, to show that the policy reports it.

**Changed files** (under `app/src/…/com/acp/snakemath` unless stated)
- Build: `gradle/libs.versions.toml`, `app/build.gradle.kts`
- New main: `MainApplication.kt`, `core/model/BestScores.kt`, `data/preferences/BestScoreStore.kt`, `data/repository/BestScoreRepository.kt`, `data/repository/PreferencesBestScoreRepository.kt`, `feature/home/HomeViewModel.kt`, `feature/modes/ModesViewModel.kt`
- Changed main: `AndroidManifest.xml`, `res/values/strings.xml`, `app/navigation/SnakeMathNavHost.kt`, `core/ui/components/BestScoresPanel.kt`, `feature/home/HomeScreen.kt`, `feature/home/HomeUiState.kt`, `feature/game/GameUiState.kt`, `feature/game/GameViewModel.kt`, `feature/classic/ClassicGameScreen.kt`, `feature/results/ClassicResultsOverlay.kt`
- Unit tests: `data/preferences/BestScoreStoreTest.kt`, `data/repository/PreferencesBestScoreRepositoryTest.kt`, `feature/home/HomeViewModelTest.kt`, `feature/modes/ModesViewModelTest.kt`, `feature/game/GameViewModelTest.kt`, `testutil/FakeBestScoreRepository.kt`
- Device tests: `data/preferences/BestScoreStoreDeviceTest.kt`, `app/navigation/BestScoreNavigationTest.kt`, `feature/classic/ClassicBestScoreTest.kt`, `feature/classic/ClassicGameScreenTest.kt`, `feature/classic/ClassicGameLayoutTest.kt`, `feature/classic/ClassicCricketScreenTest.kt`, `feature/home/HomeScreenTest.kt`, `feature/home/HomeFitAssertions.kt`, `feature/modes/ModesLayoutTest.kt`, `testutil/FakeBestScoreRepository.kt`

**Open points**
- Decide what to do about the Modes case. *Session A fixed it, see the [worklog](../worklog/T-026-2026-12-23.md).*
- Older tests that launch the real `MainActivity` and play, such as the ordinary launches in `ClassicRendererExperimentTest`, can now write to the real score file. They were not run or changed.
- The emulator's installed app holds Classic best 80 from the real-app check.

## Definition of done

- [x] After a force-stop during a running round, Home and Modes show the best Classic score from that round.
- [x] The Classic header and results show the higher of the saved best and the current score, during play and after restart.
- [x] Classic and MDAS scores are stored separately. A lower score never replaces a higher one, including with concurrent writes.
- [x] First launch shows 0. An unreadable file shows a dash and is not overwritten. A damaged file restarts at 0 and saves again.
- [x] A failed write does not crash the game or lower the shown best, and is retried.
- [x] A cold launch never shows a dash before the number on Home.
- [x] The StrictMode device test finds no disk access on the main thread.
- [x] All JVM tests, both assemblies, lint and the listed device tests pass, with any exceptions recorded.

## Existing behaviour that must not change

- Classic rules, timing, input, crickets, grass, pause, resume, restart and Back ([DD-019](../decisions/DD-019-classic-session-lifecycle-and-back.md)).
- Home fits without scrolling ([DD-008](../decisions/DD-008-home-fits-without-scrolling.md)).
- A new process starts at Home. Rounds and difficulty are not saved ([DD-011](../decisions/DD-011-shell-process-restoration.md)).
- Renderer experiment launches still use the plain owner, show a dash and write nothing.
- MDAS still opens its "not available yet" screen.

## Files and lines that matter

Line numbers refer to `9c15360`. Each task lists its own files.

- `app/src/main/java/com/acp/snakemath/feature/game/GameViewModel.kt:135-170` — the only place a score changes.
- `app/src/main/java/com/acp/snakemath/app/navigation/SnakeMathNavHost.kt:39-64,93-115` — Home, Modes and Classic wiring.
- `app/src/main/java/com/acp/snakemath/feature/classic/ClassicGameScreen.kt:59,72,92,135-157` — header calls, results call and the BEST slot.
- `app/src/test/java/com/acp/snakemath/testutil/MainDispatcherRule.kt` — main dispatcher for ViewModel tests.

## Reference

[Approved Home](../assets/mockups/home-v3.png). Keep the panel as it looks today: mode labels on the left, gold numbers on the right. Only the values change. The mockup's single score is an example.

## Out of scope

- Settings, sound, music, vibration and saved difficulty.
- MDAS gameplay. Its UI task adds `bestScores?.submit(GameMode.MDAS, score)`.
- "New best" messages, resetting scores, score history, cloud backup changes.
- Timing runs and physical phones.
