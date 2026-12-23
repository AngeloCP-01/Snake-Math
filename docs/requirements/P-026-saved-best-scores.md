# P-026 Saved best scores — proposal

**Proposed by:** Claude for Dev · **Date:** 2026-12-23 · **Status:** agreed on 2026-12-23 by Dev in advance, not yet read by Dev

**How it was agreed.** On 2026-12-23 Dev authorized Claude to continue through the next milestones: planning by a subagent, review by the controlling session, implementation by another subagent. Dev had not seen this document. Every choice marked *agent choice* is open to correction.

## 1. Purpose, as I understand it

- **For whom:** anyone who plays more than one round.
- **Problem:** the app forgets every score. Home, Modes, the Classic header and the results card all show a dash for the best score.
- **Business value:** a score to beat is the main reason to play again.
- **Source of this understanding:** [PRD](../snake-math-prd.md#39-persistence) sections 2.3, 3.9 and milestone 4, [architecture section 10](../architecture.md#10-preferences-and-side-effects), and tracker item M4.6. [DD-018](../decisions/DD-018-playable-classic-delivery-boundary.md) left this work for later.

## 2. Hypothesis

A small file on the phone holds two numbers: best Classic and best MDAS. The app reads it once at launch and keeps the numbers in memory. Screens read memory, never the disk.

During a round, each score increase is handed to a background writer. The writer saves it only if it beats the stored number. The game loop never waits for it. Because the best is saved while playing, it does not matter how the round ends.

## 3. Proposed first version (MVP)

| In | Why |
|---|---|
| Separate Classic and MDAS best scores in Preferences DataStore | PRD 3.9 |
| Classic saves its best score during play | PRD milestone 4 |
| Real numbers on Home, Modes, the Classic header and Classic results | These places already have a slot showing a dash |
| MDAS best is stored and shown, but nothing writes it yet | MDAS is not playable. Its later UI task adds one line: `bestScores?.submit(GameMode.MDAS, score)` |
| Safe handling of a missing, damaged or unreadable file and of failed writes | A storage problem must not crash the game or erase a score |

| Out (later) | Why it can wait |
|---|---|
| Settings screen, sound, music, vibration | PRD 3.9 lists sound preferences, but milestone 4 asks only for the best score. The same file can hold them later. |
| Saved difficulty, saved rounds | PRD says not to save active rounds. Difficulty resets by [DD-011](../decisions/DD-011-shell-process-restoration.md). |
| A "new best" message, reset button, score history | Not in the PRD |

## 4. Configurable, not fixed

| Setting | Who sets it | Default I propose | Why it should not be fixed |
|---|---|---|---|
| None for players | — | — | Nothing here needs a player choice |

## 5. Decisions I have made

All are *agent choices* for Dev's review.

| Decision | Reason | Easy to reverse? |
|---|---|---|
| Save at each score increase that beats the stored best ([DD-043](../decisions/DD-043-save-best-during-play.md)) | Covers every way a round can end | Yes |
| One repository owned by the application, with clear loading and failure states ([DD-044](../decisions/DD-044-best-score-repository.md)) | One file must have one owner | Yes |
| DataStore 1.2.1, not 1.3.0 ([DD-045](../decisions/DD-045-datastore-version.md)) | 1.3.0 needs Android 7. We support Android 6. | Yes |
| First launch shows 0, not a dash | Once storage is connected, 0 is true. A dash now means "could not read". | Yes |
| Home leaves the number blank until the file is read | Avoids a dash that turns into a number | Yes |
| Renderer experiment launches do not save scores | Keeps those measurements unchanged | Yes |

When a round ends, this is what happens:

| Event | Result |
|---|---|
| Game over or board completed | The last score increase was already submitted. Results show it. |
| Player leaves early or restarts | Points earned so far count. |
| Android closes the app, or it crashes | Everything already written is kept. Only a write still in progress can be lost. |

## 6. Decisions that need business judgement (keep this short)

### D1. Does a round that the player abandons count?

| Option | What it costs / means |
|---|---|
| A. Yes | Leaving, restarting or a crash never loses a best score |
| B. No, only finished rounds | Players who quit after a great run lose it |

**My recommendation:** A, because the points were earned. The plan uses A.

## 7. How we will know it works

1. Score in Classic, force-stop the app mid-round, reopen it. Home shows that score.
2. A lower score never replaces a higher one, even with 100 writes at once.
3. Home never shows a dash and then a number during a cold launch.
4. A damaged file gives 0 and the game still saves. An unreadable file gives a dash and is not overwritten.
5. No disk access on the main thread, proved by a device test.
6. Existing gameplay tests pass unchanged.

## 8. Risks and what I do not know yet

- **Damaged file after power loss.** Google fixed one cause only in 1.4.0-alpha01. With 1.2.1 a sudden power cut could still damage the file, and the scores would restart at 0. Accepted for local scores.
- **Slow phones.** Writes are small and run in the background, but this plan does not time them on the Vivo. Check during Dev's next Vivo session.
- **Test runs can erase the emulator's score.** Gradle's connected tests normally uninstall the app afterwards. The number returns to 0. This is not a bug.
- **Android backup.** The app uses Android's default backup setting, so a reinstall may bring old scores back. This plan does not change it.
- **Large text.** Four-digit scores are new on these screens. Layout tests cover them.
