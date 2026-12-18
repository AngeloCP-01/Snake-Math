# T-020 Draw the Classic snake with a reusable Canvas mesh

**Owner:** Dev with Codex · **Created:** 2026-12-16 · **Source:** [P-020](P-020-classic-renderer-performance.md) agreed by Dev on 2026-12-16 and [DD-034](../decisions/DD-034-classic-canvas-mesh.md).

**Approved on 2026-12-16 by Dev.** After agreeing to P-020, Dev separately answered “yes” to T-020 for implementation in a new Session B. Local builds, automated checks and emulator comparisons can resume in that session. Physical-phone testing remains paused, including T-019.

**Complexity and routing** — Complex. A cached curve must follow the moving ends through wraps, and frame comparisons must distinguish late commits from late display. Requested execution is `sol-high`, inline TDD with one independent read-only review of the final diff and evidence. Session A’s client configuration selected Astra High, exact runtime and effort unverified. Local Superpowers 7.1.0 brainstorming and writing-plans were readable under `C:/Users/ThinkPad/.codex/plugins/cache/openai-curated-remote/superpowers/7.1.0/skills/`. Confirm the execution profile and local Session B skills before starting.

**Session B handoff** — Begin with [Step 1](#1-preserve-the-baseline-and-isolate-the-new-option). Preserve the pending checkout, mark T-020 in progress and add the failing selector test before changing drawing code. Use the [verification commands](#verification-commands-for-session-b) on the local machine. Keep the reference renderer as the default and [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md) open pending evidence.

**Session B evidence** — [Findings](../verification/T-020/findings.md) · [Worklog](../worklog/T-020-2026-12-16.md)

## Requirement

Let Dev play Classic with a shaded triangle mesh on the local phone and tablet emulators. Meet [P-020 §7](P-020-classic-renderer-performance.md#7-how-we-will-know-it-works) at native resolution while keeping the existing renderer available as the default, control and fallback.

## Steps

Use executing-plans, test-driven-development, systematic-debugging for failures and verification-before-completion. For each behavior below, add the named check first, save the expected failure, implement the smallest change and rerun the same check. Record failing assertions separately from setup errors.

### 1. Preserve the baseline and isolate the new option

- [x] Inspect the tracker, proposal, decision, working tree, index, build configuration and prior worklogs. Record the actual starting revision, pending diff and input file hashes under T-020. Planning started on `feature/t018-classic-wrap-responsiveness` at `87ce82c` with pending T-018 and T-019 work. Preserve those changes, receipts and device allowances. Mark T-020 in progress when implementation begins.
- [x] Start with `ClassicRendererOptionsTest.meshRequiresSupportedClassicDraw`. Verify the existing launch parser needs a valid run ID, unknown modes and missing IDs yield reference, and the mesh is unavailable outside Classic. Check the capability boundary with the following assertions.

  ```kotlin
  assertFalse(useClassicMesh("canvas_mesh", true, 28, true))
  assertFalse(useClassicMesh("canvas_mesh", true, 34, false))
  assertFalse(useClassicMesh("canvas_mesh", false, 34, true))
  assertFalse(useClassicMesh("reference", true, 34, true))
  assertTrue(useClassicMesh("canvas_mesh", true, 29, true))
  ```

- [ ] Add debug mode `canvas_mesh` in `ClassicRendererExperiment.kt`. Implement `useClassicMesh(mode: String, classic: Boolean, sdk: Int, hardware: Boolean): Boolean` in debug. Resolve actual hardware support on the drawing Canvas. Provide a release factory returning null with no experiment string or mesh implementation. Keep all existing diagnostic modes and T-018 opt-in rules intact. Verify forced fallback renders the reference and records its effective identity.

### 2. Reuse the stable route without changing movement

- [x] In `ClassicMeshRouteTest.matchesReferenceAcrossPhases`, compare ordered points, tangent directions, distances, tail projection and head angle with `buildSnakeGeometry` within 1e-6 cell or radian. Cover phases 0, .01, .35, .5, .99 and 1, then rewind to .35. Include three cells, tight turns, repeated visits, growth, lethal plans and a new session with the same head ordinal.
- [x] Implement debug `ClassicMeshRoute(pose: SnakeRenderPose)` with `fun at(fraction: Float): SnakeGeometry`. Prepare the stable rounded prefix once per pose. Rebuild the final bend and neighboring tangent, project the tail within its visit interval and retain ordered history. Reuse stable samples without copying the whole list every frame. If required, add an internal read-only sample view in `SnakeGeometry.kt` while preserving the public defensive copy. Keep the original builder as the independent control.
- [x] In `ClassicMeshRouteTest.reusesMiddleButInvalidatesChangedPose`, require one stable build across several phases, identical stationary positions for lethal plans, correct heading changes, a held tail during growth and fresh data after retry. Reuse `SnakeBodySections` for middle and end sections. Prepare spots and the head transform once per frame before translation, including frames where only the angle changes.

### 3. Batch shading and draw through the existing board

- [x] In `ClassicMeshBufferTest`, cover two sections forming a quad, tapered zero width, a sharp inside bend, an empty span and a long route split across buffers. Require finite coordinates, valid indices, consistent color orientation, identical boundary vertices and stable buffer capacity after warm-up. Compare retained spans against exhaustive bounds for one, two and four copies, including a grazing corner.
- [x] Implement `ClassicMeshBuffer.prepare(sections: List<BodySection>)` and `visibleRanges(clip: BoardRect): IntRange` per bounded chunk. Return the conservative first-to-last interval range or an empty range. Compute paired vertices from point ± normal × radius. Map the width from the first to the last ribbon color. Keep adjacent sections in order, share one section at chunk boundaries and never connect unrelated spans. Merge ranges conservatively when that saves calls. Cache middle buffers and update end buffers in place.
- [x] In `ClassicMeshBoardTest.fourCopiesUseBatchedShading`, measure actual submissions on a 32-cell four-copy pose. For a 224-path control, assert `meshPaths == 0`, `meshCalls > 0` and `meshCalls * 10 <= referencePaths`. Require one head preparation, one spot preparation per distinct spot, and the same visible art as the control. Reject counting a fallback or omitted body as a win.
- [x] Add a small draw interface in `ClassicMeshLayer.kt` and matching debug/release factory `createClassicMesh(pose: SnakeRenderPose, head: Bitmap, session: ClassicRendererSession): ClassicMeshLayer?`. In `GameBoard` select the effective layer before geometry preparation. Keep reference construction lazy on a mesh draw. The mesh prepares one frame, then draws the existing shadow, base, clipped shading and spots, apples and head in the original order. Keep the static board and full rectangular clip. Share silhouette and spot math with `SnakeDrawing` where needed without constructing, updating or submitting ribbon paths on the mesh branch.
- [x] Use a cached 28 × 1 color texture from `GameDrawingTokens.ribbonColors`, clamped at both ends, with textured triangles through `Canvas.drawVertices`. Check Android’s current API contract through Context7 before implementation. Reuse paints, texture and primitive arrays, avoid per-copy geometry and discard stale resources after pose, size or session changes. Test the legacy reference independently after extracting shared code.

The shared layer is scoped to one pose and board size. Its factory returns a candidate only for a valid Classic mesh request. Call `supports` on each actual Canvas before preparing a frame. The board retains responsibility for translations, clipping, apple drawing and the ordering of layer passes.

```kotlin
internal interface ClassicMeshLayer {
    fun supports(canvas: Canvas): Boolean
    fun prepare(fraction: Float): SnakeGeometry
    fun artBounds(): BoardRect
    fun shadow(canvas: Canvas)
    fun body(canvas: Canvas, translation: RoutePoint, board: BoardSize, cellPx: Double)
    fun head(canvas: Canvas)
}
```

### 4. Verify identity, visuals and comparable courses

- [ ] Add `ClassicMeshBoardTest` cases for ordinary PLAY → Classic, reference by default, valid debug selection, unsupported Canvas fallback, pause/resume and retry. Record requested and effective renderer, actual path and triangle submission counts, phase, copy count and preparation counts on both modes using equal instrumentation. Keep historical trace formats readable. Count work at the actual draw sites. Exclude fallback runs from mesh claims.
- [x] Add `ClassicMeshCourseTest.sameLapOnBothBoards`. Reuse the matched 96 directions and 32-cell initial history. Verify every position, heading, fixed apple, axis crossing and tail exit for two laps. Require the original phone sequence and an equivalent tablet sequence with no growth or collision. Keep the original phone-only replay entry guard.
- [x] In the dedicated T-020 fixture use the real owner and profile. Parameterize the existing matched course helper by board size. Translate the interior loop by 0 or `columns - 6` horizontally and by 0 or 8 vertically, modulo that board. Translate the fixed apple with it. Require 12 × 16 on phone and 20 × 16 on tablet. Check both the four-copy case and other actual copy counts independently of grid crossings.
- [ ] Compare same-device, same-phase reference and mesh images, magnified differences and normal-speed motion. Include the [ISS-023 pose](../issues/ISS-023-vivo-visible-shading-pixel-parity.md) at 268 dp, head 50, phase 0, short and dense routes, growth, turns, corners and tail exit. Record differences separately from unchanged reference pixel tests. Check real swipes, queued late turns, backgrounds, resume and retry on both profiles. Capture visual evidence separately from timing.

### 5. Measure what the player sees

- [x] In `test_compare.py` reject wrong renderer, dropped coverage, stale IDs, cross-session gaps, missing route positions, repeated frozen poses disguised as smooth frames and unmatched controls. Check `10 * candidateRate <= referenceRate` only with positive reference rates in both repeats. Confirm zero baseline or missing exposure yields no ratio. Exercise timestamps on either side of one refresh, two refreshes, 100 ms and 500 ms.
- [x] Adapt the existing presentation queries in the new T-020 directory. Use fresh run IDs and the same APK pair for both renderers. Record hashes, emulator profile, actual graphics backend, refresh, resolution, build and trace health. Bind only the selected Studio-visible emulator. Keep serials and raw traces local. Leave earlier collectors and device settings untouched.
- [x] After local testing resumes, run Pixel 6 Pro API 34 at 1440 × 3120, then Pixel Tablet API 36 at 2560 × 1600. Launch only through Studio and confirm Running Devices visibility. At nominal 60 Hz, use interior, X, Y and XY placements with reference then mesh, then reverse placement and renderer order. This gives 16 runs per profile. After one warm-up lap, measure two full laps per run, including all tail exits. Bound each attempt at 240 seconds. Retain failed attempts, report incomplete coverage as partial and do not bridge missing intervals. Record ordinary play from three cells through growth with real swipes separately.
- [x] For each profile, placement and repeat, report active presented intervals, p50/p95/p99/max, counts and rates above 100 and 500 ms, tick intervals, accepted swipe to plan, plan to first visible motion and repeated poses. Match presentations to state and exclude paused time. Use measured refresh periods with up to 0.1 ms rounding tolerance at refresh boundaries only. Show matched active seconds and per-minute rates. Report actual stalls even if an operation marker is missing.
- [x] Review the diff against P-020, record shortfalls and distinguish renderer work from displayed gains. Update the task, tracker, ISS-013 and dated worklog with evidence and session accounting. Keep the default unchanged even on success.

### Verification commands for Session B

Use the project root in PowerShell. The first command is the initial red/green check. Repeat with the specific JVM test class for each later change. Use the selected emulator alone for connected checks, with Studio visibility confirmed. The T-020 Python files below are planned deliverables.

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests '*ClassicRendererOptionsTest' --console=plain
.\gradlew.bat :app:testDebugUnitTest --tests '*ClassicMesh*' --console=plain
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug :app:assembleRelease --console=plain
$dir = 'docs/verification/T-020'
python -m unittest discover -s $dir -p 'test_*.py'
python "$dir/inspect_release.py"
.\gradlew.bat :app:connectedDebugAndroidTest --console=plain
python "$dir/compare.py" --profile phone --capture --studio-visible
python "$dir/compare.py" --profile tablet --capture --studio-visible
python "$dir/compare.py" --report
```

Run the connected suite on each profile before its own capture. Require successful builds, no lint errors, all applicable tests passing, no unaccounted skips, no mesh selector or implementation in release, and matching reference and candidate identities. A valid report can still show missed performance targets.

## Definition of done

- [x] Ordinary debug Classic supports `smRendererMode=canvas_mesh` with a valid `smRunId`. Reference remains default. Unsupported, non-Classic, invalid and release paths retain reference behavior.
- [ ] Geometry, fallback, buffer, work, visual, gameplay and comparison checks pass. Mesh shading uses zero ribbon paths and at most one tenth of the reference shading submissions in the matched four-copy case.
- [ ] Both emulator profiles complete the full comparison at native resolution. At least 95% of active presented intervals fit one refresh and 99% fit two. No active gap exceeds 100 ms. Running p95 tick interval is at most 240 ms plus one refresh. Each affected plan shows motion within two refreshes.
- [ ] Player motion, responsive input and the visual contract hold. Evidence includes real play, matched frames, repeat results, build and release checks, and a linked worklog. Missed targets or missing evidence keep the result partial. Label a 10× stall reduction only when the matched repeatable baseline permits it. A rare baseline can still meet absolute targets.

## Existing behaviour that must not change

Preserve [DD-017](../decisions/DD-017-native-renderer-presentation-contract.md), three-cell starts, the two-turn queue, one 240 ms clock, no catch-up bursts, wrap and vacating-tail rules, growth, scoring, collision, retry, lifecycle and overlays. Keep all 28 colors, both clips, rounded body, taper, spots, shadow, apple ordering, original head and tongue. Preserve diagnostic options and all previous evidence.

## Files and lines that matter

Kotlin paths below use `app/src/<source set>/java/com/acp/snakemath/`. Drawing files are in `core/ui/drawing/` unless specified. Line ranges refer to the pending checkout.

- **main** — edit `GameBoard.kt:63–137` for layer selection and `SnakeDrawing.kt:13–170` for shared drawing math. Add `ClassicMeshLayer.kt`. Use `SnakeGeometry.kt:8–115`, `SnakeBodySections.kt:10–end`, `ClassicRendererOptions.kt:3–end` and `core/ui/theme/GameDrawingTokens.kt:10–end` as contracts. Limit any geometry constructor change to Step 2. Leave the owner and engine unchanged.
- **debug** — edit `ClassicRendererExperiment.kt:23–64` and `ClassicTrace.kt:73–128`. Add `ClassicMeshRoute.kt`, `ClassicMeshBuffer.kt`, `ClassicMeshDrawing.kt` and `ClassicMeshWork.kt`. **release** — mirror the null factory in `ClassicRendererExperiment.kt` and any shared no-op hooks in `ClassicTrace.kt`.
- **testDebug** — extend `ClassicRendererOptionsTest.kt`. Add `ClassicMeshRouteTest.kt` and `ClassicMeshBufferTest.kt`. **androidTest** — add `ClassicMeshBoardTest.kt`. Under `feature/classic/`, reuse `ClassicRendererReplayCourse.kt:8–end` and `ClassicRendererTraceTest.kt:39–end`, extracting shared helpers as needed. Add `ClassicMeshCourseTest.kt` and `ClassicMeshReplayTest.kt`. Preserve `ClassicWrapPhaseTest.kt` and `GameBoardTest.kt` as regressions.
- **Evidence** — create `docs/verification/T-020/` with `.gitignore`, `README.md`, `compare.py`, `test_compare.py`, `inspect_release.py`, `frames.sql`, `events.sql`, `findings.md` and sanitized `receipts/`. Ignore `local/` for raw captures and identities. Reuse [T-018](../verification/T-018/README.md) and [publication rules](../trace/README.md#public-verification-records). Update this file, [tracker](../task-tracker.md), [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md) and `docs/worklog/T-020-YYYY-MM-DD.md` using the actual implementation date.

## Reference

Use the [native corner-wrap image](../verification/T-008/captures/phone-corner-wrap-i0-p0.5.png) as the primary appearance reference. Match the same-device control for measured poses. Only imperceptible edge antialiasing or blending between existing colors is eligible for review. Visible seams, missing details, flicker, shape or style changes fail.

## Out of scope

Physical device visits, T-018 or T-019 continuation, changing the default, new frameworks or rendering surfaces, engine rule or scheduler changes, lower resolution, new settings, MDAS, commits and publication. A default switch needs separate visual approval and fresh paired lower-end phone evidence.
