# DD-062 Coins, a shop, patterned snakes and living boards

**Decided by:** Dev approved the design by Claude · **Date:** 2026-12-24 · **Status:** accepted, including the mouth and the heavier fruits
**Satisfies:** [P-032](../requirements/P-032-coins-snakes-boards.md) · **Changes:** themes and skins were outside the first release

## Question

How do players earn and choose new looks, and how alive may the board be without lag?

## Options considered

| Option | For | Against |
|---|---|---|
| New colours only, on the grid | Cheap to draw | Dev wanted each snake to be unique |
| Patterns and boards that react to the snake, no grid lines | What Dev asked for | Much more to draw. Rows are harder to judge. |
| Real money or ads for coins | Income | The players are children. Dev has not asked for it. |

## Decision

The second one, as in the [live preview](../design-system/shop/prototype.html), [boards](../design-system/shop/boards.png), [snakes](../design-system/shop/snakes.png) and [shop](../design-system/shop/shop.png). Dev, 2026-12-24: "its okay to remove the grid lines now", "instead of ocean, lets go with snow", "lets also change the pattern making each skin unique", "the rest looks good and can proceed".

- **Coins** (changed by [DD-070](DD-070-only-gold-coins-pay.md) on 2026-12-26: only the gold coin gives coins)**:** Classic apple 1. Right answer in Math Fruits: Easy 1, Medium 2, Hard 3. Gold coin on the board 5. Coins are kept when a round is left. They come only from playing.
- **Gold coin:** one check every 20 seconds of play, a chance of one in two, and it stays 8 seconds (Claude's choice, told to Dev). It shows its time left. It gives no points and no growth, and is not an answer in Math Fruits.
- **Snakes:** Leafy free, Berry 100, Tiger 150, Lolly 200, Coral 300, Galaxy 400.
- **Boards:** Grass free, Snow 100, Desert 150, Night 200, Candy 250, Stone 300.
- **Order:** the grass board is built and measured first. The rest follows only when it is smooth.

## Consequences

- Without grid lines the row of a fruit is harder to see. Check this in the trial.
- The still pictures in Modes, levels, results and pause need the new ground too.
