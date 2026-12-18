# DD-033 Keep the Vivo source traces and audit the import copy

**Decided by:** Dev · **Date:** 2026-12-15 · **Status:** accepted

**Satisfies:** [P-019](../requirements/P-019-vivo-trace-import-reliability.md). The proposed implementation is in [T-019](../requirements/T-019-vivo-trace-import-reliability.md).

## Question

How should we qualify the Vivo trace import before deciding whether to rerun the matched wrap comparison?

## Options considered

| Option | For | Against |
|---|---|---|
| Preserve each raw trace and audit a separate import copy | Uses the existing archives and keeps memory-pressure events available for later diagnosis | Requires a host-side import step and integrity checks |
| Filter the identified text during capture | Avoids the offending records at import time | Discards matching source evidence before archiving and depends on recorder support |
| Repeat the eight-run series with shorter chunks | Reuses the current tooling | Uses a longer Vivo visit and leaves the known import failure in place |

## Decision

Dev agreed to the audited import copy proposed in P-019. The original 88 trace chunks come first. After the offline requirements pass and T-019 is separately approved, qualify the method on the Vivo Y04 at 60 Hz with one interior replay and one two-axis replay using the API 34-qualified APK pair. Allow up to six minutes of active phone time, including setup and restoration. Reserve at least three minutes for restoring both original packages and display settings.

## Why

The archived batch ties all 859 import failures to plain-text records from the Vivo low-memory daemon. A two-chunk offline probe removed the attributed records from copies, cleared the errors and preserved the compared app and presentation fields. A clean control stayed byte-identical. The two-device placements can qualify collection with fresh traces after the complete offline check. [Proposal evidence](../requirements/P-019-vivo-trace-import-reliability.md#2-hypothesis)

## Consequences

Keep the T-018 raw captures, receipts and comparison verdict. The 217 checked moves in the first two-axis run still fall below the 224-move gate. Another complete series needs a separate decision and allowance. The conditional 40-minute candidate budget remains attached to a supported diagnosis under [DD-032](DD-032-t018-vivo-diagnosis.md).
