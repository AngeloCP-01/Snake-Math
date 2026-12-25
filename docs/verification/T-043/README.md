# T-043 The faster drawing in the release build

Checked on `emulator-5554` (Pixel 6 Pro, API 34), 2026-12-25.

## Release against pacing: pictures

The release build has no test hooks, so a temporary, uncommitted test drew the same fixed poses in both builds. It used `testBuildType` from a property, as `-PsmPacing` does, and replaced the `androidTest` sources with its own for that build. The release APK and its test APK were signed on a copy with `apksigner` and the debug keystore.

| Scene | Release against pacing |
|---|---|
| Classic, 32 cells over side and top edges, mid-move | identical |
| Classic, 96 cells over every edge, at rest and mid-move | identical |
| Classic, 96 cells turning down | identical |
| Math Fruits, 32 and 96 cells crossing itself and every edge, three fruits | identical |
| Still board (old drawing, both builds), Classic and Math Fruits | identical |
| Renderer extras sent in the intent | differ, as they should |

Each picture was taken twice in each build and did not change. In the release build a live board differs from the still board in 161,243 pixels (Classic, 96 cells) and 115,803 (Math Fruits), so it does use the faster drawing. With `smRendererMode=reference` in the intent the release picture stays the same, and the pacing picture changes to the old drawing.

![Release, Classic 96 cells](release-classic-96.jpg)

![Release, Math Fruits 32 cells](release-mathfruits-32.jpg)

## The long-snake comparison test

`ClassicMeshBoardTest.longWrappingSnakeMatchesReference` compares pictures and counts pixels that differ by more than 20 levels. The body shows about 13,200 pixels of edge.

Why it began to pass, measured on the same 96-cell pose:

| Ground | Over 20 levels | Over 16 | Over 12 | Largest |
|---|---|---|---|---|
| Plain dark (temporary change, no blades) | 5,840 | 5,941 | 6,149 | 34 |
| Grass | 3 | 616 | 5,539 | 24 |

The guess was right. About as many pixels differ on grass as on the dark ground, but by less, just under the 20-level line. The old limit of 1,142 pixels had become very loose.

The new limit is 2 for every 1,000 pixels of edge: **26** for this pose. The test now also compares ordinary play (the soft-edged drawing that players get) with the old drawing, under the same limit. Before, it only compared the whole-outline drawing that experiment launches use. Clean counts are 3 (whole outlines) and 11 (ordinary play).

The counts of every break run are in [break-counts.txt](break-counts.txt). Each break below was made by a temporary change to `ClassicMeshDrawing`, in both drawings, and then removed. The test failed for every one. The last column shows what the old limit would have done.

| Break | Whole outlines | Ordinary play | New limit 26 | Old limit 1,142 |
|---|---|---|---|---|
| none | 3 | 11 | passes | passes |
| tail part missing | 7,061 | 7,060 | fails | fails |
| part behind the head missing | 879 | 887 | fails | **passes** |
| middle part missing | 345,552 | 345,555 | fails | fails |
| spots missing | 38,336 | 38,344 | fails | fails |
| tail part moved 0.05 cell (4 px) | 1,630 | 1,660 | fails | fails |
| shadow missing | 29,285 | 29,309 | fails | fails |
| shadow moved 0.04 cell (3 px) | 16,348 | 16,360 | fails | fails |
| head missing | 2,006 | 2,005 | fails | fails |
| head moved 0.05 cell (4 px) | 1,250 | 1,255 | fails | fails |

## Release against pacing: speed

**Release is not shown to be as fast as pacing at 4 cells.** At 96 cells the two are equal.

Each run is the existing timing script `docs/verification/T-024/measure.sh` (wrap course, 25 s of frames), playing the real game screen. Both builds ran the same temporary test, in turns, with Gradle stopped. Every run is in [timing.csv](timing.csv); none is left out.

| Cells | Pairs | Release mean (lowest to highest) | Pacing mean (lowest to highest) | Pairs where release was slower |
|---|---|---|---|---|
| Classic 4 | 11 | 39.4 fps (27.3 to 45.3) | 43.4 fps (38.0 to 47.6) | 9 |
| Classic 32 | 6 | 42.3 fps (38.4 to 46.1) | 43.4 fps (39.6 to 47.4) | 4 |
| Classic 96 | 3 | 39.0 fps (36.6 to 40.5) | 39.0 fps (38.0 to 40.9) | 2 |
| Math Fruits 96 | 2 | 34.8 fps (33.5 to 36.1) | 36.8 fps (34.8 to 38.7) | 1 |

- **4 cells:** release was slower in 9 of 11 pairs. Without the last two pairs (the slow spell below) it is still 41.8 against 43.6 fps. The cause is unknown. The pictures match and the release code has no extra work in it, but that is not a measurement.
- **32 cells:** release was 1.1 fps slower on average. Runs of one build differ by up to 8 fps, so this is too small to judge.
- **Failed runs:** five of 44 runs missed the gate of the script: pacing 96 at 10:33 (one 350 ms gap), release Math Fruits at 10:48 (138 moves), release 4 cells at 11:08 and 11:12, and pacing 4 cells at 11:13.
- **The last three runs** (27.3 and 30.2 fps release, 38.0 fps pacing) all missed the gate, with 126 to 137 of 146 moves. Four-cell runs earlier in the session gave 37.7 to 47.6 fps. A browser showed up among the PC's busiest programs at 11:08, Android Studio used 12.7% at 11:12, and free memory was 0.89 GB at 11:13. The emulator had been up for two hours. The PC or the emulator had slowed down; these numbers cannot say which. Time again after a cold boot, with the PC quiet.

## What is in the release APK

`app-release-unsigned.apk`, read with `dexdump`, against the pacing APK as a control. Minify stays off in both, as before.

| Looked for | Release | Pacing |
|---|---|---|
| `smRendererMode`, `smRunId`, `smWrapWork`, `smMeshWork`, `smPacingScene` | none | all |
| Trace names (`SM.*`) | none | 19 |
| App code that calls `android.os.Trace` | none | yes |
| `ShadingParityProbe`, `ClassicTraceFacts`, `Pacing*` classes | none | present |

The names `ClassicTrace`, `WrapDrawWork`, `ShadingVisibility`, `ClassicMeshWork` and `BoardVariant` are still in the release APK. These are the empty stand-ins from `src/release` (and `BoardVariant`), as before this task. The counters' methods only return.
