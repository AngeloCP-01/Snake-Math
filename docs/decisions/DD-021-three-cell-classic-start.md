# DD-021 Three-cell Classic starts

**Decided by:** Dev · **Date:** 2026-11-30 · **Status:** accepted
**Satisfies:** [P-011](../requirements/P-011-targeted-renderer-performance.md), agreed on 2026-11-30; [T-011](../requirements/T-011-targeted-renderer-performance.md), separately approved by Dev on 2026-11-30 for `sol-high` inline execution in a new Session B.

## Question

How long should the snake be when starting or retrying playable Classic?

## Options considered

| Option | For | Against |
|---|---|---|
| Retain six cells | Preserves the implemented start and DD-019's original clause | Dev prefers a shorter start |
| Start with three cells: head, one body cell and tail | Matches Dev's explicit request | Needs compact-snake visual, growth, turning and reset verification |

## Decision

Start fresh Classic rounds and Restart/Retry with exactly three cells on phone and tablet. Retain the current head positions, right-facing READY state, fixed board profiles, 240ms movement and growth/scoring rules. Rendering remains one continuous shaded body/tail with the approved atlas head, rather than three disconnected sprites.

This supersedes **only the six-cell initial-length clause** of [DD-019](DD-019-classic-session-lifecycle-and-back.md). Its lifecycle, timing, input, Back, reset and ownership rules remain accepted. Historical six-cell references describe the earlier implementation; explicit six-cell performance fixtures remain valid controlled workloads. MDAS implementation is outside this task.

## Why

Dev explicitly requested “3 lenght only, 1 tail 1 body 1 head”, then agreed to revised P-011. This is a gameplay preference; no additional rationale or performance improvement is attributed to Dev. Reducing the initial length does not resolve long-snake rendering cost.

## Consequences

Update both Classic defaults and meaningful fresh/retry tests in the later approved Session B. Verify compact body/head/tail joins, first input, growth and wrapping. Compare renderer performance at identical explicit six-cell/half-board lengths before and after any optimization; do not report a shorter default as a renderer speedup. T-011 was separately approved after proposal agreement; implementation has not started in this Session A.
