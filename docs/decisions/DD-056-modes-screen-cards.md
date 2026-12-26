# DD-056 Mode cards that show the game

**Decided by:** Dev approved the design by Claude · **Date:** 2026-12-24 · **Status:** replaced by [DD-069](DD-069-modes-on-home.md) on 2026-12-26
**Satisfies:** [T-033](../requirements/T-033-modes-screen-redesign.md) · **Replaces:** the mode card layout from [P-005](../requirements/P-005-play-mode-gameplay-flow.md)

## Question

The two mode cards were mostly empty. What should fill them?

## Options considered

| Option | For | Against |
|---|---|---|
| Smaller cards | Little work | Still says nothing about the modes |
| A still picture of each game | Shows what the mode is without reading. Uses existing artwork. | Must shrink or disappear on small screens and with very large text |
| A moving picture | Lively | Costs battery and frame time on slow phones |

## Decision

A still picture of each game, as in the [phone](../design-system/modes-redesign/phone.png), [small phone](../design-system/modes-redesign/small.png) and [tablet](../design-system/modes-redesign/tablet.png) designs. Dev, 2026-12-24: "yes thats good".

- Names in two colours, a one-line description, the trophy with the best score, and PLAY on both cards. The title is "CHOOSE A MODE".
- When space is short, the description goes first, then the answers in the picture, then the whole picture. Buttons never shrink below their touch size.

## Consequences

- Both buttons read PLAY, so TalkBack gets "Play Classic Apple" and "Play MDAS Learning".
