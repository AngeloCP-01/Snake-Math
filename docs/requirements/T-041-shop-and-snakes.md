# T-041 Shop and six snakes

**Owner:** Dev with Claude · **Created:** 2026-12-24 · **Source:** [P-032](P-032-coins-snakes-boards.md), [DD-062](../decisions/DD-062-coins-snakes-boards.md)
**Status:** Design and rules approved by Dev on 2026-12-24. Starts after T-040.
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

- [ ] The shop matches [shop.png](../design-system/shop/shop.png), [small.png](../design-system/shop/small.png) and [tablet.png](../design-system/shop/tablet.png), without the tabs
- [ ] The six snakes match [snakes.png](../design-system/shop/snakes.png), also in turns and across edges
- [ ] Coins and owned snakes are always saved together: no lost coins and no free snake after a failed save or a closed app (tests)
- [ ] Nothing is cut off up to 200% text, and buttons are at least 48 dp high (test)
- [ ] TalkBack reads name, price, owned or in use (test)
- [ ] Each snake runs no slower than LEAFY, within the usual difference between runs
- [ ] Build, unit tests, lint, both modes' game tests, Home and navigation tests pass

## Existing behaviour that must not change

- Rules, speed, the shape and movement of the snake, saved coins, bests and settings

## Files and lines that matter

- `core/ui/drawing/`: `SnakeDrawing.kt`, `SnakeArt.kt`, the mesh renderer; the navigation host; Home

## Reference

[shop.png](../design-system/shop/shop.png)

## Out of scope

- Boards, new mascot art, prices other than in DD-062
