# Snake & Math — Task tracker

**Updated:** 2026-11-30
**Purpose:** The single place to check development progress. The milestone order and checklist items below come from [PRD Part 6 — Development Roadmap](snake-math-prd.md#part-6--development-roadmap). Keep the PRD focused on product requirements; update progress here.

## Current position

- **T-009 published and merged; acceptance partial (2026-11-30).** Dev authorized review, commit/push and merge after passing checks. Publication review corrected slow-commit catch-up and resize-induced turns, with failing regressions first; build, 92 JVM tests, 0 lint errors/29 warnings and the fresh API34 phone suite (87 product passes + 2 expected opt-in assumptions; no product failures) pass. Source [0a76380](https://github.com/AngeloCP-01/Snake-Math/commit/0a76380c163e7728d072afd37f9198e6a9443928), verification `b04b520`, archive links `65c746d` are pushed and fast-forward merged to main. Both remote implementation heads were verified at `65c746d005bc7f9707aa04db720cb3abe727a51c`; merged-tree build/JVM/lint passes and APK bytes match the native-tested artifacts. [Publication evidence/review](verification/T-009/publication/README.md). The first complete phone attempt stalled, then failed on Dev's Studio restart; its receipt remains separate and [ISS-016](issues/ISS-016-publication-phone-shell-stall.md) stays open. Native appearance remains accepted; API23, frame cost/focus ANRs, historical capture failure, M1/M3 gaps and M4.6 are not closed by publication.

- **T-010 bounded diagnosis complete (2026-11-30); subsequent review corrections resolved.** [Evidence](verification/T-010/README.md), [findings](verification/T-010/findings.md), [worklog](worklog/T-010-2026-11-30.md). Required API34 phone initially healthy and Dev-confirmed in Studio. Eight attempts, two per phone case; initial collector failures retained/count; optional tablet unavailable. Current streamed short/long windows attribute a dominant boundary to RenderThread flush/main-thread waiting, without demonstrating a safe single-symbol correction. Zero app/historical harness fixes; ANR/stall causes remain inconclusive. Baseline exact build/JVM/lint passes (92 existing JVM results reused, 0 lint errors/29 warnings); final phone suite passes 87 product tests + 2 expected assumptions. Dev authorized fixing the [subsequent review](verification/T-010/review-follow-up.md)'s five medium findings/low heuristic: [offline fixes](verification/T-010/review-fixes/README.md) now pass **38 tests**, verifying 1,338 original artifacts unchanged, both accepted playback windows and all six trace metrics. Both historical Home arrivals are explicitly unknown; no new device attempt was made. The [latest two-axis recheck](verification/T-010/review-recheck.md) reports no outstanding standards/spec findings after two additional Home-guard regressions were corrected. T-010 profiling remains closed. Committed and pushed to main on 2026-11-30 through `deca1d5` (task `5f41117`, evidence-byte preservation `deca1d5`); [publication checks/receipts](verification/T-010/publication/README.md) verify delivery.

- **Historical Session B implementation handoff — T-009 partial (2026-11-29–30).** M4.1–M4.5 connect Classic engine/renderer, continuous swipes, score, Pause and loss/completion/Retry/Home. Runtime `gpt-6.1-sol`/high, inline; local Superpowers 7.0.1 verified. Dev accepted native phone/tablet appearance on 2026-11-30. At that handoff, build/91 JVM/lint (0 errors/29 warnings), complete post-review phone suite (85 product passes + 2 opt-in assumptions), affected 200% native checks and four saved-task cases passed. [Worklog](worklog/T-009-2026-11-29.md), [implementation evidence](verification/T-009/README.md). API23, frame cost and focus timeouts remained open; publication had not yet occurred at that stage. The publication entry above supersedes its pending-push status, not its evidence limits.

- **Session A complete — P-010 agreed; T-010 separately approved (2026-11-30):** After T-009 publication/review, Dev answered “yes” to revised [P-010](requirements/P-010-classic-performance-and-anr-diagnosis.md), then “agree” to the separate [T-010](requirements/T-010-classic-performance-and-anr-diagnosis.md) approval/execution question. Selected **complex `sol-high`, inline in a new Session B**. [DD-020](decisions/DD-020-bounded-classic-diagnosis.md) records diagnosis first, at most one persistent evidenced fix (including a harness repair), an inconclusive result allowed, initially usable API34 phone required/tablet optional, and 120 active minutes with at most 8 cases × 3 attempts and 2 leading hypotheses. T-010 pins cases, timeouts, evidence/stop rules and conditional regression checks. A builder recheck resolved proposal ambiguities before its final turn hit a usage limit; parent plan checks completed. **No follow-up implementation or diagnostic run occurred in Session A.** These planning records are now published with T-010, separately from the earlier T-009 delivery.

- **Historical Session A handoff — T-009 approval (2026-11-29).** Dev agreed to the complete revised [P-009](requirements/P-009-playable-classic-gameplay.md), including scoped gameplay/Pause/results adaptations, then **separately approved [T-009](requirements/T-009-playable-classic-gameplay.md)** (“yes approve” to task approval and execution approach). Selected **complex `sol-high`, inline execution in a new Session B**. [DD-018](decisions/DD-018-playable-classic-delivery-boundary.md) records M4.1–M4.5/storage boundary; [DD-019](decisions/DD-019-classic-session-lifecycle-and-back.md) records session/Back behavior. M4.6 persistence remains deferred. No implementation/build/native verification occurred here. M3 remains partial and its issues carry forward.

- **Session B — T-008 (2026-11-29):** Implemented approved M3 renderer and debug inspection viewer with verified `gpt-6.1-sol`/high, inline. Dev accepted corrected native appearance. Final debug/release assembly, 69 JVM tests, 62 phone instrumented tests and release exclusion pass; both available profiles pass the 10 renderer tests at 200% text. Acceptance remains partial for API 34 tablet/API 23 coverage and measured emulator frame cost. [Worklog](worklog/T-008-2026-11-29.md), [evidence](verification/T-008/README.md). Dev authorized publication on 2026-11-29; implementation [`fb64e3d`](https://github.com/AngeloCP-01/Snake-Math/commit/fb64e3d6938e754edc345754bc020f77542de452) is pushed and fast-forward merged into `main`, with merged-main build/JVM/lint verification passing. The remote implementation heads were verified identical.

- **Session A complete — M3 ready for implementation (2026-11-28–29):** Dev selected the debug-only viewer approach on 2026-11-28 ([DD-016](decisions/DD-016-renderer-inspection-viewer.md)), agreed to the complete written [P-008](requirements/P-008-custom-snake-rendering.md) on **2026-11-29** (“yes agree”), then **separately approved [T-008](requirements/T-008-custom-snake-rendering.md)** on 2026-11-29 (“yes” to the explicit task/execution question). [DD-017](decisions/DD-017-native-renderer-presentation-contract.md) records the accepted presentation contract. Scope is M3.1–M3.6, including the debug viewer, native review and release exclusion. **Historical Session A handoff:** Dev selected complex `sol-high`, inline execution in a new Session B; the Session B result above supersedes its pending implementation status. Local Superpowers 7.0.1 writing-plans and Session B skill paths are verified readable/present; actual runtime mapping remains unavailable. One known user conversation spans both dates; no new native/build result is claimed. Existing T-007/M1 evidence and user tracker changes are preserved.

- **T-007 merge verified (2026-11-28):** GitHub confirms [PR #6](https://github.com/AngeloCP-01/Snake-Math/pull/6) is **MERGED** into `main`, at **2026-11-28 15:17:42 UTC**, merge commit [`73cb1078be4c9fcaf42ff360d2ae220a0b174710`](https://github.com/AngeloCP-01/Snake-Math/commit/73cb1078be4c9fcaf42ff360d2ae220a0b174710). Fetched `origin/main`, confirmed published head `c6c02c9` is its ancestor and compared the entire trees: no differences from the reviewed/pushed PR head. Local `main` is fast-forwarded to this merge. The recorded 38-test/build/lint evidence applies to that identical tree; no additional build/device checks were run for merge confirmation. M2.1–M2.8 are complete; ISS-010 and inherited M1 acceptance gaps remain open.

- **Session B — T-007 implementation (2026-11-28):** Dev explicitly requested implementation of [T-007](requirements/T-007-classic-game-engine.md), separately approving the task. Done on `feature/m2-classic-engine`, preserving existing planning edits. Final fix review found zero actionable issues on both axes; a fresh full build passed assembly, all 38 JVM tests and lint (0 errors / 20 existing warnings). [Worklog](worklog/T-007-2026-11-28.md), [publication checks](verification/T-007/publication/README.md). Following Dev's publication authorization, implementation commit `fba991e` and records commit `c6c02c9` were pushed; Dev subsequently merged [PR #6](https://github.com/AngeloCP-01/Snake-Math/pull/6), verified above. Scope is M2.1–M2.8 only; requested `sol-high`, runtime mapping unverified. ISS-010 remains accepted non-blocking debt.

- **Session A — Classic engine task review (2026-11-28):** Dev agreed [P-007](requirements/P-007-classic-game-engine.md)'s M2.1–M2.8 direction and advanced the revised proposal with “draft the task”. [T-007](requirements/T-007-classic-game-engine.md) was drafted for separate approval; it recommended complex `sol-high` inline execution in a new Session B. [DD-015](decisions/DD-015-classic-spawning-without-relocation.md) selects any unoccupied cell without relocation; its rule and full-board success are reflected in the plan. No task/implementation approval existed during Session A; the Session B approval above supersedes that handoff. Planning requests `sol-high`; exact main runtime mapping remains unknown. M1's remaining acceptance stays partial.

- **T-006 merge confirmed from local history (2026-11-28):** Merge commit `bacb4dbabba7155e1dd4fcc1b4e3a5f14b0a7cf7` records [PR #5](https://github.com/AngeloCP-01/Snake-Math/pull/5) merged into `main`. This session began on clean `main` at `e05b4b6`; no live GitHub state or new build was checked. The publication narrative below is historical; merge does not close outstanding native/manual acceptance.

- **T-006 visually approved by Dev; broader acceptance partial (2026-11-28):** Bounded Modes/Difficulty, identical controls, full-copy information dialogs and guarded parent-owned selection are implemented. Final build, six JVM tests, lint (0 errors/19 warnings), all 52 native tests, real 200% captures and four saved-task cases passed. [Worklog](worklog/T-006-2026-11-28.md), [evidence](verification/T-006/README.md), [review](verification/T-006/review.md). Dev confirmed the native appearance looks good on 2026-11-28 and authorized commit, push and a PR against `main`. Branch `feature/m1-bounded-entry`; implementation commit `6c074ed` pushed and [PR #5](https://github.com/AngeloCP-01/Snake-Math/pull/5) open against `main`; merge reserved for Dev. Requested `sol-high`, runtime mapping unverified. Dev approved implementation here, explicitly overriding the separate-conversation handoff.

- **Approved Modes revision (2026-11-28):** Dev approved [T-006](requirements/T-006-bounded-mode-difficulty-flow.md), including fixed 224x56dp actions, 224x48dp choices and 48dp Back/info controls. Compact native text overflow led to the separately approved information dialogs in [DD-014](decisions/DD-014-mode-information-dialogs.md). [DD-012](decisions/DD-012-bounded-entry-screen-direction.md) and [DD-013](decisions/DD-013-mdas-difficulty-back-path.md) govern the entry flow. [Worklog](worklog/T-006-2026-11-28.md), [verification](verification/T-006/README.md).
- **Design skills:** Installed `ui-ux-pro-max` and `mobile-android-design` applied with the existing forest theme. Local Superpowers 7.0.1 supports inline TDD/verification and the final read-only review. Runtime model identities remain unverified; requested profiles are recorded in the worklog.
- **T-005 merge confirmed:** [PR #4](https://github.com/AngeloCP-01/Snake-Math/pull/4) merged on 2026-11-28 as `d762d22299af6b2da22798351f8965ee0592dc42`. Its recorded build/tests/process evidence remains valid within its stated scope; merge does not close ISS-006 or approve the redesign. The Session B summary below records the pre-merge implementation handoff.

- **T-005 implementation history (2026-11-24–25):** Approved non-playable entry flow implemented on `feature/m1-mode-entry`. Final assembly, six JVM tests, lint and all three saved-task process checks passed; 15 native captures recorded. Final 45-test API 34 connected suite passed. Requested `sol-medium`; runtime mapping unknown. [Worklog](worklog/T-005-2026-11-24.md), [verification](verification/T-005/README.md), [ISS-006](issues/ISS-006-t005-native-acceptance-gaps.md). Commit/push/PR authorized on 2026-11-25; merge reserved for Dev.

- **Completed baseline:** Milestone 0's initial browser discovery and visual references.
- **Current focus:** T-010's [review findings are resolved](verification/T-010/review-fixes/README.md) through user-authorized offline collector/report corrections. The bounded diagnosis/render-boundary finding remains supported; both historical Home arrivals are unknown and the device matrix stays closed. Requested `sol-high` inline, actual main runtime unknown. T-010 is committed and pushed to main; [publication receipt](verification/T-010/publication/README.md) confirms delivery. Review the [renderer follow-up recommendation](verification/T-010/findings.md) separately before new diagnosis/app work. ISS-013/015/016, T-009/M1/M3 acceptance and M4.6 remain open/deferred. [Worklog](worklog/T-010-2026-11-30.md).
- **Native implementation:** T-001 scaffold verified: build/lint passed (0 errors / 5 warnings), unit-test task `NO-SOURCE`, blank launcher observed on API 34 emulator, and actual Studio sync passed with JBR 25. Dev confirmed Rabbit 2 | 2026.2.2 Patch 2 from Help → About.
- **Approved implementation tasks:** T-001, completed on 2026-11-21; [T-002](requirements/T-002-compose-configuration.md), separately approved by Dev on 2026-11-21 with implementation/native checks recorded in the T-002 worklog; [T-003](requirements/T-003-package-structure.md), authorized by Dev on 2026-11-21 and complete.
- **T-004 foundation history:** [T-004](requirements/T-004-theme-navigation-home.md), merged into `main` through [PR #3](https://github.com/AngeloCP-01/Snake-Math/pull/3) on 2026-11-24, merge commit `08bb33c`. Includes prerequisite T-003 commit `1b7c59b`. ISS-003–ISS-005 and README fixes are in `600596d`; final build/lint and 25 API 34 tests passed before merge, with no remaining scoped findings in the fresh read-only correction review. [Changes/evidence](verification/T-004/review-fixes.md). T-004 remains partial for broader device/Studio acceptance; merge does not complete those checks.
- **Agreed proposals:** [P-001 — Kotlin Android foundation](requirements/P-001-kotlin-android-foundation.md), agreed on 2026-11-20 by Dev (M1.1); [P-002 — Compose configuration](requirements/P-002-jetpack-compose-configuration.md), agreed on 2026-11-21 by Dev (M1.2); [P-003 — Package structure](requirements/P-003-package-structure.md), agreed on 2026-11-21 by Dev (M1.3).
- **Last implementation profile:** T-009 selected `sol-high`, inline; Session B verified `gpt-6.1-sol`/high. Next planning uses `sol-high`; verify that session's actual runtime.
- **Confirmed proposal choices:** Application ID and namespace `com.acp.snakemath`; minimum Android API 23 / Android 6.0 (Dev, 2026-11-20; P-001 D1–D2).
- **Supporting decisions:** [DD-001 identity](decisions/DD-001-application-identity.md), [DD-002 minimum Android](decisions/DD-002-minimum-android-version.md), [DD-003 foundation build](decisions/DD-003-foundation-build-baseline.md), [DD-005 package contract/audit](decisions/DD-005-package-structure.md).
- **Result evidence:** [T-001 worklog](worklog/T-001-2026-11-21.md); environment limitations [ISS-001](issues/ISS-001-sandbox-gradle-access.md) and [ISS-002](issues/ISS-002-emulator-startup-instability.md).
- **Approved M1.2 records:** P-002 agreed; accepted [DD-004 — Compose configuration](decisions/DD-004-compose-configuration.md); [T-002 — Configure Jetpack Compose](requirements/T-002-compose-configuration.md) separately approved by Dev on 2026-11-21 (“task approved”).
- **M1.7 status: In progress — acceptance partial.** Dev agreed [P-005](requirements/P-005-play-mode-gameplay-flow.md) and separately approved [T-005](requirements/T-005-play-mode-gameplay-flow.md) on 2026-11-24 (“sol medium should be enough for this task, overall its good”). [DD-009 boundary](decisions/DD-009-m17-navigation-foundation.md), [DD-010 difficulty](decisions/DD-010-mdas-entry-difficulty.md) and [DD-011 restoration](decisions/DD-011-shell-process-restoration.md) define the navigation foundation while M2–M6 retain gameplay. Dev selected **`sol-medium` for T-005**, superseding the earlier `sol-high` execution recommendation; scope/verification and general routing rules are unchanged. Session A planning requested `sol-high`; exact runtime model IDs/profile mapping remain unknown. Local Superpowers 7.0.1 brainstorming/writing-plans instructions verified readable. Session B implementation is now present; see the current T-005 progress entry and worklog.
- **Next handoff:** Review the [completed offline corrections](verification/T-010/review-fixes/README.md) and latest supplemental validation. Original receipts are preserved, Home arrival is qualified as unknown, and T-010's matrix remains closed. Further device diagnosis or an app/historical-harness correction needs new reviewed scope. Approved planning records and reviewed T-010 work are published to main; [publication receipts](verification/T-010/publication/README.md) confirm delivery. ISS-013/015/016, API23/inherited acceptance and deferred M4.6 remain separate.
- **Component editing:** All six shared components now include standalone themed previews, requested by Dev for manual refinement; preview compilation passed. HomeScreen retains its responsive sizing overrides. See [T-004 worklog](worklog/T-004-2026-11-22.md).
- **Documentation reconciliation (2026-11-24):** At Dev's request during P-005 review, reconciled the PRD, Android handoff, architecture/package map, design guidance/tokens, asset notes, P-004/T-004 references and issue/verification summaries with confirmed T-004 Home/title changes, merged fixes and outstanding validation. PRD architecture summaries reuse the maintained architecture source/figure instead of divergent model/Mermaid sketches. Propagated P-005 agreement, accepted DD-009–DD-011 choices and subsequent separate T-005 approval with Dev-selected `sol-medium`. Historical exports/test narratives remain labeled; no raster/diagram export or runtime source changed. Implementation remains a new Session B. This pass closes no native acceptance item.
- **Documentation maintenance (2026-11-21):** Dev requested replacing all architecture Mermaid diagrams with directly viewable images. The six source diagrams are presented as eight embedded PNG figures, with [editable sources and verification](diagrams/architecture-figures/README.md). This presentation update does not advance the roadmap or approve the remaining architecture proposals.

This is a roadmap tracker, not a detailed implementation plan or approval to start coding. Detailed proposals/tasks live in [requirements](requirements/); decisions, blockers and results link to their own records. Initial browser approval does not establish native behavior, testing or performance.

## Milestone overview

| Milestone | Status | Proposal / task / worklog links |
|---|---|---|
| [0 — Product Discovery and Technical Planning](#milestone-0--product-discovery-and-technical-planning) | Initial prototype baseline complete; native planning review remains | [Handoff](android-prototype-handoff.md), [architecture draft](architecture.md) |
| [1 — Android Project Foundation](#milestone-1--android-project-foundation) | In progress; M1.1–M1.3 done; M1.4–M1.6 implemented; validation partial | [P-001 agreed](requirements/P-001-kotlin-android-foundation.md); [T-001 done](requirements/T-001-project-setup.md); [worklog](worklog/T-001-2026-11-21.md); [P-002 agreed](requirements/P-002-jetpack-compose-configuration.md); [T-002 done](requirements/T-002-compose-configuration.md); [P-003 agreed](requirements/P-003-package-structure.md); [T-003 done](requirements/T-003-package-structure.md); [P-004 planning record](requirements/P-004-theme-navigation-home.md); [T-004 partial](requirements/T-004-theme-navigation-home.md); [DD-006 planning waiver](decisions/DD-006-combined-foundation-planning.md) |
| [2 — Classic Game Engine](#milestone-2--classic-game-engine) | Done and merged; engine/JVM verification complete | [P-007 agreed](requirements/P-007-classic-game-engine.md), [T-007 done](requirements/T-007-classic-game-engine.md), [worklog](worklog/T-007-2026-11-28.md), [DD-015](decisions/DD-015-classic-spawning-without-relocation.md), [PR #6 merged](https://github.com/AngeloCP-01/Snake-Math/pull/6) |
| [3 — Custom Snake Rendering](#milestone-3--custom-snake-rendering) | Implemented — acceptance partial | [T-008 worklog](worklog/T-008-2026-11-29.md), [verification](verification/T-008/README.md), [ISS-011](issues/ISS-011-renderer-native-acceptance-coverage.md), [ISS-013](issues/ISS-013-renderer-dense-frame-cost.md) |
| [4 — Classic Gameplay UI](#milestone-4--classic-gameplay-ui) | M4.1–M4.5 implemented; acceptance partial; M4.6 deferred | [T-009 worklog](worklog/T-009-2026-11-29.md), [verification](verification/T-009/README.md), [DD-018](decisions/DD-018-playable-classic-delivery-boundary.md), [DD-019](decisions/DD-019-classic-session-lifecycle-and-back.md), [P-010 agreed](requirements/P-010-classic-performance-and-anr-diagnosis.md), [T-010 approved](requirements/T-010-classic-performance-and-anr-diagnosis.md) |
| [5 — MDAS Engine](#milestone-5--mdas-engine) | Not started | No proposal/task records yet |
| [6 — MDAS Gameplay UI](#milestone-6--mdas-gameplay-ui) | Not started | No proposal/task records yet |
| [7 — Polish and Quality Assurance](#milestone-7--polish-and-quality-assurance) | Not started | No proposal/task records yet |

## How to maintain this tracker

- Update **Current position**, milestone status and record links when work changes state; update the date when progress changes.
- Use statuses **Not started**, **Planning**, **Ready for implementation**, **In progress**, **Blocked** and **Done**. Planning includes proposal/task review; Ready requires both approvals. Milestone 0 retains its explicitly limited baseline status until remaining planning is resolved.
- Check an item only after its approved task's relevant acceptance criteria pass. Link the actual `T-nnn` and worklog beside that item; partial work stays unchecked, with a short status note.
- A roadmap item ID such as `M2.1` is a stable tracking reference, not a reserved `T-nnn`. One approved task may cover several items, or an item may require several tasks. Add actual links once those files exist.
- Record proposal agreement and task approval separately in their documents. Starting/completing a milestone does not waive the two-session workflow or authorize later milestones.
- Keep unresolved bugs/debt in [issues](issues/) and link blockers here. Record outcomes/evidence in [worklogs](worklog/) and substantive decisions in [decisions](decisions/).
- The checklists retain the PRD roadmap wording. Apply the latest requirements and accepted decisions when drafting tasks: both modes wrap at borders; Classic ends only on self-hit; MDAS passes through its body and loses lives only through wrong answers. MDAS uses the agreed age-guided difficulty profiles.
- Add or revise tracker items only to reflect an agreed scope change or approved task breakdown. Progress-only changes belong here; change the PRD when product requirements change, not when a checkbox is completed.

## Milestone 0 — Product Discovery and Technical Planning

**Status:** Initial prototype baseline complete; native planning review remains.

- [x] Initial Classic/MDAS browser behavior and swipe controls reviewed. Subsequent native rules are recorded in the current PRD.
- [x] Phone portrait 12 × 16 and tablet landscape 20 × 16 board profiles documented.
- [x] Final smooth-joins v3 snake appearance approved for the browser baseline.
- [x] Design references and Android handoff prepared.

**Evidence:** [PRD roadmap](snake-math-prd.md#milestone-0--product-discovery-and-technical-planning), [handoff](android-prototype-handoff.md), [renderer contract](assets/game/path-snake/smooth-joins-v3.md), [design system](design-system/README.md).

**Still open for planning:** review remaining detailed [gameplay architecture](architecture.md) and agree per-difficulty operand/intermediate/result/distractor bounds before generator work. T-005 is separately approved; difficulty-selection placement/default/retention and shell restoration are agreed through P-005/DD-010/DD-011 but not implemented. Other screen/loading review status remains documented in the design system. Browser approval does not complete native planning/verification.

## Milestone 1 — Android Project Foundation

**Status:** In progress — M1.1 is done through [T-001](requirements/T-001-project-setup.md), with build/lint, API 34 startup, actual Studio sync and displayed IDE-version evidence in the [worklog](worklog/T-001-2026-11-21.md). M1.2 proposal [P-002](requirements/P-002-jetpack-compose-configuration.md) and task [T-002](requirements/T-002-compose-configuration.md) were separately approved by Dev on 2026-11-21. M1.2 is complete: CLI/native checks passed and Dev confirmed Studio sync/preview on 2026-11-21. See the [T-002 worklog](worklog/T-002-2026-11-21.md).

- [x] **M1.1** Create Kotlin Android project. — [T-001](requirements/T-001-project-setup.md), [worklog](worklog/T-001-2026-11-21.md).
- [x] **M1.2** Configure Jetpack Compose. — Done; build/lint, API 34 red/green and full connected tests, native font-scale check passed; Dev confirmed Studio sync/preview on 2026-11-21. [Worklog](worklog/T-002-2026-11-21.md). Approved records: [P-002 agreed](requirements/P-002-jetpack-compose-configuration.md), [T-002 approved](requirements/T-002-compose-configuration.md), [DD-004](decisions/DD-004-compose-configuration.md).
- [x] **M1.3** Establish package structure. — Done through [T-003](requirements/T-003-package-structure.md), authorized by Dev on 2026-11-21; documentation/source audit and preserved-source checks in the [worklog](worklog/T-003-2026-11-21.md).
- [ ] **M1.4** Create application theme. — Implemented; fonts/assets verified, API 23 rendering pending. [T-004 worklog](worklog/T-004-2026-11-22.md).
- [x] **M1.5** Implement navigation. — Typed shell, repeated/stale callbacks and Back verified in final 25-test API 34 suite; [evidence](verification/T-004/review-fixes.md). Mode-entry foundation remains M1.7; playable integration belongs to later milestones.
- [ ] **M1.6** Create basic home screen. — Implemented with dual-score labels and proposed tablet composition; remaining visual/rotation/Studio validation in [worklog](worklog/T-004-2026-11-22.md).
- [ ] **M1.7** Add the PLAY → mode selection → gameplay flow. — **In progress; acceptance partial:** [T-005](requirements/T-005-play-mode-gameplay-flow.md) implements the DD-009 non-playable foundation. [Worklog](worklog/T-005-2026-11-24.md), [verification](verification/T-005/README.md), [ISS-006](issues/ISS-006-t005-native-acceptance-gaps.md). Final connected tests passed; remaining device/Studio acceptance governs completion; M2–M6 retain gameplay. [T-006](requirements/T-006-bounded-mode-difficulty-flow.md) adds the approved bounded Modes/Difficulty follow-up; API 34 automation is verified; broader/manual acceptance remains partial ([worklog](worklog/T-006-2026-11-28.md)).

## Milestone 2 — Classic Game Engine

**Status:** Done and merged through [PR #6](https://github.com/AngeloCP-01/Snake-Math/pull/6), merge commit `73cb107`, on 2026-11-28. Agreed [P-007](requirements/P-007-classic-game-engine.md) and separately approved [T-007](requirements/T-007-classic-game-engine.md) define the implementation; [DD-015](decisions/DD-015-classic-spawning-without-relocation.md) governs no-relocation spawning. Assembly, all 38 JVM tests and lint passed; final review found zero actionable issues. The merged tree matches the verified PR head. [Worklog](worklog/T-007-2026-11-28.md), [evidence](verification/T-007/README.md). Inherited M1 acceptance gaps and non-blocking ISS-010 remain open; no native gameplay acceptance is claimed.

- [x] **M2.1** Implement grid system. — [T-007](requirements/T-007-classic-game-engine.md), [worklog](worklog/T-007-2026-11-28.md).
- [x] **M2.2** Implement snake movement. — [T-007](requirements/T-007-classic-game-engine.md), [worklog](worklog/T-007-2026-11-28.md).
- [x] **M2.3** Implement direction handling. — [T-007](requirements/T-007-classic-game-engine.md), [worklog](worklog/T-007-2026-11-28.md).
- [x] **M2.4** Implement apple spawning. — [T-007](requirements/T-007-classic-game-engine.md), [worklog](worklog/T-007-2026-11-28.md).
- [x] **M2.5** Implement growth. — [T-007](requirements/T-007-classic-game-engine.md), [worklog](worklog/T-007-2026-11-28.md).
- [x] **M2.6** Implement collision detection. — [T-007](requirements/T-007-classic-game-engine.md), [worklog](worklog/T-007-2026-11-28.md).
- [x] **M2.7** Implement scoring. — [T-007](requirements/T-007-classic-game-engine.md), [worklog](worklog/T-007-2026-11-28.md).
- [x] **M2.8** Write unit tests. — [T-007](requirements/T-007-classic-game-engine.md), [worklog](worklog/T-007-2026-11-28.md).

## Milestone 3 — Custom Snake Rendering

**Status:** Implemented in Session B, 2026-11-29; acceptance partial — approved [T-008](requirements/T-008-custom-snake-rendering.md), [P-008](requirements/P-008-custom-snake-rendering.md), [DD-016](decisions/DD-016-renderer-inspection-viewer.md)/[DD-017](decisions/DD-017-native-renderer-presentation-contract.md). Runtime verified `gpt-6.1-sol`/high (`sol-high`), inline. Final builds, 69 JVM tests, 62 phone instrumented tests and release exclusion pass; merged-main lint 0 errors/24 warnings (earlier implementation receipt: 26). Dev accepted appearance. [Evidence/worklog](worklog/T-008-2026-11-29.md); remaining device coverage [ISS-011](issues/ISS-011-renderer-native-acceptance-coverage.md), measured frame cost [ISS-013](issues/ISS-013-renderer-dense-frame-cost.md), minor [ISS-012](issues/ISS-012-single-cell-render-interpolation.md) and interrupted-capture anomaly [ISS-014](issues/ISS-014-renderer-black-capture-after-interruption.md) stay open.

- [x] **M3.1** Implement Canvas board. [T-008 evidence](verification/T-008/README.md)
- [x] **M3.2** Draw continuous snake body. [T-008 evidence](verification/T-008/README.md)
- [x] **M3.3** Draw snake spots. [T-008 evidence](verification/T-008/README.md)
- [x] **M3.4** Draw snake head and face. [T-008 evidence](verification/T-008/README.md)
- [x] **M3.5** Draw apples. [T-008 evidence](verification/T-008/README.md)
- [ ] **M3.6** Match the approved smooth-joins v3 snake in the current grid prototype. Appearance accepted; overall native/performance acceptance remains partial. [T-008 worklog](worklog/T-008-2026-11-29.md)

## Milestone 4 — Classic Gameplay UI

**Status:** M4.1–M4.5 **Implemented; T-009 acceptance partial**. Dev separately approved [T-009](requirements/T-009-playable-classic-gameplay.md) after [P-009](requirements/P-009-playable-classic-gameplay.md), selecting `sol-high` inline. Session B verified `gpt-6.1-sol`/high. Native appearance accepted 2026-11-30. [Worklog and remaining checks](worklog/T-009-2026-11-29.md), [verification](verification/T-009/README.md), [ISS-015](issues/ISS-015-classic-tablet-focus-anr.md). M4.6 and inherited M1/M3 gaps remain open.

**Planning inputs:** Reuse the merged Classic engine/stable move plan and native board renderer; preserve wrapped movement, DD-015 spawning, ordered render history and the existing Home/mode-entry behavior. P-009/DD-018/DD-019 agree the scoped Classic screen adaptations, swipe/loop/lifecycle and results boundary; unrelated gallery designs retain their existing review status. Verify the concrete plan against [architecture](architecture.md) and carry open M3 acceptance issues above. Proposal agreement does not replace separate task approval or authorize a rendering redesign.

- [x] **M4.1** Connect game engine to Compose. [T-009 implementation/evidence](worklog/T-009-2026-11-29.md).
- [x] **M4.2** Implement swipe gestures. [T-009 implementation/evidence](worklog/T-009-2026-11-29.md).
- [x] **M4.3** Implement score display. [T-009 implementation/evidence](worklog/T-009-2026-11-29.md).
- [x] **M4.4** Implement pause/resume. [T-009 implementation/evidence](worklog/T-009-2026-11-29.md).
- [x] **M4.5** Implement game-over screen. [T-009 implementation/evidence](worklog/T-009-2026-11-29.md).
- [ ] **M4.6** Save best score using DataStore.

## Milestone 5 — MDAS Engine

- [ ] **M5.1** Implement mathematical expression generation.
- [ ] **M5.2** Implement expression evaluation.
- [ ] **M5.3** Implement answer generation.
- [ ] **M5.4** Implement distractor generation.
- [ ] **M5.5** Implement five-life system.
- [ ] **M5.6** Implement scoring.
- [ ] **M5.7** Write unit tests.

## Milestone 6 — MDAS Gameplay UI

- [ ] **M6.1** Display mathematical question.
- [ ] **M6.2** Display three answer apples.
- [ ] **M6.3** Add numerical labels.
- [ ] **M6.4** Implement correct/wrong answer handling.
- [ ] **M6.5** Display remaining lives.
- [ ] **M6.6** Implement results screen.

## Milestone 7 — Polish and Quality Assurance

- [ ] **M7.1** Test lifecycle behavior.
- [ ] **M7.2** Improve animations.
- [ ] **M7.3** Improve swipe responsiveness.
- [ ] **M7.4** Verify different screen sizes.
- [ ] **M7.5** Improve accessibility.
- [ ] **M7.6** Optimize rendering if necessary.
- [ ] **M7.7** Finalize portfolio documentation.

## Detailed records

Records through agreed P-010, separately approved/completed T-010 and accepted DD-020 are linked above. T-007's Classic engine, T-008's renderer and T-009's playable Classic are merged with their documented acceptance limits. Earlier foundation/entry implementations remain merged with partial acceptance. T-010's bounded investigation is complete with a render-boundary finding, no app fix and inconclusive ANR/stall attribution; that does not approve later tasks or close existing product acceptance.

| Record | Folder | Template |
|---|---|---|
| Proposals and tasks | [requirements](requirements/) | [Proposal](requirements/TEMPLATE-proposal.md), [task](requirements/TEMPLATE-task.md) |
| Decisions | [decisions](decisions/) | [Decision](decisions/TEMPLATE-decision.md) |
| Issues and technical debt | [issues](issues/) | [Issue](issues/TEMPLATE-issue.md) |
| Task outcomes and handoffs | [worklog](worklog/) | [Worklog](worklog/TEMPLATE-worklog.md) |
