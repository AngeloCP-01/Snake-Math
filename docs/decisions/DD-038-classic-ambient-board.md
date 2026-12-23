# DD-038 Classic grass and roaming cricket motion

**Decided by:** Dev · **Date:** 2026-12-21 · **Status:** accepted
**Satisfies:** [P-023](../requirements/P-023-ambient-board-decorations.md) · [T-023](../requirements/T-023-classic-crickets.md) separately approved by Dev on 2026-12-21

## Question

How should grass and collectible crickets move without obscuring the snake or its targets?

## Options considered

| Option | For | Against |
|---|---|---|
| Bright grass and shadows from T-022 | Easy to spot | Dev found it distracting |
| Darker grass with one slow rhythm | Quiet field | Motion can disappear |
| V4 brighter greens at 80% opacity with varied speeds | Subtle motion with distinct blades | Needs verification at phone size |
| Jump in place | Simple landing cell | No moving chase |
| V5 hops in eight directions | Unpredictable short paths | Requires a clear catch rule |

## Decision

Dev liked [V4 grass and V5 movement](../requirements/previews/P-023-grass.html) and agreed to their use in Classic. Preserve the five blades, fixed roots, no grass shadows and colors `#1B6D35` and `#2B8243` at 80% tuft opacity. Use 90% of the original sway distance (±0.081 cell). Give each moving tuft a stable, independent 60–100% of the original 1.68-second cycle’s speed. Stagger phases. Place up to 12 tufts on phone and 24 on tablet near the edges, one third moving. Hide any tuft in the way of the snake, apple or cricket motion. Restore it when clear. Grass never constrains the engine.

Keep the cricket artwork, shadow and horizontal facing from V5. Choose uniformly from legal one-cell moves in eight directions, without wrapping. Hop in place when blocked. Reserve departure, destination and both side cells for diagonals. Exclude the snake, apple and other reservations. Prevent takeoff across the head’s next step. A targeted cricket remains catchable. The source counts through the first flight tick and the destination counts on landing. A visual crossing alone gives no reward.

For native playback, two 240 ms steps in flight and two grounded give a 960 ms cycle. Stagger the second cricket by two steps. The study uses 920 ms and a fixed board. Its two/four cricket loads do not set live counts. [DD-037](DD-037-classic-cricket-rewards.md) governs those.

## Why

The selected colors keep grass in the background. Short hops make landings legible. Aligning flight with snake moves gives both the renderer and the engine the same catch boundary.

## Consequences

Use the existing default renderer for ordinary play. Prepare artwork outside drawing and draw decorations once per board. Keep [DD-036](DD-036-classic-animated-board-performance.md) fixtures, evidence and recording limits intact. This decision extends regular Classic beyond the experiment. It grants no renderer promotion, performance verdict or new capture budget.
