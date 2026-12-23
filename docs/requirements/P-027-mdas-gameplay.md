# P-027 Playable MDAS mode — proposal

**Proposed by:** Claude for Dev · **Date:** 2026-12-23 · **Status:** agreed on 2026-12-23 by Dev in advance, not yet read by Dev

**How it was agreed.** On 2026-12-23 Dev authorized Claude to continue through the next milestones without waiting. Dev had not seen this document. Every *agent choice* below is open to correction.

## 1. Purpose, as I understand it

- **For whom:** children aged 6 to 12 practicing arithmetic.
- **Problem:** the app offers MDAS, but choosing it opens a "not available yet" screen.
- **Business value:** MDAS is what makes this game different from any other Snake.
- **Source of this understanding:** [PRD](../snake-math-prd.md#mode-2-mdas-learning) sections 2.1 to 2.3 and milestone 6, tracker items M6.1 to M6.6, and the [MDAS mockup](../assets/mockups/mdas-gameplay-v3.png).

## 2. Hypothesis

The engine from [T-025](T-025-mdas-engine.md) already plays the round. This work shows it and connects it to swipes, the clock and saved scores.

The player reads a question, steers to one of three numbered apples and at once gets the next question. The snake never stops. A line under the board shows the last question with its right answer, so a mistake teaches something. The fifth mistake ends the round.

It should feel like Classic: same board, speed, swipes, pause and results.

## 3. Proposed first version (MVP)

| In | Why |
|---|---|
| Question card, three numbered apples, five hearts, score and best | PRD MDAS screen |
| Feedback line with the solved question | Teaches without stopping play |
| Pause, resume, restart, leave, results, retry at the same level | PRD 2.3 |
| Saved MDAS best score | Storage is ready from [T-026](T-026-saved-best-scores.md) |
| Phone portrait and tablet landscape, large text, TalkBack descriptions | PRD and design system |
| Fast drawing for long snakes in debug and pacing builds, with timing runs | Dev wants no lag on a phone like the Vivo Y04 |

| Out (later) | Why it can wait |
|---|---|
| Sound, vibration, heart and apple animations | Milestone 7 |
| Changing level from results | Not in the PRD. Home, PLAY, MDAS does it. |
| Faster drawing in release | Needs Dev's visual approval and phone evidence ([DD-034](../decisions/DD-034-classic-canvas-mesh.md)) |
| Best score per level | The PRD has one MDAS best |
| Grass and crickets in MDAS | They distract from the numbers |

## 4. Configurable, not fixed

| Setting | Who sets it | Default I propose | Why it should not be fixed |
|---|---|---|---|
| Level | Player, before the round | Easy | Children differ. Already built in Difficulty. |

## 5. Decisions I have made

All are *agent choices* for Dev's review.

| Decision | Reason | Easy to reverse? |
|---|---|---|
| One owner runs both modes ([DD-046](../decisions/DD-046-one-owner-for-both-modes.md)) | Reuses the tested loop | Medium |
| Back pauses, as in Classic. Results appear as soon as the last move lands. ([DD-047](../decisions/DD-047-mdas-round-lifecycle.md)) | A stray Back must not end a child's round | Yes |
| Larger numbers on apples and no grass ([DD-048](../decisions/DD-048-mdas-board-drawing.md)) | Readability | Yes |
| Feedback stays until the next answer: "Not quite. 5 + 3 × 2 = 11" | Children read at different speeds. No timer needed. | Yes |
| "Correct" is gold and "Not quite" is cream, not red | The design's light red has only 4.0:1 contrast on the background | Yes |
| Lost hearts are outlines, brighter than the design token | The token's 25% cream is hard to see | Yes |
| On small screens or with large text, drop the logo and mode label and put hearts inside the question card | Keeps the board large | Yes |

## 6. Decisions that need business judgement (keep this short)

### D1. Should release wait for the faster drawing?

| Option | What it costs / means |
|---|---|
| A. Yes. Dev reviews the look, then release switches. | One review of saved pictures and one phone check |
| B. Release as it is | Lag after about 30 correct answers |

**My recommendation:** A. This task saves the pictures Dev needs. It does not change release.

## 7. How we will know it works

1. A player can go from Home through a full MDAS round, retry at the same level and see the best score on Home.
2. After every answer the right answer is on screen, and the snake does not pause.
3. Numbers are at least 12 dp tall in text size on a 360 dp phone, and look the same on and off the body.
4. With 32, 64 and 96 cells, inside the board and wrapping, the pacing build on the emulator has at least 30 fps, at most 1% of gaps over 100 ms and none over 250 ms.
5. All Classic tests still pass, with only the listed field rename.

## 8. Risks and what I do not know yet

- **How a crossing looks.** Nobody has seen it. Task 1 checks it before any screen work.
- **MDAS snakes have no length limit.** One 192-cell run per course shows what happens beyond the target. It does not have to pass.
- **An emulator is not a phone.** Passing here does not prove the Vivo is smooth. Dev has chosen the emulator for now.
- **Move timing.** Classic misses 95% of the 240 ms schedule even with three cells. MDAS uses the same loop and will too. It is a separate tracker item.
- **TalkBack.** It takes over swipes, so playing with it on is not promised. The text is readable with it.
- **Tablet.** Only the phone emulator is allowed here. Tablet layout is checked at injected sizes, not on a tablet.
