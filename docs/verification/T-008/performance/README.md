# T-008 scoped frame measurements

All measurements use the debug APK on Studio-visible emulators, after 3 seconds warm-up and `dumpsys gfxinfo com.acp.snakemath reset`, followed by at least 30 seconds of playback and `dumpsys gfxinfo ... framestats`. Scripts use **960ms intervals**, with no reset/replay during the window: ordinary has 64 intervals, repeated has 80. This deliberately uses an agreed inspection speed; it does not measure a production 240ms game session. Device display receipts report approximately 60Hz (16.7ms budget).

`measure_frames.py` launches a deterministic scene and uses the actual speed/Play controls. JSON records device/API/build, duration, scene length and method. Allocation measurements and physical/release performance are unavailable. The platform histogram/counters cover the reset window; `*.analysis.json` derives app-draw/render-issue/end-to-end percentiles only from the bounded recent raw buffer (116–119 frames), not all frames in that window. The post-cache tablet ordinary sample overlapped a frozen phone test; emulator scheduling/jitter limits comparisons.

| Profile / scene | Visits | Frames | p50 / p90 / p95 / p99, ms (platform histogram) | Platform janky frames | Recent-buffer median app draw |
|---|---:|---:|---|---|---:|
| API36 tablet, ordinary before cache | 6 | 1,350 | 48 / 69 / 81 / 109 | 422 (31.26%) | 8.13ms |
| API36 tablet, repeated before cache | 385 | 252 | 350 / 350 / 400 / 450 | 252 (100%) | 99.89ms |
| API36 tablet, ordinary after cache | 6 | 1,387 | 48 / 69 / 77 / 97 | 400 (28.84%) | 8.15ms |
| API36 tablet, repeated after cache | 385 | 268 | 250 / 350 / 400 / 550 | 268 (100%) | 30.19ms |
| API34 phone, ordinary after cache | 6 | 1,285 | 48 / 77 / 85 / 113 | 459 (35.72%) | 8.19ms |
| API34 phone, repeated after cache | 257 | 254 | 250 / 450 / 500 / 750 | 254 (100%) | 25.38ms |

The cache keeps a fixed interior per pose and rebuilds only moving ends, retaining all visits, 28 shading ribbons, .04-cell sampling, integrated taper and moving spots. The repeated tablet median app-draw sample improved substantially; high percentiles remain noisy and the frame budget is **not met**. This is measured partial improvement, not smoothness/release acceptance. [ISS-013](../../../issues/ISS-013-renderer-dense-frame-cost.md) tracks remaining CPU/GPU/hardware work.

Receipts: [phone ordinary](phone-straight-right.txt), [phone repeated](phone-repeated.txt), [tablet ordinary](tablet-straight-right.txt), [tablet repeated](tablet-repeated.txt), [tablet ordinary before](tablet-straight-right-before-cache.txt), [tablet repeated before](tablet-repeated-before-cache.txt). Each current receipt has adjacent `.json`, `.analysis.json` and `-display.txt` files. Before-cache analysis files use `.analysis-before-cache.json` names. Ordinary/dense comparisons were performed before any sampling reduction; none was introduced.
