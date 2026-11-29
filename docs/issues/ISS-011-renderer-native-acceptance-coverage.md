# ISS-011 Renderer device and visual acceptance coverage

**Found by:** Codex during T-008 · **Date:** 2026-11-29 · **Status:** open

## Symptom

T-008 requires API34 phone and tablet evidence plus Dev's actual native visual decision. The API34 phone is available; Dev has an API36 tablet instead of an API34 tablet. No API23 AVD exists in the inspected local inventory. Supplemental API36 evidence cannot establish the missing API34 tablet or API23 results.

## Cause

The available Studio-launched devices are `emulator-5554` (API34 phone) and `emulator-5556` (API36 Pixel Tablet). Dev confirmed the tablet API and Studio visibility. The local AVD inventory lists API34 phones and the Pixel Tablet, without an API23 device or API34 tablet.

## How to recognise it again

Check [T-008 verification](../verification/T-008/README.md), device metadata beside captures/native logs and the actual visual-review response. Do not mark all acceptance done based on build/JVM checks or a tablet screenshot at another API.

## Fix or workaround

Available API36 tablet renderer/layout/orientation evidence is recorded separately. Dev explicitly replied **“Accept appearance” on 2026-11-29** after reviewing the corrected phone curve and tablet body/labels. Finish required API34 tablet and API23 compatibility checks when devices become available, or obtain an explicit requirement exception. Keep task acceptance partial until required evidence or a specific exception exists; appearance acceptance alone does not waive device coverage.

## Related

- [T-008](../requirements/T-008-custom-snake-rendering.md), [worklog](../worklog/T-008-2026-11-29.md)
- [ISS-006](ISS-006-t005-native-acceptance-gaps.md), [ISS-009](ISS-009-native-capture-interruption.md); inherited gaps stay separate.
