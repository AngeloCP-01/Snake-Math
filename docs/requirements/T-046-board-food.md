# T-046 Food and critters for each board

**Owner:** Dev with Claude · **Created:** 2026-12-25 · **Source:** Dev, 2026-12-25: "theres no animation when eating the cricket, lets also enlarge it a bit by 20% like that, or you can design it first i can check the size. im also planning on changing the cricket and fruit depending on the board"
**Status:** Approved by Dev on 2026-12-25 ("40% and snail"). Done on 2026-12-26: [worklog](../worklog/T-046-2026-12-26.md).
**Implementation:** Codex `gpt-6.2-sol`, high effort, by Dev's wish to save Claude tokens. [Report](T-046-report.md)

## Requirement

In Classic, each board has its own food and its own critter. The critter gets larger, and the snake opens its mouth for it and pulls it in, as with the apple.

| Board | Food | Critter |
|---|---|---|
| GRASS | Apple | Cricket |
| DESERT | Orange | Iguana |
| SNOW | Carrot | Frog |
| NIGHT | Green apple | Firefly |
| CANDY | Candy | Ant |
| STONE | Dragon fruit | Snail |

## Decided by Dev

- The cricket gets 40% larger, so that it matches the other critters.
- STONE has the snail, not the beetle.

## Proposed by Claude, shown to Dev before the approval

- Only the look changes. Every food gives 10 points and 1 coin, every critter 20 points and no coins. Critters move as the cricket does now.
- Math Fruits keeps orange, guava and apple, because the question card names them.
- The small lights in the background of NIGHT get dimmer if the firefly is hard to tell from them.
- Texts that say "apples" in Classic say "food" where the board can be another one. The mode keeps its name, CLASSIC APPLE.

## Definition of done

- [x] Dev approved the pictures, the size and the critter of STONE
- [x] Each board shows its food and critter in Classic, easy to see with every snake
- [x] The mouth opens for critters and pulls them in, also across an edge
- [x] Rules, points, coins and Math Fruits are unchanged
- [x] The game is not slower (one short comparison)
- [x] Unit tests, lint and the tests of the changed drawing pass

## Pictures

[All six boards](../design-system/board-food/boards.png) · [Sizes, eating, beetle or snail](../design-system/board-food/sizes.png) · [source](../design-system/board-food/food.html), shapes in [food.js](../design-system/board-food/food.js)

## Out of scope

- New points or behaviour for each critter, and food in Math Fruits
