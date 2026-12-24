# T-038 Settings redesign

**Owner:** Dev with Claude · **Created:** 2026-12-24 · **Source:** Dev's request, 2026-12-24
**Status:** Design approved by Dev on 2026-12-24. Starts after T-037.
**Implementation:** Sonnet, high effort. Simple: one screen from an approved picture.

## Requirement

A player sees at a glance which of sound, music and vibration is on, and can change each with one tap ([DD-061](../decisions/DD-061-settings-cards.md)).

## Steps

1. Update the screen's tests first, then rebuild `SettingsScreen` from the reference. Sizes and colours are in [settings.html](../design-system/settings-redesign/settings.html).
2. Share the header, `StillBoard`, and the sound and music icons from the earlier tasks. Draw the music notes and the vibration icon in code.
3. The whole card is one switch. TalkBack reads "Sound, Bites, wins and taps, on". Icons, the picture and the ON or OFF text are silent.
4. Texts: SOUND "Bites, wins and taps", MUSIC "A tune while you play", VIBRATION "A short buzz as you eat", and "No sound? Check your phone's volume."
5. Keep the messages for a device that cannot vibrate and for a failed save, in the new style.
6. CREDITS as a wide secondary button with a heart.
7. When space is short, drop the picture. After that the screen scrolls, and everything stays reachable.
8. From 840 dp wide: picture left, settings right.

## Definition of done

- [ ] The phone, small phone and tablet screens match the designs
- [ ] Tapping anywhere on a card switches it, and the change is saved (test)
- [ ] The cannot-vibrate and failed-save messages show as before (test)
- [ ] Nothing is cut off at the sizes tested today, up to 200% text; cards and buttons are at least 48 dp high and reachable (test)
- [ ] Credits opens and returns as before (existing test)
- [ ] Build, unit tests and lint pass

## Existing behaviour that must not change

- The three settings, their first values, how they are saved, and what they switch

## Files and lines that matter

- `feature/settings/SettingsScreen.kt`, `core/ui/components/SettingSwitchRow.kt`, `HomeArtwork.kt`
- `ScreenTitle` is also used by Credits, which must not change

## Reference

[phone.png](../design-system/settings-redesign/phone.png)

## Out of scope

- New settings, the Credits screen, animation, new image files
