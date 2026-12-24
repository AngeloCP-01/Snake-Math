# DD-059 Results that explain and celebrate

**Decided by:** Dev approved the design by Claude · **Date:** 2026-12-24 · **Status:** accepted
**Satisfies:** [T-036](../requirements/T-036-results-redesign.md)

## Question

What should a player see when a round ends?

## Options considered

| Option | For | Against |
|---|---|---|
| Scores only | Shortest | Teaches nothing and never celebrates |
| Scores, what went wrong, and a new best message | A child learns from the mistake and sees success | A taller card, and the old best must be remembered |

## Decision

The second one, as in the [phone](../design-system/results-redesign/phone.png) and [small phone](../design-system/results-redesign/small.png) designs. Dev, 2026-12-24: "agree, looks good. proceed with the build".

- Math Fruits shows the solved question, the fruit eaten and the right fruit. Classic shows a small picture of the snake meeting its body.
- A new best gets a gold border, a trophy, NEW BEST! and the points gained. A full board gets the same look with BOARD COMPLETE.
- The old best is the saved best when the round starts. If it is not known before the first point, there is no new best message, so the app never claims one wrongly.
- When space is short, the Classic picture goes first. After that the card scrolls.

## Consequences

- `GameUiState` carries the old best. Scoring and saving do not change.
- A LEVELS button was offered as an extra. Dev did not ask for it, so it is not included.
