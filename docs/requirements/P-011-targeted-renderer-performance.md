# P-011 Targeted renderer performance follow-up — proposal

**Proposed by:** Codex for Dev's review · **Date:** 2026-11-30 · **Status:** agreed on 2026-11-30 by Dev

Session A, requested by Dev: “lets start the prposal for then next task P011”. Dev answered “yes” to the explicit agreement question for revised P-011: three-cell Classic starts, targeted emulator profiling with at most one supported optimization, fresh 120-minute/four-case limits, and an updated APK for later retests on both phones. [DD-021](../decisions/DD-021-three-cell-classic-start.md) records the initial-length change; [DD-022](../decisions/DD-022-targeted-renderer-follow-up-boundary.md) records the investigation/delivery boundary. After reviewing drafted [T-011](T-011-targeted-renderer-performance.md), Dev separately answered “yes” to its approval/execution question on 2026-11-30, selecting `sol-high` inline in a new Session B. Implementation has not occurred in this Session A.

**Dev's review input, 2026-11-30:** Dev installed and tried the supplied APK on a **Vivo Y04, Android 15, 4GB RAM**, described by Dev as a low-end phone, noticing occasional lag especially as the snake becomes longer. Exact installed artifact and profiling access remain unverified. Dev plans to try a **Lenovo Y70**, described by Dev as a mid-range phone; its Android version/RAM and any test result are not yet reported. These device details and tier descriptions are user-reported, not independently verified specifications. Dev does not claim an app-versus-device cause. This is reported player experience, not a controlled physical-device measurement. Dev requested documenting it, focusing on P-011 now and retesting the resulting APK on both phones afterward. Physical retesting/profiling is therefore not a prerequisite for the agreed emulator investigation. Dev also explicitly requested reducing the initial snake from six cells to three: one head, one body cell and one tail. These choices are included in the subsequently agreed proposal; the implementation task was subsequently separately approved; execution remains a new Session B.

Planning requests `sol-high`; the current main runtime ID/profile mapping is unexposed and remains unverified. Local Superpowers 7.0.1 brainstorming and its Codex supporting reference were read; writing-plans is present locally for use after proposal agreement. This draft uses the repository proposal template and Session A workflow.

**Builder check, 2026-11-30:** A fresh read-only Android-renderer reviewer requested `gpt-6.2-sol`/high; independently confirmed execution identity was unexposed. It read this revised proposal and reported “nothing important left beyond D1/D3 proposal agreement”. Exact thresholds/workloads/probes and bounded functional/visual checks remain explicitly assigned to later task planning; both profiles retain three-cell checks without implying closure of inherited tablet/device acceptance. This check does not constitute Dev's agreement or authorize task drafting/implementation.

## 1. Purpose, as I understand it

- **For whom:** Players of Snake & Math and Dev, who needs a maintainable renderer that preserves the approved snake as it grows.
- **Problem:** Classic gameplay is implemented, but long-snake debug-emulator playback remains expensive and Dev now reports occasional length-related lag on a physical phone. T-010 narrowed the observed emulator bottleneck to rendering/presentation without identifying a safe correction. Dev also prefers a shorter three-cell starting snake. Repeating the same broad investigation would add cost without necessarily answering which drawing work should change.
- **Business value:** Reduce the risk of building further gameplay on an expensive renderer, while keeping optimization effort finite and avoiding changes to the approved appearance or rules. No revenue claim is assumed for this personal app.
- **Source of this understanding:** Dev's request and the [tracker's next work unit](../task-tracker.md#next-work-unit--renderer-performance-follow-up); [T-010 findings](../verification/T-010/findings.md), [worklog](../worklog/T-010-2026-11-30.md), [latest review](../verification/T-010/review-recheck.md); open [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md).

## 2. Hypothesis

More precise evidence about geometry construction, fixed-path drawing and texture/upload work may identify one bounded reuse optimization that reduces long-snake rendering cost without changing visible output. T-010's valid phone windows observed RenderThread flush p50 of 39.826ms short versus 150.573ms long, with main-thread waiting at 32.209ms versus 115.587ms. These are overlapping trace slices on a debug emulator, not a physical GPU profile or proof of a particular faulty method.

The current source already prepares the feathered atlas head outside drawing and caches interior body sections/ribbons for a pose. `GameBoard` still builds interpolated geometry during drawing, and `SnakeDrawing` draws the fixed ribbons, moving ends, clipped spots and translated wrap copies. Therefore “cache the head” or “cache geometry” alone is not a sufficient diagnosis. Candidate work must establish what is already reused, what is rebuilt or resubmitted, and which cost a proposed change actually removes. CPU/allocation results may explain app-side work without explaining RenderThread/native/emulator cost; unavailable attribution must remain unknown.

**Agreed starting-length change:** Current [ClassicConfig defaults](../../app/src/main/java/com/acp/snakemath/core/model/ClassicConfig.kt) still create six ordered cells for both phone and tablet. In player terms, that is a head, four intervening body cells and a tail; the renderer draws a continuous body rather than separate body sprites. Dev agreed to three total cells for fresh Classic entry and Restart/Retry on both profiles, retaining the current head position, right-facing READY state and all growth rules. This is Dev's gameplay preference, not an optimization claim: a shorter start does not resolve long-snake lag. MDAS implementation remains outside scope. DD-021 supersedes only DD-019's six-cell start clause; the PRD/handoff carry the new requirement while historical evidence is retained. T-011 is separately approved; implementation awaits its new Session B.

### Approaches for review

| Approach | Benefit | Trade-off |
|---|---|---|
| A — Targeted attribution, then at most one evidenced renderer correction | Connects a specific change to matched measurements and visual guards | May finish with a finding or explicit inconclusive report rather than a shipped optimization |
| B — Targeted attribution only; implementation is a later work unit | Produces a narrower investigation and lets Dev review a precise candidate first | Requires another proposal/task cycle even if a small safe improvement becomes clear |
| C — Obtain physical-device/profileable-build corroboration before further optimization | Tests how strongly the emulator symptom represents player hardware | Depends on available hardware/build access and does not itself identify the expensive drawing operation |

**Selected approach:** A, agreed by Dev on 2026-11-30, with the existing API34 phone emulator/debug workflow as the sole primary measurement host/build. This follows Dev's direction to focus on P-011 and defer both physical-phone retests until afterward. C remains an alternative considered, not a required preliminary step or an implicit second measurement matrix. Broad rewrites and quality reductions remain outside this work unit.

## 3. Proposed first version (MVP)

| In | Why |
|---|---|
| Audit the current geometry/path/head preparation and cache lifetimes against T-010's finding | Avoid proposing reuse that already exists |
| Select one usable host/build and establish fresh controlled short/long production-240ms measurements | Historical samples orient the investigation but do not replace a matched baseline |
| Targeted CPU sampling and, where available, a separate bounded allocation capture | Distinguish geometry/allocation work from drawing submission; profiler settings and overhead remain explicit |
| Inspect fixed-ribbon, moving-end, clipping/spot and wrap-copy work where evidence leads | Keep the investigation within the existing Canvas renderer |
| At most one focused renderer correction, with meaningful visual/geometry regression guards and matched before/after results | Make the optimization reviewable and test preservation of approved output |
| Three-cell fresh Classic starts and Restart/Retry, on phone and tablet, with short-snake visual/behavior checks | Dev explicitly requested one head, one body cell and one tail; this is separate from the optional renderer correction |
| A finding/no-finding report, evidence ledger, exact limitations and next recommendation | Make a bounded investigation useful even if no safe fix fits |
| Build and identify the updated debug APK, with a brief two-phone retest handoff | Let Dev retest the Vivo Y04 and Lenovo Y70 afterward using the same identified artifact |

| Out (later) | Why it can wait |
|---|---|
| Renewed focus-ANR, ADB-stall or historical Home-arrival investigation | ISS-015/016 remain separate; T-010's attempt matrix is closed |
| New backend, renderer rewrite, new runtime artwork, toolchain migration or benchmark module | Exceeds a focused correction in the agreed stack |
| Fewer ribbons, coarser sampling, capped/cleared history, a growth/length cap or slower movement | Would change approved quality or gameplay to conceal cost; the explicitly requested three-cell start is the sole initial-length change |
| DataStore/M4.6, MDAS engine/UI and other roadmap features | Independent work |
| Full compatibility matrix or release-readiness claim | API23/tablet/physical/release and inherited acceptance require their own actual evidence |
| Requiring both physical phones for this investigation, or profiling/comparing them now | Dev explicitly deferred those retests until after P-011's resulting APK; their later feedback remains separate evidence |

## 4. Configurable, not fixed

These are investigation controls, not player settings. Dev agreed to these defaults with P-011; T-011 pins the executable procedure for separate review.

| Setting | Who sets it | Default I propose | Why it should not be fixed |
|---|---|---|---|
| Primary host/build | Dev agreed through P-011 | Existing API34 phone emulator/debug route; physical phones deferred per Dev | Preserve comparable controlled investigation without waiting for later physical retests |
| Workload | Implementer, pinned in the task | Retain explicit six-cell and half-board controlled fixtures at 240ms for matched optimization comparisons; verify the new three-cell production start separately | Keep snake length identical across a renderer comparison so shortening the start is not counted as a speedup |
| Capture mode | Implementer within reviewed task | CPU sampling first; separate debug allocation capture if needed | Allocation profiling adds overhead and does not substitute for matched frame measurements |
| Window and comparison controls | Implementer, pinned before collection | At least 3s verified ready warm-up, then 30s frame window; identical before/after controls | Startup, growth, instrumentation and host load can distort comparisons |
| Effort and attempts | Dev at proposal review | D3's fresh finite limits | T-010's unused time/attempts do not carry forward |

## 5. Decisions I have made

These recommendations and existing constraints were included in the revised proposal agreed by Dev; DD-021/DD-022 distinguish accepted product and investigation choices from later implementation details.

| Decision | Reason | Easy to reverse? |
|---|---|---|
| Preserve [DD-017](../decisions/DD-017-native-renderer-presentation-contract.md), [DD-019](../decisions/DD-019-classic-session-lifecycle-and-back.md) lifecycle/timing and [DD-015](../decisions/DD-015-classic-spawning-without-relocation.md); supersede only the six-cell start | Performance work must retain approved visuals, engine authority and lifecycle; Dev explicitly requested three starting cells | Initial-length supersession recorded in DD-021 |
| Include Dev's requested three-cell Classic start, independently of whether optimization succeeds | A gameplay preference should not depend on proving a performance correction | Agreed by Dev through P-011; implementation task approval is recorded; Session B remains pending |
| Record Vivo Y04 feedback now; hand off the updated APK for later Vivo/Lenovo retests | Dev explicitly requested this sequence; no physical profiling access is assumed | Later physical investigation requires its own reviewed scope if needed |
| Keep engines, ViewModel ownership and the Canvas rendering boundary | No evidence currently justifies architectural replacement | A broader proposal could reconsider it |
| Preserve original T-010 evidence; create new receipts for this work | Prevent historical artifacts from becoming apparent new baselines | Yes, before the task defines evidence storage |
| Recommend complex `sol-high` execution later | Path/cache validity, wrap geometry and matched performance evidence have substantial interaction risk | Dev selects profile/method at separate task review |

## 6. Decisions that need business judgement (keep this short)

### D1. Should this work unit include a possible correction?

| Option | What it costs / means |
|---|---|
| A — Targeted attribution plus at most one supported focused fix | May ship a verified improvement; a finding or inconclusive report can complete the bounded investigation while ISS-013 remains open |
| B — Attribution only | Dev reviews a concrete candidate before any optimization implementation; requires another work unit |
| C — Hardware/build corroboration first | Prioritizes representativeness over finding a correction; requires an available supported device/build procedure |

**My recommendation, accepted by Dev:** A. Select a correction only after evidence identifies a concrete cost and a preservation check. A persistent repair to existing measurement infrastructure consumes the one-correction allowance; diagnostic-only probes are separately identified, stay debug/test-only and use matched settings. Dev's requested three-cell start is an additional explicit behavior change, independent of this one-correction allowance; it needs its own verification and remains deliverable if renderer attribution is inconclusive. No unverified candidate ships. Broader work returns for review. **Dev's choice:** A and the three-cell change, agreed on 2026-11-30.

### D2. Host/build and deferred physical retesting

| Option | What it costs / means |
|---|---|
| A — Existing API34 emulator/debug workflow | Most direct comparison with prior findings; establishes emulator diagnosis, not physical/release smoothness |
| B — Dev's supported physical phone with a reviewed profiling build/procedure | More representative hardware; requires device/API/access details and may require scoped profiling configuration in the later task |

**Dev's direction:** Document the Vivo Y04/Android 15/4GB report, focus on P-011 now, then Dev will retest the resulting APK on both the Vivo and Lenovo. Neither phone's profiling access is assumed. The Lenovo retest is planned, not completed.

**My recommendation, accepted by Dev:** A as the sole primary investigation host/build; B is deferred rather than required. Emulator diagnosis does not establish either phone's improvement or release smoothness. An initially unavailable required emulator leaves the investigation blocked/partial; later host failure within the cap permits an explicit inconclusive report under accepted D1. The independently requested three-cell start can still be implemented/verified within its later approved task scope, without claiming the investigation passed. Emulators must be launched through Studio and visibility confirmed by Dev under the repository workflow. T-011's exact procedure was separately approved on 2026-11-30; no new agent-collected device/Studio check occurred here.

**Dev's choice:** A, with deferred physical retests and these evidence limits, agreed on 2026-11-30. T-011 specifies the proposed execution procedure; no native check has occurred in this Session A.

### D3. What fresh limits should apply?

| Option | What it costs / means |
|---|---|
| A — 120 active minutes, at most four named cases × three attempts, two candidate hypotheses and one correction | Finite investigation; reserve baseline/after slots before changing code and report if evidence is insufficient |
| B — Attribution-only smaller unit, with a separately reviewed cap | Lower initial commitment; no renderer correction in this unit |

**My recommendation, accepted by Dev:** A, as a new proposal rather than an extension of T-010. Cases are short frame measurement, long frame measurement, targeted long CPU capture and targeted long allocation capture; the allocation case may be explicitly unused if unnecessary/unavailable. Diagnostic/candidate/before/after runs all consume the same case allowances. Failed prechecks and interrupted attempts count; no automatic retry hides them. A case exhausting its allowance stops that case; global investigation stops at the active cap, matrix completion/exhaustion or loss of the previously usable required host. Reserve comparable baseline and post-change attempts/time before a correction. Builds/regression execution and Dev/setup waits are recorded separately with finite command/wait rules pinned in T-011. More hosts, cases, candidates or effort require review. **Dev's choice:** A, agreed on 2026-11-30.

The proposed active-work budget also includes the three-cell change and its test development. Its functional/visual regression checks are separate from the four performance cases, with finite execution limits pinned in the task. Report the starting-length result and renderer investigation result separately; an unverified required behavior change leaves the combined task partial even if the bounded investigation finishes.

## 7. How we will know it works

- Identify source/APK hashes, host/API/build, workload/seed, actual lengths/commits, readiness, capture settings and failed/unexecuted attempts. T-010 is context, not a new matched baseline.
- Explain which concrete renderer method/allocation/submission work is expensive, or identify the exact attribution gap and next discriminating check. Do not label emulator texture-encode slices as measured physical GPU time.
- For any correction, report matched short/long before/after frame distributions, jank counts and relevant thread/allocation evidence with the same probes and growth controls. Distinguish full-window counters from recent-buffer percentiles; single windows are not statistical certainty. A correction needs supported improvement in the targeted cost without an unexplained short-case regression; numerical acceptance thresholds must be reviewed in T-011 before measurement.
- Preserve all 28 ribbons, .04-cell sampling, continuous body/taper/shadow/spots, feathered atlas head, shared route/tangents, first-heading/later-turn easing, growth/lethal plans, repeated visits and every wrap direction. Retain required history beyond board area; no truncation/reset workaround.
- Fresh Classic entry and Restart/Retry start at exactly three cells on phone and tablet: head, one body cell and tail. Verify the compact continuous body/head/tail appearance, initial turns, growth, wrapping and reset history. Retain explicit six-cell/half-board measurement fixtures for before/after optimization comparisons; never attribute the length change to a renderer improvement.
- Preserve 240ms logical intervals, input queue, no catch-up moves, pause/explicit resume and Home/retry ownership. Run appropriate assembly/JVM/lint, native visual/behavior and release-exclusion checks for changed code, recording actual outcomes.
- Deliver the updated debug APK's path, SHA-256 and source/build identity, plus a short retest handoff for Dev: use the same artifact on both phones; confirm the three-cell fresh start/Retry; observe short and longer-snake play at unchanged speed; report device Android version and observed lag. Later feedback is qualitative unless a controlled measurement procedure is separately agreed. Do not claim either phone passed before Dev's report.
- Deliver an evidence-linked outcome, effort/attempt accounting and remaining issues. A finding or inconclusive result without a renderer optimization completes only the agreed bounded investigation; the three-cell change and APK handoff still require verification. Dev's later physical retests do not block the scoped emulator investigation/task delivery, but physical-performance acceptance stays open. ISS-013/product acceptance closes only when its missing evidence is actually satisfied.

## 8. Risks and what I do not know yet

- Dev reports length-related lag on a Vivo Y04/Android 15/4GB RAM. The original installed artifact/profiler access remain unverified; Lenovo Y70 Android/RAM and test results are unknown. Neither access nor Lenovo specifications need to delay the scoped emulator investigation. Testing a faster phone alone would not isolate app, device or build contributions.
- Native RenderThread/driver/emulator cost may dominate while Kotlin CPU/allocation sampling stays inconclusive. Do not promise method-level attribution that the selected tools cannot provide.
- Reuse can retain stale geometry across growth, turns, resize or session replacement. A candidate needs cache-lifetime and visual guards, with actual moving native review.
- Debug and allocation probes can perturb timing. [Official Android profiling guidance](https://developer.android.com/studio/profile), fetched through Context7 on 2026-11-30, distinguishes lower-overhead profileable release builds from debuggable builds needed for Java/Kotlin allocation recording. Use diagnostic allocation captures separately from comparable performance windows. This guidance does not identify this app's cause or approve a build change.
- Four cases/three attempts may be insufficient for robust improvement evidence. Keep an inconclusive outcome available rather than weakening controls or exceeding the reviewed cap.
- Dev agreed to revised P-011 on 2026-11-30; the builder check found no additional consequential questions. Dev then separately approved T-011's acceptance/procedure and selected `sol-high` inline execution in a new Session B on the same date. No profiling, build, install, app change, dependency installation or native acceptance occurred during this Session A. Both approval gates are recorded; implementation still belongs to the new session.
