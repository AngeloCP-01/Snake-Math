# T-043 The faster snake drawing in the release build

**Owner:** Dev with Claude · **Created:** 2026-12-24 · **Source:** [DD-063](../decisions/DD-063-mesh-in-release.md)
**Status:** Approved by Dev on 2026-12-24. Done on 2026-12-25, except that equal speed is not shown for a short snake. [Worklog](../worklog/T-043-2026-12-25.md)
**Implementation:** Sonnet, high effort. Complex: moves drawing code between builds.

## Requirement

The release build draws both modes exactly like the test APKs, at the same speed.

## Steps

1. Move the drawing code that players need from `src/debug` to `src/main`. Test tools, traces and probes stay out of the release.
2. Make the faster drawing the default in every build. Keep the old one for Android 9 and older and for tests.
3. Give the comparison test of the long snake a limit suited to the length of the body's edge, as [ISS-029](../issues/ISS-029-long-snake-mesh-edge-blending.md) proposes. It must still fail when a body part, the shadow or the head is missing or moved. Prove that by breaking each once.
4. Build a release APK signed with the local test key, only for checking. Compare its pictures and speed with the pacing build.

## Definition of done

- [x] Release and pacing builds draw the same picture for the same snake, in both modes and across edges
- [ ] Release is as fast as pacing at 4, 32 and 96 cells, measured in turns. **Partly:** equal at 96 cells, not shown at 4 cells (39 against 43 fps)
- [x] The release APK contains no test tools (checked in the APK)
- [x] The old drawing is still used on Android 9 and older (test of the choice, as no such device is here)
- [x] The comparison test passes, and fails for each deliberate break
- [x] All three builds, unit tests, lint, drawing tests and both modes' game tests pass

## Existing behaviour that must not change

- Rules, speed, the look of the test APKs

## Files and lines that matter

- `app/build.gradle.kts` (source sets), `src/debug`, `src/release` and `src/pacing` under `core/ui/drawing` and `core/ui/variant`

## Reference

[Ordinary play at 96 cells](../verification/T-024/stills/wrap96-ordinary.png)

## Out of scope

- The store's signing key, publishing, new effects

## Implementation report

Sonnet 5.6, 2026-12-25, branch `feature/m8-mesh-release`, not committed. Base `d5766bf`. Details and numbers: [docs/verification/T-043](../verification/T-043/README.md).

### Done

- `ClassicMeshDrawing`, `ClassicMeshBuffer`, `ClassicMeshRoute` and `SoftRibbonColors` moved unchanged from `src/debug` to `src/main`. Their three unit tests moved from `testDebug` to `test`.
- The choice (`ordinaryRendererSession`, `useClassicMesh`, `createClassicMesh`, `effectiveClassicRenderer`) is now in `main`, in `ClassicRendererOptions.kt`.
- Release: a live board takes the ordinary session. Still boards keep the old drawing. Nothing is read from the intent. `ClassicMeshWork` got the missing no-op calls.
- New `ClassicRendererChoiceTest` (it failed to compile against release before the change).
- `ClassicMeshBoardTest`: the long snake's limit is now 2 per 1,000 pixels of edge (26, was 1,142), and it also compares ordinary play. All other limits are unchanged.
- `build.gradle.kts`, minify and signing are unchanged.

### Checks

| Check | Result |
|---|---|
| `assembleDebug`, `assembleDebugAndroidTest`, `assembleRelease`, `assemblePacing -PsmPacing=true` | pass |
| `testDebugUnitTest` | 325 of 325 |
| `lintDebug` | 0 errors, 37 warnings |
| Emulator: the drawing, Classic and Math Fruits classes, one pass | 100 of 101 |
| The one failure, `MdasBoardTest#crossingSnakeHasNoHoles`, run again alone | pass |
| Release against pacing pictures | identical |
| Comparison test with each of nine deliberate breaks | fails every time |
| Release APK holds no test tools | yes, only the empty stand-ins |
| **Release as fast as pacing** | **not shown at 4 cells** |

- The failure was `PixelCopy` result 2 (timeout) while copying the screen, not a picture difference. The emulator was very slow by then: the 101 tests took 1,107 s and that one test 69 s alone.
- Cricket tests failed earlier only because of the change to 20 points that was made during this task; they pass now.
- Release speed, all rows kept: at 4 cells 39.4 fps against 43.4 (slower in 9 of 11 pairs), at 32 cells 42.3 against 43.4, at 96 cells 39.0 against 39.0. The last three runs (27.3, 30.2, 38.0 fps) show a slow PC or emulator, on both builds. No more timing was run.

### Open points

- The speed item of the definition of done is open. If it matters, time 4 cells again after a cold boot with the PC quiet. The cause of the gap is unknown.
- The margin of the new limit is small in pixels: 11 measured, 26 allowed, on this emulator. Another graphics stack may need a new measurement.
- `fourCopiesUseBatchedShading` (50 cells) keeps its old limit of 1,142 with 5 measured, so it is also loose on grass. Not changed, as the task names the long snake.
- Release was checked through a temporary test build, signed on a copy with `apksigner`. That code and the `build.gradle.kts` change were removed.
- The emulator has the normal debug app again. Saved data is byte for byte as before (Classic 80, Math Fruits 30).
