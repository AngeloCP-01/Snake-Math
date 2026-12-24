# ISS-013 Dense renderer exceeds emulator frame budget

**Found by:** Codex during T-008 profiling and fresh review · **Date:** 2026-11-29 · **Status:** open — measured and partly improved

## Symptom

The API36 Pixel Tablet debug emulator misses its approximately 16.7ms/60Hz display budget during inspection playback. The 385-visit repeated-route fixture is particularly expensive. These are local emulator/debug measurements, not release-device performance acceptance.

## Cause

Body work scales with required route length. Before tuning, each draw rebuilt the full rounded route and 29 two-sided paths, followed by local spots and complex GPU path rendering. Pose-lifetime interior section/path caching reduces per-frame construction while retaining all visit ordinals, 28 ribbons and .04-cell sampling. Geometry, clipping, shadows, spots and rendering still carry route-dependent cost; release/hardware allocation and GPU diagnosis remain unverified.

## How to recognise it again

Run `measure_frames.py <serial> tablet repeated` after warm-up, with other device playback stopped. Read the [performance evidence](../verification/T-008/performance/README.md), raw counters and recent-buffer analysis rather than judging only a still image. The fixture starts with 385 visits; playback uses the agreed slow 960ms interval so a finite script exceeds the measurement window.

## Fix or workaround

T-008 added tested pose-lifetime caching. In the recorded tablet samples, repeated-route median app drawing fell from 99.89ms to 30.19ms in the recent raw buffer; the platform's full-window median frame histogram fell from 350ms to 250ms. All 268 post-cache sampled window frames were still reported janky. Measurements are noisy and scoped; they do not establish release smoothness or production 240ms playback cost.

Continue profiling on supported physical/release builds before claiming the frame budget. Consider further reuse of fixed drawing work based on measured CPU/GPU/allocation evidence, preserving the visual contract and unbounded required MDAS route history. Do not reduce sampling or cap/reset the snake merely to conceal this case. Final phone measurements and exact receipts are indexed with T-008.

## Related

### T-009 production-240ms evidence (2026-11-30)

The [T-009 measurements](../verification/T-009/performance/README.md) add different workloads using the production owner/frame clock at 240ms: six-cell and half-board valid Classic routes. The API34 phone long window reports 71/71 janky frames; API36 tablet long reports 113/113. Their recent-buffer app-draw medians are 183.15ms and 106.22ms respectively. These noisy debug-emulator samples are not matched before/after comparisons to T-008’s 960ms repeated-route fixture, and do not attribute CPU/GPU/system causes.

Three complete opt-in measurement fixtures pass; phone-short collects a raw window but fails on the final null screenshot. Counter windows, bounded-buffer analysis, differing host/device spans and incomplete receipts are labeled separately. This issue remains open. Dev requested [P-010 draft](../requirements/P-010-classic-performance-and-anr-diagnosis.md) for bounded diagnosis; it does not authorize broad optimization or close performance acceptance.

- [T-008](../requirements/T-008-custom-snake-rendering.md), [worklog](../worklog/T-008-2026-11-29.md)
- [Verification](../verification/T-008/README.md), [DD-017](../decisions/DD-017-native-renderer-presentation-contract.md)

### T-010 current-source diagnosis (2026-11-30)

[Current phone evidence](../verification/T-010/README.md) uses unchanged published
app/APK bytes at 240ms, with streamed traces and fresh metadata. Short (6→9 cells)
reports 604/709 janky frames, long (96→99) 184/184; full-window p50 93/400ms.
RenderThread is the largest individual identified app CPU thread; its flush p50
39.826/150.573ms and main `postAndWait` p50 32.209/115.587ms support a dominant
render/presentation boundary. This does not isolate a safe Kotlin-symbol fix,
allocation or physical GPU cause. No app/historical harness correction was selected.
The bounded investigation is complete; this performance issue remains **open**.
See [findings/limits](../verification/T-010/findings.md) and
[worklog](../worklog/T-010-2026-11-30.md). No quality, timing, history or artwork
change was used to improve the result.

### Physical feedback and agreed next scope (2026-11-30)

Dev reports occasional lag, especially as the snake grows, after playing the supplied
APK on a **Vivo Y04, Android 15, 4GB RAM**. These device details and observations are
user-reported; the exact installed artifact, controlled timing and app-versus-device
cause are unverified. Dev plans to retest the resulting APK later on the Vivo and a
**Lenovo Y70**, whose Android/RAM and results are not yet reported.

Dev agreed [P-011](../requirements/P-011-targeted-renderer-performance.md), with
[DD-022](../decisions/DD-022-targeted-renderer-follow-up-boundary.md) bounding the
API34 emulator investigation and deferred physical retests. [T-011](../requirements/T-011-targeted-renderer-performance.md)
was separately approved by Dev on 2026-11-30 for `sol-high` inline execution in a new
Session B; no new measurement or fix is claimed. The
independently requested [three-cell start](../decisions/DD-021-three-cell-classic-start.md)
is a gameplay change and cannot close this long-snake performance issue.

### T-011 scoped result (2026-11-30)

[T-011 evidence](../verification/T-011/README.md) adds current API34/debug
six/96-cell frame baselines, with recent119-frame latency p50 53.026/333.187ms
and full-window jank485/1232 versus268/268. These are length comparisons, not
before/after improvement. Four attempts consumed: short1, long1, CPU1/2. Studio
native sampling/allocation control was unavailable; the API34 ART sampled fallback
produced an empty trace. Attribution is **inconclusive; zero renderer/historical
harness corrections retained**. No comparison is eligible without measured-window
growth endpoints, and no physical/release or method/GPU conclusion is claimed.

The independent three-cell production default passes94 JVM /90 API34 product
tests plus two expected opt-in assumptions; build/lint and19 collector tests
pass. [Identified APK/retest handoff](../verification/T-011/retest.md) is ready
for Dev's deferred Vivo/Lenovo tests. [Review](../verification/T-011/review.md)
and [worklog](../worklog/T-011-2026-11-30.md) retain exact limits and the minor
native-test coverage debt. This issue stays **open**. T-010/T-011 performance
matrices are closed; further attribution needs a reviewed new scope.

### T-012 diagnostic delivery and Vivo setup (2026-12-02)

The diagnostic APK and companion test APK passed build, release isolation
and API 34 marker-to-display checks. The Vivo V2430 on Android 15/API 35
accepted the replacement install with data retained. After Dev unlocked the
device, all four captures ran with the same configuration. Four straight-wrap
and four turn-at-wrap targets qualified. The longest gaps inside the targets
were 33.91 ms and 33.74 ms respectively, and their entry/exit gaps stayed below
100 ms. Both interior cases drew two copies, leaving the matched comparison
inconclusive. This issue stays open. [Findings](../verification/T-012/findings.md),
[interior fixture issue](ISS-020-vivo-interior-fixture-copy-count.md).

### T-013 paired Vivo controls (2026-12-05)

Four fresh Vivo captures qualified with four targets per case. Both interior
targets used one copy and both seam-spanning targets used two. The two UP
head crossings remained separate controls. No measured target or control
gap, including its entry and exit, exceeded 100 ms. The longest target
entry was 99.62 ms for the seam-spanning turn. These short scripted windows
leave the turn-plus-wrap stall hypothesis unsupported. The intermittent
ordinary-play stalls and dense-renderer performance issue remain open.
[Findings](../verification/T-013/findings.md),
[T-013 worklog](../worklog/T-013-2026-12-05.md)

### T-014 ordinary-play observation (2026-12-08)

Dev reported several lags before losing at score 330. Five display gaps of
1.58–2.00 seconds at lengths 15, 18 and 36 matched the RenderThread texture
upload signature. The longest gap occurred at 36 cells with six draw copies.
The 10–12-cell target band yielded 0.78 seconds of qualifying exposure. Three
of the five episodes occurred in chunks with zero reported systrace parse
errors. The source of the texture upload remains open.
[T-014 findings](../verification/T-014/findings.md#ordinary-vivo-play-through-score-330)

### T-014 controlled dense-route observation (2026-12-08 and 2026-12-12)

The 32-cell Vivo replay exercised 61 turns and 61 head-wrap commits across
both axes. Its 124.19 seconds in the stricter trace subset contained three
1.63–1.91 second gaps associated with texture-upload waits, all during
straight DOWN movement with four draw copies. The retained static-board
comparison eliminated capture-time static recordings, showed inconsistent
UI recording gains and had slower p99 display pacing in one pair. The
retained layer stays experimental. [T-014 findings](../verification/T-014/findings.md)

Across three qualified 32-cell reference runs, eight parse-clean gaps of
1.63–2.00 seconds matched the upload signature. Two flat-shading runs had
zero upload signatures across 319.90 seconds of parse-clean exposure, with
display-gap p95 near 33 ms versus 83 ms across the reference runs. The
restored reference reproduced the upload stalls. Flat shading still had a
1.73-second gap associated with a buffer swap. ISS-013 stays open for a
visually faithful fix, texture attribution and diagnosis of the swap wait.
[Shading comparison](../verification/T-014/findings.md#32-cell-shading-comparison-on-vivo),
[follow-up handoff](../verification/T-014/handoff.md)

### T-015 follow-up on the Vivo Y04 (2026-12-12)

Removing the silhouette clip in a single controlled probe lowered p95 frame gaps against
both matched references. The probe still had nine upload-associated freezes over 140.92
parse-clean seconds, versus two and six in the references. The visible-shading candidate
passed API 34 visual checks and reduced path submissions. A Vivo pixel-parity failure
blocked its timed replay and real-swipe comparisons. This issue remains open.
[T-015 findings](../verification/T-015/findings.md),
[Vivo parity issue](ISS-023-vivo-visible-shading-pixel-parity.md)

### T-016 diagnosis (2026-12-12)

The [Vivo comparison](../verification/T-016/findings.md) isolated the one-pixel effect of omitting the combined moving group on (0, −16). Restoring that submission twice per history recovered the reference each time. The rendering mechanism and dense-frame cost remain unresolved. T-016 measured no performance effect and did not reopen the T-015 timing gate.

### T-017 follow-up (2026-12-13)

The API 34 trace checks recorded actual shading savings and both wrap axes. The Vivo was unavailable. [T-017 findings](../verification/T-017/findings.md)

On [Samsung](../verification/T-017/samsung-findings.md), Dev noticed pronounced pauses during wraps at score 310 and slight pauses when avoiding wraps. Both recorded runs visibly paused. Of 33 real-play gaps above 100 ms, 29 occurred while an earlier crossing remained in the body, one at the head crossing, two on adjacent moves and one with incomplete history. Under two seconds of verified clear play at 19+ cells limits attribution. Compare matched interior and wrap routes through the tail clearing the border. Root cause remains unknown.

### T-018 matched replay investigation

[T-018](../requirements/T-018-classic-wrap-responsiveness.md) compares the same 32-cell course in the board interior and across either or both border axes. The [verification record](../verification/T-018/findings.md) tracks the fixture and diagnostic evidence. Samsung pacing and the cause of the pauses remain open.

Dev moved the physical diagnosis to the Vivo Y04 on 2026-12-15. Two Vivo setup attempts timed out before collection. Both starting APKs and settings were verified after restoration. The matched pacing comparison remains open. [Vivo findings](../verification/T-018/findings.md#vivo-y04-diagnosis-on-2026-12-15)

A fresh Vivo session completed all eight captures. Seven runs missed at least one coverage requirement, primarily trace exposure and matched lap positions. The two-axis whole-run p95 was about 83 ms in both passes, and the interior was about 50 ms. The difference remains unresolved under the matched comparison because the trace coverage differed. [Fresh Vivo findings](../verification/T-018/findings.md#fresh-vivo-diagnosis-on-2026-12-15)

### T-020 local Canvas mesh

The debug mesh reduced four-copy shading submissions from 224 paths to 4–6 triangle batches on both native-resolution emulators. Each profile met the interior stall-rate criterion in both repeats. Interior mesh p95 displayed gaps were 53.6–66.7 ms on Pixel 6 Pro API 34 and 47.1–49.8 ms on Pixel Tablet API 36. Neither emulator met the absolute display or tick targets, and some wrap traces lacked full presentation coverage. The timing issue remains open. [T-020 findings](../verification/T-020/findings.md)

### T-021 two-axis timing diagnosis (2026-12-19)

All four debug mesh attempts ran. [Packet loss](ISS-025-classic-phone-trace-packet-loss.md) disqualified phone repeat 1, leaving 576 of 768 transitions eligible. In phone repeat 2, publication to buffer handoff took more than half the wait on 54 of 192 slow moves. The corresponding tablet counts were 11 and 14. No stage reached the required 97 wins in any eligible repeat. The tablet result is mixed and phone repeatability remains unresolved.

Session A reproduced both report files byte for byte and independently checked the deadline, frame identity and timing votes. The evidence supports no common stage recommendation. The four-attempt allowance is exhausted and performance acceptance remains open. [DD-035](../decisions/DD-035-classic-wrap-timing.md) · [Findings](../verification/T-021/findings.md) · [Worklog](../worklog/T-021-2026-12-19.md)

### T-022 animated loads (2026-12-20)

On the tablet, the bounded mesh preserved the ten tested poses and reduced spot submissions from 192 to 49 and head submissions from four to two in the four-copy head-50 example. Both animated test loads were visible. [Missing opening markers](ISS-027-pacing-qualification-opening-markers.md) disqualified the only qualification. No timed runs were made. The 100× excess-time target, frame pacing, steering and the cost of adding 14 or 28 objects remain unmeasured. Final phone verification is incomplete. Keep this issue open and the reference renderer as default. [Findings](../verification/T-022/findings.md) · [Worklog](../worklog/T-022-2026-12-20.md)

### T-024 long-snake play (2026-12-23)

On the Pixel 6 Pro API 34 emulator, ordinary Classic in the debug and pacing builds now uses the mesh with only the visible body submitted for each wrapped copy. In the pacing build at 96 cells, the mean rate rose from 8.2 to 39.2 fps inside the board and from 0.55 to 36.9 fps while wrapping. No mesh run paused for more than 250 ms. Moves still reached only 87–92% of the 240 ms schedule at 32 cells and longer, so the timing issue remains open. Release still uses the current renderer. Phones and the tablet were not measured. [Results](../verification/T-024/README.md) · [Worklog](../worklog/T-024-2026-12-23.md)

### T-028 move timing (2026-12-24)

The game loop wakes about 44 ms late per move in the emulator, at 3 cells as much as at 96. Short delays no longer add up, so the snake now makes 93% of its moves instead of 84%. About one move in six is still over 60 ms late. Why the loop wakes late is unknown. The T-021 and T-022 reports read `interval.startedAtMillis` as the commit time, so do not use them on newer builds. [Evidence](../verification/T-028/README.md) · [DD-049](../decisions/DD-049-absorb-short-move-delays.md)
