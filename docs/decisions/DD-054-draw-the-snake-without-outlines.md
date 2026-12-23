# DD-054 Draw the long snake without outline shapes

**Decided by:** Claude, agreed on 2026-12-23 by Dev in advance, not yet read by Dev · **Date:** 2026-12-24 · **Status:** accepted. The first trial missed its own 33 fps margin by 0.5 in one of four runs but met the 30 fps limit in all of them, so Claude chose to continue ([T-031](../requirements/T-031-long-snake-edge-crossings.md), after Task 1). Task 3 missed the 30 fps limit in some runs. Claude kept the drawing because crossings are 1.2 to 2.5 times faster ([worklog](../worklog/T-031-2026-12-24.md)).
**Satisfies:** [P-031](../requirements/P-031-long-snake-edge-crossings.md) and [T-031](../requirements/T-031-long-snake-edge-crossings.md)

## Question

A long snake across several edges draws at about 15 fps ([ISS-031](../issues/ISS-031-long-wrap-frame-rate.md)). The time goes into issuing draw commands. How should the body be drawn so both modes reach 30 fps?

## Options considered

| Option | For | Against |
|---|---|---|
| A. One joined outline for all pieces | Built, passed the pixel test, 15 to 22 fps | Misses 30. The outline still changes every frame. |
| B. Cache the unchanging middle, draw head and tail per frame | Less work on most frames | Spots slide on every frame and cannot be cached. All the slow work returns in one frame per move. Needs a shadow layer, rebuild rules and roughly 18 MB (estimate). |
| C. No outlines: triangles with a soft edge, on two temporary layers | Removes every outline shape, on every frame. Nothing to keep or rebuild. | Untested. Android's documentation calls temporary layers very expensive. |
| D. C without the body layer, spots not trimmed | One layer less | Spots can stick out by a pixel or two at bends and near the tail |

## Decision

C, for ordinary play in the debug and pacing builds on API 29 and newer:

- **Shadow:** all visible pieces go on one layer as solid triangles in the shadow color. The layer is put on the board at the shadow's 40% strength.
- **Body:** all visible pieces go on a second layer, piece by piece in today's order: tail, middle, head part, then spots. Spots use the `SRC_ATOP` blend mode, so they only show where there is body.
- **Soft edge:** the triangles get a strip on each side, from half a pixel inside the edge to half a pixel outside. Its colors reproduce today's edge blending. With coverage `a`, today's result is `background × (1 − a)² + base × a × (1 − a) + shading × a`.
- Grass, apples, letters and the head image stay as they are.

Renderer test launches (`canvas_mesh` with a run ID, and the pacing scenes) keep the outline drawing. So does the slower renderer.

## Why

Android [makes a new mask every time a shape changes](https://developer.android.com/develop/ui/views/graphics/hardware-accel). The snake's outline changes on every frame and is used three times per visible piece. Triangles and ovals do not need such a mask.

B keeps the same work and only does it less often. Limits on long gaps make that risky, because every move would have one slow frame. B would also need the layers from C for its shadow and spots.

This is reasoning, not proof. The joined outline had three shapes per frame, like a snake inside the board, and was still slower. So T-031 starts with a rough version of C and stops if it does not reach 33 fps.

## Consequences

- If the trial fails, this decision is withdrawn and ISS-031 stays open with the new profile.
- Where a body crosses itself, the upper part gets a smooth edge. Today that edge is jagged.
- The counters `shadows` and `bases` keep their meaning: pieces whose shadow or body was drawn. Existing checks on them stay as they are.
- The test that measured the length of submitted outlines now measures the length of submitted triangles, with the same limits.
- `drawVertices` needs API 29 on a hardware canvas, as before. Nothing new limits older versions.
- ISS-029 is not solved or changed. Its test uses the outline drawing.
- Check again on a physical phone before release. Layers and shapes have different costs there.
