# ISS-009 Native capture occasionally loses its expected screen

**Found by:** Codex during T-006 verification · **Date:** 2026-11-28 · **Status:** open

## Symptom

Two capture-helper attempts timed out waiting for Medium guidance after a Hard capture.
Their last hierarchy showed Modes or Home instead of the expected Difficulty content.
The completed capture attempts and isolated selections subsequently passed; no app-code
correction is claimed for this interruption.

## Cause

Unknown. No matching app crash/process death or enabled accessibility service explained
the interruption in the inspected device logs. Hardware input tracing was added only
for the successful resumed run, so it does not establish what happened in the earlier attempts.

## How to recognise it again

`Content not ready: Ages 8–9 · Addition, subtraction, multiplication and exact division`;
[first attempt](../verification/T-006/captures.log), [second attempt](../verification/T-006/captures-final.log),
[reference diagnostic](../verification/T-006/capture-medium-diagnostic.xml),
[compact diagnostic](../verification/T-006/compact-medium-diagnostic.xml).

## Fix or workaround

Keep the emulator untouched while automation runs. The helper now logs tap coordinates
and supports selected `--profile` batches, preserves completed profile metadata, and
records settings before/after restoration. The reference profile and all three 200%
profiles completed, producing 24 PNGs. Separate real Hard→Medium selection traces passed
at default and compact/200% settings; the complete 52-test native suite also passed.
Investigate a recurrence with input/window/navigation evidence before attributing it to
app behavior or changing navigation. This is an unresolved automation/environment symptom,
not a confirmed production navigation defect.

## Related

- [T-006 verification](../verification/T-006/README.md), [successful resume](../verification/T-006/captures-resume.log)
- [Compact selection trace](../verification/T-006/medium-trace.log)
- [T-006 worklog](../worklog/T-006-2026-11-28.md)
