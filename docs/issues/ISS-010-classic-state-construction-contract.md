# ISS-010 Classic snapshot construction precondition

**Found by:** Codex fresh read-only T-007 reviewer · **Date:** 2026-11-28 · **Status:** open — minor API clarification deferred; does not block T-007

## Symptom

The public `ClassicState` constructor permits manually constructing a RUNNING
snapshot with no `plannedMove`. Passing that value to `ClassicEngine.tick` reaches
`checkNotNull(state.plannedMove)` and throws rather than advancing a round.
This is a static review finding; a malformed-snapshot runtime reproduction was
not added. No engine-produced round was observed violating the invariant.

## Cause

The state constructor copies collections but does not validate cross-field
relationships. Engine commands assume snapshots produced by `create/turn/tick`;
those transitions preserve the required invariants. Constructor accessibility and
command preconditions could state that trust boundary more explicitly.

## How to recognise it again

An external caller manually constructs `ClassicState(status = RUNNING,
plannedMove = null, ...)` and invokes `turn` with no pending turns, or `tick`.
The failure originates in `ClassicEngine`'s plan `checkNotNull`. This differs from
a collision plan: a valid lethal plan remains RUNNING until its tick and then
returns GAME_OVER normally.

## Fix or workaround

Use engine-produced snapshots for commands. A future API refinement can restrict
construction or document command preconditions explicitly. Broad malformed-state
validation is not part of T-007. The reviewer graded this Minor; it is recorded
without a production change or implication that approved transitions are broken.

## Related

- [T-007](../requirements/T-007-classic-game-engine.md)
- [T-007 review](../verification/T-007/review.md)
- [T-007 worklog](../worklog/T-007-2026-11-28.md)
