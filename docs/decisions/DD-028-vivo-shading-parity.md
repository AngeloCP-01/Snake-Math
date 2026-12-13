# DD-028 Isolate the Vivo shading mismatch before changing rendering

**Decided by:** Dev · **Date:** 2026-12-12 · **Status:** accepted

**Satisfies:** [P-016](../requirements/P-016-vivo-shading-parity.md) for [ISS-023](../issues/ISS-023-vivo-visible-shading-pixel-parity.md)

## Question

How far should we investigate the [failed Vivo comparison](../verification/T-015/receipts/vivo-parity.log) before deciding what to change?

## Options considered

| Option | For | Against |
|---|---|---|
| A. Diagnose and report | Tests capture stability and isolates the effect of skipped groups | A correction requires separate review |
| B. Repeat only the archived test | Quick check for recurrence | Still lacks images and per-copy evidence |
| C. Include a conditional debug fix | Could shorten the next iteration | Expands the scope before the cause is known and needs another qualification cycle |

## Decision

Dev agreed to Option A on 2026-12-12. Allow up to **15 active minutes on the Vivo Y04** including setup, installs, tests, retries, pulls and restoration. Qualify diagnostic builds on Studio-visible API 34 first. Compare the original sequence and isolated pose, reverse the mode order, repeat independent draws and test restoration of skipped groups only after stable differences. Preserve the exact comparison and collect board images only.

## Why

The [T-015 findings](../verification/T-015/findings.md) identify the first failing pose. They leave both the affected pixels and the cause unknown. A repeatable change when a group is restored and skipped again can narrow the cause. Dev accepted the recommendation without giving a separate rationale.

## Consequences

Keep [DD-017](DD-017-native-renderer-presentation-contract.md) and [DD-027](DD-027-vivo-visible-shading.md) in force. Preserve the pending checkout, archives and app data. Reserve time to restore the original pair. Report missing or unstable evidence as inconclusive. No fixes, timed runs, player sessions or promotion are authorized. Dev separately approved [T-016](../requirements/T-016-vivo-shading-parity.md) on 2026-12-12 for inline `sol-high` execution in a new Session B.
