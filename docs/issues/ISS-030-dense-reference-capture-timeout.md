# ISS-030 Dense reference screenshot can time out in the phone suite

**Found by:** Claude during T-024 · **Date:** 2026-12-23 · **Status:** open

## Symptom

`ClassicRendererExperimentTest.visibleShadingMatchesReferenceAcrossSeams` failed once in Session A's final phone run with `ComposeTimeoutException: Condition still not satisfied after 2000 ms`. It passed two later runs alone, in 82 and 83 seconds. It also passed in the implementer's full run.

## Cause

Unknown. `captureToImage` allows two seconds for a redraw. The failure came while the test captured the current renderer (line 413), which is slow with a dense snake. The PC was also short of memory during that session.

## How to recognise it again

The stack ends in `WindowCapture_androidKt.forceRedraw` with no pixel mismatch message.

## Fix or workaround

Run the test alone with nothing else heavy open. If it keeps happening, capture with `PixelCopy` after the frame commits, as `ClassicMeshBoardTest` does. Do not raise a pixel limit for this.

**2026-12-24:** `ClassicCricketScreenTest` hit the same timeout during T-031, and now uses `captureWindow` in `testutil/WindowCapture.kt`, which waits for the drawn frame. `ClassicRendererExperimentTest` still uses `captureToImage`.

## Related

- [ISS-013](ISS-013-renderer-dense-frame-cost.md) · [T-024 worklog](../worklog/T-024-2026-12-23.md)

## Seen again in T-029 (2026-12-24)

`probeRecordsTheActualDraw` hit the same 2-second limit once in a full suite run on a busy emulator. It passed twice alone. `DeviceFeedbackTest.everySoundLoads` has its own 5-second limit and also failed under load (3 of 6 sounds ready), then passed twice alone in 4.4 s. The limits were not changed.
