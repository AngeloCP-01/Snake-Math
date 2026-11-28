# T-006 native verification

Date: 2026-11-28. Scope: bounded Modes and separate Difficulty entry from
[T-006](../../requirements/T-006-bounded-mode-difficulty-flow.md), including Dev's
[information-dialog revision](../../decisions/DD-014-mode-information-dialogs.md).
Implementation is verified on API 34; broader acceptance remains partial. This index
distinguishes native evidence from unperformed device/Studio/TalkBack checks.

## Final result

**Publication verification (2026-11-28):** Dev approved the native appearance and
authorized commit, push and a PR against `main`. Implementation [6c074ed](https://github.com/AngeloCP-01/Snake-Math/commit/6c074ed17b9f30ee454d77a723a2d98049a46fd4)
is pushed in [PR #5](https://github.com/AngeloCP-01/Snake-Math/pull/5); merge remains with Dev. An isolated export of the staged PR
tree, excluding the unrelated local toolchain files, passed app/test assembly,
**6 JVM tests, all 52 native tests and lint (0 errors / 19 warnings)**. See the
[fresh build log](pr-verification/build.log), [native results](pr-verification/native-suite.xml)
and [tested source blobs](pr-verification/source-blobs.json). The earlier implementation
run below had 20 warnings with the additional local resolver plugin present. Its
output remains historical evidence. Console/dump line-end padding was normalized for
Git whitespace checks; test results and app source were not changed by that cleanup.

- [Final build/suite](final-suite.log): app/test assembly, **6 JVM tests**, lint and
  **52/52 native tests across 13 classes** passed on the Studio-launched API 34 emulator.
  [Native XML](final-suite.xml) and both JVM XML reports are archived here. One Gradle
  worker was used to limit host memory pressure. Lint: **0 errors / 20 warnings**
  (version/target notices, unused resources/attribute and the existing icon notice).
- All nine finite size/font profiles pass for Modes, both information-dialog contents
  and each Difficulty selection. Exact control dimensions, sibling separation,
  full text layout, keyboard focus feedback, touch/keyboard dismissal, guarded
  navigation, latest same-turn selection and real Activity recreation pass.
- **24 native PNGs with matching hierarchies** cover reference 390×844/100% and all
  three real system-200% profiles. [Successful resumed capture](captures-resume.log),
  [device/window metadata](captures/device-observations.json), and matching
  [before](captures/settings-before.json)/[after](captures/settings-after.json) settings
  receipts establish restoration to 1440×3120px, 560dpi, font scale 1.0.
- [Saved-task receipts](process-restart/receipts.json): all four cases passed, retaining
  task **261**. Difficulty/Hard PID **16871→17721**, Modes/Hard **17721→18250**,
  Classic from Hard **18250→18847**, MDAS/Hard **18847→19452**. Each established a
  saved STOPPED Activity, killed only its background process with `am kill`, verified
  the old process absent and task retained, then relaunched Home and fresh MDAS/Easy.
  Twelve PNGs, matching hierarchies and four background Activity dumps accompany the
  receipts. [Script](verify_process_restart.ps1) contains the enforced preconditions;
  `process-restart.log` is empty because no command/error output was emitted.
- [Fresh read-only review and response](review.md): material focus findings resolved
  and verified in the final suite. No optional minor polish is deferred. Required
  preview states and target-separation assertions were completed within the task.

## Real window/font coverage

All captures use API 34, density 320dpi (**2px/dp**). App bounds below are Android's
reported `mAppBounds` in pixels at the selected-guidance snapshot; the full window
size is recorded separately. Native system bars/cutouts/taskbar differ from the
finite layout fixture's single 64dp allowance. These are overridden windows on one
AVD, not physical-device or universal-inset acceptance.

| Full window | System font | Orientation | Reported app bounds, px | Example |
|---|---|---|---|---|
| 390×844dp | 1.0 | portrait | `(0,78)–(780,1640)` | [Modes](captures/390x844-font-1-modes.png) |
| 320×568dp | 2.0 | portrait | `(0,53)–(640,1088)` | [Modes](captures/320x568-font-2-modes.png), [Medium](captures/320x568-font-2-difficulty-medium.png) |
| 390×844dp | 2.0 | portrait | `(0,78)–(780,1640)` | [Medium](captures/390x844-font-2-difficulty-medium.png) |
| 1024×768dp | 2.0 | landscape | `(0,71)–(2048,1416)` | [Modes](captures/1024x768-font-2-modes.png), [Medium](captures/1024x768-font-2-difficulty-medium.png) |

Visual inspection covered compact/max-text Modes, Hard/Medium, both full-copy dialogs,
the preserved compact Home, reference Modes, and tablet Modes/Medium. Text and actions
remain visible in those inspected views. [Final Modes](final-modes.png) and its
[hierarchy](final-modes.xml) show the app left running with original settings.

## Observed checks

- `baseline.log`: Gradle reported build success and resolved Lifecycle Compose **2.9.4**,
  but changing the catalog during that first lint snapshot caused quick-fix offset
  exceptions. This is not a clean baseline claim. `build-check.log` is the stable rerun:
  app/test APK assembly, six JVM tests and lint passed; the explicit dependency still
  resolves to **2.9.4**, with no runtime/toolchain upgrade.
- `controls-red.xml`: 2 tests, 2 expected failures against the old control dimensions
  and absent named Back. `controls-diagnostic.xml` identified a 55px paragraph in a
  50px decorative face at 200%. Measuring text in the full approved 56dp hit bounds
  corrected it. `controls-green.xml`: **2/2 passed**, including exact 224×56dp bounds,
  pressed/released stability and a named 48dp Back across widths/scales.
- `screens-red.xml`: 24 tests, 4 expected failures (empty Difficulty content, old
  Modes labels and scrolling). Home regressions in this initial run passed.
- `difficulty-green.xml`: **2/2 passed**. Selection/callback behavior and all
  320×568, 390×844 and 1024×768dp profiles at 1.0/1.5/2.0 with each selected level's
  full guidance. The finite viewport subtracts a 64dp inset allowance once; injected
  layout density is not the same evidence as a real Android font setting. Subsequent
  responsive spacing refinements also passed in the final suite.
- `modes-fit.xml`: first bounded composition failed at compact 150%.
  `compact-fit.xml`: tighter spacing still failed at compact 150%/200%, in both
  unavailable/injected-score states. Other seven profiles passed. The attempted
  combined filter executed **one Modes test only**, not Difficulty. [ISS-007](../../issues/ISS-007-bounded-entry-text-fit.md)
  records the failure; Dev then approved unchanged explanations in information dialogs.
- `dialog-red.xml`: 3 presentation tests, 1 expected failure because the explanation
  was still inline. `navigation-red.xml`: **23 tests / 13 expected failures** against
  the old direct MDAS host: 9/10 mode-entry cases and 4/5 recreation cases failed;
  all eight preserved shell navigation cases passed.
- `entry-first.xml`: **6 tests / 1 failure**. All three Modes layout tests passed:
  revised cards at all nine profiles, both dialog contents at all nine profiles,
  and inherited placeholder fit. Two presentation cases passed; focus after CLOSE
  failed. The comma-separated package filter ran Modes only. The fix waits for the
  Activity window to regain focus before requesting origin focus. `focus-green.log`
  then failed compilation because Espresso is absent; no behavior ran. The test now
  sends the real Back key using the existing Android test platform, without adding a dependency.
- `focus-outline-red.xml`: one keyboard-focus test failed with **zero changed pixels**.
  A contrasting focus outline was then added within stable bounds; that same test and
  separate keyboard/dialog paths passed in the final 52-test suite. A test-only key
  API opt-in compilation failure is retained in `focus-outline-red.log`; it is not
  counted as behavioral red.
- The interrupted reviewer found malformed Unicode in exact screenshot-helper labels.
  A resource-label check reproduced the mismatch, then passed for all six labels after
  using explicit Python Unicode escapes. This is script verification, not device proof.

## Remaining acceptance / limitations

- TalkBack spoken output/accessibility-focus return has not been manually verified.
  The tested focus is Compose input focus, with keyboard/D-pad mode and visible feedback.
- Two earlier capture attempts lost the expected screen; controlled selections and
  completed captures passed. Cause remains unknown in [ISS-009](../../issues/ISS-009-native-capture-interruption.md).
  Earlier logs/diagnostics and the resumed run's input trace are retained. No unproven
  navigation fix or attribution to user input is claimed.
- Inherited [ISS-006](../../issues/ISS-006-t005-native-acceptance-gaps.md) API 23/API 36,
  physical device/tablet, rotation, Studio sync/preview acceptance gaps.
  An API 34 emulator with overridden windows does not close those gaps.
- Dev approved the native appearance on 2026-11-28. Actual Studio sync/preview and
  physical/rotation checks remain open. Dev confirmed launching/seeing the emulator in Studio after its interruption;
  ADB alone is not treated as proof of an IDE view.
- Concurrent `settings.gradle.kts` / `gradle/gradle-daemon-jvm.properties` toolchain edits
  were not created by T-006 and were preserved. T-006 added only the explicit already
  resolved Lifecycle Compose dependency; no runtime version was upgraded by this task.

## Reproduction

Use the README's JBR/SDK/Gradle-cache setup, a device launched through Android Studio
Running Devices and `ANDROID_SERIAL` identifying it. No emulator is launched by these scripts.

```powershell
./gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug --console=plain --no-daemon
./gradlew.bat :app:connectedDebugAndroidTest --console=plain --no-daemon
python docs/verification/T-006/capture_native.py --adb <adb.exe> --serial <serial>
./docs/verification/T-006/verify_process_restart.ps1 -AdbPath <adb.exe> -Serial <serial>
```

The capture helper restores original size/density overrides and deletes an originally
unset font-scale key instead of writing `null`. Raw logs retain Windows PowerShell's
stderr wrappers and JBR's deprecation notices; success is determined by the actual
Gradle/test results, not those wrappers alone.
Completed UTF-16 console logs were normalized to UTF-8 for readability; their decoded
content was preserved and checked. No app source changed after the passing final suite.
