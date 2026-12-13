# T-011 authorized review corrections

2026-12-02. Dev asked whether the findings should be fixed here or in Session B,
then said **“proceed”** after the recommendation to fix them here as
post-implementation review corrections. This authorizes the collector/document
repairs below. It does not authorize new profiling, an APK change or publication.

## Scope and rulings

- Fix the six distinct findings in the [two-axis review](../review-follow-up/README.md)
  (tracker status was reported on both axes). Keep the original review and raw
  measurement receipts intact; update its disposition with this correction link.
- Use the existing feature branch and inline implementation, preserving prior
  user/planning changes. No new task/proposal is needed for these approved review
  repairs; no application, engine, renderer or native test code changes here.
- Replace presence-based lock ownership with standard-library operating-system
  locks. Keep lock files in place to avoid unlink/recreate races; a leftover file
  is not ownership. Windows uses `msvcrt.locking`, Unix uses `fcntl.flock`.
  Official [Windows](https://github.com/python/cpython/blob/v3.12.16/Doc/library/msvcrt.rst)
  and [Unix](https://github.com/python/cpython/blob/v3.12.16/Doc/library/fcntl.rst)
  Python 3.12 documentation was fetched through Context7; its returned
  examples are from the available 3.12.16 documentation, while local execution
  remains the existing Python 3.12.7. No dependency/toolchain change.
- Require valid timezone-aware, non-future effort provenance. Check the global
  allowance under the ledger lock and clamp each attempt's monotonic deadline
  to the remaining allowance. Final receipt/ledger writes remain possible when
  collection has stopped; they do not permit further device commands.
- Hold writer ownership through receipt/ledger finalization and host-loss
  closure. Recheck closure/effort after acquiring ownership, including for an
  attempt reserved before another collector closed the ledger.
- Bracket `gfx-reset` with independent fresh gfxinfo observations. Require the
  reset epoch to advance for the same PID, and require the final dump's epoch
  to match the newly established epoch before declaring a window valid.
- New guard fields are required for future collection. They are absent from
  old receipts, so do not rewrite/relabel historical windows using the new
  validator. Historical short/long reset epochs were independently reviewed;
  individual informative windows and the no-optimization outcome are retained.
- Original investigation effort/attempt accounting remains historical. This is
  additional authorized offline correction work, not an extension/reopening of
  its matrix; whole-unit time/session/correction totals remain unknown.

## Regression evidence

- [Initial RED](red.log): **26 tests / nine assertion failures**, reproducing
  missing/invalid effort acceptance, deadline overrun, release-before-closure,
  orphan/process-death locks, and missing/stale reset association.
- [First GREEN](green-1.log): **26 tests pass** after the focused corrections.
- [Malformed reset RED](reset-shape-red.log): explicit invalid-result regression
  fails when reset provenance is null/list/string rather than a mapping.
- [Second GREEN](green-2.log): **27 tests pass**, including process termination
  releasing real OS lock ownership without removing its marker, a live owner
  retaining exclusion, atomic ledger preservation and original fixture guards.
- [Final-review RED](final-review-red.log): two assertion failures expose a
  contended ledger finalizer releasing ownership before durable closure, and an
  inherited instrumentation worker dispatching after its scheduled deadline.
- [Final GREEN](final-green.log): **29 tests pass** after one focused correction
  pass. Admission now also checks already-durable host-loss receipts, even if
  ledger finalization timed out. The T-011 instrumentation worker checks its
  remaining deadline at actual dispatch, before calling the bounded runner.

Command: existing Python with `-B -m unittest discover -s docs/verification/T-011
-p 'test*.py'`. Tests use temporary directories, fake device commands and one
short-lived Python lock-holder process. They never invoke ADB or the real
collector CLI against the closed matrix. The historical reproduction script
under `review-follow-up/` records the old behavior and is not a post-fix test.

## Records and preservation

- [Tracker](../../../task-tracker.md)'s T-011 section now states scoped delivery
  Done; its previous heading anchor is preserved for existing links. Approval
  and new-session instructions are retained only as historical gates.
- [Architecture](../../../architecture.md) now gives three-cell Classic starts
  and explicitly distinguishes six-cell/half-board measurement fixtures.
- [ISS-018](../../../issues/ISS-018-t011-collector-stop-guards.md) and
  [ISS-019](../../../issues/ISS-019-t011-counter-reset-freshness.md) record the
  fixes. ISS-017's existing native negative-probe debt is outside these new
  review findings and remains open; no native test was changed.
- The retained APK, delivered runtime sources and historical T-010 manifest
  are rechecked before delivery. Previous fresh verification (94 JVM, 90
  native product passes + two expected assumptions, build/lint) is applicable
  to unchanged application artifacts, not claimed as newly rerun here.
- [Final integrity check](integrity.json): all **65 delivered runtime source
  files**, **seven build files** and **1,518 T-010 manifest entries** match their
  recorded hashes. Both APK copies still match the delivered SHA-256. T-011's
  real ledger remains closed with exactly four attempts. Python source parsing
  and document-link/whitespace validation pass.

## Final review

One fresh read-only reviewer requested `gpt-6.2-astra`/high under the installed
execution skill's final-review requirement; independently confirmed execution
identity is unexposed. It found no critical issues and two important residual
paths: ledger-finalization contention and delayed instrumentation dispatch.
Both were reproduced by assertions and fixed in one pass; the full 29-test
suite passes afterward. No additional reviewer was dispatched and no second
independent approval is claimed. Parent recheck confirms both reported paths
are guarded; no known unresolved finding remains in this authorized slice.

The reviewer declined Android runtime behavior, renderer performance and APK
identity because this was a read-only offline correction review. **Rulings:**
reuse the existing native/build evidence only for unchanged app/test artifacts;
do not run new profiling or claim a renderer improvement; independently verify
the APK hash and delivery manifest. If those identities differ, the old results
would not establish verification of the changed artifact.

All six distinct original findings are resolved locally. ISS-017 and unrelated
compatibility/performance acceptance remain open. No commit/push/merge is
authorized or performed.
