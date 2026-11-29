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

- [T-008 verification](../verification/T-008/README.md), [worklog](../worklog/T-008-2026-11-29.md)
- [ISS-009](ISS-009-native-capture-interruption.md) is another unresolved capture symptom; no shared cause is asserted.
