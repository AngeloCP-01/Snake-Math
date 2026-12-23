# P-029 Settings with sound, music and vibration — proposal

**Proposed by:** Claude for Dev · **Date:** 2026-12-23, revised the same day · **Status:** agreed on 2026-12-23 by Dev in advance, not yet read by Dev

**How it was agreed.** Dev handed over the settings choices on 2026-12-23, as passed on by the controlling session:

> "for settings, you can decide since we can control them, for now music or sound, or you can download from free sites, you can decide for these things. just report back to me after"

This allows Claude to choose the options and to use free downloaded audio. Dev had not seen this document. Every choice in it is still open to correction.

## 1. Purpose, as I understand it

- **For whom:** players, and parents who set up the game for a child.
- **Problem:** Settings is a button on Home that opens "Settings will be available in a later update." The game is silent.
- **Business value:** version 1 promises Settings. Sound makes a right answer feel good.
- **Source of this understanding:** Dev's words above, [PRD](../snake-math-prd.md#settings) sections 2.3, 3.9 and Part 7, and the [proposed screen](../design-system/previews/phone-settings.png).

The PRD lists sound effects and a music toggle as "potential settings". Dev's message now authorizes both, and the controlling session added vibration. The repository has no audio files yet.

## 2. Hypothesis

Three switches that work and are remembered are enough for version 1. The app watches the game from outside and plays a sound, a buzz or the tune. The game loop does not change, so the snake stays as smooth as it is now.

## 3. Proposed first version (MVP)

| In | Why |
|---|---|
| Settings screen with three switches | Dev's request and the mockup |
| Six short sounds, for both modes and for buttons | Feedback without reading |
| One looping tune during rounds | The Music switch needs a tune |
| Vibration for the same game events | Helps when the phone is muted |
| Saved choices | PRD 3.9 |
| Large text, TalkBack, phone portrait, tablet landscape | Project design rules and tracker items M7.4 and M7.5 |

| Out (later) | Why it can wait |
|---|---|
| Music in menus, more tunes, volume sliders | One tune and the phone's volume keys are enough |
| Saved MDAS level | Resets on purpose ([DD-010](../decisions/DD-010-mdas-entry-difficulty.md)) |
| Settings from the pause card, reset scores, themes, language | Not asked for |

## 4. Configurable, not fixed

| Setting | Who sets it | Default I propose | Why it should not be fixed |
|---|---|---|---|
| Sound effects | Player | On | Quiet places |
| Music | Player | On | Taste, and it stops music from other apps |
| Vibration | Player | Off | Some players dislike it, and it uses battery |

## 5. Decisions I have made

| Decision | Reason | Easy to reverse? |
|---|---|---|
| Three switches with these defaults ([DD-050](../decisions/DD-050-settings-first-version.md)) | Set by the controlling session | Yes, one value each |
| CC0 audio only: music by Komiku, effects by Kenney ([DD-050](../decisions/DD-050-settings-first-version.md)) | No duties, and the authors state it themselves | Yes, one file each |
| Music plays only while a round is running ([DD-051](../decisions/DD-051-sound-music-vibration-beside-the-game.md)) | Simplest rule that also covers pause and background | Yes |
| Signals run beside the game, not in its loop ([DD-051](../decisions/DD-051-sound-music-vibration-beside-the-game.md)) | Protects smooth movement | Yes |
| One Back button at the top, as on Modes. The mockup's second "BACK TO HOME" is left out. | One clear way back | Yes |
| Turning Sound or Vibration on gives one tick or buzz | The player notices at once what it does | Yes |

## 6. Decisions that need business judgement (keep this short)

Nothing blocks the work. Dev can correct these after hearing the result.

### D1. Do the tune and the sounds fit the game?

| Option | What it costs / means |
|---|---|
| A. Keep them | Nothing |
| B. Swap some | One file and one record for each. Second choices are listed in [T-029](T-029-settings.md#task-2-add-the-audio-files). |

**My recommendation:** listen on a phone, then decide. I cannot hear audio.

### D2. Should music start on?

| Option | What it costs / means |
|---|---|
| A. On | The first round has music. It stops a podcast or music from another app. |
| B. Off | Silent until the player finds the switch |

**My recommendation:** A, as the plan has it.

## 7. How we will know it works

1. Change all three switches, force-stop the app and reopen. The choices are kept, and best scores are unchanged.
2. Each game event gives exactly one signal. With a switch off, its signal never comes.
3. Music stops with pause, results, Home, the background and another app's sound. It never plays twice at once.
4. Long snakes still meet the T-024 limits with sound and music on.
5. Everything fits or can be scrolled to at double text size, on a small phone and a tablet.

## 8. Risks and what I do not know yet

- **How it sounds** — the files were measured, not heard. A small gap when the tune repeats is possible on some phones.
- **How vibration feels** — unknown until Dev tries it on the Vivo.
- **Speed on a real phone** — timing is on the emulator only.
- **Downloads can change** — the task checks each file against a recorded checksum and uses the second choice if it differs.
