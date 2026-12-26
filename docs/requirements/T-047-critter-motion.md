# T-047 Moving critters

**Owner:** Dev with Claude · **Created:** 2026-12-26 · **Source:** Dev, 2026-12-26: "since the crickets and other bonus are still image just jumping, lets add also an animation to that. cricket, frog, and firefly jumping / flying animation. for the iguana,ant and snail lets make it crawling animation too."
**Status:** Draft. The moving preview is ready and waits for Dev: `docs/design-system/critter-motion/critter-motion.html` ([poses](../design-system/critter-motion/poses.png)).
**Implementation:** Codex, then a Codex review; Claude builds and does the final check.

## Requirement

| Critter | Motion |
|---|---|
| Cricket, frog | Crouch, kick off with the legs, stretch in the air, land softly |
| Firefly | Hovers and flies with beating wings, no jump |
| Iguana, ant | Crawl on moving legs, on the ground |
| Snail | Glides, stretching and pulling together |

## Proposed by Claude, not yet confirmed by Dev

- Where critters go, how fast, and their points stay the same. They are drawn where they can be caught.
- At most 12 prepared pictures per critter, so that cheap phones stay smooth.

## Definition of done

- [ ] Every critter moves as in the approved preview, at rest too
- [ ] Rules, points and catching are unchanged
- [ ] Eating still works: mouth, pull, bump, also across an edge
- [ ] Pausing stops the motion
- [ ] The game is not slower with critters on the board (measured this time)
- [ ] Unit tests, lint and the tests of the changed drawing pass

## Out of scope

Critters in Math Fruits, new critters, new sounds.
