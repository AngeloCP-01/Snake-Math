# T-046 Phase 1 implementation report

The changes are in the `feature/m9-board-food` worktree, based on `6de2ffb`. Phase 1 covers code, tests and source review. Build and device verification are pending.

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
