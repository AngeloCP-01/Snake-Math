# ISS-022 Vivo traces can exceed the app slice nesting limit

**Found by:** Codex during T-014 qualification · **Date:** 2026-12-08 · **Status:** open

## Symptom

Both 60-second physical trace chunks from the first T-014 replay reported `slice_max_depth_exceeded`. The app main thread reached imported depth 511 at 9.70 seconds and 8.52 seconds respectively. The second chunk had 2,306 dropped slices and 27 systrace parse failures. [First attempt trace health](../verification/T-014/receipts/t014-vivo-ref-01/trace-health.log)

## Cause

The imported app main-thread nesting reached Trace Processor’s slice depth limit. The cause of the accumulating nesting in this device trace is unknown.

## How to recognise it again

Look for `slice_max_depth_exceeded` in Trace Processor diagnostics and app-main-thread slices at depth 511. Audit the original and resynced frame tokens against app and display timelines.

## Fix or workaround

T-014 trials use seven-second physical trace chunks after reproducing the limit on the longer capture. For already captured files, preserve rows and count only eligible presentations preceding the earliest recorded depth-limit timestamp. Reject chunks with reported trace data loss or an unlocated depth limit. Keep the incomplete tail separate.

## Related

- [T-014](../requirements/T-014-vivo-renderer-upload-investigation.md), [ISS-013](ISS-013-renderer-dense-frame-cost.md), [T-014 evidence](../verification/T-014/README.md)
