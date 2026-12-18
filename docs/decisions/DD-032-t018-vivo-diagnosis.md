# DD-032 Use the Vivo Y04 for the T-018 diagnosis

**Decided by:** Dev · **Date:** 2026-12-15 · **Status:** accepted

**Satisfies:** [T-018](../requirements/T-018-classic-wrap-responsiveness.md) and [P-018](../requirements/P-018-classic-wrap-responsiveness.md). Supersedes the diagnosis device selection in [DD-031](DD-031-classic-wrap-responsiveness.md).

## Question

Which physical phone should run the matched reference series now that API 34 qualification is complete?

## Options considered

| Option | For | Against |
|---|---|---|
| Wait for the Samsung SM-A366U | Directly tests the phone from the original play report | ADB could not find the device during either setup check |
| Use the connected Vivo Y04 (V2430) | Tests the approved matched routes on the available lower-end phone | Results describe this Vivo and leave the Samsung observation unresolved |

## Decision

Dev directed Session B to use the connected Vivo Y04 on 2026-12-15. Reuse the [exact APK pair already qualified on Studio-visible API 34](../verification/T-018/receipts/visit-1/qualification.json). Register a fresh Vivo series and preserve the Samsung attempts. Keep the matched route order, eight 80-second runs, 60 Hz requirement, trace health, and evidence thresholds.

Dev confirmed a fresh 20-minute Vivo diagnosis allowance and up to 40 minutes for a candidate only if the Vivo data supports one. The initial Vivo setup used the more conservative 1,199.796-second ceiling while confirmation was pending. Its elapsed time remains charged to the Vivo allowance. Reserve at least three minutes for restoration on each visit and preserve the candidate play reserve.

## Why

Dev identified the Vivo as the connected test phone. It also directly addresses the work unit’s lower-end gameplay objective.

## Consequences

Bind the phone to the previously verified private Vivo serial. The host requires an observed 60 Hz display mode before package replacement. Restore the starting package hashes and settings before offline analysis. Keep the [Vivo ledger](../verification/T-018/receipts/vivo-ledger.json) and [Samsung ledger](../verification/T-018/receipts/samsung-ledger.json) distinct.

### Fresh Vivo diagnosis approved on 2026-12-15

After the first two setups stopped, Dev approved proceeding with the Vivo open. Use a fresh 1,200-second diagnosis ledger and new run IDs. Preserve the prior Vivo charges and restoration receipts. The previous ledger showed the phone asleep at both instrumentation starts, so verify it is awake before setup and before the matched-phase check. Use the unused setup time for the phase check while reserving the eight captures and at least 180 seconds for restoration. The same API 34-qualified APK pair and comparison rules apply. [Fresh Vivo ledger](../verification/T-018/receipts/vivo-retry-ledger.json)
