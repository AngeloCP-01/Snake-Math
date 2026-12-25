# T-045 Classic: no texts, bigger board

**Owner:** Dev with Claude · **Created:** 2026-12-25 · **Source:** Dev, 2026-12-25: "on classic game play screen, instead of having that text, classic apple, collecte text, wrap arround .. we remove those tesxts expand the board. move the count right to score, coins - score - best. draft the design first"
**Status:** Approved by Dev on 2026-12-25 with 12 x 20 squares. In progress.
**Implementation:** Sonnet, high effort.

## Requirement

The Classic game screen loses the mode name and the three lines of text. The coins of the round move into the top bar: COINS, SCORE, BEST. The board uses the room that becomes free.

## Decided

- The board is 12 x 20 squares on every phone (Dev, 2026-12-25: "lets go with 12x20"), up from 12 x 16. See [DD-065](../decisions/DD-065-classic-board-12x20.md).
- The squares are also slightly larger, as the board comes closer to the sides of the screen.

## Definition of done

- [x] Dev approved the design and chose 12 x 20
- [ ] Classic shows no mode name and no help texts; the top bar shows coins, score and best, also with four-digit numbers and very large text
- [ ] The board uses the free room on small and tall phones, and all six boards look right
- [ ] The game is not slower (one short comparison)
- [ ] Unit tests, lint and the tests of the Classic screen pass

## Existing behaviour that must not change

- Math Fruits (Dev: "its okay as is"), saved data, the rules for apples, crickets, coins and collisions
- SWIPE TO MOVE before the first swipe. The pause and results cards still name the mode, and the mode screen still explains the rules.

## Pictures

[Now and new](../design-system/classic-screen/compare.png) · [The other boards](../design-system/classic-screen/boards.png) · [source](../design-system/classic-screen/classic-screen.html)

## Out of scope

- Math Fruits, and the size of the board on tablets. Tablets get the same top bar and lose the same texts.
