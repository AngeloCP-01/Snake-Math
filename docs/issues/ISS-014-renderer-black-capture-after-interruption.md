# ISS-014 Native pixel capture returned black once

**Found by:** Codex during T-008 verification · **Date:** 2026-11-29 · **Status:** open — unreproduced capture/renderer symptom

## Symptom

One API34 phone instrumentation run at 200% font scale reported black for the top-right apple sample in `allFourCornerApplesRemainInsideFullRectangularClip`. The run reported 16,608.84 seconds elapsed. Its clock/recreation test passed. An immediate unchanged rerun of all ten renderer tests passed in 35.337 seconds.

## Cause

Unknown. The long interruption and one black pixel do not establish a renderer, GPU, PixelCopy or emulator cause. No matching app crash is claimed. The earlier explicitly force-stopped diagnostic run's “Process crashed” result is separate and was caused by the agent stopping that test.

## How to recognise it again

`Corner apple 11,0: Color(0.0, 0.0, 0.0, 1.0...)` in [final-phone-200-scroll.log](../verification/T-008/final-phone-200-scroll.log). Compare [unchanged confirmation](../verification/T-008/final-phone-200-confirm.log), which reports `OK (10 tests)`.

## Fix or workaround

No production or test assertion change was made to turn this result green. Preserve the failed receipt and use an explicit unchanged rerun to investigate reproducibility. On recurrence, capture the actual view/image, PixelCopy status, window state and runtime/GPU logs before attributing the symptom or changing rendering. Do not hide failures with automatic retries.

## Related

### T-009 separate null screenshot receipt (2026-11-30)

The opt-in API34 production-playback measurement reached its movement/Pause assertions and wrote measurement metadata, then `UiAutomation.takeScreenshot()` returned null. The fixture dereferenced it in `Bitmap.compress`, causing [an actual NPE](../verification/T-009/performance/phone-short-instrumentation.log). The test-only dereference explains that fixture failure; the reason Android returned no bitmap remains unknown. This is not evidence of a production crash, a black game board, or a shared cause with the original pixel symptom. The [performance index](../verification/T-009/performance/README.md) distinguishes raw windows from failed complete fixtures. Do not count this run as passing or substitute an after-test launcher image for its missing board capture.

- [T-008 verification](../verification/T-008/README.md), [worklog](../worklog/T-008-2026-11-29.md)
- [ISS-009](ISS-009-native-capture-interruption.md) is another unresolved capture symptom; no shared cause is asserted.
