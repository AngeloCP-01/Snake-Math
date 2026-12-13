# ISS-017 Three-cell wrap negative pixel probe misses route axis

**Found by:** T-011 final read-only reviewer · **Date:** 2026-11-30 · **Status:** open — minor test-strength debt

## Symptom

`GameBoardTest.threeCellPoseKeepsContinuousJoinsAcrossDirectionsAndWraps` checks
a fixed background pixel near `(columns * .15, 3.5)`. That negative probe does
not lie on a hypothetical across-board connection for its horizontal row8.5
or vertical center-column wrap fixtures. Passing it alone cannot establish
that all four wrap axes have no shortcut. No actual rendering defect is observed.

## Cause

The pixel location was fixed instead of derived independently from each
fixture's wrap axis. Centerline continuity assertions and the96 native captures
remain useful. The existing four-cell horizontal test checks an actual middle
shortcut, but does not replace every-axis three-cell negative coverage.

## How to recognise it again

Search for `No diagonal wrap shortcut` in `GameBoardTest.kt`. The fixed pixel is
away from the route rather than at a middle-of-board point on each wrap axis.

## Fix or workaround

Defer an axis-specific negative probe until a future approved native test pass;
keep the current native-tested source unchanged. Narrow claims now: continuity
and inspected native frames pass, while that fixed pixel is only an off-route
background check. Parent inspected the native wrap images and real-clock motion
samples without observing a shortcut. This minor does not justify a renderer fix
or reopening T-011's performance matrix.

## Related

- [T-011](../requirements/T-011-targeted-renderer-performance.md)
- [Final review / corrections](../verification/T-011/review.md)
- [Worklog](../worklog/T-011-2026-11-30.md)
