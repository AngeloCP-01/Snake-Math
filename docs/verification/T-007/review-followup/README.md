# T-007 user review follow-up

Date: 2026-11-28. Dev supplied a review with no blocking gameplay defect, three
minor findings and two optional cleanups. Its author/model and contributing
conversation count are unknown. It reported a fresh 37-test pass and successful
assembly/lint (zero errors / 20 warnings); that is user-supplied evidence.

## Changes

- Added `emptyQueueValidatesAgainstActivePlanInsteadOfCommittedHeading` for both
  production profiles: committed RIGHT, active UP, empty queue. DOWN is rejected,
  LEFT is queued, and tick commits UP before planning LEFT. The existing engine
  already satisfied this rule; the test passed before cleanup. No artificial
  RED or gameplay fix is claimed.
- Reconciled P-007/DD-015 with T-007's separately recorded approval and completion,
  preserving the distinction from proposal agreement and Session A history.
- Clarified `ClassicState.direction`: GAME_OVER records the attempted heading
  while retaining the last valid body.
- Renamed adjacency cells/directions and ambiguous test variables. Shared the
  four explicit border-wrap fixtures through a named test-only value. Expected
  destinations remain fixed coordinates, independently specified from the engine.
- ISS-010 remains open and non-blocking; no constructor validation was added.

## Verification

- [Before cleanup](before-cleanup.log): engine/configuration tests passed after
  adding the queue case, establishing a green baseline for the refactor.
- [Final command](final-suite.log):
  `./gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --rerun --max-workers=1`
  passed in 30s. The JVM task executed and its reports contain **38 tests, zero
  failures/errors**. [Engine XML](TEST-com.acp.snakemath.core.game.ClassicEngineTest.xml)
  contains 19 tests; the other five XML reports in this folder contain 19 more.
- [Lint XML](lint.xml): zero errors / 20 warnings, identical to the original baseline.
- Updated [record checks](../record-checks.txt) cover whitespace, local links,
  report counts and preserved integration/build files.

The original 37-test reports and review remain in the parent folder as historical
evidence. This follow-up is within the same Session B conversation. No commits,
native device checks, new functionality or gameplay-rule changes were made.
