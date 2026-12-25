# T-044 The game screen matches the board

**Owner:** Dev with Claude · **Created:** 2026-12-25 · **Source:** Dev, 2026-12-25: "i want the theme areound the game play to also atleast adapt the board", "oly the gameplay screen theme will be change, no need the other screens"
**Status:** Requested by Dev. The design is not drawn or approved yet, so nothing is built.
**Implementation:** Sonnet, high effort, after Dev approves the pictures.

## Requirement

On the game screen, the background and panels around the board fit the board in use. Today a NIGHT board still sits in a green forest.

## Steps

1. Draw the game screen for SNOW, DESERT, NIGHT, CANDY and STONE, in both modes. GRASS keeps the green forest.
2. Dev approves or corrects the pictures.
3. Build it. The background is one forest picture (`forest_background_v1`), so each board needs its own version of it. Panel, border and text colours come from the theme and can be set for the game screen alone.

## Definition of done

- [ ] Dev approved the pictures
- [ ] Classic and Math Fruits show surroundings that fit each board
- [ ] Score, question, answers, hearts and hints are easy to read on every board
- [ ] GRASS and all other screens look exactly as before
- [ ] The game is not slower (one short comparison)
- [ ] Unit tests, lint and the tests of both game screens pass

## Existing behaviour that must not change

- Rules, layout, sizes, saved data and every other screen

## Files and lines that matter

- `core/ui/components/ForestBackground.kt`, `core/ui/theme/`, `feature/classic/ClassicGameScreen.kt`, `feature/mdas/MdasGameScreen.kt`

## Open question for Dev

- Should the pause and results cards, which open over the game, follow the board too or stay green?

## Out of scope

- Home, modes, levels, shop, settings and credits
