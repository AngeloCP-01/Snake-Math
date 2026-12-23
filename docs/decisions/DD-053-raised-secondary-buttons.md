# DD-053 Secondary buttons are raised and lighter than the panel

**Decided by:** Dev asked for the change. Claude chose the details, open to Dev's correction. · **Date:** 2026-12-24 · **Status:** accepted
**Satisfies:** [P-030](../requirements/P-030-button-design.md) and [T-030](../requirements/T-030-button-design.md)

## Question

How should a button look when it is not the main action?

## Options considered

| Option | For | Against |
|---|---|---|
| A. Dark panel color with an outline (today, and in the Home mockup) | Quiet | Disappears on a card of the same color |
| B. The Pause button's green with a small raised edge | Already in the design system. Clear on a card and on the background. | A little louder on Home |
| C. Lime outline with lime text | Light | Reads as a link and competes with the lime button |

## Decision

B.

| Part | Value |
|---|---|
| Face | Vertical gradient `#1D7A2A` to `#197126` |
| Ring | 2 dp `#50A037` |
| Raised edge | 4 dp `#0C4A16` below the face |
| Pressed | Face moves down 3 dp, edge shrinks to 1 dp |
| Label and icon | Cream, 22 dp icon. Contrast is about 4.8 to 1 on the lightest part. |
| Keyboard focus | 2 dp cream ring, as on the lime button |
| Size | At least 48 dp high including the edge, as today |

Back and Pause are circles with the same face and ring, without the edge. The level choices keep their own style.

## Consequences

- The Home mockup's dark SETTINGS pill is out of date. The design system's "Secondary pill button" and "Icon button" sections need updating.
- Buttons on a card are 224 dp wide, like the lime button.
