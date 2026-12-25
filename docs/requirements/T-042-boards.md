# T-042 Five more boards

**Owner:** Dev with Claude · **Created:** 2026-12-24 · **Source:** [P-032](P-032-coins-snakes-boards.md), [DD-062](../decisions/DD-062-coins-snakes-boards.md)
**Status:** Design and rules approved by Dev on 2026-12-24. In progress since 2026-12-25. The grass trial was somewhat slower than the old board; Dev played it on 2026-12-25 and said to proceed.
**Implementation:** Sonnet, high effort. Complex: drawing in every frame.

## Requirement

Players can buy SNOW, DESERT, NIGHT, CANDY and STONE, and each reacts to the snake in its own way.

## Steps

1. Draw the ground, edge colour, trail and fruit dent of each board, built on the parts of T-039.
2. Add the BOARDS tab to the shop, with the same rules for buying and using as snakes.
3. The chosen board appears in both modes.
4. Check that fruits, crickets, the coin and all six snakes are easy to see on every board.

## Definition of done

- [ ] The boards match [boards.png](../design-system/shop/boards.png) and the [preview](../design-system/shop/prototype.html)
- [ ] No board is slower than GRASS, within the usual difference between runs
- [ ] Buying and saving work as for snakes (tests)
- [ ] Every fruit and snake is easy to see on every board (pictures of all pairs)
- [ ] Build, unit tests, lint, both modes' game tests and shop tests pass
- [ ] The full phone suite passes once, as this ends a large change

## Existing behaviour that must not change

- Rules, speed, saved coins, snakes, bests and settings

## Files and lines that matter

- `core/ui/drawing/`, the shop screen

## Reference

[boards.png](../design-system/shop/boards.png)

## Out of scope

- Sounds or rules for each board
