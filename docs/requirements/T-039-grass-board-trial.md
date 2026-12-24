# T-039 Grass board trial

**Owner:** Dev with Claude · **Created:** 2026-12-24 · **Source:** [P-032](P-032-coins-snakes-boards.md)
**Status:** Approved by Dev on 2026-12-24, with the mouth and the heavier fruits. Starts after the APK with T-034 to T-038.
**Implementation:** Sonnet, high effort. Complex: rendering inside every frame, with a speed limit.

## Requirement

The board looks like real grass that feels the snake's weight, and the game stays as smooth as today.

## Steps

1. Measure today's board first: 4, 32 and 96 cells, plain and across edges, with the pacing build.
2. Draw the ground and the standing blades once into a picture. Remove the grid lines in both modes.
3. Draw moving blades only near the snake, its trail and the fruits. They bend away, lie flat and stand up again in about 3 seconds. Blades below the snake overlap its edge a little.
4. The trail follows the snake across edges, and stops while the game is paused.
5. Fruits: a deeper shadow, pressed grass, and a short fall with a squash when they appear. A fruit can be eaten from the moment it appears.
6. The mouth opens about two cells before a fruit. The head and snout keep their shape, and a lower jaw shows a little in front. It shows 0.3 of a cell when fully open and narrows to a soft, rounded point (Dev, 2026-12-24: not a circle or oval, and not a triangle). The fruit is pulled in, and a bump travels down the body. In Math Fruits the mouth opens for wrong fruits too, so that it gives no hint.
7. Measure again, in turns with today's board. If it is slower, use fewer blades or simpler bending, and report the numbers.
8. With the system's "remove animations" on: no fall, no swaying, no bump.

## Definition of done

- [ ] The board matches [grass.png](../design-system/shop/grass.png) and the [preview](../design-system/shop/prototype.html)
- [ ] The frame rate and made moves in P-032 section 7 are met in the emulator, with the numbers recorded
- [ ] Nothing is decoded, and no large object is created, in a frame
- [ ] Rules, scores, collisions and spawning are unchanged (existing tests)
- [ ] The mouth opens the same way for right and wrong fruits (test)
- [ ] Build, unit tests, lint and both modes' game tests pass
- Removed by Dev on 2026-12-25: playing a trial APK on the Vivo before the next steps

## Existing behaviour that must not change

- Rules, speed, input, crickets, the pause and results cards, the number and place of fruits

## Files and lines that matter

- `core/ui/drawing/`: `GameBoard.kt`, `ClassicAmbientBoard.kt`, `ClassicAmbientDrawing.kt`, `AppleDrawing.kt`, `SnakeDrawing.kt`, `PreparedSnakeHead.kt`, `ClassicMeshLayer.kt`
- The idea in code: [scene.js](../design-system/shop/scene.js)

## Reference

[prototype.html](../design-system/shop/prototype.html), GRASS with LEAFY

## Out of scope

- Coins, shop, other boards and snakes, the pictures in Modes, levels and results
