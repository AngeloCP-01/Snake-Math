# T-035 Rename MDAS LEARNING to MATH FRUITS

**Owner:** Dev with Claude · **Created:** 2026-12-24 · **Source:** Dev's request, 2026-12-24
**Status:** Done on 2026-12-24. Approved by Dev. [Worklog](../worklog/T-035-T-036-2026-12-24.md)
**Implementation:** Sonnet, high effort. Simple: text only.

## Requirement

Players in any country understand the mode's name ([DD-058](../decisions/DD-058-math-fruits-name.md)).

## Steps

1. In `strings.xml`: `MATH FRUITS`, `Math best`, `About Math Fruits`, `Play Math Fruits`. Add "Practises the order of operations." to the mode's info text.
2. Search all shown text for MDAS, also in dialogs, results, credits, debug screens and spoken text.
3. Update the tests that look for the old text. Keep every check.

## Definition of done

- [x] No screen or spoken text says MDAS (search of the string files)
- [x] The name fits the Modes card, the game chip and the results at every tested size
- [x] Saved best scores are still there after the update
- [x] Build, unit tests and lint pass

## Existing behaviour that must not change

- Storage keys, routes, class names, string resource names, rules

## Files and lines that matter

- `res/values/strings.xml`, tests that contain "MDAS LEARNING", "MDAS best" or "MDAS Learning"

## Reference

The card in [modes-phone.jpg](../verification/T-033/modes-phone.jpg), with the new name.

## Out of scope

- The app's name, code names, old project records

## Implementation report

Session B, 2026-12-24, Sonnet 5.6 (`claude-sonnet-5-6`). Baseline `73015d6` on `feature/m7-math-fruits`, not committed.

### What changed

- `strings.xml`: `MATH FRUITS`, `Play Math Fruits`, `About Math Fruits`, `Math best`. The info text now ends "Practises the order of operations." No shown or spoken string says MDAS.
- `MdasGameScreen.kt`: a comment only.
- `ModesScreen.kt`: one fit fix. On a 320 dp wide screen at 200% text the new name no longer shrank, and its letters overlapped the card picture by 1 dp. The top space of the card now allows for the height of the letters.
- Tests that had the old text: `MainActivityTest`, `BestScoreNavigationTest`, `MdasNavigationTest`, `ModeEntryNavigationTest`, `NavigationRecreationTest`, `HomeComponentsTest`, `ClassicGameScreenTest`, `HomeScreenTest`, `MdasGameLayoutTest`, `MdasGameScreenTest`, `ModesLayoutTest`, `ModesScreenTest`. Only the text changed; every check stays. `ModesScreenTest` also expects the new sentence in the info text.
- Picture: [modes-phone.jpg](../verification/T-035/modes-phone.jpg).

### Checks

- Before the change, `ModesScreenTest` with the new text: 5 run, 4 failed. After: 5 passed.
- `ModesLayoutTest`: first run 1 of 2 failed ("Sibling content overlaps", the fit fix above). After the fix: 2 passed.
- On `emulator-5554`: `MainActivityTest` 1, `HomeComponentsTest` 3, `HomeScreenTest` 10, `ClassicGameScreenTest` 7, `MdasGameScreenTest` 11, `MdasGameLayoutTest` 4 passed; the four navigation classes together, 22 passed.
- One run was lost because two instrument commands were started together by mistake; the second stopped the first. It was rerun alone and passed.
- Saved best scores after `install -r`: Classic 80 and 30 for Math Fruits, the same as before.
- Build, unit tests and lint: see the T-036 report, which ran them on both changes together.

### Open points

- The screen was looked at on the phone size only; the other sizes are covered by the fit tests.
