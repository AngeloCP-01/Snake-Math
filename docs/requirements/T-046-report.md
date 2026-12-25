# T-046 implementation report

The changes are in the `feature/m9-board-food` worktree. Phase 1 began at `6de2ffb`. The first device round used the merged T-045 build, and the fixes from that round await a rebuild.

## Changed files

| Files | Change |
| --- | --- |
| `BoardLook.kt`, `AppleDrawing.kt`, `CollectibleArt.kt` | Define all six Classic pairs beside the board look. Reuse the apple and orange and port the remaining art from `food.js`, including the STONE snail. Prepare the new sprite textures from Kotlin paths. |
| `ClassicAmbientBoard.kt`, `ClassicAmbientDrawing.kt`, `BoardMotion.kt` | Keep the existing hop and catch coordinates. Fit the sprite and its shadow inside the board, open the jaw based on proximity, and use the engine's planned catch for pull-in and the committed bump. |
| `FruitWeight.kt`, `GameBoard.kt`, `SnakeBump.kt`, `SnakeDrawing.kt`, `SnakeGeometry.kt` | Share the original jaw drawing and fruit pull timing. Keep the original reference ordering for ordinary food and coins. Draw critter bumps behind the markings with widened coverage, using a prepared shaded bitmap mesh on older hardware. |
| `BoardPicture.kt`, `ShopScreen.kt` | Show the selected board's food in the shop board card and the preview that already showed an apple. |
| `strings.xml` | Use “food” in the Classic instructions, keep CLASSIC APPLE and announce the selected food on the Classic board. |

All gameplay decisions still come from the existing engine state. The change is in the UI and drawing layer. The Math Fruits drawing call still uses the existing orange, guava and apple.
Both gameplay modes pass the renderer's running flag. Only Classic supplies an ambient board, so its presence selects Classic food and critter rendering even before any critters appear.

## Drawing choices

- At the boundary, shift a critter inwards when its footprint or shadow extends past the board. Resting sprites leave at least 0.16 cell of lift clearance on the top row. Scale the hop arc to the available clearance while preserving its timing.
- Keep the complete firefly gradient in its prepared texture. Its body, wings and light remain visible together. The NIGHT background dot colours and animation are unchanged pending visual comparison.
- Preserve the source transforms for candy, green apple and cricket. Candy and the green apple get placement clearance only where their artwork reaches a board edge. The added fruit art uses the app's moving shadow. Critter shadows use `food.html`'s opacity, colour, offset and radii.
- Use the original continuous jaw path for every collectible. Its path and paint objects are reused. The reference renderer reuses its markings clip with the critter's bump footprint added while the bump is active. The older hardware canvas uses a prepared shaded bitmap and reusable mesh coordinates for the critter bump.

## Tests written

- `ClassicBoardFoodTest.kt` checks the exact mapping, cricket scale, edge clearance and visible top-row hops for every critter, including hops in place.
- `BoardMotionTest.kt` checks proximity, wrapped catch plans, a landing catch compared with fruit timing, and no pull or bump at and after phase .95 when a critter hops away or the snake turns away.
- `ClassicBoardFoodPixelsTest.kt` checks food and critter colours, all four edges, open and closed jaws, a wrapped planned swallow, and the widened gold band over a critter bump on the reference renderer. Mesh tests request an ordinary launch and assert that culled copies actually drew. Art bounds, the cricket scale and the Math Fruits palette are also checked. The phone fixture and test dimensions derive from `ClassicConfig.phone().board`.

## Existing tests changed

- `ClassicAmbientBoardTest.topRowHorizontalAndInPlaceHopsKeepTheSpriteInsideTheGrid` checks the enlarged sprite's actual top bound instead of the old sprite origin. It still asserts the original hop height and takeoff.
- `BoardThemesTest.saveBoardStills` and `saveAllPairs` now supply the one Classic food and themed critter for their opt-in screenshots. The old fixtures mixed the three answer fruits into Classic.
- `ModesScreenTest` and `ModesLayoutTest` expect the updated instructions and keep the existing display and layout assertions.
- `ShopNavigationTest` asserts the carrot announcement after selecting SNOW and the apple announcement for the default board. `ClassicGameScreenTest` checks that pause hides the new Classic board description. `ClassicRendererExperimentTest` finds the navigated board by its existing tag, regardless of which board theme is selected.

## Phase 2 verification

The approved review changes cover findings 1–10. The phone fixture derives from configuration for finding 11. The T-045 merge and verification on the 12 × 20 phone board are reserved for the owner and Phase 2. `git diff --check`, the untracked-file whitespace scan, and XML resource checks passed. The original jaw source and the food-free pause and loss scenes match the base. Gradle, lint, unit tests, instrumentation, ADB and emulators were reserved for Phase 2.

Verify the reference renderer on an Android 9 or older device and the mesh on API 29 or newer. Compare GRASS frame time and first-board preparation against the base, and review the NIGHT glow at gameplay size. The raw-art and pixel thresholds, low-density edge appearance, and parity of the older bump shading need device results. The hop and catch comparison assumes the renderer receives successive committed poses, like the existing fruit animation. A multi-move gap between rendered snapshots does not reconstruct older critter catches.

## Phase 2 first device round

The supplied debug APKs came from the merged T-045/T-046 checkout at `0a010d2`. Both installed with `adb -s emulator-5554 install -r`. The test emulator runs API 34. Its physical size (1440 × 3120), density (560), font scale (1.0), and media volume (8) matched before and after. The SHA-256 digest for `files/datastore/snake_math.preferences_pb` matched before installation and after the captures: `aa644876ac567a4bf8d14a2a8b6da522ea05899eb20d3826258655fa44927349`.

The owner reported 450 unit tests passed, 0 skipped and 2 failed on those sources. The Gradle XML identifies the two exact assertions below. Debug app and instrumentation APKs were supplied by the owner. Lint, release and pacing build results for this revision are pending. This session ran no Gradle commands.

| Instrumentation selection | Passed | Skipped | Failed |
| --- | ---: | ---: | ---: |
| ClassicBoardFoodPixelsTest | 7 | 0 | 0 |
| BoardThemesTest | 7 | 3 | 0 |
| ClassicCricketScreenTest | 5 | 0 | 0 |
| ClassicGameScreenTest | 8 | 1 | 0 |
| ClassicMeshBoardTest | 12 | 0 | 0 |
| CoinBoardTest | 2 | 0 | 0 |
| MdasBoardTest | 7 | 1 | 0 |
| PauseOverlayTest | 9 | 0 | 0 |
| ShopScreenTest | 21 | 1 | 0 |
| ShopNavigationTest | 3 | 0 | 0 |
| ModesScreenTest, separate invocation | 5 | 0 | 0 |
| ClassicRendererExperimentTest, four changed cases | 4 | 0 | 0 |
| **Requested run** | **90** | **6** | **0** |
| BoardThemesTest.saveBoardStills, with `t042Stills=true` | 1 | 0 | 0 |
| ClassicCricketScreenTest.pairSupportsPauseCatchGrowthResultsAndRetry, with `t023Stills=true` | 1 | 0 | 0 |

Each class ran in its own `adb -s emulator-5554 shell am instrument -w -r -e class …` invocation. The four renderer cases were `launchSelectionIsScopedToTheActivityAndClassicBoard`, `nonreferenceModeRequiresAValidRunId`, `visibleShadingRequiresAnExplicitValidClassicLaunch`, and `ordinaryClassicMeshLaunchSurvivesBackgroundResumeAndRestart`. The six skips were opt-in fixtures. There were no frame-commit or pixel-copy failures and no failure reruns. Raw receipts are in the scratchpad under `t046-device`.

### Pictures inspected

- [Six boards](../verification/T-046/boards.jpg) shows each food and critter, including the approved snail. The supplied fixture uses a 12 × 16 board, LEAFY, and one resting critter per board.
- [Catch and top-row hop](../verification/T-046/eating.jpg) shows two crickets at spawn, the board after the catch, and the remaining cricket mid-hop. This uses the actual 12 × 20 Classic phone board. The top-row cricket is visible inside the frame. The apple beside it can put its leaf past the top of the playable rectangle. The supplied fixture did not capture the approach, half-swallow and traveling bump at their requested phases.
- [Shop board cards](../verification/T-046/shop.jpg) shows all six foods on the cards and the green apple in the large preview.
- [NIGHT enlarged](../verification/T-046/night.jpg) shows the firefly's steady light, wings and orange body clearly against the smaller background dots. I left the background brightness as it was.

The new opt-in case `ClassicBoardFoodPixelsTest#saveBoardFoodAndEatingStills` uses `-e t046Stills true`. It produces six boards with a mid-hop critter and a second critter at an edge, using the approved skin combinations and the merged Classic phone clearance. It also captures the two-cell approach, one-cell approach, half-swallow, and committed bump. The final board and eating sheets and NIGHT view need captures from the rebuilt APK. The shop picture already shows the unchanged shop code.

### Fixes after the first device round

- `ClassicAmbientBoardTest.topRowHorizontalAndInPlaceHopsKeepTheSpriteInsideTheGrid` (line 54) and `ClassicBoardFoodTest.critterArtworkHasRoomOnAllEdgesDuringFlight` (line 45) both asserted an exact nonnegative top bound. A Float32 reproduction puts the old cricket apex at `−1.4901161 × 10⁻⁸` cells beyond the grid. The final sprite coordinate is now clamped to the existing top bound after scaling the arc. A Float32 sweep over 1,260 combinations of sprites, edge routes, hop steps and phases found 4 violations before the clamp and 0 after it. The JUnit assertions remain strict, and the visible-apex check was tightened to the same zero bound.
- On the narrower Classic phone ring the drawable food is kept entirely on the playable side. The Classic red and green apple get leaf clearance at the top, and the wider candy and dragon fruit get room during squash at the sides. Classic fall height now scales to the space above the sprite so new food stays visible as it lands near the top. The board clip still protects the frame, and the existing food shadow follows the adjusted fall. The Math Fruits and coin positions and fall use their original path.
- The pixel fixtures now use the merged 1.5 dp phone clearance for Classic. They check all four edges for food as well as critters, and check that a newly spawned orange is visible on its first drop frame. The prior critter limits and mouth checks are retained.

### Pending verification after the rebuild

- Unit reruns: `ClassicAmbientBoardTest` and `ClassicBoardFoodTest`. The numerical check above is separate from JUnit.
- Device reruns: `ClassicBoardFoodPixelsTest`, `ClassicCricketScreenTest`, `BoardThemesTest`, `CoinBoardTest`, and `MdasBoardTest`. Run the opt-in `saveBoardFoodAndEatingStills` separately for the final pictures.
- The deliberate-break pixel check still needs a rebuilt mutated APK. A temporary change to the Classic red apple fill, with its board mapping and announcement unchanged, can exercise the existing pixel assertion before restoring the proper APK.
- No pacing rows were collected this round. The balanced base GRASS, new GRASS and new NIGHT runs, lint, and release and pacing build evidence are pending. The reference renderer ran on API 34, so the physical API 23–28 bitmap-mesh path is still unverified.

## Final round (Session A, 2026-12-26)

Codex reached its usage limit at the start of this round, so Session A ran it. The items listed as pending above are done unless named under "Not done".

- **Unit tests:** 452 passed, 0 failed, 0 skipped. **Lint:** 0 errors, 28 warnings. Debug, androidTest and pacing builds succeed.
- **Can the test fail?** With SNOW set to apple and ant, `ClassicBoardFoodPixelsTest` failed in 2 of 9 cases. Both stopped at the spoken food name, before the colour checks.
- **Phone tests on the finished code:** `ClassicBoardFoodPixelsTest` 8 passed, 1 skipped; `ClassicCricketScreenTest` 5 passed; `BoardThemesTest` 7 passed, 3 skipped; `CoinBoardTest` 2 passed; `MdasBoardTest` 7 passed, 1 skipped. None failed. The picture case passed when switched on.
- **Pictures:** `boards.jpg`, `eating.jpg`, `night.jpg`, and `shop.jpg` from the first round. These replaced the first-round pictures that the notes above describe.
- **Saved data** of the debug app is unchanged.

### Speed

Classic, 96 cells, interior course, in run order. "Old" is the finished T-045.

| Build | Board | fps | Gaps over 100 ms | Longest ms | Result |
|---|---|---:|---:|---:|---|
| Old | GRASS | 47.3 | 0 | 90 | pass |
| New | GRASS | 41.2 | 0 | 78 | pass |
| New | GRASS | 42.5 | 0 | 74 | pass |
| New | NIGHT | 41.7 | 0 | 70 | pass |
| Old | GRASS | 38.0 | 1 | 114 | pass |
| Old | GRASS | 39.8 | 1 | 150 | pass |
| New | GRASS | 40.9 | 1 | 200 | pass |
| New | NIGHT | 40.8 | 1 | 102 | fail: 137 of 146 moves |
| New | NIGHT | 25.7 | 7 | 200 | fail: fps, gaps, moves |
| Old | NIGHT | 26.6 | 9 | 250 | fail: fps, gaps, moves |
| Old | NIGHT | 24.5 | 12 | 200 | fail: fps, gaps, moves |
| New | NIGHT | 24.9 | 9 | 130 | fail: fps, gaps, moves |

GRASS averages 41.7 fps old and 41.5 new. The last four runs were slow on both builds alike, so the cause is the emulator or the PC and not this change.

### Not done

- The replay never shows a critter, so the cost of drawing critters was not measured.
- Android 9 and older, with the older drawing on a real device.
- The release build was not made.
