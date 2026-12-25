# DD-066 Each board has its own food and critter

**Status:** Accepted
**Date:** 2026-12-25
**Decided by:** Dev; the look-only rule was proposed by Claude and shown before the approval

## Context

Classic showed the same apple and cricket on all six boards. Dev asked for food and critters that fit the board, a larger cricket, and the mouth animation for critters too.

## Options considered

1. **Same apple and cricket everywhere:** simple, but they do not fit most boards.
2. **Own food and critter per board, only the look changes (chosen):** every board stays equally hard and pays the same.
3. **Own points or movement per critter:** boards bought with coins could then give an advantage.

For STONE, Dev chose the snail over the beetle.

## Decision

| Board | Food | Critter |
|---|---|---|
| GRASS | Apple | Cricket |
| DESERT | Orange | Iguana |
| SNOW | Carrot | Frog |
| NIGHT | Green apple | Firefly |
| CANDY | Candy | Ant |
| STONE | Dragon fruit | Snail |

The cricket is 40% larger than before. Food gives 10 points and 1 coin, critters 20 points and no coins, on every board. Critters move as the cricket did. Math Fruits keeps orange, guava and apple.

## Consequences

- `BoardLook` names the pair of each board; the engine still speaks of apples and crickets.
- A new board needs a food and a critter as well.
- Drawing: [T-046](../requirements/T-046-board-food.md), design in `docs/design-system/board-food/`.
