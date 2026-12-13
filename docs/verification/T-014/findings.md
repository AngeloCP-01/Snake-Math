# T-014 renderer findings

The API 34 rerun passed 30 active tests with two expected opt-in skips. The retained-board captures matched the reference pixel for pixel in fixed ready, straight, turn and seam poses. Moving poses reused static commands, and a resize caused one re-record with matching pixels. The first run had two screenshot infrastructure timeouts and a timeout after a swipe started continuous animation. The launch test advances its clock explicitly through the swipe assertion. [Rerun](receipts/native-api34-retry.log), [first run](receipts/native-api34.log)

The analysis query was exercised against the preserved ordinary-play trace. It linked the two known uploads to 11-cell DOWN frames with two copies, with trace loss still reported for that historical input. The run predates T-014 mode markers and cannot qualify as T-014 comparison exposure. [Original trace](../../trace/README.md#capture-20261205T212407), [prior interpretation](../../research/android-classic-rendering-performance.md#what-the-evidence-says)

The 60-second API 34 replay yielded 59.32 seconds of qualifying display exposure, including 1.99 seconds with one draw copy, 50.39 seconds with two copies and 4.40 seconds in head-crossing intervals. The short reference and retained-board captures both matched the APK mode and replay receipt. Retained mode recorded zero static draws during the unchanged moving layout. [API 34 qualification](receipts/api34-qualification.json)

The Vivo accepted the exact qualified APK pair with its original app install timestamp. The first long replay rejected external turns, and its 60-second trace chunks reached Perfetto’s slice nesting limit. A short follow-up qualified seven-second chunks for the controlled runs. [Vivo setup](receipts/vivo-device-setup.log), [first attempt](receipts/t014-vivo-ref-01/attempt.json), [ISS-022](../../issues/ISS-022-vivo-trace-slice-depth.md)

## Ordinary Vivo play through score 330

Dev reported several lags before losing at score 330. Across 134.75 seconds of eligible presentations at all observed lengths, there were 16 gaps over 100 ms and nine over 500 ms. Five of the nine met the upload signature. RenderThread was asleep for almost the entire associated upload in each case. [All-length metrics and slice evidence](receipts/t014-vivo-ordinary-01/ordinary-all-lengths.json)

Some chunks had unlocalized systrace parse errors. Restricting the analysis to chunks with zero reported systrace parse errors leaves 76.55 seconds and three upload signatures. Two of the five rows below come from import-affected chunks. [Parse-clean sensitivity check](receipts/t014-vivo-ordinary-01/ordinary-all-lengths-parse-clean.json)

| Snake length | Draw copies | Display gap | Associated upload |
| ---: | ---: | ---: | ---: |
| 15 | 4 | 1,962.43 ms | 1,895.63 ms |
| 15 | 4 | 1,962.32 ms | 1,877.44 ms |
| 18 | 2 | 1,579.86 ms | 1,501.22 ms |
| 18 | 2 | 1,895.95 ms | 1,836.06 ms |
| 36 | 6 | 1,995.62 ms | 1,916.93 ms |

For the same five gaps, the longest overlapping main-thread `postAndWait` slices lasted 1.56–1.97 seconds. The wait report includes the overlapping buffer and swap slices. The episode metrics retain the associated SurfaceFlinger timing. [Overlapping waits](receipts/t014-vivo-ordinary-01/overlapping-waits.csv)

The 10–12-cell target band yielded 0.78 seconds of qualifying exposure, all at 10 cells, with a maximum gap of 33.59 ms. The cold launch was recorded before the activity started. The first associated board presentation was at three cells and the five upload episodes occurred during warmed play at longer lengths. The recorded longer-length episodes establish recurrence during this playthrough. The draw operation and texture identity remain unresolved. [Target-band metrics](receipts/t014-vivo-ordinary-01/metrics.json), [cold launch](receipts/t014-vivo-ordinary-01/launch.log)

At 19 cells or more, equivalent to score 160 and above, the imported trace recorded 54 turns and 11 head-wrap commits. Five crossed the left or right edge and six crossed the top or bottom. These are observed counts from a trace with incomplete coverage. [Turn and wrap markers](receipts/t014-vivo-ordinary-01/score-160-plus-turns-and-wraps.csv)

## Controlled 11-cell reference

The three independent DOWN replays yielded 566.16 qualifying seconds. The reference included both copy counts, and head-crossing intervals were measured separately. The three gaps over 100 ms occurred in the final run. None crossed 500 ms. [Run 02](receipts/t014-vivo-ref-02/metrics.json), [run 03](receipts/t014-vivo-ref-03/metrics.json), [run 04](receipts/t014-vivo-ref-04/metrics.json)

Excluding chunks with reported systrace parse errors leaves 507.96 seconds. This excludes the three gaps over 100 ms, all from the first chunk of reference 04. The conservative subset still contains no upload signature. [Reference 04 parse-clean metrics](receipts/t014-vivo-ref-04/metrics-parse-clean.json)

| Run | Qualifying seconds | One copy | Two copies | Head crossing | Longest gap |
| --- | ---: | ---: | ---: | ---: | ---: |
| Reference 02 | 188.74 | 10.00 s | 165.42 s | 11.64 s | 66.24 ms |
| Reference 03 | 189.04 | 9.78 s | 165.87 s | 11.76 s | 66.53 ms |
| Reference 04 | 188.39 | 9.71 s | 165.64 s | 11.31 s | 232.80 ms |

The longer ordinary-play stalls have different lengths and copy strata from the controlled reference, so upload attribution remains inconclusive. The shading, silhouette clip and head bitmap comparisons each require a matched recurrence. All three were skipped under DD-025. The retained-board comparison proceeded independently with the complete renderer. [Decision](../../decisions/DD-025-vivo-renderer-investigation-scope.md)

## Static board on Vivo

The six runs supplied 187.09–188.52 seconds per run before the systrace sensitivity filter. After excluding chunks with reported parse errors, exposure was 167.47–184.60 seconds per reference run and 129.95–157.81 seconds per retained run. The reference emitted 10,157–11,144 trace-wide static markers per parse-clean run and the retained layer emitted zero. Native image parity and resize invalidation passed. [Static comparison](receipts/static-board-comparison.json), [API 34 native checks](receipts/native-api34-retry.log)

| Pair | Draw-recording p95, reference / retained | Display-gap p99, reference / retained |
| --- | ---: | ---: |
| 1 | 10.571 / 10.383 ms | 17.219 / 17.251 ms |
| 2 | 10.102 / 10.684 ms | 17.173 / 33.173 ms |
| 3, reference restored | 10.496 / 10.157 ms | 17.218 / 17.176 ms |

Keep the retained layer experimental. The parse-clean measurements show inconsistent recording gains, a slower display-gap p99 in pair 2 and limited exposure relative to the three-minute target. The six captures consumed 23.22 minutes of the protected 25-minute allocation. [Device budget](receipts/vivo-budget.json)

## Controlled 32-cell replay qualification

The updated companion completed 71 verified moves on API 34, with seven turns, four horizontal wraps and three vertical wraps. The trace associated 38.75 seconds with display presentations and included turns that crossed a seam. The original route also passed with this companion, producing 16.77 seconds. The app APK is byte-identical to the first qualified pair. [32-cell trace](receipts/t014-api34-two-axis/metrics.json), [default route](receipts/t014-api34-course-default/metrics.json), [APK identities](receipts/two-axis-apk-identities.json)

A later API 34 capture with the measured pair also confirmed `flat_clipped` in the launch identity, fixture and trace. It yielded 39.41 seconds with zero reported systrace parse errors. [Flat-shading trace](receipts/t014-api34-32-flat-01/metrics-parse-clean.json)

## Controlled 32-cell Vivo replay

The first reference completed 639 moves, 61 turns, 31 horizontal wraps and 30 vertical wraps. The broader analysis included 177.63 seconds of presentations, with 26 gaps over 100 ms. The subset with zero reported systrace parse errors includes 124.19 seconds, 20 gaps over 100 ms and all three upload episodes. Its display gaps were 49.87 ms at p50, 83.15 ms at p95 and 99.98 ms at p99. This course showed visible pacing problems at 32 cells. [Replay receipt](receipts/t014-vivo-32-ref-01/result.json), [frame metrics](receipts/t014-vivo-32-ref-01/metrics.json), [parse-clean metrics](receipts/t014-vivo-32-ref-01/metrics-parse-clean.json)

| Display gap | Associated texture upload | RenderThread asleep |
| ---: | ---: | ---: |
| 1,629.60 ms | 1,556.40 ms | 1,555.44 ms |
| 1,912.48 ms | 1,845.89 ms | 1,845.33 ms |
| 1,662.69 ms | 1,579.27 ms | 1,578.62 ms |

All three upload episodes were in straight DOWN movement with four draw copies. The turn and head-crossing intervals also included gaps over 100 ms, and their longest associated gaps remained below 500 ms. The first repeat was rejected when the fixture’s foreground or running-state check failed. Its trace and failure receipt were retained separately. [Reference metrics](receipts/t014-vivo-32-ref-01/metrics.json), [repeat failure](receipts/t014-vivo-32-ref-02/instrument.log)

Two chunks end with an unmatched draw and about 1.93 s and 1.67 s beyond the last qualifying presentation. These ends remain uncovered. [Review](review.md)

After reconnecting the Vivo on 2026-12-12, the same app and companion APKs completed a reference repeat with 678 moves and 65 turns. The parse-clean subset contained 144.87 seconds of exposure. Two upload signatures recurred in the same straight DOWN, four-copy stratum, with display gaps of 1.93 s and 1.66 s. Across the five reference gaps, the longest overlapping main-thread `postAndWait` slices lasted 1.61–1.90 s, while the corresponding overlapping `Record View#draw` durations were 8.87–19.36 ms. [Repeat](receipts/t014-vivo-32-ref-03/metrics-parse-clean.json), [main-thread overlap](receipts/32-cell-reference-main-waits.csv)

## 32-cell shading comparison on Vivo

The two `flat_clipped` attempts suppressed the shading path draws while keeping geometry preparation, the silhouette clip, spots, shadow and head. Both used the same APKs, course, length, 240 ms tick and 60 Hz display as the reference. Each completed 82 turns and 81 head wraps. [Flat 01 replay](receipts/t014-vivo-32-flat-01/result.json), [flat 02 replay](receipts/t014-vivo-32-flat-02/result.json)

| Run | Eligible seconds | DOWN straight, four-copy seconds | Display gap p50 / p95 / p99 | Gaps over 100 ms / 500 ms | Upload signatures |
| --- | ---: | ---: | ---: | ---: | ---: |
| Reference 01 | 124.19 | 34.14 | 49.87 / 83.15 / 99.98 ms | 20 / 3 | 3 |
| Reference 03 | 144.87 | 34.86 | 49.87 / 83.11 / 99.96 ms | 27 / 2 | 2 |
| Flat 01 | 157.96 | 38.73 | 16.64 / 33.19 / 33.54 ms | 0 / 0 | 0 |
| Flat 02 | 161.95 | 36.39 | 16.63 / 33.02 / 33.52 ms | 1 / 1 | 0 |
| Reference restored | 117.71 | 28.36 | 49.88 / 83.12 / 100.00 ms | 21 / 3 | 3 |

The table uses chunks with zero reported systrace parse errors. Across all reference runs, eight gaps of 1.63–2.00 seconds met the upload signature. Six occurred in the matched straight DOWN four-copy stratum over 97.36 seconds, versus zero in 75.12 seconds of flat exposure in that stratum. On Dec 12 alone, the two bracketing references had three matched signatures over 63.21 seconds. The restored run reproduced one on DOWN and two on straight LEFT and UP with four copies. The broader analysis also associated a 1.83-second upload gap with a LEFT turn and head crossing in a chunk with a reported parse error. [Comparison receipt](receipts/32-cell-shading-comparison.json), [restored reference](receipts/t014-vivo-32-ref-restored/metrics-parse-clean.json), [broader metrics](receipts/t014-vivo-32-ref-restored/metrics.json)

The controlled comparison implicates the shading draw workload in the upload-related stalls and routine pacing. Draw-recording p95 remained around 20–21 ms. App deadline-overrun p95 fell from roughly 253–272 ms across references to 35–38 ms in the flat runs. The results leave the texture identity and underlying wait unresolved. [Recording and deadline distributions](receipts/32-cell-shading-comparison.json)

Flat 02 still had a 1.73-second presentation gap in straight DOWN movement with four copies. The associated RenderThread frame spent 1.71 seconds in `eglSwapBuffersWithDamageKHR`, overlapping 1.69 seconds of the display gap. RenderThread was asleep for 1.707 seconds during the swap. The main thread also spent 1.71 seconds in `postAndWait`. The associated texture uploads ended before the gap. The wakeup source and cause of the swap wait remain unresolved. [Flat 02 metrics](receipts/t014-vivo-32-flat-02/metrics-parse-clean.json), [swap overlap](receipts/32-cell-flat-02-swap-overlap.csv), [thread states](receipts/32-cell-flat-02-swap-thread-states.csv)

Keep flat shading as a diagnostic. Its pacing still missed the 16.7 ms display interval, and the second run retained a separate multi-second stall. Trace import errors and capture boundaries limited exposure. The next planning session can compare a visually faithful shading implementation and investigate the swap wait. [Astra High handoff](handoff.md)
