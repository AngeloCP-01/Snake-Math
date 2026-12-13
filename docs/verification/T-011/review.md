# T-011 final read-only review and one offline correction pass

2026-11-30. The execution skill required one fresh final review. Implementation
was inline; only this read-only reviewer was delegated, requesting `gpt-6.2-sol`
/ high. Independently confirmed runtime identity remains unexposed. The reviewer
read the task/spec, working diff and new collector/tests; it changed no files
and ran no additional device/build/profiling attempt.

## Findings and disposition

**No critical findings. Three important collector findings fixed in one pass:**

1. Reservation was locked but finalization was an unlocked read/modify/replace.
   A concurrent reservation could disappear. The regression interleaves a
   reservation with finalization: assertion RED (`2 != 1`) → GREEN with one
   shared ledger lock and a bounded lock-acquisition wait. Both attempts and
   completed outcomes survive; no existing serialized receipt is rewritten.
2. `null` / string-valued numeric fixture metadata and an unreadable frame
   artifact could escape finalization before saving its receipt. Regressions
   assert an explicit invalid result and a persisted invalid receipt. RED→GREEN
   with object/integer validation and an artifact-error boundary.
3. Comparisons used setup settings rather than observed per-attempt settings,
   while full-fixture growth totals did not prove growth within the frame
   window. RED→GREEN with live host settings derived from each attempt's retained
   provenance commands, rejection of missing/different settings and rejection
   of missing/different measured-window growth/commits. No new collection runs.
   **Current receipts do not establish measured-window growth endpoints, so no
   optimization comparison is eligible**, even though their individual frame
   and movement windows remain informative. This strengthens the no-fix finding.

[Assertion RED](review-fixes-assertion-red/command.json): 19 tests / five failures
covering those three findings. [GREEN](review-fixes-green/command.json): all19
pass (1.338s). The initial test-preparation run's errors are retained separately;
the assertion RED receipt is the meaningful regression evidence. No app/test APK
or native-tested source changed in this correction pass; earlier94 JVM /90 native
product passes remain applicable. No second review was dispatched.

**Minor deferred:** the new three-cell test's fixed no-shortcut pixel is away
from the potential horizontal/vertical wrap-connection axis. Its centerline
continuity checks and all96 native samples pass, and an existing four-cell
horizontal test checks the actual middle shortcut. Do not claim the new fixed
pixel proves every-axis absence of a shortcut. Parent inspected native wrap
images and real-clock motion samples without observing one. Leave the tested
native source unchanged; improve the axis-specific negative probe in a future
approved test pass. This is a test-strength limitation, not an observed renderer
defect or missing production repair.

## Judgments the reviewer set aside; executor rulings

- No renderer/cache change exists to review. **Ruling:** preserve those paths;
  no new pose/resize invalidation behavior ships. Cost if wrong: existing cache
  debt remains, rather than a verified new regression.
- API23, real tablet, physical/release performance are beyond task verification.
  **Ruling:** retain those gaps and exact evidence boundaries. Cost if wrong:
  compatibility/performance acceptance remains unavailable for those hosts.
- Additional CPU/allocation collection was unnecessary to judge the accepted
  inconclusive outcome. **Ruling:** stop at four attempts; native/method cause
  remains unknown. Cost if wrong: a useful optimization remains unidentified.

The final native invocation subsequently completed with90 product passes and
two expected opt-in assumption cases. The 12s real-clock movie and timestamped
ready/moving/Pause/Restart captures are in [native-moving](native-moving/receipt.json).
Those are functional appearance evidence, not a fifth performance case.
