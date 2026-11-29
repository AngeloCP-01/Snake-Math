# P-008 Custom snake rendering — proposal

**Proposed by:** Codex, following Dev's request for the next milestone proposal · **Date:** 2026-11-28 · **Status:** agreed on 2026-11-29 by Dev (“yes agree” to the complete written P-008 and task-drafting question).

**Roadmap scope:** M3.1–M3.6, Custom Snake Rendering. On 2026-11-28 Dev selected the renderer plus a debug-only animated inspection viewer (“yes agree”), recorded in [DD-016](../decisions/DD-016-renderer-inspection-viewer.md). Dev agreed to this complete written proposal on 2026-11-29; [DD-017](../decisions/DD-017-native-renderer-presentation-contract.md) records its presentation contract. Dev subsequently **separately approved [T-008](T-008-custom-snake-rendering.md)** on 2026-11-29 (“yes” to the task/execution question), selecting `sol-high` inline execution in a new Session B. Both gates are satisfied; implementation has not started and remains outside this Session A.

**Planning profile / accounting:** Project-requested `sol-high`; exact main runtime model ID/profile mapping unavailable. Local Superpowers **7.0.1** brainstorming and its builder-check resource are readable at `C:/Users/ThinkPad/.codex/plugins/cache/openai-curated-remote/superpowers/7.0.1/skills/`. Writing-plans is locally readable and in use after proposal agreement. One known user conversation covers this discovery/proposal/task review across 2026-11-28–29; the date change is not a second session. Builder contexts belong to that conversation. No native/build/performance results have been produced here.

**Read-only builder check:** One context requested `gpt-6.2-sol`/high; executed identity independently unverified. It identified corner clipping and first-move head orientation as consequential ambiguities. The revised proposal made rectangular playable clipping explicit and followed the browser's immediate initial heading, with later-turn easing unchanged. These agent recommendations were included in the written proposal Dev agreed on 2026-11-29. The review found no further host/release/history scope gap. Local file links and all eight template sections were checked; no implementation/native test was run.

## 1. Purpose, as I understand it

- **For whom:** Classic and future MDAS players; Dev reviewing the native snake before gameplay integration.
- **Problem:** [T-007](T-007-classic-game-engine.md) supplies tested committed cells and a stable planned move, but Android has no board/snake/apple renderer. Browser visual approval does not establish native appearance, wrap correctness or frame cost.
- **Business value:** Verify the defining visual character and difficult geometry before adding controls, lifecycle and scores. The initial game remains offline; no monetization is proposed.
- **Source of this understanding:** Dev's request and viewer selection on 2026-11-28; [tracker](../task-tracker.md), [T-007 worklog](../worklog/T-007-2026-11-28.md), [PRD rendering](../snake-math-prd.md#37-canvas-rendering), [PRD Development Approach](../snake-math-prd.md#development-approach), [architecture §9](../architecture.md#9-rendering-and-adaptive-layout), [native handoff](../android-prototype-handoff.md), [design system](../design-system/README.md), [tokens](../design-system/tokens.json) and [smooth-joins v3](../assets/game/path-snake/smooth-joins-v3.md).

## 2. Hypothesis

Build a reusable Compose Canvas board renderer and inspect it using deterministic scenes before connecting playable rounds. It receives immutable presentation data derived from committed grid cells, the engine-produced move plan, route history and an interval fraction. It neither advances the engine nor decides collisions, spawning, scores or growth. Keep drawing and its geometry under `core/ui/drawing/`; preserve Android-free `core/model/` and `core/game/` and the existing single-module stack.

The debug-only viewer runs scripted scenes through that same renderer, with simple scene selection, play/pause, interval scrubbing and reset. It provides native review of the approved appearance and the additional native wrap behavior. The controls and fixture coverage below were agent recommendations included in the written proposal Dev agreed on 2026-11-29. Exact interfaces, files and ordered implementation steps belong in the separately reviewed task.

### Approaches considered

| Approach | Trade-off / selection |
|---|---|
| A — Renderer with previews and instrumented fixtures only | Least inspection-host work, but continuous motion is less convenient to inspect manually. Considered and not selected. |
| B — Same renderer plus a debug-only animated inspection viewer | Adds a small developer surface, while allowing repeatable review of motion and frame phases before M4. Recommended by Codex; selected by Dev on 2026-11-28. |
| C — Integrate playable Classic now | Earlier playability, but combines M3 with M4 controls, loop, lifecycle and results. Excluded by the milestone boundary; not presented as a user-approved alternative. |

### Rendering and integration boundary

- **Input:** Board size, ordered head-first snake pose, committed/active headings, engine plan, explicit visual history/session identity, collectibles and clamped interval fraction. A presentation adapter may derive these from valid engine snapshots. Keep generic draw geometry able to represent repeated route cells for future MDAS crossings without adding an MDAS engine.
- **Stable forward interpolation:** Animate toward the existing plan, never a recomputed direction from later queued input. Advance the head while holding the tail for growth. When leaving READY, face the first planned direction immediately, matching the approved browser's `steer` behavior; the presentation adapter tracks that first-interval distinction without changing the engine's committed heading. On later turns, ease from the previous travel direction to the active one over the first 35% of the interval. For a lethal Classic plan, hold head/tail position until commit while retaining the applicable head-turn behavior. READY and terminal scenes are still. Preserve the attempted terminal heading and the last valid body supplied by the engine.
- **Shared route:** Derive body, integrated tail, spots, shadow and head attachment from one rounded centerline and its tangents. Preserve visit order and enough trail for the full visible snake. Use unwrapped route coordinates or explicit seam metadata; wrapped cell centers alone must not create a line across the field. Retain the departing corner while it is still needed for the tail.
- **Wrapping:** Draw translated route/art copies clipped to the full rectangular playable grid, including corner-adjacent cases. Place that rectangle wholly inside the rounded field/frame, with any required corner clearance outside playable cells; never apply the rounded field's mask to grid cells or their wrapping art. Retain token colors, border and outer/inner rounding in the surrounding treatment. Head, body and tail use the same translation and tangent data. The decorative frame must not hide a strip of playable edge cells. Geometry does not alter collision occupancy.
- **History ownership:** The presentation layer owns route history and accepts explicit new-session/reset identity. A scene reset starts at its initial pose/fraction; spawning and ordinary wrapping preserve history. Scrubbing reconstructs the selected scripted frame deterministically, rather than appending false visits. Retention follows required snake length, including repeats, rather than a fixed board-area cap; obsolete history is discarded.
- **Layer order:** Field/grid, snake shadow/body/tail, apples and any supplied fixture labels, then head. Overlapping body sections render normally. All answer-like fixture apples share one visual style, with labels above the body; no correctness cue is introduced.
- **Artwork:** Copy only the allowlisted gameplay atlas unchanged into `drawable-nodpi` during approved implementation. Crop/mask its head once outside frame drawing using the exact v3 region, alpha thresholds and rear feather. Use no atlas body/tail stamps and no new raster art.
- **Caching:** Prepare atlas/immutable resources outside drawing. Cache reusable geometry/resources at the appropriate size/pose lifetime; recompute only what visual travel requires. Keep rapidly changing phase reads in drawing where practical. This is consistent with the official Compose [drawing modifiers](https://developer.android.com/develop/ui/compose/graphics/draw/modifiers) and [phase guidance](https://developer.android.com/develop/ui/compose/phases), fetched through Context7 on 2026-11-28; API details must be rechecked during implementation against the existing dependencies.
- **Viewer:** Put its Activity/manifest entry, controls, scripts and clock in the debug source set. Launch it explicitly from Studio or ADB; do not add a Home action or change shipping navigation. It is an inspection tool with scripted state, not a playable round. Proposed clock behavior: pause on backgrounding, require explicit playback on return, reset its time baseline and never catch up missed intervals. Release artifacts contain no viewer entry, controls or fixtures.

## 3. Proposed first version (MVP)

| In | Why |
|---|---|
| M3.1: Bounded Canvas field/grid/frame using approved tokens; fixed 12 × 16 phone and 20 × 16 tablet profiles with square cells | Establish reusable board geometry without building a gameplay HUD |
| M3.2/M3.3: Continuous shaded body, integrated taper, one underlying shadow and sparse clipped organic spots | Preserve v3's smooth surface instead of recreating segmented pods |
| M3.4: Original cropped/rear-feathered atlas head, tangent alignment and eased turns | Preserve the approved face and seamless neck attachment |
| M3.5: Procedural apples using the approved colors, shape, highlight, stem/leaf and shadow | Match the existing asset contract without new images |
| M3.6: Forward-planned movement, wrap copies and a repeatable native review matrix | Check the moving character as well as static poses |
| Debug-only viewer, independent previews and deterministic geometry/Canvas checks | Let Dev inspect, freeze and reproduce difficult frames before M4 |
| Synthetic body-crossing/overlap scenes with sample numeric labels in the viewer | Check future MDAS route/layer compatibility without implementing its generator, UI or rules |
| Saved native captures and scoped frame-timing measurements | Distinguish actual Android results from browser references |

| Out (later) | Why it can wait |
|---|---|
| Playable Home → Classic/MDAS integration, swipes and game ViewModel/logical loop | M4/M6 retain active session ownership; DD-009's non-playable destinations remain |
| Production pause/resume/results, HUD, retry and saved best scores | M4/persistence scope; inspection playback controls do not implement these |
| MDAS generation/evaluation/lives/difficulty bounds and production answer-label layout | M5/M6; sample viewer values are visual fixtures, not approved numeric bounds |
| New skins, themes, replacement head art or loading motion | Outside the initial renderer; preserve visual approval boundaries |
| Decorative grass/rocks/leaf illustrations inside the field | Optional art is unnecessary to validate M3; retain the approved field/frame treatment and keep playable cells clear |
| Fixing all inherited M1 orientation/TalkBack/Studio gaps or ISS-010 | Separate issues remain open; M3 must not claim to close them incidentally |
| Dependency/toolchain upgrades, new modules, DI libraries or profiling services | Existing Compose/Android tooling is sufficient for the proposed scope |

## 4. Configurable, not fixed

These are input/engineering or debug controls, not new player settings.

| Setting | Who sets it | Default I propose | Why it should not be fixed |
|---|---|---|---|
| Board profile and available bounds | Host; viewer chooses explicit fixtures | Phone 12 × 16 portrait; tablet 20 × 16 landscape | Match both approved profiles; resizing changes cell pixels, not an existing scene's grid |
| Body width, sampling density and local shading resources | Implementer within v3 acceptance | Width `0.70 × cell`; v3 turn/taper/spot/head formulas | Native density/performance needs calibration; preserve the approved character |
| Scene and phase | Dev in the debug viewer | Still straight phone scene; playback starts explicitly | Reproduce exact edge/corner/join cases without swipe timing |
| Inspection playback speed | Dev in the debug viewer | 240 ms per scripted cell, with slower inspection available | Slow motion helps locate a seam; it does not set future gameplay speed |
| Optional fixture labels | Scene author | Absent on Classic scenes; fixed sample integers on crossing scenes | Inspect layering without introducing MDAS question or distractor policy |

## 5. Decisions I have made

| Decision | Reason | Easy to reverse? |
|---|---|---|
| Dev selected approach B, debug-only viewer plus renderer; [DD-016](../decisions/DD-016-renderer-inspection-viewer.md) | Explicit “yes agree” to the recommended inspection approach | Yes, through an explicit scope revision |
| Preserve T-007's stable plan/head-first order and DD-015's no-relocation rule | Existing approved engine contract, not a new product decision | No change within this proposal |
| Reuse Canvas, existing theme/fonts, procedural apples and allowlisted atlas | Established stack/visual contract; avoids new runtime art/dependencies | Engineering details can vary within the contract |
| Debug source-set host with deterministic scripts and no shipping navigation link | Keeps inspection reproducible and avoids pulling M4 into this milestone; included in Dev's 2026-11-29 proposal agreement | Yes; scope revision required |
| Rectangular grid inside the rounded field/frame, and immediate first-plan facing on leaving READY | Preserves all playable edge cells and the browser's explicit initial-orientation behavior; later turns still ease; accepted in [DD-017](../decisions/DD-017-native-renderer-presentation-contract.md) | Yes; explicit proposal/decision revision required |
| Keep geometric tests independent of Compose where practical, within the drawing package | Deterministic geometry checks do not require moving rendering into game rules | Yes; exact seams left to the task |

## 6. Decisions that need business judgement (keep this short)

### D1. How should Dev inspect native rendering before playable integration?

| Option | What it costs / means |
|---|---|
| A — Previews and test scenes only | Smaller deliverable; manual continuous-motion inspection is less convenient |
| B — Also include a debug-only animated viewer | Adds inspection controls/fixtures; native motion is reviewable before M4 |

**Recommendation and recorded choice:** B; Dev selected it on 2026-11-28 and agreed to the complete written proposal on 2026-11-29. No unresolved product choice is currently identified. Dev subsequently separately approved T-008's concrete breakdown/acceptance and `sol-high` inline execution on 2026-11-29; implementation belongs in a new Session B.

## 7. How we will know it works

1. **Geometry:** Both profiles fit square cells in a full rectangular playable grid inside the rounded field/frame; no cropped corner cells, stretched cells, shortcuts across the board or drawing into surrounding controls. Viewer selects the proper profile for its phone/tablet host and offers explicit synthetic profiles for inspection; resizing retains the selected scene's grid. Verify supported portrait-phone and landscape-tablet hosts; record orientation-policy failures separately from usable fitting.
2. **Reference fidelity:** Compare native stills against [straight v3](../assets/game/path-snake/assembled-joins-straight-v3.png), [curve v3](../assets/game/path-snake/assembled-joins-curve-v3.png) and [board v3](../assets/game/path-snake/grid-mdas-joins-v3.png). These govern snake appearance; the design tokens govern the native field rather than the browser checkerboard. Dev reviews the native appearance; automated geometry checks alone do not approve visuals.
3. **Matrix:** Cover straight travel in all four directions, both turn senses, short/six-cell/long snakes, growth with a stationary tail, lethal-plan positional freeze, ordinary commit continuity and explicit reset. Inspect fractions `0`, `0.25`, `0.35`, `0.5`, `0.75`, `1` plus consecutive intervals. Assert immediate first-plan facing out of READY and, separately, head-turn easing on later turns. Short/repeated-cell scenes are synthetic rendering inputs, not new Classic configurations.
4. **Seams and overlaps:** Cover head and tail crossing each of the four edges, a turn beside a seam, simultaneous horizontal/vertical seam history, repeated cells and crossing bodies with visible fixture labels. Head/body/tail stay aligned without a neck gap, blunt tail cap, detached markings or per-segment rings. No wrap/spawn clears the visual trail. Include a full-board-length Classic path and a repeated-cell trail longer than board area to expose fixed-cap truncation.
5. **Viewer behavior:** Scene/phase is reproducible; scrubbing/reset does not accumulate bogus history. Backgrounding stops animation, returning requires Play and creates no catch-up or duplicate clock. Verify that the release build/merged release manifest contains no inspection Activity, fixture assets or launch path. Existing Home/Modes/Difficulty destinations behave as before.
6. **Verification:** The later task specifies deterministic geometry tests, device checks and capture names. Expected baseline commands are `./gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`, relevant `:app:connectedDebugAndroidTest` on a Studio-launched device, and a release assembly/manifest check for viewer exclusion. Test outcomes, reference comparisons and Dev's visual acceptance are recorded separately. Follow the Studio-visible emulator workflow in AGENTS.md; ADB visibility alone is insufficient.
7. **Performance evidence:** After warm-up, record at least 30 seconds each of ordinary and dense/repeated-route playback with device/API, refresh rate, scene length, build type, capture method, frame-time percentiles and over-budget counts where the tool provides them. Aim for the display frame budget (16.7 ms at 60 Hz); treat emulator/debug measurements as scoped evidence, not proof of release performance. Record any unmeasured metric as unavailable; quantify observed cost before changing sampling. History retention must remain proportional to required route length, rather than total elapsed session time.

## 8. Risks and what I do not know yet

- **Native wrap extension:** The browser reference does not wrap. Unit geometry cases plus frozen native phases must demonstrate continuous seam travel before claiming a faithful port.
- **Route/history contract:** Engine snapshots do not contain historical sub-cell tangents. The task must define an explicit presentation-history/reset boundary, reconstruct from trusted ordered poses/commits and preserve tail corners without a second game authority. [ISS-010](../issues/ISS-010-classic-state-construction-contract.md) remains non-blocking debt; use engine-produced command states and separate synthetic render fixtures.
- **Raster preparation:** Alpha thresholds, visible bounds, feather and scale can produce a neck seam even when geometry passes. Use the exact approved crop/mask contract and native zoomed comparisons; preserve source checksum.
- **Frame/memory cost:** Dense strip shading and long repeated routes may be expensive. Inspect actual Android cost and retain reusable resources; do not add an MDAS length cap, relocation or penalty as a rendering optimization. Very long MDAS-session/release profiling remains future integration work.
- **Labels and compact controls:** Sample labels check overlap order, not final M6 readability across every difficulty. Viewer controls should use existing native styling, string resources, accessible action descriptions and at least 48dp targets; exact arrangement is left to the task.
- **Acceptance availability:** [ISS-006](../issues/ISS-006-t005-native-acceptance-gaps.md) and [ISS-009](../issues/ISS-009-native-capture-interruption.md) remain open. Record unavailable device/Studio/capture checks honestly; no browser image or successful APK build substitutes for native visual review.
- **Next session:** Proposal agreement and separate [T-008](T-008-custom-snake-rendering.md) approval are recorded above. Start a new Session B with Dev-selected complex `sol-high`, inline execution; verify the profile/local skills, inspect the working tree/build configuration and run the task's baseline checks. No product implementation occurs in this Session A, and no commit/push is requested.
