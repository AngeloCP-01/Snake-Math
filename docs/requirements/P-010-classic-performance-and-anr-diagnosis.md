# P-010 Classic performance and ANR diagnosis — proposal

**Proposed by:** Codex for Dev’s review · **Date:** 2026-11-30 · **Status:** draft — neither proposal agreement nor implementation approval recorded

Dev requested this follow-up proposal during T-009 closeout on 2026-11-30 (“Prepare follow-up proposal”). This explicitly authorizes drafting now; it does not approve this scope, start a follow-up implementation session or waive separate task review. No T-010 is created before proposal agreement.

Local Superpowers brainstorming 7.0.1 and its builder-check prompt were read. One fresh read-only builder context requested `gpt-6.1-sol`/high (executed identity independently unverified). Its three consequential questions are retained as D1–D3: whether a diagnosis/no-finding report can complete the work, which hosts define acceptance, and the concrete stopping limit. No proposal agreement is inferred from the check.

## 1. Purpose, as I understand it

- **For whom:** Snake & Math players and Dev, who needs responsive Classic play and trustworthy native acceptance evidence.
- **Problem:** T-009 connects the production owner and renderer at 240ms logical intervals, but available debug-emulator playback misses the display budget heavily. Focus-timeout ANRs also interrupted tablet process verification and phone measurement. Passing deterministic tests and accepted still-image appearance cannot establish responsive play or identify the ANR cause.
- **Business value:** Prevent spending later MDAS/persistence work on an unmeasured performance bottleneck; reduce unreliable verification and establish what actually needs fixing.
- **Source of this understanding:** Dev’s follow-up request; [T-009 worklog](../worklog/T-009-2026-11-29.md), [frame evidence](../verification/T-009/performance/README.md), [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md), [ISS-015](../issues/ISS-015-classic-tablet-focus-anr.md). Existing renderer tuning and limits are in [T-008 performance](../verification/T-008/performance/README.md).

## 2. Hypothesis

Separating app drawing, render-thread/presentation cost, logical-loop timing, test-harness waits and emulator/system pressure should identify the largest actionable bottleneck. Focus timeouts must be investigated independently until traces establish a relationship. A slow emulator frame or a main-thread stack sampled in a queue is insufficient causal evidence.

I recommend a bounded diagnosis first, followed by a focused fix only when a repeatable case and causal evidence support it. Preserve DD-017 visuals, DD-015 rules and DD-019 timing/lifecycle behavior. A test-only idle-wait correction in T-009 improves evidence collection but does not resolve rendering cost or ANRs.

## 3. Proposed first version (MVP)

| In | Why |
|---|---|
| Audit T-008/T-009 samples, failures and installed artifacts; establish repeatable isolated production-240ms short/long cases | Distinguish comparable measurements from startup, controlled fixtures and incomplete runs |
| Separate optional diagnostic screenshots from movement/frame assertions while retaining explicit capture failures | T-009’s opt-in fixture reached its final capture then dereferenced a null bitmap; evidence collection must not silently hide that failure or treat the missing screenshot as frame proof |
| Capture matched CPU/main/render-thread/system traces and frame counters on the available Studio-visible phone/tablet | Identify where time is spent before changing architecture or visuals |
| Reproduce ordinary launch/play/Pause/Home and instrumentation entry/exit focus transitions separately; preserve ANR traces | Distinguish product behavior, verification effects and system conditions |
| Check allocation/geometry reuse and scheduling only where traces point | Bound engineering work and avoid speculative optimization |
| One focused causally supported fix, if found within agreed limits, with appropriate regression and before/after evidence | Convert diagnosis into a reviewable improvement without an open-ended rewrite |
| Explicit finding/no-finding report, remaining host gaps and recommended next scope | A non-reproduction is a valid result, not ANR closure |

| Out (later) | Why it can wait |
|---|---|
| M4.6/DataStore, MDAS gameplay, new features or toolkit migrations | Independent roadmap work, not required to explain these failures |
| Reducing ribbons/sampling, replacing artwork, capping snake/history or altering 240ms speed | Changes approved behavior/appearance; cannot be used to hide the measured cost |
| Broad renderer rewrite or new rendering backend | Requires evidence and a revised proposal if it exceeds a focused fix |
| Claiming release/physical-device smoothness from emulator/debug runs | Requires actual supported hardware/build evidence |
| Closing API23 or T-008 API34-tablet gaps by association | Different acceptance obligations |

## 4. Configurable, not fixed

These are verification controls, not new player settings.

| Setting | Who sets it | Default I propose | Why it should not be fixed |
|---|---|---|---|
| Host/build comparison | Dev and implementer | Available Studio emulators first; profile/release-capable physical host if available | Host effects and debug overhead must be measured, not assumed |
| Fixture seed/route/length | Implementer, recorded with every sample | Existing deterministic valid short/half-board routes; add a representative ordinary-play trace | Reproducibility and different geometry costs both matter |
| Sampling window | Implementer, documented before comparison | At least 3s after actual readiness, then at least 30s counters | Startup and variable device load can invalidate a window |
| Diagnosis stopping condition | Dev at task review | One bounded investigation/focused fix, then report or rescope | Unknown causes must not create unlimited retries or a hidden rewrite |

## 5. Decisions I have made

These are drafting recommendations, not accepted product decisions.

| Decision | Reason | Easy to reverse? |
|---|---|---|
| Keep T-009 acceptance partial and ISS-013/ISS-015 open | Current evidence establishes gaps, not their resolution | Yes, when the missing evidence exists |
| Treat focus ANRs and frame cost as separate hypotheses | No common cause is established | Yes, if causal traces connect them |
| Reuse current Kotlin/Compose architecture and accepted visuals | Avoid an unmotivated migration or visual regression | A broader change requires separate review |
| Continue `sol-high` planning; runtime in this drafting context is verified `gpt-6.1-sol`/high | Diagnosis spans timing, lifecycle and rendering | Future implementation profile remains subject to task approval/runtime verification |

## 6. Decisions that need business judgement (keep this short)

### D1. What should the next approved work unit authorize?

| Option | What it costs / means |
|---|---|
| A — Diagnosis first, then one evidenced focused fix | Produces causal evidence and a bounded result; may end with a new proposal rather than a smoothness claim |
| B — Begin renderer optimization immediately | Could improve known drawing cost sooner; may miss ANR/system causes and encourages changes without matched attribution |

**My recommendation:** A. Existing pose caching already improved T-008 drawing while missing the emulator frame budget. Focus timeouts add a separate uncertainty; another broad tuning pass is premature.

### D2. Which hosts can define acceptance?

| Option | What it costs / means |
|---|---|
| A — Available emulators define diagnosis/reproduction only | Work can begin with current access; physical/release smoothness remains explicitly unverified |
| B — Add a supported physical host and profiling-capable build to the next task | Stronger player-performance evidence; requires Dev-provided availability and a defined build/install procedure |

**My recommendation:** A as the minimum diagnosis scope; add B if Dev has a device available. Do not invent a hardware pass threshold from the current emulator results. The task review must name the actual hosts, before/after metrics and what constitutes a blocker.

### D3. Where does diagnosis stop if the cause remains unknown?

| Option | What it costs / means |
|---|---|
| A — Define a finite reproduction/trace matrix in the task, then report before expanding it | Predictable scope; an unresolved ANR or host-limited sample may require another proposal |
| B — Keep investigating until smoothness and ANRs are resolved | Stronger desired outcome but no bounded cost; a broad rewrite or missing hardware could prevent completion |

**My recommendation:** A. Propose at most three attempts per named baseline/transition case, preserving every failure, and one matched trace comparison per identified bottleneck. The task must list those cases before approval. Stop with a report if the cap is reached without causal evidence; additional cases, broad optimization or extra investigation return for review. These are proposed limits for Dev to revise, not an approved budget. D1 must explicitly permit a diagnosis/no-finding outcome to complete that bounded task without closing T-009’s remaining acceptance.

## 7. How we will know it works

- A reproducible, artifact-identified baseline exists for phone/tablet short/long production-240ms playback, with actual readiness, sample duration, lengths/commits, full-window counters and bounded-buffer percentiles identified separately.
- An attributed report explains measured app-draw/render/system cost, or says exactly which attribution remains unknown. Every claimed improvement has matched before/after cases; regression tests protect any changed logic.
- Each focus-timeout reproduction has phase/transition, PID, system load and available stack/trace receipts. A failure that does not reproduce stays unresolved unless evidence establishes a fix; no numeric “zero ANRs” promise is inferred from a short run.
- Any fix preserves deterministic owner/engine tests, frame/pose pixel guards, native input/lifecycle/navigation and accepted appearance. Relevant assembly/JVM/lint/native checks pass with actual counts.
- No emulator-only result is presented as release/physical smoothness acceptance. DD-017 visuals, six-cell start, 240ms logical interval and full growth/wrap rules are unchanged.

## 8. Risks and what I do not know yet

- Host/GPU pressure, debug overhead and test transitions can distort samples — establish controls before matched comparison in the next approved task.
- The ANR may not reproduce reliably — preserve failed and successful transitions; report uncertainty and bounded effort rather than claiming closure.
- The biggest fix may exceed one work unit — return with a revised proposal before a broad renderer/architecture change.
- Physical device/API23 availability is unknown — confirm availability at review; keep missing compatibility evidence separate.
- D1–D3 and performance acceptance targets need Dev’s review. This draft does not constitute proposal agreement, a task plan or permission to implement.
