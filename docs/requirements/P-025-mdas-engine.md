# P-025 MDAS engine — proposal

**Proposed by:** Claude for Dev · **Date:** 2026-12-23 · **Status:** agreed on 2026-12-23 by Dev in advance, not yet read by Dev

**How it was agreed.** On 2026-12-23 Dev authorized Claude to continue through the next milestones: a subagent plans, the controlling session reviews and another subagent implements. Items marked *Claude's choice* are open to correction when Dev reads this.

## 1. Purpose, as I understand it

- **For whom:** children aged 6–12 practicing arithmetic, at a level they pick.
- **Problem:** MDAS can be selected but not played. There are no questions, answers or lives.
- **Business value:** MDAS is the learning half of the game. A tested engine lets M6 focus on the screen.
- **Source of this understanding:** [PRD Sections 2.1, 2.2 and 3.8](../snake-math-prd.md), [architecture](../architecture.md#6-domain-state-and-transition-contract), and [DD-010](../decisions/DD-010-mdas-entry-difficulty.md) for difficulty.

## 2. Hypothesis

MDAS moves like Classic: same board, same 240 ms step, same wrapping and same two-turn queue. Only the outcome of a move differs. Hitting an apple means answering, and hitting the body means nothing.

So MDAS can reuse the movement parts and the renderer's `PlannedMove`, and add two new pieces: a question maker and an answer placer. A child should never lose a life to bad luck, see a negative number, or get a wrong answer that is obviously silly.

## 3. Proposed first version (MVP)

| In | Why |
|---|---|
| Questions for Easy, Medium and Hard | The three levels already in the app |
| Evaluation with `×` and `÷` first, then left to right | PRD rule |
| One correct answer and two different wrong ones | PRD rule |
| Three apples on the board, clear of the head and normally of the body | PRD rule, detailed in [DD-041](../decisions/DD-041-mdas-answer-placement.md) |
| Five lives, +10 and one cell per correct answer | PRD rule |
| A new question after every answer, right or wrong, until lives run out | PRD rule |
| A record of the last answer | Lets M6 say what the right answer was |

| Out (later) | Why it can wait |
|---|---|
| MDAS screen, hearts, labels, results | Milestone 6 |
| Saved best score | M4.6, planned separately |
| Automatic difficulty, timers, hints | Not in the first release |
| Crickets and grass in MDAS | They belong to Classic under [DD-037](../decisions/DD-037-classic-cricket-rewards.md) |

## 4. Configurable, not fixed

| Setting | Who sets it | Default I propose | Why it should not be fixed |
|---|---|---|---|
| Difficulty | Player, before the round | Easy, as today | Children differ |
| Number ranges per level | Developer, in `DifficultyProfile.kt` | [DD-040 table](../decisions/DD-040-mdas-number-ranges.md#decision) | Playtesting may show a level is too hard or too easy |
| Starting lives | Developer, in `MdasConfig` | 5 | The screen reads it to draw hearts |
| Preferred distance from the head | Developer, in `AnswerPlacer` | 4 moves | May need tuning by feel |

## 5. Decisions I have made

| Decision | Reason | Easy to reverse? |
|---|---|---|
| *Claude's choice:* number ranges and wrong answers, [DD-040](../decisions/DD-040-mdas-number-ranges.md) | Sized for mental arithmetic while steering | Yes, one file |
| *Claude's choice:* apples never appear in the cell the head is about to enter, [DD-041](../decisions/DD-041-mdas-answer-placement.md) | Avoids losing a life unfairly | Yes |
| *Claude's choice:* separate MDAS state and engine, [DD-042](../decisions/DD-042-mdas-separate-engine.md) | Leaves Classic alone | Harder once M6 uses it |
| *Claude's choice:* the same question never appears twice in a row, but may return later | Stops confusing repeats without keeping a history | Yes |
| *Claude's choice:* filling the board does not end MDAS | The PRD says only wrong answers end the round | Yes |

## 6. Decisions that need business judgement (keep this short)

### D1. Are the number ranges right for each age group?

| Option | What it costs / means |
|---|---|
| A. Keep the DD-040 ranges | Easy to 20, Medium to 100, Hard to 144 with mostly two-operator questions |
| B. Make Medium gentler, for example sums to 50 | Less carrying for 8-year-olds, less practice for 9-year-olds |

**My recommendation:** A, because it is easy to change after Dev or a child plays it.

## 7. How we will know it works

- 20,000 generated questions per level all stay inside the limits, with one correct and two different wrong answers.
- The PRD examples give the right results: `5 + 3 × 2 = 11` and `18 ÷ 3 + 4 = 10`.
- The correct answer appears about equally often in each of the three option positions.
- Three valid apples appear even when the body covers the whole board.
- 20,000 simulated moves with a 400-cell snake keep every rule intact.
- All existing Classic tests still pass unchanged.

Passing these does not show that MDAS is fun or readable. That needs M6 and a real player.

## 8. Risks and what I do not know yet

- **The ranges are a judgement.** No child has tried them. Dev can check them when MDAS is playable in M6.
- **Long snakes may lag.** MDAS never ends from growth, so a good player can outgrow the board. The faster renderer is tied to Classic and test builds today. M6 must handle this.
- **A self-crossing snake may look wrong.** The route data supports it, and T-025 tests that. Nobody has looked at it on screen. Check it early in M6.
