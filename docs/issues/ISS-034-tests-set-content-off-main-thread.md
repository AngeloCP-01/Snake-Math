# ISS-034 A phone test sometimes fails with "Detected multithreaded access"

**Found by:** Claude in T-048 · **Date:** 2026-12-26 · **Status:** open for most test classes, seen only in tests

## Symptom

A phone test stops with `IllegalArgumentException: Detected multithreaded access to SnapshotStateObserver`. It passes when run again. Seen twice in about 350 tests: once in `PauseOverlayTest`, once in `ResultsOverlayTest`.

## Cause

Most tests call `rule.activity.setContent` from the test's own thread. If the main thread draws a frame at that moment, Compose sees two threads and stops. The app itself does this on the main thread only.

## How to recognise it again

The trace names `SnapshotStateObserver.observeReads` and a `previousThreadId` that is not the main thread.

## Fix or workaround

Wrap the call in `rule.runOnUiThread { }`. Done in `ShopScreenTest` (T-041), `PauseOverlayTest` and `ResultsOverlayTest` (T-048). Do the same in another class when it happens there.

## Related

- [T-048](../requirements/T-048-final-checks.md)
