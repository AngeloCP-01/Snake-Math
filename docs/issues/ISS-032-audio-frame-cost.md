# ISS-032 The game draws slower while music plays in the emulator

**Found by:** Claude during T-029 · **Date:** 2026-12-24 · **Status:** open, a physical phone is needed to judge it

## Symptom

On the Pixel 6 Pro API 34 emulator the pacing build drew 23.4 fps without audio and 19.0 fps with it, on average over four pairs of runs with 32 and 96 cells across edges. Every run was under the 30 fps limit, also without audio.

## Cause

Partly known.

- Decoding the Ogg file all the time cost about 60% of a core. That is fixed: the tune is now unpacked once and looped from memory. The media processes went from 79% to 25% of a core, but the frame rate did not improve.
- Sound output in the emulator costs something by itself. A track of pure silence, which needs no work from the app, drew 18.3 fps against 20.4 without audio (two runs each, 32 cells). The game's music drew 11.8 and 19.0 in the same session. The numbers vary too much to split the cost exactly.
- The whole emulator was slower that day. The T-028 build drew about 29 fps in the morning and 17.9 and 19.6 after noon, without audio. The Settings build drew 21.8 and 20.5 beside it, so Settings did not cause this. The reason is unknown. The emulator had been running for two days.

## How to recognise it again

Compare `measure.sh` runs with `AUDIO=1` and without, alternating, in one session.

## Fix or workaround

Music and effects can be turned off in Settings. Measure on a physical phone such as the Vivo before changing more. Its sound hardware works differently from the emulator's.

## Related

- [T-029](../requirements/T-029-settings.md) · [Evidence](../verification/T-029/README.md) · [DD-051](../decisions/DD-051-sound-music-vibration-beside-the-game.md)
- [ISS-031](ISS-031-long-wrap-frame-rate.md) · [ISS-013](ISS-013-renderer-dense-frame-cost.md)
