# T-017 · Classic shading and responsiveness

**Status on 2026-12-13** · API 34 qualified. Vivo performance and real-turn responsiveness remain unmeasured. Reference remains the ordinary and release renderer.

The [Samsung follow-up](samsung-findings.md) passed the visual checks. Dev saw pauses on both renderers. The matched turn sample favored corrected on median display time, but the replay results remain inconclusive. The shared allowance has insufficient time for another series.

## Exact board comparison

At width 268 dp, height 348 dp, head ordinal 50 and phase 0, the corrected candidate submitted **168 paths instead of 224**, a 25% reduction at this pose. Only the debug candidate’s zero mask changes. The correction keeps the moving ribbons before the probe sees a decision. No restoration was enabled.

| Copy offset in cells | Reference mask | Corrected mask |
|---|---:|---:|
| (0, −16) | 3 | 2 |
| (12, −16) | 3 | 2 |
| (0, 0) | 3 | 3 |
| (12, 0) | 3 | 3 |
| Fixed paths | 112 | 56 |
| Moving paths | 112 | 112 |

The [verified API 34 sample set](receipts/Api17A02/verified.json) contains 392 unique single-draw samples, 16 targets and 224 comparisons. Every same-pose comparison was exact. The preceding ordinal 41 controls differed from the targets. Both histories, both orders and both repeats passed. See the [reference board](receipts/Api17A02/boards/sequenceRC1R.png), [candidate](receipts/Api17A02/boards/sequenceRC1C.png), [difference mask](receipts/Api17A02/boards/diff94.png) and [manifest](receipts/Api17A02/boards/manifest.json). The separate [native suite](receipts/Api17A02/runner.log) passed the unchanged seam test and four-copy straight DOWN reduction test.

## Trace qualification on the emulator

Dev confirmed Studio visibility. Both [installed hashes](receipts/Api17A02/installed.json) matched the [archive](receipts/apk-identities.json). The visual suite ran at 1440 × 3120 and 560 dpi. The following collection checks ran at 720 × 1560 and 280 dpi with the same logical layout. [The original display settings were restored and verified.](receipts/Api17A02/display4.json)

| 30-second replay | Moves | Turns | Eligible seconds | Draws with counts | Submitted / available paths |
|---|---:|---:|---:|---:|---:|
| [Reference](receipts/Api17A02Ref4/metrics-parse-clean.json) | 49 | 5 | 21.424 | 117 / 117 | 26,208 / 26,208 |
| [Corrected](receipts/Api17A02Cull4/metrics-parse-clean.json) | 58 | 6 | 20.699 | 108 / 108 | 18,396 / 24,192 |

Both traces contain displayed turns and head crossings on both axes. Each trace uses independent chunks capped at seven seconds. The [ordinary input check](receipts/Api17A02Input4/metrics-parse-clean.json) recorded 40 recognitions, one start, 14 matched queued turns and 25 rejections. Emulated gestures establish that measurement works. The different draw counts and short exposures cannot establish a player benefit. [API 34 qualification](receipts/api34-qualification.json)

### Attempts retained

- [Api17Red01](receipts/Api17Red01/runner.log) failed because the old diagnostic entered investigation for both histories. The comparison-only branch passed [Api17A02](receipts/Api17A02/verifyCorrectedShadingParity.log).
- [Api17A01](receipts/Api17A01/verified.json) had complete images after a host interruption but lacked the final opt-in runner summary. It did not qualify.
- [First](receipts/Api17A02Ref/attempt.json) and [second](receipts/Api17A02Ref2/attempt.json) full-resolution trace attempts did not reach the unchanged 42-move minimum. [Ref3](receipts/Api17A02Ref3/attempt.json) exceeded the 25-second host readiness wait. The successful [fourth attempt](receipts/api34-traces4.log) allowed the emulator 50 seconds for readiness. Active capture duration and all fixture thresholds stayed fixed.

## Vivo Y04

The [first attempt](receipts/vivo-1.log) and [retry](receipts/vivo-2.log) stopped at device identification. ADB could not find the registered serial. The [ledger](receipts/vivo-ledger.json) charged 0.063 seconds in total. No Vivo package was read or changed. The [Vivo replay, upload and real-turn verdicts](receipts/no-device-comparison.json) are **inconclusive**. [ISS-023](../../issues/ISS-023-vivo-visible-shading-pixel-parity.md) and [ISS-013](../../issues/ISS-013-renderer-dense-frame-cost.md) remain open.
