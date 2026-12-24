# T-037 Pause redesign with sound and music

**Owner:** Dev with Claude · **Created:** 2026-12-24 · **Source:** Dev's request, 2026-12-24
**Status:** Done on 2026-12-24. [Worklog](../worklog/T-037-T-038-2026-12-24.md)
**Implementation:** Sonnet, high effort. Simple: one card and two existing settings.

## Requirement

A paused player sees their progress and can switch sound and music without losing the round ([DD-060](../decisions/DD-060-pause-card.md)).

## Steps

1. Rebuild `PauseOverlay` from the reference, with the shared card parts from T-036. Sizes and colours are in [pause.html](../design-system/pause-redesign/pause.html).
2. Show the mode chip, the still snake with `StillBoard`, and the scores. Math Fruits shows its lives with the game's own hearts.
3. Test first: SOUND and MUSIC read and write the same settings repository as the Settings screen. The composable gets values and callbacks only.
4. Test first: a change during a pause applies at once and is saved. Music stays silent while paused, and follows the new setting after RESUME.
5. TalkBack: both are switches, "Sound, on". ON and OFF are written out, so colour is not the only sign.
6. When space is short, drop the picture. After that the card scrolls, and every button stays reachable.

## Definition of done

- [x] The two phone cards and the small phone card match the designs
- [x] A change on the pause card shows in Settings, and the other way round (test)
- [x] Music is silent while paused, whatever is switched, and follows the setting after RESUME (test)
- [x] The round is unchanged after switching: score, lives, snake, question (test)
- [x] Nothing is cut off at the sizes tested today, up to 200% text; all buttons are at least 48 dp high and reachable (test)
- [x] RESUME, RESTART, HOME and Back work as before (existing tests)
- [x] Build, unit tests and lint pass

## Existing behaviour that must not change

- Pausing when the app goes to the background, resuming only by RESUME, tap sounds, the frozen board behind the card

## Files and lines that matter

- `feature/game/PauseOverlay.kt`, `GameRoute.kt`, the shared card from T-036
- `feature/settings/`, the settings repository, and the class that starts and stops the music
- `core/ui/drawing/StillBoard.kt`, `core/ui/components/LivesPill.kt`

## Reference

[phone.png](../design-system/pause-redesign/phone.png)

## Out of scope

- A question before RESTART or HOME, vibration, animation, new sounds, new image files

## Implementation report

Session B, 2026-12-24, model `claude-sonnet-5-6`, branch `feature/m7-pause-settings`, baseline commit `8132e6a`. Not committed.

### What changed

- The pause card is rebuilt with the shared card parts: mode chip (and level), still snake, SCORE and BEST or LIVES, RESUME, RESTART and HOME in one row, SOUND and MUSIC switches.
- The switches use the existing `SettingsViewModel` and repository, so the card and Settings show the same values. `PauseOverlay` only gets values and callbacks (`PauseAudio`).
- Music stays silent while paused because the existing rule plays it only while the round runs. No sound or music code changed.
- `GameOverlayCard.kt` is removed. Nothing else used it.
- Shared parts: `CardPicture`, `Hearts` and `SoundIcon` / `MusicIcon` are now reusable. `sharedStyle` moved to `RoundCard.kt` and now measures each size before it uses it.

### Files

- Main: `app/navigation/SnakeMathNavHost.kt`; `core/ui/components/` `GameOverlayCard.kt` (deleted), `HomeArtwork.kt`, `LivesPill.kt`, `PillButton.kt`, `RoundCard.kt`; `core/ui/theme/` `Color.kt`, `Dimens.kt`, `Type.kt`; `feature/classic/ClassicGameScreen.kt`; `feature/game/` `ClassicGameRoute.kt`, `GameScreenParts.kt`, `PauseOverlay.kt`; `feature/mdas/` `MdasGameRoute.kt`, `MdasGameScreen.kt`; `feature/results/` `ClassicResultsOverlay.kt`, `MdasResultsOverlay.kt`; `res/values/strings.xml`
- Tests: `PauseOverlayTest.kt` (new), `PauseSoundNavigationTest.kt` (new), `SecondaryButtonTest.kt`, `NavigationRecreationTest.kt`, `RoundFeedbackViewModelTest.kt`
- Screenshots: `docs/verification/T-037/`

### Checks and results

- Test first: the new device tests failed 11 of 11 before the change.
- `./gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug`: build successful, 311 unit tests with 0 failures and 0 skipped, lint 0 errors and 37 warnings, none from the new code.
- Device (`emulator-5554`, API 34): 104 of 104 pass.
  - 43: `PauseOverlayTest` (9), `PauseSoundNavigationTest` (3), `FeedbackNavigationTest`, `MusicNavigationTest`, `ModeEntryNavigationTest`, `MdasNavigationTest`, `NavigationRecreationTest`, `SecondaryButtonTest`
  - 50: the Classic and Math Fruits screen, layout, lifecycle and cricket tests
  - 11: `ResultsOverlayTest`
- The first run of the 43 had 2 failures:
  - `classicAndUnderlyingHardSurviveRecreation`: expected one "CLASSIC APPLE" and found two, because the card now has its own chip.
  - `SecondaryButtonTest.focusShowsARing`: a focus ring showed before the test asked for focus. It passed alone, with its class, after `NavigationRecreationTest` and in the full rerun. The test was not changed. Cause unknown; probably focus state left by an earlier test.
- By hand: a real Classic round was paused, both switches turned off, resumed and paused again. The board and score did not change, Settings showed both off, and both were turned back on. The saved file is byte for byte as before.

### Changed checks

- `cardButtonsAreAsWideAsTheLimeButton` is now `cardButtonsFillTheCardAsOneRowAndOnePair`. The design removes the 224 dp buttons. It checks that RESUME fills the card and that RESTART and HOME share that width equally, 10 dp apart.
- `NavigationRecreationTest` now expects exactly two "CLASSIC APPLE" (screen and card).
- The new `switchingWhilePausedStaysSilentUntilResume` unit test guards behaviour that already existed, so it passed without an app change.

### Differences from the pictures

- The snake is drawn by the game's renderer. Lost lives use the game's outline heart.
- The dim behind the card is now the design's colour at 72 % (was black at 65 %).
- With large text the RESTART, HOME and switch words shrink to stay on one line.
- The switches have no pressed look, only a focus ring.

### Not run and open points

- The full device suite (not asked for), a physical phone and TalkBack by ear.
- The pause card does not show "Could not save". The task does not ask for it; Settings still shows it.
