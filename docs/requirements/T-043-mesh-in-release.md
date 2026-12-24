# T-043 The faster snake drawing in the release build

**Owner:** Dev with Claude · **Created:** 2026-12-24 · **Source:** [DD-063](../decisions/DD-063-mesh-in-release.md)
**Status:** Approved by Dev on 2026-12-24. Starts right after T-039, before the coins.
**Implementation:** Sonnet, high effort. Complex: moves drawing code between builds.

## Requirement

The release build draws both modes exactly like the test APKs, at the same speed.

## Steps

1. Move the drawing code that players need from `src/debug` to `src/main`. Test tools, traces and probes stay out of the release.
2. Make the faster drawing the default in every build. Keep the old one for Android 9 and older and for tests.
3. Give the comparison test of the long snake a limit suited to the length of the body's edge, as [ISS-029](../issues/ISS-029-long-snake-mesh-edge-blending.md) proposes. It must still fail when a body part, the shadow or the head is missing or moved. Prove that by breaking each once.
4. Build a release APK signed with the local test key, only for checking. Compare its pictures and speed with the pacing build.

## Definition of done

- [ ] Release and pacing builds draw the same picture for the same snake, in both modes and across edges
- [ ] Release is as fast as pacing at 4, 32 and 96 cells, measured in turns
- [ ] The release APK contains no test tools (checked in the APK)
- [ ] The old drawing is still used on Android 9 and older (test of the choice, as no such device is here)
- [ ] The comparison test passes, and fails for each deliberate break
- [ ] All three builds, unit tests, lint, drawing tests and both modes' game tests pass

## Existing behaviour that must not change

- Rules, speed, the look of the test APKs

## Files and lines that matter

- `app/build.gradle.kts` (source sets), `src/debug`, `src/release` and `src/pacing` under `core/ui/drawing` and `core/ui/variant`

## Reference

[Ordinary play at 96 cells](../verification/T-024/stills/wrap96-ordinary.png)

## Out of scope

- The store's signing key, publishing, new effects
