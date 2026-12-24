# DD-061 One card for each setting

**Decided by:** Dev approved the design by Claude · **Date:** 2026-12-24 · **Status:** accepted
**Satisfies:** [T-038](../requirements/T-038-settings-redesign.md) · **Replaces:** the screen layout of T-029. The settings themselves stay as in [DD-050](DD-050-settings-first-version.md).

## Question

How should Settings look beside the redesigned screens?

## Options considered

| Option | For | Against |
|---|---|---|
| One panel with three rows | Already built | Looks plain, and only the switch shows what is on |
| A card with an icon for each setting | Easy to tell apart and to tap, matches the pause card | Taller, so the picture must go on small phones |

## Decision

The second one, as in the [phone](../design-system/settings-redesign/phone.png), [small phone](../design-system/settings-redesign/small.png) and [tablet](../design-system/settings-redesign/tablet.png) designs. Dev, 2026-12-24: "approve, proceed with the build".

- A still picture of the snake with music notes replaces the gear and "MAKE YOURSELF AT HOME".
- Each switch also says ON or OFF.
- When space is short, the picture goes first. After that the screen scrolls.

## Consequences

- The sound and music icons are shared with the pause card.
