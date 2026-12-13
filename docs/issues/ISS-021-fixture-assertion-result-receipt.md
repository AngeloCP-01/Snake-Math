# ISS-021 Ready-shape assertion can leave the fixture without a result receipt

**Found by:** T-013 final read-only reviewer · **Date:** 2026-12-05 · **Status:** open

## Symptom

The deliberate old-layout API 34 run reported the expected rear-cell
assertion in instrumentation. The collector could read readiness and
the instrument log. The run had no structured `result.json`.
[RED attempt](../verification/T-013/receipts/t013-api34-red/attempt.json)

## Cause

JUnit's `assertEquals` throws an `AssertionError` inside the launched
effect. The existing failure bridge catches `Exception`. The
assertion can therefore terminate instrumentation before the outer
test writes its result receipt.

## How to recognise it again

Look for `Ready fixture rear cells expected` or `Ready fixture head` in
the instrument log when a failed attempt reports `No final fixture receipt`.
[Instrument log](../verification/T-013/receipts/t013-api34-red/instrument.log)

## Fix or workaround

Use the instrument log for the failed ready-shape diagnostic. A future
fixture change can route that failure through the existing receipt bridge
and exercise the structured failure path. Both API 34 smoke cases and
all four Vivo captures wrote passing results for the tested companion.

## Related

- [T-013 task](../requirements/T-013-vivo-single-copy-comparison.md), [review](../verification/T-013/review.md)
