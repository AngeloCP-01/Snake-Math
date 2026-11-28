# DD-014 Put mode explanations in information dialogs

**Decided by:** Dev · **Date:** 2026-11-28 · **Status:** accepted
**Satisfies:** [P-006](../requirements/P-006-modes-layout-redesign.md), [T-006](../requirements/T-006-bounded-mode-difficulty-flow.md); supersedes the task's inline mode-description placement only.

## Question

How can Modes retain its descriptions and fixed controls without clipping enlarged text on the smallest supported phone?

## Options considered

| Option | For | Against |
|---|---|---|
| Keep full descriptions inline with tighter spacing | Everything appears at once | Native 320×568dp tests still fail at 150%/200% |
| Put full descriptions in information dialogs | Preserves complete copy, fixed controls and font scale | Adds a deliberate action to read explanations |

## Decision

Each Modes card keeps its complete title, independently labeled best and CLASSIC/MDAS action. A named 48×48dp information icon beside the score opens its unchanged full explanation in a bounded, non-scrolling dialog. Close and system Back dismiss the dialog and return focus to the icon. Information does not navigate or change difficulty. Apply the same presentation across phone/tablet and font scales. Difficulty keeps its full selected guidance inline.

## Why

Native text measurements showed the inline composition exceeded its allocation after optional spacing reductions. Dev selected “Use the information dialogs (Recommended)” when presented with this specific revision. No additional user rationale is inferred.

## Consequences

Verify card and dialog text separately across all nine profiles, native dialog opening/dismissal and focus restoration, fixed icon/action bounds and no navigation from information. Keep the unchanged copy in string resources. [ISS-007](../issues/ISS-007-bounded-entry-text-fit.md) tracks the original failure until the revised native checks pass.
