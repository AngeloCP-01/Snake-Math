# ISS-016 API34 phone stalls during publication tests

**Found by:** Codex during authorized T-009 publication verification · **Date:** 2026-11-30 · **Status:** open

## Symptom

The fresh complete API34 phone run begins with 89 native cases, then stops making observable progress in `SnakeMathNavigationTest.settingsOpensSettingsAndSystemBackReturnsHome`. TestRunner last reports the start at device-local 09:44:56; its current UTP log remains zero bytes while the preceding test log is populated. At least two separate 10-second `adb shell echo publication-probe` attempts time out, although `adb get-state` returns `device`. Auxiliary logcat reads also stop completing.

The first full Gradle run stalled, then failed when Dev's restart disconnected the device and cleanup could not find it. It is not a passing suite. No new app ANR stack or root cause has been captured, and this is not proof that the earlier focus ANR recurred. The previous focused 21-case native suite and final 92-case JVM suite passed; they do not replace the complete-suite gate.

## Cause

Unknown. The available evidence does not distinguish an app, Android system, emulator, transport or host failure. Do not infer the cause from the ADB connection indicator, prior performance measurements or a later successful rerun.

## How to recognise it again

Check the [complete-run log](../verification/T-009/publication/final-phone-connected.log), [saved UTP file status](../verification/T-009/publication/stalled-phone/file-status.json), the empty current settings-test log and the preceding populated log in that folder. The shell probe output files are empty because their clients timed out; timeout observations are recorded in the publication index/tool results, not fabricated as device output.

## Fix or workaround

Retain the first run and diagnostics. Restart the phone only through Android Studio under AGENTS.md's emulator workflow, then confirm Running Devices visibility. Codex has no Studio UI control tool, so Dev was asked to perform that action. Only the short diagnostic probes and attempts to stop auxiliary read-only log readers were used; the test runner and emulator were not deliberately stopped by Codex.

Dev subsequently reported the requested restart on 2026-11-30. The phone returned the expected shell probe, boot-complete `1` and API34; only that phone was connected. The separately named [fresh attempt](../verification/T-009/publication/phone-after-restart.log) **passes 87 product tests plus 2 expected opt-in assumptions**, with Gradle/UTP exit 0 against fingerprint-unchanged source/APKs; [restart receipt](../verification/T-009/publication/restart-confirmation.json), [counts](../verification/T-009/publication/native-counts.json). This satisfies that attempt's product regression gate but does not resolve this stall or the earlier ANR/performance issues. The original interrupted/failed receipt remains preserved.

## Related

- [T-009](../requirements/T-009-playable-classic-gameplay.md), [publication index](../verification/T-009/publication/README.md), [worklog](../worklog/T-009-2026-11-29.md).
- [ISS-015 focus timeouts](ISS-015-classic-tablet-focus-anr.md) and [ISS-013 frame cost](ISS-013-renderer-dense-frame-cost.md) remain separate; no shared cause is established.

### T-010 later evidence (2026-11-30)

The required API34 phone passed initial state/shell/boot/API probes, and Dev
confirmed Running Devices visibility. All eight sequential diagnostic attempts
had healthy before/after checks; the final full phone product suite passed 87
product tests plus two expected opt-in assumptions in 351.891s, with no emulator
or ADB-server restart. No transport failure was reproduced or explained.
T-010's render-boundary finding does not connect this stall to drawing or the
focus ANR. This issue remains **open**, with its original failed publication
receipt preserved. [T-010 result](../verification/T-010/README.md),
[findings](../verification/T-010/findings.md), [worklog](../worklog/T-010-2026-11-30.md).
