# DD-041 Where MDAS answer apples can appear

**Decided by:** Claude under Dev's advance approval, pending Dev's review · **Date:** 2026-12-23 · **Status:** accepted
**Satisfies:** [P-025](../requirements/P-025-mdas-engine.md) and [T-025](../requirements/T-025-mdas-engine.md)

## Question

The PRD wants three apples on distinct cells, away from the head, clear of the body when possible. What does "away from the head" mean, and what happens on a crowded board?

## Options considered

| Option | For | Against |
|---|---|---|
| Exclude only the head cell | Simplest. | A wrong apple can appear in the cell the snake is already entering. The player loses a life with no chance to react. |
| Exclude the head and its next cell, and prefer cells at least 4 moves away | Normally gives almost a second at 240 ms per cell. | Slightly fewer cells to choose from. |
| Search for safe paths | Strong guarantee. | Not needed. The snake can pass through itself. |

## Decision

Never use the head's cell or the next cell it will enter. Choose each apple at random from the first group that still has room:

1. Clear of the body, at least 4 moves from the head
2. Clear of the body, closer
3. On the body, at least 4 moves from the head
4. On the body, closer

Count moves across wrapped edges. The body never moves or resets to make room.

An MDAS board needs at least five cells, so three always remain. Both real boards have far more.

## Why

A life should measure a wrong answer, not bad luck. Clear cells come before distance because the PRD allows overlap only when clear cells run out.

The correct apple is always reachable. The body never blocks, and two wrong apples cannot seal off a cell on a wrapped board of this size.

## Consequences

On a crowded board a new apple can still be two moves away, about half a second. That needs a body covering nearly the whole board. The distance is one constant in `AnswerPlacer`.
