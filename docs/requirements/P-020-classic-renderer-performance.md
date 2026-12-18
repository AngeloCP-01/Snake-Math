# P-020 Smooth Classic gameplay on the local emulator and phones — proposal

**Proposed by:** Codex for Dev · **Date:** 2026-12-16 · **Status:** agreed on 2026-12-16 by Dev

Dev answered “yes” to P-020 using the triangle-mesh approach on 2026-12-16. [DD-034](../decisions/DD-034-classic-canvas-mesh.md) records the decision. Dev separately approved [T-020](T-020-classic-canvas-mesh.md) on 2026-12-16 for implementation and local verification in a new Session B. Physical-phone testing remains paused, including [T-019](T-019-vivo-trace-import-reliability.md). [T-018](T-018-classic-wrap-responsiveness.md) stays partial. The reference renderer remains the default.

## 1. Purpose, as I understand it

- **For whom** — Players steering a long snake, especially through turns across borders, and Dev playing in Android Studio.
- **Problem** — A swipe can be accepted promptly while the player still sees a stationary snake. A delay can hide the next turn. The [Samsung real-play measurements](../verification/T-017/samsung-findings.md) recorded a median 0.33 ms from recognition to acceptance and 280 ms to the first displayed turn on the reference. Some of that delay is intentional because turns take effect at cell boundaries.
- **Business value** — Make steering predictable and let Dev use the local emulator for ordinary gameplay without repeating long device investigations before making a change.
- **Sources** — Dev’s request on 2026-12-16, [open performance issue](../issues/ISS-013-renderer-dense-frame-cost.md), [Vivo wrap observations](../verification/T-018/findings.md#fresh-vivo-diagnosis-on-2026-12-15) and the [presentation contract](../decisions/DD-017-native-renderer-presentation-contract.md).

## 2. Hypothesis

Replace the expensive part of drawing the snake first. In the [Vivo 32-cell comparison](../verification/T-014/findings.md#32-cell-shading-comparison-on-vivo), removing the shading draws while retaining geometry, clipping, spots and the head brought the 95th percentile of displayed frame gaps from about 83 ms to 33 ms. Restoring shading brought it back to 83 ms. One unshaded run still had a 1.73-second stall during a buffer swap. The later Vivo recordings had 18 gaps over 500 ms in usable wrap segments and none in usable interior segments. Coverage was unequal. These results justify changing how we draw shading and leave the remaining stalls unexplained.

[GameBoard](../../app/src/main/java/com/acp/snakemath/core/ui/drawing/GameBoard.kt) already reads motion during drawing. [SnakeDrawing](../../app/src/main/java/com/acp/snakemath/core/ui/drawing/SnakeDrawing.kt) caches middle paths, but the default still submits [28 bands](../../app/src/main/java/com/acp/snakemath/core/ui/theme/GameDrawingTokens.kt) for the middle and 28 for the ends per copy. Four copies mean 224 shading path calls, plus repeated spot calculations. [SnakeGeometry](../../app/src/main/java/com/acp/snakemath/core/ui/drawing/SnakeGeometry.kt) rebuilds the rounded history each frame. Android documents costs for [changing paths and clipping](https://developer.android.com/topic/performance/issues/render) and the limits of [drawing caches](https://developer.android.com/develop/ui/compose/graphics/draw/modifiers#drawwithcache). Reusing a path object still leaves drawing work.

## 3. Proposed first version (MVP)

| In | Why |
|---|---|
| Replace the Classic body’s shading paths with a strip of connected triangles. Map the existing 28 colors across its width using one small reusable color texture. Keep the original base silhouette and outer clip for the first version. | Shade the whole width together. Preserve the continuous outline, taper, spots, shadow and feathered head. Avoid generating a large moving bitmap. |
| Reuse the stable route and middle geometry for a planned move. Update the moving ends, including the neighboring bend and tangent samples. Compute spot positions and head transforms once per frame. | Save work in the interior too. Head travel changes the last bend, and growth holds the tail. Never reuse stale phase or turn data. |
| Build bounded mesh buffers once and reuse them. Submit only spans intersecting each translated board, with conservative margins for edges and overlaps. Keep the board clip, copy order and layer order. | Cross borders continuously without connecting opposite edges through the center. Keep the artwork visible until the last pixel leaves. Avoid a new full-length allocation per copy. |
| Keep the [existing logical clock](../../app/src/main/java/com/acp/snakemath/feature/game/GameViewModel.kt), ready swipe, two-turn queue, pause, explicit resume and 240 ms interval. Preserve monotonic interpolation and one commit per wake. | Maintain speed, collision and scoring. Separate late ticks from late presentation. If ticks remain late with cheap draws, investigate the scheduler next. |
| Make the candidate selectable in developer builds alongside the reference. Keep the reference on unsupported devices and as the default until the switch is approved. | Android lists [hardware support for drawVertices from API 29](https://developer.android.com/develop/ui/views/graphics/hardware-accel). Preserve API 23–28 and software Canvas behavior. Enable the new path for normal play on supported hardware only after review. |

| Out (later) | Why it can wait |
|---|---|
| New rules engine, faster game speed, skipped moves, lower resolution, flat snake, MDAS development or UI redesign | These change the game or bypass the work players need to see. |
| New framework, dedicated rendering surface or second game loop | The first change can use the existing Android Canvas. Revisit a separate surface if frame submission or waits still dominate. |
| More trace-import work, new phone visits or consuming the conditional T-018 comparison | [DD-031](../decisions/DD-031-classic-wrap-responsiveness.md), [DD-032](../decisions/DD-032-t018-vivo-diagnosis.md) and [DD-033](../decisions/DD-033-vivo-trace-import-reliability.md) retain their scope and limits. This proposal needs its own approval. |

## 4. Configurable, not fixed

| Setting | Who sets it | Default I propose | Why it should not be fixed |
|---|---|---|---|
| Renderer | Developer comparison, then capability check | Reference until accepted | Allow rollback and same-build comparison without player settings. |
| Local target | Dev’s Studio environment | Pixel 6 Pro API 34 at 1440 × 3120, then Pixel Tablet API 36 at 2560 × 1600 | Both local configurations use automatic graphics. Record the [actual emulator graphics backend](https://developer.android.com/studio/run/emulator-acceleration) and display rate when testing resumes. No configuration changes proposed. |
| Buffer layout and chunk size | Implementer | Reuse the existing section spacing and drawing tokens | Bound memory and indices for long routes. Preserve order when splitting geometry. |

## 5. Decisions I have made

Dev agreed to the proposal as a whole. The reasoning below is the author’s.

| Decision | Reason | Easy to reverse? |
|---|---|---|
| Start with a Classic board renderer rewrite inside Compose. Keep rules and state ownership intact. | The controlled shading result is stronger evidence than a guess about the engine. | Yes, keep reference selection. |
| Compare the same visible design, with explicit review of any edge differences. | [Canvas.drawVertices](https://developer.android.com/reference/android/graphics/Canvas#drawVertices(android.graphics.Canvas.VertexMode,int,float%5B%5D,int,float%5B%5D,int,int%5B%5D,int,short%5B%5D,int,int,android.graphics.Paint)) ignores paint antialiasing. [ISS-023](../issues/ISS-023-vivo-visible-shading-pixel-parity.md) shows why a single device is insufficient. | Yes, preserve existing pixel checks for the reference and show candidate differences separately. |
| Define “10× smoother” as a 90% reduction in long stalls per active minute alongside an absolute smoothness target. | Averages can hide freezes. A 60 Hz display has about 16.7 ms per refresh. | Yes, agree on the measure before comparison. |

## 6. Decisions that need business judgement (keep this short)

### D1. Which rendering approach should we pursue?

| Option | What it costs / means |
|---|---|
| A. Android Canvas triangle mesh | Reuses the board, Compose overlays and input. Has the smallest integration cost, but retains Android’s rendering queue and needs an older-device fallback. |
| B. Dedicated OpenGL ES board | More control over batching and GPU resources. [GLSurfaceView.Renderer](https://developer.android.com/reference/android/opengl/GLSurfaceView.Renderer) adds a render thread and context recreation. Requires snapshot handoff, pause synchronization and surface integration. |
| C. libGDX | [libGDX meshes](https://libgdx.com/wiki/graphics/opengl-utils/meshes) support batching and custom shaders. Adds a framework and lifecycle integration while still requiring custom geometry, shading and wrap handling. No project measurement establishes a speed advantage. |

**My recommendation** — A. If the same stalls persist after removing the path workload, use the remaining evidence to choose between B and a scheduling change. Reserve C for a broader product need.

### D2. What appearance differences can pass?

Under the agreed proposal, only differences in edge antialiasing and blending between the existing colors that are imperceptible at normal size and speed are eligible for review. Show paired stills, magnified differences and motion at the same phases on the local phone and tablet emulators and later on the target phone. Include the [previous failing pose](../issues/ISS-023-vivo-visible-shading-pixel-parity.md), a tight turn and both wrap axes. Missing details, changed silhouette, seams, flicker or a different shading style fail. Exact pixel equality would constrain the choice of drawing method. The earlier reference checks remain intact.

## 7. How we will know it works

**Verification scope** — Local checks resume in T-020 Session B. Physical-phone comparisons remain deferred. No new measurements were taken in Session A.

Use the current working tree on `feature/t018-classic-wrap-responsiveness` at base `87ce82c`, preserving the pending T-018 and T-019 changes. Record the starting diff and file identities before implementation. The control is [ClassicRendererOptions.Reference](../../app/src/main/java/com/acp/snakemath/core/ui/drawing/ClassicRendererOptions.kt) with shading, clipping and head enabled, board retention and shading culling disabled. Keep diagnostic overhead equal for both renderers.

- Once testing resumes, compare the same build, native resolution, refresh, graphics backend and route, alternating reference and candidate. Use the existing 32-cell, 96-move interior, horizontal, vertical and two-axis courses through tail exit. Repeat twice per placement and renderer. Include real swipes from three cells through growth and late turns. Separate emulator, phone, tablet and build results.
- At 60 Hz, aim for at least 95% of active displayed frame intervals within one refresh, 99% within two, and zero gaps over 100 ms, allowing timestamp rounding at refresh boundaries. Count stalls over 100 ms and 500 ms per active minute and report the worst gap. Claim 10× only with a nonzero, repeatable baseline and at least 90% fewer gaps over 100 ms per minute on matched exposure. If coverage is incomplete or stalls too rare, report counts and leave the ratio open.
- Verify the snake actually advances. Report tick intervals, accepted swipe to affected plan, plan to first visible turn and repeated poses. No lost valid turns, catch-up bursts or changes to pause, growth, wraps, self-collision or retry. Aim for a 95th-percentile running tick interval within one refresh of 240 ms and first visible motion within two refreshes of its plan.
- Verify zero per-band shading path draws on the candidate and at least 10× fewer shading submissions for the 32-cell four-copy case. Report this separately from displayed smoothness. Check short, dense, turning, growing and crossing poses against the [art contract](../assets/game/path-snake/smooth-joins-v3.md), including the tail, tongue, spots and apple layering.

**First delivery** requires a working, selectable Classic renderer in ordinary debug play, preserved behavior and reference checks, the submission reduction and the absolute frame and tick targets on both local profiles. A missed target is a partial result. A rare baseline can pass the absolute targets without establishing a 10× gain.

**Default switch** requires separate approval after visual review and a fresh paired comparison meeting the same absolute targets on a representative lower-end phone, proposed Vivo Y04. No existing visit or historical trace supplies that comparison. This remains a later decision. No zero-lag guarantee across arbitrary emulator loads.

## 8. Risks and what I do not know yet

- A tight bend can fold a triangle or expose a join. Check inner corners, edge coverage and repeated routes before accepting the result. Keep the reference if the artwork changes visibly.
- Buffer copies, the silhouette clip or swap waits might still dominate. Separate preparation, submission, tick and displayed timing before choosing another rewrite. The unshaded Vivo stall is a concrete warning.
- Local emulator graphics selection and host contention can change results. The [previous API 34 replay](../verification/T-018/findings.md) missed movement requirements even at reduced resolution. Keep the original resolution, record actual conditions and report missed coverage.

Planning used local Superpowers 7.1.0 brainstorming. The preferred planning profile is `sol-high`. Local client configuration selects Astra High, with the main runtime ID and effort unverified. An independent read-only builder review requested `gpt-6.2-sol` at high effort. Context7 served current Compose guidance because the pinned BOM had no indexed version. No dependency upgrade is proposed.
