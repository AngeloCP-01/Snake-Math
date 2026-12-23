# P-030 Buttons that look like buttons — proposal

**Proposed by:** Dev, drafted by Claude · **Date:** 2026-12-24 · **Status:** Dev asked for this on 2026-12-23 and approved the direction ("ok proceed"). The details are Claude's and open to Dev's correction.

## 1. Purpose, as I understand it
- **For whom:** every player, and children first.
- **Problem:** RESTART and HOME have the same dark green as the card behind them. Only a thin outline sets them apart, so they read as text.
- **Business value:** fewer missed actions and a finished look.
- **Source of this understanding:** Dev, 2026-12-23: "design the buttons to align with our design system since right now they just like text".

## 2. Hypothesis
A lighter green, a small raised edge and an icon make a secondary button recognizable at a glance. The lime button stays the only bright one, so the main action is still clear.

## 3. Proposed first version (MVP)
| In | Why |
|---|---|
| New look for `PillButton`: SETTINGS, RESTART, HOME | These are the ones that look like text |
| House and circular-arrow icons for HOME and RESTART | SETTINGS already has its gear |
| Back and Pause use the same green and ring | The design system already asks for this on Pause |
| RESTART and HOME are as wide as the lime button above them | They are wider than the main action today |

| Out (later) | Why it can wait |
|---|---|
| The lime buttons, the info icon, the level choices and the Settings switches | They already read as controls |

## 4. Configurable, not fixed
None.

## 5. Decisions I have made
| Decision | Reason | Easy to reverse? |
|---|---|---|
| [DD-053](../decisions/DD-053-raised-secondary-buttons.md): colors, edge and size | One shared look, enough contrast and no layout change | Yes, one component and five colors |

## 6. Decisions that need business judgement (keep this short)
Dev judges the look from the before and after pictures.

## 7. How we will know it works
Dev can tell at a glance what to tap on the pause and results cards. Text contrast is at least 4.5 to 1.

## 8. Risks and what I do not know yet
- The green may compete with the lime button — compare the pictures before merging.
- Home has little spare height — its fit tests must pass unedited.
