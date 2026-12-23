# T-027 evidence

[T-027](../../requirements/T-027-mdas-gameplay.md) makes MDAS playable. This file covers Tasks 1, 3 and 4. Later tasks add to it.

## Task 1: crossing snake and lettered apples (2026-12-23 to 2026-12-24)

**Conditions:** `emulator-5554` (API 34, 1440 × 3120, 560 dpi), debug build, `MdasBoardTest` drawing `GameBoard` at 328 × 428 dp, which gives 25 dp cells. Base revision `0607422` plus the uncommitted working tree. Not checked on a phone or tablet.

### Stills

Every picture exists as `<name>-mesh.png` (debug and pacing builds) and `<name>-reference.png` (release) in [stills](stills/).

| Name | Shows |
|---|---|
| `interior96` | 96 cells inside the board, 48 of them repeated |
| `wrap96` | 96 cells crossing every edge |
| `cross12` | One right-angle crossing, tail three cells away |
| `tail-1`, `tail-2` | The third move of that snake at phases 0.1 and 0.9: the tail reaches the crossing |
| `tail-3`, `tail-4` | The fourth move at phases 0.1 and 0.9: the tail leaves it |
| `labels` | A, B and C on the body and off it, and C in the top corner |
| `head-over-apple` | Extra picture: the head half a cell into an apple |
| `classic-apple` | Apples without a letter |

### Judgments

| Question | Mesh | Slower renderer |
|---|---|---|
| 1. The body has no gap, hole or missing piece. | Yes | Yes |
| 2. The head is above everything. | Yes | Yes |
| 3. Every letter is easy to read, on and off the body. | Yes | Yes |
| 4. Does the crossing flip between `tail-1` and `tail-4`? (mesh only) | Yes before the fix, no after it | Not asked |

**Line 4.** Before the fix, `cross12` had the strand nearer the head on top, and `tail-1` to `tail-3` had the tail on top. `ClassicMeshDrawing.body` now draws the `tail` buffer before `middle`, the one change the task allows. The saved stills are from after the fix.

**Expected, and seen:**
- The slower renderer joins the two strands of a crossing diagonally, and as the tail arrives the join looks like the tail lies on top.
- Spots of the lower strand show through the upper one. On `interior96`, where half the cells are doubled, the spots are dense and overlap.

**Other things seen:**
- **Crossings across a board edge** do not follow "newer on top". At the top left of `wrap96` the tail tip lies over a newer part of the body, in both renderers, before and after the fix. The two strands belong to different wrap copies, and copies are drawn one whole body after another. By the code, the order does not change while the snake moves. That was not checked frame by frame.
- **`interior96` is hard to follow.** It reads as a woven mat. The body is continuous, but a player could not easily trace it. This needs 48 repeated cells.
- **Top row:** the enlarged apple's leaf is mostly cut off by the grid edge. The unlabelled apple already loses a little there.

### Letters

Cream ink, measured by `labelsAreLargeAndStayInsideTheApple` in both renderers:

| Letter | Height | Width |
|---|---:|---:|
| A | 10.6 dp | 0.39 cell |
| B | 10.9 dp | 0.35 cell |
| C | 10.9 dp | 0.34 cell |

The limits are at least 9.5 dp and at most 0.8 of a cell. Text size 30, apple scale 1.15 and width limit 34 are used as planned. The letters sit centered and do not touch the apple's edge. The two `classic-apple` files are byte for byte the same as the ones saved before the change.

### Red, then green

| Test | Red for | Green |
|---|---|---|
| Whole class | No `description` parameter on `GameBoard` (compile error) | Yes |
| `labelsAreLargeAndStayInsideTheApple` | `A` 5.7 dp tall (and earlier `8` 5.7 dp, before the change to letters) | Yes |
| `meshCrossingDoesNotFlipAsTheTailPasses` (added) | 4 of 24 pixels showed the newer part with the tail on the crossing | Yes |

### Results

| Check | Result |
|---|---|
| `MdasBoardTest` | 8 tests pass, one of them (`saveCrossingStills`) only saves with `-e t027Stills true` |
| `GameBoardTest`, `ClassicMeshBoardTest`, `PreparedSnakeHeadTest` | 12 run, 1 known failure: ISS-029 at 5,466 pixels, the same count as before |
| `PacingBoardTest` in the pacing build | 4 pass |
| `assembleDebug assembleRelease testDebugUnitTest lintDebug` | Success, 228 unit tests with no failure, lint 0 errors and 34 warnings |

### Changes to the planned tests

- `crossingSnakeHasNoHoles` also skips cells under the head, by position. The first three body cells are not enough, because the head of `interior96` stands on a cell that older parts of the body also cross. The test read the head's eye there.
- `MdasBoardTest` waits up to 60 s for a frame. One frame of `wrap96` in the slower renderer takes several seconds on this emulator: the two frames a capture needs took 14 to 19 s across the runs, and the system logged one frame of 9 s. With the mesh, the same captures took under 0.7 s apart from one of 3 s.

## Session A: look at the Task 1 pictures

2026-12-24. I opened the mesh stills `labels`, `cross12`, `tail-2`, `interior96` and `wrap96`. The body has no gaps, the head is on top and the letters are easy to read. Task 3 may start. Two cosmetic limits are accepted: an apple in the top row loses most of its leaf at the grid edge, and a very long snake folded over itself looks like a woven mat.

## Task 3: the MDAS screen (2026-12-24)

**Conditions:** `emulator-5554`, debug build, font scale 1.0, base revision `86446d7` plus the uncommitted working tree. Not checked on a phone or tablet.

### Red, then green

| Test | Red for | Green |
|---|---|---|
| `MdasGameScreenTest`, `MdasGameLayoutTest` | No `MdasGameScreen` (compile error) | Yes |
| `everythingFits` (first build of the screen) | A choice cut off at text scale 2; 17.67 dp cells at 360 × 568 | Yes |
| `boardNeverMoves` (first build of the screen) | The board moved when the message line went from blank to text | Yes |

Cause of the last two: Compose keeps a single line at the font's own height (1.6 em for Baloo 2), whatever `lineHeight` says, and an empty line has a different height again. `Modifier.lineBox` now gives each line a fixed height, and autosize only shrinks text that is too wide.

### Cell sizes, in dp

| Viewport | Board | Scale 1.0 | Scale 1.3 | Scale 2.0 |
|---|---|---:|---:|---:|
| 320 × 504 | 12 × 16 | 14.08 | 13.25 | 8.83 |
| 360 × 568 | 12 × 16 | 18.08 | 17.25 | 12.83 |
| 360 × 728 | 12 × 16 | 23.08 | 25.00 | 22.83 |
| 390 × 780 | 12 × 16 | 26.33 | 27.50 | 26.08 |
| 1024 × 704 | 20 × 16 | 34.20 | 34.20 | 34.20 |
| 360 × 576 | 20 × 16 | 15.00 | 15.00 | 13.30 |

At 360 × 568 the margin over 18 dp is 0.08 dp.

### Stills

| File in [stills](stills/) | Judgment |
|---|---|
| `screen-ready`, `screen-wrong` | Close to the mockup. The question is large, the choices are centered, the letters read well. |
| `screen-results` | Clear. The gaps between FINAL SCORE, the score and BEST SCORE are loose, as on Classic's card. |
| `screen-360x568` | Tight: 3 dp between the card and the board, and the message sits close under the board. Nothing overlaps. |
| `screen-360x728-text2` | The shared header takes much of the height, the message is very large and space is left under it. Nothing overlaps. |
| `screen-tablet` | Weakest. The rail is top-aligned with its lower half empty, and the message sits far below the board. Classic does the same. |

Differences from the mockup: the card lists A, B and C with their numbers and the apples carry letters (DD-052); no leaves, grass or rocks (planned); the header is Classic's (both logo lines lime, no divider in the score panel, outlined pause); no dashes around SWIPE TO MOVE; 12 × 16 cells. The empty heart outline is dim.

### Results

| Check | Result |
|---|---|
| Classic layout, screen and lifecycle tests before the shared parts moved | 24 pass |
| The same tests, unedited, after the move and again after all Task 3 changes | 24 pass, 24 pass |
| `MdasGameScreenTest` (11) and `MdasGameLayoutTest` (4) | 15 pass; the stills test only saves with `-e t027Stills true` |
| `assembleDebug assembleRelease testDebugUnitTest lintDebug` | Success, 238 unit tests with no failure, lint 0 errors |

### Changes to the plan

- `lineBox` and a largest text size capped by the box, described above. FIND THE ANSWER and the message line use it too.
- The two gaps in the compact layout are 3 dp, off the 4 dp grid, to keep 18 dp cells at 360 × 568.
- The layout test's check that the expression is at least 35 dp tall measures the text layout, which includes the font's empty space. The size at scale 1 is 50 sp in the full layout and about 43 sp in the compact one.
- `MdasFixtures` also has `questionFor` and `asking`.

## Task 4: MDAS in the app (2026-12-24)

### Red, then green

Against the placeholder: 24 run, 11 failures, all at the placeholder (4 in `MdasNavigationTest`, 6 in `ModeEntryNavigationTest`, 1 in `NavigationRecreationTest`). `MdasGameLifecycleTest` passed already, as it hosts the Task 3 route.

### Results

| Device command | Result |
|---|---|
| `MdasGameLifecycleTest`, `MdasNavigationTest`, `MdasGameScreenTest` | 20 pass |
| `ModeEntryNavigationTest`, `NavigationRecreationTest`, `BestScoreNavigationTest`, `SnakeMathNavigationTest` | 26 pass |
| `ModesLayoutTest`, `ModesScreenTest`, `ClassicGameLifecycleTest`, `ClassicBestScoreTest` | 19 pass |
| `assembleDebug assembleRelease testDebugUnitTest lintDebug` | Success, 238 unit tests with no failure, lint 0 errors and 35 warnings |

One new warning comes from this task: "%d of %d lives left" could be a plural.

### Play with real swipes

Installed debug app, swipes injected with `adb shell cmd input swipe`, board read from screenshots.

| Step | Result |
|---|---|
| Easy: a right and a wrong answer | Done. "Correct! 18 − 9 = 9" with score 20 ([picture](stills/play-correct.png)); "Not quite. 13 − 6 = 7" with one heart gone ([picture](stills/play-wrong.png)). |
| Back, Home key, return, RESUME | Done. Still paused on return; RESUME continued. |
| Force-stop during the round, reopen | Done. The round was paused when stopped. Home showed MDAS best 20 (was 0); Classic best stayed 80. |
| Hard to game over, TRY AGAIN | Done. The card showed Hard, score 10, best 20, "75 − 8 × 8 = 11" and "You picked 9" ([picture](stills/play-results.png)). TRY AGAIN gave a Hard question, 5 hearts, score 0. |
| One Classic round | Done. It looks as before; best stayed 80. |

This play wrote the emulator's real score file: MDAS best is now 20.

### Changes to the plan

- The prepared round in `MdasGameLifecycleTest` is returned once. The planned helper returned it every time, so TRY AGAIN would have given one life.
- `NavigationRecreationTest` reads the game view model by reflection from navigation's private map, because `MainActivity` does not expose its controller.
- The unused `home` string was removed with the placeholder.
