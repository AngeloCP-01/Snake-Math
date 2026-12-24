# DD-057 Level cards that show an example

**Decided by:** Dev approved the design by Claude · **Date:** 2026-12-24 · **Status:** accepted
**Satisfies:** [T-034](../requirements/T-034-level-screen-redesign.md)

## Question

The level screen was mostly empty and only explained the level already picked. How can a child or parent compare the levels?

## Options considered

| Option | For | Against |
|---|---|---|
| Three cards, each with an example question | All levels can be compared at once | Must shrink on small screens and with large text |
| Tap a card to start at once | One tap less | A wrong tap starts the wrong level |

## Decision

Three cards as in the [phone](../design-system/level-redesign/phone.png), [small phone](../design-system/level-redesign/small.png) and [tablet](../design-system/level-redesign/tablet.png) designs. Dev, 2026-12-24: "approve".

- Each card has the name, the ages, an example question, a short text and the four signs. Signs the level does not use are faded.
- The snake is longer for a harder level.
- Tap a level, then PLAY, as before.
- When space is short, the snakes go first, then the example questions. Names and PLAY always fit.

## Consequences

- The examples are fixed text. They must stay possible questions if [DD-040](DD-040-mdas-number-ranges.md) changes.
