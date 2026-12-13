# T-011 findings — no supported renderer correction

Approved scope: P-011/T-011 and DD-021/DD-022. Session B starts at
`ac44a7dd088e1546ea3b9fb935df0ed3cc75be51` with existing planning edits preserved.
The six-cell and 96-cell measurement fixture remains unchanged.

## Two leading hypotheses

| ID | Concrete symbols / hypothesis | Evidence / discriminator |
|---|---|---|
| H1 | `buildSnakeGeometry`, `SnakeBodySections.at`, `SnakeDrawing.prepare`: per-frame geometry/moving-end path work may account for length-dependent app CPU cost. | Source audit: complete rounded geometry rebuilt per frame; fixed middle sections and 28 ribbons are already pose-cached. CPU method/allocation capture is needed to attribute the remaining cost; no assumption that the existing cache is defective. |
| H2 | `SnakeDrawing.body`/`shadow`, clipping and wrap-copy submission of fixed ribbons/spots may dominate RenderThread/emulator work rather than fixed-ribbon construction. | T-010 identified RenderThread flush/main waiting, not a faulty symbol. New short/long gfxinfo windows provide current cost but cannot isolate physical GPU work. Installed Studio UI/native sampled capture is not exposed through the current tool set. |

## Audit

`GameBoard` uses `drawWithCache`: board size, pose/resources and layout changes
replace `SnakeDrawing`; phase is read in drawing. Queue-only owner updates keep
the pose/history contract. `SnakeDrawing` constructs fixed silhouette/ribbons
once per pose and updates moving ends per head/tail distance. `SnakeBodySections`
prepares initial/final routes and cached middle cross sections. `buildSnakeGeometry`
still builds the rounded route for each displayed fraction; `sampleRoute` uses
binary search. Spots and path submissions repeat for visible wrap copies. Head
decoding/cropping/feathering is already remembered outside drawing. Route visits
retain their ordinals and lifted coordinates. This audit alone supports no safe
performance correction or cache validity change.

## Correction gate

No correction selected. Two remaining short/long slots were reserved for matched
after measurements while attribution remained open; they are now released unused.
No renderer/owner/engine modification is authorized merely by a slow percentile.
Studio sampled-callstack/native and allocation attribution availability will be
recorded independently in the CPU case receipt. No new profiling tool is installed.

## Current observations / explicit next attempt

Short/long attempt 1 each has a valid 30s moving window and passing fixture.
Recent buffers: 119 frames each; latency p50 53.026ms / 333.187ms and p95
71.397ms / 489.679ms. Full-window jank is 485/1232 and 268/268 respectively.
Initial/final lengths are 6→9 / 96→99. These are length comparisons, not speedups.

CPU attempt 1 preserves the unavailable Studio UI and a complete `am help`
response with exit 255. New collector preparation incorrectly treated that help
exit as missing sampling support; no method capture ran. A matching fake now
reproduces the assertion failure and passes after checking complete profile
syntax instead of the help exit alone. This is new glue, not a repair to the
historical fixture/T-010 harness. Deliberately reserve **CPU attempt 2**, not a
hidden retry, for a 10s / 1000µs ART Java/Kotlin sampled fallback using existing
API34 `am profile`; no Studio/native frames are implied. Diagnostic probes are
excluded from frame before/after comparisons. The independent three-cell default
has now changed; CPU2 uses the same explicit 96-cell fixture, and its installed
APK hashes are recorded separately. No second frame baseline is needed without
a correction candidate.

## Bounded investigation outcome

Four consumed attempts: short1, long1, CPU1 and CPU2; no hidden retry. All four
playback fixtures pass with independent valid frame/movement windows. CPU1 did
not enable sampling because of the help-exit guard. CPU2's `am profile start`
and stop commands return 0 and the pull succeeds, but **the exported trace is
zero bytes**. It is not a usable sampled profile. The receipt correctly reports
`exported=false`; the parent briefly overstated export success in commentary
and immediately corrected that statement after inspecting the bytes. The cause
of the empty export is unknown and is not investigated further. Studio's native
sampled-callstack and separate sampled allocation UI are unavailable through
the exposed tool set. Allocation remains unused; CPU slot 3 remains unspent.

**Attribution remains inconclusive. Zero renderer or historical-harness
corrections are retained.** H1/H2 remain plausible and unisolated. Frame
percentiles plus source inspection do not identify a demonstrated causal
method or safe performance correction. There is no before/after performance
claim and no threshold weakening. CPU diagnostic frame timings, with a different
probe setting, are not compared as an optimization. The attempt matrix is closed
in `attempts.json`; T-010 evidence and its closed attempt ledger stay untouched.

Next discriminating work would require a separately scoped usable native/ART
method export or Studio profiling access on a recorded host, before selecting a
correction. No extra profiling, new dependency or broader fix is authorized by
this recommendation. Physical Vivo/Lenovo retests remain deferred, qualitative
evidence unless a controlled procedure is separately agreed. ISS-013 stays open.

## Required behavior and verification

The sole production change reduces `ClassicConfig.horizontal`'s range from six
cells to three, retaining row/head/direction/board/timing. Targeted tests went
assertion RED (3 failures / 20 tests against six cells) → GREEN. Both profile
owners now cover real growth, Pause Restart and terminal results Retry with new
session/history, zero score, empty queue and reset READY interval. The complete
94-test JVM suite passes. Four legacy default-dependent engine assertions were
corrected after the complete suite exposed them; the longer terminal script
remains an explicit six-cell engine fixture rather than changing that scenario.

The final required assembly/test-APK/JVM/lint invocation passes (94 JVM results
reused from the identical preceding passing run, 0 lint errors / 29 warnings).
The collector has 14 passing tests, including timeout-byte retention, monotonic
atomic allocation, exhausted-case independence, stale/wrong metadata, screenshot
independence, PID/reset/flags frame filtering, unequal controls/growth, minimum
30 frames and exact 10% boundaries. New collector fixes are not repairs to the
historical fixture. Reanalysis in `summary.json` preserves all accepted windows.

Native verification passes90 product tests plus two expected opt-in assumptions.
All96 native pose captures are retained; selected straight/turn/wrap images and
real-clock moving-frame samples were inspected. The12s screen recording is
retained without claiming every movie frame was decoded. See README.md.
Final review fixed three important collector integrity/comparison findings in
one offline pass;19 tests now pass. Missing measured-window growth endpoints
make the current samples ineligible for optimization comparison. One minor
off-axis negative pixel probe remains deferred as ISS-017; continuity and the
inspected frames remain valid, while the negative claim is narrowed. No
production renderer code or runtime probe changed;
the task's conditional release rebuild/exclusion gate is not triggered.
