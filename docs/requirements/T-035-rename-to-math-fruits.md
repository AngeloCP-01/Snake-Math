# T-035 Rename MDAS LEARNING to MATH FRUITS

**Owner:** Dev with Claude · **Created:** 2026-12-24 · **Source:** Dev's request, 2026-12-24
**Status:** Approved by Dev on 2026-12-24. Starts after T-034.
**Implementation:** Sonnet, high effort. Simple: text only.

## Requirement

Players in any country understand the mode's name ([DD-058](../decisions/DD-058-math-fruits-name.md)).

## Steps

1. In `strings.xml`: `MATH FRUITS`, `Math best`, `About Math Fruits`, `Play Math Fruits`. Add "Practises the order of operations." to the mode's info text.
2. Search all shown text for MDAS, also in dialogs, results, credits, debug screens and spoken text.
3. Update the tests that look for the old text. Keep every check.

## Definition of done

- [ ] No screen or spoken text says MDAS (search of the string files)
- [ ] The name fits the Modes card, the game chip and the results at every tested size
- [ ] Saved best scores are still there after the update
- [ ] Build, unit tests and lint pass

## Existing behaviour that must not change

- Storage keys, routes, class names, string resource names, rules

## Files and lines that matter

- `res/values/strings.xml`, tests that contain "MDAS LEARNING", "MDAS best" or "MDAS Learning"

## Reference

The card in [modes-phone.jpg](../verification/T-033/modes-phone.jpg), with the new name.

## Out of scope

- The app's name, code names, old project records
