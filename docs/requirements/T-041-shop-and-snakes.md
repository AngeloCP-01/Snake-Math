# T-041 Shop and six snakes

**Owner:** Dev with Claude · **Created:** 2026-12-24 · **Source:** [P-032](P-032-coins-snakes-boards.md), [DD-062](../decisions/DD-062-coins-snakes-boards.md)
**Status:** Design and rules approved by Dev on 2026-12-24. Done 2026-12-25. [Worklog](../worklog/T-041-2026-12-25.md)
**Implementation:** Sonnet, high effort. Complex: a new screen, spending saved coins, and patterns drawn in every frame.

## Requirement

Players can look at the six snakes, buy them with coins and play with the one they choose.

## Steps

1. Draw the patterns of BERRY, TIGER, LOLLY, CORAL and GALAXY on the body, tail and head. LEAFY stays as it is.
2. Save which snakes are owned and which is in use. LEAFY is always owned.
3. Buying takes the coins and gives the snake in one saved step. It is not possible with too few coins, and a second tap does not pay twice.
4. The shop: a large preview, the coin count, six cards and one button. A tap on a card only shows it. The button says BUY with the price, USE or IN USE. With too few coins it says how many are missing.
5. A SHOP button beside Settings on Home.
6. The chosen snake appears in both modes. The mascot on Home stays green.
7. The BOARDS tab is left out until T-042.

## Definition of done

- [x] The shop matches [shop.png](../design-system/shop/shop.png), [small.png](../design-system/shop/small.png) and [tablet.png](../design-system/shop/tablet.png), without the tabs
- [x] The six snakes match [snakes.png](../design-system/shop/snakes.png), also in turns and across edges
- [x] Coins and owned snakes are always saved together: no lost coins and no free snake after a failed save or a closed app (tests)
- [x] Nothing is cut off up to 200% text, and buttons are at least 48 dp high (test)
- [x] TalkBack reads name, price, owned or in use (test)
- [x] Each snake runs no slower than LEAFY, within the usual difference between runs
- [x] Build, unit tests, lint, both modes' game tests, Home and navigation tests pass

## Existing behaviour that must not change

- Rules, speed, the shape and movement of the snake, saved coins, bests and settings

## Files and lines that matter

- `core/ui/drawing/`: `SnakeDrawing.kt`, `SnakeArt.kt`, the mesh renderer; the navigation host; Home

## Reference

[shop.png](../design-system/shop/shop.png)

## Out of scope

- Boards, new mascot art, prices other than in DD-062

## Implementation report

2026-12-25, Claude Sonnet 5.6, branch `feature/m9-shop-snakes`, base `c6d4984`. Reviewed and committed by Session A, with one fix (see the worklog).

### What was built

- One saved wallet for coins, owned snakes and the snake in use, written in one step.
- Five new snakes in both renderers, with their own head colours, mouth and bump. LEAFY is as before.
- The shop, the SHOP button on Home, and the chosen snake in both modes.

### Choices to check

- Patterns turn with the body but do not bend. Bent patterns folded over in the tight corners, and the design draws them this way.
- Where the snake crosses itself, the pattern nearer the head is on top. The body shading blends as LEAFY's does.
- No dark outline round the body, because LEAFY has none.
- With too few coins the button is dimmed and reads "NEED (coin) N MORE".
- On screens under 640 dp high the large preview is left out. With 200% text on a small phone the cards scroll and the button stays.
- A long coin count shrinks at large text so that the SHOP title keeps its room.
- Android's automatic text sizing drew labels one step small at 150% text, even with room to spare. `FittedLine` now shrinks only what does not fit.
- Still pictures lacked the pressed grass and the trail. `GrassDrawing` has a setting for pictures; the game's drawing is unchanged.
- A test that calls `setContent` itself gets the old renderer. Tests of the fast renderer ask for it.

### Checks

- 390 unit tests pass. Lint: 0 errors. Debug, test, pacing and release builds succeed.
- Break checks, each failed as it should: paying twice (2 tests), snake saved apart from the coins (3), failed write treated as done (2).
- On `emulator-5554`, 128 tests: 124 pass, 4 opt-in picture tests skipped. Shop 15, grass picture 1, Home 14, navigation 44, boards 21, game screens 21, fast renderer 12.
  - First run: two Home tests failed on the SHOP label at 150% text. Fixed by `FittedLine`; Home and shop tests passed again.
  - First run: `coralMatchesReference` failed to capture the screen ("frame commit"). It passed alone.
  - Navigation, board, game screen and renderer tests ran before `FittedLine`, which changes only Home's two small buttons and the shop's coin count.
- LEAFY pictures, base build against new: 26 of 27 identical. The other differs by 1 colour level in 28 pixels of the question text.
- Renderer comparison for the new snakes: the limit is LEAFY's (about 26 edge pixels), but a half-covered edge pixel counts only if it is not a blend of its neighbours. The fast renderer had 0 such pixels for every snake. Moving the patterns 0.06 cell failed it. Turning off the crossing order failed 14 of 15 crossing cases.
- Pictures: `docs/verification/T-041/`.

### Speed

Pacing build, Classic, 96 cells, interior, in the order run. No run had a frame over 250 ms. `fail` is the measuring script's own bar; the unchanged base missed it too.

| Build | Snake | Round | fps | Frames | Over 100 ms | Longest ms | Moves/expected | Result |
|---|---|---|---|---|---|---|---|---|
| base | leafy | 1 | 32.7 | 822 | 0 | 94 | 141/146.0 | pass |
| new | leafy | 1 | 27.0 | 678 | 2 | 122 | 138/146.1 | fail |
| new | galaxy | 1 | 29.8 | 745 | 2 | 138 | 138/146.0 | fail |
| new | tiger | 1 | 29.4 | 739 | 1 | 110 | 138/146.0 | fail |
| base | leafy | 2 | 29.8 | 749 | 3 | 250 | 137/146.0 | fail |
| new | leafy | 2 | 28.7 | 720 | 11 | 200 | 136/146.5 | fail |
| new | galaxy | 2 | 29.3 | 734 | 2 | 118 | 137/146.0 | fail |
| new | tiger | 2 | 30.0 | 753 | 2 | 102 | 138/146.2 | fail |
| base | leafy | 3 | 31.7 | 794 | 1 | 106 | 140/146.1 | pass |
| new | leafy | 3 | 29.4 | 737 | 3 | 110 | 139/146.1 | fail |
| new | galaxy | 3 | 31.4 | 789 | 0 | 98 | 140/146.0 | pass |
| new | tiger | 3 | 29.5 | 740 | 6 | 200 | 135/146.1 | fail |
| new | berry | 1 | 28.1 | 704 | 6 | 200 | 135/146.2 | fail |
| new | lolly | 1 | 26.4 | 662 | 5 | 250 | 135/146.0 | fail |
| new | coral | 1 | 29.8 | 749 | 0 | 90 | 141/146.0 | fail |
| new | leafy | 4 | 27.7 | 694 | 2 | 106 | 136/146.1 | fail |
| base | leafy | 4 | 28.2 | 708 | 3 | 142 | 138/146.1 | fail |
| new | leafy | 5 | 30.0 | 752 | 1 | 102 | 141/146.0 | fail |
| base | leafy | 5 | 28.6 | 719 | 4 | 130 | 136/146.2 | fail |
| new | leafy | 6 | 28.1 | 703 | 5 | 126 | 137/146.0 | fail |
| base | leafy | 6 | 29.7 | 745 | 2 | 200 | 138/146.0 | fail |

- Means: GALAXY 30.2, TIGER 29.6, new LEAFY 28.5 (six runs), base LEAFY 30.1. No new snake is clearly slower than LEAFY.
- New LEAFY was below base in rounds 1-3 (28.4 against 31.4). Rounds 4-6, added with the order swapped, were level (28.6 against 28.8).
- The PC was busy (Roblox and Android Studio open) and the emulator had run since morning.

### Not done

- Speed was not measured on a freshly started emulator or a real device.
- Nothing was run on Android 9 or older, or on a tablet. The tablet picture is a tablet-sized window on the phone emulator.
- TalkBack was checked through the test's semantics, not by listening.
