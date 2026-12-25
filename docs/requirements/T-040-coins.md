# T-040 Coins

**Owner:** Dev with Claude · **Created:** 2026-12-24 · **Source:** [P-032](P-032-coins-snakes-boards.md), [DD-062](../decisions/DD-062-coins-snakes-boards.md)
**Status:** Design and rules approved by Dev on 2026-12-24. Done on 2026-12-25, with the speed not proven equal. [Worklog](../worklog/T-040-2026-12-25.md)
**Implementation:** Sonnet, high effort. Complex: both engines, saved data and three screens.

## Requirement

Players earn coins in both modes. The coins are saved and shown on Home and on the results card.

## Steps

1. Coins for eating: Classic apple 1. Right answer in Math Fruits: Easy 1, Medium 2, Hard 3. Crickets and wrong answers give none. Keep all amounts in one place.
2. The gold coin on the board gives 5. It gives no points and no growth, and in Math Fruits it is not an answer. Eating it changes neither the question nor the lives.
3. When the gold coin comes (Claude's choice): one check every 20 seconds of play, a chance of one in two, and it stays 8 seconds. A ring shows the time left. Pausing stops the clock.
4. It appears on a free cell: not on the snake, a fruit or a cricket. New fruits and crickets avoid its cell. If no cell is free, no coin comes.
5. Save coins as they are earned. They stay when the player leaves, restarts or loses the round. A coin is counted once.
6. Home shows the coins. The results card shows the coins of this round and the total. In Classic a small coin count stands beside the mode name during play. Math Fruits has no room for it.
7. Sound: use the cricket sound for the gold coin.

## Definition of done

- [x] Each amount above is right in both modes and at each level (tests)
- [x] The gold coin follows its times, stops while paused, wraps like fruits and never shares a cell (tests)
- [x] Coins survive leaving, restarting, losing and closing the app, and are never counted twice (tests)
- [x] Scores, growth, lives, questions, best scores and settings are unchanged (existing tests)
- [x] If the file cannot be read, Home shows a dash and nothing saved is overwritten (test)
- [x] TalkBack reads the coin counts (test)
- [x] Build, unit tests, lint, both modes' game tests, Home and results tests pass
- [ ] No slower than the build before it, measured in turns. **Not proven:** 39.7 against 41.2 fps, inside the spread of the runs

## Existing behaviour that must not change

- Rules, speed, spawning chances of fruits and crickets, saved bests and settings

## Files and lines that matter

- `core/game/ClassicEngine.kt`, `CricketRules.kt`, the Math Fruits engine, `core/model/`
- `data/`: follow `PreferencesBestScoreRepository` for saving and retrying. Amounts are added, so a retry must not add twice.
- `feature/game/GameViewModel.kt`, `RoundRules.kt`; Home; `core/ui/components/RoundCard.kt`

## Reference

[play.png](../design-system/shop/play.png)

## Out of scope

- The shop and its button, spending coins, daily gifts, ads, real money

## Implementation report

2026-12-25, branch `feature/m9-coins` on base `4b19dc5`, not committed. Built by a delegated Claude agent (runtime ID `claude-sonnet-5-6`). The definition of done is left for review.

### What was built

- Rules in plain Kotlin: amounts in `CoinValues`, the gold coin's clock in `GoldCoinRules`, used by both engines.
- Saving: `CoinStore` and `PreferencesCoinRepository` in the same file as the best scores. It reads the file once and then writes the whole total, never an amount to add.
- Screens: the gold coin and its time ring on the board, "+N" beside the mode name in Classic, the coin count on Home, and the coin line on both results cards. No shop and no shop button.
- `docs/verification/T-024/measure.sh` takes `COIN=1`, which keeps a gold coin on the board while timing.

### Choices made here

- Classic shows "+0" from the start, so the layout does not move. In the tablet rail the count stands under the mode name.
- At large text the mode name now shrinks to leave room for the count. Before, it wrapped on narrow screens.
- A round with 0 coins shows only the total on the results card. With no known total it shows only "+N".
- A card that is too tall drops its picture first and the coin line only after that.
- The gold coin falls, presses the grass and is swallowed like a fruit. Its ring appears once it has landed.
- If the board has no other free cell, the new apple or the answers win and the coin goes.
- Renderer experiment launches have no coins.
- If the file cannot be read, it is tried again when the next coin is earned, as with best scores.

### Checks

- Unit tests: 369 run, 0 failed (325 before, 44 new). Before the code was written 39 of the new and changed tests failed. Two tests had a mistake of their own and were corrected.
- Break check: counting twice on retry, a coin on a taken cell and a coin clock that ran while paused were each put in once. 10 tests failed, at least one for each, and the code was restored.
- Lint: 0 errors, 37 warnings, none in the coin files. Debug, androidTest, pacing, pacing test and release builds passed. The release APK is unsigned, as before.
- Emulator, API 34:

| Tests | Result |
|---|---|
| Home screen and Home components | 14 passed |
| Results cards | 13 passed |
| Pause card (the card layout changed) | 9 passed |
| Classic game, 6 classes | 39 run, 1 failed, then fixed (below) |
| Classic layout and screen, rerun after the fix | 14 passed |
| Math Fruits screen, layout and lifecycle | 21 passed |
| Grass board and Math Fruits board | 13 passed |
| New coin board test, both renderers | 2 passed |

  Opt-in picture tests skip as usual. The failure was `ClassicGameLayoutTest.phoneTabletAndResizedTabletKeepControlsAndSquareBoard`: at text size 2 the shrunk mode name did not match what the test measures. The name's size is now worked out before it is drawn. The test was not changed. The other Classic classes ran before that fix.
- The navigation tests were given fake coins so that they cannot write to the player's file. They were built but not run. The full phone suite was not run.

### Speed

Classic, 96 cells, interior course, pacing builds in turns. The new build had a gold coin and its ring on the board. The old build ignores that setting.

| Pair | Build | fps | Over 100 ms | Over 250 ms | Longest gap (ms) | Moves |
|---|---|---|---|---|---|---|
| 1 | old | 43.7 | 0 | 0 | 66 | 143 |
| 1 | new | 42.3 | 1 | 0 | 114 | 141 |
| 2 | old | 38.8 | 0 | 0 | 74 | 144 |
| 2 | new | 38.5 | 0 | 0 | 78 | 143 |
| 3 | old | 41.0 | 0 | 0 | 78 | 143 |
| 3 | new | 38.4 | 0 | 0 | 74 | 143 |

All six passed the script's limits. **The new build was lower in all three pairs**, by 1.4, 0.3 and 2.6 fps (mean 41.2 against 39.7). The old build alone ranged over 4.9 fps, so this does not show a real slowdown, and it does not show "no slower" either. Roblox was running on the PC throughout.

### Pictures

In `docs/verification/T-040/`, drawn from fixed states on the emulator: `home.jpg`, `classic-coin.jpg`, `math-coin.jpg`, `results-classic.jpg`, `results-math.jpg`.

### Not checked

- No physical phone, and TalkBack was checked through the tests, not by ear.
- Saving across closing the app is checked by reopening the store in a unit test, not by killing the app.
