# T-008 verification

Implementation was prepared on `feature/m3-snake-renderer`, base `73cb1078be4c9fcaf42ff360d2ae220a0b174710`. Acceptance remains partial for unavailable API34 tablet/API23 coverage and measured emulator frame cost. Dev explicitly replied **“Accept appearance” on 2026-11-29** after reviewing the corrected phone curve and tablet body/labels, then explicitly authorized commit, push and merge into `main`. Signing/distribution remains outside this work.

## Authorization and environment

P-008 agreement and separate T-008 approval are recorded on 2026-11-29. Selected `sol-high`, inline; active thread `01a224c5-13a3-77f0-adb6-b656bb84d329` metadata confirms `gpt-6.1-sol`, effort `high`. Local Superpowers 7.0.1 execution/TDD/test-writing/verification/debugging/review resources were read from the installed Windows package. One fresh read-only review requested `gpt-6.2-astra`/high; its executed identity is independently unverified. [Review disposition](review.md).

Existing architecture/tracker and P-008/T-008/DD-016/DD-017 planning edits were preserved. Engines, models, shipping navigation and build configuration have no source diff. API23 minimum/36 target, AGP9.4.0, Compose BOM2025.11.01 and Java bytecode target17 are unchanged. Gradle uses installed Studio JBR25. Atlas source/destination SHA-256 is `4cb179135f1d06e1e20bcc23a7bbe640101a5a96d44572a231ff0c2f1f315795`.

## Baseline and final checks

Baseline assembly/JVM/lint passed in 1m 50s: 38 JVM tests (task up-to-date), lint 0 errors/20 existing warnings. Initial sandbox AGP initialization failed at `C:\.android`; approved reruns used existing caches. No product fix was made for that environment failure.

| Check | Evidence |
|---|---|
| Complete JVM suite |69 tests, zero failures/errors: [post-cache build](post-cache-build.log), [latest build](final-build.log), XML under `reports/final-build/`; unchanged later checks may be up-to-date |
| Debug/test assembly and lint |Latest build passes; lint 0 errors/26 warnings (20 baseline + 6 optional KTX suggestions). Resource invalidation warnings fixed |
| Publication preflight |Fresh debug/test assembly, full JVM task and lint pass in 23s: [log](publication-build.log), XML under `reports/publication-build/`; unchanged test outputs are up-to-date. The initial sandbox failure at `C:\.android` is retained in [environment receipt](publication-sandbox.log) |
| Merged main verification |Debug/test assembly, full JVM task and lint pass in 1m16s: [log](publication-main.log), XML under `reports/publication-main/`; 69 tests remain up-to-date, lint 0 errors/24 warnings ([full lint report](publication-main-lint.txt)) |
| Full API34 phone regression |Final62/62 passes: [final-complete.log](final-complete.log), XML under `reports/final-complete-native/`; complete build succeeds in 5m 59s |
| API34 phone at 200% |Final unchanged confirmation10/10 in 35.337s: [log](final-phone-200-confirm.log), [metadata](final-phone-200-confirm.json) |
| API36 tablet at 200% |Final10/10 in52.532s, including cache rendering, resize and repeated resume/Play/recreation: [log](final-tablet-200-scroll.log), [metadata](final-tablet-200-scroll.json) |
| Release isolation |Final artifact inspection passes: [method/results](release-isolation.md), [machine summary](release/summary.json), raw outputs under `release/` |
| Frame timing |30s each ordinary/dense on both profiles, plus pre-cache tablet samples: [results](performance/README.md). Budget not met; [ISS-013](../../issues/ISS-013-renderer-dense-frame-cost.md) remains open |

`run_checks.ps1` saves Gradle logs/XML using existing dependencies (`--offline`). `run_native.py` invokes actual AndroidJUnitRunner and restores original font settings, including deletion when initially unset. A temporary grouped Gradle class filter selected only head2 tests: `cached-native-phone.log` is not ten-case evidence. Direct ADB ten-case receipts and the full Gradle suite are authoritative.

## Staged RED→GREEN

| Capability/correction | RED | GREEN |
|---|---|---|
| Board/history/Classic adapter |Missing interfaces, compiler output in session |Focused10/10,1m3s; later full suites |
| Rounded route/wrap/heading/tail projection |[Geometry RED](geometry-red.log), initial stderr logging interrupted |[Geometry GREEN](geometry-green.log),7 tests |
| Native head crop/cleanup/feather |[Head RED](head-red.log) |[Head GREEN](head-green.log),2/2; actual atlas source/face alpha comparison |
| Rectangular clip/layers/seam copies |[Canvas RED](canvas-red.log) |[Canvas GREEN](canvas-green.log), initial3/3 |
| Deterministic scenes/playback |[Viewer RED](viewer-red.log) |[Viewer GREEN](viewer-green.log), initial7/7 |
| Negative lifted destination |[Regression RED](fixtures-negative-red.log) |Floor conversion; retained by full JVM suite |
| Two-digit metrics/head-free labels |[Labels RED](labels-red.log) |[Labels GREEN](labels-green.log), reference50px/19px typography |
| Label containment/reviewed fixtures |[Review RED](final-review-red.log) |[Review GREEN](final-review-green.log): balanced transform, no completed-board fruit, valid incoming LEFT headings |
| Pose-lifetime interior cache |[Cache RED](cache-red.log) |[Cache GREEN](cache-green.log),3 cache +7 geometry tests; same28 ribbons/.04 sampling |

Native clock coverage includes three explicit Play/Pause/resume cycles, expected single-clock phase advances, background freeze and recreation while playing. Phone diagnostics pinpointed scrolling an off-screen control while the clock was frozen. Scrolling/layout now synchronizes while paused before the controlled-clock portion; automatic advancement is restored before Android recreation and in `finally`, with a120s method bound. Corrected native phone/tablet confirmations pass; no production clock change was needed.

## Native captures and visual decision

Dev launched/confirmed devices through Studio: API34 phone `emulator-5554` (1440×3120,density560) and API36 Pixel Tablet `emulator-5556` (2560×1600,density320). Dev clarified no API34 tablet exists locally. ADB alone is not Studio-visibility evidence. Captures show portrait phone/landscape tablet and fixed12×16/20×16 grids. [ISS-011](../../issues/ISS-011-renderer-native-acceptance-coverage.md) retains missing API34 tablet/API23 coverage.

`capture_native.py <serial> <profile> --matrix` saves binary-safe PNGs with API/density/font metadata. All matrix images use phase.5, interval0 except curve interval7. Geometry tests cover all requested phases on both profiles; these are representative native stills.

| Scene | Phone | Tablet |
|---|---|---|
| Straight |[PNG](captures/phone-straight-right-i0-p0.5.png) |[PNG](captures/tablet-straight-right-i0-p0.5.png) |
| Curve |[PNG](captures/phone-clockwise-i7-p0.5.png) |[PNG](captures/tablet-clockwise-i7-p0.5.png) |
| Neck/tail detail |[PNG](captures/phone-neck-tail-detail-i7-p0.5.png) |[PNG](captures/tablet-neck-tail-detail-i7-p0.5.png) |
| Short |[PNG](captures/phone-short-i0-p0.5.png) |[PNG](captures/tablet-short-i0-p0.5.png) |
| Head wrap |[PNG](captures/phone-head-right-i0-p0.5.png) |[PNG](captures/tablet-head-right-i0-p0.5.png) |
| Tail wrap |[PNG](captures/phone-tail-right-i0-p0.5.png) |[PNG](captures/tablet-tail-right-i0-p0.5.png) |
| Corner/two-axis wrap |[PNG](captures/phone-corner-wrap-i0-p0.5.png) |[PNG](captures/tablet-corner-wrap-i0-p0.5.png) |
| Growth |[PNG](captures/phone-growth-i0-p0.5.png) |[PNG](captures/tablet-growth-i0-p0.5.png) |
| Lethal freeze |[PNG](captures/phone-lethal-i0-p0.5.png) |[PNG](captures/tablet-lethal-i0-p0.5.png) |
| Labels/crossing |[PNG](captures/phone-crossing-labels-i0-p0.5.png) |[PNG](captures/tablet-crossing-labels-i0-p0.5.png) |
| Repeated |[PNG](captures/phone-repeated-i0-p0.5.png) |[PNG](captures/tablet-repeated-i0-p0.5.png) |

Details are lossless, unscaled `System.Drawing.Bitmap.Clone` crops of curve screenshots: phone `(900,900,350,360)`, tablet `(1060,750,390,390)`. Native pixels are preserved; no AI or browser render substitutes for evidence. The v3 reference governs character/joins; written acceptance governs native field/frame/wrapping. Corrected stills were inspected and Dev accepted appearance. Frame-budget acceptance is separate.

## Retained failures/limits

- Kotlin receiver, PowerShell stderr/scalar arguments and capture-launch validation were corrected. Gradle can remove the APK after connected testing; invalid Launcher captures were replaced after reinstall. The capture helper now rejects launch errors.
- The first Canvas run reports 2h 39m 54s and a later phone run 4h 36m 48.84s with long interruptions of unknown cause. These are not frame timing or established whole-unit wait totals.
- One interrupted phone run returned a black corner sample; unchanged ten-test confirmation passed. [ISS-014](../../issues/ISS-014-renderer-black-capture-after-interruption.md) records it without inventing a GPU/PixelCopy/app cause. Earlier “Process crashed” output from an agent-stopped test is explicitly induced termination.
- Single-cell synthetic ordinary interpolation remains a deferred minor ([ISS-012](../../issues/ISS-012-single-cell-render-interpolation.md)); engine/approved animated fixtures start at least two cells.
- API23/API34 tablet, physical/release performance and inherited M1 acceptance remain unverified. ISS-006/ISS-009/ISS-010 are not closed incidentally.

[Worklog](../../worklog/T-008-2026-11-29.md) carries whole-work-unit accounting and handoff. No M4 playable integration is included.

## Publication

Dev authorized commit, push and merge on 2026-11-29. Implementation commit [`fb64e3d`](https://github.com/AngeloCP-01/Snake-Math/commit/fb64e3d6938e754edc345754bc020f77542de452) was pushed to `feature/m3-snake-renderer`, fast-forwarded into `main`, verified there, then pushed to `origin/main`. `git ls-remote` confirmed both remote heads at that exact implementation commit before this receipt update. No force push or conflict resolution was needed. Historical implementation lint receipts reported 26 warnings; the fresh merged-main analysis reports 24, including the same six optional KTX suggestions. Counts are retained per run; no production source changed during publication. This integration does not close the recorded device/performance gaps.

Publication whitespace checks included newly staged receipts. Windows console output had duplicated carriage returns and trailing blank lines in 24 UTF-8 evidence files; those formatting artifacts were normalized while preserving their data and binary/UTF-16 logs. The complete staged diff then passed `git diff --cached --check`.
