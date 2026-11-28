# DD-012 Bounded entry screens and shared button sizes

**Decided by:** Dev · **Date:** 2026-11-28 · **Status:** accepted
**Satisfies:** [P-006](../requirements/P-006-modes-layout-redesign.md), [T-006 draft](../requirements/T-006-bounded-mode-difficulty-flow.md). Supersedes DD-010's inline-selector placement and Modes scrolling permission; preserves its Easy/default/retention and age-guidance rules.

## Question

How should Modes present its two actions and MDAS difficulty while honoring Dev's preference for screens without scrolling and fixed-size buttons?

## Options considered

| Option | For | Against |
|---|---|---|
| Retain the inline difficulty block and scrolling | Existing T-005 behavior, all guidance together | Conflicts with the requested bounded screen direction |
| Compact inline choices with selected guidance | Fewer destinations | Keeps difficulty within Modes |
| Separate MDAS difficulty screen | More room for each entry step | Adds a destination and Back-path review |
| Identical per-role button dimensions across phones/tablets | Consistent controls | Must fit the narrowest supported layout |
| Different fixed button sizes per device profile | More room on tablets | Not Dev's selected size policy |

## Decision

Use a separate difficulty screen. Label Modes actions **CLASSIC** and **MDAS**; CLASSIC enters its existing placeholder and MDAS opens difficulty selection. Use a bounded, non-scrolling composition for these two screens and identical native dp dimensions per button role across phone/tablet; CLASSIC and MDAS share one primary size.

The global preference is recorded, but this work unit covers only Modes and its new difficulty step. Exact control dimensions, selected-guidance presentation, the difficulty CTA and changed MDAS system Back behavior remain explicit T-006 task-review choices. This record does not approve those details or implementation, and does not supersede DD-009's Back clause yet.

## Why

Dev requested non-scrolling screens/fixed-size buttons, selected “Use a separate difficulty screen”, shortened the action labels to Classic/MDAS, and chose “identical dimensions”. On 2026-11-28 Dev instructed “proceed with the task file”. No additional personal rationale or approval of unreviewed details is inferred. Research on touch targets, font scaling and available safe bounds is captured in P-006.

## Consequences

Create T-006 for separate review, then implement only in a new authorized Session B. Preserve the forest design system, Home, selection lifetime and process policy. Validate actual narrow/max-font fit; a fixed-size/no-scroll claim cannot exceed native evidence. If the task's proposed MDAS system Back path is approved, record a linked decision superseding only that DD-009 clause before wiring it.
