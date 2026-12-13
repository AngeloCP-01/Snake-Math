# P-012 Vivo edge-wrap diagnostics — proposal

**Proposed by:** Codex for Dev's review · **Date:** 2026-12-02 · **Status:** agreed on 2026-12-02 by Dev

Dev asked to start the diagnostic build discussed after the second physical Vivo trace and answered “yes” to the explicit P-012 agreement question on 2026-12-02. [DD-023](../decisions/DD-023-vivo-wrap-comparison.md) records the agreed scope. Dev then separately approved [T-012](T-012-vivo-edge-wrap-diagnostics.md) on 2026-12-02 and selected `sol-high` inline execution in a new Session B. Planning model is `gpt-6.2-sol` with an unverified reasoning profile. Local Superpowers 7.0.1 brainstorming and writing-plans are readable.

## 1. Purpose, as I understand it

- **For whom:** Players on lower-end Android phones and Dev, who chose the Vivo Y04 as the primary performance target for this issue.
- **Problem:** Dev reports occasional lag near edges from around score 60. Straight wraps feel smoother, with freezes reported while turning near an active wrap at scores 80–110. With the three-cell start and +10 per apple, these scores correspond to approximately 9–14 cells. Two recordings confirm multi-frame stalls. They lack the game markers needed to associate them with specific moves.
- **Business value:** Build a reproducible test around a device the game is intended to support and collect evidence that can guide the smallest useful performance fix.
- **Sources:** Dev's Vivo Y04 Android 15 and 4GB report, the [T-011 APK handoff](../verification/T-011/retest.md), [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md), and the two local recordings below. Perfetto identifies the process as `com.acp.snakemath` and the device build as Vivo V2430 on Android 15. The exact installed APK bytes were not captured in these recordings.

| Recording | Observed app presentation | RenderThread observation |
| --- | --- | --- |
| [First Vivo trace](../trace/README.md#capture-20261202T205529) | A 1.68-second gap at about 108.47 seconds | A 1.61-second texture upload slice overlapped a 1.66-second main-thread wait |
| [Second Vivo trace](../trace/README.md#capture-20261202T210918) | Four gaps from 1.58 to 1.65 seconds at 32.24, 43.31, 77.86 and 80.79 seconds | Each overlapped a 1.49–1.60-second texture upload slice, spent almost entirely asleep on RenderThread |

Times above are relative to the first app frame. Analysis matched app frame tokens to SurfaceFlinger display frames using local Perfetto with full sorting. Both traces report some lost events. The matched stalls are evidence of a rendering wait, with exact texture source, GPU or driver cause, and wrap timing still unknown. The second trace's long uploads have different dimensions. The prepared head is 647×436, so the trace does not justify treating the head asset as the cause. See [Perfetto frame timeline](https://perfetto.dev/docs/data-sources/frametimeline) and [Skia texture upload tracing](https://skia.googlesource.com/skia/+/70e432e72745/src/gpu/ganesh/GrGpu.cpp).

## 2. Hypothesis

Rounded turns and wrapped copies may combine to increase draw work or trigger a render wait. The existing renderer creates a common route and submits clipped translated copies of the body, shadow and head. To separate those factors, record the actual move plan and commit alongside the renderer's wrap-copy count and correlate them with each frame. A logical crossing and a turned head while the body still spans a seam are distinct cases. Touch delivery alone does not establish either one. See [GameBoard](../../app/src/main/java/com/acp/snakemath/core/ui/drawing/GameBoard.kt) and [rendering architecture](../architecture.md#9-rendering-and-adaptive-layout).

The first diagnostic build should reproduce the real Classic drawing path on the Vivo. Fixed-length scripted play, where practical through the existing test seams, makes comparison faster and repeatable. Ordinary play with the same marker build remains valuable to confirm the report and check whether instrumentation changes the symptom.

## 3. Proposed first version (MVP)

| In | Why |
| --- | --- |
| Identified debug APK for ordinary Classic play with on-demand Android trace markers | Correlate length, selected and applied turns, head and tail crossings, and actual draw-copy count with frames |
| One Android instrumented fixture through the existing Classic owner/renderer path on a 12×16 board at 240ms | Compare the same snake length and avoid score growth, uncontrolled input and startup effects within measured windows. The controlled fixture uses the companion test APK through Studio or ADB. The diagnostic APK alone supports normal play |
| Four comparisons at 11 cells | Observe straight interior movement, an interior turn, a straight wrap and a turn while the snake spans an edge. Identifying cases from trace evidence keeps a composite case from being mislabeled by input alone |
| Vivo capture instructions, matched analysis and a scoped recommendation | Make the existing physical phone the primary host and retain usable evidence even if the freezes fail to reproduce |

| Out (later) | Why it can wait |
| --- | --- |
| Renderer/cache optimization or a change to the board, snake appearance, wrap rules, start length or timing | The diagnosis will determine the next candidate. Retain [DD-017](../decisions/DD-017-native-renderer-presentation-contract.md), [DD-019](../decisions/DD-019-classic-session-lifecycle-and-back.md) and [DD-021](../decisions/DD-021-three-cell-classic-start.md) |
| FPS overlay, preferences, extra UI, lower drawing quality, backend or dependency changes | Existing tracing can capture the frame delays and the proposed markers can label them |
| Samsung or Lenovo testing as a prerequisite, wider compatibility claims or publication | Dev chose the Vivo for now. Any later wider evidence earns its own scope |

## 4. Configurable, not fixed

| Setting | Who sets it | Default I propose | Why it should not be fixed |
| --- | --- | --- | --- |
| Host | Dev | Vivo Y04 / Android 15, using Studio System Trace | Dev supplies the physical device and chooses when to collect it |
| Route and length | Task implementer | 11 cells, each case repeats on a collision-free route with no apple collection during the measured window | The task will pin safe routes, direction, warmup and measured intervals for all four cases |
| Trace window and effort | Dev at review | 10–20 seconds after warmup, up to two captures per case plus one ordinary-play confirmation, and 90 active minutes for implementation, collection and analysis | Proposed new limits keep the work finite. The later task covers timeouts and separates device/setup waits. T-010 and T-011 remain closed |
| Marker detail | Task implementer | State transitions and a small draw/geometry scope, with counters on change where useful | Limit recording overhead and include initial state after tracing starts |

## 5. Decisions I have made

Dev agreed to these recommendations through P-012 and separately approved the concrete execution steps in T-012.

| Decision | Reason | Easy to reverse? |
| --- | --- | --- |
| Use the built-in `android.os.Trace` APIs behind debug-only, trace-enabled wiring | Integrates with the existing Studio capture. The Vivo supports trace counters and enable checks, both API 29+. Retain API 23 compatibility with guards and verify release exclusion | Remove the diagnostic wiring after the investigation |
| Measure actual displayed frame gaps and the associated app and RenderThread slices | This directly measures the reported freeze and distinguishes a busy thread from a wait. Preserve trace-health limitations | Yes |
| Keep a fixture and release-exclusion check in the task | Use the real movement/drawing path in repeatable cases and keep production delivery free of diagnostics | Yes |

Android requires synchronous trace begin/end pairs to balance on the same thread. The task will pin marker names, placement, API guards and evidence for release exclusion. See [Android trace API](https://developer.android.com/reference/android/os/Trace).

## 6. Decisions that need business judgement (keep this short)

### D1. How far should this work unit go?

| Option | What it costs / means |
| --- | --- |
| A — Marker build, matched Vivo cases and an analysis handoff | Establishes whether the pattern follows turns, wraps, their combination or another recorded event. Supports an evidence-based next fix |
| B — Marker build with manual play only | Gets APK feedback sooner. Score and movement vary between cases and make causality harder to assess |

**Selected:** A, agreed by Dev on 2026-12-02 with one ordinary-play confirmation on the Vivo if practical. Reuse the existing Android test runner for the controlled route because Dev captured both traces in Studio. The companion test APK can be installed and launched from the workstation for that run. Putting the fixture inside the app APK would require a separate debug launch path. A completed comparison can report insufficient evidence as its outcome. A renderer correction can be reviewed afterward if the results identify one.

A fresh read-only builder check requested `gpt-6.2-sol` at high reasoning. It identified the fixture launch method as the only consequential open detail. The test runner recommendation above was included in the agreed draft. The reviewer runtime and reasoning profile are independently unverified.

## 7. How we will know it works

- The debug APK has a recorded path, SHA-256 and source identity. It installs on the Vivo and emits markers in a fresh system trace. Record build identity, device/API, fixture route, actual length and trace health for every case.
- Identify straight interior, interior turn, straight wrap and turn while spanning an edge from the trace and fixture evidence. Distinguish selected turn from committed turn and head crossing from tail crossing. Report display-gap counts across cases at the same length, including gaps above 100ms and 500ms, and inspect the largest retained waits.
- Verify markers do not alter gameplay or visuals. Include appropriate build/JVM/lint checks, a native smoke check of the diagnostic path, and release exclusion. The later task will pin exact checks. If Vivo access is missing, delivery and physical attribution have separate statuses.
- Report what the comparison established, what the traces left unknown, and where to focus the next reviewed change. A debug trace on one device provides evidence about the observed hitch and leaves broader device acceptance open.

## 8. Risks and what I do not know yet

- **Instrumented recording overhead and trace loss.** Use short windows, verify app markers appear early, and record missing events or unusable captures. Compare cases with identical capture settings.
- **Fixed-length route might miss the live trigger.** The fixture can repeat qualifying movement windows within a trace. A long snake can leave only a short interior segment between edges. Classify each window using the measured turn, crossing and copy markers. Include one marked ordinary-play confirmation if the bounded matrix permits. Report case coverage and whether any freeze reproduced.
- **Upload wait may need lower-level evidence.** The app can label its draw work and planned moves. If no renderer path correlates consistently, report the limits of the device's trace data before proposing a fix.
- **Local evidence size.** The two user-supplied raw traces remain in `docs/trace` as local evidence. Keep originals and results distinct from closed T-010/T-011 records and identify any recorded APK explicitly.
