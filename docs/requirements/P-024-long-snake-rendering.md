# P-024 Keep Classic responsive with a long snake — proposal

**Proposed by:** Claude for Dev · **Date:** 2026-12-23 · **Status:** agreed on 2026-12-23 by Dev in advance

**How it was agreed.** After seeing the emulator results below, Dev asked for this draft and authorized work through the task file and subagent implementation in the same message. Dev had not read this document at that point. Choices marked *agent choice* are open to correction when Dev reviews it.

## 1. Purpose, as I understand it

- **For whom:** anyone who plays Classic long enough to grow. MDAS will reuse the same snake later.
- **Problem:** play is fine with a short snake and becomes very slow with a long one. The game slows down too, because late frames delay each move.
- **Business value:** a good run should not become unplayable. Fixing this before M5 avoids building MDAS on a slow renderer.
- **Source of this understanding:** Dev's request and one emulator check on 2026-12-23, using the reviewed T-023 builds on the Pixel 6 Pro API 34 emulator. Each row is a single 40-second window.

| Case | Average fps | Gaps over 100 ms | Longest gap bucket |
|---|---:|---:|---:|
| Ordinary play, 4 cells, release-like build | 43.4 | 0 of 1,681 | 94 ms |
| Ordinary play, 5 cells, debug build | 31.9 | 4 of 1,286 | 200 ms |
| 96 cells, release-like build | 7.2 | 183 of 318 | 400 ms |
| 96 cells, debug build | 6.8 | 213 of 295 | 600 ms |

The 96-cell debug run made 152 moves in 60.2 seconds. The 240 ms cadence allows about 250.

## 2. Hypothesis

The default renderer fills 28 shading bands along the whole body, twice, on every frame. [T-020](../verification/T-020/findings.md) replaced those fills with a triangle mesh and cut stalls sharply for a 32-cell snake. The mesh is still an opt-in experiment, so ordinary play never uses it.

Wrapping probably makes this worse. The board draws one translated copy of the whole snake for every board period the unwrapped body spans, so a long snake that keeps crossing edges can be drawn many times per frame. Dev reported on 2026-12-23 that lag usually appears when wrapping around the edges. The mesh can already skip copies that fall outside the board.

I expect the mesh to remove most of the long-snake cost. It may not be enough at 96 cells. It still rebuilds one full-length outline every frame and uses it for the shadow, the base color and the clip. If the mesh misses the targets, that outline is the first thing to correct.

## 3. Proposed first version (MVP)

| In | Why |
|---|---|
| Compare the current renderer and the mesh at 32, 64 and 96 cells on the phone emulator, both inside the board and while repeatedly wrapping around the edges | Shows where lag starts, how much wrapping adds and whether the mesh fixes both. Dev asked for the wrap case on 2026-12-23. |
| At most one focused correction to the mesh if it misses the targets | Keeps the work bounded and attributable |
| Use the mesh automatically for ordinary Classic in the debug and pacing builds, with crickets and grass | Dev can play the result without launch arguments |
| Automatic fallback to the current renderer below API 29 or on a software canvas | Keeps every supported device working |

| Out (later) | Why it can wait |
|---|---|
| Release-build default | [DD-034](../decisions/DD-034-classic-canvas-mesh.md) requires Dev's visual approval and matched lower-end phone evidence first |
| Physical phones and the tablet emulator | Dev asked for the phone emulator only for now |
| MDAS rendering | MDAS is not playable yet |
| The 100× goal in [DD-036](../decisions/DD-036-classic-animated-board-performance.md) | It has its own evidence rules and spent budget |

## 4. Configurable, not fixed

| Setting | Who sets it | Default I propose | Why it should not be fixed |
|---|---|---|---|
| Renderer for a diagnostic launch | Developer, through the existing launch extras | Mesh for ordinary launches in debug and pacing | Keeps the current renderer available for comparison |

No player-facing setting is added.

## 5. Decisions I have made

| Decision | Reason | Easy to reverse? |
|---|---|---|
| Measure with Android's display statistics (`SurfaceFlinger --timestats`) | They report displayed gaps without the T-022 recorder, whose budget is spent | Yes |
| Judge on the non-debuggable pacing build | Debug overhead would blur the result | Yes |
| Keep the snake's look, colors, rules and 240 ms cadence | Dev approved them | Not applicable |

## 6. Decisions that need business judgement (keep this short)

### D1. Where should the mesh become the default?

| Option | What it costs / means |
|---|---|
| A. Debug and pacing builds now, release later | Dev can play it straight away. Release waits for the DD-034 conditions. |
| B. Every build now | Fastest to ship, but it skips the visual approval and phone evidence Dev agreed to. |

**My recommendation:** A *(agent choice under the advance approval)*. Recorded in [DD-039](../decisions/DD-039-mesh-default-in-test-builds.md).

## 7. How we will know it works

All targets apply to the pacing build on the Pixel 6 Pro API 34 emulator. *(Agent choice of numbers.)* Run each case twice, inside the board and on the wrapping course, and require every run to pass.

1. **96 cells:** at least 30 fps on average, at most 1% of displayed gaps over 100 ms, none over 250 ms, and at least 95% of the moves that 240 ms allows.
2. **32 and 64 cells:** the same limits.
3. **Ordinary short play:** no gap over 250 ms, and average fps at least 90% of the current renderer measured in the same session.
4. **Look:** matched stills show the same snake. Dev gives the final visual approval.

A miss is reported as a miss. Passing on an emulator does not prove smoothness on a phone.

## 8. Risks and what I do not know yet

- The mesh may still be too slow at 96 cells. The comparison decides this before any default changes.
- The emulator shares this PC's CPU and GPU with other programs. Alternate the run order, repeat each case and record what else was running.
- Edges or color blending could differ slightly from the current renderer. Existing pixel checks catch large differences, and Dev reviews the stills.
- The mesh has not been drawn together with crickets and grass in ordinary play. The task tests that combination.
