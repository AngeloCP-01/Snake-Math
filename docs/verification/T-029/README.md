# T-029 Settings: timing and installed app

2026-12-24, `emulator-5554` (API 34). Base `90d5649` on `feature/m7-settings`, uncommitted changes.

**Result: the tune now costs far less CPU, but audio still costs 4.4 fps. The goal of at most 1.5 fps is missed, and nothing more was changed for it.** All Classic runs, with and without audio, miss the frame-rate limit. The controller decides what follows. The installed app behaves as [DD-051](../../decisions/DD-051-sound-music-vibration-beside-the-game.md) says.

The first sections below are the current build (Tasks 7 and 8). The sections marked "Task 6 build" are older: there the music was an Ogg file played by `MediaPlayer`.

[Task](../../requirements/T-029-settings.md)

## The tune, looped from memory (Task 7)

`MediaCodec` took 37 to 46 s to decode the Ogg on this emulator, so the app ships it as IMA ADPCM and decodes it itself: [make-music.js](make-music.js), [audio sources](../../assets/audio-sources.md). Signal-to-noise ratio 35.0 dB; Dev listened to the converted file and said "music ok".

| | |
|---|---|
| File in the app | 1,286,204 bytes; all audio 1,348,331 bytes |
| PCM held during a visit | 5,120,000 bytes, plus one second of track buffer |
| Decode at a real first swipe, pacing build, 6 runs | 349 to 1278 ms, median about 570 ms |
| Decode while the fixture plays 96 cells, pacing build | 1484 ms |
| Decode in the debug build during device tests | 0.8 to 2.5 s |
| Track underruns in all logged runs | 0 |

The tune is opened when first wanted, as before, so it starts that long after the first move.

### CPU during play

Share of **one core** over about 20 s of wrap 96 in the pacing build, from `/proc/<pid>/stat`. One run each.

| Process | Task 6 build (`MediaPlayer`) | now | now, no audio |
|---|---|---|---|
| `mediaserver` | 42.5% | 0.0% | 0.0% |
| `media.swcodec` | 18.3% | 1.8% | 0.0% |
| `audioserver` | 8.9% | 12.7% | 0.0% |
| audio driver (`android.hardware.audio.service`) | 9.1% | 10.5% | 0.0% |
| **sum** | **78.8%** | **25.0%** | **0.0%** |

The app itself used 98%, 112% and 122% of a core; that follows how many frames it draws, so it is not comparable.

## Timing now: the same pacing APK with and without audio

Classic, default renderer, wrap. Each cell reads **silent → audio**. Rows: [silent-pcm.csv](receipts/silent-pcm.csv), [audio-pcm.csv](receipts/audio-pcm.csv). Run rule, written first: [run-notes.txt](receipts/run-notes.txt). Order per length: silent, audio, audio, silent.

| Run | fps | moves % of expected | gaps over 100 / 250 ms | longest gap, ms | missed limits that count |
|---|---|---|---|---|---|
| 96 cells, r1 | 23.3 → 18.3 | 85.8 → 80.8 | 5 / 0 → 32 / 0 | 130 → 200 | fps → fps, over100 |
| 96 cells, r2 | 23.4 → 19.0 | 88.9 → 81.3 | 7 / 0 → 25 / 0 | 142 → 200 | fps, over100 → fps, over100 |
| 32 cells, r1 | 23.9 → 19.3 | 88.9 → 82.9 | 9 / 0 → 20 / 0 | 126 → 250 | fps, over100 → fps, over100 |
| 32 cells, r2 | 22.8 → 19.2 | 86.7 → 83.3 | 12 / 0 → 34 / 0 | 200 → 200 | fps, over100 → fps, over100 |
| **Mean** | **23.4 → 19.0** | **87.6 → 82.1** | **8.3 / 0 → 27.8 / 0** | | |

- Audio minus silent: **−4.4 fps** (−5.0, −4.4, −4.6, −3.6) and −5.5 points of moves. With `MediaPlayer` it was −4.4 fps.
- **So decoding the music was not what cost the frames, or not most of it.** What does is not known. An audio run also differs by the six effects and by `audioserver` and the audio driver working at all. Music and effects were not timed apart.
- All runs miss 95% of moves, the known miss from T-028.
- **Two runs were disturbed** (Android Studio at 4.3% and 5.1% of all cores just before them) and replaced once. Their rows stay in the CSV: 96 r2 at 18.3 fps and 32 r1 at 18.5 fps. Counting them in place of the replacements gives −4.8 fps.
- Media volume was 8 of 15 at the start. Volume-down key presses at 11:25:42, which did not come from these runs, lowered it to 6, so only the first audio run played at 8. It was put back to 8 afterwards.
- No build ran.
- APKs: pacing app `7f541ab9…`, test `fb282480…`; full values in [run-notes.txt](receipts/run-notes.txt).

## Controller's checks: where the cost comes from (2026-12-24, about 12:00)

Pacing build, Classic, wrap, 32 cells. All ten runs miss the 30 fps limit.

| Audio | fps, two runs | Rows |
|---|---|---|
| None | 19.9, 21.0 | [none.csv](receipts/output-cost/none.csv) |
| A looping track of pure silence, no work for the app | 17.1, 19.4 | [zeros.csv](receipts/output-cost/zeros.csv) |
| The game's music and effects | 11.8, 19.0 | [1.csv](receipts/output-cost/1.csv) |

Silence alone costs about 2 fps, so part of the cost is the emulator's own sound output. The silent track was a temporary change to the test and was removed.

| Build, no audio | fps, two runs | Rows |
|---|---|---|
| T-028 | 17.9, 19.6 | [t028.csv](receipts/build-check/t028.csv) |
| T-029 | 21.8, 20.5 | [t029.csv](receipts/build-check/t029.csv) |

Without audio, T-029 is not slower than T-028. The whole emulator was slower than in the morning, when T-028 drew about 29 fps. The cause is unknown. Dev listened to the converted tune and said "music ok". See [ISS-032](../../issues/ISS-032-audio-frame-cost.md).

## Cold start (Task 7B)

Effects are now loaded after the first frame, so a tap before that is silent. Debug app, `ActivityTaskManager: Displayed`, five rounds alternating the three APKs, each start after one discarded start. Rows: [coldstart.csv](receipts/coldstart.csv).

| Build | Seconds | Median |
|---|---|---|
| T-028 (`build/t028/after`) | 11.8, 12.4, 12.9, 12.1, 12.1 | **12.1** |
| Task 6 build | 14.5, 14.9, 13.9, 15.7, 15.5 | **14.9** |
| now | 11.7, 12.2, 12.3, 12.4, 12.5 | **12.3** |

The new build is 0.19 s behind T-028, within the 0.5 s asked for. The Task 6 build was 2.8 s behind, so loading the effects at start-up was the cause. All three were slower than earlier in the day. Release start-up was not measured. A first attempt used `am start -W` and was stopped after one round, because it returned no time for the Task 6 build (T-028 9.95 s, new 10.18 s); the CSV holds only the second attempt.

## Installed app, checks 4 and 5 again

New debug APK, sound and music on, vibration off. [Log](installed/audio-state.txt), section "Task 7 build".

- A running round: one `AudioTrack` `started`, focus held with `GAIN`. Before the first swipe there is no track.
- Pause `paused`, resume `started`, Home key `paused`, [still paused on return](installed/16-pcm-returned.jpg), resume `started`. The same one track throughout.
- Home on the pause card released it. [Bests 80 and 30](installed/17-pcm-home-after.jpg) are unchanged.

## Credits screen (Task 8)

The device tests cover opening it, both backs, recreation, a double tap, and no clipping at the sizes and text scales of the Settings layout test. The three switches are where they were in all 27 cases of that test.

| | normal text | text at 200% |
|---|---|---|
| Settings, phone | [screenshot](settings-phone-1.0.png) | [screenshot](settings-phone-2.0.png) |
| Credits, phone | [screenshot](credits-phone-1.0.png) | [screenshot](credits-phone-2.0.png) |

Tablet 1024 × 704 dp: [Settings](layout-settings-1024x704-1x.png), [Credits](layout-credits-1024x704-1x.png).

## Task 6 build: timing with and without audio

Classic, default renderer, 96 cells. Each cell reads **silent → audio**. Rows: [silent.csv](receipts/silent.csv), [audio.csv](receipts/audio.csv). Run rule, written first: [run-notes.txt](receipts/run-notes.txt).

| Run | fps | moves % of expected | gaps over 100 / 250 ms | longest gap, ms | missed limits that count |
|---|---|---|---|---|---|
| interior, r1 | 27.0 → 21.2 | 91.1 → 86.9 | 7 / 0 → 19 / 1 | 200 → 300 | fps, over100 → fps, over100, over250 |
| wrap, r1 | 26.1 → 16.9 | 92.5 → 75.2 | 3 / 0 → 42 / 3 | 200 → 700 | fps → fps, over100, over250 |
| interior, r2 | 22.0 → 20.8 | 86.0 → 84.9 | 24 / 0 → 23 / 0 | 250 → 200 | fps, over100 → fps, over100 |
| wrap, r2 | 21.8 → 20.6 | 82.7 → 86.1 | 26 / 3 → 20 / 0 | 400 → 200 | fps, over100, over250 → fps, over100 |
| **Mean** | **24.2 → 19.9** | **88.1 → 83.3** | **15.0 / 0.8 → 26.0 / 1.0** | | |

- Audio minus silent, mean of the four pairs: **−4.4 fps**, **−4.8 points of moves**, +11 gaps over 100 ms.
- The pairs do not agree on the size. Repeat 1 lost 5.8 and 9.2 fps; repeat 2 lost 1.2 and 1.2, after the silent runs themselves had fallen to about 22 fps.
- All eight runs miss 95% of moves. That is the known miss from T-028.
- All eight runs are under 30 fps. The silent arm was slower than this morning's T-028 "after" rows (26.9 to 31.9 fps) for the same course and length. The cause was not found.
- Every audio run logged `audio music=true` with 1 or 2 effects, so music was playing through the sample.
- **No run was disturbed** by the rule, so none was replaced. Roblox used 0.6% to 0.7% of all cores, with no window. No other program passed 1.5%. No build ran. Free memory 1.04 to 2.31 GB.
- Conditions not in the rule: the PC was on mains power with the Balanced plan. The media volume was lowered by volume keys at 09:44:37, after the first audio sample had ended. Later audio runs played at a lower volume.
- The silent arm is not wholly without audio: the app's own screen loads its six effects when it starts, before the test replaces that screen. Nothing plays.

| APK timed | sha256 |
|---|---|
| pacing app | `f91b5862a09504ddac8608e4fedede7e969db7d9d2bb39d0bf9bf7619123cdb1` |
| pacing test | `519ef980f7b78a09310197091f7f3ae84b46d1bced59191ebf86f90c29d1d7f3` |

The screenshot option in `SettingsScreenTest` was added after timing. It does not change the app APK.

### Rerun

```bash
./gradlew.bat -PsmPacing=true :app:assemblePacing :app:assemblePacingAndroidTest --console=plain
# install both, then:
export RECEIPTS="$PWD/docs/verification/T-029/receipts"
AUDIO=1 CSV=audio.csv bash docs/verification/T-024/measure.sh pacing default wrap 96 1
AUDIO= CSV=silent.csv bash docs/verification/T-024/measure.sh pacing default wrap 96 1
```

## Task 6 build: installed debug app

Real taps and swipes through `adb shell input`. Found before starting: sound on, music on, vibration off (the defaults), Classic best 80, MDAS best 30, media volume 8 of 15.

| Check | Seen |
|---|---|
| 1. Sound off, music off, vibration on | [Home](installed/1-home-before.jpg) 80 and 30. [Switches](installed/2-settings-changed.jpg) changed; the saved file held the three new values. |
| 2. Force-stop and reopen | Same [choices](installed/4-settings-after-stop.jpg) and [scores](installed/3-home-after-stop.jpg). |
| 3. Classic, one apple | [Score 10](installed/7-classic-after-apple.jpg). No player of the app was `started` and it held no focus. Vibration at 09:58:40: `status: finished`, `CLICK`, `Usage=MEDIA`, `opPkg=com.acp.snakemath`. |
| 4. Vibration off, sound and music on | [Switches](installed/8-settings-audio-on.jpg). In a running round one `MediaPlayer` was `started` and the app held focus with `GAIN`. |
| 5. Pause, resume, Home key, return, resume | `paused`, `started`, `paused`, [still paused on return](installed/9-returned.jpg), `started`. Always the same one `MediaPlayer`. Leaving to Home from the pause card released it. [Log](installed/audio-state.txt). |
| 6. MDAS Easy, one right and one wrong | [Right](installed/12-mdas-after-right.jpg): +10, "Correct!". [Wrong](installed/13-mdas-after-wrong.jpg): one life lost, "Not quite.", score unchanged. An effect player started at both. Nothing looked wrong. |
| 7. Layout test | [Text scale 2](layout-settings-390x780-2x.png), [tablet 1024 × 704 dp](layout-settings-1024x704-1x.png). Nothing clipped. |

After the checks: the three choices are as found, and both bests are unchanged ([Home](installed/14-home-after.jpg)). The three keys now exist in the saved file; before, the defaults applied without them. The media volume had fallen from 8 to 2. The system log shows volume-down key presses at 09:44, which did not come from these checks. It was put back to **8** with volume-up key presses at 10:13; `cmd media_session volume --set` was logged and had no effect.

In `audio-state.txt`, the first "returned" rows came from a wrong relaunch that stacked a second activity on one started by `am start`. They were redone from a launcher start.

Dev listened to the sounds and music on the emulator and said they are ok. The feel on a real phone and real TalkBack speech are untested.

## Task 6 build: start-up time, found during these checks

Cold start of the debug app, `ActivityTaskManager: Displayed`, three starts each:

| Build | Seconds |
|---|---|
| before T-029 (`build/t028/after`, sha256 `2711756f…`) | 9.3, 9.2, 9.3 |
| with T-029 | 12.0, 12.6, 12.3, then after reinstalling 11.0, 12.5, 11.9 |

The new app starts about 2 to 3 s later on this emulator. The six effects are decoded while the first screen is being built, which the log shows. That this is the cause is likely and not proven. Release start-up was not measured.
