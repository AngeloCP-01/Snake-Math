# DD-064 A cricket gives 20 points

**Decided by:** Dev · **Date:** 2026-12-25 · **Status:** accepted
**Replaces:** the 2 points in [DD-037](DD-037-classic-cricket-rewards.md). Everything else there stays.

## Question

How many points is a cricket worth in Classic?

## Options considered

| Option | For | Against |
|---|---|---|
| 2 points | Already built | Hardly worth chasing beside an apple's 10 |
| 20 points | A moving target is worth two apples | Lucky rounds with many crickets score higher, and old best scores are easier to beat |

The reasons in this table are Claude's. Dev gave none.

## Decision

20 points. Dev changed it in the code and confirmed it on 2026-12-25: "yes that was me, make crickets 20 points".

## Consequences

- A catch still adds two cells of growth.
- Crickets still give no coins ([T-040](../requirements/T-040-coins.md)).
- The cricket sound was chosen by "fewer than 10 points". It is now chosen by whether the apple is still in its place, so it no longer depends on the points.
- The APK of 2026-12-25 with the grass board still gives 2.
