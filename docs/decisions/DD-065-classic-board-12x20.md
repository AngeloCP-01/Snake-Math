# DD-065 Classic plays on 12 x 20 squares on phones

**Date:** 2026-12-25 · **Decided by:** Dev ("lets go with 12x20") · **Task:** [T-045](../requirements/T-045-classic-bigger-board.md)

## Decision

On phones the Classic board has 12 columns and 20 rows, on every phone size. Math Fruits keeps 12 x 16 (Dev: "its okay as is"). Tablets keep 20 x 16 in both modes.

## Why

Dev asked to remove the texts above the Classic board and use the room for the board. The 12 x 16 board already filled the width, so only more rows could use it.

## Other options

- The same 12 x 16 squares, about 5% larger: most of the free room would stay empty.
- 12 x 21, or as many rows as each phone fits: fills a little more, but the board would differ between phones.

## Consequences

- The snake has 25% more squares, so high scores are easier to reach. Best scores saved on the smaller board stay.
- On short phones the squares are limited by the height and get smaller.
- This replaces the phone size in architecture rule 9 for Classic only.
