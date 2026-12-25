# ISS-029 Mesh edges differ slightly from the reference on a long snake

**Found by:** Claude during T-024 · **Date:** 2026-12-23 · **Status:** closed on 2026-12-25. Dev accepted the look ([DD-063](../decisions/DD-063-mesh-in-release.md)) and [T-043](../requirements/T-043-mesh-in-release.md) changed the limit

## Symptom

`ClassicMeshBoardTest.longWrappingSnakeMatchesReference` fails on the Pixel 6 Pro API 34 emulator. In a 96-cell wrapping pose, 5,466 of 1,142,484 pixels differ from the current renderer by more than 20 levels in at least one color channel. The test allows 1,142.

## Cause

The mesh blends the antialiased edge row of the body differently from the current renderer's stacked shading paths. An example pixel is `457d1a` in the mesh and `5a8d16` in the reference. The count grows with the visible edge length, so the older 50-cell pose stays under the same limit. The mesh code from before T-024 gives the same 5,466.

## How to recognise it again

The amplified difference image shows thin lines along the body edges and no missing body, spots, shadow or head. Compare the [reference](../verification/T-024/stills/ref-wrap96-reference.png), the [mesh](../verification/T-024/stills/ref-wrap96-mesh.png) and the [8× difference](../verification/T-024/stills/ref-wrap96-difference-x8.png).

## Where it shows

Since T-024, ordinary Classic in the debug and pacing builds uses the mesh, so this edge blending is part of normal play there. Since T-043 the release build draws the same way.

At the real board size, a different 96-cell pose had only 281 large differences in 2,308,064 pixels, inside the limit of 2,308. Compare [ordinary play](../verification/T-024/stills/wrap96-ordinary.png) with the [current renderer](../verification/T-024/stills/wrap96-reference.png).

## Fix or workaround

Dev accepted the look. The limit now follows the length of edge: 2 pixels for every 1,000, which is 26 for this pose. On the grass board 3 to 11 pixels differ by more than 20 levels. The edges still differ, but less against bright grass. [Numbers](../verification/T-043/README.md)

## Related

- [DD-034](../decisions/DD-034-classic-canvas-mesh.md) reserves small edge and blending differences for Dev's visual review.
- [DD-039](../decisions/DD-039-mesh-default-in-test-builds.md) · [T-024](../requirements/T-024-long-snake-rendering.md)
