# DD-013 MDAS entry returns through difficulty

**Decided by:** Dev approving T-006 · **Date:** 2026-11-28 · **Status:** accepted. [DD-047](DD-047-mdas-round-lifecycle.md) replaces the Back step out of an MDAS round since T-027.
**Satisfies:** [P-006](../requirements/P-006-modes-layout-redesign.md), [T-006](../requirements/T-006-bounded-mode-difficulty-flow.md); supersedes DD-009's MDAS system-Back-to-Modes clause for the normal separate-difficulty flow only.

## Question

Where should system Back go after entering the MDAS placeholder through Difficulty?

## Options considered

| Option | For | Against |
|---|---|---|
| Back directly to Modes | Retains the original shell path | Skips the newly introduced selection step |
| Back to Difficulty | Follows the new entry history and retains the selected level | Adds a Back step before Modes |

## Decision

Use MDAS placeholder → Difficulty → Modes → Home for system Back. Preserve explicit Back to modes/Home actions and Classic system Back → Modes. An injected valid Game without a Difficulty entry returns safely through its actual history; invalid Game and orphan Difficulty recover one Modes entry without losing Home.

## Why

This was an explicit review choice in T-006. Dev instructed implementation to start with that task on 2026-11-28. No additional user rationale is inferred.

## Consequences

Selection belongs to the Modes visit, survives same-process recreation and is discarded after Home; the existing fresh-process Home gate remains unchanged. Test stale/repeated actions and the newly introduced restoration path. The rest of DD-009 remains accepted.
