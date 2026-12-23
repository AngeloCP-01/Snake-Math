# T-030 Give secondary buttons a real button look

**Owner:** Dev with Claude · **Created:** 2026-12-24 · **Source:** [P-030](P-030-button-design.md) · [DD-053](../decisions/DD-053-raised-secondary-buttons.md)

**Approval:** requested by Dev on 2026-12-23 and covered by Dev's advance approval. The details are not yet read by Dev.

**Status:** Not started. Needs [T-029](T-029-settings.md) finished and merged, because it adds the tap sound to the same buttons.

**Complexity:** Simple. One shared component, two icons and two circles.

**Execution profile:** one implementer, then a review by the controller.

## Requirement
RESTART, HOME, SETTINGS, Back and Pause look like buttons on every screen, in the style of [DD-053](../decisions/DD-053-raised-secondary-buttons.md).

## Global Constraints
- Agents do not commit, stage, push, stash or switch branches. Leave `skills-lock.json` alone.
- Only `emulator-5554`, never wiped or restarted. Device tests run with `am instrument`, each command under ten minutes.
- No change to text, order, actions, navigation or game code. Tap sound and focus keep working.
- New colors go in `Color.kt` and sizes in `Dimens.kt`.
- Existing layout tests pass unedited, except a check of the old card button width.

## Steps
1. Save "before" pictures: Home, pause, Classic results, MDAS results, Modes and Settings.
2. Write `SecondaryButtonTest` and see it fail:
   - `raisedAndLighterThanTheCard`: on a card, the face differs from the panel color, and cream on the lightest face pixel has a contrast of at least 4.5.
   - `pressMovesTheFaceNotTheBounds`: while pressed, the face is lower and the node bounds are the same.
   - `minimumSizeAndOneAction`: at least 48 dp high at text scales 1, 1.5 and 2. One tap calls back once. Role is Button, and the icon has no semantics.
   - `focusShowsARing`: with keyboard focus there is a cream ring.
3. Add the colors and sizes. Rebuild `PillButton` as DD-053 describes, keeping its parameters. The label and the touch area use the full bounds, so a press never moves the text away from the finger by more than the face.
4. Draw `HomeIcon` and `RestartIcon` on a Canvas beside `SettingsGear`, cream, 22 dp, with the same line weight.
5. Use them on the pause and results cards, with `entryPrimaryWidth` as the width.
6. Give Back and the game's Pause button the same face and ring.
7. Run the tests for components, Home fit, Modes layout, both game layouts, both game screens and Settings.
8. Save "after" pictures beside the "before" ones. Compare each pair for alignment, crowding and which button stands out first. It must be the lime one.
9. Run `.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:assembleRelease :app:testDebugUnitTest :app:lintDebug --console=plain`. Add an **Implementation report** here.

## Definition of done
- [ ] The five buttons match DD-053 on Home, Modes, both games, both results cards and Settings.
- [ ] Label contrast is at least 4.5 to 1. Touch areas are at least 48 dp.
- [ ] The lime button is still the first thing seen on each card.
- [ ] Nothing is cut or overlaps at text scales 1, 1.5 and 2. Home still fits without scrolling.
- [ ] Builds, unit tests, lint and the listed device tests pass. Known failures are listed.
- [ ] Before and after pictures are saved for Dev.

## Existing behaviour that must not change
- Home fits without scrolling ([DD-008](../decisions/DD-008-home-fits-without-scrolling.md)).
- What each button does, and one action per tap.
- TalkBack names and order.

## Files and lines that matter
- `app/src/main/java/com/acp/snakemath/core/ui/components/PillButton.kt` — the shared button.
- `app/src/main/java/com/acp/snakemath/core/ui/components/EntryControls.kt` — Back, and the press and focus pattern.
- `app/src/main/java/com/acp/snakemath/feature/game/GameScreenParts.kt` — Pause.
- `app/src/main/java/com/acp/snakemath/feature/game/PauseOverlay.kt`, `feature/results/` — the cards.

## Reference
[Home mockup](../assets/mockups/home-v3.png) for shape, lettering and icon weight. DD-053 replaces its dark pill color.

## Out of scope
- Lime buttons, info icon, level choices, switches, animations.
- Design-system, tracker and PRD edits, and commits.
