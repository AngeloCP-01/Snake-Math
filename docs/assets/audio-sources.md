# Bundled game audio

T-029, retrieved 2026-12-24. Every file was released under CC0 1.0 by its author. The files in [audio](audio/) are
unchanged and have the checksums below. `app/src/main/res/raw/` holds the same bytes, except for the music, which
ships converted (see [The shipped music](#the-shipped-music)). Why these files were chosen is in
[DD-050](../decisions/DD-050-settings-first-version.md). Dev listened in the emulator on 2026-12-24 and said "sounds are ok". Dev then listened to the converted music and said "music ok".

## Licence statements

Read on 2026-12-24.

| Author | Page | Exact words |
|---|---|---|
| Kenney | [Starter-Kit-3D-Platformer](https://github.com/KenneyNL/Starter-Kit-3D-Platformer) | "Assets included in this package (2D sprites, 3D models and sound effects) are [CC0 licensed](https://creativecommons.org/publicdomain/zero/1.0/)" |
| Kenney | [Starter-Kit-City-Builder](https://github.com/KenneyNL/Starter-Kit-City-Builder) | the same sentence |
| Kenney | [Starter-Kit-Match-3](https://github.com/KenneyNL/Starter-Kit-Match-3) | the same sentence |
| Komiku | [album page on the artist's site](https://loyaltyfreakmusic.com/music/poupis-incredible-adventures/) | "Licence : CC-0" (the licence is shown as a CC-0 image that links to CC0 1.0) |
| Komiku | [Internet Archive item](https://archive.org/details/Komiku-Poupis_incredible_adventures) | "CC0 1.0 Universal" |

The MIT licence in Kenney's three repositories covers their code. The sentence above covers the sounds.

## Files

`<3D>`, `<City>` and `<Match>` stand for the repository's `sounds/` folder at a fixed commit, and `<Komiku>` for the
Internet Archive item:

- `<3D>` = `https://raw.githubusercontent.com/KenneyNL/Starter-Kit-3D-Platformer/3fa8a04b1c01ab23db43123d4ce814a34c3fc7f0/sounds/`
- `<City>` = `https://raw.githubusercontent.com/KenneyNL/Starter-Kit-City-Builder/4535092b740b378b700efd9df9e27a631815b84a/sounds/`
- `<Match>` = `https://raw.githubusercontent.com/KenneyNL/Starter-Kit-Match-3/4ddb3d2a50cbf247c79cafe9e7884d7d8f99c012/sounds/`
- `<Komiku>` = `https://archive.org/download/Komiku-Poupis_incredible_adventures/`

| Resource | Use | Title or original name | Author | Licence page | Download address | Bytes | SHA-256 |
|---|---|---|---|---|---|---|---|
| `sfx_apple.ogg` | Apple or right answer | `coin.ogg` | Kenney | 3D Platformer kit | `<3D>coin.ogg` | 6,620 | df55e931e6b78e5aecc015922e873a0e8bfa4e97cfb19abc64149d54afe89216 |
| `sfx_cricket.ogg` | Cricket | `tile-match.ogg` | Kenney | Match-3 kit | `<Match>tile-match.ogg` | 6,785 | d13852fa1f425fdaaf03cb1b17aecc572a8081f8be2a1ee5f105756c9fdae5d5 |
| `sfx_wrong.ogg` | Wrong answer | `removal-d.ogg` | Kenney | City Builder kit | `<City>removal-d.ogg` | 10,781 | c6bfc126f509926ff1a031c9e573e05595c546976221ccf06e80a1b1d5951f86 |
| `sfx_game_over.ogg` | Game over | `break.ogg` | Kenney | 3D Platformer kit | `<3D>break.ogg` | 10,784 | 51157b7441fca84fea95d4e93d6a9a3b91efa870b602e5c56a76e3ab639686a7 |
| `sfx_completed.ogg` | Board completed | "WIN" | Komiku | artist and archive | `<Komiku>Komiku_-_11_-_WIN.ogg` | 22,977 | 444215c51c5ed9ad709b9cc40455a88b08d721e997661596b6cd582ff1edc5be |
| `sfx_tap.ogg` | Button tap | `toggle.ogg` | Kenney | City Builder kit | `<City>toggle.ogg` | 4,180 | 5acba303b9adfb15fc3445801ad2501dd2b7ba57917ec797184b98e4b1c6797f |
| `music_round.ogg` | Round music | "Chillin' Poupi" | Komiku | artist and archive | `<Komiku>Komiku_-_50_-_Chillin_Poupi.ogg` | 466,062 | 62f7bea33cb99d4f14f9d6bb228040c11c419f9b5c271f4f8d6b0d2c9e8f8dff |

Total as downloaded: 528,189 bytes. The two Komiku files are the Internet Archive's Ogg versions of the artist's
MP3s, not files the artist uploaded in that format. CC0 asks for no credit; the app's Credits screen gives it anyway.

## The shipped music

| File | Bytes | SHA-256 |
|---|---|---|
| Original: [audio/music_round.ogg](audio/music_round.ogg) | 466,062 | 62f7bea33cb99d4f14f9d6bb228040c11c419f9b5c271f4f8d6b0d2c9e8f8dff |
| Shipped: `app/src/main/res/raw/music_round.wav` | 1,286,204 | 5cd88f350296a0e7b8142214ca4bf1f29cf8e1431a2fe4ffcbb07fdcd6fe0653 |

With it, the audio in the app totals 1,348,331 bytes.

Decoding the Ogg on the phone cost too much: 37 to 46 seconds through `MediaCodec` on the test emulator. So it is
converted once, here:

1. Android's Vorbis decoder (`c2.android.vorbis.decoder`, API 34 emulator) decoded the original to 16-bit stereo
   PCM at 44,100 Hz: 1,764,000 frames, 7,056,000 bytes, SHA-256
   `6f0fd8854c4b53bfb4e664f49b29df2fcaf1fc30ab8521d70225f3dfe15b3cf9`. A temporary instrumented test wrote it out;
   the test and the PCM are not kept.
2. [make-music.js](../verification/T-029/make-music.js) resampled it to 32,000 Hz as a circle, so the loop point
   stays seamless (exactly 1,280,000 frames), through a low-pass filter at 15.4 kHz, and encoded it as IMA ADPCM
   in a WAV file. Run: `node docs/verification/T-029/make-music.js <pcm> <out.wav>`.

Measured by the script against the resampled PCM: signal-to-noise ratio 35.0 dB (worst second 33.6 dB), peak
-5.0 dBFS with no clipped samples and no gain change. Across the loop point the left channel steps by 934 units
(961 before encoding) and the right by 2; within the tune, 99% of steps are under about 1,600.
