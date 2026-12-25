# P-032 Coins, snakes and living boards — proposal

**Proposed by:** Claude for Dev · **Date:** 2026-12-24 · **Status:** agreed on 2026-12-24 by Dev from the live preview and pictures. Dev approved the mouth and the heavier fruits the same day.

## 1. Purpose, as I understand it

- **For whom:** children who play, and want a reason to play again.
- **Problem:** every round looks the same, and points lead to nothing.
- **Business value:** players come back more often. No sales or ads.
- **Source:** Dev's messages of 2026-12-24.

## 2. Hypothesis

Coins from play give every round a small reward. Snakes with their own patterns and boards that react to the snake are worth saving for. The board can be this alive without lag if only the ground near the snake and the fruits moves, and the rest is one still picture.

## 3. Proposed first version (MVP)

| In | Why |
|---|---|
| T-039 trial: grass board, no grid lines, trail, heavy fruits, mouth and bump | The heaviest part. It decides whether the rest is possible. |
| Then: snake patterns, five more boards, coins, shop | Built on the trial's result, one task each |

| Out (later) | Why it can wait |
|---|---|
| Real money, ads, daily gifts | Not asked for, and the players are children |
| A mascot on Home in the chosen snake's look | Needs new artwork |

## 4. Configurable, not fixed

| Setting | Who sets it | Default I propose | Why it should not be fixed |
|---|---|---|---|
| Coins for each action, prices | one list in the code | [DD-062](../decisions/DD-062-coins-snakes-boards.md) | Will need tuning after play |
| Number of blades that move, recovery time | one list in the code | From the preview | The Vivo decides |

## 5. Decisions I have made

| Decision | Reason | Easy to reverse? |
|---|---|---|
| Effects are only drawn. The rules do not know about them. | Rules stay testable, and lag cannot change a round | Yes |
| The trail comes from the cells the snake has left | Needs no extra stored state for each blade | Yes |
| The mouth is drawn in code over the approved head | No new image file | Yes |

## 6. Decisions that need business judgement (keep this short)

None open.

## 7. How we will know it works

- In the emulator, at 4, 32 and 96 cells and across edges: the grass board draws at least as many frames per second as the board of today, measured in turns in one session. The goal stays 30.
- No more moves are missed than today (93% made).
- Changed by Dev on 2026-12-25: no separate Vivo test of the grass. The emulator figures decide whether the next steps start. Dev can test everything together at the end.
- **Result, 2026-12-25:** the grass board passes 30 fps and 93% of moves on a freshly started emulator, but draws somewhat fewer frames than the old board. Dev played it on a Samsung phone without lag and told Claude to go on ([T-039 worklog](../worklog/T-039-2026-12-25.md)).

## 8. Risks and what I do not know yet

- The Vivo may be too slow for the grass — measured in the emulator only until Dev's next test on the Vivo. If it lags there: fewer blades or simpler bending.
- A long MDAS snake is already at 28 fps across edges ([ISS-031](../issues/ISS-031-long-wrap-frame-rate.md)) — measured in the trial.
- Rows are harder to judge without grid lines — Dev watches for it in the trial.
- Red and green are hard to tell apart for some players — fruits keep their shape, shine and shadow.
