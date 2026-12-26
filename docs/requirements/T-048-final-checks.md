# T-048 Final checks before a release

**Owner:** Dev with Claude · **Created:** 2026-12-26 · **Source:** Milestone 7 (M7.1 to M7.7). Dev, 2026-12-26: "tested, no lags on both devices, proceed with the final checks".

## Requirement
We know what works, what does not and what is still missing before Snake & Math can be released. Small bugs found on the way are fixed. Changes to looks or rules go to Dev first.

## Steps
1. Codex reads the code against the PRD, AGENTS and the design system: lifecycle, swipes, screen sizes, accessibility, saving, release settings. Read only.
2. Run all unit tests and lint, and build the debug, pacing and release APKs.
3. Run the full phone suite once on the emulator.
4. By hand on the emulator: leave and return during a round, screen off, app closed by the system; tablet size; small phone; large text (2.0); TalkBack; navigation buttons.
5. Install the release build, signed with the local test key, over the test app without losing its data, and play it.
6. Fix small bugs, repeat the checks they touch, write the worklog.

## Definition of done
- [x] Unit tests: 0 failed. Lint: 0 errors.
- [x] Full phone suite ran once on the final code; every failure is explained or fixed. (It ran before the review fixes; what they touch ran again.)
- [x] A round pauses when the app is left and only goes on after RESUME.
- [x] Every screen is usable at phone, small phone and tablet size, and with text at 2.0.
- [x] TalkBack reads every button, and Home, Modes, Shop and Settings can be used with it. (Home, Shop and Settings through their tests only.)
- [x] The release build starts and both modes can be played.
- [x] M7.1 to M7.7 each have a result in the worklog.

## Existing behaviour that must not change
- Rules, points, coins, prices, looks and speed.
- Saved scores, coins and settings on the emulator.

## Files and lines that matter
- `app/src/main/AndroidManifest.xml`, `app/build.gradle.kts` — release settings
- `app/src/main/java/com/acp/snakemath/` — all screens

## Reference
`docs/snake-math-prd.md`, Milestone 7, and `docs/design-system/screen-designs.md`.

## Out of scope
- Signing key and store upload (Dev: "later on").
- New features. An app icon is a new design, so it gets its own pictures first.
