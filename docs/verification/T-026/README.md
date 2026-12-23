# T-026 verification

2026-12-23, `emulator-5554` (API 34, 1440 × 3120, density 560, font scale 1.0). Debug build of the uncommitted T-026 changes on top of `a36c778`. Every result below is from the implementing session.

## Real-app check (Task 3 Step 7)

The app was installed with `adb install -r -t`, not `installDebug`. No score file existed beforehand (`run-as com.acp.snakemath ls files/datastore`: no such directory). Rounds were steered with `adb shell input swipe`.

| Step | Result | Evidence |
|---|---|---|
| First launch | Home shows 0 and 0 | [01](01-first-launch.png) |
| Classic round, still running | Score 80, BEST 80 | [02](02-running-before-force-stop.png) |
| `adb shell am force-stop com.acp.snakemath` during that round | PID 16639 before, none after. `files/datastore/snake_math.preferences_pb` present, 49 bytes. | commands above |
| Reopen (`am start -W`: COLD) | Home and Modes show Classic 80, MDAS 0 | [03](03-home-after-force-stop.png), [04](04-modes-after-force-stop.png) |
| New round | Header shows BEST 80 before the first swipe | [05](05-new-round-shows-saved-best.png) |
| Lower round played to game over | FINAL SCORE 52, BEST SCORE 80. HOME then showed Classic 80. | [06](06-game-over-lower-score.png) |
| One recorded cold launch | Splash until about 6.3 s of the recording, then Home with 80 already in place. No dash and no blank number in the sampled frames. | [video](cold-launch.mp4), [frames every 40 ms](cold-launch-frames.png) |

The recorder fell back to 720 × 1280. Frames were sampled from the video, so a state shorter than 40 ms could be missed.

The emulator still holds Classic best 80 from this check.

## Checks

| Command | Result |
|---|---|
| `:app:assembleDebug :app:assembleDebugAndroidTest :app:assembleRelease :app:testDebugUnitTest :app:lintDebug` | Success. 228 unit tests, 0 failures, 0 skipped. Lint 0 errors, 34 warnings. |
| `-PsmPacing=true :app:assemblePacing :app:assemblePacingAndroidTest :app:testPacingUnitTest` | Success. 193 unit tests, 0 failures, 0 skipped. |
| `am instrument` on the class lists in the plan | 87 tests: 85 passed, 1 failed, 1 skipped by assumption. |

- **Failed:** `ModesLayoutTest.boundedModesFitAllNineProfiles`. See below.
- **Skipped:** `ClassicGameScreenTest.captureClassicStatesForNativeReview` (opt-in).

## Four-digit scores

| Screen | Result |
|---|---|
| Home, six sizes and text scales with 120/340 and 3170/3170 | Pass. Numbers stay on one line. |
| Classic header, four sizes at 1× and 2× text, up to score 1890 and best 3170 | Pass, including 320 × 504 at 2×. |
| Modes, 320 × 568 (viewport 320 × 504) at 2× text with 3170/3170 | **Fail.** The CLASSIC button is 40 dp high instead of 56 dp. Its label needs 55 px and gets 40 px. |

The test stops at its first failure. A temporary probe that collected every failure instead showed that this is the only failing profile and score combination of 27. The probe was removed. The screen was not restyled.

## Session A

The Modes failure is fixed. The score now stays on one line and shrinks slightly on the smallest phone at 2× text. [Picture](07-modes-320-large-text.png). Other results are in the [worklog](../../worklog/T-026-2026-12-23.md).
