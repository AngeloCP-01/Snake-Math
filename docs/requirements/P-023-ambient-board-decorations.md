# P-023 Ambient board decorations and collectible crickets — proposal

**Proposed by:** Codex for Dev · **Date:** 2026-12-21 · **Status:** agreed on 2026-12-21 by Dev

Dev confirmed P-023 including gradual growth. [DD-037](../decisions/DD-037-classic-cricket-rewards.md) records the gameplay rules and [DD-038](../decisions/DD-038-classic-ambient-board.md) records the visual direction. Dev separately approved [T-023](T-023-classic-crickets.md) on 2026-12-21.

Dev liked the [V4 grass and V5 roaming cricket study](previews/P-023-grass.html) and asked to make crickets collectible. The agreed scope covers gameplay in regular Classic rounds on phones and tablets. The browser study uses a fixed snake and two or four crickets to compare motion. Its counts, positions and timing are visual references only.

## 1. Purpose, as I understand it

- **For whom.** Classic players deciding whether to stay on course for an apple or chase a moving target.
- **Problem.** Bright grass distracted Dev during the [Samsung test](../worklog/T-022-2026-12-20.md#manual-play-reported-on-2026-12-21). The quieter grass and hopping crickets worked visually. Today the test crickets have no effect on play.
- **Business value.** Add an optional chase with a meaningful cost. A cricket earns fewer points than an apple and makes a long snake harder to steer.
- **Source of this understanding.** On 2026-12-21 Dev chose brighter greens at 80% opacity, varied grass speed, liked random cricket movement and specified the odds and rewards below. Dev then chose a 10-second lifetime and revised the check interval to 15 seconds.

## 2. Hypothesis

An occasional moving target gives players a new route to consider without interrupting the apple chase. Grass should move gently enough for the player to follow the head, apple and jumping crickets at a glance.

### Dev’s spawn and reward rules

Every **15 seconds of active play**, make one 50% appearance roll. Only on success, make a second roll for the number of crickets. Each catch earns **+2 points and +2 cells of length**. Ignoring a cricket costs nothing.

| Outcome on a board with room | Chance given appearance | Chance per check | Reward if all are caught |
|---|---:|---:|---|
| No cricket | — | 50% | None |
| One cricket | 80% | 40% | +2 points, +2 cells |
| Two crickets | 20% | 10% | +4 points, +4 cells |

Each cricket is independent once it appears. Catching one leaves the other in play. The apple still gives **+10 points and +1 cell**. For example, collecting an apple and one cricket from the three-cell start produces 12 points and a six-cell snake once growth has finished.

## 3. Proposed first version (MVP)

| In | Why |
|---|---|
| Regular Classic on the existing default renderer, 12 × 16 phone and 20 × 16 tablet | Let players encounter crickets without a special launcher. Preserve the 240 ms snake interval, swipes, wrap, two queued turns and three-cell start. |
| First check at 15 seconds, then 30, 45 and so on. Each appearance has a 10-second window. | Start the clock on the first valid swipe. Freeze it in pause and background. Require explicit resume. Reset on restart or retry. |
| At most two live crickets, random clear starting cells and short hops | Preserve V5’s appearance, ground shadow and left/right facing. Keep the apple and snake readable. |
| Collect by moving the head onto a cricket’s grid cell, including across a wrapped edge | Remove it once, add its score immediately on commit and grow smoothly. No special gesture, popup or extra control. |
| V4 grass in stable positions near the edges | Keep grass decorative. Hide a tuft whenever the snake, apple or a cricket needs its space, including during interpolation. Restore it once clear. |

| Out (later) | Why it can wait |
|---|---|
| MDAS, new lives, multipliers, penalties, sounds, new settings, persisted rounds or score storage | The change is limited to Classic’s visible board, movement of crickets and round score. |
| Renderer promotion, modifying historical A–E workloads, new timing recordings, automated physical testing | [DD-036](../decisions/DD-036-classic-animated-board-performance.md) and [ISS-027](../issues/ISS-027-pacing-qualification-opening-markers.md) still apply. [T-022](T-022-classic-frame-pacing.md) remains partial. |

## 4. Configurable, not fixed

These are game rules and visual constants. No settings screen is proposed.

| Setting | Who sets it | Default I propose | Why it should not be fixed |
|---|---|---|---|
| Appearance and reward | Dev | Every 15 s, 10 s lifetime, 50% appearance, then 80% one or 20% two, +2 points and +2 length each | Keep the values together and test the exact boundaries. Any balance change needs review. |
| Grass artwork | Dev’s V4 choice | Five blades, brighter greens `#1B6D35` and `#2B8243` at 80% tuft opacity, no grass shadow, 90% travel (±0.081 cell), anchored roots | Check at actual phone and tablet sizes. |
| Grass motion and density | Dev chose the speed range. DD-038 sets the density. | Up to 12 tufts on phone and 24 on tablet, one third swaying. Sample 60–100% of original speed once per moving tuft per round, with staggered phases and a 1.68–2.80 s cycle. | Reduce visible count when space is occupied. Keep movement stable through pauses. |
| Cricket motion | Dev’s V5 choice with DD-038 timing | Random one-cell hops in eight directions. Two ticks airborne and two grounded, stagger the second cricket by two ticks. | A 960 ms cycle aligns with the snake’s plans, 40 ms longer than V5’s 920 ms cycle. |

## 5. Decisions I have made

The [Classic engine](../../app/src/main/java/com/acp/snakemath/core/game/ClassicEngine.kt) at the planning baseline uses growth to infer apple collection, scoring and replacement. Those outcomes need separate rules.

| Decision | Reason | Easy to reverse? |
|---|---|---|
| Use the [existing round owner](../../app/src/main/java/com/acp/snakemath/feature/game/GameViewModel.kt) for active elapsed time and one logical loop. The pure engine owns positions, collections, rewards and growth. Drawing interpolates snapshots. | Preserve pause, single-step commits and the [architecture](../architecture.md#9-rendering-and-adaptive-layout). No per-frame rolls. | Yes |
| Keep the current [move plan](../../app/src/main/java/com/acp/snakemath/core/model/PlannedMove.kt) authoritative until commit. The source cell counts until landing. On the landing move the destination counts. | A player can catch a cricket on departure or landing using the head’s wrapped destination. A diagonal crossing alone earns nothing. | Yes |
| Pick uniformly among legal neighbors at takeoff. Keep crickets inside the board. Reserve the start, landing and diagonal side cells, avoiding the snake, apple and other cricket’s path. Hop in place if blocked. | Exclude hops that would cross the head’s next destination during takeoff. If the head targets the cricket’s current cell, keep it catchable there. On landing, release the departure cell. | Yes |
| Award points once, add earned growth to a counter and spend one unit on each successful move starting with the catch. | No duplicate tail cells or sudden jumps. Consecutive rewards accumulate. The tail stays occupied on every growth move, including the second one. | Yes |
| Preserve [DD-015](../decisions/DD-015-classic-spawning-without-relocation.md) apple selection over all non-snake cells. A replacement apple takes priority over cricket reservations. Remove a conflicting cricket without reward. | Crickets and grass cannot take away an apple spawn, move the snake or change the win condition. | Yes |

### Order at a movement boundary

1. Resolve the fixed plan. A self-collision ends play with no catch, growth, spawn or further random draws. Otherwise commit the head, catch, score and at most one cell of growth together. A growing move into the current tail is a collision.
2. Complete immediately when the snake fills the board. Discard unused growth at round end. Replace an apple only after an apple catch. A cricket catch or deferred growth alone leaves the apple where it is.
3. Advance surviving hops by one tick. Resolve due expiry and appearance checks after honoring the committed catch. Apply each deadline at the first tick on or after it, measured from the first valid swipe. Expiry is 10 active seconds after the scheduled appearance. A late wake handles only the latest unexpired window, with no burst of replacement checks.
4. Choose distinct starting cells uniformly without replacement outside the snake and apple. If only one cell is available, cap a pair at one. With no room, skip the spawn. Never compensate with an extra roll. Start new hop plans and prepare the next snake move. Use separate, controllable randomness for apple placement, cricket checks, cricket motion and visual grass.

## 6. Decisions that need business judgement (keep this short)

### D1. How should the two extra cells appear?

| Approach | What it costs / means |
|---|---|
| Start on the catch and finish on the next successful move | Preserves the snake’s speed. The tail stays put for two moves. A self-collision can end the round before the second cell appears. |
| Add both immediately | Requires inventing an extra tail position or stacking segments. Either choice complicates collision rules and the continuous tail. |

**Dev agreed to gradual growth starting on the catch.** Keep the full two points even if the round ends before all growth is used.

**Timing agreed with Dev.** A successful check at 15 seconds gives a 10-second chase window. Survivors expire at 25 seconds. The next check stays at 30 seconds even if both are caught immediately. Failed checks wait the full 15 seconds.

**Timing on the grid.** With uninterrupted 240 ms ticks, the first visible appearance would be at 15.12 seconds and removal at 25.20 seconds. The next roll still lands at 30.00 seconds. This keeps a committed move intact and prevents the delay from accumulating.

## 7. How we will know it works

- With controlled rolls from 0 through 99, appearance succeeds on 0–49. On success, count rolls 0–79 yield one and 80–99 yield two. Verify the 50/40/10 split across all paired inputs, the two-cricket cap, scarce cells and no count roll on a miss.
- Verify no check before 15 seconds, expiry at 25 seconds and the next check at 30 seconds, repeated deadlines without drift, expiry ties, pause just before a check, resume mid-hop, background, late wake, retry and terminal cleanup.
- Test catches before and at landing, a missed crossing, blocked and simultaneous hops, wrapping, apple replacement conflicts and a full board. Check +2/+2 per cricket, +4/+4 for a pair and +12/+3 for apple plus cricket in either order. Verify pending growth changes tail collision correctly.
- Review ordinary Classic at phone and tablet play size with zero, one and two crickets. Verify V4 grass, visible V5-style landings, readable apple and continuous body during growth. Preserve unchanged MDAS and isolated experiment scenes. Report unavailable checks separately.

## 8. Risks and what I do not know yet

- **Balance.** Two cells of growth for two points can make a long round harder. Keep the requested reward and ask whether chasing feels worthwhile after playtesting.
- **Presentation.** The [design rules](../design-system/README.md) reserve occupied cells for gameplay. Verify clearance in motion and at the wrap seams. A cricket becomes a collectible. Grass stays decorative.
- **Scope.** The [Classic PRD](../snake-math-prd.md#mode-1-classic-apple) now includes collectible crickets. The browser study establishes the visual direction only. Native behavior and performance still need verification. T-022 remains partial.
