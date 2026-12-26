# T-050 Only the gold coin gives coins

**Owner:** Dev with Claude · **Created:** 2026-12-26 · **Source:** Dev, 2026-12-26: "its better to remove earning coins when taking fruits on classic, coins also spawn on math, this way we can make it a bit harder to earn coins". Dev agreed the same day that right answers give none either. Decision [DD-070](../decisions/DD-070-only-gold-coins-pay.md).

## Requirement
In both modes only the gold coin on the board gives coins.

## Definition of done
- [x] An apple, a critter and a right answer on every level give no coins. Their points stay.
- [x] The gold coin gives 5 in both modes, is reported once and is added to the total.
- [x] Unit tests: 0 failed.

## Existing behaviour that must not change
- Points, growth, prices, saved coins, and when and where the gold coin appears.

## Out of scope
- Goals and achievements. Their design is [in review](../design-system/goals/goals.png).
