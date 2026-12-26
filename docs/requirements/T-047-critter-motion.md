# T-047 Moving critters

**Owner:** Dev with Claude · **Created:** 2026-12-26 · **Source:** Dev, 2026-12-26: "since the crickets and other bonus are still image just jumping, lets add also an animation to that. cricket, frog, and firefly jumping / flying animation. for the iguana,ant and snail lets make it crawling animation too."
**Status:** Approved by Dev on 2026-12-26 ("approve, proceed with the build"). Done on 2026-12-26: [worklog](../worklog/T-047-2026-12-26.md) · [report](T-047-report.md). Design: `docs/design-system/critter-motion/` ([poses](../design-system/critter-motion/poses.png)).
**Implementation:** Codex, then a Codex review; Claude builds and does the final check.

## Requirement

| Critter | Motion |
|---|---|
| Cricket, frog | Crouch, kick off with the legs, stretch in the air, land softly |
| Firefly | Hovers and flies with beating wings, no jump |
| Iguana, ant | Crawl on moving legs, on the ground |
| Snail | Glides, stretching and pulling together |

## Proposed by Claude, shown to Dev before the approval

- Where critters go, how fast, and their points stay the same. They are drawn where they can be caught.
- The snail is as fast as the others; crawlers tilt a little when they go up or down.
- At most 12 prepared pictures per critter, so that cheap phones stay smooth.

## Definition of done

- [x] Every critter moves as in the approved preview, at rest too
- [x] Rules, points and catching are unchanged
- [x] Eating still works: mouth, pull, bump, also across an edge
- [x] Pausing stops the motion
- [x] The game is not slower with critters on the board (measured this time)
- [x] Unit tests, lint and the tests of the changed drawing pass

## Out of scope

Critters in Math Fruits, new critters, new sounds.
