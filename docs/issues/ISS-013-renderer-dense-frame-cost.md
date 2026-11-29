# ISS-013 Dense renderer exceeds emulator frame budget

**Found by:** Codex during T-008 profiling and fresh review · **Date:** 2026-11-29 · **Status:** open — measured and partly improved

## Symptom

The API36 Pixel Tablet debug emulator misses its approximately 16.7ms/60Hz display budget during inspection playback. The 385-visit repeated-route fixture is particularly expensive. These are local emulator/debug measurements, not release-device performance acceptance.

## Cause

Body work scales with required route length. Before tuning, each draw rebuilt the full rounded route and 29 two-sided paths, followed by local spots and complex GPU path rendering. Pose-lifetime interior section/path caching reduces per-frame construction while retaining all visit ordinals, 28 ribbons and .04-cell sampling. Geometry, clipping, shadows, spots and rendering still carry route-dependent cost; release/hardware allocation and GPU diagnosis remain unverified.

## How to recognise it again

Run `measure_frames.py <serial> tablet repeated` after warm-up, with other device playback stopped. Read the [performance evidence](../verification/T-008/performance/README.md), raw counters and recent-buffer analysis rather than judging only a still image. The fixture starts with 385 visits; playback uses the agreed slow 960ms interval so a finite script exceeds the measurement window.

## Fix or workaround

T-008 added tested pose-lifetime caching. In the recorded tablet samples, repeated-route median app drawing fell from 99.89ms to 30.19ms in the recent raw buffer; the platform's full-window median frame histogram fell from 350ms to 250ms. All 268 post-cache sampled window frames were still reported janky. Measurements are noisy and scoped; they do not establish release smoothness or production 240ms playback cost.

Continue profiling on supported physical/release builds before claiming the frame budget. Consider further reuse of fixed drawing work based on measured CPU/GPU/allocation evidence, preserving the visual contract and unbounded required MDAS route history. Do not reduce sampling or cap/reset the snake merely to conceal this case. Final phone measurements and exact receipts are indexed with T-008.

## Related

- [T-008](../requirements/T-008-custom-snake-rendering.md), [worklog](../worklog/T-008-2026-11-29.md)
- [Verification](../verification/T-008/README.md), [DD-017](../decisions/DD-017-native-renderer-presentation-contract.md)
