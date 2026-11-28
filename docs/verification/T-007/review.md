# T-007 final read-only review

Date: 2026-11-28. Reviewed by one fresh Codex context requested as
`gpt-6.2-sol`/high, following project `sol-high` review routing. Exact executed
runtime identity was unverified. This was a review within Session B, not a
separate user conversation. No delegated implementation or secondary reviewer.

The reviewer read all eight new production files and four new test files against
P-007, T-007 and DD-015, along with the installed Superpowers review template.
Because implementation is uncommitted, review used actual working-tree files
and reports; a committed `BASE..HEAD` diff would omit the implementation.
Baseline commit: `e05b4b6`. Reports were inspected without concurrent Gradle runs.

## Assessment

**No Critical or Important findings.** Ready to complete T-007.
The reviewer confirmed stable plans under late input, wrapped body/tail/apple
outcomes on both profiles, queue retention after growth, blocked-path spawning,
collision only on commit, and final-apple completion without another choice.
Configuration validation, owned collection copies and pure domain imports match
the plan. The final reports show assembly success, 37 passing JVM tests and the
same 20 lint warnings as baseline.

## Minor deferred

Tracked as [ISS-010](../../issues/ISS-010-classic-state-construction-contract.md).

`app/src/main/java/com/acp/snakemath/core/model/ClassicState.kt:12` exposes a public
constructor, allowing a caller to manufacture an inconsistent RUNNING snapshot
without a plan. `ClassicEngine.tick` assumes engine-produced snapshots and would
throw for that malformed value. Normal `create → turn → tick` use preserves the
invariant. A future API pass can restrict construction or document command
preconditions explicitly. This is deferred rather than adding broad validation
outside the approved command contract. No production fix pass was required.

## Declined to judge

- Gameplay UI, rendering, gestures, scheduling and lifecycle: later milestones.
- MDAS, persistence and native device acceptance: outside T-007.
- Mutation via unsafe collection casts: outside the approved owned read-only
  list contract, which requires copying supplied lists rather than a persistent
  collection library or protection against deliberate unsafe casts.

The implementer agrees with these scope boundaries. None conceals an unresolved
required engine behavior. Earlier snapshots and supplied-list ownership were
verified through real transitions and mutation of original input lists.
