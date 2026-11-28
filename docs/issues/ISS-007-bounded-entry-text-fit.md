# ISS-007 Compact Modes text exceeds bounded layout

**Found by:** Codex during T-006 implementation · **Date:** 2026-11-28 · **Status:** fixed in [6c074ed](https://github.com/AngeloCP-01/Snake-Math/commit/6c074ed17b9f30ee454d77a723a2d98049a46fd4), [PR #5](https://github.com/AngeloCP-01/Snake-Math/pull/5); final 52-test suite and real 200% captures passed

## Symptom

The bounded Modes candidate clips required mode guidance on the 320×568dp profile at enlarged text. After subtracting the test's 64dp safe-area allowance once, the viewport is 320×504dp. At 150%, the MDAS paragraph receives 65px while the reported paragraph height is 94px. At 200%, Classic receives 39px for a 115px paragraph and MDAS 40px for a 153px paragraph. Both unavailable and injected-score states fail. The remaining seven size/font profiles pass the candidate's text-fit checks.

## Cause

Two stacked cards must contain separate titles, full descriptions, labeled scores and fixed 224×56dp actions below the header. Enlarged paragraphs exceed the remaining card height. Reducing card padding from 8dp to 4dp, card internal gaps from 4dp to zero and screen gaps from 8dp to 4dp does not resolve it. This is a content/layout conflict, not a need to suppress the system font scale.

## How to recognise it again

`boundedModesFitAllNineProfiles`, `Modes 320x568 font=1.5`, `font=2.0`, `Text overflows its actual allocation`. See the complete native failure list in [compact-fit.xml](../verification/T-006/compact-fit.xml); the real text-fit helper remeasures each actual allocation rather than trusting clipped semantics.

## Fix or workaround

T-006's review gate was followed. Dev approved retaining titles, independently labeled bests and CLASSIC/MDAS actions on Modes while moving each complete explanation into a named, non-scrolling information dialog beside its score ([DD-014](../decisions/DD-014-mode-information-dialogs.md)). The revision is implemented without changing copy, fixed controls or the font setting. All nine card/dialog layout profiles, interaction tests and the full 52-test suite passed; real system 200% captures confirm the compact phone and tablet fit. Broader acceptance remains partial in the worklog.

## Related

- [T-006](../requirements/T-006-bounded-mode-difficulty-flow.md), step 6 fit gate
- [P-006](../requirements/P-006-modes-layout-redesign.md), proposed fit revision
- [ISS-004](ISS-004-home-fit-checks-use-clipped-bounds.md), unclipped bounds/text checks
- [T-006 evidence](../verification/T-006/README.md)
