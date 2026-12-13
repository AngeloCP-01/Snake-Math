# Vivo edge-wrap comparison findings

**The two edge cases did not reproduce the stalls. The full four-case comparison remains inconclusive.** All four Vivo captures ran after Dev unlocked the device. Both interior cases submitted two translations on every target draw, so their eight replays were excluded. The two edge cases each yielded four qualifying targets and four head-crossing controls. [Attempt register](attempts.json), [comparison receipts](receipts/vivo-comparison.json), [ISS-020](../../issues/ISS-020-vivo-interior-fixture-copy-count.md)

| Case | Qualifying targets | Plan-to-commit exposure | Gaps >100 ms / >500 ms | Longest gap within target | Longest entry / exit gap |
| --- | ---: | ---: | ---: | ---: | ---: |
| Interior straight | 0 of 4 | — | Ineligible | — | — |
| Interior turn | 0 of 4 | — | Ineligible | — | — |
| Straight while spanning the seam | 4 of 4 | 1,084.36 ms | 0 / 0 | 33.91 ms | 83.01 / 33.30 ms |
| Turn while spanning the seam | 4 of 4 | 1,099.54 ms | 0 / 0 | 33.74 ms | 99.84 / 49.80 ms |

The edge comparison used the same four nominal 240 ms intervals and 11 cells per case, with no growth. Trace timing showed 38 straight and 37 turned gaps between target presentations. All entry and exit gaps also stayed below 100 ms. The 99.84 ms gap spans the end of the head-crossing control and entry into the turned pose. Each set of four crossing controls had zero gaps over 100 ms or 500 ms. [Straight-wrap analysis](receipts/vivo-straight-wrap-01/analysis.csv), [turn-at-wrap analysis](receipts/vivo-turn-at-wrap-01/analysis.csv)

| Edge case | Longest main-thread wait overlapping the inspected target gaps | Longest RenderThread slice overlapping the inspected target gaps |
| --- | --- | --- |
| Straight | 14.45 ms `postAndWait`, replay 4 entry | 24.59 ms `flush commands`, replay 1 entry |
| Turn | 15.29 ms `postAndWait`, replay 3 entry | 23.46 ms `flush commands`, replay 1 entry |

The observed edge targets provide no support for a long stall associated with the turn in these short windows. At least three eligible interior targets per case are still required to assess the interaction against matched single-copy controls. The original recordings show 1.5–1.6 second RenderThread texture-upload waits during the worst gaps. Those recordings lack move and copy markers. [Original recording summary](../../requirements/P-012-vivo-edge-wrap-diagnostics.md#1-purpose-as-i-understand-it)

## Why the interior controls were excluded

Both interior paths and all 111 target draws were associated with a presented frame. The renderer keeps a prior tail sample at y=14.5 and expands the sampled route bounds by about 1.64 cells. The bounds therefore reach beyond row 16 during both approved target moves. This requests two draw copies even though the committed head and tail do not cross. Repeating the same path would retain those bounds. [ISS-020](../../issues/ISS-020-vivo-interior-fixture-copy-count.md)

## Reading the new trace

The query matches plan and commit by process, session and pre-move head ordinal. It checks the scripted lead-in, actual direction, 11-cell length and logical crossings. It follows the innermost completed `Choreographer#doFrame` token to an app surface frame and the presented SurfaceFlinger display frame. The Vivo trace also contains earlier frame scopes that remain open. Using them would associate one draw with several earlier tokens. All target draws and crossing controls joined after selecting the completed scope. [Analysis query](compare.sql)

The query reports display gaps with both ends in the target separately from gaps entering or leaving the target. Thresholds are strictly greater than 100 ms and 500 ms. The same display gap can be a crossing control's exit and the following target's entry. Gaps across intentional resets, pauses and warmup are excluded. Missing associations, dropped frames and capture health are visible in the receipts. A boundary without a matched frame on each side is unmeasured.

The four captures used the same 17-second Perfetto config with a three-second warmup and four replays. The phone reported 720×1600, density 300 and active mode 2 at 60 Hz, with a configured 90 Hz peak. Trace Processor reported zero packet-loss stats. The systrace import-error counts of 6, 3, 0 and 4 matched non-marker Android low-memory daemon prints. Both eligible edge cases had no such prints during fixture play. [Health query](trace-health.sql), [per-case health receipts](receipts/vivo-comparison.json)
