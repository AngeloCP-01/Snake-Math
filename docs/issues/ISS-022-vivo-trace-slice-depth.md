# ISS-022 Vivo traces can exceed the app slice nesting limit

**Found by:** Codex during T-014 qualification · **Date:** 2026-12-08 · **Status:** open

## Symptom

Both 60-second physical trace chunks from the first T-014 replay reported `slice_max_depth_exceeded`. The app main thread reached imported depth 511 at 9.70 seconds and 8.52 seconds respectively. The second chunk had 2,306 dropped slices and 27 systrace parse failures. [First attempt trace health](../verification/T-014/receipts/t014-vivo-ref-01/trace-health.log)

The fresh T-018 Vivo series used chunks of at most seven seconds. Systrace import failures still appeared in 29 of 88 chunks. The first interior pass had 13.52 seconds eligible after lead-in and only 51 matched lap positions, despite checking 287 engine commits. Per-run trace reports preserve the wider exposure and the parse-clean coverage separately. [Fresh Vivo findings](../verification/T-018/findings.md#fresh-vivo-diagnosis-on-2026-12-15)

## Cause

The imported app main-thread nesting reached Trace Processor’s slice depth limit. The cause of the accumulating nesting in this device trace is unknown.

## How to recognise it again

Look for `slice_max_depth_exceeded` in Trace Processor diagnostics and app-main-thread slices at depth 511. Audit the original and resynced frame tokens against app and display timelines.

## Fix or workaround

T-014 trials use seven-second physical trace chunks after reproducing the limit on the longer capture. For already captured files, preserve rows and count only eligible presentations preceding the earliest recorded depth-limit timestamp. Reject chunks with reported trace data loss or an unlocated depth limit. Keep the incomplete tail separate.

T-019 verified that 859 Systrace parse errors in the archived T-018 series came from six recognized low-memory daemon print forms. The audited import copies cleared those errors across 29 of 88 chunks and preserved the compared timing, scheduler and trace-health evidence. The importer preserves the source traces and the analysis continues to apply the loss and depth gates. Fresh Vivo collection is pending the USB connection. [Archive receipt](../verification/T-019/receipts/archive-import.json) · [T-019 worklog](../worklog/T-019-2026-12-16.md)

## Related

- [T-014](../requirements/T-014-vivo-renderer-upload-investigation.md), [ISS-013](ISS-013-renderer-dense-frame-cost.md), [T-014 evidence](../verification/T-014/README.md)
