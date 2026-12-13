# T-015 Classic visible shading experiment

See the approved task for device order, exposure rules and the criteria for promotion. [T-015](../../requirements/T-015-vivo-visible-shading.md)

## Archived Vivo rehearsal

Analyzing copies of the archived frame and health exports reproduced eight upload-associated gaps in 386.77 eligible seconds across three reference runs, and zero across 319.90 seconds in the two flat runs. These were recordings of the T-014 measured APK pair. [Rehearsal receipt](receipts/archived-comparison-rehearsal.json)

The 1,729.28 ms gap in the second flat run ends at display token 52203921. Unique app token 52203767 associates it with a 1,708.45 ms swap, overlapping 1,692.98 ms of the gap. The trace contains zero overlapping texture uploads on that frame. RenderThread slept for 1,707.11 ms in the swap. Its following runnable state identifies the waker as `mali-cmar-backe`, with no blocked function. [Trace overlaps](receipts/archived-swap-overlap.csv), [thread states](receipts/archived-swap-thread-states.csv), [scheduler and buffer details](receipts/archived-swap-detail.csv)

The associated frame dequeued for 2.26 ms before the swap. The long sleep ended just before the frame queued a buffer. The later `postAndWait` on UI frame 52203775 overlapped most of the stall. SurfaceFlinger’s display frame lasted 11.38 ms. The trace has release-fence and GPU completion markers near the queue work. The exact wait object, which fence or GPU work caused the sleep, and causal links to SurfaceFlinger remain unknown. [Frame association](../T-014/receipts/t014-vivo-32-flat-02/metrics-parse-clean.json), [scheduler and buffer details](receipts/archived-swap-detail.csv)

## Qualification

Debug, companion and release APKs built successfully. All 109 JVM tests passed. Lint reported zero errors. APK inspection found the T-015 markers in the positive controls and confirmed release isolation. [Build receipt](receipts/candidate-full-build.log), [APK identities](receipts/apk-identities.json), [release inspection](receipts/release-isolation.json)

On the Studio-visible API 34 emulator, 35 active native tests passed and two opt-in tests skipped. The selected fixed boards had zero differing pixels. One four-copy straight DOWN pose submitted 196 shading paths with the candidate versus 224 with the reference. All four 30-second smoke replays completed at least 42 moves and supplied qualifying display joins for turns and both wrap axes. [Native suite](receipts/api34-native.log), [draw count](receipts/api34-shading-count.txt), [qualification](receipts/api34-qualification.json)

Injected touch events on API 34 exercised the actual gesture and owner path. The short-chunk capture yielded 12 matched queued turns and 13 rejections. A reanalysis recovered 18 recognized swipes from the first capture after identifying its cold-start process by the renderer marker and MainActivity frame layer. These emulator gestures qualify the instrumentation. [Gesture analysis](receipts/t015-api34-gesture-short/metrics-parse-clean.json), [review and recheck](review.md)

## Vivo attempt history

The original run lost its ADB transport during chunk 9. Two subsequent attempts failed while checking the disconnected device before capture. These three failures remain in the register. The session resumed on the reconnected Vivo with fresh run IDs and the original 94.516 seconds charged to the budget. The interval between device work windows contained no capture, install, test, pull or retry. [Initial ledger](receipts/vivo-ledger.json), [resumed ledger](receipts/vivo-ledger-resumed.json), [attempt register](attempts.json)

## Vivo silhouette clip comparison

The three replays used the same archived APK pair, 32-cell course and 60 Hz display mode. Each completed the required exposure with turns and crossings on both axes. The broader column includes eligible gaps in chunks with reported parse errors. The frame percentiles, rates and upload counts use the parse-clean windows. [Comparison receipt](receipts/vivo-comparison.json)

| Mode | Broader seconds | Parse-clean seconds | Frame gap p50 / p95 / p99 / max in ms | Gaps over 100 ms, count / per minute | Gaps over 500 ms, count / per minute | Upload signatures |
| --- | ---: | ---: | --- | ---: | ---: | ---: |
| Reference | 188.44 | 157.12 | 49.87 / 82.98 / 100.00 / 1696.21 | 29 / 11.07 | 2 / 0.76 | 2 |
| Shaded unclipped | 190.15 | 140.92 | 33.52 / 66.89 / 99.86 / 1995.20 | 20 / 8.52 | 9 / 3.83 | 9 |
| Restored reference | 189.00 | 137.73 | 49.88 / 83.09 / 100.02 / 1995.39 | 26 / 11.33 | 6 / 2.61 | 6 |

The clip probe reduced p95 and the rate of gaps above 100 ms against both references. It had more upload-associated freezes than either reference, both across the whole eligible replay and in the matched straight DOWN segment. The first qualifying 25 seconds included 2 signatures in 25.05 seconds, 5 in 26.04 seconds and 3 in 25.05 seconds respectively. Matched p99 was 100.14 ms, 1629.48 ms and 100.38 ms in run order. The final gap in each matched segment is counted in full. This single probe provides no evidence that removing the silhouette clip suppresses upload stalls. [Matched segment detail](receipts/matched-down-details.json)

UI recording p50 / p95 was 6.31 / 19.54 ms, 6.30 / 20.14 ms and 7.20 / 20.92 ms in run order. The observed late deadlines were 3,069 of 3,069, 2,942 of 2,942 and 2,515 of 2,515 associated samples. The archived builds provide no T-015 shading counts. Start battery temperatures were 34.6°C, 35.1°C and 35.4°C at 79–80% charge. The thermal status was 0, 1 and 0. The different thermal status and the single probe limit causal interpretation. [First reference device context](receipts/t015-y04-35f894-1/device-context.json), [clip probe context](receipts/t015-y04-35f894-2/device-context.json), [restored reference context](receipts/t015-y04-35f894-3/device-context.json)

The broader trace windows contained 20 freezes over 500 ms. Each met the upload-overlap rule on its associated RenderThread frame. Three fell outside the parse-clean windows. The freeze receipt lists each gap and the available swap, dequeue, UI wait and display evidence. The archived flat run remains a separate example of a swap-associated freeze. [Freeze inventory](receipts/vivo-freezes.json)

## Visible shading on Vivo

The qualified T-015 pair passed the Vivo four-copy DOWN count test. Pixel parity failed at `width=268.0.dp head=50 phase=0.0`. The approved visual gate stopped both candidate timing repeats and the ordinary-play comparison. The log gives the failing pose and phase. It leaves the differing pixels and cause unresolved. The API 34 count reduction establishes recorded submissions on that fixture. Measured Vivo frame pacing and responsiveness for the candidate remain unavailable. [Vivo parity log](receipts/vivo-parity.log), [ISS-023](../../issues/ISS-023-vivo-visible-shading-pixel-parity.md)

Device work used 14 minutes 32 seconds across both windows. No candidate promotion is recommended. [Initial ledger](receipts/vivo-ledger.json), [resumed ledger](receipts/vivo-ledger-resumed.json)
