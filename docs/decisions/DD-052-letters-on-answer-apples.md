# DD-052 Letters on the answer apples, numbers in the question card

**Decided by:** Dev chose the letters. Claude chose the layout details, open to Dev's correction. · **Date:** 2026-12-23 · **Status:** replaced by [DD-055](DD-055-fruits-for-mdas-answers.md) on 2026-12-24
**Satisfies:** [T-027](../requirements/T-027-mdas-gameplay.md) · **Replaces:** the "Numbers" part of [DD-048](DD-048-mdas-board-drawing.md)

## Question

Can a player read a long answer inside a small apple while steering?

## Options considered

| Option | For | Against |
|---|---|---|
| Number on the apple, as in the mockup | The answer is where the snake goes | Three digits must shrink. More digits would not fit. |
| Letter on the apple, `A 12`, `B 34`, `C 123` in the question card | One large letter is always readable. Any number fits. | The player matches a letter to a number. The card needs one more row. |

## Decision

Letters. Dev, 2026-12-23: "i think its better to have a multiple choice like. a. 12 b.34 c. 123 , then just place the letter in the apple".

- The choices are one row under the question, always in the order A, B, C.
- The letter is the position of the value in `question.options`. The engine already shuffles that list, so no letter is right more often than another.
- All three apples look the same apart from the letter.
- The row has a fixed height, so the board never moves.
- TalkBack reads each letter with its number.

## Consequences

- The engine and its rules do not change. Numbers still go up to 144 ([DD-040](DD-040-mdas-number-ranges.md)), but the apple no longer limits them.
- The board gets a little smaller on short phones. The smallest allowed cell stays 18 dp.
- The mockup's numbered apples are out of date. The rest of its style still applies.
