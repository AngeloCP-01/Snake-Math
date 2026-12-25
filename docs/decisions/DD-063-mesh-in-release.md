# DD-063 The faster snake drawing in the final version

**Decided by:** Dev · **Date:** 2026-12-24 · **Status:** accepted, built on 2026-12-25 ([worklog](../worklog/T-043-2026-12-25.md))
**Satisfies:** [T-043](../requirements/T-043-mesh-in-release.md) · **Replaces:** the release part of [DD-034](DD-034-classic-canvas-mesh.md) and [DD-039](DD-039-mesh-default-in-test-builds.md)

## Question

May the final store version draw the snake the way the test APKs do?

## Options considered

| Option | For | Against |
|---|---|---|
| Keep the old drawing in the release | Exactly the first approved look | Slow with a long snake, and the grass would be drawn on top of that |
| Use the faster drawing everywhere | Players get what Dev tested | Thin edge lines of the body differ slightly ([ISS-029](../issues/ISS-029-long-snake-mesh-edge-blending.md)) |

## Decision

The second one. Dev had played the test APKs on two real phones and called the last one smooth on the Vivo. Asked about the look and the final version, Dev answered on 2026-12-24: "yes, use the faster drawing in the final version too".

## Consequences

- Phones with Android 9 or older keep the old drawing, because the faster one needs Android 10 (API 29).
- The old drawing stays in the code for those phones and for comparison tests.
