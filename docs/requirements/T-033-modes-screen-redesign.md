# T-033 Modes screen redesign

**Owner:** Dev with Claude · **Created:** 2026-12-24 · **Source:** Dev's request, 2026-12-24
**Status:** Design approved by Dev on 2026-12-24 ("yes thats good"). Done on 2026-12-24, see the [worklog](../worklog/T-032-T-033-2026-12-24.md).
**Implementation:** Sonnet, high effort. Simple: one screen from an approved picture.

## Requirement

Each mode card shows a still picture of its game, so a child sees what the mode is before reading ([DD-056](../decisions/DD-056-modes-screen-cards.md)).

## Steps

1. Add a still board picture component in `core/ui/`. Draw the snake, fruits and grid with the game's own drawing code (`SnakeDrawing`, the prepared head, the fruit drawing), not a copy of it. It must not run a loop, and must not redraw while nothing changes. It has no semantics of its own.
2. Rebuild `ModeCard` from the reference: picture, two-colour name, one-line description, info button, trophy with BEST and the score, PLAY with the triangle icon. Reuse `Trophy` and the Home play icon if there is one. Colours, type and sizes come from the theme.
3. Title "CHOOSE A MODE". Descriptions "Eat apples. Avoid your own body." and "Solve it. Eat the right fruit." All text in `strings.xml`.
4. TalkBack: buttons say "Play Classic Apple" and "Play MDAS Learning". Scores keep "Classic best, 120" and "MDAS best, 340". The name is read as one phrase.
5. When space is short, remove in this order: description, answers row, whole picture. Decide from the measured space and text size, not from device names.
6. Tablet at 840 dp and wider: the two cards side by side.
7. Update tests that find the buttons by "CLASSIC" and "MDAS" or the title by "Modes". Keep every check they made.

## Definition of done

- [x] The phone, small phone and tablet screens match the three designs
- [x] All nine sizes in `ModesLayoutTest` fit with nothing cut off or overlapping, up to 200% text; PLAY is at least 48 dp high, info and Back are 48 dp (test)
- [x] PLAY on Classic starts Classic, PLAY on MDAS opens the level choice (test)
- [x] The info dialogs, their focus return and the score fallback (dash) work as before (test)
- [x] The picture draws once and then rests (test)
- [x] Unit tests, builds and lint pass

## Existing behaviour that must not change

- Navigation, back, tap sounds, info dialogs, saved scores, protection against double taps
- Home and every other screen

## Files and lines that matter

- `feature/modes/ModesScreen.kt`, `ModeInformationDialog`, `core/ui/components/EntryControls.kt`, `HomeArtwork.kt`
- `core/ui/drawing/GameBoard.kt`, `SnakeDrawing.kt`, `RenderPose.kt`: read before step 1
- `androidTest/.../feature/modes/`, `app/navigation/`

## Reference

[phone.png](../design-system/modes-redesign/phone.png). Sizes and spacing are in [modes.html](../design-system/modes-redesign/modes.html); [small.png](../design-system/modes-redesign/small.png) and [tablet.png](../design-system/modes-redesign/tablet.png) show the other two layouts.

## Out of scope

- Moving pictures, other screens, new image files

## Implementation report

**Date:** 2026-12-24 · **By:** Session B (Claude Sonnet 5.6, high effort) · **Base:** `17cea23` on `feature/m7-modes-fruits`, not committed. Done after T-032.

### What changed

- `StillBoard.kt` (new): a still picture drawn with the game's `SnakeDrawing`, fruit drawing and prepared head. No loop. No semantics.
- `ModePicture.kt` (new): the four scenes and the MDAS question band.
- `ModesScreen.kt`: rebuilt cards as in the design. It measures the space and text, then drops the description, the answers row, and last the picture. Cards stand side by side from 840 dp.
- `EntryControls.kt` has a PLAY triangle option. The triangle moved to `HomeArtwork.kt`, and Home's button uses it too.
- New sizes in `Dimens.kt`, text styles in `Type.kt`, texts in `strings.xml`.
- Buttons read "Play Classic Apple" and "Play MDAS Learning" for TalkBack. Tests now find them that way, and find the title as "CHOOSE A MODE".

### Test changes to check

- `ModesLayoutTest`: the old PLAY width of 224 dp is now the designed width: 224 (tablet), 168 (phone), 148 (small phone). With large text on phones it may be 128 dp up to that width. Height is 56 dp.
- The info button is now beside the name, and the score beside PLAY. So "name above info" and "score above PLAY" are now "no overlap, and to the left of".
- Added: everything stays inside its card, the picture is at least 64 dp and overlaps nothing, and the drop order holds.
- `ModesScreenTest` has a new test: each picture draws once, also after a score change and a press.

### Results

| Check | Result |
|---|---|
| New `ModesScreenTest` against the old screen | 3 of 4 failed, as expected |
| `assembleDebug`, `testDebugUnitTest`, `assembleDebugAndroidTest` | Passed. 304 unit tests, 0 failures |
| `lintDebug` | Passed, 0 errors, 37 warnings |
| `testPacingUnitTest`, `assemblePacing`, `assemblePacingAndroidTest` | Passed. 261 unit tests, 0 failures |
| Device tests, both tasks | 163 run: 155 passed, 7 opt-in skipped, 1 failed |

The one failure is `ClassicMeshBoardTest.longWrappingSnakeMatchesReference` (5,466 pixels). The task notes say it already failed with the same number without these changes. I did not rerun it on the old code.

`ClassicRendererExperimentTest` first failed 4 tests because one click still looked for "CLASSIC". Fixed, then 12 of 12 passed (3 opt-in skipped).

**Device tests not run** (they compile): `SecondaryButtonTest`, `SettingsScreenTest`, `CreditsScreenTest`, `HomeLogoTest`, `HomeFitAssertionsTest`, `PreparedSnakeHeadTest`, `BestScoreStoreDeviceTest`, `DeviceFeedbackTest`, `DeviceMusicTest`, `ClassicEdgeTraceTest`, `ClassicLengthPlaybackTest`, `ClassicPlaybackMeasurementTest`, `ClassicRendererReplayCourseTest`, `ClassicRendererTraceTest`, `ShadingParityEvidenceTest`, `MdasLengthPlaybackTest`, and the pacing `PacingBoardTest` and `PacingReplayTest`.

### Screenshots

[phone](../verification/T-033/modes-phone.jpg) · [phone, 200% text](../verification/T-033/modes-phone-200.jpg) · [small phone](../verification/T-033/modes-small.jpg) · [tablet](../verification/T-033/modes-tablet.jpg) · [MDAS round](../verification/T-033/mdas-round.jpg)

Phone, small phone and tablet sizes were set with `wm size` and `wm density` on the API 34 emulator, then reset. Saved scores (80 and 30) are still there.

### Differences from the pictures

- The snake body is smoother, the tail rounder and the corners tighter. This is the game's own drawing.
- System bars take some height, so pictures are a little shorter. The tablet shot has a wider left margin, probably from the emulator's camera cutout.

### Open points

- Text inside the card picture does not grow with the system font. It is decoration and TalkBack skips it. My choice, please confirm.
- At 200% text on a phone, the descriptions are dropped and the pictures and answers stay.
- Opening Modes now loads the snake head image on the main thread, as the game screen does. Not measured on a slow phone.
- Old capture scripts in `docs/verification/` (T-010, T-017, T-018) tap "CLASSIC" and would not work on this screen. Left as records.
- Not tried on the Vivo phone.
