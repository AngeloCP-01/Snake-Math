# DD-037 Collectible crickets in Classic

**Decided by:** Dev · **Date:** 2026-12-21 · **Status:** accepted. The points are replaced by [DD-064](DD-064-cricket-points.md)
**Satisfies:** [P-023](../requirements/P-023-ambient-board-decorations.md) · [T-023](../requirements/T-023-classic-crickets.md) separately approved by Dev on 2026-12-21

## Question

When can crickets appear, and what does a catch do to the score, body and apple?

## Options considered

| Option | For | Against |
|---|---|---|
| Keep crickets as visual test objects | Leaves apple-only play unchanged | No reward for chasing them |
| Check every 10 seconds and keep each group for 10 seconds | More frequent opportunities | Consecutive groups can give no break |
| Check every 15 active seconds and keep each group for 10 | Leaves a five-second gap between successful windows | Fewer opportunities |
| Add both cells immediately | Instant length change | Requires an invented or duplicated tail position |
| Grow on two successful moves | Uses the existing one-cell motion and collision model | A round can end before all growth is visible |

## Decision

Dev selected 15-second checks, a 10-second lifetime and gradual growth. Start at the first valid swipe. At 15, 30, 45 seconds and so on roll once for appearance (50%). Only on success, roll for one cricket (80%) or two (20%). With space, the unconditional split is 50% none, 40% one and 10% two. A miss or early catch leaves the next deadline unchanged. Expire survivors at scheduled time plus 10 seconds. Pause and background stop active time. Restart and retry clear the clock, crickets and pending growth.

Process deadlines on the first move boundary at or after each deadline. Honor the frozen move before expiry. Skip already expired windows after a stall. Never catch up with repeated checks or snake moves. Choose distinct free cells without replacement, excluding snake and apple. Cap the group at available space and never exceed two.

Collect once when the wrapped head destination matches a cricket’s logical cell. Award **+2 points and two growth units per catch**. One unit holds the tail on the catch, the next holds it on the following successful move. Stack further growth, spending at most one unit per successful move. Pending growth prevents entry into the current tail. A lethal move awards nothing. Keep points already earned and discard unused growth on termination.

An apple still earns +10 and one growth unit. Only eating it replaces it. Preserve [DD-015](DD-015-classic-spawning-without-relocation.md) selection across all non-snake cells. A new apple displaces any cricket whose occupied or reserved path conflicts, without reward. Filling the board takes precedence over spawning. No MDAS change.

## Why

Dev asked for an occasional moving target and explicitly confirmed gradual growth. Spending one unit per move preserves the head’s pace and keeps the renderer and engine in agreement about whether the tail moves.

## Consequences

Track collection separately from growth. Score can no longer identify snake length or apple count. Keep cricket randomness separate from apple selection. Test timing, simultaneous events, remaining growth, collisions, and [DD-038](DD-038-classic-ambient-board.md) hop boundaries. [DD-019](DD-019-classic-session-lifecycle-and-back.md) still governs lifecycle.
