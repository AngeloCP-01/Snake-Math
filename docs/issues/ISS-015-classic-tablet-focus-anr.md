# ISS-015 Emulator focus timeouts during Classic verification

**Found by:** Codex during T-009 verification · **Date:** 2026-11-29 · **Status:** open

## Symptom

The API36 Pixel Tablet displayed “Snake & Math isn't responding” during saved-task/results verification. A corrected focused process attempt subsequently failed waiting for Home's PLAY while that dialog remained. The later isolated results case passes, completing all four saved-task cases; that does not resolve this issue. On 2026-11-30 an API34 phone frame-measurement attempt also ended with an Android focus timeout, waiting 5034ms for `FocusEvent(hasFocus=false)`.

## Cause

Unknown. Android reports `Input dispatching timed out`, waiting 6584ms for `FocusEvent(hasFocus=true)` in MainActivity, PID 23706. The captured main-thread stack is in `android.os.MessageQueue.decAndTraceMessageCount/nextLegacy`, not a game/renderer routine. The system report records load 20.79/8.88/3.94, CPU pressure and substantial kernel/system activity. These observations do not prove host load, Android, drawing or application code caused the timeout. Device clock timestamps are retained as reported rather than equated to the host clock.

The phone event is retained in [last ANR](../verification/T-009/diagnostics/phone-measurement-lastanr.txt), [DropBox](../verification/T-009/diagnostics/phone-measurement-dropbox.txt), [lossless archived logcat](../verification/T-009/diagnostics/phone-measurement-logcat.txt.gz) and [failed measurement](../verification/T-009/measure-phone-short-current.log). An earlier direct diagnostic playback completed 183 logical commits in about 68 seconds, with a successful opt-in test receipt; that run had no controlled warm-up/reset window and is not substituted for a valid performance sample. Similar focus symptoms across devices do not establish a common cause.

## How to recognise it again

The matching ActivityManager error ID is `93c9ec4a-6a9b-463d-b2f2-b83d07ce743f`; the device's report says Nov 29 16:36:23. See the [last-ANR report](../verification/T-009/diagnostics/tablet-last-anr.txt), [DropBox trace](../verification/T-009/diagnostics/tablet-anr-dropbox.txt), [logcat](../verification/T-009/diagnostics/tablet-anr-logcat.txt) and [actual screenshot](../verification/T-009/diagnostics/tablet-anr.png).

## Fix or workaround

Preserve the failed receipts. Stop the affected app after collecting diagnostics, then repeat the focused check with other app playback/testing stopped. This is a reproducibility investigation, not an automatic retry that converts the first result to a pass. Do not change game rules, visuals or clocks without evidence identifying a product defect. Launch/restart any emulator through Studio if needed; an app force-stop does not establish saved-task restoration.

## Related

- [T-009](../requirements/T-009-playable-classic-gameplay.md), [worklog](../worklog/T-009-2026-11-29.md).
- [Corrected process attempt](../verification/T-009/process-restart-results-corrected.log), [final four saved-task receipts](../verification/T-009/process-restart-tablet/receipts.json).
- [ISS-013](ISS-013-renderer-dense-frame-cost.md) and [ISS-014](ISS-014-renderer-black-capture-after-interruption.md) remain separate; no common cause is established.

### T-010 bounded non-reproduction (2026-11-30)

On the initially healthy, Dev-confirmed Studio API34 phone, two ordinary
launch/Classic/start/Pause/Resume journeys issued their final Home taps, but
Home arrival remains unverified: both retained Home captures show PAUSED and
no destination-specific post-tap check was collected. Two isolated
`actualBackgroundFreezesNonzeroPhaseUntilExplicitResume` tests passed. Second
transition attempts use streamed traces with no recorded buffer/kernel loss;
the first ring-buffer traces retain explicit loss. All health checks passed and
the final last-ANR dump says none since boot. The full phone product suite later
passed 87 product tests plus two expected opt-in assumptions. This is
**non-reproduction**, not a cause or resolution; no tablet was available and no
shared cause with frame cost/transport stalls was established. Status remains
**open**. [T-010 findings](../verification/T-010/findings.md),
[receipts](../verification/T-010/README.md), [worklog](../worklog/T-010-2026-11-30.md).
