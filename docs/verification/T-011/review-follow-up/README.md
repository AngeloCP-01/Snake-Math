# T-011 subsequent review and verification

2026-12-02 continuation of Dev's request to review and test the uncommitted
implementation. Baseline `ac44a7dd088e1546ea3b9fb935df0ed3cc75be51`, branch
`feature/t011-renderer-performance`. Scope includes tracked working changes and
new T-011 collector/tests, records and evidence. Existing Session A edits are
preserved. Two fresh read-only reviewers requested `gpt-6.2-sol`/high; execution
identities remain unexposed. Their standards/spec reports are kept separate.
No production, test-fixture or collector repair is made by this review.

## Standards

1. **Medium — collection can start after required-host loss.**
   [collect.py:283](../collect.py#L283) releases `active-writer.lock` before
   finalization publishes the closed ledger. An interleaved process can reserve,
   acquire the writer and start collecting in that gap, violating the task's
   global stop on host loss. An offline fake deterministically starts a second
   collection after the first reports loss and before closure is published.
   The real retained matrix is closed; no extra device attempt occurred.
2. **Medium — global effort limit is not propagated to an attempt.**
   `reserve_attempt` checks elapsed time only if `effort.json` exists, then
   `Collector.__init__` supplies a fresh 300s deadline. Offline reservation with
   about one second left produces a 300s deadline; missing effort is also
   accepted. The recorded work's 34.365-minute conservative charge remains
   within the limit. [ISS-018](../../../issues/ISS-018-t011-collector-stop-guards.md).
3. **Low — current tracker statuses conflict.**
   [Tracker](../../../task-tracker.md)'s dedicated T-011 section still says
   “Ready for implementation” and “Implementation has not started”, beside
   checked Session B delivery. AGENTS.md requires verified current status;
   approval history should be labeled as history.
4. **Low — architecture still gives six cells as the active baseline.**
   [Architecture](../../../architecture.md)'s baseline configuration paragraph
   conflicts with DD-021's three-cell Classic start. Explicit six-cell
   measurement fixtures and historical records should remain intact.

Existing ISS-017 accurately describes the negative wrap pixel's limited test
strength. No production defect in the three-cell change was found.

## Spec

1. **Low — tracker status contradicts verified delivery.** T-011 Step 6 requires
   updating progress to supported outcomes; this is the same tracker discrepancy
   above, independently reported on this axis.
2. **Low — same-PID stale counters are not tied to the reset operation.** The
   inherited capture and new frame parser validate PID/structure and the dump's
   own `Stats since`, without independently associating that epoch with the
   current reset. A structurally valid prior dump can pass those checks.
   Archived short/long reset epochs do advance, so no retained baseline is
   invalidated. [ISS-019](../../../issues/ISS-019-t011-counter-reset-freshness.md).
3. **Low — interrupted collection can strand exclusive lock files.** A hard
   termination can leave the ledger/writer lock behind, blocking reservation or
   consuming otherwise available cases as writer conflicts. An offline orphan
   ledger lock blocks a new available case. No such interruption occurred in
   the closed matrix. Related lifecycle issue: ISS-018.

The approved three-cell behavior matches production/default/reset code and
tests. The inconclusive/no-optimization result is allowed by DD-022; later
physical retests remain deferred. This review does not reopen profiling.

## Verification

- [Collector test log](collector-tests.log): **19 pass**, fresh invocation.
- [Build/lint command](build-verified-command.json) and [log](build-verified.log):
  pass in 41.586s. Gradle reused identical existing app/test/lint outputs;
  XML reports **0 lint errors / 29 warnings**.
- [Fresh JVM command](jvm-fresh-command.json) and [log](jvm-fresh.log):
  `:app:testDebugUnitTest --rerun-tasks`, **94 tests, zero failures/errors/skips**,
  74.538s. [Parsed counts](test-counts.json).
- The first wrapper launch could not create `C:\.gradle`; corrected user-cache
  invocation hit the documented sandbox cache-lock denial. Both failed logs
  are retained. The authorized outside-sandbox invocation using the existing
  user Gradle cache passed. A preceding shell quoting failure did not run Gradle.
- [Offline reproductions](offline-reproductions.json) and
  [script](offline_reproductions.py) confirm both medium findings using temporary
  ledgers and mocked collectors; no ADB/device operation or original evidence
  mutation. [Orphan-lock receipt](orphan-lock-reproduction.json) confirms the
  interruption limitation.
- [Native rerun](native-fresh-command.json) and [log](native-fresh.log): **pass**
  on the restored API34 emulator, 757.440s (within the 20-minute deadline).
  Dev chose Studio launch after ADB initially reported no connected host.
  [Parsed XML](native-counts.json) confirms **90 product passes + two expected
  opt-in assumptions**, no unexpected failures/skips; [XML copy](native-results)
  is retained. No opt-in performance fixture was enabled.
- Retained APK SHA-256 remains
  `2376d2fbee526717758aebcfd4767f35c3091e1db68306e8c3bd3394f35f0962`.
  [Post-native hashes](artifact-hashes.json) match for both normal/retained APKs.
  All **1,518** original T-010 manifest entries rehashed without a mismatch.
  Selected existing three-cell straight/vertical-wrap captures were inspected;
  this does not add moving/native/performance acceptance.

## Disposition

**Standards: four findings, worst medium. Spec: three findings, worst low.**
The tracker finding appears on both axes; six distinct findings total.
Collector/record concerns do not identify a production three-cell defect or
change the retained no-optimization result. They were unresolved when this
review ended. Dev subsequently authorized fixing them here; see the separate
[review corrections](../review-fixes/README.md) for changes and regression evidence.
The findings/line references above describe the reviewed pre-fix source.
Neither performance matrix was reopened, and no physical/release result is claimed.
