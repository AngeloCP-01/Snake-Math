# ISS-031 A long snake crossing several edges at once draws below 30 fps

**Found by:** Claude during T-027 · **Date:** 2026-12-24 · **Status:** open, above the limit on a fresh emulator

## Now

Since [T-031](../worklog/T-031-2026-12-24.md) (2026-12-24) Classic holds 30 fps at every tested length. MDAS across edges draws 28.2 fps at 96 cells and 29.3 and 31.8 at 64. Dev played the APK of 2026-12-24 on the Vivo and called it smooth. No frame rate was measured there. The rest of this record describes the state before that.

**Update, 2026-12-25:** these figures came from an emulator that had been running for many hours. The same APK lost half its speed overnight and got it back after a cold boot. On the fresh emulator the old board drew 53 fps at 96 cells in Math Fruits across edges, and the grass board 45 (one run each, [T-039 timing](../verification/T-039/README.md)). Both are above the limit of 30. Cold boot the emulator before measuring.

## Symptom

On the Pixel 6 Pro API 34 emulator, MDAS slows down when a long snake runs diagonally across the side and top/bottom edges. In the pacing build it drew 29.4 fps at 32 cells, 18.5 at 64 and 15.4/14.6 at 96, with up to 2.8% of frame gaps over 100 ms. The limits are 30 fps and 1%. Away from the edges it stays at 37 to 39 fps from 32 to 96 cells.

## Cause

Partly known. The render thread is the bottleneck: a median of 58.5 ms issuing draw commands at 96 cells, against 8.8 ms of UI-thread recording. Each copy of the wrapped snake draws its own shadow, base and clip path, and this course has 20 to 25 copies per frame.

PC load also matters. Classic, in a trial build that was faster at 96 cells, drew only 25.7 fps on its own 96-cell wrap course with Roblox visible. T-024 recorded 36.9 fps for Classic with Roblox minimized. No run has separated the two effects, and no physical phone has been measured.

## How to recognise it again

`fail:fps` or `fail:over100` rows for the `wrap` course in `measure.sh` output, while `interior` rows of the same length pass the frame limits.

## Fix or workaround

T-031 draws triangles instead of outline shapes and sends fewer slices. Before it, three trials on 2026-12-24 were made and removed again. Rows are in [wrap-trials](../verification/T-027/receipts/wrap-trials/):

| Trial | MDAS wrap 96 (two runs) | Pixel check against whole copies |
|---|---|---|
| Limit each piece's bounds to the board | 16.2, 15.9 fps | Failed |
| Join all visible pieces into one shadow, base and clip | 21.0, 23.0 fps; one gap over 250 ms | Passed |
| The same, with shorter path bounds | 19.2, 22.1 fps | Not run |

The second trial also gave 23.9 fps at 64 cells and 28.0 at 32 (one run each), so it helps long snakes but does not meet the limit. Its idea is kept in [joined-outline.patch](../verification/T-027/receipts/wrap-trials/joined-outline.patch), which holds the third trial's test and the second trial's drawing code.

Caching the unchanging middle of the body was rejected in [DD-054](../decisions/DD-054-draw-the-snake-without-outlines.md). If more speed is needed, measure on a physical phone first.

## Related

- [T-027](../requirements/T-027-mdas-gameplay.md) · [T-024](../requirements/T-024-long-snake-rendering.md) · [DD-034](../decisions/DD-034-classic-canvas-mesh.md)
- [ISS-029](ISS-029-long-snake-mesh-edge-blending.md): the release build still uses the slower renderer until Dev approves the mesh look.
