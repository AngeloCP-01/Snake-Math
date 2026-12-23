# T-023 Classic cricket verification

[Approved task](../../requirements/T-023-classic-crickets.md) · [P-023](../../requirements/P-023-ambient-board-decorations.md) · [DD-037](../../decisions/DD-037-classic-cricket-rewards.md) · [DD-038](../../decisions/DD-038-classic-ambient-board.md)

Session B worked on `feature/t023-classic-crickets` at baseline `cb301c3f761a30cb58403463cd4f98f93e6dafe2` on December 21–22, 2026, Singapore time. The implementation is in the working tree. The baseline JVM report contained 118 passing tests and Gradle reused it.

## Stage evidence

| Stage | Red | Green and review |
| --- | --- | --- |
| Schedule and placement | Expected missing-rule snapshot and scheduling contract at JVM test compilation | 59 focused, 124 full JVM, zero failures. Independent spec and quality review approved. |
| Hops, catches and growth | Expected missing planned catch and growth contract. Once test scaffolding compiled, six hop assertions failed as intended. Apple displacement later failed when a replacement selected a reserved diagonal cell. | 76 focused, 141 full JVM, zero failures. Independent spec and quality review approved. |
| Foreground clock and launch isolation | Expected missing owner options, seed and clock contracts at JVM test compilation | 27 focused, 148 full JVM, zero failures. Independent spec and quality review approved. |
| Ambient drawing | Expected missing seeded grass, visibility and hop transforms at JVM test compilation | 5 focused, 153 full JVM, zero failures. Independent spec and quality review approved before final matrix. |
| Whole-diff review correction | The new top-row clearance assertion failed against the previous arc. | 7 focused, 155 debug JVM and 124 pacing JVM, zero failures. Scoped re-review confirmed the finding was addressed. |

Steps tested the 10,000 draw pairs, scarce placement, late wakes, 15,120 ms and 30,000 ms checks, 25,200 ms expiry, two-tick flight and stagger, seam catches, diagonal reservation conflicts, apple priority, deferred tail growth, completion, pause, retry and experiment isolation. The drawing tests use both logical board profiles. Full stage reports and review snapshots are retained in `.superpowers/sdd/T-023-classic-crickets/`.

## Build and variant checks

The default sandbox gave Java `user.home=C:\`, which led Gradle to a nonwritable wrapper lock under `C:\.gradle`. Pointing explicitly at the existing user cache reached the wrapper but hit a sandbox write denial on its lock. The normal cache was available to executions with automatic approval. The build configuration stayed as approved.

```powershell
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:assembleRelease :app:testDebugUnitTest :app:lintDebug --console=plain
.\gradlew.bat -PsmPacing=true :app:assemblePacing :app:assemblePacingAndroidTest :app:testPacingUnitTest :app:lintPacing --console=plain
```

Both final commands exited 0 after the top-row correction. Debug JVM passed **155** tests and pacing JVM passed **124**, with zero failures or skips. Both lint variants reported **zero errors and 33 warnings**, matching the T-022 warning count. The first integrated build reported three additional `UseKtx` warnings. The final source uses the same AndroidX Canvas helpers as the pacing artwork. A DEX string check found `ClassicAmbientDrawing` in each app APK and `PacingSprites` only in pacing.

## Native checks

Dev confirmed Pixel 6 Pro API 34 visible in Android Studio Running Devices. ADB reported `Pixel_6_Pro_API_34`, SDK 34, 1440 × 3120, density 560. Device verification was limited to Studio emulators and static board inspection.

| Phone check | Observed result |
| --- | --- |
| `.\gradlew.bat :app:connectedDebugAndroidTest --console=plain` | Exit 0. **112 product passes, seven expected opt-in assumptions, zero product failures.** AGP stores the seven `AssumptionViolatedException` cases as XML failures. The full run preceded the AndroidX drawing-helper cleanup, stills option and apex correction. The focused fixture below was rerun after those changes. |
| `.\gradlew.bat -PsmPacing=true :app:connectedPacingAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.acp.snakemath.core.ui.drawing.PacingBoardTest" --console=plain` | Exit 0 on the final APK, **4/4 passing**. |
| Final debug APK and test APK with `adb shell am instrument -w -e class com.acp.snakemath.feature.classic.ClassicCricketScreenTest -e t023Stills true com.acp.snakemath.test/androidx.test.runner.AndroidJUnitRunner` | **3/3 passing**. The controlled pair kept one partner after the catch, paused mid-hop, awarded 2 points, held the tail on both growth moves, froze the last valid snake on collision, and showed 2 on the results overlay before Retry. |
| Ordinary Home → Play → Classic | A right swipe moved the head through the right edge. The start and later stills show the same rightward heading and a head position on the far side of the seam. Back opened Pause, Resume returned to play, and Back paused again. |

The fixture stills show quiet grass, readable apples and one or two distinct gold targets at phone play size. The whole-diff reviewer saw the original top-row apex clip the cricket's face and antennae. The correction uses a 0.355-cell lift for hops that remain in row zero. Other hops retain the 0.58-cell lift. The corrected phone apex still shows the full silhouette above its ground shadow. Paused stills matched across an advanced clock, and the result still showed the earned score. Full phone XML, APK hashes and fixture stills are retained under `.superpowers/sdd/T-023-classic-crickets/`. [Original phone apex](stills/phone-top-edge-before.png) · [Corrected phone apex](stills/phone-top-edge-after.png)

Pixel Tablet API 36 remained unavailable for Session B. Dev was asked to switch to the tablet through Android Studio. The 23:32 SGT ADB check on December 22 listed only the phone. Session A subsequently completed the [tablet checks](#session-a-tablet-checks). [ISS-024](../../issues/ISS-024-tablet-visible-shading-pixel-parity.md) was outside the phone result.

## Session A independent verification

On December 22, 2026, Session A compared the working tree at `cb301c3` with Session B’s whole review and follow-up diff. All 18 app and test paths, including eight untracked files, matched the reviewed Git blob prefixes. All five APK hashes matched the post-fix record. The [Session A receipt](session-a.json) lists the full blob IDs, APK hashes, DEX checks, JVM totals and XML hashes for both profiles.

Review covered the first valid swipe, active time across pauses and late ticks, expiry after a committed catch, apple displacement, diagonal reservations, held-tail collision, completion and the single Canvas pass. Valid experiment runs bypass the ordinary owner. The pacing scenes still require a valid run ID. The top-row correction preserves the endpoints and full lift for flights entering or leaving that row. No further implementation findings arose.

The sandbox blocked the Gradle wrapper lock under `C:\.gradle`. The following runs used the normal user cache and exited 0. Both JVM test tasks ran again. The device commands targeted the sole connected emulator, the previously confirmed Studio Pixel 6 Pro API 34.

```powershell
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:assembleRelease :app:testDebugUnitTest --rerun :app:lintDebug --console=plain --offline
.\gradlew.bat -PsmPacing=true :app:assemblePacing :app:assemblePacingAndroidTest :app:testPacingUnitTest --rerun :app:lintPacing --console=plain --offline
.\gradlew.bat :app:connectedDebugAndroidTest --offline --console=plain
.\gradlew.bat -PsmPacing=true :app:connectedPacingAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.acp.snakemath.core.ui.drawing.PacingBoardTest" --offline --console=plain
```

| Check | Session A result |
| --- | --- |
| Debug, release, pacing and both test APKs | Built. All app APKs contain `ClassicAmbientDrawing`. Only the pacing app includes `PacingSprites` among the app APKs. |
| JVM and lint | 155 debug and 124 pacing passes, no failures or skips. Each lint report shows 0 errors and 33 warnings. |
| Final phone debug | 112 passes including all three cricket tests. The seven XML failures were the same seven opt-in assumptions as in Session B. No product failures. |
| Final phone pacing | All four `PacingBoardTest` cases passed. |
| Visual review | Inspected Session B’s ordinary ready and wrapped stills, controlled zero, one and two targets, paused and score-2 results, and both top-edge stills. The corrected silhouette fits inside the grid. Grass remains distinct from the apple, head and targets. |

A supplemental local Kotlin check drove the compiled debug engine for 250 seeded rounds per profile, stopping at collision or 600,000 active ms per round. It used independent seeds 231–234 for steering, apples, appearances and hops. It checked planned contact, tail occupancy, score, growth, absolute deadlines and disjoint reservations. All 136,406 phone and 169,099 tablet move attempts passed, including 455 catches and 6,242 delayed ticks in total. This checks logical profiles only. The temporary harness is in `app/build/T023Review.kt`.

No timing recording, replay series, qualification or physical-device automation ran.

### Session A tablet checks

Dev confirmed Pixel Tablet API 36 open in Android Studio after the phone runs. ADB identified `Pixel_Tablet`, API 36, 2560 × 1600, density 320. Session A used the same two connected commands above on the sole connected tablet across December 22–23, Singapore time. The [receipt](session-a.json) includes XML hashes and results for both profiles.

- Debug exited 1 with 111 passes, seven matching opt-in assumptions and one failure. `ClassicRendererExperimentTest.visibleShadingMatchesReferenceAcrossSeams` reported `Pixel mismatch at width=252.0.dp head=39 phase=1.0`. This is the exact [ISS-024](../../issues/ISS-024-tablet-visible-shading-pixel-parity.md) baseline. All three cricket cases passed.
- The pacing board suite exited 0 with all four cases passing.
- After reinstalling the verified debug pair, a separate focused run passed 3/3 and saved the controlled states below. These repeat the three cases from the full run.

```powershell
adb -s emulator-5556 install -r -t app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5556 install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s emulator-5556 shell am instrument -w -e class com.acp.snakemath.feature.classic.ClassicCricketScreenTest -e t023Stills true com.acp.snakemath.test/androidx.test.runner.AndroidJUnitRunner
```

The [ready board](stills/tablet-zero.png) shows faint edge grass. [Two targets](stills/tablet-two.png) are distinct from the apple and head. [One partner remains](stills/tablet-one.png) after collection. The [top-row hop](stills/tablet-top-edge-hop.png) fits above the ground shadow while the snake turns with both growth units spent. The [paused view](stills/tablet-paused.png) stayed pixel-identical while the test advanced time. The [results overlay](stills/tablet-results.png) and HUD both showed 2. Retry restored the initial state.

For ordinary play, Session A launched Home → Play → Classic without experiment options, swiped right and inspected [the start](stills/tablet-ready.png) and [the wrapped position](stills/tablet-wrapped.png). The head reached the left side moving right. Back paused play, Resume returned to play and Back paused it again.
