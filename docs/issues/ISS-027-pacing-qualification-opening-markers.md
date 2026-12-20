# ISS-027 Tablet qualification lacks the opening clock marker and first plan

**Found by:** Codex during T-022 Session B · **Date:** 2026-12-20 · **Status:** open

## Symptom

The Pixel Tablet API 36 scene E fixture returned 12 checked moves. Offline analysis rejected qualification `T022-d4ab1023b6f8489c` with `Missing or out-of-order t022.clock-start`. The one tablet slot is spent. The phone qualification and all twenty timed slots remain unused and blocked.

## Cause

The exact cause is unknown. The app waited for `Trace.isEnabled()` after signalling readiness. That check did not establish that the recording contained the opening events. The fixture places the opening marker between 97,122,657,333,860 and 97,122,657,382,360 ns. The trace starts earlier, but the earliest CPU ftrace begin statistic is 97,122,683,528,000 ns. The first recorded app slice is a board draw at 97,122,695,103,960 ns. This ordering is consistent with a startup race. There is no reported packet loss. The setup notices do not establish causation.

## How to recognise it again

Count all `SM.*` slices before filtering by thread or joining frames. The opening clock marker and plan for head 31 are both missing. The first owner event is the commit to 32. The measurement start, end and closing clock markers are present. See the [qualification diagnostic](../verification/T-022/receipts/qualification.json) and [summary](../verification/T-022/receipts/summary.json).

## Fix or workaround

Keep the run excluded. Preserve the ledger, trace and fixture. Do not synthesize the opening events or retry under T-022. A future approved experiment could hold the replay until the controller confirms recorder startup and test that handshake separately. The existing requirements for both clock markers, all plans and full display coverage still apply.

Session A independently confirmed both missing events across the unfiltered app slices, preserved the exclusion and recorded the [partial result](../worklog/T-022-2026-12-20.md). The exact startup cause remains open.

## Related

- [DD-036](../decisions/DD-036-classic-animated-board-performance.md)
- [T-022](../requirements/T-022-classic-frame-pacing.md#session-b-report)
- [ISS-013](ISS-013-renderer-dense-frame-cost.md)
