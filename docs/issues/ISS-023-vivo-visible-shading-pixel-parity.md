# ISS-023 Visible shading differs in the Vivo parity test

**Found by:** Codex during T-015 qualification · **Date:** 2026-12-12 · **Status:** open

## Symptom

The Vivo Y04 fixed-board comparison failed at `width=268.0.dp head=50 phase=0.0` using the debug `visible_shading` option. The same test passed on API 34, and the Vivo’s four-copy DOWN submission test passed. [Vivo parity log](../verification/T-015/receipts/vivo-parity.log), [API 34 qualification](../verification/T-015/receipts/api34-qualification.json)

## Cause

The underlying mechanism remains unknown. [T-016](../verification/T-016/findings.md) reproduced the archived failure and isolated a trigger on the diagnostic build. Skipping the combined moving ribbons on translation (0, −16) changed board pixel (166, 51) from ARGB `FF457317` to `FF4C7916` in all eight Vivo target pairs. Restoring just that group recovered the reference, and reinstating the skip reproduced the same difference twice in each history. Neither individual fixed-group restoration recovered reference. The matching API 34 comparisons and off-board bounds do not explain the device difference.

## How to recognise it again

Run `ClassicRendererExperimentTest#visibleShadingMatchesReferenceAcrossSeams` on the Vivo with the exact T-015 debug and companion pair. Look for `Pixel mismatch at width=268.0.dp head=50 phase=0.0`. The sampled pose comes from the 32-cell two-axis route.

## Fix or workaround

The reference renderer remains the default. The failed visual gate excluded candidate timing and ordinary play from T-015. [T-016 evidence](../verification/T-016/receipts/Vivof0a3f12f56c0/index.md) is ready for review. No correction was made.

## Related

- [T-015](../requirements/T-015-vivo-visible-shading.md), [DD-027](../decisions/DD-027-vivo-visible-shading.md), [ISS-013](ISS-013-renderer-dense-frame-cost.md), [T-015 findings](../verification/T-015/findings.md)

### T-017 follow-up (2026-12-13)

The debug correction retained moving paths when both groups would be skipped. API 34 showed zero same-pose differences across both histories, with 168 paths versus 224 at the target. The original regression was Vivo-specific. The phone was unavailable at identification, so this issue remains open. [T-017 findings](../verification/T-017/findings.md)

The [Samsung follow-up](../verification/T-017/samsung-findings.md) also passed two complete checks, each with 224 comparisons, 16 targets and zero differences. Confirmation on the original Y04 remains outstanding.
