# T-024 long-snake playback: reference and mesh, inside the board and across edges

**Measured:** 2026-12-23, pacing build (not debuggable) from `091cbf7` plus the uncommitted fixture, on the `Pixel_6_Pro_API_34` emulator (60 Hz). No production code was changed for these baseline rows. The later correction and its figures are in [After the Task 2 correction](#after-the-task-2-correction).

## What was measured

`ClassicLengthPlaybackTest` plays Classic with grass, no crickets and safe steering from a chosen starting length. `measure.sh` samples Android's display statistics for 25 s and counts moves over the whole 35 s run.

- **Courses:** `interior` never crosses an edge. `wrap` moves right 11 cells and down one, repeatedly, so it crosses a side edge about every 12 moves and the top/bottom edge every 192. It is a hard case, because the snake never doubles back.
- **Renderers:** `reference` is what ordinary play used until Task 3. `mesh_bounded` is the triangle mesh with bounded copies (pacing scene C). In these baseline rows, only triangle ranges, spots, the head and wholly off-board copies were skipped. The fixture reads the renderer from the drawn frames and asserts it at the end of a run. Not every baseline run reached that assert: the reference wrap rows at 64 and 96 cells stopped at the missing top/bottom crossing first (the fixture now asserts the renderer before the crossings), and the six first-pass rows came from the earlier fixture without it.
- **Limits** ([P-024](../../requirements/P-024-long-snake-rendering.md) section 7, item 1), required in both repeats: at least 30 fps, at most 1% of gaps over 100 ms, none over 250 ms, and at least 95% of the moves that 240 ms allows.

## Results

Means of two repeats, alternating the renderer order. Gaps are time between displayed frames. Rows are in [receipts/baseline.csv](receipts/baseline.csv).

| Course | Cells | Renderer | fps | Gaps over 100 ms | Gaps over 250 ms per run | Longest bucket (ms), maximum of the two runs | Moves vs expected | Both runs pass |
|---|---:|---|---:|---:|---:|---:|---:|---|
| interior | 32 | reference | 20.8 | 2.0% | 0 | 142 | 79.1% | No: fps, over100, moves |
| interior | 32 | mesh_bounded | 57.8 | 0% | 0 | 54 | 94.9% | No: moves (one run passed) |
| interior | 64 | reference | 15.8 | 6.3% | 0 | 200 | 73.8% | No: fps, over100, moves |
| interior | 64 | mesh_bounded | 54.3 | 0% | 0 | 86 | 92.5% | No: moves |
| interior | 96 | reference | 10.4 | 42% | 0 | 200 | 67.4% | No: fps, over100, moves |
| interior | 96 | mesh_bounded | 50.6 | 0% | 0 | 54 | 91.1% | No: moves |
| wrap | 32 | reference | 5.9 | 97% | 1 | 300 | 45.8% | No: all four |
| wrap | 32 | mesh_bounded | 53.0 | 0% | 0 | 54 | 91.8% | No: moves |
| wrap | 64 | reference | 1.6 | 100% | 39 (all) | 800 | 18.7% | No: all four, no top/bottom crossing |
| wrap | 64 | mesh_bounded | 38.2 | 0% | 0 | 82 | 87.7% | No: moves |
| wrap | 96 | reference | 0.75 | 100% | 18 (all) | 1000 or more | 9.1% | No: all four, no top/bottom crossing |
| wrap | 96 | mesh_bounded | 25.3 | 0.3% | 0 | 118 | 82.5% | No: fps, moves |

**Verdict:** `mesh_bounded` does not meet the targets on either course. Inside the board it misses only the move count. Across edges it also misses 30 fps at 96 cells. `reference` misses on every case.

**What wrapping adds** (wrap compared with interior):

| Cells | reference fps | reference moves | mesh_bounded fps | mesh_bounded moves |
|---:|---|---|---|---|
| 32 | 20.8 to 5.9 (-72%) | 79% to 46% | 57.8 to 53.0 (-8%) | 95% to 92% |
| 64 | 15.8 to 1.6 (-90%) | 74% to 19% | 54.3 to 38.2 (-30%) | 93% to 88% |
| 96 | 10.4 to 0.75 (-93%) | 67% to 9% | 50.6 to 25.3 (-50%) | 91% to 83% |

## Why wrapping costs so much

`wrapTranslations` (`SnakeGeometry.kt`) makes one copy of the snake for every board-sized tile under the bounding box of the **unrolled** route. A snake that has crossed the side edge several times is several boards wide when unrolled. The reference draws the whole body once per copy, visible or not.

Copies per frame observed on the wrap course: reference 6 to 8 at 32 cells, 12 to 14 at 64, and **8 to 9 at 96**, where it never got near the top or bottom edge. The mesh run on the same course, which did, saw 16 to 18 ([copies-wrap-96.txt](receipts/copies-wrap-96.txt)). On the interior course both draw up to 9 copies at 96 cells, because the artwork margin reaches past the edges the safe cycle runs along.

## The move limit

At 3 cells both renderers reach about 59 fps and 139 of 145.9 moves, **95.3%** ([extra-3cells.csv](receipts/extra-3cells.csv), one run each). The limit is 138.6 moves, so there is less than one move of headroom. Each 240 ms interval starts when the previous move commits, so wake-up delay accumulates even when drawing is cheap.

## After the Task 2 correction

**Change:** each translated copy draws only the parts of the outline that can reach the board, and keeps the whole outline's extent along its longer side. Without that last part, edges on long bodies moved by up to about a pixel.

**What the rows measured:** the `mesh_bounded` rows in [receipts/corrected.csv](receipts/corrected.csv) were taken when bounded copies (pacing scene C) still included this piece culling. Scene C no longer does: culling now has its own switch (`cullCopies`), off in scene C, which is pixel-exact again. The ordinary default uses culling from Task 3 on. `corrected.csv` also predates a later change to how the culled path is put together (the whole outline is no longer built just to get its bounds; all 31 board-test frames stayed pixel-identical). Task 3's `default.csv` measures the final code.

Same build type, fixture and script as the baseline; means of two repeats:

| Course | Cells | fps before, after | Gaps over 100 ms before, after | Gaps over 250 ms | Longest bucket (ms), maximum of the two runs, before, after | Moves vs expected before, after | Both runs pass |
|---|---:|---|---|---:|---|---|---|
| interior | 32 | 57.8, 57.5 | 0%, 0% | 0 | 54, 58 | 94.9%, 94.9% | No: moves (one run passed) |
| interior | 64 | 54.3, 52.0 | 0%, 0% | 0 | 86, 50 | 92.5%, 91.8% | No: moves |
| interior | 96 | 50.6, 46.9 | 0%, 0% | 0 | 54, 62 | 91.1%, 90.8% | No: moves |
| wrap | 32 | 53.0, 49.5 | 0%, 0% | 0 | 54, 70 | 91.8%, 91.5% | No: moves |
| wrap | 64 | 38.2, 45.5 | 0%, 0% | 0 | 82, 74 | 87.7%, 90.5% | No: moves |
| wrap | 96 | 25.3, 42.0 | 0.3%, 0% | 0 | 118, 90 | 82.5%, 89.4% | No: moves |
| interior | 3 | mesh 59.2; reference 56.5 | 0%, 0% | 0 | mesh 62; reference 78 | mesh 96.7%; reference 94.6% | mesh yes; reference no: moves |

**Verdict:** every `mesh_bounded` row in `corrected.csv` meets the fps and gap limits. At 32 cells and longer, only one of the twelve rows meets the move limit, so the targets are **not** met.

**Interior 96 is unresolved:** it went from 50.6 to 46.9 fps (interior 64 and wrap 32 also read a few fps lower). No clean comparison shows whether this is machine noise or a cost of the correction. A temporary check (not kept) found that on all 192 positions of the interior course the on-board copy still draws the whole outline and the other copies draw nothing. The measured build did add UI-thread work, which the later change above reduced but did not time. Two later old-against-new attempts were unusable (one never installed the APKs, and a game window opened during the other), so they are not evidence either way. The unchanged reference renderer at 3 cells also read lower (59.1 to 56.5).

**Frame phases** (`dumpsys gfxinfo framestats`, median ms over the last 120 frames of one run each; recompute with `bash receipts/gfxinfo/profile-stats.sh <dump>`):

| Run | UI-thread recording | Render-thread draw-command issue | Dump |
|---|---:|---:|---|
| interior 96, before the change | 2.32 | 10.32 | [gfx-before-interior96.txt](receipts/gfxinfo/gfx-before-interior96.txt) |
| wrap 96, trial: pieces culled, whole bounds kept | 4.33 | 26.51 | [gfx-trial-A-wrap96.txt](receipts/gfxinfo/gfx-trial-A-wrap96.txt) |
| wrap 96, with the correction as timed | 3.28 | 16.02 | [gfx-after-wrap96.txt](receipts/gfxinfo/gfx-after-wrap96.txt) |

There is no saved wrap 96 profile from before the change: the trial run overwrote its dump. Figures quoted earlier for it (31.9 ms draw-command issue) cannot be checked and are withdrawn. The trial row is not a "before" figure.

**Pixels** (`ClassicMeshBoardTest.boundedCopiesKeepEveryBoardPixel`, emulator, final code): culled copies against the whole outline, 31 pose and phase cases from 3 to 96 cells ([receipts/culling.csv](receipts/culling.csv)). At most 8 of 1,142,484 pixels differ by more than 20 (limit 1,142), no 3 by 3 square differs by more than 8, and up to 13,258 pixels differ by some amount along edges. On the wrapping 96-cell poses the culled copies submit about 1.07 times the length of one whole outline; bounds checks alone submit 8 to 16 times it. With the shadow offset handling or the tail piece removed from culled copies, the test fails. [Whole](stills/wrap96-down-whole.png) and [culled](stills/wrap96-down-bounded.png) stills of one case.

**Board tests:** `PacingBoardTest` passes 4 of 4, unmodified. One test in `ClassicMeshBoardTest` fails: the 96-cell comparison of the mesh with the reference renderer finds 5,466 large differences, over its limit of 1,142. The committed mesh gives the same 5,466, so this is not from the correction. It is one anti-aliased row along the silhouette, and it grows with the length of visible edge. It is left failing for Dev's visual decision, [ISS-029](../../issues/ISS-029-long-snake-mesh-edge-blending.md): [reference](stills/ref-wrap96-reference.png), [mesh](stills/ref-wrap96-mesh.png), [difference times 8](stills/ref-wrap96-difference-x8.png).

**Conditions:** the PC ran short of memory during these runs (1.5 GB free of 14.8). The system stopped one batch, and its interrupted interior 64 run was repeated. No row in `corrected.csv` ran with a Roblox game window.

## Ordinary play after Task 3

**Change:** on API 29 and newer, ordinary Classic in the debug and pacing builds now draws with the mesh and culled copies ([DD-039](../../decisions/DD-039-mesh-default-in-test-builds.md)). `default` below is a launch with no renderer mode and no run ID. It also carries the frame-count flag, which does nothing until the fixture starts watching after the timed play. All 14 `default` runs then reported `effective=canvas_mesh culled=all`.

Pacing build, final code, means of two repeats. Rows are in [receipts/default.csv](receipts/default.csv), APK checksums and run order in [receipts/default-run-notes.txt](receipts/default-run-notes.txt).

| Course | Cells | Renderer | fps | Gaps over 100 ms | Gaps over 250 ms per run | Longest bucket (ms), maximum of the two runs | Moves vs expected | Both runs pass |
|---|---:|---|---:|---:|---:|---:|---:|---|
| interior | 3 | default | 57.0 | 0% | 0 | 58 | 93.9% | No: moves (one run passed) |
| interior | 3 | reference | 53.0 | 0% | 0 | 90 | 91.5% | No: moves |
| interior | 32 | default | 53.3 | 0.04% | 0 | 200 | 92.2% | No: moves |
| interior | 64 | default | 46.4 | 0% | 0 | 62 | 89.4% | No: moves |
| interior | 96 | default | 39.2 | 0.05% | 0 | 106 | 87.6% | No: moves |
| interior | 96 | reference | 8.2 | 71% | 0 | 250 | 58.7% | No: fps, over100, moves |
| wrap | 32 | default | 49.2 | 0% | 0 | 74 | 90.8% | No: moves |
| wrap | 64 | default | 40.9 | 0% | 0 | 70 | 88.4% | No: moves |
| wrap | 96 | default | 36.9 | 0% | 0 | 86 | 87.0% | No: moves |
| wrap | 96 | reference | 0.55 | 100% | 13 and 15 (all) | 1000 or more | 6.7% | No: all four, a crossing missed |

**P-024 section 7:**

- **Item 1 (96 cells): missed.** fps, over100 and over250 pass in all four `default` runs. Moves miss in all four (87.0% to 88.3%, limit 95%).
- **Item 2 (32 and 64 cells): missed.** The same: only moves miss, in all eight runs (87.7% to 92.5%).
- **Item 3 (short play): met.** No gap over 250 ms, and `default` averaged 57.0 fps against 53.0 for `reference` (108%, limit 90%).
- **Item 4 (look):** stills are ready. Dev's visual approval is open.

The move limit is also missed at 3 cells in three of four runs, for both renderers, so it does not come from drawing alone.

**Against the Task 2 rows:** these figures are lower, for example 39.2 fps against 46.9 at interior 96 and 36.9 against 42.0 at wrap 96. `reference` also read lower in this session (8.2 against 10.4 at interior 96 in the baseline). Roblox now had a minimized window and used 3.8% to 6.3% of all cores, against a windowless process before. The two sessions are not matched, so the cause is not established.

**Conditions:** every run had Roblox minimized before and after, 0.71 to 1.94 GB of memory free, Android Studio open and no build running. No run met the disturbance rule, so none was replaced. Each raw dump records these values.

**Stills** (a fixed pose at half phase, board only, ordinary launch against `reference`; the last is the installed debug app):

| Pose | Stills | Pixels differing by more than 20, of 2,308,064 (limit 2,308) |
|---|---|---:|
| 3 cells | [ordinary](stills/cells3-ordinary.png), [reference](stills/cells3-reference.png) | 16 |
| 96 cells across edges | [ordinary](stills/wrap96-ordinary.png), [reference](stills/wrap96-reference.png) | 281 |
| Ordinary launch | [screenshot](stills/installed-debug-ordinary-launch.png) | not compared |

No gap, seam or missing head, shadow or grass was seen. The ISS-029 board test, with its own smaller board and pose, still fails at 5,466 pixels.

The opt-in test that saves the matched pairs (debug build):

```bash
adb -s emulator-5554 shell am instrument -w -e t024Stills true -e class 'com.acp.snakemath.feature.classic.ClassicRendererExperimentTest#saveMatchedStills' com.acp.snakemath.test/androidx.test.runner.AndroidJUnitRunner
adb -s emulator-5554 exec-out run-as com.acp.snakemath cat files/t024/stills/wrap96-ordinary.png > wrap96-ordinary.png
```

## Rerun

```bash
./gradlew.bat -PsmPacing=true :app:assemblePacing :app:assemblePacingAndroidTest --console=plain
adb -s emulator-5554 install -r app/build/outputs/apk/pacing/app-pacing.apk
adb -s emulator-5554 install -r -t app/build/outputs/apk/androidTest/pacing/app-pacing-androidTest.apk
# <debug|pacing> <reference|mesh_bounded|canvas_mesh|default> <interior|wrap> <cells> <repeat>
bash docs/verification/T-024/measure.sh pacing mesh_bounded wrap 96 1
```

Since Task 2, `mesh_bounded` runs scene C without piece culling, so it no longer reproduces the `corrected.csv` rows.

`CSV=name.csv` picks another file in `receipts/`. Offline, `summarize.sh receipts/raw/<file>.txt` rebuilds a row from a saved dump. Parser check, which must print nothing:

```bash
cd docs/verification/T-024/receipts/parser-check
bash ../../summarize.sh pass.txt fail.txt no-crossing.txt | diff - expected.csv
```

## Conditions and limits

- **Other programs:** `RobloxPlayerBeta` was closed by Dev but a windowless background process remained during **every** row (at most 1.1% of all cores before a run). It was left running. No row was taken with the game window open. Android Studio and the emulator ran throughout; Chrome or Brave appeared in some runs. Each raw dump lists the top processes seen just before its run, not during it.
- **Extra rows:** `repeat=0` rows are the first pass, interior only, taken with the earlier fixture and unbounded `canvas_mesh`. They are kept but not part of the means. `script-check.csv` is one more reference run made to check the final script.
- **Missed crossings:** the four wrap rows marked `no_y_crossing` moved too slowly to reach the top/bottom edge. Their figures cover side-edge wrapping only, so they understate the cost. Their fixture output is kept beside the raw dump.
- **Buckets:** histogram labels are upper bounds. "Over 100 ms" includes the 102 ms bucket, so it can count 99 and 100 ms gaps. A figure of 1000 ms means 1000 ms or more, because longer gaps are stored as 1000.
- **Prepare traces:** since Task 2, `canvas_mesh` builds the outline during drawing, so do not compare new `SM.board.prepare` times with T-020 or T-022.
- **Moves** include startup, the 3 s settle and the time after the sample.
- **Not covered:** crickets during timing, a physical phone, the tablet. An emulator result does not show phone performance.
- **Roblox:** the two bullets above about a windowless process describe the baseline rows. For `default.csv`, see [Ordinary play after Task 3](#ordinary-play-after-task-3).
