# T-038 Settings redesign

**Owner:** Dev with Claude · **Created:** 2026-12-24 · **Source:** Dev's request, 2026-12-24
**Status:** Done on 2026-12-24. [Worklog](../worklog/T-037-T-038-2026-12-24.md)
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

- [x] The phone, small phone and tablet screens match the designs
- [x] Tapping anywhere on a card switches it, and the change is saved (test)
- [x] The cannot-vibrate and failed-save messages show as before (test)
- [x] Nothing is cut off at the sizes tested today, up to 200% text; cards and buttons are at least 48 dp high and reachable (test)
- [x] Credits opens and returns as before (existing test)
- [x] Build, unit tests and lint pass

## Existing behaviour that must not change

- The three settings, their first values, how they are saved, and what they switch

## Files and lines that matter

- `feature/settings/SettingsScreen.kt`, `core/ui/components/SettingSwitchRow.kt`, `HomeArtwork.kt`
- `ScreenTitle` is also used by Credits, which must not change

## Reference

[phone.png](../design-system/settings-redesign/phone.png)

## Out of scope

- New settings, the Credits screen, animation, new image files

## Implementation report

Session B, 2026-12-24, model `claude-sonnet-5-6`, branch `feature/m7-pause-settings`. Not committed. Built on top of the T-037 changes.

### What changed

- Settings is rebuilt: header, still snake with three notes, three cards that are each one switch, the new texts, the volume tip and a wide CREDITS button with a heart.
- TalkBack reads "Sound, Bites, wins and taps" and the switch state. Icons, picture and ON/OFF are silent. The title is a heading.
- A device that cannot vibrate shows the third card without a switch, with "This device cannot vibrate." A failed save is announced under the tip.
- When the room for the picture is under 120 dp it is left out, then the screen scrolls. From 840 dp wide the picture is on the left.
- Keys, first values, saving and what each setting controls are unchanged. Credits looks as before (`ScreenTitle` kept).

### Files

- Main: `feature/settings/SettingsScreen.kt`; `core/ui/components/` `SettingSwitchRow.kt`, `HomeArtwork.kt` (vibration icon, notes drawing), `EntryControls.kt` (`ScreenHeader` can be a heading); `core/ui/drawing/StillBoard.kt` (can draw on top); `core/ui/theme/` `Color.kt`, `Dimens.kt`, `Type.kt`; `res/values/strings.xml`
- Tests: `SettingsScreenTest.kt`, `SettingsNavigationTest.kt`, `SnakeMathNavigationTest.kt`, `NavigationRecreationTest.kt`, `PauseSoundNavigationTest.kt`
- Screenshots: `docs/verification/T-038/`

### Checks and results

- Test first: against the old screen, 10 of the 11 new Settings tests failed. `failedSaveIsAnnounced` passed, as that behaviour stays.
- Build successful; 311 unit tests, 0 failures, 0 skipped; lint 0 errors, 37 warnings.
- Device (`emulator-5554`, API 34), final results:
  - 18: `SettingsScreenTest` (11), `CreditsScreenTest` (3), `SettingsNavigationTest` (4), on the final code
  - 29: `SnakeMathNavigationTest`, `NavigationRecreationTest`, `PauseSoundNavigationTest`, `FeedbackNavigationTest`, `ModeEntryNavigationTest`
  - 30: `ModesScreenTest`, `DifficultyScreenTest`, `ResultsOverlayTest`, `PauseOverlayTest`, because they share the changed header, still board and icons
  - The 29 and 30 ran before the last edit, which changed only the Settings cards' line spacing and a comment.
- One failure on the way: after I tightened the space under each name, `everythingFits` reported the name's text box over the description. I removed that change; the check was not altered.

### Changed checks

- `SettingsScreenTest` is rewritten for cards. Switches are found by their spoken name, and are tapped at the icon, the middle and the switch.
- It is stricter in places: exact text count, names and descriptions 70 dp clear of the card's end (was 60), no line breaking inside a word, more sizes, 130 % text and an all-off state.
- The header is checked with the layout's overflow flag, because it sizes itself and `assertTextFits` cannot measure that.
- The navigation tests use the new names and "CREDITS".

### Differences from the pictures

- About 5 dp more between each name and its description: Compose keeps one line of this font at its own height.
- The snake is drawn by the game's renderer and the CREDITS heart is the game's heart.
- With large text the three names shrink together. If a name would become smaller than its description, the icon circles are left out. The design does not cover this.
- The tip no longer mentions vibration settings (the task's text).

### Not run and open points

- The full device suite (not asked for), a physical phone, TalkBack by ear, and switching on the real Settings screen by hand after the redesign (the navigation test does it with fake settings).
