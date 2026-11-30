# T-009 publication review — 2026-11-30

Dev authorized review, then commit/push/merge to main if verification passes, followed by P-010 proposal review. Base is `4e0107fdc64e86c0af735a04e08b112bfa0d4d9f` (local main and fetched origin/main). The implementation was uncommitted, so both reviews covered `git diff <base>` **and** the untracked app files; a commit-only diff would omit most of T-009.

Two independent read-only review contexts were requested as `gpt-6.2-sol`/high; executed identities are independently unverified. The main publication-review runtime is unknown. The originating Session A conversation resumed for this review after the separate implementation conversation; review contexts/turns do not add user sessions.

## Standards

1. **Medium — density-dependent native gestures.** Fixed 60px motions could remain below the production 16dp threshold on higher-density hosts; the board-origin test could stay READY. Gestures now use 24dp-equivalent motion and explicitly assert RUNNING. The layout test also verifies cell aspect ratio after its frame/clearance. The focused 21-case native run passes; the complete final suite is reported separately in the publication index.
2. **Low — contradictory status records.** Current-focus copy still listed appearance unresolved and DD-009 still said implementation had not started. Both are corrected against the recorded implementation/appearance acceptance, without closing compatibility/performance gaps.
3. **Low — shared UI placement.** The common card used by Pause/results now lives in `core/ui/components/GameOverlayCard.kt`; feature composables retain their callbacks/content. This is a placement-only extraction covered by the final screen/overlay regressions.
4. **Heuristic — duplicated device classifier.** The same small `smallestScreenWidthDp >= 600` policy appears at Activity orientation and initial round construction. No disagreement was observed. A shared classifier was not introduced as unrelated abstraction; revisit if the policy changes. This is a nonblocking review suggestion, not an accepted gameplay change.
5. **Heuristic — weak square-board assertion.** Static layout coverage previously asserted only containment/minimum height; it now verifies horizontal/vertical cell size using both production profiles. Existing production-profile metadata remains separate native classification evidence.

The standards reviewer rechecked the density, real RUNNING assertion, aspect and root-coordinate correction and found no remaining actionable issue in those changes. Native results belong to the parent verification receipts, not the review context.

## Spec

1. **P2 — slow transition could catch up on a single wake.** The old loop anchored the next interval before engine/history work. A controlled clock jump during replacement apple selection reproduced an unintended second cell: [failing assertion](slow-commit-red.xml), [RED task log](slow-commit-red.log). The loop now computes the transition/history, then samples the next interval anchor. The test also pins the following 239/240ms boundary. This enforces DD-019 rather than changing the tick duration.
2. **P2 — board relocation could inject a held-drag turn.** The old input tracker stored local positions while live resizing could recenter the board. [Native RED](../publication-resize-red.log) reproduced “Board movement alone cannot queue a turn.” Both origin/current positions now use `LayoutCoordinates.localToRoot`; the new regression verifies no phantom turn and a subsequent real turn. This covers movement within one Compose root, not a claim about OS window motion. Context7 checked the official [coordinate conversion contract](https://developer.android.com/reference/kotlin/androidx/compose/ui/layout/LayoutCoordinates).
3. **P3 — terminal Retry/stale Home evidence gap.** Existing tests exercised Pause Restart, not the exact results Retry case. A new real-owner route test reaches GAME_OVER, captures its HOME callback, invokes TRY AGAIN and replays the old callback. It asserts a fresh READY identity/config/score/plan. This passes in the focused 21-case run; the extracted [Retry READY capture](retry-ready.png) is a real native synthetic fixture, not an ordinary starting pose.
4. **P3 — appearance status drift.** Corrected as above; appearance acceptance remains distinct from responsiveness acceptance.

The spec reviewer rechecked the three focused code/test changes and found no remaining implementation defect in that scope. No unsolicited runtime capability was identified. This is not blanket approval of incomplete acceptance.

## Verification and preserved limits

Fresh build/debug-test assembly/JVM/lint and native results will be indexed in [publication README](README.md) before publication. The known API23 gap, long emulator 100% jank, unresolved focus ANRs and failed final measurement screenshot remain open. Opt-in diagnostic assumptions are not product passes; historical measurement failures are not silently retried or relabeled. The two large diagnostic logs are preserved as hash-verified [gzip receipts](../diagnostics/README.md).

Original review totals: Standards **3 documented findings + 2 heuristics**; Spec **4 findings**, including two P2 code defects. Focused source rechecks found no remaining actionable issue in the corrected paths; the optional classifier suggestion and disclosed acceptance limits remain.
