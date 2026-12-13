# DD-030 · Run T-017 on the connected Samsung

**Decided by:** Dev · **Date:** 2026-12-13 · **Status:** accepted
**Satisfies:** [T-017](../requirements/T-017-vivo-shading-and-responsiveness.md)

## Question

Can the connected mid-range Samsung provide a same-device Classic comparison while the Vivo is unavailable?

## Options considered

| Option | For | Against |
|---|---|---|
| Wait for the Vivo Y04 | Direct test of the original regression | The phone was unavailable |
| Run a separate Samsung series | Test the same APKs and route now | Results apply to this phone only |

## Decision

Dev requested the connected Samsung SM-A366U in this Session B. This supersedes the single-device exclusion and original-package restoration requirement of [DD-029](DD-029-vivo-shading-and-responsiveness.md) for this run only. Dev removed the game, authorized installation of the qualified app and test companion and requested leaving them installed for later testing. Dev authorized a temporary 60 Hz cap and a 30-minute display timeout with both settings restored afterward.

## Why

Dev wanted to try a mid-range phone and test the installed build later. The Samsung switched between 60 and 120 Hz and its two-minute display timeout interrupted the first board collection.

Dev reported missing both original play windows and chose two short restarts within the existing cap. Retain the original attempts and compare the restarted pair only after confirming zero eligible exposure in both originals.

## Consequences

Use a separate [Samsung ledger](../verification/T-017/receipts/samsung-ledger.json) and [series](../verification/T-017/samsung-attempts.json). Carry forward the 0.063 seconds already charged, the 45-minute ceiling and the play and restoration reserves. Preserve the original Vivo evidence, visual gate, timing rules and reference default. Verify both retained hashes and the original settings. Samsung results cannot resolve the Vivo-specific pixel regression or establish performance on lower-end devices.
