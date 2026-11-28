# T-006 Build bounded Modes and difficulty screens

**Owner:** Dev, implementation assisted by Codex · **Created:** 2026-11-28 · **Source:** [P-006](P-006-modes-layout-redesign.md), Dev's instruction “proceed with the task file” on 2026-11-28; [DD-012](../decisions/DD-012-bounded-entry-screen-direction.md).

**Status:** Approved by Dev on 2026-11-28: “lets sstart the implementation” with explicit `$ui-ux-pro-max` invocation. Dev directed implementation to begin in this conversation, overriding the separate-session handoff for this work. Implementation verified on API 34; acceptance partial for manual TalkBack, broader device/rotation, Studio checks. Dev approved the native appearance on 2026-11-28 and authorized commit, push and a PR against `main`; merge remains with Dev. Requested `sol-high`, runtime mapping unverified.

**Complexity / execution profile:** **Complex — recommend `sol-high`.** This changes two screens, a navigation step, shared selection lifetime, stale-action guards and recreation/process coverage. Recommended execution is inline with local Superpowers `executing-plans`, TDD and verification; one final read-only review when required by that skill. No delegated implementation or model switch is implied. Requested planning profile `sol-high`; exact main-session runtime ID/mapping unknown.

**Task-review choices (covered by Dev's T-006 approval):** primary buttons **224×56dp** including the raised lip; difficulty choices **224×48dp**; an icon Back control **48×48dp** in the header; one selected-level guidance area at every text scale; difficulty CTA **PLAY**; system Back from an MDAS placeholder returns to Difficulty. These points were covered by the explicit implementation instruction. Future material changes return to P-006 review.

**Dependencies:** T-005 merged in PR #4 (`d762d22299af6b2da22798351f8965ee0592dc42`); implementation commit `6bb7b4d`. [DD-008](../decisions/DD-008-home-fits-without-scrolling.md) governs Home; [DD-009](../decisions/DD-009-m17-navigation-foundation.md) retains non-playable destinations; [DD-010](../decisions/DD-010-mdas-entry-difficulty.md) supplies Easy/default/retention except the placement/scroll clauses superseded by DD-012; [DD-011](../decisions/DD-011-shell-process-restoration.md) retains fresh-process Home. [ISS-006](../issues/ISS-006-t005-native-acceptance-gaps.md) remains open. No inherited acceptance gap is closed by this plan.

## Requirement

**Approved fit revision, 2026-11-28:** After the compact Modes fit failure, Dev chose information dialogs. Keep the two titles, independently labeled bests and fixed actions inline; move each unchanged full mode description into a bounded, non-scrolling dialog opened by a named 48×48dp information icon beside its score. Close/system Back dismisses information and restores focus; it does not navigate or change difficulty. Use the same presentation at all sizes/scales. This supersedes this task's inline mode-description placement only; Difficulty guidance stays inline. Add dialog text-fit, dismissal and interaction coverage. [P-006 review](P-006-modes-layout-redesign.md#implementation-fit-revision--agreed-by-dev-2026-11-28), [ISS-007](../issues/ISS-007-bounded-entry-text-fit.md).

Players see both modes and their actions without scrolling; **CLASSIC** opens the Classic placeholder, while **MDAS** opens a separate bounded difficulty screen before its placeholder. Use identical dp dimensions for each button role on phones and tablets, preserving readable text, accessible selection, navigation safety, the existing forest styling and the non-playable boundary.

## Steps

**Review focus / coverage:**
- Compact width plus maximum text: exact geometry, full Medium guidance and no hidden controls — steps 2/6, `EntryControlsTest` and `DifficultyLayoutTest`.
- Selection followed by PLAY before recomposition: latest parent-flow value reaches Game — step 5, `ModeEntryNavigationTest`.
- Stale callbacks during departure/recreation: newer screen/selection remains untouched — steps 5/6, navigation and recreation suites.
- Missing parent or invalid route: recover one Modes entry without losing Home — step 5, orphan Difficulty/invalid Game cases.
- New entry tokens leaking into Home/Settings: existing bounds/title/navigation remain intact — steps 2/6/7, preserved component/Home/Settings regressions.

1. **Establish approval, baseline and dependency facts.**
   - [x] Verify explicit T-006 approval and its review choices; read P-006/DD-012 and the linked contracts. Preserve unrelated `AGENTS.md`/planning changes. Start from the merged T-005 code on a suitable feature branch; do not commit/push without authorization.
   - [x] Read local Superpowers `executing-plans`, `test-driven-development`, `verification-before-completion` and required resources; use systematic debugging for unexpected failures. Read installed `mobile-android-design` and `ui-ux-pro-max` resources, plus the design README/tokens. Record actual profile availability and mark T-006 In progress only when implementation begins.
   - [x] Confirm the baseline with `./gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain --no-daemon`. Derive JDK/SDK/cache setup from README. Preserve all runtime/toolchain versions.
   - [x] Inspect the resolved Lifecycle version with `./gradlew.bat :app:dependencyInsight --dependency lifecycle-runtime-compose --configuration debugRuntimeClasspath --console=plain --no-daemon`. Add an explicit catalog alias `lifecycle-runtime-compose` and `implementation(libs.lifecycle.runtime.compose)` at that **already resolved** version so the host can use `collectAsStateWithLifecycle()`. Verify the resolved version is unchanged; do not choose a version from an unrelated cached artifact or introduce Navigation 3, Hilt or Material. No dependency installation occurs in Session A.

2. **Add fixed entry controls without changing Home controls.**
   - [x] Add failing `EntryControlsTest` cases before implementation: CLASSIC and MDAS each measure **224×56dp** at phone/tablet widths and font scales 1.0/1.5/2.0; the total bound includes the lip. Bounds remain identical while pressed/released; labels remain whole and non-overflowing. A Back icon measures **48×48dp**, has a meaningful accessible name and dispatches once per click. Use minimal compiling declarations to reach behavioral red; compiler failures do not count.
   - [x] Create `EntryPrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier)` and `EntryBackButton(contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier)` in `core/ui/components/EntryControls.kt`. Add theme tokens `entryPrimaryWidth = 224.dp`, `entryPrimaryHeight = 56.dp`, `entryChoiceWidth = 224.dp`, `entryChoiceHeight = 48.dp`, `entryBackSize = 48.dp` and `entryAction = displayStyle(20, 24)`.
   - [x] Preserve the lime gradient, rounded shape and raised lip, but draw press feedback inside stable outer bounds. Back uses a native drawn/vector arrow, not new raster art. Keep touch areas inside allocated, non-overlapping bounds. No width/height growth, text auto-shrinking, ellipsizing or system-font override to hide overflow. Leave `PrimaryButton`, `PillButton` and Home typography/sizing unchanged.
   - [x] Run `:app:connectedDebugAndroidTest` filtered to `com.acp.snakemath.core.ui.components.EntryControlsTest` and observe green. Also run Home/component regressions after the theme additions. Record both red and green results under T-006 evidence.

3. **Replace Modes content with a bounded two-choice composition.**
   - [x] Update `ModesScreenTest` first. Assert labels/actions **CLASSIC** and **MDAS**, correct independent injected bests **120**/**340**, unavailable descriptions for null scores, exact callbacks, and absence of inline Easy/Medium/Hard controls. Reuse the existing interface while changing assertions, then refactor the signature after the behavioral red is observed.
   - [x] Use `ModesUiState(classicBest: Int? = null, mdasBest: Int? = null)` and `ModesScreen(state: ModesUiState, onClassic: () -> Unit, onMdas: () -> Unit, onBackHome: () -> Unit, modifier: Modifier = Modifier)`. Remove the selection property/callback from this screen. Selection moves to the route owner in step 5.
   - [x] Update affected host/test/preview call sites in the same compiling change; retain current guarded routing temporarily until step 5 replaces the MDAS path. Update the Modes layout fixture to the new signature before its focused tests compile. Do not claim the old inline-selection navigation suite is green during this intermediate slice.
   - [x] Keep “Modes” as the accessible identity/header. Show **CLASSIC APPLE**, **MDAS LEARNING**, each labeled best and the two fixed controls. Retain wrap-aware Classic guidance and the current MDAS learning copy from resources. Use stacked phone cards and two tablet columns when actual safe width/height permit. Compact decoration and gaps before compromising essential text; use a bounded root with no scroll modifiers or lazy containers.
   - [x] Put the accessible **Back to Home** arrow in the header rather than a footer action below the cards. Preserve 16dp outer gutters, the 4dp spacing grid and forest/cream/gold/lime tokens. Add phone/tablet/enlarged-text previews with sample/unavailable scores and empty callbacks. Run focused presentation tests to green.

4. **Build the bounded difficulty screen.**
   - [x] Add `DifficultyScreenTest` before content: all three labels and exactly one selected level, visible non-color selection cue, one matching callback, and no start on selection alone. Inject HARD and verify its full guidance. PLAY and Back dispatch distinct events. Observe missing-content/behavior red against a minimal boundary, then implement.
   - [x] Create `DifficultyUiState(selectedDifficulty: MdasDifficulty = EASY)` and `DifficultyScreen(state: DifficultyUiState, onDifficultySelected: (MdasDifficulty) -> Unit, onPlay: () -> Unit, onBackToModes: () -> Unit, modifier: Modifier = Modifier)` in `feature/difficulty/`.
   - [x] Use header **Difficulty**, accessible Back to modes arrow, three **224×48dp** selectable rows and a **224×56dp PLAY** action. All three names stay visible. Show one shared guidance area for the selected level at every scale: Easy — “Ages 6–7 · Addition and subtraction”; Medium — “Ages 8–9 · Addition, subtraction, multiplication and exact division”; Hard — “Ages 10–12 · Mixed operations and order of operations”. Preserve this full copy and no age field/gate.
   - [x] Use radio-group/selected semantics and a visible check/radio shape as well as color. The selected detail area can reflow into the available space; selecting a level must not change control dimensions, move PLAY/Back out of view, start a round or create navigation entries. No scrolling, timers or gameplay. Add themed previews for each level and constrained/enlarged layouts; run presentation tests to green.

5. **Integrate the separate route and a single selection owner.**
   - [x] Add navigation tests with real content first: CLASSIC → `Game("CLASSIC", null)`; MDAS → Difficulty without Game; fresh Easy; all three selections followed by PLAY yield exact MDAS config. Capture selection and PLAY callbacks and invoke them in the same UI turn: the latest selected level must win. Record behavioral red before wiring.
   - [x] Add `@Serializable data object Difficulty` beside existing routes. Store one `MdasDifficulty` value in the **Modes NavBackStackEntry's SavedStateHandle**, key `mdas_entry_difficulty`, initialized to EASY through `getStateFlow`. Both destinations use that same parent handle. The Difficulty boundary collects its StateFlow with `collectAsStateWithLifecycle()` and passes immutable `DifficultyUiState`/callbacks; PLAY reads the flow's current `.value` at action time. No second remembered copy, persisted preference, game ViewModel or repository.
   - [x] Difficulty selection writes only while its originating Difficulty entry is current and its composition is active. Retain existing disposal/current-entry guards for every start, selection and return. Fetch the existing Modes parent for Difficulty; an orphan Difficulty route recovers to exactly one Modes entry above the original Home, with fresh Easy, without crashing or inventing a Game configuration.
   - [x] Use this review contract: Modes Back → Home; Difficulty Back/system Back → Modes; Classic system Back → Modes; MDAS system Back → Difficulty. Existing explicit placeholder **Back to modes** pops to Modes (removing intervening Difficulty); **Home** pops non-inclusively to the original Home and discards the visit. Invalid Game routes still return to one Modes entry. No new placeholder controls or fake gameplay.
   - [x] Treat MDAS system Back → Difficulty as the normal entered-through-Difficulty path. A valid Game route injected without that step must still have a safe return to Modes/Home; do not manufacture a difficulty visit or duplicate Home to fake a missing back-stack entry. Pin this defensive case alongside orphan/invalid route tests.
   - [x] Keep the parent-owned selection when returning from Difficulty, either placeholder, or across ordinary Activity recreation. Returning Home removes the Modes parent/handle; next PLAY has Easy. A new process still starts Home through the unchanged DD-011 gate. After task approval, record the accepted MDAS system-Back change in a linked decision superseding only that DD-009 clause; do not rewrite its historical rationale.
   - [x] Extend `ModeEntryNavigationTest` and existing regressions: each Back path; Hard → Back → Classic → Modes → MDAS retains Hard; repeated same/mixed starts and return/Home callbacks; stale selection/start/Back from departed entries; invalid Game and orphan Difficulty recovery; no duplicate Modes/Difficulty/Game or lost Home. Update only interactions/assertions affected by the reviewed flow and new labels. Run focused navigation tests green.

6. **Prove fixed size, no-scroll fit and framework restoration.**
   - [x] Change layout tests to fail on any scroll semantics. Cover **320×568**, **390×844** portrait and **1024×768dp** landscape at **1.0/1.5/2.0** text scales, applying safe insets once. Test both Modes score states and each selected difficulty, especially Medium's long description. Pin exact control dp sizes, full unclipped containment, complete text layout, separation of siblings/targets and header/PLAY reachability without scrolling. Reuse T-004's real text/unclipped helpers; do not accept clipped semantics as visibility.
   - [x] Run the compact/max-text layouts early, before calling the screens complete. If essential content fails, first reduce optional decoration/spacing or reflow within the proposed layout. Do not resize approved controls, hide required choices, shorten approved guidance, shrink system text or add scrolling. If the native layout still fails, stop dependent integration, record the failing case, and return a concrete design revision for review; the task stays partial rather than silently changing policy.
   - [x] Extend `NavigationRecreationTest` before restoration wiring changes: Difficulty/Hard; MDAS/Hard with system Back restoring Difficulty/Hard; Modes after a Hard selection; Classic with underlying Hard; Settings and captured pre-recreation callbacks. Use real `ActivityScenario.recreate()` and assert retained screen/config/selection. Verify invalid or departed callbacks cannot affect a newer entry. Observe red and green for the changed contracts, then run all existing JVM/presentation/navigation tests.
   - [x] Verify real maximum Android system font (200% on API 34+) separately from injected layout density. Capture Modes, Difficulty/Hard, the longest Medium guidance, and the preserved Home on supported phone/tablet configurations. Record actual API, density, font, safe bounds and orientation; browser/preview evidence is supplementary. Launch/restart emulators through Studio's Running Devices window so Dev can see them.
   - [x] Extend the saved-task process script to cover Difficulty/Hard as well as Modes after choosing Hard and MDAS/Hard. Preserve T-005's saved STOPPED state, old-PID-dead and retained-task preconditions with background `am kill`; relaunch must show Home, then fresh MDAS difficulty/Easy. Never substitute force-stop/cold launch for process-restoration proof. Restore changed settings; fix the inherited capture helper's unset-font-scale cleanup if reusing it, deleting an originally unset key rather than writing `null`.

7. **Run final checks and write actual evidence.**
   - [x] Run `./gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug --console=plain --no-daemon`, then `:app:connectedDebugAndroidTest` on the Studio-visible stable device. Use separate class-filter runs where needed; verify each intended class actually executed. Archive final test XML/counts, build/lint output, meaningful red/green and process/layout receipts under `docs/verification/T-006/README.md`.
   - [x] Self-review the actual diff against P-006/DD-012 and the single primary reference below. Apply the execution skill's required final read-only review, resolve material findings and rerun affected checks. Keep document review, preview/browser checks, native finite-layout tests and actual device/Studio acceptance distinct.
   - [x] Write the dated worklog from its template; carry forward Session A research/planning/review accounting, requested versus confirmed profiles and unknown measurements. Update task checkboxes, tracker, relevant decision links and ISS-006 coverage honestly. Keep unperformed Studio/rotation/device checks open and result partial. No automatic commit/push/release is implied.

## Definition of done

- [x] T-006 is explicitly approved, with Dev's same-conversation implementation override, including its highlighted review choices; proposal/decision links and execution profile are recorded.
- [x] Modes shows both independent score labels, exact **CLASSIC**/**MDAS** actions and accessible Back without scrolling. The MDAS selector is absent from Modes.
- [x] Difficulty has all three selectable levels, exactly one visible/announced selection, the selected level's complete guidance and separate PLAY/Back actions. Selection alone does not navigate.
- [x] Primary controls are exactly **224×56dp**, choices **224×48dp**, Back **48×48dp**, identical per role across phone/tablet and stable while pressed. Labels fit at supported text sizes; no targets overlap or shrink below 48dp.
- [x] Both screens pass all nine size/font profiles with no scroll semantics, no clipped/truncated required text and fully contained controls. Real 200% native-font checks are evidenced separately.
- [x] The reviewed Back paths, parent selection retention, fresh-visit Easy, same-turn latest selection, repeated/stale callbacks, invalid Game and orphan Difficulty recovery pass without duplicate entries or lost Home.
- [x] Real Activity recreation retains the separate screen and level; saved-task relaunch in a new process starts Home then Easy. Process/dependency/native test evidence is explicit.
- [x] Home, Settings, non-playable content, pure entry parser and DD-011 gate remain protected by their regressions. No unrelated gameplay/persistence work is introduced.
- [ ] Final build/JVM/lint/connected checks pass against delivered source. Evidence/worklog/tracker reflect actual results; unavailable device/Studio/rotation acceptance remains open and keeps the result partial.

**Acceptance note:** Dev approved the native appearance on 2026-11-28 ("ive check it and this looks good") and authorized commit, push and a PR against `main`. Build, six JVM tests, lint, all 52 API 34 native tests, real 200% captures and four saved-task checks passed. The final composite item remains partial for manual TalkBack and inherited ISS-006 device/rotation/Studio coverage. [Actual evidence](../verification/T-006/README.md), [worklog](../worklog/T-006-2026-11-28.md).

## Existing behaviour that must not change

- No-scroll Home, `0.8.em` multiline title, responsive mascot, both labeled unavailable bests, bundled assets/fonts, raised controls and 16dp gutters. Do not reduce Home control sizes to match the new entry controls.
- Native phone portrait/tablet landscape policy, fixed round profiles for future gameplay, string resources and minimum 48dp touch targets.
- Classic has no difficulty; MDAS uses exact Easy/Medium/Hard configuration. Ages remain guidance, not eligibility rules. Invalid Game input is rejected by the pure parser.
- Non-playable placeholders still say **Gameplay is not available yet.**, with their explicit Back to modes/Home controls. Settings stays its existing placeholder.
- One authoritative selected level per Modes visit, ordinary recreation retention, Home discard, and fresh-process Home. No persisted last-used setting.

## Files and lines that matter

Paths are exact planned files; no speculative line numbers are assigned to new content.

| Action | File(s) | Responsibility |
|---|---|---|
| Modify | `gradle/libs.versions.toml`, `app/build.gradle.kts` | Explicit Lifecycle Compose collection dependency at the already resolved version only |
| Create | `app/src/main/java/com/acp/snakemath/core/ui/components/EntryControls.kt` | Stable fixed-size entry action and accessible Back controls |
| Modify | `app/src/main/java/com/acp/snakemath/core/ui/theme/Dimens.kt`, `app/src/main/java/com/acp/snakemath/core/ui/theme/Type.kt` | Entry-specific sizes/type; retain existing Home tokens |
| Modify | `app/src/main/java/com/acp/snakemath/feature/modes/ModesUiState.kt`, `app/src/main/java/com/acp/snakemath/feature/modes/ModesScreen.kt` | Bounded two-mode presentation without inline selection |
| Create | `app/src/main/java/com/acp/snakemath/feature/modes/ModeInformation.kt` | Agreed full-copy information dialogs and bounded content |
| Create | `app/src/main/java/com/acp/snakemath/feature/difficulty/DifficultyUiState.kt`, `app/src/main/java/com/acp/snakemath/feature/difficulty/DifficultyScreen.kt` | Stateless bounded difficulty content and previews |
| Modify | `app/src/main/java/com/acp/snakemath/app/navigation/Destinations.kt`, `app/src/main/java/com/acp/snakemath/app/navigation/SnakeMathNavHost.kt` | Difficulty route, parent SavedStateHandle ownership, guarded actions and reviewed Back paths |
| Modify | `app/src/main/res/values/strings.xml` | Exact labels, header/Back descriptions and guidance resource reuse |
| Create | `app/src/androidTest/java/com/acp/snakemath/core/ui/components/EntryControlsTest.kt`, `app/src/androidTest/java/com/acp/snakemath/feature/difficulty/DifficultyScreenTest.kt`, `app/src/androidTest/java/com/acp/snakemath/feature/difficulty/DifficultyLayoutTest.kt` | Fixed geometry, independent callbacks, selection and bounded layout |
| Modify | `app/src/androidTest/java/com/acp/snakemath/feature/modes/ModesScreenTest.kt`, `app/src/androidTest/java/com/acp/snakemath/feature/modes/ModesLayoutTest.kt` | New labels and no-scroll/exact-size acceptance |
| Modify | `app/src/androidTest/java/com/acp/snakemath/app/navigation/ModeEntryNavigationTest.kt`, `app/src/androidTest/java/com/acp/snakemath/app/navigation/SnakeMathNavigationTest.kt`, `app/src/androidTest/java/com/acp/snakemath/app/navigation/NavigationRecreationTest.kt` | Route, lifetime, stale/repeated action and recreation contracts |
| Preserve/run | Existing `feature/home/`, Home/component tests, `app/src/test/`, `app/navigation/ShellRestorationPolicy.kt` and `app/MainActivity.kt` | Regression boundaries; no process-gate or engine changes planned |
| Create | `docs/verification/T-006/README.md`, `docs/verification/T-006/verify_process_restart.ps1`, `docs/verification/T-006/capture_native.py` and referenced receipts | T-006 evidence and corrected setting restoration; retain T-005 history |
| Update/create | This task, tracker, README, `docs/worklog/T-006-<actual-date>.md`, linked decisions/issues as needed | Verified result and handoff |

## Reference

**One primary image:** [phone Modes reference](../design-system/previews/phone-modes.png). It governs the forest backdrop, cream hierarchy, distinct rounded cards, gold bests and raised lime action treatment. It is a historical styling reference, not an approved image of the new Difficulty screen.

Written adaptations govern: **CLASSIC / MDAS** labels, identical fixed controls, unavailable live bests, no scrolling, Back in the header and a separate Difficulty destination. Difficulty reuses the same visual language with three fixed choice rows and one full selected-guidance area. No screenshot becomes a runtime asset; no new mockup or native fit has been approved/verified in Session A.

Read [P-006](P-006-modes-layout-redesign.md), DD-008–DD-012, design-system README/tokens, architecture §5, T-005 verification and ISS-006. Context7 checked official [navigation/lifecycle integration](https://developer.android.com/develop/ui/compose/libraries) and [saved UI state](https://developer.android.com/develop/ui/compose/state-saving) during planning; examples using Hilt or Navigation 3 do not authorize adopting them. The lifecycle version must come from the actual resolved project graph, not the multi-version local cache.

**Local skill handoff:** Superpowers 7.0.1 under `C:/Users/ThinkPad/.codex/plugins/cache/openai-curated-remote/superpowers/7.0.1/skills/`; design skills under `C:/Users/ThinkPad/.agents/skills/mobile-android-design/` and `.../ui-ux-pro-max/`. Instructions/resources were readable and UX searches ran in Session A. Design skill revisions and exact runtime mapping are unknown. Session B must verify its own availability.

**Accounting handoff:** One known contributing planning conversation on 2026-11-28 includes research, two research/builder contexts requested as `gpt-6.2-sol`/high, user flow/label/size choices and task drafting. Contexts are not additional user conversations. Whole-unit sessions/corrections/rework/waits/limits remain unknown; retain the known minimum and requested-versus-confirmed distinction in the implementation worklog.

## Out of scope

- Implementing during Session A, treating a task draft as approval, automatic commits/pushes or release.
- Restyling every app screen in this task. The global no-scroll/fixed-size preference guides later scoped work; Home, Settings and placeholders retain their existing visuals/controls here.
- Gameplay engines/rendering, mathematics bounds, rounds, pause/results, DataStore/bests/settings, new raster assets, new fonts/palette, themes or loading motion.
- Navigation 3/Hilt/Material migration, arbitrary dependency upgrades, extra modules or a new Activity/process architecture.
- Hiding overflow by clipping, scrolling, reducing touch targets or defeating the player's font setting; closing inherited acceptance gaps without evidence.
