# DD-055 A different fruit for each MDAS answer

**Decided by:** Dev chose the fruits. Claude drew them and chose the details below, open to Dev's correction. · **Date:** 2026-12-24 · **Status:** accepted
**Satisfies:** [T-032](../requirements/T-032-mdas-answer-fruits.md) · **Replaces:** [DD-052](DD-052-letters-on-answer-apples.md)

## Question

How does a player match an answer in the question card to the thing on the board?

## Options considered

| Option | For | Against |
|---|---|---|
| Letters A, B, C on three equal apples (DD-052) | Very clear for readers | Small text on a moving game. Less fun for young children. |
| Three different fruits, fruit icon then number in the card | No reading needed. Easy to spot from the side of the eye. | The fruits must differ in more than colour. |

## Decision

Fruits. Dev, 2026-12-24: "i think its better to ahve a dioffernt fruits instead, like orange,guava and apple [...] instead off letter fruit icon then number".

- The order in the card is always orange, guava, apple.
- The fruit is the position of the value in `question.options`. The engine already shuffles that list, so no fruit is right more often than another.
- The guava is cut in half, with pink flesh and seeds. A whole green guava would disappear on the green board.
- The fruits differ in shape, leaves and brightness, not only in colour. See the [picture with a colour-blind view](../design-system/modes-redesign/fruits.png).
- They are drawn in code from simple shapes, like the apple. No image files.
- TalkBack reads the fruit's name with its number: "orange, 11".

## Consequences

- The engine and its rules do not change.
- Classic keeps its apple exactly as it is.
