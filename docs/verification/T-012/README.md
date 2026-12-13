# T-012 Vivo edge-wrap diagnostics

The debug build records the active plan, executed move, and actual board drawing. The companion APK exercises the production Classic owner, route, and frame clock at 11 cells and a configured 240 ms cadence. [Approved task](../../requirements/T-012-vivo-edge-wrap-diagnostics.md)

All four Vivo captures are retained. Both wrap cases had four eligible targets and no display gaps over 100 ms. Both interior cases submitted two copies, leaving the matched comparison incomplete. [Findings](findings.md)

| Evidence | Location |
| --- | --- |
| APK paths, hashes, and source identity | [APK identities](receipts/apk-identities.json), [source input hashes](receipts/build-inputs.sha256) |
| Build, JVM, lint, release and native results | [Verification checks](receipts/checks.json), [release inspection](receipts/release-isolation.json) |
| Capture attempts and comparison | [Attempt register](attempts.json), [per-case summary](receipts/vivo-comparison.json), [frame query](compare.sql), [health query](trace-health.sql) |
| On-device procedure | [Retest handoff](retest.md), [capture helper](capture.py), [Perfetto configuration](vivo-trace.pbtxt) |

## Marker contract

| Scope | Recorded facts |
| --- | --- |
| `SM.classic.plan` | The session and pre-move head ordinal identify the active plan. Length, selected direction, turn, potential head crossing, and destination come from that plan. |
| `SM.classic.commit` | The same key identifies the executed move, with result ordinal, resulting length, actual head and tail crossing flags, and destination. `SM.classic.terminal` labels lethal plans that freeze the last valid pose. |
| `SM.board.draw` and `SM.board.prepare` | The outer scope encloses the Classic board draw. The inner scope covers geometry and artwork preparation. The pose payload records session, head ordinal, length, direction, planned turn, running eligibility, and the actual number of rendered translations. |
| `SM.fixture.case`, `setup`, `crossing`, `target`, `after` | Case and run ID identify a recording. Replay and session identify a round, and the head ordinal identifies the crossing or target. The finish marker precedes reset or pause. |

Board payloads carry fresh facts on every traced draw, including when recording starts in a running ordinary game. Android's `Choreographer#doFrame` scope supplies the UI frame token. The query follows that token to the app's surface frame and then to the SurfaceFlinger display frame. [Android trace API](https://developer.android.com/reference/android/os/Trace), [Perfetto FrameTimeline](https://perfetto.dev/docs/data-sources/frametimeline)

Bulk captures and archived APKs live under the ignored `local/` directory. The original traces remain in [docs/trace](../../trace/), and the earlier T-011 APK archive remains at its [original handoff](../T-011/retest.md).
