# ISS-033 A Modes picture test times out after the level tests

**Found by:** the T-034 implementer, confirmed by Claude · **Date:** 2026-12-24 · **Status:** open, seen only in tests

## Symptom

`ModesScreenTest.picturesDrawOnceAndThenRest` stops at its first screenshot: "Condition still not satisfied after 2000 ms".

| Run just before it, in the same process | Result |
|---|---|
| All five `DifficultyScreenTest` tests | Failed in all 6 runs |
| `DifficultyLayoutTest` and all of `DifficultyScreenTest`, then all Modes screen tests | Failed 1 of 1 |
| Any single `DifficultyScreenTest` test | Passed, 5 of 5 |
| `DifficultyLayoutTest` | Passed 1 of 1 |
| `SettingsScreenTest` | Passed 4 of 4 |

## Cause

Partly known. One frame takes 3.9 seconds, and 3.1 of them go into sending drawing commands to the GPU. After the Settings tests the same step takes 0.36 seconds. So it is not a random slow moment. Why the level tests lead to it is unknown. Each test opens a new app window, so something may build up in the process.

It was not checked whether the old level screen did the same.

Players are not known to be affected. In the debug app on the same emulator, going from Modes to the levels and back five times gave no frame over 0.7 seconds.

## How to recognise it again

The timeout is at the first `captureToImage`, and the log has a "Davey!" line of 3 to 4 seconds in `picturesDrawOnceAndThenRest`.

## Fix or workaround

Run `ModesScreenTest` in its own process, where it passes. The test and its limit are unchanged. If the Vivo is slow when going back to Modes, start here.

## Related

- [T-034](../requirements/T-034-level-screen-redesign.md) · [ISS-030](ISS-030-dense-reference-capture-timeout.md)
