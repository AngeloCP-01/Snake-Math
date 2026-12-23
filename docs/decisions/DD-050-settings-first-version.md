# DD-050 Settings has sound, music and vibration

**Decided by:** Claude, with the choice handed over by Dev (words below) · **Date:** 2026-12-23 · **Status:** accepted, open to Dev's correction
**Satisfies:** [P-029](../requirements/P-029-settings.md) and [T-029](../requirements/T-029-settings.md)

> "for settings, you can decide since we can control them, for now music or sound, or you can download from free sites, you can decide for these things. just report back to me after" — Dev, 2026-12-23, passed on by the controlling session

## Question

What does the first Settings screen offer, what is on at first, and where may the audio come from?

## Options considered

| Option | For | Against |
|---|---|---|
| A. Sound effects, music and vibration | Matches the mockup, plus vibration. Dev allowed downloads. | More to build and test |
| B. Vibration only | No files needed | A silent game. This was the plan before Dev's message. |
| C. Sound and music made by our own script | No licence question | Likely to sound worse than a composer's work |

| Audio source | For | Against |
|---|---|---|
| CC0 only, stated by the author for those files | No credit, fee or limit on use | Fewer to choose from |
| Free with credit, or "free for non-commercial use" | More choice | Duties that are easy to break later |

## Decision

A, with CC0 audio only.

| Switch | At first | Works on |
|---|---|---|
| Sound effects | On | Apple or right answer, cricket, wrong answer, game over, board completed, button tap |
| Music | On | One looping tune while a round is running |
| Vibration | Off | The same game events, not taps |

- All three are saved in the best-score file, each under its own key.
- If saving fails, the choice still applies until the app closes, and the screen says so.

| Audio | Author | Licence, as stated by the author | Added size |
|---|---|---|---|
| "Chillin' Poupi", 40 seconds, and the 1.7-second "WIN" | Komiku | ["Licence : CC-0"](https://loyaltyfreakmusic.com/music/poupis-incredible-adventures/) on the artist's album page. The [Internet Archive](https://archive.org/details/Komiku-Poupis_incredible_adventures) and [Free Music Archive](https://freemusicarchive.org/music/Komiku/Poupis_incredible_adventures_/) pages also say CC0 1.0. | 489,039 bytes |
| Five short effects | Kenney | "Assets included in this package (2D sprites, 3D models and sound effects) are CC0 licensed", in [three](https://github.com/KenneyNL/Starter-Kit-3D-Platformer) [starter](https://github.com/KenneyNL/Starter-Kit-City-Builder) [kits](https://github.com/KenneyNL/Starter-Kit-Match-3) | 39,150 bytes |

The exact files, checksums and second choices are in [T-029, Task 2](../requirements/T-029-settings.md#task-2-add-the-audio-files).

## Why

Dev asked for these choices to be made. Sound and music are on so that players notice them, and each can be turned off. Vibration stays off because some players dislike it.

The music file has no silence at its end and keeps an even level, so it should loop well. **Nobody has listened to any of these files yet.** They were chosen from names, lengths, loudness and licences.

## Consequences

- Dev should listen once. Swapping a sound means replacing one file and its record.
- If the music and its second choice both fail, the Music row is left out. No switch may be without effect.
- [Architecture section 10](../architecture.md#10-preferences-and-side-effects) proposed music off at first. This decision replaces that.
- CC0 asks for no credit. We still record author, page and checksum.
