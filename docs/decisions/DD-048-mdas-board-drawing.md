# DD-048 How the MDAS board is drawn

**Decided by:** Claude under Dev's advance approval, not yet read by Dev · **Date:** 2026-12-23 · **Status:** accepted. [DD-052](DD-052-letters-on-answer-apples.md) replaces the "Numbers" part.
**Satisfies:** [P-027](../requirements/P-027-mdas-gameplay.md) and [T-027](../requirements/T-027-mdas-gameplay.md)

## Question

Which renderer does MDAS use, how does a snake that crosses itself look, and are the numbers large enough?

## Options considered

| Topic | Chosen | Not chosen |
|---|---|---|
| Renderer | The same path as Classic, by passing `classicRunning` to `GameBoard` | A separate MDAS switch. It would repeat the renderer choice in three build types. |
| Self-crossing | Keep the current drawing, check it with stills first, and allow one small ordering fix in the mesh | An outline between crossing strands. It is new art and adds drawing work. |
| Numbers | Larger number and slightly larger apple, only on numbered apples | Keep 0.38 of a cell, about 9.5 dp on a 360 dp phone |
| Grass | None in MDAS | Classic's grass. It adds drawing work and detail around the numbers. |

## Decision

**Renderer.** In debug and pacing builds on Android 10 and newer, MDAS uses the fast mesh with culled copies ([DD-039](DD-039-mesh-default-in-test-builds.md)). Release and older Android versions use the slower renderer until Dev approves the look ([DD-034](DD-034-classic-canvas-mesh.md)). An explicit renderer experiment launch applies to an MDAS round too. Its launch options and Classic output do not change.

**Self-crossing.** From reading the code, expect this:

| | Mesh | Slower renderer |
|---|---|---|
| Crossing | The part nearer the head is on top | Both parts' color bands mix, giving a diagonal join |
| Spots | Spots of the lower part show through | Same |
| Tail | The last one or two cells are drawn over the body, so a crossing can flip as the tail passes | No flip |

These are acceptable: the body stays continuous and the head stays on top. If the stills confirm the tail flip, draw the tail before the middle of the body in the mesh. That is the only drawing fix allowed in T-027.

**Numbers.** Draw a numbered apple 1.15 times larger. Raise the text from 19 to 26 units per 50-unit cell and its width limit from 31 to 34. On a 25 dp cell, one and two digits go from about 9.5 to 15 dp and three digits from about 9.5 to 12 dp. Apples stay opaque and are drawn above the body. The head is drawn above the apples. All three look identical.

## Why

The number is the thing the player must read while steering. The mockup's numbers are also larger, because its cells are.

## Consequences

- Release can lag as an MDAS snake grows. In [T-024](../verification/T-024/README.md) the slower renderer reached 21 fps inside the board and 6 fps while wrapping at 32 cells. That is 29 correct answers. Do not ship release before the DD-034 decision.
- The design system's "0.38 × cell" line needs updating.
- Classic apples have no number and do not change.
