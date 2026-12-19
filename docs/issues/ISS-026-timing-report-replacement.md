# ISS-026 A locked summary can leave mismatched timing reports

**Found by:** Codex during T-021 review · **Date:** 2026-12-19 · **Status:** fixed locally in T-021

## Symptom

When replacing `summary.json` raised `PermissionError`, the report directory contained fresh `moves.csv` rows beside the previous summary. On first publication it contained only the CSV.

## Cause

The publisher replaced two destinations sequentially and had no recovery for failure of the second replacement.

## How to recognise it again

The two publication regressions in [test_capture.py](../verification/T-021/test_capture.py) reproduce the locked destination in temporary storage. Check both files against the [submitted hashes](../requirements/T-021-classic-wrap-timing.md#reproduce-offline).

## Fix or workaround

On a summary replacement error, [capture.py](../verification/T-021/capture.py) restores the previous CSV or removes the new CSV on initial publication. An abrupt process exit between replacements or a second filesystem failure can still interrupt recovery. In that case compare both files with the submitted copies and regenerate offline from the preserved inputs.

## Related

- [Session B correction](../requirements/T-021-classic-wrap-timing.md#review-findings-and-accounting) · [Session A verification](../worklog/T-021-2026-12-19.md)
