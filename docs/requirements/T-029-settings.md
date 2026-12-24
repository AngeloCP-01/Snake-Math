# T-029 Settings with sound, music and vibration

**Owner:** Dev with Claude · **Created:** 2026-12-23, revised the same day · **Source:** [P-029](P-029-settings.md) · [DD-050](../decisions/DD-050-settings-first-version.md) · [DD-051](../decisions/DD-051-sound-music-vibration-beside-the-game.md) · tracker "Settings screen" under Milestone 7

**Approval:** agreed on 2026-12-23 by Dev in advance, not yet read by Dev. Dev handed over the audio and settings choices that day. The controlling session reviews this plan before work starts, then reviews and tests the result and writes the worklog.

**Status:** Done on 2026-12-24, see the [worklog](../worklog/T-029-2026-12-24.md). It needed [T-026](T-026-saved-best-scores.md) and [T-027](T-027-mdas-gameplay.md) finished and merged, and [T-028](T-028-move-timing.md) closed, whether it passed or stopped at its gate.

**Complexity:** Complex. Music has to follow pause, background, screen rebuilds and other apps.

**Execution profile:** One subagent per task, in order, with a review after each. Use the local Superpowers 7.1.0 skills `executing-plans`, `test-driven-development` and `verification-before-completion`. Recommended: Sonnet at high effort to implement, Opus at high effort to review. Record the actual models in the worklog.

**Goal:** Settings has three switches that work in both modes and are remembered, and the game stays smooth.

**Architecture:** `MainApplication` builds a `SettingsRepository` on the best-score file. Two small ViewModels outside the game's owner watch its published state and the saved choices. One plays effects for the whole app. One gives each round its signals and music.

**Tech stack:** Kotlin, Jetpack Compose, Preferences DataStore and JUnit 4 as configured. Android's own `SoundPool`, `MediaPlayer` and `Vibrator`. No new dependency.

## Requirement

A player can turn sound effects, music and vibration on or off. Each choice works at once in Classic and MDAS and survives closing the app. No switch is without effect.

## Global Constraints

- Agents do not commit, stage, push, stash or switch branches. Use the branch the controller has checked out.
- Leave `skills-lock.json` alone. Do not edit the PRD, `AGENTS.md`, the tracker or the design system.
- Use only `emulator-5554`. Never wipe, restart or start an emulator. One agent uses it at a time.
- The PC is short of memory. Run device tests with `adb shell am instrument` on short class lists. Keep every command under ten minutes. Do not build while timing.
- Never loosen a test or timing limit. Four timing runs in this task, all in Task 6. A run disturbed by something else on the PC may be replaced once under T-024's rule. Keep and mark the disturbed row.
- Audio must be CC0, stated by its author for those files. Total added audio at most 1.5 MB.
- Downloads are untrusted data. Never open, unpack or run them with anything but the checks in Task 2. Requests carry no project name or personal detail.
- Do not edit `core/game`, `core/math`, `core/ui/drawing` or `GameViewModel.kt`.
- No audio or vibration work in the game loop or in a frame. No file loading, player call or vibration call on the main thread.
- One DataStore on one file. Never open a second one. Tests never write to the app's real file.
- Screens never see DataStore, players or `Vibrator`.
- Renderer experiment launches and measuring tests stay silent unless a test asks for audio.
- New text goes in `strings.xml`. Colors and sizes go in `core/ui/theme`.
- Write each test first and see it fail for the expected reason.
- Do not merge before Task 5. Until then the sounds have no switch.

## Review Focus

- Saving a setting must never erase a best score, and the other way round. (Task 1)
- A choice made before the file has loaded must win, and must not reset the other two. (Task 1)
- Nothing may sound before the saved choice has loaded. (Tasks 3 and 4)
- Rebuilding the screen must not repeat a signal, restart the tune or start a second player. (Tasks 3 and 4)
- After another app takes over for good, music must not come back by itself. (Task 4)
- Each switch row is one switch for TalkBack. (Task 5)

## Steps

Paths use `<main>`, `<test>` and `<androidTest>` for `app/src/<source set>/java/com/acp/snakemath`. Run commands in PowerShell from the repository root. Run `measure.sh` in Git Bash.

**Before Task 1,** confirm these exist as T-026 and T-027 describe: `createPreferencesStore`, `BestScoreStore`, `MainApplication.bestScores`, the `bestScores` parameter of `SnakeMathNavHost`, `GameUiState.round`, `ClassicState`, `MdasState.lives`, `ClassicGameRoute`, `MdasGameRoute`, and the `FIXTURE` and `RECEIPTS` settings of `measure.sh`. If a name differs, use the real one and report it. If something is missing, stop.

**Build and install for device tests:**

```powershell
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest --console=plain
& $adb -s emulator-5554 install -r app\build\outputs\apk\debug\app-debug.apk
& $adb -s emulator-5554 install -r -t app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk
```

**Run device tests.** Each step gives `<classes>`:

```powershell
& $adb -s emulator-5554 shell am instrument -w -e class <classes> com.acp.snakemath.test/androidx.test.runner.AndroidJUnitRunner
```

### Task 1: Save the choices

Delivers tested storage. Nothing uses it yet.

**Files:**
- Create: `<main>/core/model/GameSettings.kt`, `<main>/data/preferences/SettingsStore.kt`
- Create: `<main>/data/repository/SettingsRepository.kt`, `<main>/data/repository/PreferencesSettingsRepository.kt`
- Modify: `<main>/MainApplication.kt`
- Test: create `<test>/data/preferences/SettingsStoreTest.kt`, `<test>/data/repository/PreferencesSettingsRepositoryTest.kt`

**Interfaces:**
- Consumes: `createPreferencesStore(scope, produceFile)`, `BestScoreStore`.
- Produces:

```kotlin
// core/model/GameSettings.kt
data class GameSettings(val sound: Boolean = true, val music: Boolean = true, val vibration: Boolean = false)

// data/preferences/SettingsStore.kt
class SettingsStore(private val preferences: DataStore<Preferences>) {
    suspend fun read(): GameSettings             // throws IOException
    suspend fun write(settings: GameSettings)    // throws IOException
}

// data/repository/SettingsRepository.kt
/** [loaded] is false until the file was read, or could not be read. Nothing plays before that. */
data class SettingsState(val settings: GameSettings = GameSettings(), val loaded: Boolean = false,
    val saveFailed: Boolean = false)
interface SettingsRepository {
    val state: StateFlow<SettingsState>
    fun change(edit: (GameSettings) -> GameSettings)    // applies at once, safe on the main thread
}

// data/repository/PreferencesSettingsRepository.kt
class PreferencesSettingsRepository(private val store: SettingsStore, scope: CoroutineScope,
    private val onFailure: (IOException) -> Unit = {}) : SettingsRepository

// MainApplication
lateinit var settings: SettingsRepository; private set
```

- [ ] **Step 1: Write `SettingsStoreTest`** with a temporary file, as `BestScoreStoreTest` does.
  - `missingFileReadsDefaults`: sound on, music on, vibration off.
  - `choicesSurviveReopening`: write the opposite of all three, reopen, read the same.
  - `settingsAndScoresKeepEachOther`: on one DataStore, raise Classic to 120, write settings, raise MDAS to 40, write other settings. Reopen. Scores are 120 and 40, and the last settings are there.
- [ ] **Step 2: Write `PreferencesSettingsRepositoryTest`** with `runTest`, `backgroundScope` and a fake DataStore like the one in `PreferencesBestScoreRepositoryTest`.
  - `savedChoicesLoad`: `loaded` is false before the scheduler runs. After it, `loaded` is true with the stored values.
  - `choiceAppliesAtOnce`: `change { it.copy(sound = false) }` shows in `state` before the scheduler runs. Then it is stored.
  - `choiceBeforeLoadingWinsAlone`: stored music off, vibration on. Call `change { it.copy(sound = false) }` first. State and file end with sound off, music off, vibration on.
  - `quickChangesSaveTheLast`: hold a write, then change sound to off, on and off, and release. The file ends with sound off.
  - `failedSaveIsShownAndTheNextChoiceRetries`: fail one write. The choice stays in `state` with `saveFailed`, and `onFailure` ran once. The next change saves and clears `saveFailed`.
  - `unreadableFileUsesDefaults`: a failing read gives the defaults with `loaded` true, calls `onFailure` once and writes nothing.
- [ ] **Step 3: Run** `.\gradlew.bat :app:testDebugUnitTest --tests "*Settings*" --console=plain`. Expected: fails to compile.
- [ ] **Step 4: Implement.**
  - Keys: `sound_enabled`, `music_enabled` and `vibration_enabled`, all `booleanPreferencesKey`. A missing key reads as its default. `write` sets only these three, inside `edit`.
  - `change` updates `state` at once. Until loading ends, it also keeps the edit in a list. A lock guards the list and the state.
  - One coroutine in `scope` reads the file, applies the kept edits to what it read, and sets `loaded`. Then it saves, one at a time, on a signal from a `Channel(Channel.CONFLATED)`, always writing the newest settings. If there were no edits, it writes nothing.
  - A success clears `saveFailed`. An `IOException` sets it. Let other exceptions pass through.
  - In `MainApplication`, give the existing DataStore to both stores. Log failures as T-026 does.
  - Rerun Step 3. Expected: PASS.

### Task 2: Add the audio files

Delivers seven checked files with their records. Nothing plays yet.

**Files:**
- Create: seven files in `app/src/main/res/raw/`, and the same bytes in `docs/assets/audio/`
- Create: `docs/assets/audio-sources.md`
- Modify: `docs/assets/asset-manifest.json` (add entries only), `docs/assets/README.md` (add one section)

**Interfaces:** produces the resource names in this table.

| Resource | Source file | Bytes | SHA-256 |
|---|---|---|---|
| `sfx_apple.ogg` | `3D` `coin.ogg` | 6,620 | `df55e931e6b78e5aecc015922e873a0e8bfa4e97cfb19abc64149d54afe89216` |
| `sfx_cricket.ogg` | `Match` `tile-match.ogg` | 6,785 | `d13852fa1f425fdaaf03cb1b17aecc572a8081f8be2a1ee5f105756c9fdae5d5` |
| `sfx_wrong.ogg` | `City` `removal-d.ogg` | 10,781 | `c6bfc126f509926ff1a031c9e573e05595c546976221ccf06e80a1b1d5951f86` |
| `sfx_game_over.ogg` | `3D` `break.ogg` | 10,784 | `51157b7441fca84fea95d4e93d6a9a3b91efa870b602e5c56a76e3ab639686a7` |
| `sfx_completed.ogg` | `Komiku` `Komiku_-_11_-_WIN.ogg` | 22,977 | `444215c51c5ed9ad709b9cc40455a88b08d721e997661596b6cd582ff1edc5be` |
| `sfx_tap.ogg` | `City` `toggle.ogg` | 4,180 | `5acba303b9adfb15fc3445801ad2501dd2b7ba57917ec797184b98e4b1c6797f` |
| `music_round.ogg` | `Komiku` `Komiku_-_50_-_Chillin_Poupi.ogg` | 466,062 | `62f7bea33cb99d4f14f9d6bb228040c11c419f9b5c271f4f8d6b0d2c9e8f8dff` |

Total: 528,189 bytes. Second choices, used only if a first one fails its check:

| For | Source file | Bytes | SHA-256 |
|---|---|---|---|
| Apple | `Match` `tile-swap.ogg` | 6,669 | `22bd40757a519c3e561c2143da775c36328e46273c7cab02d6f22982395fb5e5` |
| Cricket | `3D` `jump.ogg` | 5,805 | `f090c16689e9ec04c4bef80bfcbf68bc4b63ab4ce29f7fbb5cee05a5641d5694` |
| Wrong answer | `City` `removal-b.ogg` | 10,397 | `3b83d3870d7c23442b59ec1afd2d19eab15fed8539665b00d8448cf9cd85b68b` |
| Game over | `City` `removal-a.ogg` | 11,203 | `76301d3fccd52dca0344c63e4b56995eead7e6bc88b430d31497d58c82350f64` |
| Board completed | Reuse the apple's file | — | — |
| Tap | `City` `rotate.ogg` | 4,350 | `a155b5c3300477e5a515d795328e8737cd09b2acf887ecd460c32f292cd49f95` |
| Music | `Komiku` `Komiku_-_38_-_Paddle_Boat.ogg`, 55 seconds | 608,133 | `41564fd4a14b7143b355a68729096fbb9570db66e6365df3db0977f5a6ea235d` |

| Short name | Page with the licence | Download address before the file name |
|---|---|---|
| `3D` | `https://github.com/KenneyNL/Starter-Kit-3D-Platformer` | `https://raw.githubusercontent.com/KenneyNL/Starter-Kit-3D-Platformer/3fa8a04b1c01ab23db43123d4ce814a34c3fc7f0/sounds/` |
| `City` | `https://github.com/KenneyNL/Starter-Kit-City-Builder` | `https://raw.githubusercontent.com/KenneyNL/Starter-Kit-City-Builder/4535092b740b378b700efd9df9e27a631815b84a/sounds/` |
| `Match` | `https://github.com/KenneyNL/Starter-Kit-Match-3` | `https://raw.githubusercontent.com/KenneyNL/Starter-Kit-Match-3/4ddb3d2a50cbf247c79cafe9e7884d7d8f99c012/sounds/` |
| `Komiku` | `https://loyaltyfreakmusic.com/music/poupis-incredible-adventures/` and `https://archive.org/details/Komiku-Poupis_incredible_adventures` | `https://archive.org/download/Komiku-Poupis_incredible_adventures/` |

- [ ] **Step 1: Read the licences again.** Open the pages above. Kenney's must say the assets, including sound effects, are CC0. The artist's album page must say `Licence : CC-0`. Copy the exact words and today's date for the record. If a page no longer says so, do not use its files.
- [ ] **Step 2: Download** into a new empty folder outside the repository. These are single files, so nothing needs unpacking.

```powershell
$new = Join-Path $env:TEMP ("audio-" + [guid]::NewGuid()); New-Item -ItemType Directory $new | Out-Null
curl.exe -fsSL -A "asset-download/1.0" -o "$new\coin.ogg" "<download address><file name>"   # once per file
Get-ChildItem $new | ForEach-Object {
    $b = [IO.File]::ReadAllBytes($_.FullName)
    "{0} {1} {2} {3}" -f $_.Name, $b.Length, [Text.Encoding]::ASCII.GetString($b, 0, 4), (Get-FileHash $_.FullName).Hash.ToLower()
}
```

- [ ] **Step 3: Check** every line: the size and SHA-256 match the table and the type is `OggS`. If a file differs or is gone, use its second choice and check that too. If both music files fail, stop after the effects and ask the controller. The Music switch and Task 4 are then left out.
- [ ] **Step 4: Copy** the chosen files, unchanged, under the resource names into `res/raw` and `docs/assets/audio/`.
- [ ] **Step 5: Write the records.**
  - `audio-sources.md`, modelled on `font-sources.md`: retrieval date, then for each file its resource name, title, author, licence page, exact licence words, download address, bytes and SHA-256. Add that the Komiku files are the Internet Archive's Ogg versions of the artist's MP3s, and that nobody has judged them by ear.
  - Manifest: one entry for each file with `path` (`audio/<name>.ogg`), `role` `runtime_source`, `usage`, `bytes`, `sha256`, `source_url` and `licence` `CC0-1.0`. Change its `updated` date.
  - README: a section "Runtime audio" that lists the seven files and links `audio-sources.md`. The sentence about "only these three PNGs" stays true for pictures.
- [ ] **Step 6: Verify.** `Get-FileHash app\src\main\res\raw\*.ogg, docs\assets\audio\*.ogg` gives equal pairs. `Get-Content docs\assets\asset-manifest.json -Raw | ConvertFrom-Json` succeeds. `.\gradlew.bat :app:assembleDebug --console=plain` succeeds. Record the APK size before and after.

### Task 3: Effects and vibration

Delivers sounds for game events and buttons, and vibration, which stays off for now.

**Files:**
- Create: `<main>/feature/game/GameFeedback.kt`, `<main>/feature/game/DeviceVibration.kt`, `<main>/feature/game/DeviceSounds.kt`
- Create: `<main>/feature/game/SoundsViewModel.kt`, `<main>/feature/game/RoundFeedbackViewModel.kt`, `<main>/core/ui/components/TapSound.kt`
- Modify: `app/src/main/AndroidManifest.xml`, `<main>/MainApplication.kt`, `<main>/app/MainActivity.kt`, `<main>/app/navigation/SnakeMathNavHost.kt`
- Modify, tap only: every `clickable` in `EntryControls.kt`, `PillButton.kt`, `PrimaryButton.kt` and the pause button in the game header
- Test: create `<test>/feature/game/GameFeedbackTest.kt`, `<test>/feature/game/SoundsViewModelTest.kt`, `<test>/feature/game/RoundFeedbackViewModelTest.kt`
- Test: create `<androidTest>/feature/game/DeviceFeedbackTest.kt`, `<androidTest>/app/navigation/FeedbackNavigationTest.kt`
- Test: create `<test>/testutil/FakeSettings.kt` and the same file in `<androidTest>/testutil/`, as T-026 does for `FakeBestScoreRepository`

**Interfaces:**
- Consumes: `GameUiState`, `SettingsRepository`, the `sfx_` resources.
- Produces:

```kotlin
// feature/game/GameFeedback.kt
enum class GameFeedback { EAT, CRICKET, MISTAKE, GAME_OVER, COMPLETED, TAP }
interface GameVibration {
    val available: Boolean
    fun play(feedback: GameFeedback)             // ignores TAP; call it off the main thread
}
interface GameSounds {                           // safe from any thread
    fun load()
    fun play(feedback: GameFeedback)             // silent if that file is not ready
    fun release()                                // later calls do nothing
}
class GameDevices(val vibration: GameVibration, val openSounds: () -> GameSounds)
internal fun feedbackFor(before: GameUiState, after: GameUiState): GameFeedback?
internal suspend fun playFeedback(states: Flow<GameUiState>, play: suspend (GameFeedback) -> Unit)

// SoundsViewModel.kt: one for the activity
class SoundsViewModel(private val settings: SettingsRepository, private val sounds: GameSounds,
    private val worker: CoroutineDispatcher = Dispatchers.Default) : ViewModel() {
    fun play(feedback: GameFeedback)
}

// RoundFeedbackViewModel.kt: one for each visit to a game
class RoundFeedbackViewModel(states: StateFlow<GameUiState>, settings: SettingsRepository,
    playSound: (GameFeedback) -> Unit, vibration: GameVibration,
    worker: CoroutineDispatcher = Dispatchers.Default) : ViewModel()

// feature/game/DeviceVibration.kt, DeviceSounds.kt
class DeviceVibration(context: Context) : GameVibration
class DeviceSounds(context: Context) : GameSounds { internal val ready: Set<GameFeedback> }

// core/ui/components/TapSound.kt
val LocalTapSound = staticCompositionLocalOf<() -> Unit> { {} }
@Composable internal fun withTapSound(onClick: () -> Unit): () -> Unit      // tick, then onClick

// MainApplication
val devices: GameDevices by lazy { GameDevices(DeviceVibration(this)) { DeviceSounds(this) } }

// SnakeMathNavHost: two new last parameters, with defaults like bestScores
settings: SettingsRepository = applicationSettings(), devices: GameDevices = applicationDevices()

// FakeSettings.kt. All lists are thread-safe.
class FakeSettingsRepository(settings: GameSettings = GameSettings(), loaded: Boolean = true) : SettingsRepository {
    override val state: MutableStateFlow<SettingsState>
}
class FakeVibration(override val available: Boolean = true) : GameVibration { val played: MutableList<GameFeedback> }
class FakeSounds : GameSounds { val played: MutableList<GameFeedback>; var loads: Int; var releases: Int }
```

- [ ] **Step 1: See what the emulator has.** Run `& $adb -s emulator-5554 shell cmd vibrator_manager list`. Record the answer. If the command is unknown, read `dumpsys vibrator_manager` instead. Without a vibrator, continue and skip the buzz checks in Task 6. Say that only a phone can show them.
- [ ] **Step 2: Write `GameFeedbackTest`** with `MainDispatcherRule` and real owners, prepared as in `GameViewModelTest` and `MdasGameViewModelTest`. Collect `playFeedback` into a list.

| Test | Expected list |
|---|---|
| `appleAndCricketDiffer` | Classic: `[EAT]` after an apple, `[CRICKET]` after a cricket. Nothing for the plain move after each. |
| `fatalMoveIsGameOver` | `[GAME_OVER]` |
| `fullBoardIsCompleted` | `[COMPLETED]`, without `EAT` |
| `rightAndWrongAnswers` | MDAS: `[EAT]` for right. `[MISTAKE]` for wrong while still running. |
| `lastWrongAnswerIsOnlyGameOver` | `[GAME_OVER]` |
| `turnsPauseResumeAndRestartAreSilent` | `[]`, also when restarting after points |
| `lateCollectorStaysSilent` | A collector that starts after the apple gets `[]` |

- [ ] **Step 3: Write the ViewModel tests.**
  - `SoundsViewModelTest`: loads once. Plays only when settings are loaded and sound is on, read at each call. `onCleared` releases once.
  - `RoundFeedbackViewModelTest`: one apple gives one `EAT` to `playSound`, and one to vibration only when it is on, loaded and available. Turning vibration on between two apples gives one buzz.
- [ ] **Step 4: Write the device tests.**
  - `DeviceFeedbackTest.everySoundLoads`: `ready` holds all six within 5 seconds. Playing each, releasing and playing again throws nothing.
  - `DeviceFeedbackTest.vibratorAcceptsBothEffects`: if available, play `EAT` and `MISTAKE` from a background thread. No exception. This fails without the permission.
  - `FeedbackNavigationTest`, hosting `SnakeMathNavHost` with fakes:
    - `buttonsTick`: Settings, Back, PLAY, a mode button, pause and resume each give one `TAP`. Sound off gives none.
    - `recreationKeepsOneOwner`: after recreation in a round, `loads` is 1 and nothing was played again.
    - `experimentLaunchIsSilent`: inside `WithClassicRendererExperiment` with a run ID, `loads` is 0 and nothing plays.
- [ ] **Step 5: Run and confirm the failures.** `.\gradlew.bat :app:testDebugUnitTest --tests "*Feedback*" --tests "*SoundsViewModelTest" --console=plain`. Expected: fails to compile.
- [ ] **Step 6: Implement.**
  - `feedbackFor`, first match wins: a new session gives null. A change to GAME_OVER or COMPLETED gives that. Fewer MDAS lives gives `MISTAKE`. A Classic score rise below the apple's 10 points gives `CRICKET`. Any other rise gives `EAT`. Else null.
  - `playFeedback` remembers the last state it saw. The first state never plays.
  - `RoundFeedbackViewModel` collects in `viewModelScope` and never touches the owner. It calls vibration inside `withContext(worker)`.
  - `SoundsViewModel` runs `load` and `play` on `worker`.
  - `DeviceSounds`: `load` builds a `SoundPool` with four streams and `USAGE_GAME` and `CONTENT_TYPE_SONIFICATION`, sets `setOnLoadCompleteListener`, then loads the six resources. Status 0 adds to `ready`. A failure is logged once and stays silent. Methods are `@Synchronized`, and `load` after `release` does nothing. Keep one volume number for each sound in one table, starting at 1.
  - `DeviceVibration`: `vibrator` is `context.getSystemService(Vibrator::class.java)`, `available` is `vibrator?.hasVibrator() == true`, and `gameAudio` is an `AudioAttributes` with `USAGE_GAME`.

```kotlin
@Suppress("DEPRECATION") // The older calls are the only ones below Android 13.
override fun play(feedback: GameFeedback) {
    if (!available || feedback == GameFeedback.TAP) return
    val twice = feedback == GameFeedback.MISTAKE || feedback == GameFeedback.GAME_OVER
    if (Build.VERSION.SDK_INT >= 29) {
        val effect = VibrationEffect.createPredefined(
            if (twice) VibrationEffect.EFFECT_DOUBLE_CLICK else VibrationEffect.EFFECT_CLICK)
        if (Build.VERSION.SDK_INT >= 33) {
            vibrator?.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_MEDIA))
        } else vibrator?.vibrate(effect, gameAudio)
    } else vibrator?.vibrate(if (twice) longArrayOf(0, 40, 80, 40) else longArrayOf(0, 20), -1, gameAudio)
}
```

  - Add `<uses-permission android:name="android.permission.VIBRATE" />` to the manifest. In `MainActivity.onCreate`, set `volumeControlStream = AudioManager.STREAM_MUSIC`.
  - Nav host: only when the renderer run ID is null, create `SoundsViewModel` in the activity's store and provide its `TAP` through `LocalTapSound` around `NavHost`. Tests replace the app's content in the same activity, so use a `viewModel` key made from the identity of `devices`.
  - In both game branches, under the same condition, create `RoundFeedbackViewModel` in the entry's store with `owner.uiState`. The routes do not change.
- [ ] **Step 7: Run the tests.** Rerun Step 5. Then build, install and run these. Expected: PASS.

```text
1  com.acp.snakemath.feature.game.DeviceFeedbackTest,com.acp.snakemath.app.navigation.FeedbackNavigationTest
2  com.acp.snakemath.app.navigation.MdasNavigationTest,com.acp.snakemath.app.navigation.ModeEntryNavigationTest,com.acp.snakemath.core.ui.components.EntryControlsTest,com.acp.snakemath.core.ui.components.HomeComponentsTest
```

### Task 4: Music

Delivers one tune during rounds that obeys [DD-051](../decisions/DD-051-sound-music-vibration-beside-the-game.md).

**Files:**
- Create: `<main>/feature/game/MusicControl.kt`, `<main>/feature/game/DeviceMusic.kt`
- Modify: `<main>/feature/game/GameFeedback.kt`, `<main>/feature/game/RoundFeedbackViewModel.kt`, `<main>/MainApplication.kt`, `<main>/app/navigation/SnakeMathNavHost.kt`
- Test: create `<test>/feature/game/MusicControlTest.kt`, `<androidTest>/feature/game/DeviceMusicTest.kt`, `<androidTest>/app/navigation/MusicNavigationTest.kt`
- Test: modify `RoundFeedbackViewModelTest.kt` and both `FakeSettings.kt` files

**Interfaces:**
- Consumes: Task 3, `music_round`.
- Produces:

```kotlin
// GameFeedback.kt
interface MusicPlayer { fun play(); fun pause(); fun release() }     // return at once, any thread
class GameDevices(val vibration: GameVibration, val openSounds: () -> GameSounds, val openMusic: () -> MusicPlayer)
internal fun musicWanted(game: GameUiState, saved: SettingsState): Boolean =
    saved.loaded && saved.settings.music && game.foregroundEligible && game.phase == GamePhase.RUNNING

// RoundFeedbackViewModel: new parameter `openMusic: () -> MusicPlayer` before `worker`

// MusicControl.kt
internal enum class FocusChange { GAINED, PAUSED, LOST }
internal interface MusicOutput {
    fun requestFocus(): Boolean
    fun abandonFocus()
    fun start()                                  // opens the file on first use
    fun stop()                                   // keeps the place in the tune
}
/** Decides when the tune sounds. Call it from one thread only. */
internal class MusicControl(private val output: MusicOutput) {
    private var wanted = false
    fun play() {
        if (wanted) return
        wanted = output.requestFocus()
        if (wanted) output.start()
    }
    fun pause() {
        if (!wanted) return
        wanted = false
        output.stop()
        output.abandonFocus()
    }
    fun focusChanged(change: FocusChange) {
        if (!wanted) return
        when (change) {
            FocusChange.GAINED -> output.start()
            FocusChange.PAUSED -> output.stop()
            FocusChange.LOST -> pause()          // only a new play() starts it again
        }
    }
}

// DeviceMusic.kt
class DeviceMusic(context: Context) : MusicPlayer { internal val playing: Boolean }

// FakeSettings.kt
class FakeMusic : MusicPlayer { val calls: MutableList<String> }     // "play", "pause", "release"
```

- [ ] **Step 1: Write `MusicControlTest`** with a recording output.
  - `refusedFocusStaysSilent`: no `start`. The next `play` asks again.
  - `shortInterruptionContinues`: PAUSED stops, GAINED starts.
  - `pausedRoundDoesNotContinue`: PAUSED, then `pause()`, then GAINED. No start.
  - `lostFocusStaysSilentUntilTheNextPlay`: LOST stops and gives up focus. GAINED does nothing. `play()` asks for focus and starts.
  - `repeatedCallsDoNothing`: two `play` calls ask and start once. Two `pause` calls stop once.
- [ ] **Step 2: Extend `RoundFeedbackViewModelTest`** with a real owner.
  - `musicFollowsTheRound`: READY none, first turn `play`, pause `pause`, resume `play`, background `pause`, return none, resume `play`, game over `pause`, restart none.
  - `musicWaitsForTheSavedChoice`: not loaded, first turn, none. Loaded with music on: `play`. Loaded with music off: the player is never opened.
  - `switchStopsMusic`: turning music off while running gives `pause`.
  - `leavingReleasesOnce`: `onCleared` gives one `release` if the player was opened, else nothing.
- [ ] **Step 3: Write `DeviceMusicTest`** with `MainActivity` in front, because newer Android gives focus only to the visible app.
  - `playsPausesAndContinues`: `playing` becomes true within 5 seconds, false after `pause`, true after `play`.
  - `anotherRequestStopsIt`: the test asks for `AUDIOFOCUS_GAIN` with its own listener. `playing` becomes false and stays false for 2 seconds after the test gives focus up. `play` starts it again, after `pause`, as a resumed round does.
  - `releaseIsSafe`: release while it is still opening, release twice, then `play`. No exception and `playing` stays false.
- [ ] **Step 4: Write `MusicNavigationTest`** with fakes: `recreationKeepsOnePlayer` (open a round, swipe, recreate: calls are `play`, `pause`, one opened player. Resume adds one `play`) and `leavingTheGameReleases` (HOME from the pause card adds `release`).
- [ ] **Step 5: Run and confirm the failures.** `.\gradlew.bat :app:testDebugUnitTest --tests "*Music*" --tests "*RoundFeedback*" --console=plain`. Expected: fails to compile.
- [ ] **Step 6: Implement.**
  - `RoundFeedbackViewModel` combines `states` and `settings.state` through `musicWanted`, with `distinctUntilChanged`. True opens the player once and calls `play`. False calls `pause` on an opened player.
  - `DeviceMusic` owns one `HandlerThread`. Every `MediaPlayer`, focus and `MusicControl` call runs there. Public methods only post to it. `release` pauses, releases the player, then calls `quitSafely`. Posts after that are ignored.
  - Opening: build the player on that thread, `setAudioAttributes` with `USAGE_GAME` and `CONTENT_TYPE_MUSIC`, then `openRawResourceFd` and `setDataSource(fd, startOffset, length)`. The version that takes the whole descriptor needs Android 7. Then `isLooping = true`, volume 0.5 and `prepareAsync`. Start in `onPrepared` only if it is still wanted.
  - If opening fails or `onError` fires: log once, release the player, call `control.pause()` so that focus is given back, and stay silent for this visit.
  - Focus: `AUDIOFOCUS_GAIN`. From Android 8 use `AudioFocusRequest` with the same attributes and this handler, and the same request object to give it up. Below that use the older calls with `STREAM_MUSIC`, and post the listener's calls to the handler.
  - `AUDIOFOCUS_LOSS` is LOST. `AUDIOFOCUS_LOSS_TRANSIENT` and `AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK` are PAUSED. `AUDIOFOCUS_GAIN` is GAINED. Android 8 and newer lowers the volume for short notices by itself.
- [ ] **Step 7: Run the tests.** Rerun Step 5. Then build, install and run `com.acp.snakemath.feature.game.DeviceMusicTest,com.acp.snakemath.app.navigation.MusicNavigationTest,com.acp.snakemath.app.navigation.FeedbackNavigationTest`. Expected: PASS.

### Task 5: The Settings screen

Delivers the switches.

**Files:**
- Create: `<main>/core/ui/components/SettingSwitchRow.kt`
- Create: `<main>/feature/settings/SettingsScreen.kt`, `<main>/feature/settings/SettingsViewModel.kt`
- Modify: `<main>/app/navigation/SnakeMathNavHost.kt` (the Settings destination), `<main>/core/ui/theme/Color.kt`, `<main>/core/ui/theme/Dimens.kt`, `app/src/main/res/values/strings.xml`
- Delete: `<main>/core/ui/components/FoundationDestinationScreen.kt` and the strings `settings_unavailable` and `modes_unavailable`, after confirming nothing else uses them
- Test: create `<test>/feature/settings/SettingsViewModelTest.kt`, `<androidTest>/feature/settings/SettingsScreenTest.kt`, `<androidTest>/app/navigation/SettingsNavigationTest.kt`
- Test: modify `<androidTest>/app/navigation/NavigationRecreationTest.kt`, `<androidTest>/app/navigation/SnakeMathNavigationTest.kt` (only the two checks for the old "later update" text: expect `Sound effects` instead)

**Interfaces:**
- Consumes: Tasks 1, 3 and 4, `EntryBackButton`, `SettingsGear`, `ForestBackground`, and the test helpers `assertFullyContained` and `assertTextFits`.
- Produces:

```kotlin
data class SettingsUiState(val settings: GameSettings = GameSettings(), val vibrationAvailable: Boolean = true,
    val saveFailed: Boolean = false)
class SettingsViewModel(private val settings: SettingsRepository, private val vibration: GameVibration,
    private val worker: CoroutineDispatcher = Dispatchers.Default) : ViewModel() {
    val uiState: StateFlow<SettingsUiState>
    fun setSound(enabled: Boolean)
    fun setMusic(enabled: Boolean)
    fun setVibration(enabled: Boolean)           // turning it on also plays one EAT
}
@Composable fun SettingsScreen(state: SettingsUiState, onSound: (Boolean) -> Unit, onMusic: (Boolean) -> Unit,
    onVibration: (Boolean) -> Unit, onBackHome: () -> Unit, modifier: Modifier = Modifier)
@Composable internal fun SettingSwitchRow(label: String, help: String, checked: Boolean,
    onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier)
```

**Text:**

| String | Value |
|---|---|
| `settings_heading` | `MAKE YOURSELF AT HOME` |
| `settings_sound` | `Sound effects` |
| `settings_sound_help` | `Apples, answers and little wins.` |
| `settings_music` | `Music` |
| `settings_music_help` | `A tune while you play.` |
| `settings_vibration` | `Vibration` |
| `settings_vibration_help` | `A short buzz for apples, answers and mistakes.` |
| `settings_vibration_missing` | `This device cannot vibrate.` |
| `settings_note` | `Changes apply to both game modes. Nothing to hear or feel? Check your phone's volume and vibration settings.` |
| `settings_save_failed` | `Could not save. Your choices last until you close the app.` |

**Layout:** the background, safe area, 16 dp gutters, Back button and title row are the same as on Modes. The title is the existing `Settings`.

| Part | Phone | Tablet: at least 840 dp wide |
|---|---|---|
| Gear and heading | Above the panel, only when the height is at least 640 dp and the font scale is at most 1.2 | Left half, always |
| Panel with the three rows, then the note and any save message | Full width | Right half, at most 480 dp wide |
| Too tall | The part below the title row scrolls | same |

- [ ] **Step 1: Write `SettingsViewModelTest`:** `stateFollowsTheRepository`, `missingVibratorIsReported`, `eachSwitchChangesOnlyItself`, `turningVibrationOnPlaysOnce` and `turningItOffPlaysNothing`.
- [ ] **Step 2: Write `SettingsScreenTest`.**

| Test | Assertions |
|---|---|
| `eachRowIsOneSwitch` | Exactly three nodes have `Role.Switch`. Each has its label and help text, the right state and at least 48 dp height. Clicking a label calls back the opposite value once, on that row only. |
| `turningSoundOnTicks` | With `LocalTapSound` recorded, a click changes the value first, then ticks once. |
| `missingVibratorShowsNoSwitch` | `This device cannot vibrate.` and only two switches. |
| `failedSaveIsAnnounced` | The message is in a polite live region. It is absent otherwise. |
| `titleIsAHeadingAndBackWorks` | `Settings` is a heading. `Back to Home` exists once and calls back once. |
| `everythingFits` | 320 × 504, 390 × 780 and 1024 × 704 dp at text scales 1, 1.5 and 2, in three states: all on, no vibrator, failed save. Set the size as `ModesLayoutTest` does. After scrolling to it, every text and switch is inside the viewport, is not cut and overlaps nothing. At scale 1 nothing needs scrolling, except the failed save at 320 × 504. |

- [ ] **Step 3: Write `SettingsNavigationTest.switchesChangeTheChoices`,** hosting `SnakeMathNavHost` with fakes. Turn sound off and vibration on. The repository has both, with music still on. One `EAT` buzz was played. Go Home and open Settings again. Both are kept and nothing more was buzzed. The existing `settingsSurvivesRecreation` covers rebuilding the screen. It must not change the app's real settings.
- [ ] **Step 4: Run and confirm the failures,** then implement.
  - `SettingSwitchRow` is a `Row` with `Modifier.toggleable(value, role = Role.Switch, onValueChange)`. It calls `onCheckedChange` first and `LocalTapSound` second. Turning sound on then ticks, and turning it off is silent. The switch picture has no semantics of its own.
  - The switch is 60 × 34 dp with a 22 dp thumb. On: the lime gradient and a cream thumb on the right. Off: new colors `switchOffTrack` `#153F25`, `switchOffBorder` `#416D36` and `switchOffThumb` `#9AB38C`, thumb on the left.
  - Without a vibrator, that row shows its label and the message as plain text.
  - Use the existing `title`, `body` and `gameHelp` styles in full cream. Show a cream focus border, as `EntryPrimaryButton` does.
  - Create the ViewModel in the nav host as Home does. Keep the `isCurrent()` guards.
- [ ] **Step 5: Run the tests.** Expected: PASS.

```text
JVM     .\gradlew.bat :app:testDebugUnitTest --tests "*Settings*" --console=plain
Device  com.acp.snakemath.feature.settings.SettingsScreenTest,com.acp.snakemath.app.navigation.SettingsNavigationTest
Device  com.acp.snakemath.app.navigation.NavigationRecreationTest,com.acp.snakemath.app.navigation.SnakeMathNavigationTest,com.acp.snakemath.app.navigation.ModeEntryNavigationTest,com.acp.snakemath.app.navigation.BestScoreNavigationTest
```

### Task 6: Timing, installed app and full checks

Delivers proof that long snakes stay smooth with audio on, and the final report.

**Files:**
- Modify: `<androidTest>/feature/classic/ClassicLengthPlaybackTest.kt` (one optional argument), `docs/verification/T-024/measure.sh` (one optional setting)
- Evidence: `docs/verification/T-029/README.md`, `docs/verification/T-029/receipts/`

**Interfaces:**
- Consumes: `SoundsViewModel`, `RoundFeedbackViewModel`, `DeviceSounds`, `DeviceMusic`, `FakeSettingsRepository`.
- Produces: the argument `smLengthAudio` and the script setting `AUDIO`.

- [ ] **Step 1: Add `smLengthAudio`.** Without it the test is as before and silent. With `true`, build the two ViewModels beside the owner in the activity's store, with real `DeviceSounds` and `DeviceMusic`, vibration `FakeVibration(available = false)`, and fake settings with sound and music on. Count the calls to `playSound`. At the end, before the round is paused, log `audio music=<playing> effects=<count>` and assert that music is playing.
- [ ] **Step 2: Extend `measure.sh`.** `AUDIO=1` adds `-e smLengthAudio true` and writes the line `# audio=on` after `# conditions` in the dump. Without it, commands and dumps are the same as before. Check with `bash -n`, then run the parser check from the [T-024 README](../verification/T-024/README.md#rerun). It must print nothing.
- [ ] **Step 3: Try the test without timing.** Install the debug pair and run `playAtFixedLength` directly with `-e smLengthCells 96 -e smLengthMode default -e smLengthCourse interior -e smLengthSeconds 8 -e smLengthAudio true`. Expected: PASS, and `adb logcat -d -s SM.length` shows `audio music=true`.
- [ ] **Step 4: Time it.** Build and install the pacing pair as T-027 Task 1 Step 6 does. No build running, emulator awake. These are the four timing runs:

```bash
export AUDIO=1 RECEIPTS="$PWD/docs/verification/T-029/receipts" CSV=audio.csv
for repeat in 1 2; do for course in interior wrap; do bash docs/verification/T-024/measure.sh pacing default $course 96 $repeat; done; done
```

  **Limits for every run, unchanged from T-024:** at least 30 fps, at most 1% of gaps over 100 ms, none over 250 ms, and at least 95% of the expected moves.

| How T-028 ended | What counts |
|---|---|
| Passed and merged | All four limits. The `result` column must be `pass`. |
| Stopped or not merged | The first three. The moves limit was already missed without audio, so `fail:moves` is reported as that known miss, not as a pass. |

  Put each row next to the newest run of the same case without audio, and state the difference. If a limit that counts is missed, stop and report. Do not rerun a miss or tune anything. The controller decides whether music stays.
- [ ] **Step 5: Check the installed debug app** with real taps and swipes. Reinstall the debug pair first. Save results and screenshots in `docs/verification/T-029/README.md`.
  1. Note both best scores on Home. In Settings turn sound and music off and vibration on. Take a screenshot.
  2. Run `& $adb -s emulator-5554 shell am force-stop com.acp.snakemath`. Reopen. All three choices and both scores are the same.
  3. Play Classic and eat an apple. `& $adb -s emulator-5554 shell dumpsys audio` shows no playing player of the app. `dumpsys vibrator_manager` lists a new vibration from `com.acp.snakemath`. Record its status as printed.
  4. Turn vibration off, and sound and music on. Start a round. `dumpsys audio` shows one playing music player and the app holding focus.
  5. Pause, resume, press the Home key, return and resume. Music stops and continues as in DD-051, and there is never a second music player.
  6. Give one right and one wrong MDAS answer. Record anything that looks wrong. An agent cannot judge the sound.
  7. Add a screenshot at text scale 2 and one of the tablet layout, both from the layout test.
- [ ] **Step 6: Run the full checks.** Expected: success and 0 lint errors.

```powershell
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:assembleRelease :app:testDebugUnitTest :app:lintDebug --console=plain
.\gradlew.bat -PsmPacing=true :app:assemblePacing :app:testPacingUnitTest --console=plain
```

- [ ] **Step 7: Report.** Add an **Implementation report** under Steps here: base revision, changed files, red and green results, timing rows, APK size, skips, failures, models used and open points. Leave the debug app installed for Dev with the default settings.

### Implementation report: Tasks 1 to 5 (2026-12-24, awaiting controller review)

Model: `claude-sonnet-5-6`. Base `90d5649` on `feature/m7-settings`, working tree only, nothing committed or staged. Task 6 is not started.

- **Built:** settings store and repository; seven CC0 audio files (528,189 bytes, checksums as planned, [record](../assets/audio-sources.md)); effects, vibration and button ticks; music; the Settings screen. `core/game`, `core/math`, `core/ui/drawing` and `GameViewModel.kt` are unchanged.
- **Red:** each new JVM and device test set failed to compile before its code existed.
- **Checks:** debug, androidTest and release builds pass; 290 JVM tests in 46 classes, no failures or skips; lint 0 errors, 36 warnings.
- **Device (`emulator-5554`, final code):** navigation 26/26; MDAS, buttons, Home, Classic screen and best score 20/20; sound, music, feedback and settings navigation 10/11, the failure below; `SettingsScreenTest` 6/6 (run before the last `DeviceMusic` lint fix, which does not touch the screen).
- **Failure:** `DeviceFeedbackTest.everySoundLoads` failed both times it ran straight after an install (4 of 6, then 2 of 6 sounds ready in 5 s) and passed both times it ran alone (4.5 s for the whole test on the last run). The log shows the emulator's software Vorbis decoder taking over a second per file under load. The 5 s limit is unchanged.
- **APK:** release 9,843,422 to 10,408,902 bytes (+565,480). Debug is 14,811,982 bytes from a clean packaging; the 14,810,958 taken before the work was an existing output and is not comparable.
- **Screens:** [normal text](../verification/T-029/settings-phone-1.0.png), [200%](../verification/T-029/settings-phone-2.0.png).
- **Deviations:** `--tests "*Settings*"` also matches `settings.gradle.kts` on Windows, so `"*Settings*Test"` was used. `TAP` loads first. Lint needed the focus request to be null below API 26. The two old "later update" checks now expect `Sound effects`. New test helper `testutil/RecreateHostedContent.kt`.
- **Not checked:** Dev has since listened to the sounds and music on the emulator and said they are ok; feel on a real phone and TalkBack speech are untested; tablet layout was checked only by test, at 1024 × 704 dp; timing runs and the pacing build belong to Task 6.

### Implementation report: Task 6 (2026-12-24, awaiting controller review)

Model: `claude-sonnet-5-6`. Base `90d5649`, working tree only. Evidence: [docs/verification/T-029](../verification/T-029/README.md).

- **Changed:** `ClassicLengthPlaybackTest` takes `smLengthAudio`; `measure.sh` takes `AUDIO=1` (`bash -n` passes, parser check prints nothing); `SettingsScreenTest` saves two screenshots when asked.
- **Timing, means of four pairs, silent to audio:** 24.2 to 19.9 fps, 88.1% to 83.3% of moves. **All four audio runs miss fps, over 100 ms and, in two, over 250 ms.** All four silent runs miss fps too, three also over 100 ms and one over 250 ms. No run was disturbed. Nothing was tuned.
- **Installed app:** all seven checks behaved as written. The three choices are as found. The media volume, lowered to 2 by volume keys during the session, was put back to the 8 found.
- **Checks:** debug, androidTest, release and pacing builds pass; 290 debug and 247 pacing unit tests, 0 failures, no skips; lint 0 errors, 36 warnings. APK sizes are unchanged from the Tasks 1 to 5 report.
- **Sound:** Dev listened on the emulator and said it is ok. Real-phone feel and TalkBack speech are untested.
- **Open:** whether music stays; `everySoundLoads` keeps its 5 s limit and fails straight after installing on this emulator; debug start-up is about 2 to 3 s slower than before T-029.

### Task 7, added by the controller on 2026-12-24

The controller's decision: music stays and must cost less. Measured by the controller with `top` (pacing build, 96 cells, wrap, music on, no effects): `mediaserver` 43% of a core, `media.swcodec` 30% (0.2% without audio), the audio driver 11%, `audioserver` 9%.

- **A. Decode once, loop from memory.** Only the inside of `DeviceMusic` changes. The tune is held as 16-bit PCM only while the visit lasts, and a streaming `AudioTrack` with about one second of buffer loops it, written from a background thread in large pieces, sample-exact at the wrap. Volume, attributes, focus, `MusicControl`, `MusicPlayer`'s meaning and every DD-051 rule stay. Everything is released on every path, also when a visit ends while decoding. No new dependency. Tests first.
- **A, changed by the controller on 2026-12-24.** The first form decoded `music_round.ogg` with `MediaExtractor` and `MediaCodec`. That took 37 to 46 seconds on the emulator, so it was dropped. The app ships the tune as IMA ADPCM, 4 bits a sample, 32,000 Hz stereo, converted offline from the decoder's own PCM by a script kept in [T-029 verification](../verification/T-029/), with the loop point kept seamless, and decodes it itself in one pass on the music thread. The codec code is removed. Signal-to-noise ratio against the resampled PCM at least 30 dB; decoding well under a second on the emulator, and over 2 seconds means stop; all audio under 1.5 MB. The original Ogg stays in `docs/assets/audio/`. Decoding at the start of a visit is kept only if there is still a reason for it; it was not kept: music is opened when first wanted, as before, and decoded in 0.35 to 1.3 s at a real first swipe in the pacing build (six runs, median about 0.57 s), so the tune starts that much after the first move.
- **B. Do not slow the start.** Load the effects after the first frame has been shown. Earlier taps stay silent. Debug cold start, five starts each of the T-028 build, the Task 6 build and the new one, alternating: the new median within 0.5 s of T-028's.
- **Then measure:** `top` CPU of `mediaserver`, `media.swcodec`, `audioserver` and the audio driver before and after, with decode time; silent against audio pacing runs, wrap 96 and wrap 32, two alternating pairs each, same limits and run rule, in `audio-pcm.csv` and `silent-pcm.csv` (goal: audio costs at most 1.5 fps on average; a goal, not a new limit); all builds, unit tests, lint, the sound, music, feedback, settings and navigation device classes, and installed-app checks 4 and 5.

### Task 8, requested by Dev on 2026-12-24

Credit the free music and sound effects. Done after Task 7's code, so one round of builds and device tests covers both. First asked for as a block at the bottom of Settings; Dev then asked for a screen of its own, opened by a Credits button in Settings. This is that version.

- Settings: a "Credits" button below the note about both game modes, the existing secondary pill button with its tap sound. Its styling is left to T-030. The three switches stay the most prominent part and keep their positions.
- Credits screen: the same forest background, back button and title row as Settings, and the same kind of panel. Music: "Chillin' Poupi" by Komiku. Winning jingle: "WIN" by Komiku. Sound effects: Kenney (kenney.nl). "Free to use under CC0. Thank you!" Spelling as in [audio-sources.md](../assets/audio-sources.md).
- Plain text, no links: children use this game, so nothing opens a browser.
- A typed `Credits` route with the entry guard and `launchSingleTop`; no ViewModel. Both backs return to Settings, then Home. It survives recreation.
- Tests first: open from Settings, both ways back, recreation, a double tap opens it once, both authors shown, nothing clipped at the sizes and text scales of the Settings layout test, and Settings still fits or scrolls to the button at each. Screenshots of both screens at normal text and 200%.

### Implementation report: Tasks 7 and 8 (2026-12-24, awaiting controller review)

Evidence: [T-029 verification](../verification/T-029/README.md). Uncommitted on `90d5649`.

- **Task 7A:** `ImaAdpcm` decodes `res/raw/music_round.wav` (1,286,204 bytes, SNR 35.0 dB) on the music thread; `LoopingTune` and a streaming `AudioTrack` loop it. 5,120,000 bytes of PCM are held per visit. Decoding takes 0.35 to 1.3 s at a real first swipe in the pacing build, 0.8 to 2.5 s in the debug build under tests. No codec code remains.
- **Task 7B:** effects load after the first frame. Debug cold start median 12.3 s against 12.1 s for T-028 and 14.9 s for the Task 6 build.
- **Task 8:** a Credits button under the note in Settings opens a Credits screen. The switches kept their positions in all 27 layout cases.
- **CPU:** media processes together 78.8% of a core before, 25.0% now.
- **Frame rate:** silent 23.4 fps, with audio 19.0 fps: **−4.4, goal of at most −1.5 missed**. Nothing more was changed. Every run misses the T-024 30 fps limit, with and without audio.
- **Checks:** debug, androidTest, release and pacing builds pass; 303 debug and 260 pacing unit tests, 0 failures, no skips; lint 0 errors, 36 warnings. Device: 42/42 in the sound, music, feedback, settings, credits and navigation classes (15, 14, 13); `everySoundLoads` passed this time. Installed-app checks 4 and 5 repeated. APK sizes: debug 16,285,920, release 11,247,930 bytes (10,408,902 before Task 7).
- **Changed tests:** `SoundsViewModelTest`, the load is now asked for, not done at start; `ClassicLengthPlaybackTest` asks for that load, or its audio runs would have no effects; `DeviceMusicTest` rewritten for the new player; `SettingsScreenTest` passes `onCredits`, expects one more text, and does not require the Credits button to be visible without scrolling; `SettingsNavigationTest` gained three tests.
- **Open:** DD-051 and `docs/architecture.md` still say music uses `MediaPlayer` (not edited); Dev has since listened to the converted tune ("music ok"); the cause of the frame-rate cost is unknown; a real phone and real TalkBack speech are untested.

## Definition of done

- [x] Settings shows three working switches with the defaults on, on and off.
- [x] Each event in DD-051 gives exactly one sound and one buzz, and none with its switch off. Buttons tick.
- [x] Music plays only while a round is running. It obeys pause, results, background, the switch and other apps. There is never a second player.
- [x] Pausing, resuming, restarting and rebuilding the screen never repeat a signal or restart the tune.
- [x] The choices survive a force-stop. Best scores are unchanged.
- [x] A missing vibrator, a file that cannot load and a failed save are handled without a crash.
- [x] Every audio file has a CC0 record with author, page, words, date, size and checksum. The total is at most 1.5 MB.
- [x] The four timing runs meet the limits that count, or the miss is reported and the controller has decided.
- [x] Each row is one switch with name, help and state for TalkBack. The title is a heading. The save message is announced.
- [x] Every listed size works at text scales 1, 1.5 and 2.
- [x] `core/game`, `core/math`, `core/ui/drawing` and `GameViewModel.kt` are unchanged.
- [x] Builds, unit tests, lint and the listed device tests pass. Known failures are listed.
- [x] The report says that Dev listened on 2026-12-24 and found the sounds ok, and that the feel on a real phone and real TalkBack speech are untested.

## Existing behaviour that must not change

- Home's layout and its Settings button ([DD-008](../decisions/DD-008-home-fits-without-scrolling.md)).
- Back from Settings goes Home, once, also with repeated taps.
- Best scores: loading, saving and failure rules ([DD-044](../decisions/DD-044-best-score-repository.md)).
- Game rules, timing, pause and results. Renderer experiment launches.
- `measure.sh` and both playback tests without the new setting.
- The MDAS level is not saved ([DD-010](../decisions/DD-010-mdas-entry-difficulty.md)).

## Files and lines that matter

Line numbers refer to `a36c778`, before T-026 and T-027. Find the same code again before editing.

- `app/src/main/java/com/acp/snakemath/app/navigation/SnakeMathNavHost.kt:83-131` — the game and Settings destinations.
- `app/src/main/java/com/acp/snakemath/feature/modes/ModesScreen.kt:40-47` — the title row and safe area to copy.
- `app/src/main/java/com/acp/snakemath/core/ui/components/EntryControls.kt` — Back button and focus border.
- `app/src/main/java/com/acp/snakemath/feature/game/GameViewModel.kt` — read only. Losing the foreground pauses the round, and that also stops the music.
- `app/src/androidTest/java/com/acp/snakemath/feature/modes/ModesLayoutTest.kt` — how to test sizes and text scales.
- `docs/assets/font-sources.md` — the pattern for the audio record.

## Reference

[Proposed phone Settings](../design-system/previews/phone-settings.png). Match:

- The gear in a rounded square, the heading, and the dark panel with a border.
- The switch: lime with a cream thumb on the right when on, dark when off.

Differences on purpose: a third row for vibration, no row icons, a plainer Music help text, and one Back button at the top instead of two.

## Out of scope

- Music in menus, more tunes, volume sliders and pausing when headphones are pulled out.
- Editing or converting audio files.
- Settings on the pause card, reset scores, saved level, themes, language.
- Physical phones, real tablets and other emulators.
- Tracker, PRD, architecture and design-system edits, and commits.
