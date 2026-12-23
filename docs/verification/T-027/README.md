# T-027 evidence

[T-027](../../requirements/T-027-mdas-gameplay.md) makes MDAS playable. This file covers Task 1. Later tasks add to it.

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
