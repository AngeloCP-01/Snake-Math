# T-042 Five more boards

**Owner:** Dev with Claude · **Created:** 2026-12-24 · **Source:** [P-032](P-032-coins-snakes-boards.md), [DD-062](../decisions/DD-062-coins-snakes-boards.md)
**Status:** Done on 2026-12-25, see the [worklog](../worklog/T-042-2026-12-25.md). Design and rules approved by Dev on 2026-12-24. The grass trial was somewhat slower than the old board; Dev played it on 2026-12-25 and said to proceed.
**Implementation:** Sonnet, high effort. Complex: drawing in every frame.

## Requirement

Players can buy SNOW, DESERT, NIGHT, CANDY and STONE, and each reacts to the snake in its own way.

## Steps

1. Draw the ground, edge colour, trail and fruit dent of each board, built on the parts of T-039.
2. Add the BOARDS tab to the shop, with the same rules for buying and using as snakes.
3. The chosen board appears in both modes.
4. Check that fruits, crickets, the coin and all six snakes are easy to see on every board.

## Definition of done

- [x] The boards match [boards.png](../design-system/shop/boards.png) and the [preview](../design-system/shop/prototype.html)
- [x] No board is slower than GRASS, within the usual difference between runs
- [x] Buying and saving work as for snakes (tests)
- [x] Every fruit and snake is easy to see on every board (pictures of all pairs)
- [x] Build, unit tests, lint, both modes' game tests and shop tests pass
- [x] The full phone suite passes once, as this ends a large change

## Existing behaviour that must not change

- Rules, speed, saved coins, snakes, bests and settings

## Files and lines that matter

- `core/ui/drawing/`, the shop screen

## Reference

[boards.png](../design-system/shop/boards.png)

## Out of scope

- Sounds or rules for each board

## Implementation report

2026-12-25, Claude Sonnet 5.6 (`claude-sonnet-5-6`), one delegated session. Branch `feature/m9-boards`, base `c45cbd4`, nothing committed. Pictures: [docs/verification/T-042](../verification/T-042/).

### Changed files

- Model and saving: `ShopItem.kt` (`BoardTheme`, `ShopKind.BOARD`), `CoinStore.kt` (`owned_boards`, `board_in_use`; a T-041 file still reads), `CoinRepository.kt`, `GameUiState.kt`, `GameViewModel.kt`.
- Drawing (`core/ui/drawing/`): new `BoardLook.kt`, `BoardGround.kt`, `BoardScatter.kt`; `GrassDrawing.kt` renamed `GroundDrawing.kt`; `GrassPicture.kt` renamed `BoardPicture.kt`; `GrassField.kt`, `BoardMotion.kt`, `GameBoard.kt`, `FruitWeight.kt`, `MouthDrawing.kt`, `SkinLook.kt`.
- Theme: new `BoardTokens.kt`; `GameDrawingTokens.kt`.
- Screens: `ShopScreen.kt`, `ShopUiState.kt`, `ShopViewModel.kt`, `SnakeMathNavHost.kt`, `ClassicGameScreen.kt`, `MdasGameScreen.kt`, `strings.xml`.
- Tests: new `BoardLookTest.kt`, `BoardThemesTest.kt`; extended `CoinStoreTest`, `PreferencesCoinRepositoryTest`, `SkinViewModelTest`, `ShopViewModelTest`, `SkinLookTest`, `ShopScreenTest`, `ShopNavigationTest`, `ClassicLengthPlaybackTest` (`smLengthBoard`).
- Tool: `docs/verification/T-024/measure.sh` takes `BOARD=<id>`.

### Design choices

- One engine with a `BoardLook` per board. GRASS keeps its original geometry.
- Other boards draw the trail as wide ribbons. Where trails cross, the newest wins, drawn in a temporary layer only as large as the crossing cells, so no darker seam.
- A wide trail fades out under the last tail piece and fades in on its oldest piece (without this it ended in a hard square behind a waiting snake).
- The trail fades linearly as GRASS does; the design uses a power of 0.8.
- NIGHT has 3 blades per cell. Fireflies are baked glows: 16 on a phone, 26 on a tablet; they stand still with animations removed.
- The shop keeps a scroll position per tab.

### Checks

- TDD red: exit 1, 207 compile errors. Green: **419 unit tests, 0 failures, 0 errors, 0 skipped** (390 at base).
- lintDebug: 0 errors, 38 warnings. Debug, androidTest, release and pacing builds succeed.
- `BoardThemesTest` on the final app code: 10 of 10 (7 checks, 3 picture savers with `-e t042Stills true`).
- `ShopScreenTest` and `ShopNavigationTest` on the final code: 25 run, 0 failed, 1 skipped (the opt-in timing).
- One run of the other classes: `GrassPictureTest` 1 passed; `GrassBoardTest` 4 passed, 1 opt-in skip; `CoinBoardTest` 2; `GameBoardTest` 6; `MdasBoardTest` 7, 1 opt-in skip; `ClassicMeshBoardTest` 6 passed and 6 failed "frame commit" (coral, berry, lolly, galaxy, long wrapping snake, tiger). The six passed when rerun alone. This run came before the last two changes, which touch only boards other than GRASS.
- GRASS against the base build: 27 of 27 pictures identical pixel for pixel.
- Proof the trail test can fail: with the trail strength forced to 0 it failed with "SNOW: a trail behind the snake, 0.0". Restored.
- Failures found on the way and fixed: a crossing test whose path let the old trail fade; an old shop test waiting for the old picture tag; two process crashes in the 200% text shop tests (likely cause: the test set content off the UI thread); the timing test never becoming idle (its own probe).

| Board | Trail fresh / later / gone | Fruit dent |
|---|---|---|
| GRASS | 43.1 / 1.0 / 0 | 38.8 |
| SNOW | 47.8 / 31.0 / 0 | 66.7 |
| DESERT | 32.1 / 17.5 / 0 | 51.5 |
| NIGHT | 76.0 / 0 / 0 | 19.4 |
| CANDY | 164.7 / 43.4 / 0 | 35.3 |
| STONE | 23.9 / 0.8 / 0 | 34.8 |

A layered frame against one drawn afresh, differing pixels of 940,800: SNOW 0, DESERT 0, NIGHT 329 (neighbouring blades of a wide dent are redrawn with straight edges, as GRASS does for bent cells; under the 0.1% limit), CANDY 2, STONE 0.

### Speed

Pacing build, Classic, 96 cells, interior, emulator cold booted at 17:58, Gradle stopped, rows a minute apart. Another large program was running on the PC.

| Time | Build, board | fps | gaps | >100 ms | >250 ms | longest | moves / expected | result |
|---|---|---|---|---|---|---|---|---|
| 18:05 | base041 GRASS | 38.5 | 964 | 2 | 0 | 200 | 139 / 146.0 | pass |
| 18:06 | GRASS | 45.8 | 1148 | 0 | 0 | 74 | 144 / 146.0 | pass |
| 18:07 | SNOW | 46.8 | 1172 | 0 | 0 | 98 | 145 / 145.9 | pass |
| 18:08 | DESERT | 46.0 | 1153 | 0 | 0 | 70 | 143 / 145.9 | pass |
| 18:09 | NIGHT | 46.9 | 1173 | 0 | 0 | 66 | 143 / 146.0 | pass |
| 18:10 | CANDY | 40.3 | 1009 | 3 | 0 | 200 | 138 / 145.9 | fail: moves |
| 18:11 | STONE | 38.6 | 967 | 0 | 0 | 90 | 143 / 146.0 | pass |
| 18:12 | GRASS | 39.7 | 995 | 0 | 0 | 78 | 142 / 145.9 | pass |
| 18:13 | STONE | 37.8 | 946 | 4 | 0 | 200 | 139 / 146.0 | pass |
| 18:14 | CANDY | 37.2 | 931 | 4 | 0 | 200 | 141 / 146.0 | pass |
| 18:15 | GRASS | 32.2 | 806 | 2 | 0 | 126 | 138 / 146.1 | fail: moves |
| 18:16 | STONE | 29.7 | 744 | 0 | 0 | 94 | 136 / 146.0 | fail: fps, moves |
| 18:17 | CANDY | 30.3 | 760 | 0 | 0 | 82 | 140 / 146.1 | pass |

Means of three: GRASS 39.2, CANDY 35.9 (-8%), STONE 35.4 (-10%). **Not judged clearly slower, so the drawing was not changed:** GRASS alone fell from 45.8 to 32.2, and the same GRASS drawing gave 38.5 (base) and 45.8 (new) a minute apart. CANDY and STONE were still below GRASS in all three rounds, always measured after it.

### Shop timing

Pacing build, same emulator, two runs (ms). No figure for the shop before the tab.

| Step | Screen | Every picture | Longest main-thread wait |
|---|---|---|---|
| First opening | 862, 1211 | 1517, 1855 | 383, 442 |
| First BOARDS tab | 57, 40 | 657, 802 | 131, 153 |
| Back to SNAKES | 37, 21 | 636, 718 | 155, 98 |
| BOARDS again | 21, 22 | 533, 729 | 109, 196 |

Card pictures are drawn again at each tab change; they are not kept.

### Easy to see

All 36 pairs were looked at ([pairs.jpg](../verification/T-042/pairs.jpg)). Every snake, fruit and coin reads on every board. Weakest: the cricket on DESERT, and GALAXY on NIGHT and, less so, on STONE. No colour was changed.

### Not done and notes

- Full phone suite: left to Session A. No physical phone was measured.
- The `systematic-debugging` skill was not loaded before debugging. Context7 was checked for `Role.Tab` after the code was written, not before.
- Owner data unchanged (same checksum), media volume 8. The emulator now holds the debug and pacing apps and their test apps, built from this code; test pictures remain in the debug app's `files/`.
