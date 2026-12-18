# T-020 verification findings

T-020 adds a debug Classic Canvas mesh backed by an ordered route cache and bounded textured triangle submissions. The reference renderer remains the default. [Task](../../requirements/T-020-classic-canvas-mesh.md)

## Build and review

- Debug, instrumentation and release APKs assembled. All 118 JVM tests and 10 host tests passed. Lint reported zero errors. The release DEX inspection found zero mesh selector and implementation markers. [APK and test receipt](receipts/release-isolation.json)
- Both SQL queries ran against a preserved T-018 trace to validate query syntax. That trace predates the mesh and supplies no T-020 frame measurements.
- The read-only review identified an API 34 refresh parser gap, duplicate-series acceptance, lost presentation exposure around missing state, incomplete stall detection and uneven diagnostics. Host regressions cover the refresh parser, complete-series identity and missing-draw exposure.

## Native evidence

### Pixel 6 Pro API 34

Dev confirmed Studio Running Devices visibility at 1440 × 3120. SurfaceFlinger reported a 16,666,666 ns refresh period and the emulator OpenGL ES translator on the AMD Radeon host renderer. The connected suite passed 108 tests, with seven documented opt-in skips and zero failures. Coverage includes ordinary PLAY → Classic, mesh selection, a swipe, background pause, resume, restart, software Canvas selection and the original reference pixel checks. [Connected results](receipts/phone-connected.json)

The 32-cell, four-copy hardware Canvas check passed the 224-path reference control and the mesh limit of zero ribbon paths with at most one tenth as many shading submissions. The matched ISS-023 stills at 268 dp, head 50 and phase 0 show the tail, head, tongue, spots, apple and wrap edges in both draws. On the 938 × 1218 capture, 615 pixels differed by more than 20 levels in any RGB channel, with a maximum difference of 31. In the enlarged difference image the differences follow shading bands and edges. [Reference](receipts/phone-visual/head50-reference.png) · [Mesh](receipts/phone-visual/head50-mesh.png) · [8× difference](receipts/phone-visual/head50-difference-x8.png) · [Pixel counts](receipts/phone-visual/pixel-summary.json)

The 16 capture attempts completed using one APK pair. The checked 288-move fixture ran one warm-up lap and two measured laps per attempt. Ten traces met the required presentation and telemetry coverage. The two-axis mesh drew 4–6 triangle batches per four-copy frame across both repeats. The reference drew 224 shading paths per four-copy frame. [Per-run presentation, input and work results](receipts/summary.json)

| Placement | Repeat | p95 displayed gap, reference → mesh | Gaps over 100 ms, reference → mesh | Coverage limits |
|---|---:|---:|---:|---|
| Interior | 1 | 170.2 → 53.6 ms | 318 → 0 | Complete |
| Interior | 2 | 150.1 → 66.7 ms | 300 → 0 | Complete |
| Horizontal wrap | 1 | 257.6 → 74.4 ms | 438 → 15 | Reference |
| Horizontal wrap | 2 | 207.0 → 59.8 ms | 423 → 0 | Reference |
| Vertical wrap | 1 | 247.9 → 70.2 ms | 456 → 8 | Reference |
| Vertical wrap | 2 | 217.0 → 59.9 ms | 443 → 6 | Mesh |
| Two-axis wrap | 1 | 274.3 → 97.1 ms | 488 → 50 | Reference |
| Two-axis wrap | 2 | 268.0 → 65.0 ms | 503 → 0 | Reference |

In the two fully covered interior pairs, reference rates were 274 and 261 gaps over 100 ms per active minute. The mesh recorded zero across 53.0 and 54.3 active seconds, meeting the 10× stall-rate criterion for this placement. The wrap runs provide observed frame gaps with coverage limits, so their stall-rate ratios remain unqualified. All mesh runs missed the absolute smoothness criteria. Mesh p95 ticks ranged from 297.6 to 379.0 ms, and the worst displayed mesh gap was 256.3 ms.

### Pixel Tablet API 36

Dev confirmed the Pixel Tablet API 36 in Studio Running Devices at 2560 × 1600. SurfaceFlinger reported a 16,666,666 ns refresh period and the emulator OpenGL ES translator on the AMD Radeon host renderer. The suite passed 107 connected tests with seven opt-in skips and one older `visible_shading` pixel-parity failure. The archived pre-T-020 pair reproduced the failure at the same pose and phase. The T-020 pair was restored and verified for the timing comparison. [Connected results](receipts/tablet-connected.json) · [Baseline reproduction](receipts/tablet-baseline-parity.json) · [ISS-024](../../issues/ISS-024-tablet-visible-shading-pixel-parity.md)

The fixed 268 dp ISS-023 pose passed the four-copy hardware Canvas submission test on the tablet. The 536 × 696 stills used the same 12 × 16 fixture as the phone for the art comparison. Five pixels differed by more than 20 levels in any RGB channel, with a maximum difference of 25. The timed tablet fixture uses the actual 20 × 16 profile. [Reference](receipts/tablet-visual/head50-reference.png) · [Mesh](receipts/tablet-visual/head50-mesh.png) · [8× difference](receipts/tablet-visual/head50-difference-x8.png) · [Pixel counts](receipts/tablet-visual/pixel-summary.json)

All 16 tablet captures used the same verified APK pair as the phone. Twelve traces met the presentation and telemetry coverage checks. Four-copy frames on the two-axis course drew 4–6 mesh batches versus 224 reference shading paths in both repeats. [Per-run presentation, input and work results](receipts/summary.json)

| Placement | Repeat | p95 displayed gap, reference → mesh | Gaps over 100 ms, reference → mesh | Coverage limits |
|---|---:|---:|---:|---|
| Interior | 1 | 96.9 → 47.1 ms | 47 → 1 | Complete |
| Interior | 2 | 95.4 → 49.8 ms | 43 → 1 | Complete |
| Horizontal wrap | 1 | 99.5 → 48.9 ms | 53 → 0 | Mesh |
| Horizontal wrap | 2 | 95.6 → 61.9 ms | 48 → 3 | Complete |
| Vertical wrap | 1 | 98.1 → 48.2 ms | 47 → 0 | Reference and mesh |
| Vertical wrap | 2 | 122.2 → 52.1 ms | 107 → 1 | Complete |
| Two-axis wrap | 1 | 111.6 → 56.0 ms | 99 → 0 | Mesh |
| Two-axis wrap | 2 | 141.1 → 61.0 ms | 189 → 0 | Complete |

The two complete tablet interior pairs recorded 48.7 and 44.0 reference gaps over 100 ms per active minute and about 1.16 mesh gaps per minute in each repeat. This met the 10× stall-rate criterion for the interior. Mesh p95 ticks ranged from 293.5 to 308.9 ms, and the worst displayed mesh gap was 118.5 ms. Every mesh run missed the absolute smoothness criteria.

Separate ordinary PLAY → Classic input drove the three-cell snake to an apple on the native 20 × 16 board. The trace recorded the first swipe, three queued turns, rejected turns, four-cell commits and 266 presented mesh draws. One turn was accepted 234 ms into the current plan and applied 45 ms later. The after-collection image shows score 10. [Input receipt](receipts/tablet-ordinary-input.json) · [Ready](receipts/tablet-visual/ordinary-ready.png) · [After collection](receipts/tablet-visual/ordinary-grown.png)

### Remaining acceptance

Both emulators completed all 32 scheduled captures with zero failed capture attempts. Twenty-two individual runs met the coverage checks. Both interior comparisons met the stall-rate criterion. Wrap placements have at least one incomplete repeat, so their stall-rate ratios remain unqualified. The native frame, tick and first-visible-motion targets remain open.

Both emulator displays have matched stills for the fixed head-50 pose. Broader paired visuals, normal-speed motion inspection and equivalent direct touch-driven growth evidence on the phone emulator remain outstanding. Physical-phone testing stays paused.

### Proposed follow-up

Use one repeatable wrap placement per emulator to measure tick due to move commit, commit to frame submission, and submission to display presentation. Tie those intervals to the same move and frame identifiers. Existing traces show late ticks and late presentations, but they do not attribute the full delay to one boundary.

Bring the diagnostic through a separate proposal and task review. Once a boundary repeatedly explains the shortfall, propose one targeted fix and reuse the same paired course to verify it. Preserve the 240 ms game cadence and the physical-phone pause.
