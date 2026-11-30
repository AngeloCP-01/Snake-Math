# T-009 verification — implementation complete, acceptance partial

Session B began 2026-11-29 on feature/m4-classic-gameplay, base 4e0107fdc64e86c0af735a04e08b112bfa0d4d9f. Thread turn_context confirms gpt-6.1-sol/high. Superpowers 7.0.1 local execution/TDD/test-writing/verification/debugging resources read; inline execution. Dev confirmed both connected emulators visible in Studio. At the implementation handoff no commit/publication was authorized. On 2026-11-30 Dev subsequently authorized review and commit/push/merge after passing tests; **publication and main integration are now verified** under [publication](publication/), including focused corrections, 92 JVM passes and 87 fresh native product passes plus 2 opt-in assumptions. Acceptance remains partial. Earlier receipts below remain historical results of their exact source/APK.

Baseline: baseline-authorized.log passes assembly/JVM task/lint; 69 JVM XML tests up-to-date, 0 lint errors/26 warnings (baseline-lint.txt). Initial baseline.log records sandbox wrapper lock failure. coroutines-baseline.log resolves 1.8.1; explicit runtime and test use that version, ViewModel Compose stays 2.9.4.

RED: session-red.log runs 21 tests/16 expected assertions against inert owner/tracker interfaces. ui-red-and-owner.log adds lifecycle-attachment RED (91 total/1 failed). owner-green-final.log passes all 91 JVM tests. First session-green.log was interrupted: test cleanup ran after runTest scheduler drain; cleanup moved inside finally. ui-red-native.log loaded an outdated APK after the earlier build stopped on JVM RED; not valid screen RED. ui-red-native-corrected.log runs 12 intended native tests/10 failures against inert screen/input bindings.

Inherited ISS-010–ISS-014 and M1 coverage remain open. The inspected local AVD inventory has Pixel 6 Pro API34, Pixel 7 Pro API34 and Pixel Tablet API36; no API23 AVD. Dev explicitly accepted native phone/tablet appearance including Pause/results on **2026-11-30**. Session B spans 2026-11-29–30 in the same conversation. Overall acceptance remains partial for API23 and unresolved frame cost/focus ANRs. Dev requested a [separate follow-up proposal](../../requirements/P-010-classic-performance-and-anr-diagnosis.md); it is a draft, not implementation approval.

## Verification receipts

| Check | Observed result / receipt |
|---|---|
| Baseline | [Build](baseline-authorized.log): assembly/JVM task/lint successful; 69 JVM XML tests up-to-date, 0 lint errors/26 warnings |
| Owner/input JVM contracts | [Initial RED](session-red.log): 21 cases/16 assertion failures; [stale lifecycle RED](ui-red-and-owner.log): 91 cases/1 failure; [GREEN](owner-green-final.log): full 91-case suite successful |
| Initial native UI/input RED | [12 cases/10 expected failures](ui-red-native-corrected.log) against inert screen/input implementations |
| Initial route/navigation RED | [19 cases/10 failures](route-red-native.log) against the inert route/Classic placeholder |
| First integrated native attempt | [31 cases/5 failures](classic-phone-green.log), all in navigation tests that did not first establish destination composition or looked for background text hidden by Pause semantics; failures retained |
| Tablet compact logo | [RED](logo-red-corrected.log); restored logo is covered by later passing layout runs |
| Pre-review complete phone suite | [Gradle connected run](final-phone-connected.log) succeeds; [raw XML](reports/final-phone/) has 82 cases: 80 passing product tests and 2 opt-in assumptions. UTP represents the assumptions as `<failure>` elements, while Gradle recognizes them as skips; they are not claimed as passes |
| Review layout regressions | [Board-origin RED](board-origin-red.log) reproduces a 61px phone board shift; [physical-scroll RED](overlay-scroll-red-bounded.log) cannot reveal HOME. The earlier [scroll fixture](overlay-scroll-red.log) failed its setup precondition and is not defect proof |
| Review fixes | [13/13 native GREEN](review-fix-green.log): stable production board/contact, physical card scrolling, first-heading/new-interval pixel comparisons, terminal Back, actual Activity background/recreation and exact freeze/explicit resume |
| Pixel assertion mutation proof | [Two deliberate draw faults fail both pixel checks](frame-guards-red.log); [experiment](frame-mutation-experiment.log) verifies expected RED. [Matching source hashes](frame-mutation-restoration.json) establish byte-for-byte restoration |
| Restored build/JVM/lint | [Restored build](final-restored-build.log) succeeds after mutation restoration; the later final JVM/lint receipts are listed below |
| Saved-task new-process Home | [Four tablet case receipts](process-restart-tablet/receipts.json): READY, RUNNING, explicit Pause and actual GAME OVER; old/new PID differ and each task is retained. Saved STOPPED state, Home relaunch and next MDAS Easy have distinct XML/PNG receipts |
| Complete post-review phone suite | [Successful connected run](final-phone-after-review.log), [XML](reports/final-phone-after-review/): **87 cases = 85 product passes + 2 opt-in assumptions**, zero product failures. Later compact-rule-copy changes have their own affected checks below |
| Final build/JVM/lint | [Latest readiness/harness build](final-harness-ready-build.log): assembly/debug-test assembly/JVM task/lint successful; **91 matching JVM XML passes**, latest lint **0 errors/29 warnings**. JVM task is up-to-date in the latest build; the earlier [post-compact-source build](final-accessible-build.log) executed the changed-source checks. [JVM XML](reports/final-jvm/), [lint](final-lint.txt), [artifact hashes](artifact-hashes.json), [normalized counts](counts.json) |
| Required copy at 200% | [Phone RED](phone-200-copy-red.log) established missing rule instructions; required copy/compact typography fix passes [final phone 200%](final-phone-200.log): **38 product passes + 1 capture assumption** |
| Tablet 200% | [Affected suite](final-tablet-200.log): **38 product passes + 1 capture assumption**; after the rule-copy fix, [four layout cases](final-tablet-compact-layout.log) pass, including compact/resized fit and physical scrolling |
| Real classification/orientation | [Phone metadata](profiles/phone.json): **12×16**, 102.5px square cells, portrait 1440×3120. [Tablet metadata](profiles/tablet.json): **20×16**, approximately 82.05px square cells (rounding difference <0.02px), landscape 2560×1600. Opposing Android user-rotation attempts retain each policy; settings restored |
| Production-240ms frame cost | [Performance evidence](performance/README.md): controlled playback samples and retained failed/incomplete attempts; these do not establish release/physical smoothness |
| Measurement-fixture setup/cleanup | [Final readiness/harness build](final-harness-ready-build.log) covers test-only synchronization with real foreground eligibility and direct Main pause instead of waiting for idle during continuous rendering. Production APK behavior is unchanged. Three opt-in fixtures pass; phone-short fails at its final null screenshot. These outcomes are separate from product regression counts |

Counts describe their own runs and are not added together as unique tests. Opt-in capture/measurement assumptions are not product passes. The complete phone suite preceded the compact-copy fix; the final source has full JVM/lint and affected native checks. A later measurement-test-only change does not imply a fresh full connected run. See [review dispositions](review.md) for the exact single fix pass and intentional mutation/restoration evidence.

The refreshed final [lint report](final-lint.txt) has **0 errors / 29 warnings**, superseding the earlier observed 25-warning count. Its warnings include SDK/dependency update notices and existing resource/KTX suggestions. The pinned stack is unchanged; these notices do not authorize a toolchain migration. The final readiness/harness build is the latest build receipt.

## Native appearance and profile evidence

Dev accepted the linked phone/tablet captures on 2026-11-30. Each profile has READY, running, Pause, GAME OVER, BOARD COMPLETE and four-edge wrap captures at **1.0 and 2.0 font scale** under [captures](captures/). These are actual native engine/renderer screen fixtures. Running is frozen at phase 0.375, wraps at 0.5; collision/completion/long states are deterministic synthetic configurations on the full production board. They do not replace ordinary production navigation or saved-task evidence.

| Profile | READY | Pause | Results |
|---|---|---|---|
| API34 phone, 100% | [Image](captures/phone-1.0-ready.png) | [Image](captures/phone-1.0-paused.png) | [Loss](captures/phone-1.0-game_over.png), [completion](captures/phone-1.0-completed.png) |
| API34 phone, 200% | [Image](captures/phone-2.0-ready.png) | [Image](captures/phone-2.0-paused.png) | [Loss](captures/phone-2.0-game_over.png), [completion](captures/phone-2.0-completed.png) |
| API36 tablet, 100% | [Image](captures/tablet-1.0-ready.png) | [Image](captures/tablet-1.0-paused.png) | [Loss](captures/tablet-1.0-game_over.png), [completion](captures/tablet-1.0-completed.png) |
| API36 tablet, 200% | [Image](captures/tablet-2.0-ready.png) | [Image](captures/tablet-2.0-paused.png) | [Loss](captures/tablet-2.0-game_over.png), [completion](captures/tablet-2.0-completed.png) |

`verify_device_profiles.py` exercises fresh real Home→Modes→Classic entry and board semantic bounds minus the 14dp frame/clearance per side. The opposing `user_rotation` setting test is distinct from physical sensors or Android Studio rotation controls. Native layout tests resize their bounds; they do not prove a real OS multiwindow transition. Actual Activity recreation/profile retention is tested separately. No claim extends to API23 or T-008’s missing API34 tablet.

## Process diagnostics and reproduction

Run `verify_process_restart.ps1 -AdbPath <adb.exe> -Serial <device>` on a Studio-visible device. `-Cases classic-results` runs the focused case while retaining earlier receipts. Original T-006 procedure was adapted to real Classic phases; a force-stop is never substituted for the saved-task kill/relaunch assertion.

The initial [results attempt](process-restart-tablet.log) used 1ms shell swipes and never reached GAME OVER. A [corrected attempt](process-restart-results-corrected.log) was blocked waiting for Home's PLAY by an actual tablet focus ANR. Diagnostics are preserved in [ISS-015](../../issues/ISS-015-classic-tablet-focus-anr.md), including a full DropBox stack and actual screenshot. After clearing only the blocked app and stopping phone playback, the [isolated focused attempt](process-restart-results-isolated.log) passes. This does not identify or resolve the ANR's cause. Before-XML confirms score 10/no READY hint in the original RUNNING case, Pause in its explicit case, and GAME OVER in results.

PowerShell's JSON array wrapper was flattened without changing case data; [original nested serialization](process-restart-tablet/receipts-before-normalization.json) is retained. The script's subsequent array loading was corrected.

## Review and remaining acceptance

See the [single final read-only review](review.md). The reviewer resumed after a usage limit and completed the same context. Important findings were addressed in one fix pass; a second reviewer was not dispatched.

Available emulator evidence does not establish API23 compatibility or physical/release frame performance. Dev’s appearance acceptance is recorded above. Existing M1/M3 limitations remain distinct. The [pre-review tablet captures](captures/pre-review-tablet/) are historical defect evidence, not final appearance acceptance.

The minor measurement-helper screenshot issue is deferred: its unqualified PNG is captured after the measurement Activity closes. Raw `gfxinfo` samples are collected during playback. The separately pulled fixture image is taken after the Pause command and can precede the overlay draw; the performance index labels that timing explicitly.

[Final device state](final-device-state.json) confirms both devices restored to font scale 1.0, user rotation 0 and accelerometer rotation 1; no game process/playback remains. [Record checks](records-check.json) cover local Markdown links and Python syntax. No emulator restart or publication was performed.
