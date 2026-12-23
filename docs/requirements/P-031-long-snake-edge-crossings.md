# P-031 Smooth edge crossings for a long snake — proposal

**Proposed by:** Claude for Dev · **Date:** 2026-12-24 · **Status:** agreed on 2026-12-23 by Dev in advance, not yet read by Dev

**How it was agreed.** On 2026-12-23 Dev authorized Claude to continue through the next milestones. Dev has not seen this document. Every choice marked *Claude's choice* is open to correction.

## 1. Purpose, as I understand it

- **For whom:** everyone who plays with a long snake, in both modes.
- **Problem:** when a long snake lies across several board edges, the picture stutters. On the emulator MDAS drew about 15 fps at 96 cells and 18.5 fps at 64. Away from the edges it draws about 38 fps at the same length.
- **Business value:** smooth play. Dev says this is the top priority, and that edge crossings are where they usually see lag.
- **Source of this understanding:** Dev's request, [ISS-031](../issues/ISS-031-long-wrap-frame-rate.md), [T-027 timing](../verification/T-027/README.md#task-5-long-snake-timing-and-checks-2026-12-24).

## 2. Hypothesis

**What is slow.** The body's outline is a large, complicated shape. Android turns such a shape into a mask, a board-sized picture of where the shape is. The [Android guide](https://developer.android.com/develop/ui/views/graphics/hardware-accel) says a new mask is made every time a shape changes, and that this "can be expensive". Our outline changes every frame, because the head and tail move.

Each visible piece of the snake uses the outline three times: for its shadow, for its base color, and to trim the shading. A snake across many edges has many visible pieces, so it needs many masks per frame.

**The idea.** Stop using the outline. The body's shading is already drawn as small triangles, which are cheap. The outline is only needed for two things: a smooth edge and a shadow that does not darken twice. Both can be done with the same triangles:

- **Smooth edge:** add a strip one pixel wide on each side that fades out.
- **Shadow:** draw it as one solid shape on a temporary layer, then put that layer on the board at 40% strength. Overlaps cannot darken twice.
- **Spots:** draw the body on a second temporary layer, where spots can only land on body that is already there.

**Not proven.** An earlier trial joined all pieces, so it needed only three masks per frame. It gave about 22 fps. A snake inside the board also needs three, and gets 38 fps. So something besides masks also costs time near the edges. No profile shows what it is. That is why the first step is a cheap trial.

## 3. Proposed first version (MVP)

| In | Why |
|---|---|
| A throwaway trial, timed first, with a stop rule | Drops a wrong idea in about twenty lines of code |
| The body and shadow drawn without outlines, in both modes | The proposed fix |
| Before and after timing in the same session | PC load changes the numbers |
| Before and after pictures | Dev and Claude can judge the look by eye |

| Out (later) | Why it can wait |
|---|---|
| The release renderer | Waits for Dev's visual approval ([DD-039](../decisions/DD-039-mesh-default-in-test-builds.md)) |
| The 95% move limit | [T-028](T-028-move-timing.md), which runs next |
| Physical phones | Dev asked for the emulator for now |
| Edge difference in [ISS-029](../issues/ISS-029-long-snake-mesh-edge-blending.md) | Separate decision for Dev |

## 4. Configurable, not fixed

Nothing for the player. The width of the soft edge is one screen pixel and follows the cell size.

## 5. Decisions I have made

| Decision | Reason | Easy to reverse? |
|---|---|---|
| Draw without outlines ([DD-054](../decisions/DD-054-draw-the-snake-without-outlines.md)) *(Claude's choice)* | It removes the known cost on every frame. A cache only moves that cost to one frame per move. | Yes, one class |
| Do not build the cached middle part first *(Claude's choice)* | The spots slide along the whole body on every frame, so the middle is not really unchanged. See section 6. | Yes |
| Timed trial before the real work *(Claude's choice)* | Three earlier ideas failed only after they were built | Yes |
| Change only ordinary play. Renderer test launches keep the old drawing. *(Claude's choice)* | They are the comparison for the pixel tests | Yes |

## 6. The options compared

| Option | Expected result | Problem |
|---|---|---|
| A. Join all pieces into one outline | Measured: about 22 fps at 96 cells | Misses 30. Three masks per frame remain. |
| B. Cache the middle, draw head and tail per frame, with or without A | Unknown | See below |
| C. Draw without outlines | Unknown until the trial | Needs two temporary layers per frame, and Android warns that they are expensive |

**Why not B first:**

- **Spots.** They are placed by distance from the head, so all of them slide on every frame. They cannot be cached with the body. Trimming them needs the full outline again, or the temporary layer from C.
- **Rebuild.** The cache must be rebuilt after every move, every 240 ms. That frame does all of today's slow work plus the cache. Even at 30 fps a move has only about seven frames. If the rebuild frame passes 100 ms, far more than 1% of gaps are too long.
- **Shadow.** A cached 40% shadow and a moving 40% shadow darken twice where they meet. B needs C's shadow layer to avoid that.
- **Order.** Today the pieces are drawn one whole piece after another. A cache draws all middles together, so some crossings at the edges would look different.
- **Seams.** An overlap of the same color hides the joins inside the body. Only the outer edge would look slightly heavier for a few pixels.
- **Memory.** Two board-sized pictures, roughly 9 MB each on the test phone (estimate).
- **When to rebuild.** New move, growth, restart, cell size or board size. In pause nothing changes, but Android may drop a cached drawing, so it must be checked before each use.

If C fails its trial, one extra run measures the best that B could reach on top of C.

## 7. Decisions that need business judgement (keep this short)

None before work starts. Dev should look at the pictures afterwards. Where the snake crosses itself, the upper part gets a smooth edge instead of today's jagged one.

## 8. How we will know it works

1. Both modes, at 32, 64 and 96 cells across edges, and at 3 and 96 cells inside the board: at least 30 fps, at most 1% of gaps over 100 ms, none over 250 ms. Two runs each.
2. Inside the board, at least 90% of the frame rate of the unchanged build in the same session.
3. The pixel tests pass at today's limits.
4. The pictures show no gap, seam, dark patch or jagged edge.

## 9. Risks and what I do not know yet

- **The layers may cost as much as they save.** The trial finds out first.
- **Something else may be slow near the edges.** The trial includes a profile, so a failed trial still tells us more.
- **Soft edges may miss the pixel limit** at bends or at the thin tail. The limit stays. If it cannot be met, the task stops and reports.
- **PC load.** Roblox was visible in the last session. Before and after runs alternate to make the comparison fair.
- **The emulator is not a phone.** Real phones have other strengths and stay untested.
