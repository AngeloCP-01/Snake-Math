# DD-046 One game owner for both modes

**Decided by:** Claude under Dev's advance approval, not yet read by Dev · **Date:** 2026-12-23 · **Status:** accepted
**Satisfies:** [P-027](../requirements/P-027-mdas-gameplay.md) and [T-027](../requirements/T-027-mdas-gameplay.md)

## Question

`GameViewModel` runs Classic: the 240 ms loop, pause, resume, restart and leaving. [DD-042](DD-042-mdas-separate-engine.md) gave MDAS its own state and engine. How does one owner run either?

## Options considered

| Option | For | Against |
|---|---|---|
| A. Keep one `GameViewModel` and one `GameUiState`. Put the mode's engine calls behind a small `RoundRules` interface. | One loop and one set of lifecycle rules. The loop's order of work does not change. Existing constructors stay, so owner tests run unedited. | One debug test file needs a field name changed. |
| B. A second view model for MDAS | Classic is not touched. | Copies about 120 lines of timing and pause code. A later fix must be made twice. |
| C. A generic base class with two subclasses | One loop. | Each mode needs its own screen state and copy rules. The largest rewrite of tested code. |

## Decision

A.

- `RoundState` is a small sealed interface in `core/model` with the board, snake, direction, planned move and score. `ClassicState` and `MdasState` implement it.
- `RoundRules` has `create`, `turn` and `tick`. `ClassicRules` and `MdasRules` call the existing engines.
- `GameUiState` holds `round`. The `classic` and `mdas` properties return it with its real type. Using the wrong one is a programming error and fails at once.
- `GameRoute` holds the shared lifecycle, frame clock and Back handling. `ClassicGameRoute` and `MdasGameRoute` each add their screen.

## Why

Pause and timing bugs were the hard part of Classic. Sharing the tested loop is safer than copying it. The existing Classic tests check the change.

## Consequences

- `ClassicTrace` reads `state.classic`, so the owner must not call it for MDAS.
- `ClassicTraceFactsTest` builds states by field name. Its `classic =` arguments become `round =`. Its assertions stay.
- A third mode would need a state, rules and a screen.
