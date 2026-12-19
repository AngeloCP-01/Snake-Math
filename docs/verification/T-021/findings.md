# T-021 Classic wrap timing

The saved traces account for 768 transitions. Three repeats provide valid attribution for 576 transitions. The phone result is **incomplete** because Perfetto recorded one `traced_buf_sequence_packet_loss` in phone repeat 1. Phone repeat 2 is mixed. The tablet result is **mixed** in both repeats. The evidence supports no common stage recommendation. [Per-move measurements](receipts/moves.csv) · [Run summaries](receipts/summary.json) · [Decision rule](../../requirements/P-021-classic-wrap-timing.md#7-how-we-will-know-it-works)

| Repeat | Measured / eligible | Definitely slow / indeterminate | Deadline to publication wins | Publication to handoff wins | Handoff to presentation wins | Slow moves without a definite winner |
|---|---:|---:|---:|---:|---:|---:|
| Phone 1, descriptive only | 192 / 0 | 192 / 0 | 0 | 86 | 0 | 106 |
| Phone 2 | 192 / 192 | 192 / 0 | 1 | 54 | 0 | 137 |
| Tablet 1 | 192 / 192 | 192 / 0 | 1 | 11 | 3 | 177 |
| Tablet 2 | 192 / 192 | 192 / 0 | 0 | 14 | 6 | 172 |

Each win means one stage accounts for more than half of the move's deadline-to-display time across the allowed timestamp bounds. A repeat would need at least 97 wins here. The CSV gives each slow move's two flag tests, timing bounds and observed winner, with attribution eligibility and reasons alongside the measurements.

## Timing by repeat

Each stage cell gives the median, p95 and worst interval in milliseconds, rounded to two decimal places. Each interval bounds the corresponding statistic using the nearest rank of the lower and upper endpoints. Every stage has 192 observed values per repeat. Phone repeat 1's values are descriptive because the trace lost data. [Exact nanosecond bounds and counts](receipts/summary.json)

| Repeat | Deadline to publication | Publication to handoff | Handoff to presentation |
|---|---|---|---|
| Phone 1 | 44.82–47.26 / 70.82–73.36 / 83.82–86.29 | 69.61–72.12 / 92.98–94.63 / 118.19–120.23 | 26.25–27.33 / 45.00–45.56 / 66.76–67.40 |
| Phone 2 | 44.64–47.39 / 76.64–79.50 / 147.64–149.72 | 68.33–71.10 / 88.95–92.27 / 106.77–109.52 | 29.50–30.78 / 44.23–44.97 / 55.63–56.81 |
| Tablet 1 | 31.86–33.40 / 54.86–56.42 / 72.86–76.83 | 39.93–41.66 / 61.76–65.14 / 84.90–91.85 | 35.66–36.31 / 54.11–54.86 / 76.52–77.02 |
| Tablet 2 | 29.87–31.41 / 58.87–61.35 / 78.87–80.86 | 40.81–43.09 / 66.45–67.63 / 95.85–98.88 | 37.73–38.67 / 60.66–61.82 / 85.73–86.32 |

The original measurement window has 192 tick intervals and 192 plan-to-first-motion timings per repeat. The display-gap count is the number of intervals between consecutive app presentations in that window. The table lists median / p95 / worst in milliseconds. [Original metrics and counts](receipts/summary.json)

| Repeat | Tick interval | Plan to first motion | Display gap | Display gaps |
|---|---|---|---|---:|
| Phone 1 | 285.83 / 312.07 / 325.52 | 97.49 / 129.50 / 165.57 | 35.24 / 60.30 / 108.49 | 1,432 |
| Phone 2 | 286.45 / 318.43 / 389.18 | 101.48 / 123.73 / 145.46 | 36.16 / 61.12 / 106.95 | 1,422 |
| Tablet 1 | 272.25 / 295.29 / 316.11 | 77.89 / 106.75 / 135.35 | 26.35 / 46.74 / 90.48 | 1,949 |
| Tablet 2 | 270.54 / 300.69 / 319.45 | 81.57 / 109.59 / 134.72 | 26.80 / 47.69 / 84.75 | 1,900 |

In the per-move breakdown, head 127 uses the preceding warm-up move's interval start. Head 318 is the last measured transition. Commit 319 closes the measurement window and the replay pauses. The owner-clock checkpoints bound the mapping to BOOTTIME and retain the interval samples' 1 ms precision. A nested `queueBuffer` linked to the same frame's BLAST queue and acquire bounds handoff. The slow thresholds are above 256.766666 ms from incoming commit to commit or above 33.433332 ms from the new plan to first motion, including the T-020 allowance of 0.1 ms.

## Capture conditions and limits

Studio recorded one emulator at a time with the same verified debug and companion APKs. Pixel 6 Pro ran API 34 at 1440 × 3120 on a 12 × 16 board. Pixel Tablet ran API 36 at 2560 × 1600 on a 20 × 16 board. Both used the Android Emulator OpenGL ES Translator at 60 Hz with a measured 16,666,666 ns refresh period. All four attempts ran the 32-cell debug mesh route with one 96-move warm-up lap and two measured laps. The measured windows were 55.02, 55.31, 52.43 and 52.41 seconds, in repeat order. [Build receipt](receipts/build.json) · [Capture conditions and identities](receipts/summary.json)

Each trace contains 288 move facts, 289 plan facts, four measurement or clock boundaries and 84 each of swipe and outcome markers. The whole trace contains 2,155, 2,082, 2,867 and 2,844 markers of each kind for board pose, renderer identity and mesh work, in repeat order. Tablet repeat 1 has four dropped frames in the measured window. The frame counts show zero unmarked, ambiguous, unbound or repeated presentations in all four repeats. The report retains nonfatal import notices separately from loss and import or depth errors. [Marker and frame counts](receipts/summary.json)

The phone connected suite passed 109 tests with seven opt-in skips. The tablet suite passed 108 with the same seven skips and one failure. The tablet failure matches ISS-024 in the same test and assertion at width 252 dp, head 39 and phase 1.0. [Phone receipt](receipts/phone-connected.json) · [Tablet receipt](receipts/tablet-connected.json) · [ISS-024](../../issues/ISS-024-tablet-visible-shading-pixel-parity.md)

The measurements apply to this traced, scripted emulator replay. Tracing and host load can influence timing, and a two-axis course alone cannot establish whether wrapping caused a delay. The four shared attempts are consumed. T-020's acceptance targets remain open. [T-020 acceptance targets](../../requirements/P-020-classic-renderer-performance.md#7-how-we-will-know-it-works)

## Reproduce offline

Preserve the submitted receipts for comparison. From the repository root, run:

```powershell
python docs/verification/T-021/capture.py --report
```

Use the pinned processor at `docs/verification/T-014/local/trace_processor_shell.exe` or set `SM_TRACE_PROCESSOR` to the same binary. Keep the T-020 helpers and trace configuration, the T-021 build and connected receipts, and the original ignored `docs/verification/T-021/local/attempts.json` and per-run `attempt.json`, `fixture.json` and `replay.pftrace` available. The command verifies the saved bindings and hashes, re-queries the traces, and writes `receipts/moves.csv` and `receipts/summary.json`. Raw traces, query output, device identifiers and unsanitized logs stay local.
