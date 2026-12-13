# T-017 · Classic on Samsung SM-A366U

**Decision on 2026-12-13** — Keep reference as the default. Dev saw pauses in both runs. The corrected renderer preserved the tested pixels and skipped about a quarter of the shading paths. The short gameplay sample favored it on several measures, but the controlled replays did not show consistent improvement. The Vivo Y04 remains untested. [DD-030](../../decisions/DD-030-samsung-device-test.md) · [Registered series](samsung-attempts.json) · [Comparison and individual turns](receipts/samsung-comparison.json)

## Where play paused

Dev reached score 310 and reported pronounced pauses when wrapping and smaller, less visible pauses when avoiding wraps. This is a separate player observation. The captured queued turns reached length 26. Neither captured run supplied matched turns at 32+ cells.

An exploratory [wrap analysis](receipts/samsung-wrap.json) found **29 of 33 gaps over 100 ms while the body still crossed a border**, outside the head crossing and its neighboring moves. All 33 occurred at 19+ cells. In the table each entry gives eligible seconds and the number of gaps above 100 ms.

| Pose at the start of a gap | Reference | Corrected |
|---|---:|---:|
| Move before the head wraps | 2.03 s / 1 | 1.67 s / 0 |
| Head crossing | 2.68 s / 1 | 1.98 s / 0 |
| Next move | 2.28 s / 1 | 1.77 s / 0 |
| Earlier crossing still in the body | 22.03 s / 25 | 13.63 s / 4 |
| No crossing in the checked history or adjacent moves | 1.45 s / 0 | 0.47 s / 0 |
| Incomplete history or unknown pose | 5.08 s / 0 | 19.99 s / 1 |

[wrap_report.py](wrap_report.py) groups the same parse-clean gaps by the previous pose. Within each chunk, process, session and pause interval it checks the planned crossing and adjacent ordinals, then looks for a crossing in the preceding length minus one moves. A previous crossing proves the committed body spans a seam. Absence requires complete history. Priority goes to current crossing, then the move after, then the move before. Counts, exposure and gaps over 100 ms reconcile with each original run. This analysis came after player feedback and does not change the registered verdict.

All 28 long reference gaps started on upward motion with four board copies. The five corrected gaps started on downward motion with four copies in four cases and six in one. At length 19+ the reference spent 31.71 seconds at four copies and corrected spent 15.08. The routes and workloads differed. Under two seconds of confirmed clear play cannot establish causation or rule out pauses elsewhere. Three controlled replays had zero gaps over 100 ms despite spending almost all their time at four copies.

**Next experiment for review** — Hold snake length, timing, direction and device conditions steady. Compare repeated routes wholly inside the board, across one border and across both axes. Track the full interval until the tail clears the seam. Separate time spent recording drawing commands, waiting for display and advancing the game. [GameBoard](../../../app/src/main/java/com/acp/snakemath/core/ui/drawing/GameBoard.kt) draws shadow, body and head for every translated copy. The experiment only reduces selected shading work. Keep the visual gate before timing.

## Real turns

Dev reported **visible pauses** after each short run. No injected input. The [reference](receipts/t017-7e7d36c79c06-5-r2/metrics-parse-clean.json) and [corrected](receipts/t017-7e7d36c79c06-6-r2/metrics-parse-clean.json) ordinary captures lasted 100 and 105 seconds. Both met the ten-turn minimum. Of 21 and 33 traceable queued turns at 19+ cells, the first 12 per renderer at 19–24 and six at 25–31 matched at queue depth zero. Each timing entry below is median / p95 / worst in ms. With 18 samples p95 is the maximum.

| Interval | Reference | Corrected |
|---|---:|---:|
| Matched recognition to acceptance | 0.33 / 0.69 / 0.69 | 0.31 / 0.65 / 0.65 |
| Matched recognition to affected plan | 73.94 / 280.11 / 280.11 | 117.60 / 247.02 / 247.02 |
| Matched recognition to first displayed turn | 280.28 / 435.19 / 435.19 | 201.19 / 360.50 / 360.50 |
| All eligible 19+ recognition to acceptance | 0.33 / 0.69 / 0.78 | 0.29 / 0.58 / 0.65 |
| All eligible 19+ recognition to affected plan | 75.20 / 280.11 / 286.17 | 130.66 / 247.02 / 270.73 |
| All eligible 19+ recognition to first display | 285.61 / 409.28 / 435.19 | 237.65 / 360.50 / 499.43 |
| Consecutive commits at 19+ (114 / 140 intervals) | 303.92 / 412.42 / 519.55 | 273.22 / 327.08 / 370.02 |
| Commit to display at 19+ (114 / 141 samples) | 151.14 / 310.17 / 394.55 | 95.77 / 195.47 / 234.54 |

Timing starts at recognition and excludes finger travel. Plan delay sums both intervals for each turn before taking percentiles. The corrected median to plan was longer, the median to display shorter, and the worst unmatched-by-band eligible turn took 499 ms. The 240 ms nominal tick was unchanged. Sub-millisecond median acceptance alone does not explain the visible delays.

| Sample | Recognized | Ready | Queued | Rejected | Unmatched accepted | Ambiguous display | Unmatched commits | Orphan outcomes |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Reference, all | 194 | 0 | 60 | 134 | 4 | 0 | 9 | 1 |
| Corrected, all | 244 | 1 | 73 | 170 | 3 | 0 | 8 | 0 |
| Reference, 19+ | 45 | 0 | 21 | 24 | 0 | 0 | 6 | 0 |
| Corrected, 19+ | 93 | 0 | 33 | 60 | 0 | 0 | 5 | 0 |

Unmatched recognitions, blocked inputs and unknown-length recognitions were zero. Rejections are input outcomes and do not imply dropped valid turns.

## Presented frames

All rows use parse-clean chunks at nominal 60 Hz on API 35, 1080 × 2340. Eligible and uncovered time are in seconds. Intervals give p50 / p95 / p99 / max in ms. Overruns count app ends later than the expected deadline among samples with both timestamps. This measure differs from elapsed time between displayed frames.

| Run | Eligible / uncovered | Intervals | >100 ms count / min⁻¹ | Deadline overruns |
|---|---:|---:|---:|---:|
| [Reference](receipts/t017-7e7d36c79c06-1/metrics-parse-clean.json) | 198.08 / 16.96 | 16.67 / 49.99 / 50.00 / 83.35 | 0 / 0 | 9079 / 9079 |
| [Corrected](receipts/t017-7e7d36c79c06-2/metrics-parse-clean.json) | 198.03 / 16.98 | 16.67 / 33.34 / 50.00 / 83.33 | 0 / 0 | 9494 / 9494 |
| [Corrected repeat](receipts/t017-7e7d36c79c06-3/metrics-parse-clean.json) | 197.66 / 17.36 | 16.67 / 49.99 / 66.65 / 133.33 | 4 / 1.21 | 8841 / 8841 |
| [Final reference retry](receipts/t017-7e7d36c79c06-4-r2/metrics-parse-clean.json) | 196.67 / 18.36 | 16.67 / 49.99 / 50.01 / 100.00 | 0 / 0 | 8381 / 8381 |
| Real play, reference | 88.24 / 11.76 | 16.67 / 66.65 / 99.99 / 183.35 | 28 / 19.04 | 3684 / 3727 |
| Real play, corrected | 94.22 / 10.78 | 16.67 / 49.99 / 66.67 / 116.68 | 5 / 3.18 | 4191 / 4232 |

The last control peaked at 99.995677 ms before rounding. At 19+ cells, [reference](receipts/t017-7e7d36c79c06-5-r2/ordinary-19-plus.json) had 47.24 long gaps per eligible minute and [corrected](receipts/t017-7e7d36c79c06-6-r2/ordinary-19-plus.json) had 7.59. Every row had zero gaps above 500 ms (0/min), including the broader analysis. No qualifying upload or swap freeze was observed. Cause of the shorter stalls is unknown. Missing windows are excluded and no gaps bridge chunks. [Trace limits](../../issues/ISS-022-vivo-trace-slice-depth.md)

### Controlled replays

Each 215-second fixture used 32 cells, both wrap axes, 240 ms steps and chunks up to seven seconds. The DOWN sample takes whole gaps through the first 25 eligible straight four-copy seconds. All four samples had zero gaps above 100 or 500 ms and zero upload signatures (0/min for each).

| Run | Moves / turns | Total DOWN / matched s | Matched p50 / p95 / p99 / max ms | Submitted / possible paths on recorded draws | Missing shading markers |
|---|---:|---:|---:|---:|---:|
| Reference | 827 / 79 | 46.74 / 25.03 | 16.67 / 49.98 / 50.00 / 83.33 | 2,057,216 / 2,057,216 | 1 |
| Corrected | 833 / 80 | 44.71 / 25.01 | 16.67 / 33.33 / 49.99 / 50.00 | 1,627,360 / 2,159,136 | 0 |
| Repeat | 825 / 79 | 46.39 / 25.01 | 16.66 / 33.33 / 50.00 / 66.67 | 1,511,664 / 2,005,024 | 1 |
| Final reference | 817 / 78 | 48.30 / 25.01 | 16.67 / 49.99 / 50.01 / 83.33 | 1,899,744 / 1,899,744 | 2 |

**Pacing and upload suppression are inconclusive.** Only the first corrected replay passed every qualification check. Four eligible draws at chunk ends lacked shading facts and a frame token (reference chunk 21, repeat 24, final reference 5 and 23). None had a confirmed presentation. One corrected ordinary draw also lacked shading counts. Keep the complete-count rule. Observed path savings were 24.63% and 24.61%. Both corrected replays met the p95 and p99 limits but neither beat both zero-gap controls. The repeat had three gaps above 100 ms on RIGHT in chunk 1 and one DOWN crossing in chunk 26. Neither reference reproduced the upload signature. Starting battery temperatures were 36.7, 37.5, 38.5 and 39.6 °C with thermal status 1, 2, 3 and 2. Run order, heating and interruption limit interpretation.

## Evidence and phone state

- [API 34](receipts/api34-qualification.json) passed before physical testing. A 120 Hz mode change stopped initial setup. Dev removed the previous game and authorized retaining the qualified app and companion. A two-minute timeout interrupted the [first board collection](receipts/Samsungff0869948a39/incomplete.log). Dev authorized temporary 60 Hz and 30-minute settings.
- [First qualification](receipts/Samsungdb13a5c15ab0/verified.json) and [repeat](receipts/Samsung36226ad41f10/verified.json) each passed the seam and straight DOWN checks, 392 draws, 224 comparisons, 16 targets and 616 PNGs with zero differences or overrides. Target paths fell from 112 fixed + 112 moving to 56 + 112.
- The [original final reference](receipts/t017-7e7d36c79c06-4/instrument.log) stopped around 77 seconds at the combined session, foreground and running check. The cause is unknown. Settings were restored and the phone requalified before the registered retry. Both original play launches had [zero reference exposure](receipts/t017-7e7d36c79c06-5/qualification-failure.json) and [zero corrected exposure](receipts/t017-7e7d36c79c06-6/qualification-failure.json). Dev confirmed missing both and chose the short restart within the existing cap.
- The [ledger](receipts/samsung-ledger.json) includes 0.063 seconds from Vivo. Replays finished at 1,472.473 seconds, preserving 720 seconds for play and at least 180 for restoration. The final transfer ended at 2,419.132 and verification ended at 2,420.694 of 2,700 seconds. The original timeout (120000 ms) and peak refresh setting (unset) were read back. Both retained APK hashes matched [the archive](receipts/apk-identities.json). The remaining 279.306 seconds cannot fund a new series.
