# DD-068 App icon: the snake with a small sum

**Status:** Accepted
**Date:** 2026-12-26
**Decided by:** Dev

## Context

The final checks ([T-048](../requirements/T-048-final-checks.md)) found that the app had no icon, so phones showed the plain Android robot, also on the start screen.

## Alternatives

- The whole snake, or its face close up. [Picture](../design-system/app-icon/app-icon.png)
- The face with fruits that carry signs or numbers, in four versions. Dev asked for these. [Picture](../design-system/app-icon/app-icon-fruits.png)

## Decision

C4, a small sum: the snake's face under an orange with 2, a gold + and an apple with 3.

## Consequences

- The icon files are drawn from `docs/design-system/app-icon/app-icon-layers.html`.
- Android 8 and newer cut the icon to the phone's own shape. Older phones get a version with round corners.
- The same icon shows on the forest green start screen.
