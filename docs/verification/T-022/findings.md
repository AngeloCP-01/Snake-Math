# Classic frame pacing under animated loads

**Partial timing evidence.** 0 of 3,840 timed transitions are covered. The candidate verdict is **open**.

A uses the reference board. B uses the existing mesh. C skips invisible submissions. D and E add 14 and 28 objects to C. Each comparison uses one emulator and one repeat.

## Qualification

- phone — unrecorded
- tablet — Missing or out-of-order t022.clock-start

## Timed runs

Excess counts the part of each display gap inside the active window after two refreshes plus 0.1 ms. Display and snake gaps use full overlapping intervals. A blank motion latency denotes a confirmed miss. The motion percentiles cover observed progress only.

| Profile | Repeat | Scene | Active s | Excess s | s/min | Within 1 / 2 refreshes / total | Repeated poses | Missed plans | Absolute |
|---|---:|---|---:|---:|---:|---|---:|---:|---|

## Timing by scene

Values are p50 / p95 / worst in milliseconds. Margin is the expected app deadline minus actual app completion, where the expected frame is unique. Its worst value is the minimum. Board drawing measures CPU recording time and cannot establish GPU capacity.

| Profile | Repeat | Scene | Display | Snake | Tick | Plan to motion | Accepted turn to plan | Board draw | Deadline margin |
|---|---:|---|---|---|---|---|---|---|---|

## Matched comparisons

The 100× target requires at least one second of A excess and a rate at most 1% of A for each of C, D and E. The absolute verdict requires all three scenes to meet every target. Changes subtract the first scene from the second. Negative values indicate less excess or time.

| Profile | Repeat | 100× | Absolute | C | D | E |
|---|---:|---|---|---|---|---|
| phone | 1 | open | open | open | open | open |
| phone | 2 | open | open | open | open | open |
| tablet | 1 | open | open | open | open | open |
| tablet | 2 | open | open | open | open | open |

| Profile | Repeat | Change | Excess s/min | Board p95 ms | Turn p95 ms | Motion p95 ms |
|---|---:|---|---:|---:|---:|---:|
| phone | 1 | A→C | — | — | — | — |
| phone | 1 | B→C | — | — | — | — |
| phone | 1 | C→D | — | — | — | — |
| phone | 1 | C→E | — | — | — | — |
| phone | 1 | A→D | — | — | — | — |
| phone | 1 | A→E | — | — | — | — |
| phone | 2 | A→C | — | — | — | — |
| phone | 2 | B→C | — | — | — | — |
| phone | 2 | C→D | — | — | — | — |
| phone | 2 | C→E | — | — | — | — |
| phone | 2 | A→D | — | — | — | — |
| phone | 2 | A→E | — | — | — | — |
| tablet | 1 | A→C | — | — | — | — |
| tablet | 1 | B→C | — | — | — | — |
| tablet | 1 | C→D | — | — | — | — |
| tablet | 1 | C→E | — | — | — | — |
| tablet | 1 | A→D | — | — | — | — |
| tablet | 1 | A→E | — | — | — | — |
| tablet | 2 | A→C | — | — | — | — |
| tablet | 2 | B→C | — | — | — | — |
| tablet | 2 | C→D | — | — | — | — |
| tablet | 2 | C→E | — | — | — | — |
| tablet | 2 | A→D | — | — | — | — |
| tablet | 2 | A→E | — | — | — | — |

The [summary](receipts/summary.json) records hashes, clock bounds, frame counts, failed targets and missed heads. The [transition table](receipts/moves.csv) includes covered timed runs only.
