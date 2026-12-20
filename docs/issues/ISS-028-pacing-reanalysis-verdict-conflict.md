# ISS-028 Repeated offline reports can reject a later exclusion

**Found by:** T-022 whole-diff reviewer · **Date:** 2026-12-20 · **Status:** fixed locally in T-022 and independently verified by Session A on 2026-12-20

## Symptom

In a temporary synthetic checkout, a captured slot originally marked qualified was reanalysed with a new coverage error. The first report published the exclusion. The next report stopped with `Published failure cannot qualify` even though the ledger was unchanged.

## Cause

The ledger preserves the qualification verdict at capture. The old publication check prevented a failed slot from becoming eligible but allowed an eligible slot to become excluded. On the next invocation the published-prefix guard treated that new exclusion as evidence of an original failure and rejected the unchanged ledger.

## How to recognise it again

On a temporary synthetic ledger, reserve and close a successful qualification. Stub the analyzer to return a coverage error and no moves. Invoke publication twice with the same inputs. The second invocation rejects the first report during the published-prefix check. The actual T-022 tablet slot failed at capture and remains excluded. Its replayed reports match byte for byte.

## Fix or workaround

Session A independently reproduced the conflict. Session B updated [capture.py](../verification/T-022/capture.py) to require matching original and reanalysed eligibility for every captured slot before calling the publisher. Either direction of disagreement now stops with `Reanalysis eligibility differs from the recorded verdict`. The missing-ledger and published-failure guards remain in place.

The [regression](../verification/T-022/test_capture.py) publishes a valid synthetic report in a temporary directory, then attempts the conflicting exclusion twice. Both attempts must fail before replacement and preserve the exact bytes of the summary, moves, findings and ledger. Both assertions failed before the fix and all 70 T-022 host tests passed afterward. The real report and submitted copies were untouched during this correction.

Session A tested both eligibility reversals twice each with temporary ledgers. All four conflicting publications stopped before any bytes changed. Two offline runs against the actual failed qualification matched the original report and preserved the ledger. [Independent review](../worklog/T-022-2026-12-20.md#independent-session-a-review-and-tests)

## Related

- [T-022 Session B report](../requirements/T-022-classic-frame-pacing.md#session-b-report)
- [ISS-027](ISS-027-pacing-qualification-opening-markers.md)
