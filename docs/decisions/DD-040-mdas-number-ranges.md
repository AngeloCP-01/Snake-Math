# DD-040 Number ranges and wrong answers for each MDAS level

**Decided by:** Claude under Dev's advance approval, pending Dev's review · **Date:** 2026-12-23 · **Status:** accepted
**Satisfies:** [P-025](../requirements/P-025-mdas-engine.md) and [T-025](../requirements/T-025-mdas-engine.md)

## Question

[PRD Section 2.2](../snake-math-prd.md#22-mathematical-question-generation) fixes the operators for each level but leaves the numbers open. How large can they get, and what makes a good wrong answer?

## Options considered

| Option | For | Against |
|---|---|---|
| Build each question from ranges that always work | Every draw is valid. Limits are easy to read and change. | Each question shape needs its own small recipe. |
| Draw random numbers and retry until the result fits | Less code. | Can loop for a long time and skews which questions appear. |
| Wrong answers at a random distance of 1 to 9, as in the browser | Already tried. | Can be negative, and ignores real mistakes. |
| Wrong answers from likely mistakes, then near misses | Teaches the order of operations. | A little more logic. |

## Decision

Build every question from ranges that always work.

| Level | `+` | `−` | `×` | `÷` | Largest number shown |
|---|---|---|---|---|---:|
| Easy | 1–10 plus 1–10 | take away 1–10, leaving 1–10 | none | none | 20 |
| Medium | 10–50 plus 10–50 | take away 10–50, leaving 1–50 | 2–10 by 2–10 | divide by 2–10, giving 2–10 | 100 |
| Hard, one operator (25%) | as Medium | as Medium | 2–12 by 2–12 | divide by 2–12, giving 2–12 | 144 |
| Hard, two operators (75%) | add or take away 1–19 | same | 2–9 by 2–9 | divide by 2–9, giving 2–9 | 100 in the question and correct answer |

- Hard uses 11 two-operator shapes, equally likely. Eight mix `×` or `÷` with `+` or `−`. Three test left to right: `a − b + c`, `a − b − c` and `a ÷ b × c`.
- Correct answers are at least 1. No step in a question is negative or fractional.
- Wrong answers are whole numbers from 0 to the level's largest number.
- For a two-operator question, the first wrong answer is the result of doing the operators in the wrong order, when that number is valid. `5 + 3 × 2` offers 16.
- The remaining wrong answers are near misses, chosen at random:
  - 1, 2 or 3 away from the answer, for every question.
  - 10 away, for a single `+` or `−` with an answer above 20.
  - One table row away, for a single `×`. `6 × 4` can offer 18, 20, 28 or 30.
- The same question never appears twice in a row. If ten draws all repeat it, accept the repeat so the game cannot hang. That does not happen with normal randomness.

All level limits live in `core/math/DifficultyProfile.kt`.

## Why

A child reads and solves while steering, so the numbers stay small enough for mental arithmetic. Easy stays within 20 and Medium within 100 and the 10 times table. Hard is mainly about order of operations, so its mixed questions use smaller numbers than its single ones. Every label is at most three digits, which fits the apple.

An offline enumeration of every possible question on 2026-12-23 confirmed the limits and found at least three possible near misses in every case.

## Consequences

Changing a level means editing one file and the matching test limits. The two-operator shapes assume factors of at least 2 and small numbers starting at 1. A new shape needs its own recipe and test.
