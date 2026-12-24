# DD-060 A pause card with progress and sound

**Decided by:** Dev approved the design by Claude · **Date:** 2026-12-24 · **Status:** accepted
**Satisfies:** [T-037](../requirements/T-037-pause-redesign.md)

## Question

What should a paused player see, and can they change the sound without leaving the round?

## Options considered

| Option | For | Against |
|---|---|---|
| Buttons only, sound in Settings | Smallest card | Changing the sound means leaving the round |
| Progress, buttons, and sound and music switches | Everything needed during a pause is there | A taller card |

## Decision

The second one, as in the [phone](../design-system/pause-redesign/phone.png) and [small phone](../design-system/pause-redesign/small.png) designs. Dev, 2026-12-24: "approve, include the sound and music buttons, proceed with the build".

- Classic shows score and best. Math Fruits shows score and lives.
- SOUND and MUSIC are the saved settings, the same ones as on the Settings screen. Vibration stays in Settings only.
- Music that is switched on during a pause starts with RESUME.
- When space is short, the snake picture goes first. After that the card scrolls.

## Consequences

- RESTART and HOME still end the round at once. Dev was told and did not ask for a question first.
