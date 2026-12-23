# T-031 evidence

## Task 1: timed trial

**Result: the gate failed.** One of the four trial runs drew 32.5 fps. The gate asks for at least 33.
Task 2 was not started. All changes in `app/src` are removed again.

The sections below this one came later. The controller decided to go on anyway (see the task file, above
Task 2). The gate is still failed.

The trial was still much faster than the unchanged app. MDAS wrap 96 went from 12.8 to 34.4 fps (means).

### What was built

- Base revision: `501b048` on `feature/m7-edge-crossings`.
- Before: the unchanged app.
- Trial: the two calls for all copies (from `joined-outline.patch`) and the rough drawing in Step 4 of the
  plan. Ordinary play draws no body paths. Edges are jagged.
- The patches are [calls.patch](receipts/trial/calls.patch) and [trial.patch](receipts/trial/trial.patch).
  Apply `calls.patch` first. Both applied cleanly to the restored tree.

APK checksums (SHA-256). The APKs are in `build/t031/`, which Git ignores.

| Build | APK | SHA-256 |
|---|---|---|
| before | app-pacing.apk | `9cd6d72dd846b5a251fdb3ff216915c9b5d390c6198a92b3b1b24c0e23378c45` |
| trial | app-pacing.apk | `7d1414112915aaf25d579b76d993a8b98f403e06894bdc35f9f88e20d72835e0` |
| no-middle | app-pacing.apk | `de74b2e80e45fad8fa5ec006b1769ffcea1e881bd47e4af239bc9036542314c8` |
| no-body-layer | app-pacing.apk | `00edef382f01e90e3f7bd741958201205beb05fe42e41292681f5d5ca301abab` |
| all four | app-pacing-androidTest.apk | `eb81b346192a09d47d821452a2f0e5b4943ab814e3d8349ec4601bc6e0c370b3` |
| debug, for the pictures | app-debug.apk | `14157279bb6d09095e5bfdf044a259d46eadc14636b0b3f69a190cf05b4f146f` |
| debug, for the pictures | app-debug-androidTest.apk | `fba1b57f6ca68ebd12fefb35721183dd2ba57ad460934d5db6ede49faff90ce9` |

### Conditions

Emulator `emulator-5554` (Pixel 6 Pro, API 34) on a Ryzen 5 5500U, Balanced power plan. A Roblox window
was open and not minimized in every run. An AutoClicker window was open. Android Studio was minimized.
Nothing was building during a run. Each raw file records Roblox, free memory and the busiest programs.
The rule for disturbed runs is in [run-notes.txt](receipts/run-notes.txt). It was written before the first
run.

### The eight rows

MDAS and Classic, wrap course, 96 cells. Order: before 1, trial 1, trial 2, before 2.

| Mode | Build | Repeat | fps | Gaps | Over 100 ms | Over 250 ms | Longest ms | Roblox CPU |
|---|---|---|---|---|---|---|---|---|
| MDAS | before | 1 | 12.5 | 313 | 36 (11.5%) | 0 | 138 | 8.8% |
| Classic | before | 1 | 22.8 | 572 | 1 | 0 | 110 | 8.6% |
| MDAS | trial | 1 | **32.5** | 814 | 1 | 0 | 114 | 9.6% |
| Classic | trial | 1 | 37.0 | 926 | 0 | 0 | 94 | 8.8% |
| MDAS | trial | 2 | 36.2 | 908 | 1 | 0 | 102 | 9.1% |
| Classic | trial | 2 | 39.7 | 995 | 0 | 0 | 78 | 8.6% |
| MDAS | before | 2 | 13.1 | 329 | 31 (9.4%) | 0 | 250 | 9.2% |
| Classic | before | 2 | 22.8 (replacement) | 572 | 3 | 0 | 122 | 9.1% |

Every row says `fail:moves`, which the plan expects. The before rows also fail on fps, and the MDAS before
rows on gaps over 100 ms.

**One disturbed run.** The first Classic before repeat 2 run had Roblox at 10.2%. It drew 23.3 fps, with
584 gaps, 3 over 100 ms and none over 250 ms. It is kept in the CSV. The table shows its replacement:
22.8 fps, 572 gaps, 3 over 100 ms, none over 250 ms.

Rows and raw files: `receipts/trial/mdas-before`, `mdas-trial`, `classic-before`, `classic-trial`.

### Frame profiles (MDAS wrap 96, not timing rows)

Median and 90th percentile in ms, over the last 120 frames of one run
(`receipts/trial/gfx-*.txt`, read with `profile-stats.sh`).

| Build | UI record p50 / p90 | Issue draw commands p50 / p90 | Total p50 / p90 |
|---|---|---|---|
| before | 9.13 / 31.26 | 64.36 / 101.45 | 204.27 / 294.78 |
| trial | 4.33 / 9.30 | 12.77 / 23.01 | 69.22 / 87.54 |
| no-middle | 4.15 / 11.16 | 7.93 / 20.50 | 79.10 / 105.96 |
| no-body-layer | 5.06 / 10.73 | 14.03 / 20.82 | 83.67 / 103.20 |

The means the script prints for swap and total are wrong in some dumps (negative), so they are not used.

### Gate

1. **No.** Trial fps: MDAS 32.5 and 36.2, Classic 37.0 and 39.7. All four must be at least 33. MDAS repeat 1
   is 0.5 short. That run was not disturbed, so it was not repeated. The gap limits were met: at most
   1 of 814 gaps over 100 ms (0.12%), and none over 250 ms.
2. **Yes.** MDAS trial mean (32.5 + 36.2) / 2 = 34.35. Before mean (12.5 + 13.1) / 2 = 12.8.
   34.35 / 12.8 = 2.68, and at least 1.4 is needed.

### The two variants

One run each at MDAS wrap 96. They only inform the next plan.

| Variant | Change to the trial | fps | Over 100 ms | Over 250 ms |
|---|---|---|---|---|
| no-middle | [skips the middle](receipts/trial/variant-no-middle.diff) | 36.2 | 2 of 908 | 0 |
| no-body-layer | [no body layer, no `SRC_ATOP`](receipts/trial/variant-no-body-layer.diff) | 29.5 | 5 of 740 | 0 |

- `no-middle` is inside the range of the two trial runs (32.5 and 36.2). One run does not show that caching
  the middle would help. Its render-thread median is lower (7.9 against 12.8 ms).
- `no-body-layer` was slower than both trial runs. One run shows no saving from removing the body layer.
- The trial runs alone differ by 3.7 fps, so single runs cannot show small differences.

### Does the trial draw?

Yes. Screenshots during 96-cell wrap playbacks show a body with spots and a shadow while crossing edges:
[MDAS](receipts/trial/screen-mdas-wrap96-a.png), [Classic](receipts/trial/screen-classic-wrap96-a.png).
Both playbacks passed and logged `effective=canvas_mesh culled=all`.
The variant pictures show [only head and tail](receipts/trial/screen-no-middle.png) for `no-middle`, and a
whole body for [no-body-layer](receipts/trial/screen-no-body-layer.png).
The trial's look was not compared pixel by pixel.

### Before pictures

Eleven pictures from the unchanged debug app are in [stills/before](stills/before/).

The first Classic capture failed with `frame commit` while taking the `wrap96` picture with the old
reference renderer. It passed on the second try. The saved pictures are from the second try. This looks
like [ISS-030](../../issues/ISS-030-dense-reference-capture-timeout.md), but that was not checked.

### Skipped

- Unit tests, lint, the release build and the device test classes were not run. No source change remains.
- No "after" pictures, because Task 2 was not started.

### State afterwards

`app/src` matches `501b048`. The rebuilt pacing APK has the same checksum as the before APK. The emulator
has the unchanged debug and pacing builds installed.

Implementer model: `claude-sonnet-5-6`.

## Task 2 and Task 3: the drawing and its measurement

**Result: partial. The frame-rate target is missed.** 9 of the 20 "after" runs do not pass. The look and the
pixel limits pass. One device test now fails in its usual run order.

### What was built

- Culled copies (ordinary play) draw no path and no clip. They draw triangle strips with a half-pixel soft
  edge on two layers, one for shadows and one for bodies.
- Changed: `ClassicMeshBuffer.kt`, `ClassicMeshDrawing.kt`, `ClassicMeshLayer.kt`, `GameBoard.kt`.
  New: `SoftRibbonColors.kt`. Tests: `ClassicMeshBufferTest.kt`, `SoftRibbonColorsTest.kt` (new),
  `ClassicMeshBoardTest.kt`.
- One change from the plan. Today's ribbon triangles are not anti-aliased, so a pixel whose center is just
  outside the body gets only the base color. The plan's blend formula missed the pixel limit (up to about
  4,800 large differences in a case). Now an edge texel with coverage under 0.5 is the plain base color. The
  unit test expects this. One fix was enough. The failed pictures are in
  [receipts/task2/first-attempt](receipts/task2/first-attempt/).

### Red, then green

- Unit tests first failed to compile (missing names). With stubs, 10 tests ran and the 6 new ones failed.
  After the drawing, all 10 passed.
- `ClassicMeshBoardTest` with stubs: 3 of 5 failed (path calls, the new cell-size test, ISS-029). With the
  drawing, only ISS-029 fails, with exactly 5,466 pixels.

### Pixel limits

The most large differences in any phase of each case. Each picture has 1,142,484 pixels, and the limit is
fewer than 1 in 1,000. The counts are in [culling.csv](receipts/culling.csv).

| Case | Large differences | Limit | Solid 3 × 3 blocks |
|---|---|---|---|
| three-cell-corner | 35 | fewer than 1,142 | 0 |
| wrap32 | 14 | fewer than 1,142 | 0 |
| wrap32-down | 13 | fewer than 1,142 | 0 |
| wrap96 | 19 | fewer than 1,142 | 0 |
| wrap96-down | 12 | fewer than 1,142 | 0 |
| tall96 | 12 | fewer than 1,142 | 0 |
| tail-edge | 2 | fewer than 1,142 | 0 |
| cross-wrap96 | 103 | fewer than 1,142 | 0 |
| cross-interior96 | 1,329 | none (plan) | 0 |

`cross-interior96` would be over the limit if it had one. The differences are on straight horizontal edges.
There today's outline sits about a quarter pixel below the body's geometry, and the new edge sits on it.
The plan expected the difference to come from smoother crossings.

### The three deliberate breaks

Each was restored after its run. Diffs and results are in [receipts/task2/breaks](receipts/task2/breaks/).

| Break | Caught by |
|---|---|
| Edge 0 | `boundedCopiesKeepEveryBoardPixel` and `cellSizeChangeRebuildsTheSoftEdge`, both |
| Clip without `SHADOW_OFFSET` | `boundedCopiesKeepEveryBoardPixel` (solid blocks at `tail-edge`) |
| Shadow without its layer, at 40% | `boundedCopiesKeepEveryBoardPixel` (solid blocks) |

### Timing conditions and APKs

Same PC and emulator as Task 1. A Roblox window was open and not minimized in every run. Nothing was
building. All 40 runs, plus 2 replacements, were made in one session, in the plan's order.

| Build | APK | SHA-256 |
|---|---|---|
| before | app-pacing.apk | `9cd6d72dd846b5a251fdb3ff216915c9b5d390c6198a92b3b1b24c0e23378c45` |
| before | app-pacing-androidTest.apk | `eb81b346192a09d47d821452a2f0e5b4943ab814e3d8349ec4601bc6e0c370b3` |
| after | app-pacing.apk | `a71d17803b31c6c6adc93e891b82e5ff91af7aad8f212994c4786ccf81166840` |
| after | app-pacing-androidTest.apk | `532b149dac0521461f361a0dfd23dc00da70d683bd1d078b3862450c1197b4a2` |
| final debug | app-debug.apk | `e76bed76c2f383c2698f6bfea79dc5cbeabbebeba863cbd73a1544236d448504` |
| final debug | app-debug-androidTest.apk | `d5ee31551427be0f52f48dcab980c5b918660151650b714119009ff97b248be0` |

**Quick check before the runs** (not a target row): the after build drew 28.9 fps at MDAS wrap 96. The
Task 1 trial drew 34.9 fps minutes later. I found no plain mistake (no allocation in the drawing loops, no
part drawn twice, no buffer refilled each frame), so I changed nothing. The strip draws 6 triangles for each
interval. The trial drew 2. Files are in [receipts/quick-check](receipts/quick-check/).

**Two disturbed runs**, both in "before", both with Android Studio above 3% of all cores: Classic interior 3
repeat 1 (39.8 fps) and MDAS interior 3 repeat 2 (33.8 fps). Both rows are kept in the CSV. The means use
their replacements (37.5 and 34.0).

### Before and after

fps for repeat 1 and repeat 2. "Miss" names what failed for that run. `fail:moves` alone counts as a pass.

**MDAS**

| Case | Before fps | Before mean | After fps | After mean | After / before |
|---|---|---|---|---|---|
| interior 3 | 39.3, 34.0 | 36.65 | 37.2, 33.8 | 35.50 | 97% |
| wrap 32 | 25.1, 23.3 | 24.20 | 36.4, 31.8 | 34.10 | 141% |
| wrap 64 | 15.0, 14.8 | 14.90 | 31.1, **29.4** | 30.25 | 203% |
| wrap 96 | 11.6, 10.6 | 11.10 | **29.5**, **25.3** | 27.40 | 247% |
| interior 96 | 29.1, 29.3 | 29.20 | **28.8**, **28.0** | 28.40 | 97% |

**Classic**

| Case | Before fps | Before mean | After fps | After mean | After / before |
|---|---|---|---|---|---|
| interior 3 | 37.5, 38.0 | 37.75 | 38.6, 37.1 | 37.85 | 100% |
| wrap 32 | 28.2, 27.6 | 27.90 | 34.7, 33.2 | 33.95 | 122% |
| wrap 64 | 25.5, 23.5 | 24.50 | 32.6, **28.2** | 30.40 | 124% |
| wrap 96 | 20.9, 21.1 | 21.00 | **28.8**, **28.4** | 28.60 | 136% |
| interior 96 | 21.1, 24.9 | 23.00 | 30.4, **27.9** | 29.15 | 127% |

**The 9 "after" runs that missed** (bold above):

| Mode | Case | Repeat | fps | Over 100 ms | Over 250 ms | Longest ms |
|---|---|---|---|---|---|---|
| MDAS | wrap 64 | 2 | 29.4 | 3 of 738 | 0 | 138 |
| MDAS | wrap 96 | 1 | 29.5 | 3 of 739 | 0 | 200 |
| MDAS | wrap 96 | 2 | 25.3 | **12 of 635 (1.9%)** | 0 | 250 |
| MDAS | interior 96 | 1 | 28.8 | 3 of 723 | 0 | 110 |
| MDAS | interior 96 | 2 | 28.0 | 2 of 703 | 0 | 118 |
| Classic | wrap 64 | 2 | 28.2 | **8 of 706 (1.1%)** | **2** | 350 |
| Classic | wrap 96 | 1 | 28.8 | 1 of 723 | 0 | 126 |
| Classic | wrap 96 | 2 | 28.4 | 0 of 711 | 0 | 98 |
| Classic | interior 96 | 2 | 27.9 | 4 of 699 | 0 | 146 |

Raw rows: `receipts/mdas-before`, `mdas-after`, `classic-before`, `classic-after`.

- Interior 3 and 96 keep at least 90% of the "before" mean in both modes.
- Not every "after" mean is better than its "before" mean. MDAS interior 3 (35.50 against 36.65) and MDAS
  interior 96 (28.40 against 29.20) are lower.
- Wraps are much faster than before: MDAS wrap 96 went from 11.1 to 27.4 fps.
- The repeats differ by up to 5.3 fps in the same build, so small differences mean little.

### Frame profiles of the missed cases (MDAS, not timing rows)

Median and 90th percentile in ms, last 120 frames of one run
([receipts/task3-profiles](receipts/task3-profiles/)).

| Case | Build | UI record p50 / p90 | Issue draw commands p50 / p90 | Total p50 / p90 |
|---|---|---|---|---|
| wrap 96 | before | 12.36 / 37.36 | 88.71 / 113.38 | 285.93 / 366.25 |
| wrap 96 | after | 7.06 / 16.55 | 28.09 / 40.31 | 107.49 / 136.33 |
| wrap 64 | before | 8.71 / 23.90 | 64.10 / 81.47 | 205.27 / 252.40 |
| wrap 64 | after | 5.95 / 14.56 | 22.58 / 31.98 | 87.61 / 104.65 |
| interior 96 | before | 5.56 / 17.44 | 22.36 / 32.38 | 98.96 / 135.20 |
| interior 96 | after | 5.27 / 14.69 | 20.21 / 32.27 | 93.24 / 135.71 |

At interior 96 the two builds spend about the same time.

### Pictures

After pictures from the final debug pair are in [stills/after](stills/after/). Every pair was opened side by
side, with 4× crops of a crossing, a tail tip and a tail under an apple. No pair has a solid 3 × 3
difference. The most large differences are in `mdas-interior96`: 227 pixels, 0.13 in 1,000.

| Question | Answer |
|---|---|
| Is the body whole, with no gap, seam, spike or dark dot, also at the board edges and tail tip? | Yes |
| Is the shadow even, with no darker patch where parts meet or cross? | Yes |
| Is the head on top, and are the apples and letters unchanged? | Yes |
| Is the same part on top at every crossing? | Yes |
| What looks different? | Where the body passes over itself, its edge is smooth; before it had small steps. Some straight edges sit about a quarter pixel higher or lower. Nothing else was visible. |

The Classic picture test failed once while saving and passed on the second try. I cleared the log before
reading the first error, so its cause is not recorded.

### Play checks

- Lifecycle and gesture classes: 23 of 23 passed ([result](receipts/task3-lifecycle.txt)).
- By hand on the debug pair: a Classic round was paused while the snake crossed the side edge, and resumed.
  Over 6 s paused, no pixel below the status bar changed ([two shots](receipts/task3-pause-while-crossing.png)).
  The pause panel dims the board, so the snake is dim in the shots.

### Builds and tests

- Debug, debug test, release: build succeeded. Debug unit tests: 244, 0 failures. Lint: 0 errors, 36 warnings.
- Pacing build and pacing unit tests: 202, 0 failures. `PacingBoardTest`: 4 of 4.
- `MdasBoardTest` and `GameBoardTest`: 14 of 14. `ClassicRendererExperimentTest`: 12 of 12.
- `ClassicMeshBoardTest`: 4 of 5. The failure is ISS-029, exactly 5,466 pixels.
- `ClassicCricketScreenTest`, `ClassicWrapPhaseTest`, `MdasGameScreenTest`: 16 of 17.

**New failure, cause unknown:** `pairSupportsPauseCatchGrowthResultsAndRetry` times out after 2 s while
capturing the screen. It failed every time it ran after the mesh cricket test with this change, and passed
3 of 3 alone. The unchanged build passed the whole class 3 of 3. The failing test itself uses the slower
reference renderer. See [cricket-investigation.txt](receipts/task2/cricket-investigation.txt).

### Skipped

- The full phone suite (the controller runs it).
- Physical phones and the tablet.


## Controller's step: fewer slices, and the final figures (2026-12-24)

**Change.** The body is cut into slices of 0.04 cells. On a straight run they are all alike, so ordinary play now keeps one per cell (`withoutStraightRepeats` in `ClassicMeshBuffer.kt`). Bends and the tapered tail keep every slice. `straightRunsKeepOneSectionPerCellAndTheSameShape` checks that the shape stays the same, and the pixel test passes at its unchanged limits.

**Compared with Task 2's build,** MDAS, 96 cells, order merged, after, after, merged ([rows](receipts/merged-check/)):

| Case | Task 2's build | With fewer slices |
|---|---|---|
| wrap 96 | 25.1, 25.0 fps | 29.1, 29.4 |
| interior 96 | 28.0, 27.4 | 32.2, 31.2 |

**Final build,** two repeats per case ([rows](receipts/final/); MDAS interior 96 is from the table above). "Before" is the unchanged build, timed about an hour earlier, so compare those two columns with care.

| Case | MDAS before | MDAS final | Classic before | Classic final |
|---|---|---|---|---|
| interior 3 | 39.3, 34.0 | 34.6, 34.8 | 37.5, 38.0 | 34.9, 34.9 |
| wrap 32 | 25.1, 23.3 | 34.1, 31.8 | 28.2, 27.6 | 32.9, 32.5 |
| wrap 64 | 15.0, 14.8 | **29.3**, 31.8 | 25.5, 23.5 | 32.3, 32.1 |
| wrap 96 | 11.6, 10.6 | **28.2, 28.2** | 20.9, 21.1 | 30.9, **30.8** |
| interior 96 | 29.1, 29.3 | 32.2, 31.2 | 21.1, 24.9 | 31.5, 31.6 |

Four of the 20 final runs miss a limit:

- MDAS wrap 96, both runs: 28.2 fps.
- MDAS wrap 64, repeat 1: 29.3 fps, and two gaps over 250 ms.
- Classic wrap 96, repeat 2: one gap over 250 ms (300 ms). Its frame rate passes.

All runs meet the 1% limit on gaps over 100 ms. Roblox was visible at 7.9 to 8.9% CPU. Interior 3 keeps 95% (MDAS) and 92% (Classic) of its "before" mean.

**The cricket test timeout** is fixed in the test. `captureToImage` gives up after 2 s, and the slower renderer already had frames of 1.8 to 2.2 s here before T-031. The test now waits for the drawn frame, as `ClassicMeshBoardTest` does ([ISS-030](../../issues/ISS-030-dense-reference-capture-timeout.md)). Why those frames get slower after the mesh test is not known.

**Checks on the final build:** 245 debug and 202 pacing unit tests, 0 failures. Lint 0 errors, 36 warnings. Phone suite in eight parts: 170 cases, 157 passed, 12 skipped, 1 failed (ISS-029, 5,466). Part 1 was cut off by an overlapping command and rerun alone. The MDAS pictures in `stills/after` were retaken from the final build. The two Classic ones are from Task 3.
