# T-008 Implement the native snake renderer

**Owner:** Dev, implementation assisted by Codex · **Created:** 2026-11-29 · **Source:** [P-008](P-008-custom-snake-rendering.md), agreed by Dev on 2026-11-29 (“yes agree” to the written proposal and task-drafting question); [DD-016](../decisions/DD-016-renderer-inspection-viewer.md), [DD-017](../decisions/DD-017-native-renderer-presentation-contract.md).

**Status:** Approved by Dev on **2026-11-29** (“yes” to the explicit T-008 approval and `sol-high` inline execution question). **Implemented in Session B, 2026-11-29; acceptance partial.** Dev subsequently authorized commit/push/merge; implementation `fb64e3d` is published and fast-forward merged into `main`, with [publication evidence](../verification/T-008/README.md#publication). Runtime metadata confirms `gpt-6.1-sol`, high reasoning, matching `sol-high`; baseline debug assembly/JVM/lint passes (38 tests, 0 lint errors, 20 existing warnings). P-008 agreement and this task approval are separate recorded gates.

**Complexity / selected execution:** **Complex — `sol-high`, inline execution**, selected by Dev on 2026-11-29, with local Superpowers `executing-plans`, `test-driven-development`, `verification-before-completion` and `systematic-debugging` for failures. Route history, rounded geometry, wrap copies, raster attachment and frame cost interact. Inline execution keeps those interfaces together; no delegated implementation is selected. Session B verified the active runtime as `gpt-6.1-sol` with high reasoning, matching the selected profile.

**Dependencies / baseline:** Existing single `:app` module, namespace `com.acp.snakemath`, T-007 engine and current Home/Modes/Difficulty/non-playable destinations. Session A inspected `main`; the tracker already contained user changes, which must be preserved. Keep the inspected API 23 minimum / API 36 compile and target, Java 17, AGP 9.4.0 and Compose BOM 2025.11.01 configuration; re-read actual build files in Session B. No toolchain upgrade or new dependency is planned. [ISS-006](../issues/ISS-006-t005-native-acceptance-gaps.md), [ISS-009](../issues/ISS-009-native-capture-interruption.md) and [ISS-010](../issues/ISS-010-classic-state-construction-contract.md) remain open; [DD-015](../decisions/DD-015-classic-spawning-without-relocation.md) forbids automatic relocation.

**Local skills / accounting handoff:** Superpowers **7.0.1**, Windows root `C:/Users/ThinkPad/.codex/plugins/cache/openai-curated-remote/superpowers/7.0.1/skills/`. Brainstorming, builder-check and writing-plans were read locally; Session B's executing-plans, test-driven-development, verification-before-completion and systematic-debugging files were found locally on 2026-11-29. The implementer must read their instructions/supporting resources then. Android design guidance was applied to bounded controls, accessibility and previews; the project's custom styling overrides generic Material/dynamic-color defaults. One known contributing user conversation spans Session A on **2026-11-28–29**; the date change is not another session. One builder context requested `gpt-6.2-sol`/high, runtime independently unverified; planning requested `sol-high`, main runtime unknown. At the Session A handoff, no implementation/native result or whole-unit correction/rework/wait/limit measurement existed; Session B results are in the linked worklog. Carry these facts into the eventual worklog.

**Plan self-review (2026-11-29):** Checked coverage against P-008/M3.1–M3.6, all five review-focus cases, interface/type consistency, dependency order and the template sections. Checked local record/image links, the one-primary-image requirement, approved source checksum and the numerical board-fit/corner-clearance/heading examples. The task contains staged test names/assertions rather than implementation bodies. These are document/source-integrity checks, not executed Kotlin, build, device or frame-performance evidence. Only planning/decision/tracker records changed in Session A.

## Requirement

Deliver **M3.1–M3.6**: a reusable Compose Canvas board, continuous smooth-joins v3 snake and procedural apples, driven solely by presentation inputs derived from engine snapshots. Add the agreed debug-only animated inspection viewer so Dev can review stills, turns, growth, freezes, repeated routes and border wrapping before M4 playable integration.

**Constraints:** Keep game models/engines unchanged and Android-free. Use the existing drawing/theme packages, bundled fonts and allowlisted atlas only. The renderer owns no rules, engine calls, timer, coroutine, repository or mutable session. The debug host owns scripted playback; it is excluded from release and has no Home/navigation link. Reference pixels do not become Android dp or collision bounds.

**Task-level engineering choices:** The following interfaces, files and inspection controls make the agreed proposal implementable. They were agent recommendations included in T-008's separate approval on 2026-11-29, rather than earlier independent user choices. Internal helpers can be refined within these boundaries without changing product behavior.

### Presentation interfaces

Use owned read-only collections and immutable values. Geometry types in `core/ui/drawing/` use Kotlin numbers/domain values, without Android or Compose imports, so JVM tests can exercise them. Names below define the handoff between steps; they do not add types to the engine packages.

| File / interface | Contract |
|---|---|
| `RenderHistory.kt` | `RoutePoint(x: Double, y: Double)` in cell-center units; `RouteVisit(ordinal: Long, point: RoutePoint)`; `RenderHistory(sessionId: Long, board: BoardSize, visits: List<RouteVisit>, tailOrdinal: Long, headOrdinal: Long)`. Visits run tail-history → head, with increasing ordinal and unwrapped cardinal positions. Copy collection inputs; retain at most the needed visible visits plus one predecessor behind the tail. |
| `RenderHistory.kt` | `object RenderHistoryReducer` with `reset(sessionId: Long, board: BoardSize, headFirstCells: List<GridPoint>): RenderHistory` and `commit(history: RenderHistory, move: PlannedMove): RenderHistory`. Reset reverses/lifts the ordered pose; a trusted safe plan appends exactly one unwrapped visit, growth retains the tail ordinal, ordinary travel advances it once, and a lethal plan appends nothing. No random choice or engine outcome is computed here. |
| `RenderPose.kt` | `SnakeRenderPose(history: RenderHistory, committedHeading: Direction, plannedMove: PlannedMove?, firstInterval: Boolean)` and `RenderApple(cell: GridPoint, label: String? = null)`. `ClassicRenderAdapter.pose(state: ClassicState, history: RenderHistory, firstInterval: Boolean): SnakeRenderPose` copies the trusted engine heading/plan. The owner supplies history at the corresponding committed pose and identifies the first interval. |
| `BoardGeometry.kt` | `BoardRect(left: Double, top: Double, right: Double, bottom: Double)` and `BoardLayout(cellPx: Double, playable: BoardRect, field: BoardRect, frame: BoardRect)`. `fitBoard(board: BoardSize, widthPx: Double, heightPx: Double, framePx: Double, cornerClearancePx: Double): BoardLayout?`; return null when no positive area fits. Center the grid; keep square cells and the rounded field/frame outside it. |
| `SnakeGeometry.kt` | `RouteSample(point: RoutePoint, tangentRadians: Double, distance: Double, ordinal: Double)` and `SnakeGeometry(samples: List<RouteSample>, tailDistance: Double, headDistance: Double, headAngleRadians: Double)`, all distances in cell units. `buildSnakeGeometry(pose: SnakeRenderPose, fraction: Float): SnakeGeometry` clamps fraction to `[0,1]`; static/null-plan input ignores it. `wrapTranslations(bounds: BoardRect, board: BoardSize): List<RoutePoint>` takes art bounds in **cell units** and returns every board-period translation in cell units whose art bounds intersect `[0, columns] × [0, rows]`, including multiple wraps of long routes. Board layout rectangles separately use pixels. |
| `PreparedSnakeHead.kt` | `prepareSnakeHead(source: android.graphics.Bitmap): android.graphics.Bitmap` performs the specified crop/alpha/feather into a new image without changing the source; `@Composable rememberPreparedSnakeHead(): ImageBitmap` decodes/prepares once per composition/resource lifetime outside drawing. |
| `GameBoard.kt` | `@Composable fun GameBoard(pose: SnakeRenderPose, apples: List<RenderApple>, fraction: () -> Float, modifier: Modifier = Modifier)`. Read phase in drawing; own no clock or engine calls. Use theme tokens and a single shared geometry result per frame for all parts/copies. Optional labels support fixture compositing, not a production MDAS screen. |

`reset` supports the production 12 × 16 and 20 × 16 boards; synthetic short/repeated bodies use those boards, so wrapped cardinal adjacency is unambiguous. Preserve visit ordinals when positions repeat. A future generic two-cell-axis adapter is outside this task. Rebase world coordinates by whole board periods when useful to keep local numeric precision; never deduplicate repeated visits or cap retained history by board area.

## Steps

**Review focus / required regression cases:**

- A tail revisits the same position on a long crossing route: locate its route segment by visit ordinal, never by a global nearest-position search — steps 2/3.
- A corner-adjacent wrap shows the head and tail on opposite edges: preserve rectangular clipping, common tangents and all required translated copies — steps 1/3/5.
- A first perpendicular direction leaves READY: face it immediately at phase zero; later perpendicular turns ease for 35% and late queued input cannot bend the current frame — steps 2/3.
- A growth or lethal plan is rendered before commit: hold the appropriate tail/body and change no engine cells, score or apples — steps 2/3/5.
- Repeated Play, background/foreground and backward scrubbing must not duplicate clocks, catch up missed time or append imaginary visits; release must contain no viewer — steps 6/7.

1. **Re-establish authorization and baseline in the new Session B.**
   - [x] Verify P-008 agreement, **separate T-008 approval** and execution profile; read DD-015–DD-017, the PRD Development Approach, design tokens, v3 spec and current tracker. Stop dependent implementation if approval/profile or required local skills are missing.
   - [x] Inspect git status/branch and build files; preserve user changes. Use `feature/m3-snake-renderer` isolation when useful, following the installed worktree skill if needed. Mark T-008 In progress only when approved implementation starts.
   - [x] Run baseline `./gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`; record actual test counts/warnings. The previous 38-test result is history, not this session's baseline.

2. **Define immutable render inputs, board fitting and history, test first.**
   - [x] Add failing tests in `BoardGeometryTest.kt`, `RenderHistoryTest.kt` and `ClassicRenderAdapterTest.kt`. Cover both profiles, density-scaled framing, tiny/no-area bounds, copied input lists, wrapped lifting, growth, lethal no-append, reset identity and retained tail predecessor.
   - [x] Run `./gradlew.bat :app:testDebugUnitTest --tests '*BoardGeometryTest' --tests '*RenderHistoryTest' --tests '*ClassicRenderAdapterTest'`; confirm RED is the missing/incorrect capability. Implement the step's interfaces above, then re-run to GREEN. Do not manufacture invalid Classic states to test a renderer fixture.
   - [x] Board fit: default frame **6dp**, rounded inner field **18dp**, outer frame **24dp**, and **8dp clearance** between the rectangular grid and inner field bounds. That clearance protects the rectangular corners inside the rounded field. Fit remaining width/height with `cell = min(availableWidth / columns, availableHeight / rows)`; change cell pixels only on resize. Centralize these dimensions/colors in the theme files below. For explicit `framePx=6`, `cornerClearancePx=8`, a phone area `148 × 188` yields cell `10` and playable rect `(14,14,134,174)`.
   - [x] Pin lifting/retention with head-first `[(0,8),(11,8),(10,8)]` on 12 × 16: tail→head lifts to x `10.5,11.5,12.5`, y `8.5`. A safe RIGHT plan to `(1,8)` appends x `13.5`; ordinary tail ordinal moves `0→1`, growth keeps `0`, lethal retains both endpoints. After many ordinary commits, at most `visibleCellCount + 1` visits remain. A repeated route longer than board area retains every needed ordinal and does not mutate old snapshots.

     A minimal assertion example for `safeWrappedCommitKeepsUnwrappedTravel` (JUnit 4):

     ```kotlin
     val history = RenderHistoryReducer.reset(7L, BoardSize(12, 16),
         listOf(GridPoint(0, 8), GridPoint(11, 8), GridPoint(10, 8)))
     val next = RenderHistoryReducer.commit(history,
         PlannedMove(Direction.RIGHT, GridPoint(1, 8), grows = false, hitsBody = false))
     assertEquals(13.5, next.visits.last().point.x, 0.000001)
     assertEquals(1L, next.tailOrdinal)
     assertEquals(0L, history.tailOrdinal)
     ```
   - [x] Use real `ClassicEngine.create/turn/tick` to test adapter stability: adding a queued UP after an active RIGHT plan keeps that render plan/committed cells unchanged; frame generation never calls tick. READY/terminal have no active plan; GAME_OVER retains attempted heading and last valid body. Changing apples does not reset history.

3. **Build shared route, interpolation and wrap geometry, test first.**
   - [x] Add RED cases in `SnakeGeometryTest.kt` for all four directions, both turn senses, phase clamping, first/later orientation, growth, lethal freeze, tail-corner continuity, exact interval endpoints and repeated-position tail lookup. Add translated-bounds cases for all edges, corner copies and a lifted route spanning more than one board period. Run `./gradlew.bat :app:testDebugUnitTest --tests '*SnakeGeometryTest'` before implementation and after each coherent behavior is added.
   - [x] Implement `buildSnakeGeometry` using one open rounded route, cumulative arc distance and sample tangents. For each corner use radius `min(0.36, 0.45 × incomingLength, 0.45 × outgoingLength)` in cell units. Round only visited/planned travel, never make free-steering curves. Retain the needed predecessor for the tail; associate its nearest/projected point with the correct ordinal interval. A global search by coordinates is invalid for crossings.
   - [x] For safe travel interpolate one cell toward `plannedMove.direction` in unwrapped space. The tail follows its own next visited segment unless `grows`; `hitsBody` freezes positional travel. Do not recompute these flags. Preserve the v3 route as a corner forms/clears, and test continuity across commit with the next interval at phase zero.
   - [x] Heading: first interval uses the active direction immediately; later use shortest-angle easing through `min(1, fraction / 0.35)`. Pin RIGHT→UP to `0` radians at later-turn phase `0`, `-π/4` at `0.175`, `-π/2` at `0.35`; the same first interval faces `-π/2` at phase zero. Static GAME_OVER uses the supplied attempted heading. A lethal turn freezes head/tail positions but follows this orientation rule.
   - [x] Enumerate wrap translations from actual art bounds and board periods rather than assuming a single 3 × 3 copy neighborhood. Cull off-board copies; all visible copies share route/tangent/phase. At a right-edge wrap the interpolated head continues to x `12.5` then appears at translated x `0.5`, rather than traveling left across the board. Include shadow/head/tongue extents in culling; clip all parts to the playable rectangle.
   - [x] Verify tails on an L-shaped route, a repeated loop and a two-axis wrapping route at phases `0, 0.25, 0.35, 0.5, 0.75, 1`; assert ordered local tail distances and matching pre/post-commit positions. Re-run all JVM tests after focused GREEN.

4. **Prepare approved head artwork and drawing tokens.**
   - [x] Copy `docs/assets/game/path-snake/snake_path_parts_v1.png` unchanged to `app/src/main/res/drawable-nodpi/snake_path_parts_v1.png` only now in the approved implementation session. Verify source/destination SHA-256 equals `4cb179135f1d06e1e20bcc23a7bbe640101a5a96d44572a231ff0c2f1f315795` from the asset manifest. Do not import reference PNGs or alter source art.
   - [x] Add RED device assertions in `PreparedSnakeHeadTest.kt` for preserved source pixels, source crop `(30,155,653,445)`, alpha cleanup `<70`, visible bounds from alpha `>150`, preserved face/snout/eye/tongue alpha beyond the mask and the rear feather. Use actual atlas pixels to compare unchanged face alpha; do not depend on one hand-guessed face coordinate.
   - [x] Implement head preparation above: crop to visible bounds, keep rear alpha zero through `0.12 × 0.42 = 0.0504` of cropped width, rise linearly to full original alpha at `0.42`, preserve the remainder. Expose the pure bitmap preparation seam for device tests and cache the result outside drawing. Head height is `1.1 × bodyWidth`; longitudinal anchor is `0.59 × preparedWidth`.
   - [x] Extend existing `Color.kt` / `Dimens.kt` and new `GameDrawingTokens.kt` for board colors, drawing ratios and illustration colors; preserve existing defaults. Field `#01411E`, grid `#0D5426`, frame `#58B437` with `#6CBE3B` highlight; use bundled Baloo 2 for sample labels. Keep density-based frame/grid dimensions distinct from cell-relative artwork. Use the existing fonts; no dynamic palette or Material dependency is introduced.
   - [x] Run `./gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`; run focused head device tests once a Studio-visible emulator is available. A build alone does not verify bitmap processing.

5. **Draw the board, continuous snake and apples using that geometry.**
   - [x] Add RED checks in `GameBoardTest.kt` for rectangular clipping including corner cells, translated seam coverage, image/geometry alignment and layer order. Render deterministic fixture poses at controlled fractions; assert selected interior/overlap regions with tolerances, not a brittle full-image pixel equality against browser PNGs.
   - [x] Implement `GameBoard.kt`, `SnakeDrawing.kt` and `AppleDrawing.kt`. Reuse `SnakeGeometry` for all parts. Body width defaults to `0.70 × cell`; sweep from `tailDistance - 0.5 × bodyWidth` to `headDistance - 0.2 × bodyWidth`. Use the v3 integrated taper over `1.5 × bodyWidth`, `radius = bodyWidth / 2 × sqrt(1 - (1 - t)²)`, with a softly rounded tip and no separate tail stamp.
   - [x] Port the v3 `smoothBody` local cross-section shading/spot formulas from the reference page: start with **28 longitudinal ribbons**, approximately **2 source-pixel** sampling at the reference's 50px cell (`0.04 × nativeCell`), sparse spots every `0.9 × bodyWidth`, alternating lanes `-0.24/+0.23 × bodyWidth`, every third spot darker. Normalize the 4px reference shadow offset to `0.08 × cell`; grid stroke remains 1dp. Keep marks inside the silhouette and use one underlying shadow; never substitute a screen-aligned gradient or per-cell pods. Profile before reducing native sampling fidelity.
   - [x] Draw procedural apples from the reference normalized to cell size: identical red shape, highlight, stem/leaf and shadow. Layer field/grid → shadow/body/tail → apples/optional fixture numbers → atlas head. Optional numbers are fixture content, sized from `0.38 × cell` and fitted for readability; they imply no production MDAS range. All parts/copies are clipped to the full playable rectangle, with the rounded treatment outside it.
   - [x] Read `fraction()` within drawing; cache atlas, fonts and reusable drawing resources by real size/pose lifetime. Do not read animation phase in cache construction if it forces every cached object to rebuild. Avoid decoding, bitmap masks, file I/O or large unnecessary allocations inside frame drawing. Static screens/controls must not recompose just to advance the board phase.
   - [x] Add themed independent previews in the **debug** file listed below, using the same renderer and scripted inputs; preview compilation must not require an engine loop/repository. Run targeted `GameBoardTest`/head tests and the full build/JVM/lint suite when the renderer slice is coherent.

6. **Add deterministic scenes and the debug-only viewer, test first.**
   - [x] Create pure debug `InspectionScene(id, board, frames)` and `InspectionFrame(pose, apples)` in `InspectionScenes.kt`. Frames are immutable interval-start inputs with precomputed history; `frameAt(scene, intervalIndex): InspectionFrame` selects one deterministically. Classic-compatible scripts may call the real engine during fixture construction, never from Canvas; crossings use separate render fixtures. No reverse engine transition is needed for scrubbing.
   - [x] In `InspectionPlayback.kt` define pure `PlaybackPosition(intervalIndex: Int, fraction: Float)` and `InspectionPlaybackState(position: PlaybackPosition, playing: Boolean, intervalMillis: Long, lastFrameNanos: Long?)`; implement `advancePlayback(state: InspectionPlaybackState, frameTimeNanos: Long, intervalCount: Int): InspectionPlaybackState`. First playback frame only establishes baseline; later frames advance monotonically, at most one interval per display callback, discarding excess missed time. Pause clears the baseline; reaching the final scripted endpoint stops at fraction `1` rather than wrapping invisibly.
   - [x] Add RED→GREEN `InspectionScenesTest.kt` / `InspectionPlaybackTest.kt` in `testDebug`: scene reset/backward seek yield identical pose/history to fresh selection; one-second timestamp gaps never replay multiple intervals; paused advances do nothing; duplicate Play does not reset/duplicate progression. At 240 ms/interval, first timestamp `1_000_000_000` retains phase zero, next `1_120_000_000` yields phase `0.5`. Keep speed changes paused and clear time baseline. Run `./gradlew.bat :app:testDebugUnitTest --tests '*InspectionScenesTest' --tests '*InspectionPlaybackTest'` before and after implementation; require expected RED then GREEN.
   - [x] Create `RendererInspectionActivity` and manifest entry **only under `src/debug`**, no launcher filter and no shipping navigation link. Set `exported=true` for explicit ADB/Studio launch in the debug APK only. Follow MainActivity's current smallest-width classification/orientation and edge-to-edge setup locally; do not refactor MainActivity. Choose default 12 × 16 portrait on phone / 20 × 16 landscape on tablet when the Activity is created, not on each window resize.
   - [x] Implement `RendererInspectionScreen` with hoisted scene/playback state and one `LaunchedEffect`/`withFrameNanos` clock while playing. Lifecycle pause sets `playing=false` and clears the time baseline; return/recreation is paused and requires Play. Disposal cancels the clock. Inspecting this tool does not create a production game ViewModel/loop.
   - [x] Controls: previous/next scene, phone/tablet fixture profile, Play/Pause, Reset, interval back/forward, phase slider with exact phase presets `0, .25, .35, .5, .75, 1`, and speed `240/480/960` ms. Scene/profile/seek/speed changes pause playback; Reset selects interval zero/phase zero; replay after the final endpoint explicitly resets first. Repeated actions are idempotent where appropriate. Keep the host's orientation policy even when choosing a synthetic grid profile.
   - [x] Use existing forest/panel/cream/lime tokens and bundled typography, 16dp gutters, system insets and at least 48dp targets. Keep board bounds independent of scrollable controls: stack on phone, use a board/control rail on wide tablet, fall back to bounded board plus scrollable controls when needed. Use Foundation controls already available, visible focus/selection, string resources in `src/debug/res/values/strings.xml`, and accessible Play/scene/slider descriptions. No new art or gallery layout is needed.
   - [x] Add `RendererInspectionTest.kt`: exact phase selection, reset/reverse seek, pause on Activity background/recreation with explicit resume, repeated Play, profile retention under resize and readable/reachable controls at 200% font scale. Use Compose's controlled clock and Activity lifecycle transitions rather than wall-clock sleeps.

7. **Verify on Android, inspect release isolation and gather native evidence.**
   - [x] Request/launch emulators through **Android Studio Running Devices** per AGENTS.md. If Studio cannot be controlled, ask Dev to launch them there; continue independent build/geometry work. Confirm Studio visibility before claiming that workflow complete. Run `./gradlew.bat :app:connectedDebugAndroidTest` on the chosen device; preserve full existing navigation/entry tests.
   - [ ] Launch debug viewer explicitly with `adb -s <serial> shell am start -n com.acp.snakemath/.debug.renderer.RendererInspectionActivity`. Verify required **API 34 phone portrait and tablet landscape** scenes, fixed grid under resize, background/return pause, native labels/controls at 100% and 200% font scale, and actual displayed orientation. API 23 bitmap/render smoke and API 36 orientation checks should also be attempted when those devices exist; otherwise record the unverified compatibility separately without closing inherited gaps.
   - [x] Scene catalog must cover four straight headings, clockwise/counterclockwise turns, short/six-cell/long poses, READY/first direction, growth, lethal positional freeze, terminal/reset, head and tail crossing each edge, a turn beside an edge, two-axis seam history, repeated-body crossings with labels, full-board-length Classic pose and repeated trails longer than board area. Exercise every specified phase on both board profiles through geometry/device tests. Synthetic scenes are not new gameplay rules.
   - [x] Save representative native captures per profile under `docs/verification/T-008/captures/` as `<profile>-<scene>-i<interval>-p<phase>.png`, with a table of device/API/density/font scale/scene/fraction and source reference. At minimum capture straight, curve, neck/tail close-up, head wrap, tail wrap, corner wrap, growth/freeze and label-overlap examples. Use binary-safe capture tooling; visually inspect images, compare against the primary reference and ask Dev to review the concrete native result before recording visual approval.
   - [x] After warm-up, measure **30 seconds each** of ordinary and dense/repeated-route playback per available profile; explicitly replay finite scripts as necessary and mark resets. Use Studio/System Trace or Android frame statistics already available; record exact method, build, device/refresh rate, script length, sample count, percentiles/over-budget counts where provided, and unavailable metrics. Aim for the actual display budget (16.7 ms at 60 Hz); quantify/tune observed allocation or frame problems. Emulator/debug measurements are scoped evidence, not release performance acceptance. Test retained history remains bounded by visible length after many commits.
   - [x] Run `./gradlew.bat :app:assembleRelease`. Discover the resulting APK/tool paths; use SDK `apkanalyzer manifest print <release-apk>`, `apkanalyzer dex packages --defined-only <release-apk>` and resource inspection to verify no `RendererInspectionActivity`, `com.acp.snakemath.debug.renderer` classes, `inspection_*` strings or fixture assets. Save proof in `release-isolation.md`. A debug boolean guard alone is insufficient. Do not configure signing or publish the unsigned/local release build.

8. **Self-review, final verification and accurate handoff.**
   - [x] Review actual diff against P-008/DD-015–DD-017 and all review-focus cases; follow applicable execution/review skills without assuming unrestricted delegated implementation. Verify no new Android/Compose imports or behavior changes in `core/model/` / `core/game/`, no gameplay navigation edits and no unrelated source/art/toolchain changes.
   - [x] Run final `./gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`, relevant connected tests after the last source change, release isolation and `git diff --check`. Inspect actual reports/counts/warnings; diagnose failures with the local debugging skill. Repeat only when a new change or unresolved failure warrants it.
   - [x] Write `docs/worklog/T-008-YYYY-MM-DD.md` from the unchanged template and `docs/verification/T-008/README.md` linking RED→GREEN, geometry/device/capture/performance/release evidence and Dev's visual decision. Carry forward Session A model/session accounting above; total sessions and whole-unit correction/rework/wait metrics remain unknown unless established. Use `done`, `partial` or `discarded` honestly.
   - [x] Record actual new defects/limitations as next-unused `ISS-nnn` records using their template. Update task/checklist/tracker only against evidence; leave failed or unavailable required acceptance unchecked. Inherited M1 gaps and ISS-010 remain separate. Hand off M4 planning without implementing it; commit/push only if explicitly authorized later.

**Execution outcome (2026-11-29):** Steps 1–6 and available-device verification are implemented and recorded in the [worklog](../worklog/T-008-2026-11-29.md) and [verification index](../verification/T-008/README.md). Final builds, 69 JVM tests, 62 phone instrumented tests and release exclusion pass; both available profiles pass 10 renderer checks at 200% text. Dev accepted appearance. The unchecked API 34 tablet requirement remains unavailable ([ISS-011](../issues/ISS-011-renderer-native-acceptance-coverage.md)); API 23 is also unverified. Measured emulator frame cost remains over budget after tuning ([ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md)). APK Analyzer was absent, so step 7 used installed AAPT2 and defined DEX enumeration with retained raw outputs, as documented in [release isolation](../verification/T-008/release-isolation.md). Checked implementation/evidence items do not imply overall acceptance or release readiness.

## Definition of done

- [x] **M3.1:** Phone 12 × 16 and tablet 20 × 16 fit square cells in a rectangular grid inside the approved rounded frame; corner/edge cells and wrap art are not cropped; resize does not change scene grid.
- [x] **M3.2/M3.3:** One continuous locally shaded body/taper with sparse clipped spots and one shadow; no pods, separate tail stamp, visible rings or detached markings in the native review scenes.
- [x] **M3.4:** Imported atlas hash matches; exact crop/alpha/feather, unchanged face, `1.1 × bodyWidth` height and `0.59` anchor are verified; native neck/tail joins are continuous.
- [x] **M3.5:** Procedural identical apples render above body/shadow, optional fixture numbers remain readable and the head remains above them; no correctness styling or new raster asset.
- [x] **M3.6:** Stable-plan forward interpolation, immediate first heading/later 35% easing, growth tail hold, lethal positional freeze, four-edge/head/tail/two-axis wraps and explicit reset pass the matrix at specified phases. Engine outcomes/cells remain authoritative.
- [x] Visit-order tests prevent crossing-tail jumps; full-board-length and longer-than-board repeated routes render without truncation, and retained history grows with needed length rather than elapsed time.
- [x] Debug viewer controls, deterministic seek/reset, slow playback, lifecycle pause/explicit return and single-clock ownership pass JVM/native checks. Existing shipping navigation/entry tests pass; release artifact evidence proves viewer/classes/strings/fixtures absent.
- [ ] Required API 34 phone/tablet native captures and lifecycle/layout checks pass, and Dev's actual visual acceptance is recorded. Missing required native/visual checks keep the corresponding item and task result partial; API 23/API 36 compatibility gaps are explicitly recorded rather than inherited work being marked complete.
- [x] Fresh assembly, all JVM tests, lint, connected checks and release isolation results are recorded with exact limitations; scoped ordinary/dense timing evidence and any measured problems are included. No unsupported release-performance claim.
- [x] Worklog, task status and tracker match evidence; new actual issues are linked, existing user changes preserved, and the next handoff is M4 planning only.

## Existing behaviour that must not change

- Home's bounded no-scroll layout, `0.8.em` title, native controls, dual labeled best-score placeholders, forest theme and bundled fonts/artwork.
- Home → Modes/Difficulty → honest non-playable destinations; first-action/stale-callback guards, Back paths, selected mode/difficulty and fresh-process Home policy.
- T-007's head-first immutable cells, stable plan, two-turn queue, wrapped movement/collision, vacating-tail rule, +10/one-cell growth, full-board completion and DD-015 unoccupied-cell spawning without relocation.
- No MDAS body penalties/reset/length cap, new math bounds, extra skins/themes or loading approval is introduced. Renderer widths, shadows and tongues do not enlarge hit cells.
- Current toolchain, module layout, package boundaries, resource allowlist and open M1/ISS-010 acceptance status.

## Files and lines that matter

Paths below are exact; package prefixes are expanded per source set. New files have no existing line numbers. Existing line positions may shift; named declarations are the stable targets.

| Path | Planned action / responsibility |
|---|---|
| `app/src/main/java/com/acp/snakemath/core/ui/drawing/RenderHistory.kt` | Create immutable visit history/reducer; no Android/Compose |
| `app/src/main/java/com/acp/snakemath/core/ui/drawing/RenderPose.kt` | Create render pose/apple values and Classic adapter; no Android/Compose |
| `app/src/main/java/com/acp/snakemath/core/ui/drawing/BoardGeometry.kt` | Create pure rectangular fit/layout values |
| `app/src/main/java/com/acp/snakemath/core/ui/drawing/SnakeGeometry.kt` | Create pure rounded route, ordinal samples/interpolation/wrap translations |
| `app/src/main/java/com/acp/snakemath/core/ui/drawing/SnakeBodySections.kt` | Internal pure pose-lifetime section cache, added after measured dense-route cost; same route, shading and sampling fidelity |
| `app/src/main/java/com/acp/snakemath/core/ui/drawing/PreparedSnakeHead.kt` | Create one-time bitmap extraction/preparation/cache |
| `app/src/main/java/com/acp/snakemath/core/ui/drawing/GameBoard.kt` | Create reusable board composable/draw orchestration |
| `app/src/main/java/com/acp/snakemath/core/ui/drawing/SnakeDrawing.kt` | Create continuous ribbon/taper/spots/shadow/head drawing |
| `app/src/main/java/com/acp/snakemath/core/ui/drawing/AppleDrawing.kt` | Create procedural apples and optional fixture text drawing |
| `app/src/main/java/com/acp/snakemath/core/ui/theme/Color.kt` | Extend named color tokens; preserve all current defaults |
| `app/src/main/java/com/acp/snakemath/core/ui/theme/Dimens.kt` | Extend named board/frame dimensions; preserve all current defaults |
| `app/src/main/java/com/acp/snakemath/core/ui/theme/GameDrawingTokens.kt` | Create drawing-specific ratio tokens |
| `app/src/main/res/drawable-nodpi/snake_path_parts_v1.png` | Copy allowlisted atlas unchanged |
| `app/src/main/res/values/strings.xml` | Add reusable board accessibility description only; inspection copy stays debug-only |
| `app/src/debug/AndroidManifest.xml` | Create explicit-launch debug Activity entry, no launcher filter |
| `app/src/debug/java/com/acp/snakemath/debug/renderer/RendererInspectionActivity.kt` | Create debug host, orientation policy, theme/insets |
| `app/src/debug/java/com/acp/snakemath/debug/renderer/RendererInspectionScreen.kt` | Create hoisted controls, lifecycle ownership and frame clock |
| `app/src/debug/java/com/acp/snakemath/debug/renderer/InspectionScenes.kt` | Create deterministic inspection catalog and frame selection |
| `app/src/debug/java/com/acp/snakemath/debug/renderer/InspectionPlayback.kt` | Create pure playback transition seam |
| `app/src/debug/java/com/acp/snakemath/debug/renderer/GameBoardPreviews.kt` | Create themed previews; fixtures excluded from release |
| `app/src/debug/res/values/strings.xml` | Create `inspection_*` names for all viewer copy/descriptions |
| `app/src/test/java/com/acp/snakemath/core/ui/drawing/BoardGeometryTest.kt` | Create pure board-fit checks |
| `app/src/test/java/com/acp/snakemath/core/ui/drawing/RenderHistoryTest.kt` | Create pure lifting/retention/reset checks |
| `app/src/test/java/com/acp/snakemath/core/ui/drawing/ClassicRenderAdapterTest.kt` | Create engine-contract presentation checks |
| `app/src/test/java/com/acp/snakemath/core/ui/drawing/SnakeGeometryTest.kt` | Create route/interpolation/wrap checks |
| `app/src/test/java/com/acp/snakemath/core/ui/drawing/SnakeBodySectionsTest.kt` | Verify interior reuse, moving-end alignment, short/growth fallback and repeated-corner fidelity |
| `app/src/testDebug/java/com/acp/snakemath/debug/renderer/InspectionScenesTest.kt` | Create debug-only pure fixture checks |
| `app/src/testDebug/java/com/acp/snakemath/debug/renderer/InspectionPlaybackTest.kt` | Create debug-only pure clock transition checks |
| `app/src/androidTest/java/com/acp/snakemath/core/ui/drawing/PreparedSnakeHeadTest.kt` | Create bitmap native tests |
| `app/src/androidTest/java/com/acp/snakemath/core/ui/drawing/GameBoardTest.kt` | Create Canvas native tests |
| `app/src/androidTest/java/com/acp/snakemath/debug/renderer/RendererInspectionTest.kt` | Create viewer/lifecycle/layout native tests against debug build |
| `app/src/main/java/com/acp/snakemath/core/model/ClassicState.kt:13` | Read/preserve existing snapshot contract; no production edits |
| `app/src/main/java/com/acp/snakemath/core/model/PlannedMove.kt:4` | Read/preserve fixed plan contract; no production edits |
| `app/src/main/java/com/acp/snakemath/core/game/ClassicEngine.kt:11` | Read/preserve engine transitions; no production edits |
| `app/src/main/java/com/acp/snakemath/app/MainActivity.kt:12` | Read current host policy; no shipping Activity edit |
| `app/build.gradle.kts`, `gradle/libs.versions.toml` | Inspect/preserve existing stack; default debug source sets need no new dependency or build type |
| `docs/verification/T-008/README.md`, `docs/verification/T-008/release-isolation.md`, `docs/verification/T-008/captures/`, `docs/verification/T-008/performance/` | Create actual evidence index/artifacts during Session B |
| `docs/worklog/T-008-YYYY-MM-DD.md`, `docs/task-tracker.md`, this task | Record outcomes from actual evidence; do not rewrite reusable templates |

## Reference

**Primary image:** approved final snake on the board, [grid-mdas-joins-v3.png](../assets/game/path-snake/grid-mdas-joins-v3.png).

![Approved smooth-joins v3 snake with continuous shaded body, tapered tail, sparse spots and original atlas head on the reference board.](../assets/game/path-snake/grid-mdas-joins-v3.png)

Written acceptance overrides the historical browser rules/checkerboard: preserve the image's snake character, head scale/attachment, body/tail continuity and sparse markings; use native field/frame tokens, rectangular playable clipping and border wrapping. The debug viewer is a developer tool using existing controls, not a proposed production gameplay screen.

Authoritative supporting text: [P-008](P-008-custom-snake-rendering.md), [DD-016](../decisions/DD-016-renderer-inspection-viewer.md), [DD-017](../decisions/DD-017-native-renderer-presentation-contract.md), [v3 exact crop/geometry](../assets/game/path-snake/smooth-joins-v3.md), [current renderer formulas](../assets/game/snake-grid-gameplay-prototype.html), [tokens](../design-system/tokens.json), [native handoff](../android-prototype-handoff.md), [architecture §9](../architecture.md#9-rendering-and-adaptive-layout), [asset allowlist](../assets/README.md) and [T-007](T-007-classic-game-engine.md).

Current official references fetched via Context7 on 2026-11-29: [drawing/cache](https://developer.android.com/develop/ui/compose/graphics/draw/modifiers), [draw-phase state](https://developer.android.com/develop/ui/compose/phases), [withFrameNanos](https://developer.android.com/reference/kotlin/androidx/compose/runtime/package-summary), [Lifecycle events](https://developer.android.com/jetpack/androidx/releases/lifecycle), [source sets](https://developer.android.com/build/build-variants), [manifest merging](https://developer.android.com/build/manage-manifests) and [APK Analyzer CLI](https://developer.android.com/tools/apkanalyzer). Recheck APIs against installed versions in Session B; these references authorize no upgrades.

## Out of scope

- Shipping playable screens, swipe handling, game ViewModel/logical loop, production pause/retry/results/HUD, persistence and score integration.
- MDAS generation, evaluation, difficulty bounds/lives or final answer-label UI; sample numbers are visual fixtures only.
- New runtime art, pod/tail image stamps, skins/themes, loading animation or decorative field illustrations.
- Changing engine/config/state APIs, collision/spawn rules or ISS-010; rebuilding the foundation/toolchain, adding modules/libraries/services or editing shipping navigation.
- Closing all inherited TalkBack/device/rotation/Studio acceptance or claiming browser/emulator debug timing proves release readiness.
- Implementation in this Session A, inferred task approval, automatic commit/push/merge, signing or publication.
