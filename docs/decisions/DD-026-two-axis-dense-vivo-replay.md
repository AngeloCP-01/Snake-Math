# DD-026 Add a dense replay with turns and two-axis wrapping

**Decided by:** Dev authorized the additional diagnostic inline · **Date:** 2026-12-08 · **Status:** accepted

**Satisfies:** [T-014 addendum](../requirements/T-014-vivo-renderer-upload-investigation.md#two-axis-replay-addendum)

## Question

What controlled route should exercise turns and multiple wraps at a length corresponding to score 160 or higher?

## Options considered

| Option | For | Against |
| --- | --- | --- |
| Start at 19 cells | Matches score 160 directly | The new ordinary trace associated the longest upload wait with 36 cells |
| Start at 32 cells with turns at the seams | Tests Dev’s specified length and exercises sudden turns into and out of wraps | A synthetic route represents one subset of long-snake play |

## Decision

Dev authorized a 19+ cell, two-axis wrap replay in the current implementation session and explicitly waived separate proposal and task review for this added diagnostic. Dev then specified 32 cells with sudden turns and wraps as the target. Use a 42-move loop. From `(3,4)`, travel right nine cells, down 12, left nine and up 12. Queue the next direction one move before each corner. Two turns occur on wrap moves and the other seam-adjacent turn follows a wrap. The lap crosses each of the four edges, and the fixed apple at `(6,8)` stays clear of the route.

## Why

The ordinary trace included an associated 1.92-second texture upload at 36 cells. The 32-cell fixture tests Dev’s dense-snake target with repeatable horizontal and vertical seam exposure. Its length is equivalent to score 290 in ordinary play. It starts with a fixed length and checks zero growth throughout.

## Consequences

The added fixture uses a separate companion APK identity, replay argument and receipts. The approved 11-cell baseline and static-board comparison retain their existing route and APK identities. The expanded diagnostic stays within the existing 120-minute Vivo budget and reserves the original 25-minute static-board window. [Ordinary-play findings](../verification/T-014/findings.md#ordinary-vivo-play-through-score-330)
