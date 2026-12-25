# T-039 Grass board trial

**Owner:** Dev with Claude · **Created:** 2026-12-24 · **Source:** [P-032](P-032-coins-snakes-boards.md)
**Status:** Done on 2026-12-25, except that the grass is still somewhat slower than the old board in the emulator. Dev found no lag on a Samsung phone. [Worklog](../worklog/T-039-2026-12-25.md)
**Implementation:** Sonnet, high effort. Complex: rendering inside every frame, with a speed limit.

## Requirement

The board looks like real grass that feels the snake's weight, and the game stays as smooth as today.

## Steps

1. Measure today's board first: 4, 32 and 96 cells, plain and across edges, with the pacing build.
2. Draw the ground and the standing blades once into a picture. Remove the grid lines in both modes.
3. Draw moving blades only near the snake, its trail and the fruits. They bend away, lie flat and stand up again in about 3 seconds. Blades below the snake overlap its edge a little.
4. The trail follows the snake across edges, and stops while the game is paused.
5. Fruits: a deeper shadow, pressed grass, and a short fall with a squash when they appear. A fruit can be eaten from the moment it appears.
6. The mouth opens about two cells before a fruit. The head and snout keep their shape, and a lower jaw shows a little in front. It shows 0.3 of a cell when fully open and narrows to a soft, rounded point (Dev, 2026-12-24: not a circle or oval, and not a triangle). The fruit is pulled in, and a bump travels down the body. In Math Fruits the mouth opens for wrong fruits too, so that it gives no hint.
7. Measure again, in turns with today's board. If it is slower, use fewer blades or simpler bending, and report the numbers.
8. With the system's "remove animations" on: no fall, no swaying, no bump.

## Definition of done

- [x] The board matches [grass.png](../design-system/shop/grass.png) and the [preview](../design-system/shop/prototype.html)
- [ ] The frame rate and made moves in P-032 section 7 are met in the emulator, with the numbers recorded. **Partly:** above 30 fps and 95% of moves at 32 and 96 cells, but below the old board in most pairs. Dev played it on a phone and told Claude to go on
- [x] Nothing is decoded, and no large object is created, in a frame
- [x] Rules, scores, collisions and spawning are unchanged (existing tests)
- [x] The mouth opens the same way for right and wrong fruits (test)
- [x] Build, unit tests, lint and both modes' game tests pass
- Removed by Dev on 2026-12-25: playing a trial APK on the Vivo before the next steps

## Existing behaviour that must not change

- Rules, speed, input, crickets, the pause and results cards, the number and place of fruits

## Files and lines that matter

- `core/ui/drawing/`: `GameBoard.kt`, `ClassicAmbientBoard.kt`, `ClassicAmbientDrawing.kt`, `AppleDrawing.kt`, `SnakeDrawing.kt`, `PreparedSnakeHead.kt`, `ClassicMeshLayer.kt`
- The idea in code: [scene.js](../design-system/shop/scene.js)

## Reference

[prototype.html](../design-system/shop/prototype.html), GRASS with LEAFY

## Out of scope

- Coins, shop, other boards and snakes, the pictures in Modes, levels and results

## Session A review, 2026-12-25

After the report below, a second implementer made pressing the grass cheaper: a move now works out only the grass near the head and the tail, and a test compares it with the full calculation over 4,000 random moves. Drawing all spots in one call was tried, gave nothing and was removed. Session A's checks and the final speed are in the [worklog](../worklog/T-039-2026-12-25.md).

## Implementation report

Session B, Claude Sonnet 5.6 (`claude-sonnet-5-6`), 2026-12-25. Nothing is committed. Waiting for Session A's review and tests. Updated after Session A accepted the look and asked for the bent grass not to be redrawn every frame.

### Speed: the limit is still missed for longer snakes

| Snake length | Today | Grass | Moves made, today | Moves made, grass |
|---|---|---|---|---|
| 4 cells (plain) | 23.3 fps | 23.2 fps | 87.3% | 87.6% |
| 32 cells | 22.4 fps | 21.4 fps | 85.5% | 85.8% |
| 96 cells | 20.1 fps | 18.1 fps | 82.6% | 81.5% |
| All cases | 21.6 fps | 20.5 fps | 84.7% | 84.4% |

At 4 cells the two boards are level. At 32 cells the grass board draws 4% fewer frames and at 96 cells 10% fewer. Moves made are level up to 32 cells and slightly lower at 96. The first version was 4%, 8% and 14% behind.

20 runs a build, in turns in one session. The emulator was much slower than in the first session for both builds, so both miss 30 fps by more than before. All runs are in [the verification record](../verification/T-039/README.md).

### What changed

- Grass and flowers are drawn once into a picture. On Android 10 and later the whole ground, with bent grass and trail, is one layer drawn again only when the snake moves or a fruit changes. A frame draws only the few cells the head is bending, a landing fruit's ground and the swaying blades.
- The trail and rising grass now step once a move, and rising blades no longer tremble.
- The unused grass seed and grass time are removed (`GameUiState`, `RoundRules`, `GameViewModel`, navigation).
- The grid lines are gone in both modes. The board's frame is the lighter green of the preview.
- Grass bends away from the snake, lies flat behind it and stands up again in about 3 seconds. The trail crosses edges, stops while paused and starts fresh with a new round.
- Fruits have a deeper shadow and pressed ground, and fall and squash when they appear. They can be eaten from the first moment.
- The mouth opens from about two cells ahead, for right and wrong answers alike and across edges, and closes smoothly if the snake turns away. The fruit is pulled in and a bump travels down the body.
- The mouth does not open for crickets, and they make no bump.
- With "remove animations" on there is no fall, swaying or bump. The trail stays.
- Classic's old tufts are gone. Crickets are as before.
- Rules, scores, spawning, speed, input and state changes are untouched. The still pictures on other screens are untouched.

### Files

- New, in `core/ui/drawing/`: `GrassField.kt` and `BoardMotion.kt` (what is remembered between frames, plain Kotlin), `GrassDrawing.kt`, `MouthDrawing.kt`, `SnakeBump.kt`, `FruitWeight.kt`, `BoardEffects.kt`.
- Changed: `GameBoard.kt`, `ClassicAmbientBoard.kt`, `ClassicAmbientDrawing.kt`, `ClassicMeshLayer.kt`, `SnakeArt.kt`, `SnakeDrawing.kt`, `GameDrawingTokens.kt`, `ClassicGameScreen.kt`, and the mesh renderer in `src/debug`. In `feature/game/`: `GameUiState.kt`, `GameViewModel.kt`, `RoundRules.kt`; and `SnakeMathNavHost.kt`.
- Tests: new `BoardMotionTest.kt` and `GrassBoardTest.kt`; changed `GameBoardTest.kt`, `MdasBoardTest.kt`, `ClassicRendererExperimentTest.kt`, `ClassicAmbientBoardTest.kt`, `GameViewModelTest.kt`, `MdasGameViewModelTest.kt`, `ClassicBestScoreTest.kt`, `ClassicCricketScreenTest.kt`, `ClassicLengthPlaybackTest.kt`.
- Pictures and timing: `docs/verification/T-039/`.

### Checks

- `assembleDebug`, `assembleDebugAndroidTest`, `testDebugUnitTest` and `lintDebug` pass: 321 unit tests (311 before, 13 new, 3 removed), lint 0 errors and 37 warnings, as before.
- `assemblePacing -PsmPacing=true` passes.
- New tests show the grass pictures are drawn once, the layer is recorded after a move and not between its frames, and a layered frame matches the ground drawn afresh at the start of a move (at most 14 of 1,142,484 pixels differ). Nothing is decoded in a frame. Small memory use per frame was not profiled.
- On the emulator: board, grass, mesh, renderer, cricket and lifecycle tests (52), both modes' game, gesture, layout and edge tests (42), and head, best score and renderer replay tests (9).
- One test does not pass within its class: `ClassicMeshBoardTest.longWrappingSnakeMatchesReference` gets no frame from the old renderer within 15 seconds. It passes when run alone, and fails the same way with the layer switched off. Some of the old renderer's 96-cell frames take up to 9 seconds in this emulator now.

### Checks that changed, and why

- `GameBoardTest`: "snake here" and "no snake here" now look for the body's yellow-green, not just green, because the grass is bright green.
- `MdasBoardTest`: the hole check does the same. The check of the three fruits' size and shape turns off the new shadow, hollow and pressed grass, which would count as part of the fruit. Its limits are unchanged.
- `ClassicRendererExperimentTest`: the corner check counts only snake colours, because grass pressed near the snake changes pixels too.
- Three unit tests of Classic's old tufts were removed with the tufts.
- `GameViewModelTest` and the other tests that named the grass seed or grass time: only those assertions were removed. Where grass time stood for "nothing moves while paused" or "motion follows real time", the interval fraction is asserted instead.
- No limit or threshold was changed. `longWrappingSnakeMatchesReference` (ISS-029) compared pixels and passed when run alone.

### Differences from the pictures

- The app's snake has no dark outline like the preview's. I did not change the snake.
- 12 blades a cell, not 16. Bent blades are plain triangles.
- One blade in every other cell sways, not every blade. Flowers are still unless something is on them.
- The grass bends in a narrower strip beside the snake, and blades pressed only a little stay upright.
- No blades are drawn over the snake's edge next to a fruit, so fruits stay clear.
- The trail and rising grass step once a move instead of changing every frame.

### Older renderer and older phones

- The old renderer, which release uses until T-043, shows the grass, trail, fruits and mouth. The bump lies over the spots and has no shadow of its own. It was not timed.
- On Android 9 and older the grass stays still, with no trail, hollows or bump. The app runs from Android 6. There is no layer there, and on a software canvas everything is drawn each frame.

### Not run

The full phone suite, `ModesScreenTest` (nothing there changed), the Vivo, a release build and tablet timing.

### Open points

- Speed at 32 and 96 cells. What is left is spread out: pressing the grass under the whole body once a move, recording the layer once a move and the live pass each frame. At 96 cells the render thread is mostly busy with the snake itself, in old and new builds alike. Recording the layer a frame later did not help. The emulator's graphics are simulated, so the Vivo may differ either way. Not tried: pressing only the head and tail cells on a move instead of the whole body.
- The board now holds two pictures of its own size and one layer (about 9 MB each on a 1440x3120 phone). Drawing the pictures when a board screen opens was not timed.
