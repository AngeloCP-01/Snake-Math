# T-044 The game screen matches the board

**Owner:** Dev with Claude · **Created:** 2026-12-25 · **Source:** Dev, 2026-12-25: "i want the theme areound the game play to also atleast adapt the board", "oly the gameplay screen theme will be change, no need the other screens"
**Status:** Design approved by Dev on 2026-12-25 ("approve, proceed with the build"). Done on 2026-12-25: [worklog](../worklog/T-044-2026-12-25.md).
**Implementation:** Sonnet, high effort, after Dev approves the pictures.

## Requirement

On the game screen, the background and panels around the board fit the board in use. Today a NIGHT board still sits in a green forest.

## Steps

1. Draw the game screen for SNOW, DESERT, NIGHT, CANDY and STONE, in both modes. GRASS keeps the green forest.
2. Dev approves or corrects the pictures.
3. Build it. NIGHT is the forest picture (`forest_background_v1`) in other colours. SNOW, DESERT, CANDY and STONE are drawn in code, once per screen size, with the bottom pile kept clear of the board and of SWIPE TO MOVE on phones and tablets. Panel, border and text colours come from the theme and can be set for the game screen alone.

## Definition of done

- [x] Dev approved the pictures
- [x] Classic and Math Fruits show surroundings that fit each board
- [x] Score, question, answers, hearts and hints are easy to read on every board
- [x] GRASS and all other screens look exactly as before
- [x] The game is not slower (one short comparison)
- [x] Unit tests, lint and the tests of both game screens pass

## Existing behaviour that must not change

- Rules, layout, sizes, saved data and every other screen

## Files and lines that matter

- `core/ui/components/ForestBackground.kt`, `core/ui/theme/`, `feature/classic/ClassicGameScreen.kt`, `feature/mdas/MdasGameScreen.kt`

## Decided

- The pause and results cards match the board too (Dev, 2026-12-25: "yes match them too").
- Each board gets its own scenery instead of recoloured leaves (Dev, 2026-12-25): a pile of snow for SNOW, cactuses for DESERT, candies for CANDY, rocks for STONE. NIGHT keeps the leaves in night colours.

## Proposed by Claude, approved by Dev on 2026-12-25

- SNOW also has snowy pines and icicles, DESERT dunes and a low sun, CANDY dripping icing, STONE hanging rocks. The middle of each background stays dark and plain, as cream text cannot be read on white.
- Cream text, gold scores and red hearts stay the same on every board. The logo, mode name and buttons take the board's colour.
- The picture on the pause and results cards shows the player's own snake on their own board. Today it is always LEAFY on the old gridded board.

Pictures: [Classic](../design-system/surroundings/classic.png) · [Math Fruits](../design-system/surroundings/math.png) · [Pause and results](../design-system/surroundings/cards.png) · [source](../design-system/surroundings/surroundings.html), scenery in [backdrops.js](../design-system/surroundings/backdrops.js)

## Out of scope

- Home, modes, levels, shop, settings and credits

## Implementation report

2026-12-25, Claude Sonnet 5.6, branch `feature/m9-surroundings` on `db19836`. Uncommitted. Definition-of-done boxes left for review.

### Changed files

All paths are under `app/src/main/java/com/acp/snakemath/`.

- New: `core/ui/theme/BoardColors.kt`, `core/ui/drawing/Backdrop.kt` (model and fit), `BackdropScenes.kt` (the four scenes), `BackdropPainting.kt` (baking, NIGHT), `core/ui/components/BoardBackground.kt`.
- Changed: `core/ui/theme/Theme.kt`, `core/ui/components/RoundCard.kt`, `core/ui/drawing/BoardPicture.kt`, `feature/game/PauseOverlay.kt`, `feature/results/ClassicResultsOverlay.kt`, `feature/classic/ClassicGameScreen.kt`, `feature/mdas/MdasGameScreen.kt`.
- New tests: `BoardColorsTest`, `BackdropFitTest`, `BackdropScenesTest` (unit), `BoardSurroundingsTest`, `GrassScreenStillsTest` (opt-in, `-e t044Stills <folder>`).
- Changed tests: `PauseOverlayTest`, `ResultsOverlayTest` and `ClassicGameLifecycleTest` now wait for the card picture, which is made off the main thread. Their checks are the same.

### Design choices to review

- **Navigation bar:** on boards other than GRASS it is transparent below Android 15, so the scenery runs behind the gesture bar, and it is restored on leaving. With buttons or a taskbar, the pile stands above them. GRASS keeps its green bar.
- **Pile:** scale 0.55–1.3 to end at the board's lower edge. With less room, a low pile without tall pieces. Pieces left out go in pairs. The ground dips under the hint line.
- **Tablet:** the corner pieces are sized by the rail and the margin beside the board, not by the board's lower edge, which left them tiny or missing.
- **NIGHT shade (not in the approved picture):** a soft 45% shade under the line below the board. Without it the long answer line at 200% text on a 360×640 screen lay on lit leaves at 2.15:1. It does not show where the area is already dark.
- **Card pictures:** same poses, now with the board's trail. GRASS uses the real grass. The board's ground colour shows until the picture is ready.
- **Off text:** a muted tone per board, at least 5.1:1 on panels. GRASS values, recorded only: cream 10.6/11.6 (panel/card), gold 8.4/9.2, accent 7.3/8.0, off 5.4/6.0, button ink 6.4–7.8.

### Results

- **Unit tests:** 439 passed, 0 failed (420 before, 19 new). The model, colour and fit tests failed first (unresolved names), then passed. The screen wiring and painting were written before their instrumented tests.
- **Builds:** debug, androidTest, pacing and unsigned release succeeded. Lint: 0 errors, 38 warnings, none in the changed files.
- **Phone tests, first run (127):** 114 passed, 10 opt-in skipped, 3 failed:
  - `queueOnlyPublicationAndPauseKeepExactDrawWhileRetryRejectsOldHome`: the card picture appeared after the first screenshot. Passed after the wait was added.
  - `probeRecordsTheActualDraw`: 2 s `captureToImage` timeout. Passed alone, unchanged.
  - `nothingBrightLiesUnderTheLineBelowTheBoard`: a test fault (it checked the empty ends of the line) and a real one (letters are taller than their line box; SNOW and DESERT reached 1.8–4.3:1). Both fixed; the lowest of 105 cases is now 5.4:1.
- After that last fix, which touches only the scenery of the five other boards, `BoardSurroundingsTest` was rerun (9/9). The other classes were not rerun.
- **The background test can fail:** with the forest painted over SNOW's scenery it failed with `SNOW background #014127`.
- **GRASS against the base build:** both ready screens and Math Fruits Game Over are identical at 1440×3120. The pause cards and Classic Game Over differ only inside the picture. Home, modes, levels, shop, settings and credits were not compared by pixel.

### Speed (pacing, Classic, 96 cells, interior, in this order)

| Build, board | fps | gaps | over 100 | over 250 | longest ms | moves / expected | result |
|---|---|---|---|---|---|---|---|
| t042, GRASS | 25.8 | 648 | 30 | 8 | 950 | 120 / 147.2 | fail: fps, over100, over250, moves |
| new, GRASS | 30.8 | 770 | 3 | 0 | 130 | 140 / 145.9 | pass |
| new, SNOW | 38.1 | 954 | 2 | 0 | 114 | 133 / 145.9 | fail: moves |
| new, CANDY | 46.0 | 1152 | 1 | 0 | 250 | 143 / 145.9 | pass |
| new, CANDY | 41.3 | 1034 | 0 | 0 | 70 | 141 / 146.0 | pass |
| new, SNOW | 40.9 | 1024 | 1 | 0 | 114 | 142 / 146.1 | pass |
| new, GRASS | 39.6 | 993 | 5 | 1 | 350 | 140 / 146.0 | fail: over250 |
| t042, GRASS | 35.8 | 897 | 4 | 0 | 200 | 141 / 146.0 | pass |

None is clearly slower. The emulator was not cold booted, so compare rows only with each other.

- Opening the pause card (median of 20): Classic 300 → 267 ms, Math Fruits 251 → 228 ms.
- Card picture, debug, 1154×430: medians 44–145 ms; the first in a fresh process took up to 1.2 s.
- Scenery bake, debug, 1440×3120: medians 73–176 ms, first up to 263 ms.

### Pictures

`docs/verification/T-044/`: `classic.jpg`, `math-fruits.jpg`, `cards.jpg`, `small-phone-200-percent.jpg`, `tablet.jpg`. They show the real screens with fixture states, taken by a temporary test that was then removed.

### Not done or doubtful

- Not tried on a real device, Android 15 or later, API 23, or a phone with button navigation.
- On small phones Math Fruits often has only the low pile.
- The Superpowers skill files were not opened.
- The emulator has its earlier builds reinstalled. The saved data is byte-identical. The new pacing build is in the session scratchpad, `t039b/builds/t044/`.
