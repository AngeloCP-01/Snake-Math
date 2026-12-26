# Snake & Math — Agent Guide

## Project Identity
- **App:** Snake & Math — native Android Snake game with Classic Apple and Math Fruits modes. The name is final ([DD-067](docs/decisions/DD-067-final-app-name.md)). Math Fruits was called MDAS Learning until 2026-12-24 ([DD-058](docs/decisions/DD-058-math-fruits-name.md)); code, storage and older records still say MDAS.
- **Stack:** Kotlin, Jetpack Compose, Compose Canvas, MVVM, StateFlow, Coroutines, Preferences DataStore, JUnit and Compose UI Testing.
- **Structure:** One Android application module initially; keep the game and math engines independent of Android and Compose.
- **Scope:** Local best scores and minimal settings. Backend, accounts, cloud sync, ads, real-money purchases and multiplayer are outside the initial release. Coins, snakes and boards were approved on 2026-12-24 ([DD-062](docs/decisions/DD-062-coins-snakes-boards.md)), starting with the grass board trial.
- **Product source:** Read `docs/snake-math-prd.md` and `docs/android-prototype-handoff.md` before implementation. The tracker and approved task determine the authorized scope; historical browser handoffs do not replace the session approval gates.
- **Shared instructions:** This file applies to Codex and Claude. `CLAUDE.md` imports it; maintain project guidance here.
- **Workflow:** Follow the Superpowers skills and Session Protocol. Session A plans and obtains approvals, Session B implements and tests, then Session A reviews, independently tests and writes the worklog. Repository templates determine document format and location.
- **Development approach:** Before planning or implementing, read and follow the PRD's [Development Approach](docs/snake-math-prd.md#development-approach). It applies to both session types, every model and any delegated agent; the documentation workflow supplements it.

## Current State
- Product discovery and the browser gameplay/smooth-joins v3 snake baseline are complete. Native foundation/Home/navigation exist through T-004; build/lint and API 34 evidence are recorded, with broader device/Studio acceptance still partial. Use the tracker and T-004 worklog for exact coverage.
- The prepared design system is in `docs/design-system/`. Home styling and the moving snake are approved; the seven-screen gallery and loading motion remain proposals awaiting review.
- **Progress source:** `docs/task-tracker.md` contains the roadmap checklists, current milestone, active work and evidence links. Read it to choose the next approved scope; initialize incrementally rather than implementing the whole roadmap at once.
- Architecture is documented in `docs/architecture.md`, with embedded PNG diagrams and editable sources in `docs/diagrams/architecture-figures/`. The interactive component map is optional. Read the architecture before task planning; the tracker and worklogs establish current implementation and approval status.
- The Session Protocol below governs proposal agreement, separate task approval and later implementation. Dev agreed M1.7 proposal P-005 on 2026-11-24; DD-009–DD-011 record its non-playable destination boundary, inline difficulty/default/retention and fresh-process Home policy. Dev separately approved T-005 on 2026-11-24 and selected `sol-medium` for this task, overriding its earlier `sol-high` recommendation without changing scope/verification. Implementation belongs in a new Session B; the general routing table is unchanged. T-004's scoped planning waiver does not carry forward.
- Both modes are playable since T-027 (2026-12-24). DD-009's non-playable destinations are history.
- Home has one card for each mode with its fruit, name, best score and play button ([DD-069](docs/decisions/DD-069-modes-on-home.md)). There is no PLAY button and no mode screen any more.
- Preserve T-004's bounded no-scroll Home and tighter multiline title (`0.8.em` line height), native controls and current styling. DD-008 and the T-004 worklog supersede older fixed-spacing/scrolling Home references. Best scores are saved on the device since T-026; a dash means the file could not be read.
- MDAS difficulty is selectable: Easy guides ages 6–7, Medium 8–9, Hard 10–12. Read PRD Section 2.2 for skills/operator limits; use the number ranges in [DD-040](docs/decisions/DD-040-mdas-number-ranges.md). Automatic progression remains deferred.
- Native movement supersedes the browser's collision rules: both modes wrap across borders; Classic ends on self-collision only; MDAS passes through its body and loses lives only on incorrect answers.
- Inspect the working tree and build files at session start. Update progress in the tracker; keep this section as project context and pointers. Record actual checks rather than claiming browser evidence validates Android.

## Emulator workflow
- Launch and restart emulators through Android Studio so Dev can see them in the **Running Devices** tool window (Dev, 2026-11-28).
- If Studio's UI cannot be controlled by available tools, ask Dev to launch the device from **Running Devices → +** or Device Manager, then use ADB to install and run the app on that device.
- Confirm the emulator is visible in Studio before reporting that workflow complete; an ADB connection or captured device screenshot alone does not prove Studio visibility.

## Architecture Rules (ENFORCED)
1. **MVVM with separate engines:** Compose UI → ViewModel → pure Kotlin game/math logic; ViewModels use repositories for preferences. Keep abstractions proportional to the feature.
2. **Core logic:** `core/model/`, `core/game/` and `core/math/` contain immutable models, movement, collisions, spawning, scores, lives and arithmetic. No Android, Compose, resources or persistence dependencies.
3. **UI:** `feature/` contains screens and ViewModels. `core/ui/` contains theme, reusable components and drawing. Composables forward events and render state; they do not decide gameplay outcomes.
4. **Data:** `data/preferences/` owns Preferences DataStore. Put repository contracts used by ViewModels in `data/repository/` alongside implementations initially; those contracts expose plain Kotlin values/Flow, not DataStore types. Engines never depend on this layer.
5. **State:** ViewModels expose immutable `StateFlow<UiState>`; screens collect with `collectAsStateWithLifecycle()`. Keep mutable state private and inject randomness/time where deterministic tests require them.
6. **Navigation:** Single Activity and Compose navigation; Home → Classic, or Home → level → Math Fruits. Pause, retry and results preserve the selected mode. Reuse the established routing approach once initialized.
7. **Loop:** One coroutine-driven logical loop per session. Pause on backgrounding, require explicit resume, cancel on ViewModel clearance and avoid catch-up ticks or duplicate restart loops. Frame interpolation is visual only.
8. **Input:** Swipes only. Queue up to two valid turns, reject reversals against the last queued direction and apply turns at cell boundaries. First swipe starts a ready round. Calibrate browser pixel thresholds for native density.
9. **Board:** Phones use 12 columns × 20 rows in Classic ([DD-065](docs/decisions/DD-065-classic-board-12x20.md)) and 12 × 16 in Math Fruits, in portrait; tablets use 20 × 16 in landscape across all screens. Fit square cells, select a profile at session creation and keep it fixed during the round. Verify native device classification and orientation behavior.
10. **Rendering:** Canvas consumes snapshots plus interpolation; grid cells determine collisions. Use one rounded route for a continuous shaded body, tapered tail and feathered atlas head. Cache prepared artwork outside drawing; follow the v3 specification.
11. **Gameplay:** Both modes wrap across all borders. Classic has one apple (+10, one-cell growth). [DD-037](docs/decisions/DD-037-classic-cricket-rewards.md) adds occasional crickets (+20 points since [DD-064](docs/decisions/DD-064-cricket-points.md), two growth units spent one per successful move; each board shows its own food and critter, look only, [DD-066](docs/decisions/DD-066-food-and-critter-per-board.md)) under [DD-038](docs/decisions/DD-038-classic-ambient-board.md). Only self-collision ends Classic in a loss. Filling the board completes it. MDAS starts with five lives and three answer apples. Correct: +10/growth/next question. Wrong: lose a life/no growth/next question. MDAS passes through its own body without pausing, resetting or losing lives; only incorrect answers can reduce lives to zero and end the round.
    Coins ([DD-062](docs/decisions/DD-062-coins-snakes-boards.md)): only the gold coin gives coins, 5 in both modes, without points or growth ([DD-070](docs/decisions/DD-070-only-gold-coins-pay.md)). Amounts live in `CoinValues`. Coins buy snakes (T-041) and boards (T-042) in the shop: `SnakeSkin` and `BoardTheme` hold ids and prices, `SkinLook` and `BoardLook` the looks, `boardColors` and `BackdropScenes` the colours and scenery around the board on the game screen only (T-044), and `CoinRepository` saves coins, everything owned and what is in use together.
12. **Math and spawning:** Generate from the round's MDAS difficulty profile in PRD Section 2.2; age bands guide selection without age entry. Retry retains difficulty. Integer operands, exact division, standard precedence and equal-precedence left-to-right evaluation. One correct value, two distinct distractors, shuffled positions, no timer. Wrap coordinates before Classic collision/collection checks. Classic randomly spawns on any unoccupied cell, preserves the snake's pose and applies its vacating-tail exception; [DD-015](docs/decisions/DD-015-classic-spawning-without-relocation.md) rejects reachability filtering and automatic relocation. MDAS body cells are traversable; prefer body-free answer positions but allow body overlap if needed, keeping three distinct apples away from the head and labels readable. Never reset MDAS because of body overlap or coverage.
13. **Persistence:** Separate Classic/MDAS best scores and settings in Preferences DataStore. Active rounds stay in memory. Add use cases or dependency-injection libraries only when concrete needs justify them.

## File Organization
Use the PRD's package layout under the application namespace selected at initialization:

```text****
app/src/main/java/<package>/
├── app/
│   ├── MainActivity.kt
│   ├── SnakeMathApp.kt
│   └── navigation/
├── core/
│   ├── model/
│   ├── game/
│   ├── math/
│   └── ui/
│       ├── theme/
│       ├── components/
│       └── drawing/
├── data/
│   ├── preferences/
│   └── repository/
├── feature/
│   ├── home/
│   ├── game/                     # Shared game owner/host and pause overlay
│   ├── classic/
│   ├── mdas/
│   ├── settings/
│   └── results/
└── MainApplication.kt             # Only if application-wide setup needs it
```

Mirror relevant packages in `app/src/test/` and `app/src/androidTest/`. Bundle fonts in `res/font/`; approved PNGs belong in `res/drawable-nodpi/`. Create files when needed rather than filling this tree with empty classes.

Project records use the existing templates; read the relevant template before drafting a document. Preserve its sections, replace placeholders and sample content with Snake & Math facts, and choose the next unused ID after inspecting the folder.

| Record | Location/template | Purpose |
|---|---|---|
| Progress tracker | `docs/task-tracker.md` | PRD roadmap checklist, milestone/task status, current focus and links to supporting evidence |
| Proposal `P-nnn` | `docs/requirements/TEMPLATE-proposal.md` | Interview-informed problem, hypothesis, MVP scope, options, recommendations, success criteria and uncertainties |
| Task `T-nnn` | `docs/requirements/TEMPLATE-task.md` | Approved proposal broken into implementable work with steps, checkable definition of done, preserved behavior, exact files, references and exclusions |
| Decision `DD-nnn` | `docs/decisions/TEMPLATE-decision.md` | Each substantive product/engineering choice: alternatives, chosen option, rationale and consequences |
| Issue/debt `ISS-nnn` | `docs/issues/TEMPLATE-issue.md` | Bugs, technical debt and known limitations with symptoms, cause or `unknown`, recognition clues, workaround and related records |
| Worklog | `docs/worklog/TEMPLATE-worklog.md` | Actual task result, changed files, decisions, unresolved work, verification pointers and next-session handoff |

Create filled records beside their templates, e.g. `P-001-android-foundation.md`, `T-001-project-setup.md`, `DD-001-application-id.md`, `ISS-001-<topic>.md` and `docs/worklog/T-001-YYYY-MM-DD.md`. Templates are reusable sources, not status trackers; leave them unchanged unless the user requests template changes. Link records by ID and path; use an `FR-nnn` only if that requirement actually exists. The tracker carries the PRD's milestone order and owns ongoing progress; proposals/tasks refine it. Keep routine status/checkbox updates out of the PRD; edit the PRD only when requirements change.

## Documentation Diagrams
- Use the locally installed `diagram-design` skill for new or redrawn documentation diagrams. Embed finished **PNG images directly in Markdown** so they are readable in Android Studio's document preview. Mermaid may be retained as optional source; an external viewer or browser must not be required to read the diagram. Interactive HTML versions are optional supplements.
- Keep images and editable HTML/SVG sources together under `docs/diagrams/<topic>/`, with matching descriptive basenames and regeneration instructions. Update sources and exports together; use relative image paths and meaningful alt text in Markdown.
- Use the established forest/cream documentation styling, readable labels and offline system or bundled fonts. Documentation typography does not replace the application's approved design system. Split dense diagrams into focused figures instead of shrinking text.
- Preserve components, relationships, fields, guards, message order and proposal/approval status when redrawing. Record any split, abbreviation, merge or omission in the accompanying diagram README; a visual conversion does not approve architectural or product changes.
- Before delivery, run the skill's applicable accessibility/layout/connector checks, inspect the rendered images for readable text and traceable arrows, and verify image links and exports. Keep diagram validation distinct from native Android verification.
- For requested diagram creation or presentation-only conversion, proceed with the established style without separate style or per-diagram approval prompts (Dev confirmed 2026-11-21). Product/scope changes and implementation retain their existing approval gates.

## Coding Conventions
- Kotlin only. PascalCase types/composables, camelCase functions/properties, SCREAMING_SNAKE_CASE constants; descriptive names tied to game concepts.
- Screen content receives state and callbacks; obtain ViewModels at navigation boundaries. Keep previews independent of repositories and live loops.
- Prefer immutable data classes, explicit game statuses and a single authoritative state transition per tick. Keep grid coordinates separate from pixel/dp rendering geometry.
- Use structured concurrency and explicit ownership of jobs. Keep asset decoding, file I/O and expensive geometry preparation out of frame callbacks.
- Centralize colors, typography and dimensions in `core/ui/theme/`; use string resources for user-facing text and content descriptions for icon actions.
- Tests mirror production packages and use `<Class>Test.kt`. Engine/math tests use deterministic seeds or fakes and assert behavior, including edge cases in the PRD.
- Use Gradle Kotlin DSL and a version catalog. Verify compatible stable versions together; derive SDK/JVM/dependency versions from build configuration rather than copying the old project's stack.

## Git Conventions

### Commit Messages (Conventional Commits)
Use `<type>(<scope>): <summary>`, imperative subject, at most 50 characters; wrap any body at 72 characters and explain the reason for the change.

| Type | Use |
|---|---|
| `feat` | New capability |
| `fix` | Bug fix |
| `refactor` | Restructuring without behavior changes |
| `chore` | Build configuration, dependencies or tooling |
| `docs` | Documentation |
| `style` | Formatting |
| `test` | Tests |
| `perf` | Performance improvements |

Scopes describe this project, e.g. `build`, `theme`, `navigation`, `classic`, `mdas`, `renderer` or `settings`.

```text
chore(build): initialize Compose application
fix(classic): allow entry into vacating tail
docs(agents): align shared project guidance
```

### Branching Strategy
- Inspect the current branch and user changes before editing. Keep `main` buildable; use `feature/<milestone>-<name>` or `fix/<description>` when isolation is useful.
- Keep changes focused and commits small. Commit/push only within the user's authorized scope, preserving unrelated working changes.
- Never force-push `main`. Keep SDK paths, signing keys, credentials and local machine settings out of commits.

## Design Guide (Summary — full spec: `docs/design-system/README.md`)
- Read the design-system README and `tokens.json` before building UI. Approved Home/MDAS mockups govern styling; the current gameplay prototype and smooth-joins v3 govern the moving snake.
- Forest background `#023E21`, dark panels `#053F1C`, cream text `#F7F2BB`, gold scores `#F7D548` and lime primary actions. Preserve the gradient, raised button lip and rounded panel treatment.
- Bundle Baloo 2 ExtraBold and Nunito Bold locally. Use custom theme tokens/CompositionLocals; avoid forcing the full palette into Material roles.
- Use a 4dp spacing grid, 16dp screen gutters and at least 48dp touch targets. Handle system insets, font scaling and small screens.
- Keep the MDAS expression and its choices readable. The answers are an orange, a guava and an apple; the question card shows each fruit with its number ([DD-055](docs/decisions/DD-055-fruits-for-mdas-answers.md)). Decoration stays clear of occupied playable cells.
- Copy only allowlisted artwork from `docs/assets/README.md`. Keep source PNGs unchanged; mockups, browser exports and archived studies are references, not runtime backgrounds.
- Preserve the continuous body/tail and original atlas head. Static mascot art is for Home; loading uses its separate proposed motion contract.
- Consult `screen-designs.md` for phone/tablet layout proposals. Preserve their review status; snakes and boards follow [DD-062](docs/decisions/DD-062-coins-snakes-boards.md). Loading ends on real readiness, with no artificial delay.

## Autonomous Decision Rules

### Decide Alone (no need to ask):
- During the implementation session, implementation details, naming, file placement, focused refactoring and build fixes within the approved proposal/task and agreed stack.
- Compatible stable patch versions and routine AndroidX dependencies needed for an approved capability, after checking official documentation.
- Layout composition within the design system, deterministic test seams and lifecycle/error handling.
- Read-only investigation and reversible verification. Explain substantial engineering choices as work progresses so the user can learn.

### Escalate to User:
- Proposal agreement and task approval are separate required gates. Prepare concrete documents for review; never infer either approval from file creation, silence, a roadmap entry or approval of another document.
- Missing information that changes the product, application identity or public behavior and cannot be resolved from existing documents.
- Scope additions, gameplay rule changes, replacement of approved visuals, new runtime art or changes to the phone/tablet policy.
- Major architectural changes, substantial third-party services/libraries outside the agreed stack, or persistence changes that could lose user data.
- Irreversible destructive actions or publishing/releasing beyond existing authorization.
- Ask focused questions only where needed; continue independent authorized work while awaiting answers. Existing authorization carries across turns.

## Session Protocol

Use two distinct conversations in the order **A → B → A**. After proposal agreement and separate task approval, hand implementation to a new Session B. Session B returns its implementation and test report to the original Session A. Only Session A writes the worklog and closes the task, after reviewing the changes and running its own tests. The user may explicitly change this workflow.

### Superpowers availability and handoff

- Superpowers must be installed locally and discoverable/readable by the agent performing the work, including its supporting resources and scripts. Dev explicitly rejected using upstream SKILL.md files as an execution fallback on 2026-11-21. Reading published instructions in an earlier session does not satisfy this prerequisite or install the plugin.
- Check the available skill catalog and local installations. Session A planning requires `brainstorming` and `writing-plans`. Session B requires `executing-plans` and `test-driven-development`. Both Session B and the returning Session A use `verification-before-completion` and `systematic-debugging` for failures. Follow required supporting resources from the installed package.
- A Claude Code installation must also be exposed through the relevant Codex skill/plugin discovery mechanism before claiming it is available to Codex. Verify access from the actual execution environment; a WSL installation is not proof of a Windows installation. Record verified local paths and the installed version/revision in the task handoff when known.
- If a required skill is absent, stop dependent work, report the missing skill and searched locations, and request local installation/access. Do not substitute remote instructions or infer a waiver from task approval. Official installation documentation may be consulted to restore the local package; restoration does not authorize product implementation in Session A.
- Repository/user rules still govern approval gates, document locations, progress records, delegation and commits. Do not claim a plugin was installed or a script ran without evidence.

### Session A — Planning, proposal and task approval
1. Read this guide, the active milestone in `docs/task-tracker.md`, current architecture and existing related proposals/decisions/issues. Inspect only the source/design evidence needed for that scope. Reuse accepted decisions rather than interviewing the user again about settled choices.
2. Use Superpowers `brainstorming` for discovery/design. Research and planning use the planning model profile below. Draft `P-nnn` from `TEMPLATE-proposal.md`, including what is being proposed, why, options/trade-offs, assumptions, exclusions, risks and evidence needed. Initial research and planning reasoning belong in this proposal; do not create implementation task files yet.
3. Link the draft and conduct an interview-style review with the user: explain the specific behavior/change and recommendation, then ask focused questions about unresolved choices, preferably one at a time. Invite corrections, revise the document and distinguish user decisions from agent proposals. The agent drafts the text as requested; the user owns product intent and approval, despite the template's generic "Write this yourself" note. Replace unrelated template examples rather than adopting their product/language defaults.
4. Obtain explicit agreement to the revised proposal. Mark its template status `agreed on YYYY-MM-DD by <name>` using the actual approval date/person; record accepted choices in `DD-nnn` files and link them. Do not invent missing rationale or claim unreviewed alternatives were approved. Changes to an agreed decision get a linked superseding decision, preserving history.
5. Only after proposal approval, use Superpowers `writing-plans` to produce `T-nnn` files in `docs/requirements/`, using `TEMPLATE-task.md`. These task files are the implementation plan; the user's folder/template conventions override Superpowers' default `docs/superpowers/` paths/header. Include scoped ordered steps, dependencies/interfaces where needed, exact files, checkable acceptance criteria, verification commands, preserved behavior and out-of-scope items. For screen tasks, identify one primary reference image plus written acceptance points as the template requires.
6. Classify each task as simple or complex, state the reason and record the recommended execution profile in its metadata/steps. Link its approved proposal, relevant decisions and related issues. Self-review coverage against the proposal and roadmap.
7. Present the task files and interview the user about the concrete breakdown, acceptance criteria and remaining trade-offs. Revise, then obtain explicit task approval separately from proposal agreement. Record the approval/date and exact task IDs in task metadata; preserve the template's sections. If scope changes materially, revise/review the proposal before approving affected tasks.
8. Update the tracker's planning/approval status and link actual proposal/task records. End with a concise Session B handoff: approved proposal/task paths and IDs, recommended model profiles, dependencies, relevant decisions/issues, first action and verification commands. Share newly authored supporting documents for review too. Do not scaffold, install project dependencies or implement product code in this session.

### Session B — Implementation, tests and report back
1. Read the tracker, handoff and approved proposal/tasks plus their linked decisions/issues. Verify approval and the available execution profile. A roadmap or unapproved draft is context, not an implementation authorization. If approval is missing, return the document for review instead of starting that task. Mark the approved work In progress in the tracker when implementation begins.
2. Use Superpowers `executing-plans` for the approved plan in this separate session. Follow applicable implementation skills, including `test-driven-development` for behavior changes, `systematic-debugging` for failures and `verification-before-completion` for result claims. Use `subagent-driven-development` only when that execution method is explicitly chosen or an applicable skill requires delegation; Superpowers use alone is not a request for unrestricted parallel agents.
3. Complete only the approved task scope, walking through implementation step by step within the current milestone. Explain why a library or architecture is chosen, important Kotlin/Android concepts, and each command before asking the user to execute it; run routine authorized commands directly when tools permit. Prefer clean, maintainable, testable code and include unit tests where appropriate. Deliver incremental changes rather than an entire application dump or work from future milestones. Record new substantive decisions in `docs/decisions/`; scope/product changes return to the proposal review gate before dependent implementation.
4. Verify against the task's definition of done. Once the wrapper exists, code/foundation work normally uses `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`; use `:app:connectedDebugAndroidTest` when relevant and an emulator/device exists. Apply checks proportional to the change; document unavailable checks and exact failures.
5. Complete any approved staged reviews, fix in-scope failures and rerun affected tests. Record bugs, debt and limitations in `ISS-nnn`. Report back even if blocked or partial. Add a **Session B report** to the task under Steps, linking existing evidence. Include the baseline and reviewed revision or working-tree changes, changed files, commands and results, skips and failures, remaining limits or blockers, and proposed checks for Session A. Include dates, models, contributing agents and known accounting details for the worklog.
6. Link the report from the tracker and the Session B final reply. Keep the task In progress with “Awaiting Session A review and tests”, or Blocked with the dependency. Leave final acceptance checkboxes, completion status and the worklog to Session A.
7. When the original Session A thread is verified and cross-thread handoff is available, send it the task ID, report location and a request to review and test. Otherwise include a short message in the final reply that Dev can take back to Session A. Keep thread identifiers out of project files.

### Session A returns — Independent review, tests and worklog
1. Read the Session B report and inspect the actual diff, including untracked files, against the approved task, proposal, decisions and applicable product and design requirements. Verify the checkout matches the reported changes. Check findings from any staged reviews.
2. Run independent, scope-appropriate tests against the reviewed changes. Record the commands, results and any unavailable checks separately from Session B's results. Respect shared attempt and device limits. For bounded measurements, rerun offline analysis against saved evidence when fresh captures are outside scope.
3. Return actionable implementation findings to Session B for correction, retesting and an updated report. Review the revised diff and rerun affected checks in Session A. If a blocker prevents further work, document the exact gap and keep unmet criteria open.
4. After review and testing, write or update the task worklog using `TEMPLATE-worklog.md`, recording `done`, `partial` or `discarded` honestly. Include both sessions' results under What changed/Unresolved and link the report, evidence, decisions and issues. Use `unknown` for unavailable measurements.
   - Cover planning, implementation, returned review and tests, and any additional contributing or blocked sessions. Count distinct conversations. Returning to the original Session A counts once across both stages. Carry forward evidence from the proposal, task, report and prior worklogs.
   - Under What changed, include a session/model breakdown with stage, date, confirmed or requested model/profile, exact runtime model ID when known, and evidence link. Keep requested profiles distinct from confirmed execution. `models` includes all documented contributing profiles/models with those qualifications; `sessions` is the total only when established. Otherwise use `unknown` and state the known minimum and breakdown. Do not propagate implementation-only correction/wait/limit values as totals for the whole work unit without evidence.
5. Update task checkboxes, tracker focus, milestone and related issue/decision status to match verified outcomes. Link completed items to task and worklog evidence. Keep partial items unchecked and link blockers to `ISS-nnn`. Share the worklog, remaining work and next handoff. Commit only when authorized. Distinguish document review, browser tests, native builds, instrumented tests and device validation.

### Model routing and context budget

| Work | Codex preference | Claude preference |
|---|---|---|
| Research, brainstorming, proposal/requirements writing, planning and planning review | `sol-high` — available Sol model, high reasoning | User's `Opus 5.5` profile |
| Simple implementation: bounded changes with clear approved steps and low interaction risk | `sol-medium` — available Sol model, medium reasoning | User's `sonnet-high` profile |
| Complex implementation: engine rules, lifecycle/concurrency, wrap rendering, cross-feature work or difficult debugging | `sol-high` — available Sol model, high reasoning | User's `sonnet-high` profile |

These are user-requested profiles, not proof of installed model IDs. Resolve them against the actual runtime; do not invent a provider/version mapping or silently substitute a different family. A new main-session model is selected through the user's client/runtime; instructions cannot switch the running session. State any mismatch/unavailable profile before substantial dependent work and arrange a supported handoff. If authorized agents are used, set their supported model and reasoning effort explicitly. Record actual models used in the worklog. Escalate a simple task to the complex profile when new evidence warrants it, explaining why; material scope changes still need review.

Keep context small: start from the active proposal/task and follow its precise links. Carry decisions in `DD-nnn` and outcomes in worklogs instead of repeatedly loading the entire chat or every document. Interview questions should resolve concrete uncertainty rather than repeat the PRD. Keep handoffs short and sufficient for a fresh implementation session. Save tokens through focused context and reusable records while preserving the PRD's explanations and the user's understanding.

### Work Unit Size
- One focused approved task or coherent milestone slice per work unit, with its planning/review session and separate implementation session. Initialize the foundation before implementing engines, renderer fidelity and full gameplay integration.
- Finish the authorized scope without expanding to later milestones. If blocked, preserve useful work and record the exact remaining dependency.

### Context Recovery (after auto-compaction)
1. Re-read Current State, `docs/task-tracker.md` and the latest request. Identify Session A planning, Session B implementation or Session A returning for review. Retain approval evidence and read any Session B report in the active task.
2. Read the active `P-nnn`/`T-nnn`, linked `DD-nnn`/`ISS-nnn` and latest relevant worklog. Check git status and edited files; do not reconstruct implementation state from memory.
3. Follow Key Docs only for the active scope: PRD/handoff for rules, design tokens for UI, v3 spec for drawing. Re-read a template only when creating/changing its record type.
4. Briefly state the session type, active task/proposal, last verified result and next action. Compaction does not approve drafts or turn a planning session into implementation.

## MCP Tool Usage

### Codebase Navigation & Editing
- Start file/text discovery with `rg --files` and `rg`; inspect relevant source before editing. Use structured symbol tools if available and useful, verifying changes in the actual files.
- Use focused patches. Check the diff for unrelated changes and preserve user edits.

### Sequential Thinking — Complex Planning & Debugging
- If available, use for genuinely intricate loop/lifecycle issues, queued turns, collision ordering or renderer geometry. Straightforward documentation and build edits need no external reasoning tool.
- Diagnose from reproducible evidence before changing behavior; reduce the failing case and verify the fix with an appropriate check.

### Context7 — Library Documentation & API Reference
- Discover available tools, resolve the library ID, then query relevant documentation before introducing or changing framework integrations.
- Relevant libraries include Compose/Canvas, Android lifecycle/ViewModel, navigation, Coroutines, Preferences DataStore and Gradle/AGP/Kotlin tooling.
- Check official Android/Kotlin/Gradle sources when current compatibility or an API is unclear. Tools are optional capabilities, not project dependencies; use official documentation when a connector is unavailable.

## Code Review Subagent (when available and useful)
- After a substantial implementation slice, review the actual diff against the PRD, design system and current task before an authorized commit.
- When delegation is authorized and available, give the reviewer scope, changed files, requirements and verification results. Do not rely on a nonexistent WorkoutTracker review template.
- Check architecture boundaries, deterministic rules, lifecycle ownership, renderer alignment, accessibility and appropriate test coverage. Resolve critical/major findings, then repeat affected checks.
- For small documentation or scaffolding changes, a focused self-review is sufficient. Record unresolved material findings plainly.

## Key Docs
| File | When to read |
|---|---|
| `docs/task-tracker.md` | At session start, handoff and completion: current focus, milestone checklist, status and evidence links; update progress here |
| `docs/snake-math-prd.md` | Product scope, stack, rules, testing and milestone order |
| `docs/android-prototype-handoff.md` | Approved prototype baseline, reference precedence and native acceptance checks |
| `docs/architecture.md` | Before task planning or structural changes: proposed ownership, navigation, game lifecycle, rendering and persistence contracts |
| `docs/requirements/TEMPLATE-proposal.md` | Before Session A proposal drafting; use its sections for the interview/review document |
| `docs/requirements/TEMPLATE-task.md` | After proposal agreement, before drafting tasks for separate review |
| `docs/decisions/TEMPLATE-decision.md` | When recording a substantive decision, alternatives, rationale or superseding choice |
| `docs/issues/TEMPLATE-issue.md` | When capturing a bug, technical debt or unresolved limitation |
| `docs/worklog/TEMPLATE-worklog.md` | In the returning Session A, after independent review and testing, before documenting the task result |
| `docs/diagrams/architecture-figures/README.md` | Before creating or updating architecture figures: source mapping, documentation style, regeneration commands and verification |
| `docs/diagrams/architecture.html` | Optional interactive view of the proposed in-process components; the architecture Markdown contains directly viewable diagrams |
| `docs/design-system/README.md` | Before any screen/component styling |
| `docs/design-system/tokens.json` | Implementing theme values and component metrics |
| `docs/design-system/screen-designs.md` | Screen flows and proposed phone/tablet layouts |
| `docs/design-system/screens-prototype.html` | Visual review of the seven screen proposals |
| `docs/design-system/loading-animation.md` | Before implementing or reviewing loading motion |
| `docs/assets/game/snake-grid-gameplay-prototype.html` | Rendering/motion and historical behavior reference; current PRD overrides its old collision/question rules |
| `docs/assets/game/path-snake/smooth-joins-v3.md` | Before changing snake rendering; exact geometry/head assembly contract |
| `docs/assets/README.md` | Before copying artwork into Android resources |
| `docs/assets/asset-manifest.json` | Artwork roles and source checksums |
| `docs/assets/mockups/home-v3.png` | Approved Home composition, mascot and button treatment |
| `docs/assets/mockups/mdas-gameplay-v3.png` | MDAS screen styling; v3 renderer overrides its snake illustration |

## Memory Files
- Keep progress in `docs/task-tracker.md`, shared decisions in `docs/decisions/`, proposals/tasks in `docs/requirements/`, issues/debt in `docs/issues/` and task outcomes/handoffs in `docs/worklog/`. This guide holds project pointers and durable workflow; avoid duplicate external memory logs or competing task trackers.
- Tool-specific memory is optional supporting context. Keep it free of secrets and machine-specific paths, and verify it against the repository before acting.
