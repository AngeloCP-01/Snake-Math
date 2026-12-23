# ISS-024 Tablet visible shading differs from the reference at head 39

**Found by:** Codex during T-020 tablet verification · **Date:** 2026-12-18 · **Status:** open

## Symptom

On the Studio-visible Pixel Tablet API 36 at 2560 × 1600, the `visible_shading` diagnostic fails its exact reference comparison with `Pixel mismatch at width=252.0.dp head=39 phase=1.0`. The T-020 mesh’s separate head-50 still and four-copy shading submission check passed on the same tablet. [Connected test result](../verification/T-020/receipts/tablet-connected.json)

## Cause

Unknown. The same assertion failed at the same pose on the archived T-018 debug and companion pair. All 135 archived app input hashes matched the T-020 starting checkout. The mismatch predates T-020. [Baseline reproduction and APK restoration](../verification/T-020/receipts/tablet-baseline-parity.json)

## How to recognise it again

Run `ClassicRendererExperimentTest#visibleShadingMatchesReferenceAcrossSeams` on Pixel Tablet API 36 in Studio. The failing comparison is 252 dp wide, head ordinal 39 and phase 1. The connected suite exits with a test failure.

## Fix or workaround

Use the reference for default Classic play. No correction to the legacy diagnostic was made in T-020. The separately scoped reference and mesh timing captures use the same T-020 APK pair.

## Related

- [T-020](../requirements/T-020-classic-canvas-mesh.md) and [tablet evidence](../verification/T-020/findings.md#pixel-tablet-api-36)
- [T-023 Session A tablet check](../verification/T-023/README.md#session-a-tablet-checks) reproduced the exact mismatch on December 22, 2026. It was the only product failure in the full tablet run. The three cricket tests passed.
- [ISS-023](ISS-023-vivo-visible-shading-pixel-parity.md) records a similar failure at a different pose on the Vivo Y04.
