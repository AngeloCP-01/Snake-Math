# P-028 Keep the snake's pace — proposal

**Proposed by:** Claude for Dev · **Date:** 2026-12-23 · **Status:** agreed on 2026-12-23 by Dev in advance, not yet read by Dev

**How it was agreed.** On 2026-12-23 Dev authorized Claude to continue through the next milestones. Dev had not seen this document. Every choice marked *agent choice* is open to correction.

## 1. Purpose, as I understand it

- **For whom:** everyone who plays, most of all on slower phones.
- **Problem:** the snake should move every 240 ms. In T-024 it moved more slowly than that, and slowed further as it grew. With today's renderer in test builds, a 3-cell snake made 92 to 96% of the expected moves. At 96 cells it made 86 to 88%.
- **Business value:** the game keeps the same speed from the first apple to the last, and on different phones.
- **Source of this understanding:** [T-024 worklog](../worklog/T-024-2026-12-23.md#unresolved), [T-024 figures](../verification/T-024/README.md#ordinary-play-after-task-3), [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md).

## 2. Hypothesis

Not proven yet. The code starts each 240 ms wait when the previous move is finished, not when it was due. If a move is 20 ms late, every later move is 20 ms late too. The next delay is added on top. The average becomes 240 ms plus the usual delay.

The T-024 numbers fit this. 134 moves in 35 seconds is about 261 ms per move, so about 21 ms extra. At 96 cells it is about 35 ms extra.

If most delays are short, the next move can simply be due 240 ms after the last one **was due**. The delay is then absorbed instead of added.

## 3. Proposed first version (MVP)

| In | Why |
|---|---|
| Time each move in the T-024 test: waiting to wake up, game rules, the rest | Shows where the time goes before anything changes |
| One change: absorb a delay of up to 60 ms | Restores the average pace |
| Longer delays work as today: the next move gets a full 240 ms | No rush after a stall ([DD-019](../decisions/DD-019-classic-session-lifecycle-and-back.md)) |
| The same T-024 runs again, for Classic and MDAS | Proves or disproves it |

| Out (later) | Why it can wait |
|---|---|
| Faster drawing, or the mesh in release | Separate open work: [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md), [DD-039](../decisions/DD-039-mesh-default-in-test-builds.md) |
| Running the game loop on another thread | Larger change. Only worth it if this one fails. |
| Physical phones | Dev asked for the emulator for now |

## 4. Configurable, not fixed

| Setting | Who sets it | Default I propose | Why it should not be fixed |
|---|---|---|---|
| Longest delay that is absorbed | Developer | A quarter of a move: 60 ms | It must follow the move time if that ever changes |

## 5. Decisions I have made

| Decision | Reason | Easy to reverse? |
|---|---|---|
| Absorb delays up to 60 ms, drop longer ones ([DD-049](../decisions/DD-049-absorb-short-move-delays.md)) *(agent choice)* | Right average pace, and never two quick moves | Yes, one function |
| Measure with the test, not with new code in the app *(agent choice)* | T-027's `RoundRules` can be wrapped from a test | Yes |
| Stop if the first measurement does not support the idea *(agent choice)* | Avoids a fix for the wrong cause | Yes |

## 6. Decisions that need business judgement (keep this short)

### D1. Is it right that the snake gets slightly faster?

| Option | What it costs / means |
|---|---|
| A. Yes, run at the real 240 ms | At 96 cells the snake moves about 10 to 15% faster than Dev has been playing |
| B. Keep today's slower feel | Speed keeps depending on the phone and the snake's length |

**My recommendation:** A, because 240 ms is the agreed speed. If it feels too fast, change the 240 ms number itself. The plan uses A.

## 7. How we will know it works

1. All eight required timing runs pass every T-024 limit, including at least 95% of the expected moves. No limit changes.
2. No gap between two moves is under 180 ms.
3. After a delay over 60 ms the next move still takes a full 240 ms.
4. Pause, resume, crickets and grass keep the right time.

## 8. Risks and what I do not know yet

- **The idea may be wrong.** If long delays cause most of the loss, this change will not help. The first step finds out, and the task stops there.
- **A small step on screen.** After a late move the head appears up to a quarter cell along. That is where it would have been on time. Today it waits instead. Dev should judge the feel.
- **Very slow phones.** When most delays pass 60 ms, nothing changes from today. The game slows down and does not rush.
- **The emulator is not a phone.** The Vivo result stays unknown.
