# T-045 Classic: no texts, bigger board

**Owner:** Dev with Claude · **Created:** 2026-12-25 · **Source:** Dev, 2026-12-25: "on classic game play screen, instead of having that text, classic apple, collecte text, wrap arround .. we remove those tesxts expand the board. move the count right to score, coins - score - best. draft the design first"
**Status:** Approved by Dev on 2026-12-25 with 12 x 20 squares. Done on 2026-12-26: [worklog](../worklog/T-045-2026-12-26.md).
**Implementation:** Sonnet, high effort.

## Requirement

The Classic game screen loses the mode name and the three lines of text. The coins of the round move into the top bar: COINS, SCORE, BEST. The board uses the room that becomes free.

## Decided

- The board is 12 x 20 squares on every phone (Dev, 2026-12-25: "lets go with 12x20"), up from 12 x 16. See [DD-065](../decisions/DD-065-classic-board-12x20.md).
- The squares are also slightly larger, as the board comes closer to the sides of the screen.

## Definition of done

- [x] Dev approved the design and chose 12 x 20
- [x] Classic shows no mode name and no help texts; the top bar shows coins, score and best, also with four-digit numbers and very large text
- [x] The board uses the free room on small and tall phones, and all six boards look right
- [x] The game is not slower (one short comparison)
- [x] Unit tests, lint and the tests of the Classic screen pass

## Existing behaviour that must not change

- Math Fruits (Dev: "its okay as is"), saved data, the rules for apples, crickets, coins and collisions
- SWIPE TO MOVE before the first swipe. The pause and results cards still name the mode, and the mode screen still explains the rules.

## Pictures

[Now and new](../design-system/classic-screen/compare.png) · [The other boards](../design-system/classic-screen/boards.png) · [source](../design-system/classic-screen/classic-screen.html)

## Out of scope

- Math Fruits, and the size of the board on tablets. Tablets get the same top bar and lose the same texts.

## Implementation report

Built on 2026-12-25 and 26 on `feature/m9-classic-board`. Nothing is committed. The boxes above are left for the review. Pictures: [all six boards](../verification/T-045/boards.jpg), [360 x 640 at normal and 200% text](../verification/T-045/small-phone.jpg), [tablet](../verification/T-045/tablet.jpg), [the installed app](../verification/T-045/real-app.jpg).

### What changed

- `ClassicConfig`: phones 12 x 20, the snake starts in row 10. `MdasConfig` has its own boards (12 x 16, 20 x 16).
- `ClassicGameScreen`, `GameScreenParts`: the mode name and help texts are gone; the top bar is COINS, SCORE, BEST. Math Fruits still uses the old form of the same header.
- `GameBoard`, `Dimens`: a narrower ring of ground for Classic on phones, and the board's corners painted as frame.
- Removed the string `game_collect_hint` and the style `gameHelp`. Added the string `game_coins`.

### Design choices to check

1. **Width of the board.** The frame already stood 16 dp from the screen's edge. The mockup's "24 dp" left out the 8 dp ring of ground between the frame and the cells. To get the picture, that ring is 1.5 dp for Classic on phones (8 dp in Math Fruits and on tablets). On a 411 dp phone the squares are about 30.3 dp, up from 29.25 (mockup 30.6). It is not 0, because the square corner cells would then stick out of the frame's rounded corners.
2. **Small phones.** At 360 x 640 the height limits the board, so it is narrower than the screen less 32 dp.
3. **Top bar.** Three columns of fixed width (coins 1.25, score 1, best 1) with an 8 dp gap. Long numbers and large text make the letters smaller; nothing moves. The coin picture is 20 dp.
4. **Tablets.** The side rail is too narrow for three values beside Pause, so Pause is under the panel. The approved pictures do not show a tablet.

### Tests

Seen failing first: the new board-size tests (4 of 443 unit tests), the new screen tests (6 of 17), and the corner test. The assertion for the gap between the values was added with its fix and was not seen failing; the fault was seen in a picture.

| Check | Passed | Failed | Skipped |
|---|---|---|---|
| Unit tests | 444 | 0 | 0 |
| Classic layout, screen, lifecycle, gesture, best score, cricket screen; `BoardSurroundingsTest` | 50 | 0 | 1 (opt-in pictures) |
| Edge trace, 4 cases | 4 | 0 | 0 |
| `NavigationRecreationTest`, the one changed case | 1 | 0 | 0 |
| `MdasGameScreenTest` | 11 | 0 | 1 (opt-in pictures) |
| `CoinBoardTest` | 2 | 0 | 0 |
| `ClassicMeshBoardTest` | 12 | 0 | 0 |
| `PauseOverlayTest` | 9 | 0 | 0 |

- `coralMatchesReference` first failed with "frame commit" and passed when run alone.
- The last four rows ran before the last changes to the top bar and to the ring of ground, which touch Classic's phone screen only.
- Lint: 0 errors, 38 warnings, as before. Debug, androidTest, release and pacing builds succeed.
- Math Fruits ready, paused and over screens: 0 pixels differ from the build before this task.
- The owner's saved data is byte for byte as before. Emulator size, density, font scale and volume are normal.

Tests changed, without loosening any check:

- Unit: tests of the phone profile expect 20 rows and row 10. Tests that only need some board now name 12 x 16. Math Fruits tests use `MdasConfig`. New: `ClassicPhoneBoardTest` (3), `DimensTest` (1), one `ClassicConfigTest` case.
- Device: rows, apple positions and margins follow the new board; removed texts are now asserted absent; "CLASSIC APPLE" is counted once behind the pause card.
- `ClassicCricketScreenTest` now waits for the pause card's picture before comparing two captures. The picture is drawn off the main thread and arrived between them.
- Replay fixtures name their 16-row course board. `ClassicLengthPlaybackTest` walks the same cells as before up to 96 cells, the whole board above that, and allows longer snakes on the interior course.

### Speed

Pacing build, GRASS, interior course, 25 s samples, after a cold boot, in the order run. `t044` is the build before this task (12 x 16). `first`, `corners` and `final` are this task's builds: the first one; with the four corners drawn separately; and the finished code.

| Build | Cells | fps | Frames | Gaps over 100 ms | Over 250 ms | Longest ms | Moves of about 146 |
|---|---|---|---|---|---|---|---|
| t044 | 96 | 41.7 | 1044 | 0 | 0 | 78 | 141 |
| first | 96 | 41.9 | 1048 | 0 | 0 | 90 | 144 |
| first | 96 | 37.0 | 928 | 1 | 0 | 114 | 142 |
| t044 | 96 | 42.4 | 1061 | 0 | 0 | 86 | 143 |
| first | 96 | 41.8 | 1046 | 0 | 0 | 74 | 142 |
| t044 | 96 | 47.0 | 1177 | 0 | 0 | 70 | 143 |
| first | 160 | 37.3 | 933 | 0 | 0 | 90 | 140 |
| corners | 96 | 45.1 | 1129 | 1 | 0 | 102 | 145 |
| t044 | 96 | 44.4 | 1113 | 0 | 0 | 74 | 144 |
| t044 | 96 | 45.1 | 1129 | 1 | 0 | 110 | 143 |
| corners | 96 | 45.7 | 1145 | 1 | 0 | 102 | 142 |
| corners | 160 | 35.9 | 899 | 4 | 0 | 130 | 139 |
| final | 96 | 45.8 | 1148 | 0 | 0 | 62 | 144 |
| t044 | 96 | 45.4 | 1136 | 0 | 0 | 90 | 144 |

All rows passed the script's checks. With the final drawing, 12 x 20 is level with 12 x 16 (45.1, 45.7, 45.8 against 44.4, 45.1, 45.4). The 160-cell run holds; it was taken on the `corners` build.

### Not done

- No real phone and no real tablet: the tablet and small-phone sizes are the phone emulator resized.
- Changed but opt-in, compiled and not run: `ClassicRendererExperimentTest` stills, `ClassicMeshReplayTest`, `PacingReplayTest`, `PacingBoardTest`.
- No full device suite, as agreed.
