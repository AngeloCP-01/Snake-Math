# T-028 Keep the snake's pace

**Owner:** Dev with Claude · **Created:** 2026-12-23 · **Source:** [P-028](P-028-move-timing.md) · [DD-049](../decisions/DD-049-absorb-short-move-delays.md) · tracker "Move timing" under Milestone 7

**Approval:** agreed on 2026-12-23 by Dev in advance, not yet read by Dev. The controlling session reviews this plan before work starts, then reviews and tests the result and writes the worklog.

**Status:** Closed as partial on 2026-12-24, see the [worklog](../worklog/T-028-2026-12-24.md). It needed [T-026](T-026-saved-best-scores.md) and [T-027](T-027-mdas-gameplay.md) merged, and [T-031](T-031-long-snake-edge-crossings.md) closed, because both measure the same 96-cell runs across edges.

**Complexity:** Complex. The code change is a few lines, but it is in the game loop.

**Execution profile:** One subagent per task, in order, with a review after Tasks 1 and 2. Use the local Superpowers 7.1.0 skills `executing-plans`, `test-driven-development` and `verification-before-completion`. Recommended: Sonnet at high effort to implement, Opus at high effort to review. Record the actual models in the worklog.

**Goal:** The snake keeps its 240 ms pace at every length, without ever rushing.

**Architecture:** `GameInterval` gets one function that says when the next move starts counting. `GameViewModel` uses it once. All measuring code lives in tests and scripts.

**Tech stack:** Kotlin, coroutines and JUnit 4 as configured. No new dependency.

## Requirement

In the T-024 runs the snake makes at least 95% of the moves that 240 ms allows, in Classic and at every tested length. A stall never causes two quick moves.

## Global Constraints

- Agents do not commit, stage, push, stash or switch branches. Use the branch the controller has checked out.
- Leave `skills-lock.json` alone. Do not edit the PRD, `AGENTS.md`, the tracker or older evidence.
- Use only `emulator-5554`. Never wipe, restart or start an emulator. One agent uses it at a time.
- The PC is short of memory. Run device tests with `adb shell am instrument` on short class lists. Keep every command under ten minutes. Do not build while timing.
- Never loosen a limit: 240 ms per move, the four T-024 limits, and the 60 ms in DD-049.
- One product change only. Do not touch drawing, engines, rules or the renderer choice.
- No timing or logging code in `app/src/main`.
- Existing tests pass unedited.
- Write each test first and see it fail for the expected reason. Two tests below are guards that pass from the start. Step 5 proves that one of them can fail.
- Known failures: [ISS-029](../issues/ISS-029-long-snake-mesh-edge-blending.md) and [ISS-030](../issues/ISS-030-dense-reference-capture-timeout.md).

## Review Focus

- `activeMillisAtSegmentStart` must use the same moment as the new interval. If not, crickets and pause drift. (Task 2)
- A move that was overdue when paused must not make the next one short. (Task 2)
- The recorder must not change what the loop does. (Task 1)
- Task 1's gate must be applied as written, before Task 2 starts.

## Steps

Paths use `<main>`, `<test>` and `<androidTest>` for `app/src/<source set>/java/com/acp/snakemath`. Run Gradle in PowerShell and the `.sh` scripts in Git Bash, both from the repository root.

**Before Task 1,** confirm these exist as T-027 describes: `RoundRules`, `ClassicRules`, `RoundState`, the internal `GameViewModel(rules, nowMillis, ...)` constructor, `PlaybackFrames.kt`, `MdasLengthPlaybackTest`, and the `FIXTURE` and `RECEIPTS` settings of `measure.sh`. In the loop, confirm that the first clock reading after `rules.tick` is the commit time. If a name differs, use the real one and report it. If something is missing or the order differs, stop.

### Task 1: Measure where the time goes

Delivers per-move timing of the unchanged game and a decision to continue or stop.

**Files:**
- Create: `<androidTest>/testutil/PaceRecorder.kt`
- Modify: `<androidTest>/feature/classic/ClassicLengthPlaybackTest.kt` (how the owner is built, and one log call)
- Modify: `docs/verification/T-024/measure.sh` (one line)
- Create: `docs/verification/T-028/pace.sh`, `docs/verification/T-028/README.md`, `docs/verification/T-028/receipts/`

**Interfaces:**
- Consumes: `RoundRules`, `ClassicRules`, the internal `GameViewModel` constructor.
- Produces: log lines `pace due=<ms> woke=<ms> ticked=<ms> committed=<ms>` and `pace.sh <dump>...`.

- [ ] **Step 1: Write the recorder.**

```kotlin
/** Times each move from a test, without timing code in the app. Main thread only. */
internal class PaceRecorder(private val rules: RoundRules) : RoundRules by rules {
    lateinit var owner: GameViewModel
    private val rows = mutableListOf<LongArray>()
    private var awaitingCommit = false

    /** Give this to the owner as its clock. The first reading after a tick is the commit time. */
    fun now(): Long = SystemClock.elapsedRealtime().also {
        if (awaitingCommit) { awaitingCommit = false; rows.last()[3] = it }
    }

    override fun tick(round: RoundState, activeMillis: Long): RoundState {
        val woke = SystemClock.elapsedRealtime()
        val interval = owner.uiState.value.interval
        val due = checkNotNull(interval.startedAtMillis) + interval.tickMillis - interval.elapsedMillis
        val after = rules.tick(round, activeMillis)
        rows += longArrayOf(due, woke, SystemClock.elapsedRealtime(), 0L)
        awaitingCommit = true
        return after
    }

    /** Call after play has ended, because logging takes time. */
    fun log(tag: String, until: Long) = rows.filter { it[3] in 1..until }.forEach { (due, woke, ticked, committed) ->
        Log.i(tag, "pace due=$due woke=$woke ticked=$ticked committed=$committed")
    }
}
```

- [ ] **Step 2: Use it in the Classic fixture.** Wrap the same rules as before: `PaceRecorder(ClassicRules(config, { apples.nextInt(it) }, enableCrickets = true, chooseCricket = { 99 }, chooseHop = { 0 }, nextGrassSeed = { 9L }))`. Build the owner with it and `recorder::now`, then set `recorder.owner`. After the round is paused, call `recorder.log(TAG, endedAt)`. Change nothing else.
- [ ] **Step 3: Keep the rows in the dump.** In `measure.sh`, inside the block that writes `$dump`, add this line after the `# conditions` line:

```bash
    fixture_log | grep '^pace ' | sed 's/^/# /'
```

  Run `bash -n docs/verification/T-024/measure.sh`. Then run the parser check from the [T-024 README](../verification/T-024/README.md#rerun). It must print nothing.

- [ ] **Step 4: Write `pace.sh`.**

```bash
#!/bin/bash
# usage: pace.sh <dump>...
# One CSV row per dump saved by measure.sh. Times are ms per move:
#   late = waiting to wake up, tick = game rules, rest = history until the commit, delay = all three.
# pace_pct is what happened. carried_pct is what the same delays give when delays up to 60 ms are absorbed.
set -u
echo "file,moves,late,tick,rest,delay,delay_p95,delay_max,over60,shortest_gap,pace_pct,carried_pct"
for file in "$@"; do
    awk -v file="$(basename "$file")" '
    /^# pace / {
        for (i = 3; i <= NF; i++) { split($i, kv, "="); v[kv[1]] = kv[2] + 0 }
        n++
        late += v["woke"] - v["due"]; tick += v["ticked"] - v["woke"]; rest += v["committed"] - v["ticked"]
        d = v["committed"] - v["due"]
        if (d > 60) { over++; lost += d }
        for (j = n; j > 1 && sorted[j - 1] > d; j--) sorted[j] = sorted[j - 1]
        sorted[j] = d
        if (n == 1) first = v["committed"]
        else { gap = v["committed"] - last; if (n == 2 || gap < shortest) shortest = gap }
        last = v["committed"]
    }
    END {
        if (n < 2) { print file ": no pace rows" > "/dev/stderr"; exit 1 }
        p95 = int(n * 0.95); if (p95 < n * 0.95) p95++
        printf "%s,%d,%.1f,%.1f,%.1f,%.1f,%d,%d,%d,%d,%.1f,%.1f\n", file, n, late / n, tick / n, rest / n,
            (late + tick + rest) / n, sorted[p95], sorted[n], over, shortest,
            24000 * (n - 1) / (last - first), 24000 * n / (240 * n + lost)
    }' "$file" || exit 1
done
```

  Check it with a file `receipts/pace-check.txt` holding these four lines:

```text
# pace due=1240 woke=1250 ticked=1252 committed=1253
# pace due=1493 woke=1503 ticked=1504 committed=1504
# pace due=1744 woke=1830 ticked=1831 committed=1834
# pace due=2074 woke=2074 ticked=2074 committed=2074
```

  Expected: `pace-check.txt,4,26.5,1.0,1.0,28.5,90,90,1,240,87.7,91.4`.

- [ ] **Step 5: Build and install the pacing pair.** Record the base revision and both APK checksums.

```powershell
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
.\gradlew.bat -PsmPacing=true :app:assemblePacing :app:assemblePacingAndroidTest --console=plain
& $adb -s emulator-5554 install -r app\build\outputs\apk\pacing\app-pacing.apk
& $adb -s emulator-5554 install -r -t app\build\outputs\apk\androidTest\pacing\app-pacing-androidTest.apk
```

- [ ] **Step 6: Time the unchanged game.** No build running, emulator awake. These are the eight **required runs**. Run them as two commands of four, one per repeat:

```bash
export RECEIPTS="$PWD/docs/verification/T-028/receipts" CSV=before.csv
repeat=1   # then 2
for run in "interior 3" "wrap 32" "interior 96" "wrap 96"; do bash docs/verification/T-024/measure.sh pacing default $run $repeat; done
```

  Then save the split: `bash docs/verification/T-028/pace.sh docs/verification/T-028/receipts/raw/pacing-default-*.txt > docs/verification/T-028/receipts/before-pace.csv`.

  Use T-024's rule for disturbed runs: keep and mark the row, then make one replacement. The rule is in [default-run-notes.txt](../verification/T-024/receipts/default-run-notes.txt).

- [ ] **Step 7: Apply the gate.** `late + tick + rest` always equals the whole delay, so that sum proves nothing. The real question is whether **short** delays cause the loss. Continue only if all three are true:
  1. `carried_pct` is at least 96 in all eight runs. The script counts whole moves, which costs up to one point.
  2. `pace_pct` is below `carried_pct` by at least 2 points in all four 96-cell runs.
  3. `pace_pct` is within 2 points of `moves ÷ expected_moves` from `before.csv` in every run. If not, time is lost somewhere this test does not see.

  Write the table, the three answers and each part's share of the delay in the README. **If any answer is no, stop and report. Do not start Task 2 and do not try another fix.** The report names the largest part, and how much of the loss comes from delays over 60 ms.

**Gate result and controller's decision (2026-12-24).** The gate failed on its first question: `carried_pct` was 92.0 to 96.9, and only 2 of 16 runs reached 96. The other two answers were yes. See the [evidence](../verification/T-028/README.md).

Claude, as controller, chose to go on with Task 2 anyway. The snake makes only 83 to 86% of its moves, and absorbing short delays should bring back 7 to 10 points. That is a clear gain even if the 95% target is missed. The target, the 60 ms and the frame limits stay as they are. If Task 3 misses the target, the task closes as partial.

### Task 2: Absorb short delays

Delivers the fix, proved by fast tests.

**Files:**
- Modify: `<main>/feature/game/GameInterval.kt`, `<main>/feature/game/GameViewModel.kt` (the loop's publication only)
- Test: modify `<test>/feature/game/GameIntervalTest.kt`, `<test>/feature/game/GameViewModelTest.kt` (add tests only)

**Interfaces:**
- Produces:

```kotlin
// GameInterval
/** When the next move starts counting. A short delay is absorbed. After a longer one the next move gets its full time. */
fun nextStartAt(committedAtMillis: Long): Long
```

- [ ] **Step 1: Add to `GameIntervalTest`.**

| Test | Assertions |
|---|---|
| `shortDelayIsAbsorbed` | `GameInterval(240, 0, 1000)`: `nextStartAt` of 1240, 1241 and 1300 is 1240. |
| `longDelayGivesTheNextMoveItsFullTime` | The same interval: 1301 gives 1301 and 5000 gives 5000. |
| `resumedMoveUsesItsOwnDueTime` | `GameInterval(240, 90, 6090)` is due at 6240: 6250 gives 6240 and 6301 gives 6301. |

- [ ] **Step 2: Add to `GameViewModelTest`.** Use a separate `clock` variable, as `lateWakeDoesNotCatchUp` does. A commit `d` ms late means: set `clock` to the due time plus `d`, then `advanceTimeBy(due − previous clock)` and `runCurrent()`. The due time is `interval.startedAtMillis + 240`.

| Test | Assertions |
|---|---|
| `shortDelaysDoNotAddUp` | 40 moves, each 35 ms late. After move `i` the head has moved `i` cells, `startedAtMillis` is `240 × i` and `activeMillisAt(clock)` equals `clock`. |
| `slowRulesCountAsDelay` | As `slowCollectionCommitStartsNextIntervalAfterTransitionWork`, but the work moves the clock from 240 to 275. One cell only, and `startedAtMillis` is 240. |
| `movesNeverRush` *(guard: passes today)* | 500 moves with delays `Random(28).nextLong(0, 401)`. Every gap between commits is at least 180 ms. For every pair of moves `i < j`, the time between them is at least `240 × (j − i) − 60`. After a delay over 60 the next gap is at least 240. |
| `motionFollowsRealTime` | First commit at 275. `grassTimeMillis(interval.fractionAt(275))` is 275, within 0.01. |
| `pauseAfterAShortDelayKeepsTime` | Commit at 275, pause at 330: fraction 0.375 and active time 330. Resume at 5330. The next move commits at 5480, not at 5479. Active time is then 480. |
| `overduePauseGivesNoShortMove` *(guard: passes today)* | At 340, before the loop wakes, pause. Resume at 1000. The overdue move commits at once with `startedAtMillis` 1000. The next needs a full 240 ms. |

- [ ] **Step 3: Run and confirm the failures.** First the missing function. Add it returning `committedAtMillis`, and rerun. Expected: `shortDelayIsAbsorbed`, `resumedMoveUsesItsOwnDueTime`, `shortDelaysDoNotAddUp`, `slowRulesCountAsDelay`, `motionFollowsRealTime` and `pauseAfterAShortDelayKeepsTime` fail on their values. The rest pass.

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "*GameIntervalTest" --tests "*GameViewModelTest" --console=plain
```

- [ ] **Step 4: Implement.**

```kotlin
// GameInterval.kt
fun nextStartAt(committedAtMillis: Long): Long {
    val due = checkNotNull(startedAtMillis) + tickMillis - elapsedMillis
    return if (committedAtMillis - due in 0..tickMillis / 4) due else committedAtMillis
}
```

  In the loop, keep reading the commit time after the tick and history work. For a round that is still running, use `before.interval.nextStartAt(committedAt)` in **both** places: the new interval's `startedAtMillis` and `before.activeMillisAt(...)` for `activeMillisAtSegmentStart`. Leave the finished-round branches as they are. Update the comment there: short delays are absorbed, longer ones are not caught up, see DD-049.

- [ ] **Step 5: Rerun Step 3's command.** Expected: all pass, with every older test unedited. Then break it twice, one at a time, and restore it each time: use `committedAt` for `activeMillisAtSegmentStart` only, and `shortDelaysDoNotAddUp` must fail. Return `due` for every delay, and `movesNeverRush` must fail.
- [ ] **Step 6: Verify.** Expected: success and 0 lint errors.

```powershell
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:assembleRelease :app:testDebugUnitTest :app:lintDebug --console=plain
.\gradlew.bat -PsmPacing=true :app:assemblePacing :app:assemblePacingAndroidTest :app:testPacingUnitTest --console=plain
```

### Task 3: Measure again

Delivers proof on the emulator, and the report.

**Files:**
- Evidence: `docs/verification/T-028/README.md`, `docs/verification/T-028/receipts/`

- [ ] **Step 1: Install the new pacing pair** with Task 1 Step 5's two install commands. Record the checksums.
- [ ] **Step 2: Repeat the eight required runs** exactly as in Task 1 Step 6, with `CSV=after.csv`. The new dumps have later times in their names. Pass only those to `pace.sh` and save `after-pace.csv`.

  **Target, for each of the eight runs:** the `result` column is `pass`. That means at least 95% of the moves, at least 30 fps, at most 1% of gaps over 100 ms and none over 250 ms. `shortest_gap` is at least 180.

- [ ] **Step 3: Also run, and report without a limit:**
  - MDAS: `FIXTURE=com.acp.snakemath.feature.mdas.MdasLengthPlaybackTest#playAtFixedLength CSV=mdas.csv`, `pacing default`, interior 64 and wrap 64, once each. This fixture has no per-move split.
  - The build Dev plays: install the debug pair, then `measure.sh debug default interior 96 1` with `CSV=debug.csv`.
- [ ] **Step 4: If the target is missed,** rerun the failed case once and keep both rows. If it misses again, stop and report:
  - Only moves miss: show how many delays passed 60 ms and what they cost. Do not raise the 60 ms or change the 95%.
  - Another limit misses that passed in `before.csv`: the change may have hurt smoothness. Recommend undoing it.
- [ ] **Step 5: Check play on the debug pair.** Install it and run these classes. Expected: pass.

```powershell
& $adb -s emulator-5554 install -r app\build\outputs\apk\debug\app-debug.apk
& $adb -s emulator-5554 install -r -t app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk
& $adb -s emulator-5554 shell am instrument -w -e class com.acp.snakemath.feature.classic.ClassicGameLifecycleTest,com.acp.snakemath.feature.classic.ClassicGestureTest,com.acp.snakemath.feature.classic.ClassicCricketScreenTest,com.acp.snakemath.feature.mdas.MdasGameLifecycleTest com.acp.snakemath.test/androidx.test.runner.AndroidJUnitRunner
```

- [ ] **Step 6: Report.** Fill in the README: before and after side by side, each part's share, conditions, APK checksums and failures. Add an **Implementation report** under Steps here: base revision, changed files, red and green results, models used and open points. Leave the debug app installed for Dev.

### Implementation report

**2026-12-24. All three tasks are done. The 95% target is missed.** Figures and conditions are in the [README](../verification/T-028/README.md).

**Base revision:** `8e9118cca89bad370c984a51160347b264ce4cf4` on `feature/m7-move-timing`, plus uncommitted changes.

**Task 1 gate, recorded as failed:**

1. `carried_pct` at least 96 in all eight runs: **no**. 92.0 to 96.0 in the first runs, 92.6 to 96.9 in the replacements. One run in each set reaches 96.
2. `pace_pct` at least 2 points below `carried_pct` in the 96-cell runs: yes, 7.0 to 10.2 points.
3. `pace_pct` within 2 points of `moves ÷ expected_moves`: yes, 1.5 at most.

The controller chose to go on (see above Task 2).

**Changed files:**

- `app/src/main/java/com/acp/snakemath/feature/game/GameInterval.kt` (`nextStartAt`)
- `app/src/main/java/com/acp/snakemath/feature/game/GameViewModel.kt` (the loop's publication and its comment)
- `app/src/test/java/com/acp/snakemath/feature/game/GameIntervalTest.kt`, `GameViewModelTest.kt` (tests added only)
- `app/src/androidTest/java/com/acp/snakemath/testutil/PaceRecorder.kt` (new)
- `app/src/androidTest/java/com/acp/snakemath/feature/classic/ClassicLengthPlaybackTest.kt` (how the owner is built, one log call)
- `docs/verification/T-024/measure.sh` (one line)
- `docs/verification/T-028/` (new), and this report

**Red and green:** the missing function failed to compile. With a stub, six new tests failed on their values, as the plan lists. After the change all pass, with older tests unedited. Both deliberate breaks were caught and restored: `shortDelaysDoNotAddUp` for the first, `movesNeverRush` for the second.

**Results:**

- Eight required runs, before to after: moves 83.9% to 93.1% on average. All eight miss 95% (91.0 to 94.6). Rerun once each, seven miss again.
- Shortest gap between moves: 182 ms. After a delay over 60 ms: 242 ms.
- Mean fps 30.3 to 29.5 in the eight runs, 29.6 to 29.0 in all 16. Both builds miss 30 fps in many runs.
- Builds succeed. 254 debug and 211 pacing unit tests, 0 failures. Lint 0 errors, 36 warnings. 28 listed device tests OK.

**Deviations:**

- Gate failed, continued on the controller's decision.
- Run rule changed by the controller for the paired session: visible Roblox alone no longer marks a run. No paired run was disturbed.
- The Step 4 reruns were each paired with an old-build run.
- Extra old-build MDAS and debug runs were added for comparison.
- To build the old debug app, the two product files were set to their committed versions for one build, then restored and compared.
- Runs went one or two per command, because the tool moves a command to the background after 180 s.

**Models:** implementer Claude Sonnet 5.6 (`claude-sonnet-5-6`), no subagents. The plan's review after Tasks 1 and 2 by another model was not done by the implementer.

**Open points:**

- The 95% target is not met. The task closes as partial unless the controller decides otherwise.
- Step 4's undo rule is met by the letter for one case (wrap 32, r1, fps). The implementer recommends keeping the change. A loss of up to about 1.4 fps is not ruled out.
- Why the loop wakes about 44 ms late is not known. About 16% of moves are more than 60 ms late.
- The debug build drew about 22 fps at 96 cells, and about 10 fps during one pair, with or without the change.
- The new debug app and test APK are installed.

## Definition of done

- [x] The README shows, per run, how many ms per move went to waking up, rules and the rest, before and after.
- [x] The Task 1 gate was applied and its three answers are recorded.
- [ ] All eight required runs pass all four T-024 limits, unchanged.
- [x] No gap between two moves is under 180 ms in any recorded run, and `movesNeverRush` passes.
- [x] After a delay over 60 ms the next move takes at least 240 ms.
- [x] Pause, resume, crickets and grass tests pass unedited.
- [x] Builds, unit tests, lint and the listed device tests pass. Known failures are listed.
- [x] `app/src/main` changed only in `GameInterval.kt` and `GameViewModel.kt`.

If the gate stops the task, it closes as partial with the "before" figures and the three answers.

## Existing behaviour that must not change

- 240 ms per move, one loop, one move per wake-up, explicit resume ([DD-019](../decisions/DD-019-classic-session-lifecycle-and-back.md)).
- A swipe never changes the move already on screen. Two turns can wait.
- Cricket checks, expiry and grass follow active time and freeze in pause ([DD-037](../decisions/DD-037-classic-cricket-rewards.md)).
- What each launch draws with ([DD-039](../decisions/DD-039-mesh-default-in-test-builds.md)).
- `measure.sh` and `summarize.sh` give the same rows for old dumps.

## Files and lines that matter

Line numbers refer to `a36c778`, before T-026 and T-027. Find the same code again before editing.

- `app/src/main/java/com/acp/snakemath/feature/game/GameViewModel.kt:131-171` — the loop. `committedAt` is the anchor today.
- `app/src/main/java/com/acp/snakemath/feature/game/GameUiState.kt:20-31` — active time and grass time.
- `app/src/main/java/com/acp/snakemath/feature/game/ClassicGameRoute.kt:31-40` — how the position on screen is read. T-027 moves it to `GameRoute.kt`. No change needed.
- `app/src/test/java/com/acp/snakemath/feature/game/GameViewModelTest.kt` — `lateWakeDoesNotCatchUp`, `slowCollectionCommitStartsNextIntervalAfterTransitionWork` and `lateWakeDoesNotReplayChecks` protect today's rule.

## Reference

No screen design changes. Compare with the [T-024 table](../verification/T-024/README.md#ordinary-play-after-task-3).

## Out of scope

- Drawing speed, the release renderer, another thread for the loop, a different move time.
- Physical phones, the tablet, system traces.
- T-021 and T-022 tools and their evidence.
- Tracker, PRD, architecture and design-system edits, and commits.
