# T-047 implementation report

The implementation and review fixes are on `feature/m9-critter-motion`, based on `b7eea12`. The engine, game models, catch cells, rewards and growth rules are the same as the baseline.

## Changed files

- `CollectibleArt.kt` ports the six pose sets. `BoardLook.kt` holds the pose tables and artwork bounds. `CritterMotion.kt` samples the four-step cycle and calculates straight-edge clearance.
- `ClassicAmbientBoard.kt` eases travel through the engine's catch midpoint and takes the facing from the engine. `ClassicGameScreen.kt` supplies the committed move ordinal for blink scheduling.
- `CritterAtlas.kt` prepares one atlas off the main thread and caches the last prepared theme across activity recreation. `GameBoard.kt` keeps the board mounted while the atlas loads. `ClassicAmbientDrawing.kt` draws the current pose in both renderer paths, including during the existing mouth pull, shrink and wrap. `BoardMotion.kt` continues to drive the bite and bump.
- `CritterMotionTest.kt`, `ClassicAmbientBoardTest.kt` and `ClassicBoardFoodTest.kt` cover actual atlas indices at step boundaries, deterministic sampling, the catch midpoint, continuity, grounded crawlers, top-row hover, jump shape and the anchor limit.
- `ClassicBoardFoodPixelsTest.kt` checks changing limbs and wings, planted feet, the rendered frog anchor in all four corners at 20 dp per cell, and pixel repeatability after rendering a different frame. It covers both drawing paths. `t047Stills=true` writes the eight-frame pose sheet and six native 12 × 20 board shots under the test app's `files/t047`.
- `ClassicLengthPlaybackTest.kt` and [measure.sh](../verification/T-024/measure.sh) add `smLengthCritters=2` via `CRITTERS=2`. The default is zero. The fixture uses APIs available on `main`, avoids the snake and its next eight head cells, and replans a critter if a replacement apple occupies its route. A seeded 48-cell wrap regression checks replacement food and both routes. The dump records the critter count and checks that the fixture reported it.

## Review fixes and native choices

1. The grounded anchor can shift at most .3 cell from the eased position, measuring both axes together. The sprite scales down where necessary to fit straight edges within that budget. The frog's clearance uses separate body and kick bounds so its extended foot does not enlarge the space beside its head. The existing rounded frame may cover tips at corners. Lift is measured separately from the grounded anchor.
2. While an atlas is pending, the board and swipe handling stay mounted. Only the critter artwork waits. The process retains one cached atlas, keyed by critter, for reuse across activity recreation.
3. The renderer uses the design's pose zero for neutral rest. The atlas contains only the approved pose slots.
4. Each jump uses one height for its entire arc. The top-row caps account for the full tilted outline on level routes, takeoff from the top row and landing on the top row. The cricket caps are .355, .59 and .45 cells, respectively. The frog caps are .195, .34 and .20 cells. Interior jumps retain the approved lift.
5. One engine tick maps to 171 design milliseconds. The firefly has six wingbeats and two full bob waves per four ticks. Consecutive critter IDs are half a wave apart, and the top-row firefly hovers lower.
6. The frog uses its ID, both snapshot cells and the committed cycle ordinal to select the design's blink window. The grounded engine snapshot stores the landing cell at both ends. A repeated landing blinks once per four cycles, and the ordinal fold varies which cycle blinks across successive groups of four.
7. Critters appear at full opacity. The existing fruit pull, shrink, mouth and bump timing remain in use.
8. The fixture replans only the affected critter during a cycle if food spawns on a reserved cell. The normal next-cycle route and food spawner remain in use.
9. The tested pose index is the one passed to the atlas. The tests check both sides of each boundary and capture an intervening pose before repeating the pixel comparison.

## Texture memory

Atlas slots use a one-pixel gutter at 120 pixels per cell, the maximum before gutters on a 1440 px wide board with 12 columns. The frame reuses the source rectangles, paint and motion sample.

| Active board critter | Atlas pixels | ARGB pixel bytes |
| --- | ---: | ---: |
| Cricket | 1536 × 73 | 448,512 |
| Iguana | 1661 × 97 | 644,468 |
| Frog | 1992 × 103 | 820,704 |
| Firefly | 972 × 139 | 540,432 |
| Ant | 1639 × 107 | 701,492 |
| Snail | 1540 × 98 | 603,680 |

These are pixel payloads for one atlas including gutters. GPU storage and driver overhead depend on the device.

## Changes to existing tests

- `ClassicAmbientBoardTest` replaces the old linear quarter-point and parabola with the approved ease and arc. It checks the full arc for top-row routes and interior routes while preserving the midpoint and catch-switch checks.
- `ClassicBoardFoodTest` retains straight grid containment and the .14-cell minimum jump rise for cricket and frog. It tests the .3-cell anchor budget in place of the requirement to fit every tip inside the rounded corner. Crawler lift is zero and fireflies retain lower top-row hover.
- `ClassicBoardFoodPixelsTest.preparedArtworkFitsInsideItsBoxBeforeBaking` checks every approved pose, including the tighter frog clearance, in place of the unused static critter drawings. It retains the original cricket size and food bounds tolerances.
- `ClassicBoardFoodPixelsTest`, `BoardThemesTest` and `ClassicCricketScreenTest` prepare the matching atlas before critter pixel checks and still captures so those checks are independent of background loading time.

## Verification

The owner reported a successful build and 457 passing unit tests on the pre-review implementation. After the review fixes, source checks covered the changed signatures, renderer readiness and draw order, and the playback fixture. The design JavaScript confirmed the pose indices around the boundaries. A numerical sweep of 65,712 jump samples found a maximum anchor shift of .299 cell and stayed within the straight top edge. The alternating landing calculation gave 16 blinks per landing in 128 cycles. `git diff --check` and the shell syntax check passed.

The owner reported that the review-fix build passed 460 unit tests with zero failures and that speed was checked. The updated playback test's use of `main` APIs was checked from source. The pacing comparison uses the same fixture on both revisions with `CRITTERS=2` and matching board and course settings.

### Phone emulator

Installed the supplied `app-debug.apk` and `app-debug-androidTest.apk` with `install -r` on `emulator-5554`. Ran each class in its own instrumentation command.

| Class | Passed | Skipped | Failed |
| --- | ---: | ---: | ---: |
| ClassicBoardFoodPixelsTest | 13 | 2 | 0 |
| ClassicCricketScreenTest | 5 | 0 | 0 |
| BoardThemesTest | 7 | 3 | 0 |
| ClassicMeshBoardTest | 12 | 0 | 0 |
| ClassicGameScreenTest | 8 | 1 | 0 |
| ClassicGameLifecycleTest | 11 | 0 | 0 |
| CoinBoardTest | 2 | 0 | 0 |
| **Total** | **58** | **6** | **0** |

The skips were opt-in fixtures. They were `saveCritterMotionStills`, `saveBoardFoodAndEatingStills`, `saveGameScreens`, `saveBoardStills`, `saveAllPairs` and `captureClassicStatesForNativeReview`. There were no frame-commit or PixelCopy failures in the class runs.

The debug app preferences file `files/datastore/snake_math.preferences_pb` had the same SHA-256 before installation and after testing and capture:

`aa644876ac567a4bf8d14a2a8b6da522ea05899eb20d3826258655fa44927349`

Ran `ClassicBoardFoodPixelsTest#saveCritterMotionStills` separately with `t047Stills=true`. It passed. Retrieved the source images with binary `adb exec-out` and used System.Drawing to assemble the board sheet. The [48-still pose strip](../verification/T-047/poses.jpg) is 1408 × 828 px. The [six-board sheet](../verification/T-047/boards.jpg) is 1500 × 1700 px.

Compared the images by eye with the [approved pose sheet](../design-system/critter-motion/poses.png). The silhouettes, changing legs and wings, jump tilt, grounded crawler feet, and shadows were visible as expected. The firefly's bob height differs at some moments because it loops within four game steps. Both critters were visible on each native board, with no clipping apparent at the sampled edge positions.

The supplied APK's pose strip clips the lower tip of the grounded cricket's shadow at the caption. At 64 px per cell the shadow reaches about y = 116.2, and the old caption starts at y = 115. The strip fixture now gives the image four more pixels of height, moving the caption to y = 119. This is a capture-only change. The published JPGs document the supplied APK. Rebuild and reinstall the debug androidTest APK, rerun `saveCritterMotionStills` with `t047Stills=true`, and replace the pose JPG to verify the corrected strip.
