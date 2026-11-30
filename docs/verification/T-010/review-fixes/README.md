# T-010 subsequent review corrections

2026-11-30. Dev requested “can you fix the findings here” after the
[two-axis review](../review-follow-up.md). All five medium findings and the low
profile-duplication heuristic are resolved in the new diagnostic collector and
current reports. No application/historical helper change, new device attempt,
matrix reopening, commit, push or merge occurred.

## Corrections and regressions

| Finding | Correction | Failing regression → passing suite |
|---|---|---|
| S1 — ledger integrity | Complete a temporary sibling write, close it, then replace the destination. Failed writes/replacements keep the last valid JSON; failed finalization retains the reserved attempt. Handled failures remove temporary files. No power-loss-durability claim. | [RED](ledger-red.log), 3 failures → [GREEN](ledger-green.log), 25 tests |
| S2 — readiness / low duplication heuristic | One `playback_profile` supplies columns/rows/tick/initial length. Wrong length or explicit failure cannot classify ready; missing length remains unknown. | [RED](readiness-red.log), 5 failures → [GREEN](readiness-green.log), 27 tests |
| C2 — counters | Select one matching app/PID section; unique histogram buckets must sum to its frame count. Never borrow another process's fields. | [RED](counters-red.log), 6 failures → [GREEN](counters-green.log), 29 tests |
| C3 — trace validity | Numeric loss observations are required. Null/string/bool/empty/malformed values remain unknown; known positive loss stays explicit. App scheduler/graphics event coverage is separate from loss. Missing categories/events cannot produce a valid trace status. | [RED](trace-red.log), 14 failures → [GREEN](trace-green.log), 32 tests |
| C1 — Home reporting | README/findings/worklog/task/ISS-015 qualify both historical Home arrivals as unknown. The collector records the tap separately and requires a fresh UI dump containing PLAY and Settings within 30s before confirming Home; each dump/read uses the remaining deadline. Screenshot bytes remain independent. | [RED](home-red.log), 3 failures → [GREEN](home-green.log), 35 tests |

RED counts include table-driven subtest failures. All RED receipts above are
assertion failures. Destination confirmation is tested offline with controlled
UI input, including a PAUSED overlay remaining after the Home tap until the
deadline. This does not establish a new native Home transition. The historical
captures cannot be repaired into evidence of a destination.

## Re-review and additional regressions

Dev returned to the original T-010 review after requesting a physical-device APK
as a separate action. The standards/spec re-review found two further C1 guard
issues, now resolved inline under the existing correction authorization:

- Unconfirmed Home arrival stopped the journey before independent frame counters
  were captured. The collector now retains post-tap context, counters and trace
  within the existing attempt deadline, then reports the Home uncertainty.
  [RED](home-counters-red.log), one assertion failure →
  [GREEN](home-counters-green.log), 36 tests.
- A zero-status dump could leave old Home XML at the reused path. Every UI probe
  now uses a new UUID path and requires the matching dump acknowledgment before
  reading it. Missing output cannot confirm Home from a previous hierarchy.
  [RED](ui-freshness-red.log), two assertion failures →
  [GREEN](ui-freshness-green.log), **38 tests**.

Both review axes rechecked these changes and report no remaining findings in
scope. [Re-review record](../review-recheck.md). The original eight-attempt matrix
and historical Home uncertainty are unchanged.

## Archived evidence validation

[Latest interpretation](validation.json) uses retained artifacts;
[original hashes](original-hashes.json) were recorded before these corrections.

- **1,338 original artifacts** match their pre-correction SHA-256 values,
  including attempt/effort ledgers, raw command results, receipts, captures,
  archived traces, previous analyses and supplemental statuses.
- **Eight attempts** remain closed, with no new attempt or run ID.
- Both controlled attempt-2 playback windows retain complete valid counters,
  correct profiles/freshness and observed scheduler/graphics coverage. Their
  independent classifications are complete; task completion is a separate result.
- **Six traces** are reanalyzed from archived JSON. Prior thread metrics/loss
  observations are unchanged; new coverage fields supply the missing distinction.
- Both ordinary-journey captures are valid PNGs, while **Home arrival is unknown**.
  Interpretations are supplemental; original receipt classifications are preserved.
  The rendering finding remains supported and ANR/stall causes stay unknown.

The first validator assumed every original receipt had the later `captures`
array. Its assertion failure is retained in
[validation-initial-failure.log](validation-initial-failure.log). It now reconstructs
early capture entries from original screenshot command results and validates
their bytes. No receipt or PNG check was weakened and no device attempt was made.

From the repository root, using the existing interpreter:

```powershell
$PythonPath = 'C:/Users/ThinkPad/.pyenv/pyenv-win/versions/3.12.7/python.exe'
& $PythonPath -B -m unittest discover -s docs/verification/T-010 -p test_collect.py -v
& $PythonPath -B docs/verification/T-010/review-fixes/validate.py
```

Latest unit execution: [38-test output](ui-freshness-green.log). The earlier
[35-test output](final-check/unit/stderr) is retained as a historical receipt.
The original [artifact replay output](final-check/artifacts/stdout) and adjacent
command metadata are retained; `validation.json` contains the latest replay.
Android build/native suites were not repeated for these collector changes;
application/toolchain source has no diff from HEAD. The [generated-output snapshot](final-check/provenance.json)
recorded a missing default APK and differing generated hashes at the end of the
first corrections, before Dev's separate request to build a physical-device APK.
Those earlier outputs were preserved, and the later APK build does not change
T-010's historical installed-artifact acceptance.
Prior native/build/lint results remain historical, including explicitly reused
JVM results and existing acceptance gaps; no current-APK compatibility is claimed.

## Provenance and remaining limits

Fixes were inline in the continuing planning/publication conversation using local
receiving-code-review, TDD, systematic-debugging and verification skills.
Requested main profile remains `sol-high`; actual runtime ID/profile is unknown.
The initial two-axis review and later re-review each used two read-only contexts
requesting `gpt-6.2-sol`/high, execution independently unverified. Corrections
remained inline; no delegated implementer was dispatched.

Total sessions remain unknown, known minimum three; this continuing stage is
not a fourth session. Subsequent review/correction active time and whole-unit
corrections/rework/waits remain unknown. The 29.15-minute Session B ledger is
unchanged and is not a whole-unit effort total. These offline fixes do not approve
additional investigation or an app fix; original product acceptance stays partial.
