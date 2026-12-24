# T-037 Pause redesign with sound and music

**Owner:** Dev with Claude · **Created:** 2026-12-24 · **Source:** Dev's request, 2026-12-24
**Status:** Design approved by Dev on 2026-12-24. Starts after T-036.
**Implementation:** Sonnet, high effort. Simple: one card and two existing settings.

## Requirement

A paused player sees their progress and can switch sound and music without losing the round ([DD-060](../decisions/DD-060-pause-card.md)).

## Steps

1. Rebuild `PauseOverlay` from the reference, with the shared card parts from T-036. Sizes and colours are in [pause.html](../design-system/pause-redesign/pause.html).
2. Show the mode chip, the still snake with `StillBoard`, and the scores. Math Fruits shows its lives with the game's own hearts.
3. Test first: SOUND and MUSIC read and write the same settings repository as the Settings screen. The composable gets values and callbacks only.
4. Test first: a change during a pause applies at once and is saved. Music stays silent while paused, and follows the new setting after RESUME.
5. TalkBack: both are switches, "Sound, on". ON and OFF are written out, so colour is not the only sign.
6. When space is short, drop the picture. After that the card scrolls, and every button stays reachable.

## Definition of done

- [ ] The two phone cards and the small phone card match the designs
- [ ] A change on the pause card shows in Settings, and the other way round (test)
- [ ] Music is silent while paused, whatever is switched, and follows the setting after RESUME (test)
- [ ] The round is unchanged after switching: score, lives, snake, question (test)
- [ ] Nothing is cut off at the sizes tested today, up to 200% text; all buttons are at least 48 dp high and reachable (test)
- [ ] RESUME, RESTART, HOME and Back work as before (existing tests)
- [ ] Build, unit tests and lint pass

## Existing behaviour that must not change

- Pausing when the app goes to the background, resuming only by RESUME, tap sounds, the frozen board behind the card

## Files and lines that matter

- `feature/game/PauseOverlay.kt`, `GameRoute.kt`, the shared card from T-036
- `feature/settings/`, the settings repository, and the class that starts and stops the music
- `core/ui/drawing/StillBoard.kt`, `core/ui/components/LivesPill.kt`

## Reference

[phone.png](../design-system/pause-redesign/phone.png)

## Out of scope

- A question before RESTART or HOME, vibration, animation, new sounds, new image files
