# DD-034 Replace Classic shading paths with a Canvas mesh in debug play

**Decided by:** Dev · **Date:** 2026-12-16 · **Status:** accepted

**Satisfies:** [P-020](../requirements/P-020-classic-renderer-performance.md) and [T-020](../requirements/T-020-classic-canvas-mesh.md), separately approved by Dev on 2026-12-16

## Question

Which change should we pursue first to reduce freezes and improve steering feedback on the local emulator and phones?

## Options considered

| Option | For | Against |
|---|---|---|
| Android Canvas triangle mesh | Batches the existing shading colors while preserving board integration, input and overlays. | Needs edge review and a fallback for API 23–28 and software drawing. |
| Dedicated OpenGL ES board | Direct control over GPU resources and submission. | Requires a surface, render-thread handoff and lifecycle recovery. |
| libGDX | Provides batching and shader infrastructure. | Adds framework integration while the custom route, shading and wrap work remains. |

## Decision

Dev answered “yes” to P-020 using the triangle mesh. Use a Classic-only debug option for hardware Canvas on API 29 and newer. Keep the current renderer as the control, fallback and default. Preserve the [presentation contract](DD-017-native-renderer-presentation-contract.md), all 28 colors, game rules and 240 ms timing. Only imperceptible edge or color blending differences are eligible for visual review.

## Why

The [controlled Vivo comparison](../verification/T-014/findings.md#32-cell-shading-comparison-on-vivo) isolated a large pacing difference when shading submissions were removed. It also recorded an independent swap stall. The mesh targets that measured workload without committing to a new framework. This is the rationale presented in P-020. No complete fix has been demonstrated.

## Consequences

Compare actual displayed motion and game timing on both local profiles once testing resumes. A 10× claim requires at least 90% fewer gaps over 100 ms per active minute against a repeatable, nonzero baseline. Fewer draw calls alone cannot establish that result. The default switch requires a later decision, visual approval and matched lower-end phone evidence.

This work is independent of the conditional comparison in [DD-031](DD-031-classic-wrap-responsiveness.md) and [DD-032](DD-032-t018-vivo-diagnosis.md). Neither that allowance nor [DD-033’s Vivo visit](DD-033-vivo-trace-import-reliability.md) is used here. Local checks can resume in Session B. Physical-phone testing remains paused.

**Update (2026-12-23):** [DD-039](DD-039-mesh-default-in-test-builds.md) supersedes the current-renderer default for ordinary Classic in the debug and pacing builds only. The release conditions above still apply.

**Update (2026-12-24):** [DD-063](DD-063-mesh-in-release.md) brings the mesh to the release build too.
