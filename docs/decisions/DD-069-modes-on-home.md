# DD-069 Both modes on Home

**Status:** Accepted
**Date:** 2026-12-26
**Decided by:** Dev chose option C. Claude chose the details marked below.

## Context

The box BEST SCORES on Home looked weak, and CHOOSE A MODE showed the same two scores again right after PLAY.

## Alternatives

A, two score cards under PLAY. B, one slim score bar. C, the modes themselves on Home. [Picture](../design-system/home-redesign/options.png)

## Decision

C. Home has one card for each mode with its fruit, name, best score and play button. CHOOSE A MODE goes away. [Picture](../design-system/home-redesign/chosen.png)

Claude's choices: the whole card starts the mode, the explanation stays behind a small "i", and the line "A little game of growth" is dropped.

## Consequences

- Classic starts with one tap instead of two, Math Fruits with two instead of three.
- Back from the level screen opens Home. Until now Back opened the mode screen. The chosen level is remembered until the app is closed. Before, going back to Home reset it to Easy.
- This replaces the way over the mode screen in [DD-009](DD-009-m17-navigation-foundation.md) and the mode screen of T-031.
