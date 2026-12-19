# ISS-025 Packet loss disqualifies the first Classic phone emulator replay

**Found by:** Codex during T-021 verification · **Date:** 2026-12-19 · **Status:** open

## Symptom

Pixel 6 Pro API 34 repeat 1 produced all 192 measured moves. Perfetto reported one group of lost packets. The trace failed the coverage check, leaving only the second phone repeat eligible. [Run summary](../verification/T-021/receipts/summary.json)

## Cause

Unknown. The loss counter alone does not identify which events were lost or why.

## How to recognise it again

For run `T021-7de76c447e774068`, the pinned processor returned `traced_buf_sequence_packet_loss[0] = 1` in the saved trace. The summary shows `health.loss = 1` and zero eligible rows for this run. The other three traces reported zero loss. [Findings](../verification/T-021/findings.md)

## Fix or workaround

Retain the observations for inspection and exclude this repeat from attribution. Reprocessing reproduces the loss. All four approved attempts are consumed. A new comparison requires separate approval.

## Related

- [T-021](../requirements/T-021-classic-wrap-timing.md) · [DD-035](../decisions/DD-035-classic-wrap-timing.md) · [ISS-013](ISS-013-renderer-dense-frame-cost.md)
