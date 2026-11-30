# T-010 subsequent standards and spec review

2026-11-30. Dev requested review after the completed inline Session B handoff.
**Original verdict: with changes — five medium findings, plus one low heuristic.**
This supplements [the implementation-session review](review.md); it does not
replace that historical receipt. Dev subsequently authorized correcting these
findings; all are now resolved as documented in [review fixes](review-fixes/README.md).
The observations below describe the pre-correction source; their line numbers
are historical, not current locations in the corrected collector.

Baseline and HEAD: `da46b2b17e457b8176c36effea35a84ade659570`. Reviewed the actual
uncommitted changes and new files, including collector/tests, task/decision,
receipts, findings, ledgers, worklog and issue updates. The new files dominate
this work; an empty commit-range diff was not used as the review scope. Existing
approved planning changes were distinguished from Session B implementation.

Applied the local code-review skill with separate fresh standards/spec contexts,
both requesting `gpt-6.2-sol`/high; their independently verified executed identities
are unavailable. Parent runtime ID/profile remains unknown. This is a subsequent
review stage in the continuing planning/publication conversation, not evidence of
another distinct main session. Whole-unit session/model accounting remains
qualified as in the [worklog](../../worklog/T-010-2026-11-30.md).

No device collection, matrix reopening, app/historical-harness correction,
commit, push or merge occurred. Parent reproduced the collector findings offline;
only this review record and its tracker pointer were added. The implementation
session's 29.15 charged minutes are not presented as total whole-unit effort.

## Standards

**S1 — Medium: interrupted ledger updates can destroy the last valid count.**
[Collector `save`](collect.py) writes JSON directly over the existing file
(lines 34–35); attempt reservation, initial-health update and finalization all
rewrite `attempts.json` (631, 641, 678). Approved T-010 requires interrupted
attempts to count and failed receipts to remain visible. An in-memory simulation
of truncation followed by a mid-write `OSError` made a previously valid ledger
unreadable. This does not demonstrate that any actual T-010 ledger was damaged,
or that the current loader silently resets a corrupt ledger; it fails to parse.

Required correction: write a complete sibling temporary file, then replace the
destination only after successful writing; preserve the initial reservation when
a later update fails. Add an offline failed-update regression. Python's
[replacement documentation](https://github.com/python/cpython/blob/v3.12.16/Doc/library/os.rst)
was checked through Context7 for the Python 3.12 API; successful same-filesystem
replacement is distinct from a promise of power-loss durability.

**S2 — Medium: rejected fixture length can still be classified ready.**
`playback` records `running=True`/foreground before rejecting a wrong start length
(lines 501–504), while `classify_sample` checks only those booleans (151–155).
Parent and standards reviewer both reproduced `readiness=valid` for
`phone_short` with `initial_length=96`. The task requires trustworthy independent
readiness/profile statuses; the guard's failure must remain visible in the status.
Check expected length before declaring readiness valid and add a regression.
The retained accepted windows have their correct expected lengths.

**Low heuristic — possible duplicated code.** The six/96/160-cell rule appears
in the classifier and playback guard (164, 480). Consider one expected-profile
lookup while correcting S2. This is a judgment call, not a separate hard standard.

## Spec

**C1 — Medium: Home arrival is unverified in both ordinary journeys.**
The task requires recording transition evidence and says missing/stale data cannot
pass. Both [journey 1 Home capture](phone_journey/01-before-7a938dc64a53/home.png)
and [journey 2 Home capture](phone_journey/02-diagnostic-be48ed27a099/home.png)
still show Classic's PAUSED overlay. `journey` records Home immediately after a
successful input command (594–597); subsequent activity/window focus cannot
distinguish Compose destinations. Therefore a valid PNG and successful tap do not
establish arrival at Home. This is not evidence that the application's navigation
failed, since composition/capture timing remains uncertain.

Required correction: retain original PNGs/receipts, qualify the completed-journey
wording in README/findings/worklog and record Home arrival as unknown in a
supplemental interpretation. An inconclusive journey result is permitted; do not
reopen the closed matrix to improve the capture. If this collector is reused under
a new allowance, add bounded destination confirmation separately from byte-valid
capture status. Existing independent measurements/tests remain valid.

**C2 — Medium: incomplete or mismatched frame counters can pass.**
The task requires full-window histogram/jank counts. `counter_status` (67–80)
searches independent fields across the entire dump and checks histogram syntax
only. Parent reproduced `valid=True` both for one histogram count with 100 total
frames and for metrics from another graphics-info section following a matching
Snake & Math header. Parse the matching app/PID section and require histogram
counts to reconcile with its frame total; add both negative regressions.
The retained short/long windows each contain 154 bins whose sums equal their
reported totals, **709 and 184**. This finding does not invalidate those samples.

**C3 — Medium: unobserved trace loss/coverage can receive passing statuses.**
The task says missing channels or lost relevant events leave attribution unknown.
`analyze_trace` treats the existence of a loss field as an observation even when
its value is `null` (209–223); a minimal trace with null central loss and zero
kernel-delta arrays returns `no_recorded_loss`. `classify_sample` can also return
`trace=valid` with `gfx` explicitly listed as missing (182–185). Require numeric
loss observations and report required channel/event coverage independently of
capture and known loss. Add regressions for null/missing values and unavailable
generic channels; preserve valid scheduler evidence when graphics attribution is
unknown. The retained streamed traces have numeric loss statistics and generic
scheduler/graphics events; vendor omissions are already qualified.

## Independent verification

- Fresh offline run: `python.exe -B -m unittest discover -s
  docs/verification/T-010 -p test_collect.py -v`: **22 tests pass**, 0.657s.
  New negative cases above were ad-hoc review reproductions, not added tests.
- **13 lossless archives**: compressed SHA-256, decompressed SHA-256 and original
  byte counts match `archives.json`.
- Recomputed all **six** `trace-analysis.json` outputs from archived trace JSON
  using the reviewed analyzer; all match. Initial journey/focus traces retain
  `lost`; their streamed replacements and both controlled windows retain
  `no_recorded_loss`. This establishes reproducibility, not coverage beyond the
  documented limitations.
- **Eight** unique attempt/run IDs, two per phone case, receipt/ledger identity
  consistent; maximum recorded attempt 78.157s, below 300s. Optional tablet cases
  remain unexecuted. No new real attempt occurred in this review.
- Raw phone XML: **89 cases = 87 product passes + 2 expected assumptions**, no
  product failure/error. Reused JVM XML: **92 cases**, no failure/error. Saved lint
  XML: **29 warnings**, no errors. Build/native executions were not repeated.
- Current app and test APK hashes match the recorded installed baseline. No
  application/build-configuration diff against HEAD. Existing raw build/native
  receipts remain authoritative; unchanged JVM results are explicitly reused.

The render-boundary finding and zero-app-fix decision remain supported. ANR/stall
causes and existing product acceptance remain unresolved. The bounded diagnosis
can retain an inconclusive outcome after qualifying C1. The original review
recommended correcting these issues before publication; the [subsequent fixes](review-fixes/README.md)
provide corrected source, RED→GREEN evidence and retained-artifact checks.

Standards: **two medium violations + one low heuristic**; worst issue is ledger
integrity under interrupted update. Spec: **three medium findings**; worst impact
is reporting a Home transition without confirming the resulting destination.
