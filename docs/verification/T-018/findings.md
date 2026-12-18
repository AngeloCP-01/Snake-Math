# T-018 findings

The matched course passed its focused API 34 test. The debug renderer counted the expected work for one and two copies. The measured question is whether a 32-cell snake repeatedly loses presentation pacing on the Samsung while spanning an edge. That comparison is pending.

| Check | Evidence |
|---|---|
| Checkout preservation | [Verified snapshot](receipts/baseline.json) of 9,254 input files, pending patch, index and status. T-017 board manifest and all 616 image hashes verified. |
| Course TDD | [Expected failure](receipts/course-red.log) named all four missing arguments. [Passing run](receipts/course-green.log) used the real engine through 224 moves per placement and verified direction, relative body, crossing order, per-axis spans, cadence and fixed apple. |
| Work measurement | [Native count check](receipts/work-counts-green.log) covered one and two copies, ordinary defaults and Classic scope. [Archived build](receipts/visit-1/apk-identities.json) has 112 passing JVM tests and lint with zero errors and 30 warnings. [Release isolation](receipts/visit-1/release-isolation.json) passed. |
| Preliminary native suite | [API 34 suite](receipts/preliminary-pair/T018ApiFirst/native.json) recorded 25 active methods and three named opt-in skips. With the phase companion, the matched-phase tests passed at reduced resolution and the legacy seam pixel test passed on its native-resolution rerun. |
| Preliminary replays | [30 seconds at native resolution](receipts/T018ApiFirst-1/result.json) and [50 seconds at half resolution](receipts/T018ApiReduced1/result.json) both failed the checked movement minimum. The last observed commit ordinal was 77 and 105 respectively, starting from ordinal 31. Original emulator size and density were restored after the reduced attempt. |
| Host regression tests | [Offline suite](receipts/offline.log) covers exact receipt crossings, replay facts, lap phases, coverage minima, cut-draw boundaries, weighted pacing, visit deadlines, refresh, single writer, and recovery around a failed APK restore. |

The raw preliminary traces contain a one-copy interior board and debug work records. Both fixture receipts failed and remain outside the comparison.

A later 110-second interior run reached 199 checked commits. The trace exposed one additional commit as the fixture timeout expired. [Boundary failure](receipts/deadline-red.json). Its first 13 chunks had 400 drawings with complete operation counts and 338 joined display gaps. Those numbers diagnose the instrumentation path. The run remains excluded from qualification.

The deadline-corrected interior replay reached 215 checked commits. Its analyzed trace contained 458 complete draw records and two open slices without complete counts. The [full result](receipts/deadline-pair/T018ApiDeadline/inside.json) retains the display gaps and treats both counts as missing. The next APK pair adds an independent completion stamp captured in memory. [Failing boundary regression](receipts/completion-red.log) · [Passing host checks](receipts/offline.log)

The stamped [interior qualification run](receipts/visit-1/T018ApiStampRetry/inside.json) checked 169 moves and observed one copy throughout. It counted 313 eligible draws and had zero unproven missing counts. One draw had no confirmed presentation and its completion stamp was 6.2965 ms past the trace boundary. The host excluded that draw from operation totals. API 34 timing is qualification evidence, and the Samsung comparison has separate exposure requirements.

The [exact-pair native and route qualification](receipts/visit-1/qualification.json) passed all four placements. The APK pair supplied 26 active native results and three opt-in skips. The display settings were read back after qualification. [Native methods](receipts/visit-1/T018ApiStampRetry/native.json) · [Display restoration](receipts/visit-1/T018ApiStampRetry/display.json)

| Placement | Checked moves | X / Y crossings | Observed copies | Unproven missing counts | Proven draw cuts |
|---|---:|---:|---:|---:|---:|
| Interior | 169 | 0 / 0 | 1 | 0 | 1 |
| Horizontal wrap | 182 | 4 / 0 | 2 | 0 | 0 |
| Vertical wrap | 156 | 0 / 3 | 2 | 0 | 0 |
| Two-axis wrap | 132 | 3 / 2 | 4 | 0 | 1 |

The [ordinary Classic launch](receipts/visit-1/ordinary-input.json) verified six queued and seven rejected swipes using the same pair. The host waited for the actual Classic board before arming the trace.

The [two Samsung connection checks](receipts/samsung-ledger.json) used 0.203 seconds of the diagnosis allowance. ADB could not find the registered SM-A366U. The writer stopped before package or setting changes. All eight registered slots remain unused. Visit two has used zero seconds.

## Vivo Y04 diagnosis on 2026-12-15

Dev switched T-018 to the connected Vivo Y04 (V2430) and confirmed a fresh 20-minute diagnosis allowance with up to 40 minutes for a supported candidate. The writer identified the phone at 60 Hz, backed up both starting APKs, and verified the installed API 34-qualified pair. [Device and budget decision](../../decisions/DD-032-t018-vivo-diagnosis.md) · [Vivo ledger](receipts/vivo-ledger.json)

| Attempt | Outcome | Result at exit |
|---|---|---|
| First setup | The on-device legacy screenshot instrumentation exceeded its 100-second command timeout. | Both starting APK hashes and settings verified at 124.531 seconds cumulative. |
| Setup retry | The required matched-phase board test exceeded the 37.6-second window left after reserving the registered runs and restoration. The legacy suite had already passed on API 34. | Both starting APK hashes and settings verified at 181.375 seconds cumulative. |

All eight Vivo slots remained unattempted. With 180 seconds reserved for restoration, 838.625 seconds remain before the collection cutoff. The existing eight-run estimate is 848 seconds before another setup or board check. The diagnosis is partial and provides no measured trigger for a candidate. [Registered series](receipts/visit-1/vivo/series.json) · [Run status](receipts/visit-1/vivo/analysis-status.json) · [Decision](receipts/visit-1/vivo/decision.json)

## Fresh Vivo diagnosis on 2026-12-15

The earlier ledger showed the Vivo asleep when setup reached instrumentation. The writer checked for an awake display before and after installation and temporarily extended the screen timeout. The matched-phase test passed in 26 seconds, and all eight reference captures finished in the approved order. Collection ended at 809.391 seconds. A process name containing spaces exposed a recovery parser bug. The writer resumed in recovery mode and verified both original APK hashes and both original display settings. Total active time was 913.873 seconds of 1,200. [Phase check](receipts/visit-1/vivo-retry/vivo-matchedPhasesUseTheActualReferenceCopies.log) · [Vivo ledger](receipts/vivo-retry-ledger.json) · [Recovery regression](receipts/vivo-recovery-green.log)

| Pass | Placement | Checked commits | Eligible seconds after lead-in | Matched lap positions | Parse-clean chunks | Whole-run p95 (ms) |
|---:|---|---:|---:|---:|---:|---:|
| 1 | Interior | 287 | 13.52 | 51 | 2/11 | 49.86 |
| 1 | Horizontal wrap | 265 | 38.62 | 90 | 7/11 | 66.53 |
| 1 | Vertical wrap | 253 | 47.06 | 75 | 9/11 | 66.26 |
| 1 | Two-axis wrap | 217 | 46.31 | 92 | 9/11 | 83.12 |
| 2 | Two-axis wrap | 229 | 35.72 | 73 | 6/11 | 83.15 |
| 2 | Vertical wrap | 236 | 45.87 | 92 | 8/11 | 66.51 |
| 2 | Horizontal wrap | 271 | 43.57 | 71 | 7/11 | 66.64 |
| 2 | Interior | 287 | 64.44 | 96 | 11/11 | 49.88 |

Only the second-pass interior met the full coverage gate. All eight runs had complete operation counts for eligible draws. The two-axis whole-run p95 was approximately 83 ms in both passes, compared with approximately 50 ms in the interior. These unweighted observations come from unequal exposure. A position-matched diagnosis requires at least 224 commits, 45 eligible seconds after lead-in and all 96 lap positions per run. The comparison remains partial and the candidate allowance is unused. [Capture register](receipts/visit-1/vivo-retry/series.json) · [Per-run coverage and metrics](receipts/visit-1/vivo-retry/analysis-status.json) · [Decision](receipts/visit-1/vivo-retry/decision.json)

Dev watched the replay and reported visible freezes during wraps and minimal freezes away from the borders. The parse-clean portions of the six wrap captures contained 18 frame gaps longer than 500 ms, nine in the two-axis runs. The parse-clean portions of both interior captures contained zero gaps above 500 ms. This agrees with Dev's observation. Unequal coverage limits comparisons of freeze frequency and leaves the cause unconfirmed. [Capture metrics](receipts/visit-1/vivo-retry/)
