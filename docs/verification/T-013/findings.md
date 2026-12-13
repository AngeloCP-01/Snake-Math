# Vivo turn and wrap comparison

**The fresh comparison did not reproduce the reported long stalls.** All
four cases qualified on their first capture, giving four targets per case
and four separate crossing controls in each wrap case. None of the 172
gaps inside targets or the 32 target entry and exit gaps exceeded 100 ms.
The observed windows leave the turn-plus-wrap hypothesis unsupported. The
cause and frequency of the intermittent stalls remain open.
[Attempt register](attempts.json), [selected replays](receipts/selection.json),
[comparison data](receipts/vivo-comparison.json)

| Target case | Copies on every draw | Targets | Plan-to-commit exposure | Inside gaps | Inside gaps >100 ms / >500 ms | Longest inside gap | Longest entry / exit gap |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Interior straight | 1 | 4 | 991.40 ms | 53 | 0 / 0 | 17.06 ms | 33.47 / 32.96 ms |
| Interior turn | 1 | 4 | 1,006.48 ms | 49 | 0 / 0 | 33.21 ms | 66.50 / 50.13 ms |
| Straight while spanning the seam | 2 | 4 | 1,063.31 ms | 34 | 0 / 0 | 50.10 ms | 83.20 / 32.99 ms |
| Turn while spanning the seam | 2 | 4 | 1,065.30 ms | 36 | 0 / 0 | 33.49 ms | 99.62 / 50.15 ms |

| Target case | Longest associated main-thread wait | Longest associated RenderThread wait |
| --- | --- | --- |
| Interior straight | 8.52 ms `postAndWait`, replay 4 inside | 13.38 ms `dequeueBuffer`, replay 4 inside |
| Interior turn | 5.29 ms `postAndWait`, replay 4 inside | 12.16 ms `dequeueBuffer`, replay 4 exit |
| Straight while spanning the seam | 20.11 ms `postAndWait`, replay 3 inside | 26.02 ms `flush commands`, replay 2 entry |
| Turn while spanning the seam | 20.55 ms `postAndWait`, replay 4 inside | 29.08 ms `dequeueBuffer`, replay 4 exit |

The turn while spanning the seam had the longest entry gap. It had a
shorter longest inside gap than the straight seam case. Each case covers
about one second of actual plan-to-commit time across four scripted moves.
Wait durations describe the full associated slice. The comparison receipt
also gives the portion of each wait overlapping its display gap.

## Crossing controls

The preceding UP move from (6,0) to (6,15) crossed the board boundary
in both wrap cases. These moves are separate from the subsequent target
intervals where the body still spans the seam.

| Preceding crossing | Replays | Exposure | Inside gaps | Inside gaps >100 ms / >500 ms | Longest inside gap | Longest entry / exit gap | Longest associated main / RenderThread waits |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | --- |
| Before straight seam target | 4 | 1,014.43 ms | 45 | 0 / 0 | 33.47 ms | 83.16 / 83.20 ms | 10.28 ms `postAndWait` / 26.02 ms `flush commands` |
| Before turned seam target | 4 | 1,014.29 ms | 46 | 0 / 0 | 33.26 ms | 66.54 / 99.62 ms | 10.27 ms `postAndWait` / 27.46 ms `flush commands` |

All crossing entry and exit gaps stayed at or below 100 ms. The 99.62 ms
gap is both the exit from the crossing and the entry into the turned
target. Shared boundaries are shown for both scopes. Warmup, ready resets,
and deliberate pauses are excluded.

## Capture and qualification

- Device setup took 13.2 seconds after the API 34 gate. Four captures took
  95.11 seconds combined and the active capture and qualification window
  took 107.23 seconds. The Vivo Y04/V2430 ran Android 15/API 35 at
  720 × 1600, density 300, and a reported active 60 Hz. The capture and
  analysis commands used the same 17-second configuration across cases.
  [Device setup](receipts/device-vivo.json), [attempt register](attempts.json)
- Both API 34 interior controls passed all four replays with one translation
  per target draw and matched target and following poses. The device
  comparison then used the same tested APK pair. [Native smoke](receipts/native-smoke.json),
  [Vivo installed hashes](receipts/install-vivo.log)
- All 188 selected Vivo target draws had one completed app frame token and
  a matched SurfaceFlinger presentation. There were zero dropped or
  unmatched target draws. The fixture receipts and trace commits agreed on
  11 cells, both UP lead-ins and the expected target direction and
  destination. Trace Processor reported zero positive data-loss stats.
  Parse errors by capture were 3, 0, 2 and 1, matching the counts of
  low-memory daemon prints outside fixture play. [Interior straight](receipts/t013-vivo-interior-straight-1/qualification.json),
  [interior turn](receipts/t013-vivo-interior-turn-1/qualification.json),
  [straight seam](receipts/t013-vivo-straight-wrap-1/qualification.json),
  [turn at seam](receipts/t013-vivo-turn-at-wrap-1/qualification.json)
- Both original Vivo traces, the T-011 APKs and all T-012 APKs and raw
  captures match their original hashes. [Preservation receipt](receipts/preservation-final.json)
