# DD-017 Native renderer presentation contract

**Decided by:** Dev, by agreeing to the written P-008 · **Date:** 2026-11-29 · **Status:** accepted
**Satisfies:** [P-008 rendering boundary and acceptance](../requirements/P-008-custom-snake-rendering.md#rendering-and-integration-boundary), M3.1–M3.6

## Question

How should native presentation preserve playable edge cells, smooth-joins v3 movement and engine authority while adding border wrapping?

## Options considered

| Option | For | Against |
|---|---|---|
| Mask the playable grid to the rounded inner field | Directly reuses the decorative outline | Crops corner cells and can interrupt translated wrap art |
| Fit a rectangular playable grid wholly inside the rounded field/frame | Keeps all grid cells and seam art visible while retaining surrounding rounded styling | Requires corner clearance outside playable cells |
| Ease every first head direction from the committed heading | Uniform handling of all interval starts | Differs from the approved browser's immediate initial direction |
| Face the first planned direction immediately; ease later turns over 35% of the interval | Preserves the browser's explicit first-input behavior and subsequent easing | Presentation must distinguish the first interval |

## Decision

Use the full rectangular playable grid as the clipping boundary, with rounded field/frame treatment and any needed corner clearance outside playable cells. Draw translated copies of one shared route at seams; no diagonal shortcut through the board.

Face the first planned direction immediately when leaving READY. Ease later turns over the first 35% of the interval. Consume T-007's stable plan: growth advances the head and holds the tail; a lethal plan holds positions until commit while retaining its applicable head orientation. The engine's committed heading and cells remain unchanged until its own transition.

Keep ordered visual history in presentation, keyed by session/reset identity. Preserve enough visits for the full snake and tail corner, including repeated cells and routes longer than board area. Ordinary spawning/wrapping never resets it. Body geometry, taper, shading, spots, shadow and the feathered atlas head share one route/tangent calculation. Apples/fixture labels draw above the body; the head draws above them.

## Why

These were agent recommendations made explicit after the P-008 builder check. They preserve the existing playable-cell, visual-reference and engine-boundary requirements. Dev agreed to the complete written proposal on 2026-11-29 (“yes agree”); no separate rationale or unpresented alternatives are attributed to Dev.

## Consequences

The presentation adapter needs first-interval and reset identity plus ordered route history. Tests must cover corner clipping, all edge wraps, head/tail continuity, repeated visits, growth and lethal plans. Exact types, source files and verification steps are in [T-008](../requirements/T-008-custom-snake-rendering.md), separately approved by Dev on 2026-11-29 for `sol-high` inline execution in a new Session B. Implementation has not started. M4 remains responsible for playable controls and the production logical loop; [DD-016](DD-016-renderer-inspection-viewer.md) supplies the debug-only inspection boundary.
