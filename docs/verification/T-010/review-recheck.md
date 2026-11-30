# T-010 corrected-result re-review

2026-11-30. Dev requested returning to the original T-010 review after the
separate physical-device APK build. Reviewed the current uncommitted files,
including the [previous findings](review-follow-up.md) and
[authorized corrections](review-fixes/README.md), against approved T-010/P-010/DD-020.
Baseline/HEAD remains `da46b2b17e457b8176c36effea35a84ade659570`.

## Standards

Atomic ledger preservation and wrong-length readiness fixes remain resolved;
one playback profile replaces the duplicated rules. Re-review found a regression
in the new Home guard: unconfirmed arrival skipped independently available frame
counters. This was corrected inline: collect bounded context/counters/trace, then
retain the unknown-Home stop. The new regression went assertion RED→GREEN.

**Final standards recheck: no remaining actionable findings in scope.**

## Spec

Counter-section/histogram validation, numeric trace-loss/event coverage and the
historical Home-reporting qualification remain resolved. Re-review identified
the skipped-counter path above and a stale-XML hazard in Home confirmation.
Each UI probe now uses a unique output path and requires its matching dump
acknowledgment before reading; no new hierarchy means Home cannot be confirmed.
Both issues have assertion RED→GREEN tests and were rechecked by the spec reviewer.

**Final spec recheck: no remaining findings in scope.**

## Verification and limits

- Fresh parent offline suite: **38 tests pass**, 0.763s;
  [retained output](review-fixes/ui-freshness-green.log). The spec rechecker also
  independently reported all 38 passing.
- [Latest artifact replay](review-fixes/validation.json): **1,338 originals unchanged**,
  **eight attempts**, **six traces**. Both current playback windows remain valid
  with identical prior thread metrics. Both historical Home arrivals remain unknown.
- Parent also reverified all **13 lossless archives**, including decompressed hashes
  and byte counts, before these collector-only corrections. Original archive bytes
  remain covered by the preservation manifest.
- Saved phone results remain **87 product passes + two expected assumptions**;
  the **92 JVM results were reused**, not newly executed. Build/lint/native receipts
  are historical evidence. No application/toolchain change or new device test is
  part of this re-review. The later requested debug APK build is a separate action,
  not physical performance/install acceptance or a reopening of T-010's matrix.
- The pasted Session B handoff's **22 tests** predates the follow-up corrections;
  **38** is the current collector count. The original **29.15 active minutes** is
  that session's recorded charge, not total effort including later review/fixes.

The two fresh review contexts requested `gpt-6.2-sol`/high; independently verified
execution identities are unavailable. Parent runtime ID/profile remains unknown.
Corrections were inline under the existing user authorization to fix findings.
No additional distinct main conversation is inferred from this continuing stage;
whole-unit session/time totals remain qualified in the worklog.

ANR/stall causes remain unknown. Product acceptance, API23/physical/release/tablet
gaps and deferred M4.6 remain unchanged. No commit, push or merge was authorized
or performed. Standards: **0 outstanding**. Spec: **0 outstanding**.
