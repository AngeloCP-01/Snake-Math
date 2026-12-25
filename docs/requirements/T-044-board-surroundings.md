# T-044 The game screen matches the board

**Owner:** Dev with Claude · **Created:** 2026-12-25 · **Source:** Dev, 2026-12-25: "i want the theme areound the game play to also atleast adapt the board", "oly the gameplay screen theme will be change, no need the other screens"
**Status:** Design approved by Dev on 2026-12-25 ("approve, proceed with the build"). In progress.
**Implementation:** Sonnet, high effort, after Dev approves the pictures.

## Requirement

On the game screen, the background and panels around the board fit the board in use. Today a NIGHT board still sits in a green forest.

## Steps

1. Draw the game screen for SNOW, DESERT, NIGHT, CANDY and STONE, in both modes. GRASS keeps the green forest.
2. Dev approves or corrects the pictures.
3. Build it. NIGHT is the forest picture (`forest_background_v1`) in other colours. SNOW, DESERT, CANDY and STONE are drawn in code, once per screen size, with the bottom pile kept clear of the board and of SWIPE TO MOVE on phones and tablets. Panel, border and text colours come from the theme and can be set for the game screen alone.

## Definition of done

- [x] Dev approved the pictures
- [ ] Classic and Math Fruits show surroundings that fit each board
- [ ] Score, question, answers, hearts and hints are easy to read on every board
- [ ] GRASS and all other screens look exactly as before
- [ ] The game is not slower (one short comparison)
- [ ] Unit tests, lint and the tests of both game screens pass

## Existing behaviour that must not change

- Rules, layout, sizes, saved data and every other screen

## Files and lines that matter

- `core/ui/components/ForestBackground.kt`, `core/ui/theme/`, `feature/classic/ClassicGameScreen.kt`, `feature/mdas/MdasGameScreen.kt`

## Decided

- The pause and results cards match the board too (Dev, 2026-12-25: "yes match them too").
- Each board gets its own scenery instead of recoloured leaves (Dev, 2026-12-25): a pile of snow for SNOW, cactuses for DESERT, candies for CANDY, rocks for STONE. NIGHT keeps the leaves in night colours.

## Proposed by Claude, approved by Dev on 2026-12-25

- SNOW also has snowy pines and icicles, DESERT dunes and a low sun, CANDY dripping icing, STONE hanging rocks. The middle of each background stays dark and plain, as cream text cannot be read on white.
- Cream text, gold scores and red hearts stay the same on every board. The logo, mode name and buttons take the board's colour.
- The picture on the pause and results cards shows the player's own snake on their own board. Today it is always LEAFY on the old gridded board.

Pictures: [Classic](../design-system/surroundings/classic.png) · [Math Fruits](../design-system/surroundings/math.png) · [Pause and results](../design-system/surroundings/cards.png) · [source](../design-system/surroundings/surroundings.html), scenery in [backdrops.js](../design-system/surroundings/backdrops.js)

## Out of scope

- Home, modes, levels, shop, settings and credits
