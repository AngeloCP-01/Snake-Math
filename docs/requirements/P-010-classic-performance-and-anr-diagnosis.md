# P-010 Classic performance and ANR diagnosis — proposal

**Proposed by:** Codex for Dev’s review · **Date:** 2026-11-30 · **Status:** agreed on 2026-11-30 by Dev

Dev requested this follow-up proposal during T-009 closeout on 2026-11-30 (“Prepare follow-up proposal”). After publication and review, Dev answered “yes” to the explicit question agreeing to this revised proposal, including the recommended outcome, hosts and limits below. [DD-020](../decisions/DD-020-bounded-classic-diagnosis.md) records those choices. Dev then separately approved [T-010](T-010-classic-performance-and-anr-diagnosis.md) on 2026-11-30 (“agree” to the task/execution question), selecting `sol-high`, inline in a new Session B. Implementation has not started in this Session A.

Local Superpowers brainstorming 7.0.1 and its builder-check prompt were read. One fresh read-only builder context requested `gpt-6.1-sol`/high (executed identity independently unverified). Its three consequential questions are retained as D1–D3: whether a diagnosis/no-finding report can complete the work, which hosts define acceptance, and the concrete stopping limit. No proposal agreement is inferred from the check.

**Publication-follow-up review, 2026-11-30:** Dev requested this review after T-009 publication, which is now complete. Functional baseline is implementation commit `0a76380c163e7728d072afd37f9198e6a9443928`, published through main `65c746d` with documentation receipt `da46b2b`. [Publication evidence](../verification/T-009/publication/README.md) records 92 JVM passes, 87 fresh phone product passes plus 2 opt-in assumptions, and the separately retained first-run stall. The current review runtime is unknown; the original drafting context's verified `gpt-6.1-sol`/high identity must not be inferred for this review. Dev subsequently agreed to the revised scope/limits and separately approved T-010. A new Session B remains required; no follow-up diagnostic run or runtime change occurred during this planning review.

**Review check:** An additional fresh builder context requested `gpt-6.2-sol`/high (executed identity independently unverified). It identified three ambiguities: whether a harness repair consumes the one fix, case exhaustion versus global stopping/reserved post-fix attempts, and initial required-phone unavailability versus a later inconclusive host failure. The revised clauses resolve those points. Its recheck message reported no further consequential question beyond D1–D3; its final turn subsequently hit a usage limit. Parent self-review verified those contracts, the eight template sections and relative links. The check alone did not establish agreement or a completed diagnosis; Dev's subsequent agreement is recorded above.

## 1. Purpose, as I understand it

- **For whom:** Snake & Math players and Dev, who needs responsive Classic play and trustworthy native acceptance evidence.
- **Problem:** T-009 connects the production owner and renderer at 240ms logical intervals, but recorded debug-emulator playback misses the display budget heavily. Focus-timeout ANRs interrupted tablet process verification and phone measurement. A later publication run also stalled with unresponsive ADB shell; the fresh full suite passed after Dev's Studio restart. This third symptom is not proof of another app ANR or a shared cause. Passing tests and accepted still-image appearance cannot establish responsive play or identify these causes.
- **Business value:** Prevent spending later MDAS/persistence work on an unmeasured performance bottleneck; reduce unreliable verification and establish what actually needs fixing.
- **Source of this understanding:** Dev’s follow-up/publication-review requests; [T-009 worklog](../worklog/T-009-2026-11-29.md), [frame evidence](../verification/T-009/performance/README.md), [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md), [ISS-015](../issues/ISS-015-classic-tablet-focus-anr.md), [ISS-016](../issues/ISS-016-publication-phone-shell-stall.md) and [publication receipts](../verification/T-009/publication/README.md). Existing renderer tuning and limits are in [T-008 performance](../verification/T-008/performance/README.md).

## 2. Hypothesis

Separating app drawing, render-thread/presentation cost, logical-loop timing, test-harness waits and emulator/system pressure should identify the largest actionable bottleneck. Focus timeouts must be investigated independently until traces establish a relationship. A slow emulator frame or a main-thread stack sampled in a queue is insufficient causal evidence.

I recommend a bounded diagnosis first, followed by a focused fix only when a repeatable case and causal evidence support it. Preserve DD-017 visuals, DD-015 rules and DD-019 timing/lifecycle behavior. A test-only idle-wait correction in T-009 improves evidence collection but does not resolve rendering cost or ANRs.

**Baseline and causal boundaries:** New measurements must identify the published source and installed APK hashes. T-009's historical frame samples precede the publication corrections to interval anchoring and held-drag coordinates; they are symptom evidence, not matched before/after measurements for a new optimization. Record frame cost, focus ANRs and whole-device/transport stalls separately. A restart followed by passing tests does not identify a cause. Use the same instrumentation/build settings, seed/route, length, host and warm-up for a claimed improvement; any profiling overhead is a separate variable.

**Agreed outcome:** At most one persistent, causally supported correction across the agreed renderer/session/harness boundary. A persistent measurement-harness repair counts as that fix; it is not an extra preparatory allowance. Diagnostic-only trace probes are evidence collection, remain debug/test-only and use matched instrumentation settings; they do not authorize speculative runtime optimization. Before a fix, preserve a reproducer and a meaningful regression or matched performance check; afterward, verify existing behavior guards. If evidence is insufficient, a previously usable host becomes unreliable, or the agreed limit is reached, deliver an explicit inconclusive report and next recommendation. That can complete the bounded investigation under accepted D1; it never closes T-009 performance/ANR acceptance by itself. An initially missing/unusable required phone leaves the task blocked/partial until Dev restores it or agrees a host-scope change. Broader changes return for scope review.

## 3. Proposed first version (MVP)

| In | Why |
|---|---|
| Audit T-008/T-009 samples, failures and installed artifacts; establish repeatable isolated production-240ms short/long cases | Distinguish comparable measurements from startup, controlled fixtures and incomplete runs |
| Health-check the selected host before/after each attempt; collect one host at a time and bound command timeouts | ISS-016 showed that an ADB connection indicator alone does not establish a usable host; record an unhealthy attempt instead of waiting indefinitely |
| Collect/report movement/frame evidence independently of optional screenshot outcomes, retaining explicit capture failures | Existing external collection can report partial evidence without requiring a fixture change. If a persistent screenshot/harness correction is needed, it consumes the one-fix allowance; missing captures are never silently treated as successes |
| Capture available CPU/main/render-thread/system traces and frame counters on approved available hosts | Attribute time where the tooling permits; explicitly retain unknown CPU/GPU/system attribution rather than promising unavailable trace channels |
| Reproduce ordinary launch/play/Pause/Home and instrumentation entry/exit focus transitions separately; preserve ANR traces | Distinguish product behavior, verification effects and system conditions |
| Check allocation/geometry reuse and scheduling only where traces point | Bound engineering work and avoid speculative optimization |
| At most one focused causally supported fix, if found within the same agreed effort limit, with regression and matched before/after evidence | Convert diagnosis into a reviewable improvement without an open-ended rewrite; no speculative production optimization |
| Explicit finding/no-finding report, remaining host gaps and recommended next scope | A non-reproduction is a valid result, not ANR closure |

| Out (later) | Why it can wait |
|---|---|
| M4.6/DataStore, MDAS gameplay, new features or toolkit migrations | Independent roadmap work, not required to explain these failures |
| Reducing ribbons/sampling, replacing artwork, capping snake/history or altering 240ms speed | Changes approved behavior/appearance; cannot be used to hide the measured cost |
| Broad renderer rewrite or new rendering backend | Requires evidence and a revised proposal if it exceeds a focused fix |
| Claiming release/physical-device smoothness from emulator/debug runs | Requires actual supported hardware/build evidence |
| Closing API23 or T-008 API34-tablet gaps by association | Different acceptance obligations |
| New benchmark modules, rendering backends or broad dependency/toolchain changes | Prefer existing Studio/OS tools; identify any necessary debug/test-only tracing support in the task before its separate approval |

## 4. Configurable, not fixed

These are verification controls, not new player settings.

| Setting | Who sets it | Default I propose | Why it should not be fixed |
|---|---|---|---|
| Host/build comparison | Dev and implementer | API34 phone first; API36 tablet only when Dev makes it available in Studio; one tested workload at a time | Only the phone is currently connected. Physical/profileable-release evidence can be added through the reviewed task matrix, not inferred from emulator results |
| Fixture seed/route/length | Implementer, recorded with every sample | Existing deterministic valid short/half-board routes; add a representative ordinary-play trace | Reproducibility and different geometry costs both matter |
| Sampling window | Implementer, documented before comparison | At least 3s after actual readiness, then at least 30s counters | Startup and variable device load can invalidate a window |
| Diagnosis stopping condition | Dev agreed at proposal review; task pins timeouts | 120 minutes active diagnosis/optional-fix work, at most 8 named cases × 3 attempts and 2 leading causal hypotheses | Bound total effort as well as repetitions; builds/test execution and Dev waits have separately recorded finite timeouts, not invented zero waits |

## 5. Decisions I have made

These engineering recommendations were included in the revised proposal agreed by Dev; D1–D3 and their limits are recorded in DD-020. The separately approved execution selection is recorded in T-010; actual runtime verification belongs to Session B.

| Decision | Reason | Easy to reverse? |
|---|---|---|
| Keep T-009 acceptance partial and ISS-013/ISS-015/ISS-016 open | Publication and a passing rerun establish product regression results, not cause/resolution | Yes, when the missing evidence exists |
| Treat focus ANRs, frame cost and the publication device stall as separate hypotheses | No common cause is established | Yes, if causal traces connect them |
| Reuse current Kotlin/Compose architecture and accepted visuals | Avoid an unmotivated migration or visual regression | A broader change requires separate review |
| Continue `sol-high` planning; original drafting runtime was verified `gpt-6.1-sol`/high, current review runtime is unknown | Diagnosis spans timing, lifecycle and rendering; model provenance remains qualified | Dev selected `sol-high` inline with T-010 approval; actual execution runtime still requires verification |

## 6. Decisions that need business judgement (keep this short)

### D1. What should the next approved work unit authorize?

| Option | What it costs / means |
|---|---|
| A — Diagnosis first, at most one evidenced focused fix, inconclusive report allowed | Produces a bounded result; an unknown cause/host limit may end in a report and new proposal rather than a smoothness claim |
| B — Begin renderer optimization immediately | Could improve known drawing cost sooner; may miss ANR/system causes and encourages changes without matched attribution |

**My recommendation:** A. Existing pose caching improved T-008 drawing while missing the emulator frame budget. Focus timeouts and ISS-016 add distinct uncertainties. A report may complete this investigation even while those product issues remain open. **Dev's choice:** A, agreed on 2026-11-30 with the revised proposal.

### D2. Which hosts can define acceptance?

| Option | What it costs / means |
|---|---|
| A — Available emulators define diagnosis/reproduction only | Work can begin with current access; physical/release smoothness remains explicitly unverified |
| B — Add a supported physical host and profiling-capable build to the next task | Stronger player-performance evidence; requires Dev-provided availability and a defined build/install procedure |

**My recommendation:** A, with the currently connected API34 phone as the minimum required host and the known API36 tablet as a secondary host only when available through Studio. The phone must pass initial readiness preflight; if it is missing or never becomes usable, an offline evidence audit alone leaves the task blocked/partial, not complete. If it was usable and then fails during capped reproduction, a documented inconclusive result may complete the bounded diagnosis under D1. Keep one workload active at a time. Missing tablet/physical evidence remains a gap, not a pass or automatic failure of an agreed phone-only diagnosis. Add B if Dev has a physical device available, replacing/renaming cases within the reviewed cap rather than silently expanding it. No release-smoothness claim or hardware FPS threshold follows from this choice. **Dev's choice:** A with required phone/optional tablet and these qualifications, agreed on 2026-11-30.

### D3. Where does diagnosis stop if the cause remains unknown?

| Option | What it costs / means |
|---|---|
| A — Define a finite reproduction/trace matrix in the task, then report before expanding it | Predictable scope; an unresolved ANR or host-limited sample may require another proposal |
| B — Keep investigating until smoothness and ANRs are resolved | Stronger desired outcome but no bounded cost; a broad rewrite or missing hardware could prevent completion |

**My recommendation:** A, with these concrete **limits agreed by Dev on 2026-11-30**:

- **120 minutes of active diagnosis and optional-fix work**, including measurement collection and analysis. Required build/regression execution waiting and Dev/device-setup waits are recorded separately; the task must define finite command/readiness/completion timeouts rather than leave them unbounded. Start this execution budget only in the later approved task, not during proposal review.
- **At most 8 named cases, up to 3 attempts each:** short and half-board playback on phone/tablet (4 cases), one ordinary launch → play → Pause/Resume → Home journey per host (2), and one instrumentation entry/exit focus journey per host (2). The phone is the minimum required host, subject to D2's initial-readiness prerequisite; tablet cases are optional when unavailable. Unexecuted/unavailable cases are explicitly reported. A failed case precheck or interrupted attempt consumes that case's allowance. A case reaching three attempts stops **that case**, not the remaining matrix. No automatic retries replace a failed receipt.
- Evaluate **at most 2 leading causal hypotheses** and, if supported within the same limit, **one focused fix with one matched before/after comparison** for its relevant case. Supporting measurements/traces remain within the matrix/attempt cap. Start a fix only after preserving a comparable baseline and reserving at least one remaining post-fix attempt plus sufficient active time; if no verification slot remains, report the finding without changing production code.
- Stop the investigation globally at the active-effort cap, after all approved cases are complete/exhausted, or if a previously usable required host cannot support further reliable collection within its capped attempts. Respect D2's blocked/partial outcome when the initial host prerequisite was never met. Report collected evidence, executed/unexecuted cases, uncertainty and a next recommendation. A changed but unverified candidate is not shipped; record partial work rather than imply a fix. More cases, a broader change or additional investigation require review.

D1 allows the documented inconclusive result to finish the bounded diagnosis without closing T-009's acceptance. The separately reviewed task pins case IDs, host selection, timeouts, artifact/build configuration and checkable outputs. **Dev's choice:** A and the limits above, agreed on 2026-11-30. T-010 was subsequently separately approved on the same date.

## 7. How we will know it works

- For each required available host, produce artifact-identified short/long production-240ms baselines, or record the exact health/collection blocker and executed/unexecuted matrix entries under the agreed inconclusive outcome. Identify actual readiness, sample duration, lengths/commits, full-window counters and bounded-buffer percentiles separately. Missing hosts do not receive synthetic passes.
- An attributed report explains measured app-draw/render/system cost, or says exactly which attribution remains unknown. Every claimed improvement has matched before/after cases; regression tests protect any changed logic.
- Each focus-timeout reproduction has phase/transition, PID, system load and available stack/trace receipts. A failure that does not reproduce stays unresolved unless evidence establishes a fix; no numeric “zero ANRs” promise is inferred from a short run.
- Device/ADB health and app focus are recorded separately; an ISS-016-style stall is not relabeled an app ANR without the matching evidence. Every timeout/failure remains visible even if a subsequent isolated attempt passes.
- Any fix preserves deterministic owner/engine tests, frame/pose pixel guards, native input/lifecycle/navigation and accepted appearance. Relevant assembly/JVM/lint/native checks pass with actual counts.
- No emulator-only result is presented as release/physical smoothness acceptance. DD-017 visuals, six-cell start, 240ms logical interval and full growth/wrap rules are unchanged.
- The final report gives the active-effort/attempt accounting, finding or inconclusive outcome, any verified focused fix, still-open issues and recommended next scope. Completion of this investigation is distinct from readiness of the game for release.

## 8. Risks and what I do not know yet

- Host/GPU pressure, debug overhead and test transitions can distort samples — establish controls before matched comparison in the next approved task.
- The ANR may not reproduce reliably — preserve failed and successful transitions; report uncertainty and bounded effort rather than claiming closure.
- The biggest fix may exceed one work unit — return with a revised proposal before a broad renderer/architecture change.
- Physical device/API23 availability is unknown — confirm availability at review; keep missing compatibility evidence separate.
- D1–D3 are agreed; this does not establish a hardware performance threshold. T-010 is separately approved for a new Session B, which has not begun here.
- The agreed 120-minute cap and eight-case maximum are not a promise that a root cause or fix will fit. Current review changed planning records only, with no new profiling, benchmark run or runtime change after T-009 publication.
- Official guidance supports the evidence boundary: debug configuration adds measurement overhead ([Compose performance guidance](https://developer.android.com/develop/ui/compose/performance/index)); distinguishing app blocking from system scheduling/server trouble requires suitable thread/system evidence ([ANR diagnosis](https://developer.android.com/topic/performance/anrs/diagnose-and-fix-anrs)). Context7 supplied the Compose/trace documentation; its ANR query was too broad, so the focused official Android page was checked directly on 2026-11-30. These sources do not identify this app's bottleneck or authorize adding dependencies.
