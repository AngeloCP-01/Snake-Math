# ISS-019 T-011 frame counters lack reset-epoch association

**Found by:** Subsequent specification review · **Date:** 2026-12-02 · **Status:** fixed locally — uncommitted review corrections

## Symptom

A structurally valid old gfxinfo dump for the same app/PID can satisfy counter
and recent-frame checks, because freshness is not independently associated with
the current reset. This is a validation limitation, not a demonstrated stale
counter event in the retained short/long windows.

## Cause

The read-only inherited playback collector records a reset and later dump;
T-011's `summarize_frames` filters rows against that dump's own `Stats since`.
Neither associates that epoch with an independently established current reset
boundary. Matching PID and fresh output-file creation alone do not prove the
underlying sample window is fresh.

## How to recognise it again

Inspect the inherited `playback` reset/dump sequence and new `summarize_frames`.
A prior same-PID valid dump retains its own internally consistent `Stats since`
and rows, so the parser alone cannot distinguish it from the current window.
The [review](../verification/T-011/review-follow-up/README.md) separately records
that both retained baseline reset epochs advance; no existing sample is rejected
solely because this future guard is absent.

## Fix or workaround

Dev authorized the [review corrections](../verification/T-011/review-fixes/README.md).
The new collector brackets reset with independent before/after gfxinfo reads,
requires an advancing same-PID reset epoch, then requires the final dump's epoch
to equal that new epoch. Missing/malformed provenance or a stale epoch fails
closed. Offline tests cover stale and fresh same-PID windows and reset failure.
Historical T-010 helpers and old receipts stay unchanged; do not apply the new
required fields retroactively to rewrite historical classifications. The matrix
remains closed; any future collection requires its own reviewed scope.

## Related

- [Subsequent review](../verification/T-011/review-follow-up/README.md)
- [T-011](../requirements/T-011-targeted-renderer-performance.md), [ISS-018](ISS-018-t011-collector-stop-guards.md)
- [T-011 worklog](../worklog/T-011-2026-11-30.md)
