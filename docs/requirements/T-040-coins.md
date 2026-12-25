# T-040 Coins

**Owner:** Dev with Claude · **Created:** 2026-12-24 · **Source:** [P-032](P-032-coins-snakes-boards.md), [DD-062](../decisions/DD-062-coins-snakes-boards.md)
**Status:** Design and rules approved by Dev on 2026-12-24. In progress since 2026-12-25.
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

- [ ] Each amount above is right in both modes and at each level (tests)
- [ ] The gold coin follows its times, stops while paused, wraps like fruits and never shares a cell (tests)
- [ ] Coins survive leaving, restarting, losing and closing the app, and are never counted twice (tests)
- [ ] Scores, growth, lives, questions, best scores and settings are unchanged (existing tests)
- [ ] If the file cannot be read, Home shows a dash and nothing saved is overwritten (test)
- [ ] TalkBack reads the coin counts (test)
- [ ] Build, unit tests, lint, both modes' game tests, Home and results tests pass
- [ ] No slower than the build before it, measured in turns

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
