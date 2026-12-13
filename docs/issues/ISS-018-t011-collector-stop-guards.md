# ISS-018 T-011 collector deadline and shutdown guards

**Found by:** Subsequent two-axis review and offline reproduction · **Date:** 2026-12-02 · **Status:** fixed locally — uncommitted review corrections

## Symptom

The new T-011 collector can give an attempt 300s despite only about one second
remaining under its 120-minute global cap. A process can also start collection
in the gap after another process detects host loss but before its ledger closes.
Hard termination may strand a ledger/writer lock and block other cases.

## Cause

`reserve_attempt` checks the global cap only at reservation and only when
`effort.json` exists; `Collector.__init__` does not clamp its deadline to the
remaining global allowance. `main` removes the active writer before publishing
host-loss closure, and a newly acquiring process does not recheck closure before
collecting. File-based exclusive locks have no owner-liveness recovery.

## How to recognise it again

The historical [offline review script](../verification/T-011/review-follow-up/offline_reproductions.py)
and its retained JSON reproduced the pre-fix behavior using temporary ledgers/fakes,
never ADB. Its recorded pre-fix observations were:
`new_attempt_deadline_seconds: 300.0` with about one second left, and a second
fake collection before final closure after the first fake reports host loss.
The [orphan-lock receipt](../verification/T-011/review-follow-up/orphan-lock-reproduction.json)
shows an otherwise available case could not reserve after an orphan ledger lock.
For current behavior, run the offline `test*.py` suite in the T-011 directory;
the regression tests require these formerly failing paths to remain closed.

## Fix or workaround

Dev authorized the [review corrections](../verification/T-011/review-fixes/README.md).
The collector now requires valid effort provenance and clamps each attempt's
deadline to the remaining global allowance. Writer ownership spans finalization
and host-loss closure; closure/effort are rechecked after acquisition.
Operating-system locks preserve live exclusion and release automatically on
process exit without deleting/recreating a live owner's lock file. Regression
tests reproduce each old failure, including a real killed Python lock holder.
Further regressions verify that a durable host-loss receipt still blocks future
admission if ledger finalization times out, and that delayed instrumentation
workers recheck the deadline before dispatching a device command. The complete
post-review offline suite passes 29 tests.
T-011's real matrix remains closed; no extra device attempt is permitted.

Recorded T-011 attempts were serialized and charged at 34.365 conservative
minutes; these findings do not demonstrate a historical extra attempt or cap
overrun, invalidate the APK, or reopen performance scope.

## Related

- [Subsequent review](../verification/T-011/review-follow-up/README.md)
- [T-011](../requirements/T-011-targeted-renderer-performance.md), [DD-022](../decisions/DD-022-targeted-renderer-follow-up-boundary.md)
- [T-011 worklog](../worklog/T-011-2026-11-30.md)
