# DD-051 Sound, music and vibration run beside the game, not inside its loop

**Decided by:** Claude under Dev's advance approval, not yet read by Dev · **Date:** 2026-12-23 · **Status:** accepted, open to Dev's correction
**Satisfies:** [P-029](../requirements/P-029-settings.md) and [T-029](../requirements/T-029-settings.md)

## Question

What decides when something is heard or felt, where does music play, and which Android tools do it?

## Options considered

| Trigger | For | Against |
|---|---|---|
| A. Compare each published game state with the one before it, outside the game's owner | The loop and engines do not change. One rule for both modes. | A very busy phone may skip a state. Two events then give one sound. |
| B. Call it from the game loop | Never skipped | Adds work to every scoring move |

| Music plays | For | Against |
|---|---|---|
| A. Only while a round is running | One simple rule. It stops with pause, results, Home and the background. | Menus are quiet |
| B. Menus too | Livelier | Needs rules for every screen change and for starting at launch |

| Vibration tool | For | Against |
|---|---|---|
| A. Android's `Vibrator` | Works when the phone's touch feedback is off. Tells us if the device can vibrate. | Needs the `VIBRATE` permission. Android grants it without asking. |
| B. `View.performHapticFeedback` | No permission | Silent when touch feedback is off, so our switch could look broken |

## Decision

A for all three. Effects use `SoundPool` and music uses `AudioTrack`. Both are part of Android.

**Changed on 2026-12-24 by Claude:** music first used `MediaPlayer`. It unpacked the file all the time, which cost about 60% of a core in the emulator. Now the app ships the tune as IMA ADPCM (1.3 MB), unpacks it once per visit in about a second and loops it from memory (5 MB). Dev listened to it and said "music ok". Effects load after the first screen is shown, so they do not slow the start. The frame rate did not improve, see [ISS-032](../issues/ISS-032-audio-frame-cost.md).

| Event | Sound | Vibration |
|---|---|---|
| Apple or right answer | Coin | One click |
| Cricket | Match | One click |
| Wrong answer, round goes on | Low knock | Two clicks |
| Game over, including the last wrong answer | Break | Two clicks |
| Board completed | "WIN" jingle | One click |
| Button tap | Tick | None |

One event gives one signal. The last wrong answer is only "game over".

**Music rules**

1. It plays when the saved choice has loaded, Music is on and the round is running. Otherwise it pauses and keeps its place.
2. Another app takes over for good: it stops. It returns only when the player starts or resumes a round.
3. A short interruption: it pauses, and continues when Android gives the sound back, if the round is still running.
4. Its owner belongs to the game screen's entry in navigation. Rebuilding the screen keeps the same player. Leaving the game releases it.

**Rules for all three**

- Loading and playing run off the main thread.
- A file that cannot load stays silent. The game goes on.
- Renderer experiments and measuring tests stay silent unless a test asks for audio.
- Volume follows the phone's media volume.

## Why

The game state already says everything these signals need. Keeping them outside the loop protects the smooth movement reached in [T-024](../requirements/T-024-long-snake-rendering.md).

Android's [audio focus guide](https://developer.android.com/media/optimize/audio-focus) asks games to stop after another app takes over. Its [format table](https://developer.android.com/media/platform/supported-formats) lists Ogg Vorbis on every version.

## Consequences

- **With Music on, starting a round stops music from another app.** Android expects this of an app that plays its own. Turning Music off avoids it.
- After another app takes over, Android 12 and newer may also mute our effects until the next start or resume.
- A phone can block vibration in its own settings. The screen says where to look.
- An emulator shows that Android got the request. How it sounds and feels needs a person and a phone.
