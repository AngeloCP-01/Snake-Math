"""Capture and compare the local T-020 Classic replays at native resolution."""

import argparse
from collections import Counter, defaultdict
import csv
import hashlib
import json
import math
import os
from pathlib import Path
import re
import subprocess
import time
import uuid

from inspect_release import APK, PROJECT, sha256

HERE = Path(__file__).resolve().parent
LOCAL = HERE / "local"
PACKAGE = "com.acp.snakemath"
MODES = ("reference", "canvas_mesh")
PLACEMENTS = ("inside", "wrap_x", "wrap_y", "wrap_xy")
PROFILES = {
    "phone": ("Pixel_6_Pro_API_34", 34, (1440, 3120), 12),
    "tablet": ("Pixel_Tablet", 36, (2560, 1600), 20),
}
PINNED_PROCESSOR = "3acc5aca1c764541033a82ba3bb0a47524b5c3c0aa194eea8d9a7b0cdb346bdc"


def require(condition, message):
    if not condition:
        raise ValueError(message)


def timing_summary(values, refresh):
    ordered = sorted(values)

    def percentile(part):
        return ordered[math.ceil(part * len(ordered)) - 1] / 1e6 if ordered else None

    return dict(count=len(ordered), p50Ms=percentile(.50), p95Ms=percentile(.95),
                p99Ms=percentile(.99), maxMs=percentile(1),
                oneRefresh=sum(value <= refresh + 100_000 for value in ordered),
                twoRefreshes=sum(value <= 2 * refresh + 100_000 for value in ordered),
                above100ms=sum(value > 100_000_000 for value in ordered),
                above500ms=sum(value > 500_000_000 for value in ordered))


def summarize_run(frames, *, run_id, mode, session, upid, start, end, first_head, moves, refresh):
    expected = set(range(first_head, first_head + moves))
    errors = set()
    phase_by_head = defaultdict(set)
    copies = Counter()
    submission_totals = Counter()
    first_motion = {}
    prior_presentation = prior_pose = last_motion = None
    repeated = 0
    intervals = []
    motion_intervals = []
    for frame in sorted(frames, key=lambda row: row["presented"]):
        stamp = frame["presented"]
        if not start <= stamp < end:
            continue
        identity = (frame["run_id"], frame["mode"], frame["session"], frame["eligible"])
        approved = (run_id, mode, session, 1)
        if frame["upid"] != upid or any(actual not in (None, expected_value)
                                       for actual, expected_value in zip(identity, approved)):
            errors.add("wrong running renderer, run, process or session")
            prior_presentation = prior_pose = last_motion = None
            continue
        head, phase = frame["head"], frame["phase"]
        # A warm-up frame can still be in flight at the start barrier.
        if head == first_head - 1:
            continue
        if stamp == prior_presentation:
            errors.add("ambiguous presentation association")
            continue
        if prior_presentation is not None:
            intervals.append(stamp - prior_presentation)
        prior_presentation = stamp
        if identity != approved:
            errors.add("presented app frame without an identified board draw")
            continue
        if head not in expected or phase is None or not 0 <= phase <= 1_000_000:
            errors.add("missing replay position or phase")
            prior_pose = None
            continue
        pose = (head, phase)
        if prior_pose is not None and pose < prior_pose:
            errors.add("presented pose moved backward")
        repeated += pose == prior_pose
        if pose != prior_pose:
            if last_motion is not None:
                motion_intervals.append(stamp - last_motion)
            last_motion = stamp
        prior_pose = pose
        phase_by_head[head].add(phase)
        if phase > 0:
            first_motion.setdefault(head, stamp)
        count = frame["copies"]
        paths, calls, triangles = (frame[name] for name in ("paths", "calls", "triangles"))
        if not count or paths is None or calls is None or triangles is None:
            errors.add("missing actual drawing work")
            continue
        if mode == "canvas_mesh" and (paths != 0 or calls <= 0 or triangles <= 0):
            errors.add("mesh body was omitted or replaced")
        if mode == "reference" and (paths != 56 * count or calls != 0 or triangles != 0):
            errors.add("reference shading submissions changed")
        copies[count] += 1
        submission_totals.update(paths=paths, calls=calls, triangles=triangles)
    missing = expected - phase_by_head.keys()
    frozen = sorted(head for head, phases in phase_by_head.items() if len(phases) < 2)
    if missing:
        errors.add(f"missing {len(missing)} presented replay positions")
    if frozen:
        errors.add(f"{len(frozen)} positions without distinct motion phases")
    uncovered = end - prior_presentation if prior_presentation is not None else end - start
    if uncovered > 100_000_000:
        errors.add("final measurement window lacks recent presentation")
    return dict(coverageErrors=sorted(errors), activeNs=sum(intervals),
                intervals=timing_summary(intervals, refresh), repeatedPoses=repeated,
                motionIntervals=timing_summary(motion_intervals, refresh), unpresentedEndMs=uncovered / 1e6,
                presentationCopyCounts=dict(copies), submissions=dict(submission_totals),
                firstMotion=first_motion)


def eligible_ratio(group):
    by_key = {(sample["repeat"], sample["mode"]): sample for sample in group}
    if len(group) != 4 or set(by_key) != {(repeat, mode) for repeat in (1, 2) for mode in MODES}:
        return None
    for key in ("profile", "placement", "build", "hardware"):
        if len({sample[key] for sample in group}) != 1:
            return None
    if any(sample["coverageErrors"] or sample["activeNs"] <= 0 for sample in group):
        return None
    pairs = []
    for repeat in (1, 2):
        reference, candidate = (by_key[repeat, mode] for mode in MODES)
        if reference["intervals"]["above100ms"] <= 0:
            return None
        rates = [sample["intervals"]["above100ms"] * 60e9 / sample["activeNs"]
                 for sample in (reference, candidate)]
        pairs.append(dict(repeat=repeat, reference=rates[0], mesh=rates[1], tenfold=10 * rates[1] <= rates[0]))
    return dict(tenfold=all(pair["tenfold"] for pair in pairs), pairs=pairs)


def complete_series(results):
    expected = {(profile, placement, repeat, mode)
                for profile in PROFILES for placement in PLACEMENTS for repeat in (1, 2) for mode in MODES}
    actual = {(row["profile"], row["placement"], row["repeat"], row["mode"]) for row in results}
    return (len(results) == len(expected) and actual == expected
            and len({row["runId"] for row in results}) == len(results)
            and len({row["build"] for row in results}) == 1
            and all(not row["coverageErrors"] for row in results)
            and all(len({row["hardware"] for row in results if row["profile"] == profile}) == 1
                    for profile in PROFILES))


def save(path, value):
    temp = path.with_suffix(".tmp")
    temp.write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8")
    temp.replace(path)


def read(path):
    return json.loads(path.read_bytes())


def command(args, *, timeout=15, check=True, input=None):
    return subprocess.run(args, cwd=PROJECT, timeout=timeout, check=check, input=input,
                          capture_output=True, text=True, encoding="utf-8", errors="replace")


def adb_path():
    sdk = Path(os.environ.get("ANDROID_HOME", Path(os.environ["LOCALAPPDATA"]) / "Android/Sdk"))
    return sdk / "platform-tools/adb.exe"


def active_refresh(display):
    explicit = re.search(r"mActiveSfDisplayMode=DisplayMode\{[^}]*?(?:vsyncRate|refreshRate)=([\d.]+)", display)
    if explicit:
        return float(explicit.group(1))
    active = re.search(r"mActiveMode(?:Id)?=(\d+)", display)
    modes = re.findall(r"\{\s*id=(\d+),[^}]*?(?:vsyncRate|refreshRate)=([\d.]+)", display)
    rates = {float(rate) for mode, rate in modes if active and mode == active.group(1)}
    if not rates:
        rates = {float(rate) for _, rate in modes}
    require(len(rates) == 1, "Could not identify a single active display rate")
    return rates.pop()


def bind(profile, visible):
    require(visible, "Confirm this emulator is visible in Studio Running Devices with --studio-visible")
    adb = adb_path()
    lines = command([adb, "devices"]).stdout.splitlines()
    emulators = [match.group(1) for line in lines if (match := re.fullmatch(r"(emulator-\d+)\s+device\s*", line))]
    require(len(emulators) == 1, "Start only the selected emulator in Android Studio")
    serial = emulators[0]
    shell = [adb, "-s", serial, "shell"]
    avd, api, size, columns = PROFILES[profile]
    require(command(shell + ["getprop", "ro.boot.qemu.avd_name"]).stdout.strip() == avd, "Wrong emulator AVD")
    require(command(shell + ["getprop", "ro.build.version.sdk"]).stdout.strip() == str(api), "Wrong emulator API")
    display_size = command(shell + ["wm", "size"]).stdout
    dimensions = [tuple(map(int, pair)) for pair in re.findall(r"(\d+)x(\d+)", display_size)]
    require(dimensions and all(sorted(actual) == sorted(size) for actual in dimensions), "Wrong native resolution")
    display = command(shell + ["dumpsys", "display"]).stdout
    rate = active_refresh(display)
    require(abs(rate - 60) < .1, "Could not confirm active 60 Hz display")
    latency = command(shell + ["dumpsys", "SurfaceFlinger", "--latency"]).stdout.splitlines()
    require(latency and latency[0].strip().isdigit(), "Could not read the SurfaceFlinger refresh period")
    refresh_ns = int(latency[0])
    require(abs(refresh_ns - 1e9 / rate) <= 100_000, "Refresh period contradicts the active display mode")
    surface = command(shell + ["dumpsys", "SurfaceFlinger"]).stdout
    backend = next((line.strip() for line in surface.splitlines() if line.lstrip().startswith("GLES:")), None)
    require(backend, "Could not identify the active graphics backend")
    build = command(shell + ["getprop", "ro.build.fingerprint"]).stdout.strip()
    metadata = dict(avd=avd, api=api, size=size, refresh=rate, refreshNs=refresh_ns, backend=backend,
                    osBuild=build, columns=columns, studioVisible=True)
    return shell[:3], metadata


def ensure_installed(adb, app, companion):
    require(app.is_file() and companion.is_file(), "Build the debug APK pair first")
    hashes = {"debug": sha256(app), "companion": sha256(companion)}
    for path, variant, package in [(app, "debug", PACKAGE), (companion, "companion", PACKAGE + ".test")]:
        command(adb + ["install", "-r", "-t", path], timeout=75)
        installed = command(adb + ["shell", "pm", "path", package]).stdout.strip()
        require(installed.startswith("package:") and "\n" not in installed, "Expected one installed APK")
        digest = command(adb + ["shell", "sha256sum", installed.removeprefix("package:")]).stdout.split()[0]
        require(digest == hashes[variant], "Installed APK hash differs from the comparison build")
    return hashes


def capture_run(adb, profile, placement, mode, repeat, hardware, hashes):
    run = "T020-" + uuid.uuid4().hex[:16]
    folder = LOCAL / run
    folder.mkdir()
    series = dict(runId=run, profile=profile, placement=placement, mode=mode, repeat=repeat,
                  hardware=hardware, apk=hashes, status="started")
    save(folder / "attempt.json", series)
    started = time.monotonic()
    remote = f"/data/misc/perfetto-traces/{run}.pftrace"
    shell = adb + ["shell"]
    config = (HERE / "trace.pbtxt").read_text(encoding="utf-8")
    recorder = False
    try:
        command(shell + ["am", "force-stop", PACKAGE])
        command(shell + ["perfetto", "-c", "-", "--txt", f"--detach={run}", "-o", remote], input=config)
        recorder = True
        command(shell + ["perfetto", f"--is_detached={run}"])
        runner = f"{PACKAGE}.test/androidx.test.runner.AndroidJUnitRunner"
        test = f"{PACKAGE}.feature.classic.ClassicMeshReplayTest#twoMeasuredLaps"
        instrument = ["am", "instrument", "-w", "-r", "-e", "class", test,
                      "-e", "smRendererMode", mode, "-e", "smRunId", run,
                      "-e", "smMeshPlacement", placement, "-e", "smMeshProfile", profile, runner]
        result = command(shell + instrument, timeout=max(1, 222 - (time.monotonic() - started)), check=False)
        (folder / "instrumentation.log").write_text(result.stdout + result.stderr, encoding="utf-8")
        passed = result.returncode == 0 and "OK (1 test)" in result.stdout
        result = command(shell + ["run-as", PACKAGE, "cat", f"files/t020/{run}.json"], check=False)
        if result.returncode == 0:
            (folder / "fixture.json").write_text(result.stdout, encoding="utf-8")
        require(passed and result.returncode == 0, "Replay instrumentation or fixture receipt failed")
        require(read(folder / "fixture.json")["status"] == "passed", "Replay receipt failed")
        series["status"] = "captured"
    except (OSError, ValueError, subprocess.SubprocessError) as error:
        series.update(status="failed", error=type(error).__name__)
        (folder / "error.log").write_text(str(error), encoding="utf-8")
    finally:
        if recorder:
            try:
                def remaining(limit):
                    left = 240 - (time.monotonic() - started)
                    if left <= 0:
                        raise subprocess.TimeoutExpired("T-020 recorder cleanup", 240)
                    return min(limit, left)

                command(shell + ["perfetto", f"--attach={run}", "--stop"], timeout=remaining(5), check=False)
                path = folder / "replay.pftrace"
                command(adb + ["pull", remote, path], timeout=remaining(240))
                series["traceSha256"] = sha256(path)
                command(shell + ["rm", remote], timeout=remaining(2))
            except (OSError, subprocess.SubprocessError):
                series["status"] = "incomplete trace"
        series["elapsedSeconds"] = round(time.monotonic() - started, 3)
        if series["elapsedSeconds"] > 240:
            series["status"] = "capture exceeded the time limit"
        save(folder / "attempt.json", series)
    print(f"{profile} {placement} {mode} repeat {repeat}: {series['status']}", flush=True)


def capture(profile, visible):
    adb, hardware = bind(profile, visible)
    receipt = read(HERE / "receipts/release-isolation.json")
    hashes = ensure_installed(adb, APK["debug"], APK["companion"])
    require(all(receipt["apk"][kind] == digest for kind, digest in hashes.items()), "Verify this APK pair first")
    for repeat, placements, modes in ((1, PLACEMENTS, MODES), (2, PLACEMENTS[::-1], MODES[::-1])):
        for placement in placements:
            for mode in modes:
                current, observed = bind(profile, visible)
                require(current == adb and observed == hardware, "Selected emulator or display changed")
                capture_run(adb, profile, placement, mode, repeat, hardware, hashes)


def query(processor, trace, sql, output):
    with output.open("w", encoding="utf-8", newline="") as table, output.with_suffix(".err").open("w") as errors:
        subprocess.run([processor, "query", "--full-sort", "--format", "csv", "-f", HERE / sql, trace],
                       stdout=table, stderr=errors, check=True, timeout=150)
    with output.open(encoding="utf-8-sig", newline="") as table:
        return list(csv.DictReader(table))


def number(row, name):
    value = row[name]
    return None if value in ("", "[NULL]", None) else int(value)


def fields(event):
    name, *payload = event["name"].split()
    return name, dict(field.split("=", 1) for field in payload)


def analyze(folder, attempt, processor):
    fixture = read(folder / "fixture.json")
    for key in ("runId", "mode", "profile", "placement"):
        require(attempt[key] == fixture[key], f"Fixture identity mismatch: {key}")
    require(fixture["status"] == "passed" and fixture["columns"] == PROFILES[attempt["profile"]][3] and
            fixture["rows"] == 16, "Incomplete fixture profile")
    first = fixture["initialHead"] + 96
    expected = set(range(first, first + 192))
    session = fixture["session"]
    moves = fixture["moves"]
    require([move["head"] for move in moves] == list(range(first - 95, first + 193)), "Missing fixture moves")
    trace = folder / "replay.pftrace"
    require(attempt["traceSha256"] == sha256(trace), "Trace identity changed")
    events = query(processor, trace, "events.sql", folder / "events.csv")
    frames = query(processor, trace, "frames.sql", folder / "frames.csv")
    markers = defaultdict(list)
    plans, commits, swipes, recognitions = {}, {}, {}, {}
    move_by_head = {move["head"]: move for move in moves}
    for event in events:
        name, payload = fields(event)
        stamp, upid = int(event["ts"]), int(event["upid"])
        if name in ("SM.t020.start", "SM.t020.end"):
            require(payload["run"] == attempt["runId"] and int(payload["s"]) == session, "Stale measurement marker")
            markers[name].append((stamp, upid, int(payload["h"])))
        if name == "SM.swipe" and int(payload["s"]) == session and payload["run"] == attempt["runId"]:
            recognitions[upid, int(payload["i"])] = stamp
        if name == "SM.swipe.out" and int(payload["s"]) == session and payload["o"] == "queued":
            swipes[upid, int(payload["i"])] = (int(payload["p"]), stamp)
        if name == "SM.plan.facts" and int(payload["s"]) == session:
            plans[upid, int(payload["h"])] = stamp
        if name == "SM.move.facts" and int(payload["s"]) == session:
            head = int(payload["r"])
            move = move_by_head.get(head)
            require(move is not None and (int(payload["x"]), int(payload["y"]), payload["d"],
                    payload["w"], payload["tw"]) ==
                    (move["x"], move["y"], move["direction"], str(int(move["wrapX"] or move["wrapY"])),
                     str(int(move["tailX"] or move["tailY"]))), "Trace commit contradicted the checked route")
            commits[upid, head] = stamp
    require(len(markers["SM.t020.start"]) == len(markers["SM.t020.end"]) == 1, "Incomplete measurement boundaries")
    start, upid, start_head = markers["SM.t020.start"][0]
    end, end_upid, end_head = markers["SM.t020.end"][0]
    require(start < end and upid == end_upid and start_head == first and end_head == first + 192,
            "Measurement crossed a process, session or incomplete course")
    active = []
    for row in frames:
        active.append({**row, **{key: number(row, key) for key in (
            "upid", "session", "eligible", "phase", "head", "presented", "copies", "paths", "calls", "triangles",
        )}, **{key: None if row[key] == "[NULL]" else row[key] for key in ("run_id", "mode")}})
    refresh = attempt["hardware"]["refreshNs"]
    summary = summarize_run(active, run_id=attempt["runId"], mode=attempt["mode"], upid=upid,
                            session=session, start=start, end=end, first_head=first, moves=192, refresh=refresh)
    motion = summary.pop("firstMotion")
    errors = summary["coverageErrors"]
    work_rows = [row for row in active if start <= row["presented"] < end and row["head"] in expected and
                 row["upid"] == upid and row["session"] == session and row["run_id"] == attempt["runId"]]
    cpu = {key: timing_summary([ns for row in work_rows if (ns := number(row, column)) is not None and ns >= 0],
                               refresh)
           for key, column in (("boardRecording", "record_ns"), ("boardPreparation", "prepare_ns"))}
    for row in work_rows:
        mode = attempt["mode"]
        copies = row["copies"]
        heads = number(row, "head_preparations")
        spots = number(row, "spot_preparations")
        if (row["requested_mode"] != mode or row["effective_mode"] != mode or not copies or
                heads != (1 if mode == "canvas_mesh" else copies) or
                spots is None or spots <= 0 or (mode == "reference" and spots % copies != 0)):
            errors.append("missing or inconsistent effective renderer or preparation counts")
            break
    health = {key: max((number(row, key) or 0 for row in frames), default=0)
              for key in ("loss", "import_errors", "depth_errors")}
    if not frames or any(health.values()):
        errors.append("trace presentation or marker coverage is incomplete")
    if any(fields(event)[0] == "SM.classic.pause" and start <= int(event["ts"]) < end for event in events):
        errors.append("unexpected pause during replay")
    commit_times = [commits.get((upid, head)) for head in range(first, first + 193)]
    if None in commit_times:
        errors.append("missing ordered tick timestamps")
    ticks = [b - a for a, b in zip(commit_times, commit_times[1:]) if a is not None and b is not None]
    plan_times = {head: plans.get((upid, head)) for head in expected}
    if None in plan_times.values() or motion.keys() != expected:
        errors.append("missing planned visible motion")
    plan_to_motion = [stamp - plan_times[head] for head, stamp in motion.items() if plan_times[head] is not None]
    affected = {head for (process, _), (head, _) in swipes.items() if process == upid and head in expected}
    expected_turns = {head for head in expected
                      if move_by_head[head]["direction"] != move_by_head[head + 1]["direction"]}
    if affected != expected_turns:
        errors.append("missing accepted turns")
    swipe_delays = []
    for key, (head, ts) in swipes.items():
        if key[0] == upid and head in expected and plan_times[head] is not None:
            if key not in recognitions or not recognitions[key] <= ts <= plan_times[head]:
                errors.append("unmatched accepted swipe")
            else:
                swipe_delays.append(plan_times[head] - ts)
    if any(delta < 0 for delta in plan_to_motion + ticks):
        errors.append("contradictory motion or tick timestamps")
    intervals = summary["intervals"]
    count = intervals["count"]
    active_ns = summary["activeNs"]
    accept = (not errors and count > 0 and intervals["oneRefresh"] / count >= .95
              and intervals["twoRefreshes"] / count >= .99 and not intervals["above100ms"]
              and not summary["motionIntervals"]["above100ms"]
              and timing_summary(ticks, refresh)["p95Ms"] <= (240_000_000 + refresh + 100_000) / 1e6
              and bool(plan_to_motion) and max(plan_to_motion) <= 2 * refresh + 100_000)
    hardware = json.dumps(attempt["hardware"], sort_keys=True)
    return dict(**summary, profile=attempt["profile"], placement=attempt["placement"], mode=attempt["mode"],
                runId=attempt["runId"], repeat=attempt["repeat"], hardware=hardware,
                build=json.dumps(attempt["apk"], sort_keys=True), refreshNs=refresh, health=health,
                measurementWindowNs=end - start, above100PerMinute=intervals["above100ms"] * 60e9 / active_ns if active_ns else None,
                above500PerMinute=intervals["above500ms"] * 60e9 / active_ns if active_ns else None,
                tickIntervals=timing_summary(ticks, refresh), swipeToPlan=timing_summary(swipe_delays, refresh),
                **cpu,
                planToMotion=timing_summary(plan_to_motion, refresh), absoluteTargets=accept)


def report():
    processor = Path(os.environ.get("SM_TRACE_PROCESSOR", HERE.parent / "T-014/local/trace_processor_shell.exe"))
    results, failures = [], []
    for path in sorted(LOCAL.glob("T020-*/attempt.json")):
        attempt = read(path)
        if attempt["status"] != "captured":
            failures.append({key: attempt[key] for key in ("runId", "profile", "placement", "mode", "repeat", "status")})
            continue
        try:
            require(sha256(processor) == PINNED_PROCESSOR, "Unqualified trace processor")
            results.append(analyze(path.parent, attempt, processor))
        except (OSError, KeyError, ValueError, subprocess.SubprocessError) as error:
            failures.append(dict(runId=attempt["runId"], status="analysis failed", reason=type(error).__name__))
            (path.parent / "analysis-error.log").write_text(str(error), encoding="utf-8")
    comparisons = []
    for profile in PROFILES:
        for placement in PLACEMENTS:
            group = [row for row in results if (row["profile"], row["placement"]) == (profile, placement)]
            comparisons.append(dict(profile=profile, placement=placement, stallRatio=eligible_ratio(group)))
    path = HERE / "receipts/summary.json"
    save(path, dict(results=results, failedAttempts=failures, comparisons=comparisons,
                    status="full coverage" if not failures and complete_series(results) else "partial"))
    print(f"{len(results)} analyzed runs, {len(failures)} failed attempts. {path.relative_to(PROJECT)}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    action = parser.add_mutually_exclusive_group(required=True)
    action.add_argument("--capture", action="store_true")
    action.add_argument("--report", action="store_true")
    parser.add_argument("--profile", choices=PROFILES)
    parser.add_argument("--studio-visible", action="store_true")
    options = parser.parse_args()
    if options.capture:
        if not options.profile:
            parser.error("--capture needs --profile")
        capture(options.profile, options.studio_visible)
    else:
        report()
