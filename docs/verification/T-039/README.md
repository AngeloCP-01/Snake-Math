# T-039 grass board trial: verification

Emulator `emulator-5554` (Pixel 6 Pro, API 34, 1440x3120, density 560), Session B, 2026-12-25.

## Screenshots

Taken with the mesh renderer, as ordinary play draws it. The two phone pictures and the long snake were retaken from the final code. The others are from the first version, which looks the same.

| Picture | File |
|---|---|
| Phone, Classic, with a fading trail | [phone-classic.jpg](phone-classic.jpg) |
| Phone, Math Fruits, mouth open for an answer | [phone-math-fruits.jpg](phone-math-fruits.jpg) |
| A bite: mouth open | [bite-mouth-open.jpg](bite-mouth-open.jpg) |
| A bite: the fruit going in | [bite-fruit-going-in.jpg](bite-fruit-going-in.jpg) |
| The bump | [bump.jpg](bump.jpg) |
| Crossing an edge | [crossing-an-edge.jpg](crossing-an-edge.jpg) |
| A long snake | [long-snake.jpg](long-snake.jpg) |
| Small phone (720x1280, density 320) | [Classic](small-phone-classic.jpg) · [Math Fruits](small-phone-math-fruits.jpg) |
| Tablet (1600x2560, density 320) | [Classic](tablet-classic.jpg) · [Math Fruits](tablet-math-fruits.jpg) |

To take them again, with the debug APKs installed (`-e t039Screen` only names the files):

```
adb -s emulator-5554 shell am instrument -w -e t039Stills true -e t039Screen phone -e class com.acp.snakemath.core.ui.drawing.GrassBoardTest#saveStills com.acp.snakemath.test/androidx.test.runner.AndroidJUnitRunner
adb -s emulator-5554 exec-out run-as com.acp.snakemath cat files/t039/classic-phone.png > classic-phone.png
```

The small phone and tablet sizes were set with `adb shell wm size` and `wm density`, then `reset`.

## Speed on a fresh emulator (final)

Timed by Session A on 2026-12-25 after Dev cold booted the emulator. **Every run that was recorded passes the limits of 30 fps and 95% of moves. The grass board is still somewhat slower than the old board in most pairs**, so "at least as many frames as today" (P-032 section 7) is not met. Dev played the build on a Samsung phone (518 in Classic, 710 in Math Fruits) with no lag in either mode, and told Claude to go on.

| Case, 96 cells | Old board | Grass, phone APK | Grass, merged code |
|---|---|---|---|
| Classic, plain | 42.4, 53.9, 49.0, 45.5 | 48.7, 48.3, 49.1 | 37.2 |
| Classic, across edges | 53.5, 50.8, 45.0 | 45.7, 50.3, 44.6 | 42.1 |
| Math Fruits, across edges | 53.2, 40.8 | 45.0 | 41.2 |

At 32 cells, Classic plain: old 56.0, grass 51.4 and 51.8.

- The last session (merged code, old round 4) was slower for both builds. Compare it only with the old runs of that session: 45.5, 45.0 and 40.8.
- Two old-board runs ended before the sample was complete and have no figures.
- **Spots in one draw call** were tried and taken out again: 46.1 fps with them, 48.4 without (4 runs each). The phone APK of 2026-12-25 still has them. The merged code does not.
- **The emulator gets slower the longer it runs.** The same old APK fell from 31 to 23 to under 16 fps during about 14 hours, and was back at about 50 after a cold boot. The two older tables below were made on a slow emulator.
- Every run is in [timing.csv](timing.csv). `grass-second` is the version of the next section, `grass-phone-apk` is `SnakeMath-test-2026-12-25-grass.apk`.

## Second version, on a slow emulator

**At 4 cells the grass board now draws as many frames as today's board. At 32 and 96 cells it still draws fewer**, so the frame limit in P-032 section 7 is not met there.

| Snake length | Today | Grass | Difference | Moves made, today | Moves made, grass |
|---|---|---|---|---|---|
| 4 cells (plain) | 23.3 fps | 23.2 fps | -0.1 | 87.3% | 87.6% |
| 32 cells | 22.4 fps | 21.4 fps | -1.0 (-4%) | 85.5% | 85.8% |
| 96 cells | 20.1 fps | 18.1 fps | -2.0 (-10%) | 82.6% | 81.5% |
| All cases | 21.6 fps | 20.5 fps | -1.1 (-5%) | 84.7% | 84.4% |

20 runs a build, old and new in turns in one session, order swapped in round 2. Nothing is left out.

The emulator was much slower in this session than in the first one, for both builds (today's board at 4 cells: 23.3 fps here, 31.3 then), and slower in round 2 than in round 1. So compare only within a table. In one check the emulator's own Google search app was using about two thirds of a core; I did not stop it.

### Means for each case

| Cells | Case | Mode | Today mean fps | Grass mean fps | Difference | Today moves made | Grass moves made |
|---|---|---|---|---|---|---|---|
| 4 | plain | Classic | 23.6 | 23.6 | +0.0 | 88.7% | 88.5% |
| 4 | plain | Math Fruits | 23.0 | 22.8 | -0.3 | 85.9% | 86.6% |
| 32 | plain | Classic | 23.4 | 22.6 | -0.8 | 84.9% | 86.9% |
| 32 | plain | Math Fruits | 22.6 | 21.1 | -1.5 | 87.2% | 85.8% |
| 32 | across edges | Classic | 22.9 | 21.9 | -0.9 | 87.3% | 85.5% |
| 32 | across edges | Math Fruits | 20.6 | 20.1 | -0.5 | 82.8% | 85.1% |
| 96 | plain | Classic | 21.4 | 18.5 | -2.9 | 84.8% | 81.1% |
| 96 | plain | Math Fruits | 20.1 | 18.1 | -2.0 | 82.5% | 80.3% |
| 96 | across edges | Classic | 19.6 | 19.4 | -0.3 | 82.4% | 83.9% |
| 96 | across edges | Math Fruits | 19.1 | 16.5 | -2.6 | 80.6% | 80.7% |

### Every run

| Cells | Case | Mode | Run | Today fps | Grass fps | Today moves | Grass moves |
|---|---|---|---|---|---|---|---|
| 4 | plain | Classic | 1 | 24.9 | 25.5 | 131/146 | 134/146 |
| 4 | plain | Classic | 2 | 22.3 | 21.7 | 128/146 | 125/146 |
| 4 | plain | Math Fruits | 1 | 24.2 | 23.6 | 128/146 | 127/146 |
| 4 | plain | Math Fruits | 2 | 21.9 | 21.9 | 123/146 | 126/146 |
| 32 | plain | Classic | 1 | 24.5 | 23.6 | 126/146 | 128/146 |
| 32 | plain | Classic | 2 | 22.2 | 21.5 | 122/146 | 126/146 |
| 32 | plain | Math Fruits | 1 | 24.2 | 22.4 | 129/146 | 129/146 |
| 32 | plain | Math Fruits | 2 | 21.0 | 19.9 | 126/146 | 122/146 |
| 32 | across edges | Classic | 1 | 24.7 | 23.2 | 130/146 | 130/146 |
| 32 | across edges | Classic | 2 | 21.0 | 20.7 | 125/146 | 120/146 |
| 32 | across edges | Math Fruits | 1 | 21.9 | 22.1 | 123/146 | 127/146 |
| 32 | across edges | Math Fruits | 2 | 19.4 | 18.2 | 119/146 | 122/146 |
| 96 | plain | Classic | 1 | 22.9 | 20.2 | 126/146 | 122/146 |
| 96 | plain | Classic | 2 | 19.9 | 16.9 | 122/146 | 115/146 |
| 96 | plain | Math Fruits | 1 | 21.1 | 19.3 | 124/146 | 121/146 |
| 96 | plain | Math Fruits | 2 | 19.0 | 16.8 | 117/146 | 114/146 |
| 96 | across edges | Classic | 1 | 20.9 | 20.1 | 124/146 | 124/146 |
| 96 | across edges | Classic | 2 | 18.4 | 18.6 | 117/146 | 121/146 |
| 96 | across edges | Math Fruits | 1 | 19.6 | 16.9 | 120/146 | 121/146 |
| 96 | across edges | Math Fruits | 2 | 18.7 | 16.2 | 116/146 | 115/146 |

### Where the time goes

- On Android 10 and later the ground, trail and bent grass are now one layer. A 96-cell playback recorded it 79 times in 400 frames: once per move.
- On the frame after a move, the UI thread presses the grass under the whole body (about 5 ms for 96 cells, measured before the last saving, which skips blades far from the body) and records the layer (about 3.5 ms).
- In every frame, the live pass takes about 1.6 ms at 96 cells: pressing 0.3, blade pressures 0.2, building triangles 0.4, drawing them 0.3, flowers 0.15, the rest loop overhead.
- On the render thread at 96 cells, issuing the frame is about 27 to 29 ms in every build, old or new. Most of that is the snake's own mesh.
- At 4 cells, switching single draws off (in a temporary build) showed none that stands out: the differences were within the run-to-run noise of about 2 ms.
- Recording the layer one frame after the move, to split the work, was tried in a temporary build: 17.2 fps against 17.4, the same moves made, 8 runs, 96 cells across edges. It had somewhat fewer long gaps (28 against 34 a run). Not adopted.

Probe figures were taken with the emulator under load, so treat them as a guide.

### First version

The first version redrew all the bent grass every frame. Its table (8 runs a build on each line, another session):

| Snake length | Today | Grass | Moves made, today | Moves made, grass |
|---|---|---|---|---|
| 4 cells | 31.3 fps | 30.1 fps | 93.6% | 92.9% |
| 32 cells | 29.8 fps | 27.4 fps | 93.1% | 91.7% |
| 96 cells | 26.3 fps | 22.5 fps | 90.1% | 86.5% |
| All cases | 29.1 fps | 26.7 fps | 92.2% | 90.3% |

Every run of it is in [timing-first-version.csv](timing-first-version.csv).

## How the timing was run

Two builds, both the pacing build:

- **today**: `build/phone/SnakeMath-test-2026-12-24-screens.apk` (its code is identical to a rebuild of HEAD `1c4be28`), with a test APK built from HEAD.
- **grass**: `./gradlew.bat :app:assemblePacing :app:assemblePacingAndroidTest -PsmPacing=true` with the T-039 changes.

Each row is one run of the existing timing script, after `adb install -r` of that build's two APKs. Gradle was stopped first (`./gradlew.bat --stop`) and nothing was built during timing.

```
RECEIPTS=<folder> CSV=rows.csv FIXTURE=com.acp.snakemath.feature.classic.ClassicLengthPlaybackTest#playAtFixedLength \
  bash docs/verification/T-024/measure.sh pacing default <interior|wrap> <4|32|96> <run>
```

Math Fruits uses `FIXTURE=com.acp.snakemath.feature.mdas.MdasLengthPlaybackTest#playAtFixedLength`.

Run 1 timed today's board and then the grass board for each case. Run 2 went in the other order, so that a slow or fast spell of the emulator does not favour one build. Every row is in [timing-second-version.csv](timing-second-version.csv).
