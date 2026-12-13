# ISS-020 T-012 interior controls submit two draw copies

**Found by:** Codex · **Date:** 2026-12-02 · **Status:** resolved for the T-013 fixture on 2026-12-05

## Symptom

On the Vivo, all eight interior target replays followed the approved paths at 11 cells and passed the fixture's move assertions. Every target draw submitted two translations. T-012 requires one translation for both interior controls, so all eight targets are ineligible. [T-012 findings](../verification/T-012/findings.md)

## Cause

After two UP moves, the interior fixture's tail center is at y=13.5. The ordered trail retains the preceding visit at y=14.5 for tail interpolation. The renderer expands bounds around the route samples by about 1.64 cells for the prepared head and tail artwork. This puts the lower art bound at about y=16.14 on the 16-row board, so the renderer submits y=0 and y=−16 translations before clipping. Both the UP and RIGHT targets retain that same tail-side bound. [RenderHistory](../../app/src/main/java/com/acp/snakemath/core/ui/drawing/RenderHistory.kt), [SnakeDrawing](../../app/src/main/java/com/acp/snakemath/core/ui/drawing/SnakeDrawing.kt), [SnakeGeometry](../../app/src/main/java/com/acp/snakemath/core/ui/drawing/SnakeGeometry.kt)

## How to recognise it again

For `interior_straight` and `interior_turn`, `SM.classic.commit` matches the planned destination and records no target head or tail crossing. `SM.board.pose` records `c=2` throughout the target. The analysis reports valid path and display joins alongside `wrong_draws = draws`. [Comparison receipts](../verification/T-012/receipts/vivo-comparison.json)

## Fix or workaround

The T-012 receipts retain the submitted copy counts and exclude both interior controls. The same geometry gives the same conservative boundary on a rerun. A matched four-case follow-up needs a reviewed fixture position or lead-in whose interior target keeps the padded route inside one board period.

T-013 moved the two rear cells onto the ninth cell's row and used the same
translated shape in all four cases. Both interior controls submitted one
translation on every target draw in four qualifying API 34 replays and four
qualifying Vivo replays per case. [DD-024](../decisions/DD-024-vivo-shared-fixture-shape.md),
[native smoke](../verification/T-013/receipts/native-smoke.json),
[Vivo comparison](../verification/T-013/findings.md)

## Related

- [DD-023](../decisions/DD-023-vivo-wrap-comparison.md), [ISS-013](ISS-013-renderer-dense-frame-cost.md), [T-012](../requirements/T-012-vivo-edge-wrap-diagnostics.md), [worklog](../worklog/T-012-2026-12-02.md).
