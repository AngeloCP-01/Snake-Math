"""T-021 replay verification tools."""

import argparse
from collections import Counter
from contextlib import contextmanager
import csv
import json
import math
import os
from pathlib import Path
import re
from shutil import copyfile
import subprocess
from tempfile import TemporaryDirectory
from time import monotonic, time as wall_time
import uuid
import xml.etree.ElementTree as ET
import zipfile

from timing import HERE, HISTORICAL, _fields, _integer, _mesh_pose, checked_processor, query, resolve_frames, t020_helpers
from timing import (
    MEASURED_MOVES, ROUNDING_NS, STAGES, TICK_NS, analyze_evidence, classify_profile, classify_profiles, classify_repeat,
)


LOCAL = HERE / "local"
BUILD_RECEIPT = HERE / "receipts" / "build.json"
LEDGER = "attempts.json"
PROFILES = ("phone", "tablet")
SLOTS = {(profile, repeat) for profile in PROFILES for repeat in (1, 2)}
VARIANTS = {"debug", "companion", "release"}
PLACEMENT, MODE = "wrap_xy", "canvas_mesh"
ATTEMPT_LIMIT = 240
RECORDER_START_LIMIT = 15
REPLAY_LIMIT = 222
REMOTE_REMOVE_LIMIT = 2
ATTEMPT_STATES = {"started", "captured", "failed", "interrupted"}
RUN_ID = re.compile(r"T021-[a-f0-9]{16}")
APK_HASH = re.compile(r"[a-f0-9]{64}")
DEBUG_MARKERS = (b"canvas_mesh", b"smMeshWork", b"SM.mesh req=", b"ClassicMeshDrawing",
                 b"ClassicMeshRoute;", b"ClassicMeshBuffer;", b"ClassicMeshChunk;",
                 b"smRendererMode", b"smRunId", b"SM.move.facts ", b"SM.board.pose ")
REPLAY_MARKERS = (b"ClassicMeshReplayTest", b"twoMeasuredLaps", b"T021-", b"clock-start", b"clock-end",
                  b"incomingStartMs", b"outgoingStartMs", b"smMeshPlacement", b"smMeshProfile")
RELEASE_FORBIDDEN = DEBUG_MARKERS + REPLAY_MARKERS + (b"SM.t021.",)
PREFLIGHT_INPUTS = {
    "phone": ("T020-13ea21c2b6934158", "6c0408396714c769428a2b32f1c1eae48fd55ed52e21045917c8575e12ba6cf6"),
    "tablet": ("T020-3fb3880f806f43cb", "d76e7cb3439733100b41602b7f00adc3ba8030f71931212c9b7a82beca0fcfab"),
}


def preflight():
    """Check the pinned processor against preserved T-020 traces, with no device access."""
    legacy = t020_helpers()
    processor = checked_processor()
    output = HERE / "local"
    output.mkdir(exist_ok=True)
    profiles = {}
    for profile, (run, digest) in PREFLIGHT_INPUTS.items():
        folder = HISTORICAL / "local" / run
        attempt = legacy.read(folder / "attempt.json")
        trace = folder / "replay.pftrace"
        legacy.require(attempt["traceSha256"] == legacy.sha256(trace) == digest, "Historical trace identity changed")
        legacy.require((attempt["runId"], attempt["profile"], attempt["placement"], attempt["mode"], attempt["status"])
                       == (run, profile, "wrap_xy", "canvas_mesh", "captured"), "Historical attempt identity changed")
        events = query(processor, trace, "events.sql", output / f"preflight-{profile}-events.csv")
        start, end = [next(row for row in events if row["name"].startswith(f"SM.t020.{name} run={run} "))
                      for name in ("start", "end")]
        rows = query(processor, trace, "frames.sql", output / f"preflight-{profile}-frames.csv")
        matching = []
        for row in resolve_frames(rows):
            if not row["unique"] or row.get("upid") != start["upid"] or (
                row.get("presented") is None or not start["ts"] <= row["presented"] < end["ts"]
            ):
                continue
            mesh = _mesh_pose(row)
            if mesh is not None and mesh[1] > 0 and _fields(row["identity"]).get("run") == run:
                matching.append(row)
        bounded = [row for row in matching if row["handoff"] is not None]
        example = None
        if bounded:
            row = bounded[0]
            example = dict(appUpid=row["upid"], appToken=row["app_token"], displayToken=row["display_token"],
                           displayUpid=row["display_upid"], head=_integer(_fields(row["pose"]), "h"),
                           frameScope=row["scope_name"], renderEvent=row["render_name"],
                           chain=["eglSwapBuffersWithDamageKHR", "queueBuffer", "queueBuffer", row["consumer_name"],
                                  "acquireBuffer"],
                           sliceIds={key: row[key] for key in ("scope_id", "pose_id", "render_id", "swap_id", "queue_id",
                                                              "post_id", "queued_id", "acquire_id", "app_id", "display_id")},
                           queueSpanNs=[row["post_start"], row["post_end"]], appFrameEndNs=row["app_end"],
                           handoffBoundsNs=row["handoff"], presentationNs=row["presented"], layer=row["layer_name"])
        health = {key: max((row[key] for row in rows), default=0) for key in
                  ("loss", "import_errors", "import_notices", "depth_errors")}
        clock_verified = bool(rows) and all(row["boottime_verified"] == 1 for row in rows)
        healthy = not any(health[key] for key in ("loss", "import_errors", "depth_errors"))
        widths = [row["handoff"][1] - row["handoff"][0] for row in bounded]
        profiles[profile] = dict(runId=run, traceSha256=digest, evidenceHealth=health,
                                 traceClock="BOOTTIME" if clock_verified else "unverified",
                                 matchedPositiveFrames=len(matching), boundedHandoffs=len(bounded),
                                 missingHandoffs=len(matching) - len(bounded),
                                 handoffWidthsNs=[min(widths), max(widths)] if widths else None,
                                 supportsBoundedHandoff=bool(bounded) and clock_verified and healthy,
                                 example=example)
    receipt = dict(processorSha256=legacy.PINNED_PROCESSOR, source="T-020 preserved wrap_xy canvas_mesh traces",
                   handoff="The inner queueBuffer slice bounds buffer post when its same-frame BLAST queue and "
                           "acquire are both present. The app frame end and display time can tighten the upper bound. "
                           "Missing or ambiguous proof leaves the split unknown.",
                   clock="Processor BOOTTIME snapshots identify the trace domain. The historical fixture did "
                         "not collect owner-clock anchors. T-021 measures both brackets and retains 1 ms precision.",
                   profiles=profiles)
    receipt_dir = HERE / "receipts"
    receipt_dir.mkdir(exist_ok=True)
    legacy.save(receipt_dir / "preflight.json", receipt)
    return receipt


def _read_dex(apk):
    with zipfile.ZipFile(apk) as zipped:
        return [zipped.read(name) for name in zipped.namelist() if re.fullmatch(r"classes\d*\.dex", name)]


def check_dex(apks):
    """Require the mesh/debug hooks and the T-021 replay in their intended variants."""
    legacy = t020_helpers()
    dex = {kind: _read_dex(apk) for kind, apk in apks.items()}
    legacy.require(dex.keys() == VARIANTS and all(dex.values()), "Expected DEX in all three APKs")
    legacy.require(not any(marker in blob for blob in dex["release"] for marker in RELEASE_FORBIDDEN),
                   "Diagnostic selectors or timing markers in release DEX")
    for variant, markers in (("debug", DEBUG_MARKERS), ("companion", REPLAY_MARKERS)):
        missing = [marker.decode() for marker in markers if not any(marker in blob for blob in dex[variant])]
        legacy.require(not missing, f"Missing {variant} DEX markers: {missing}")


def _hash_build():
    legacy = t020_helpers()
    return {name: legacy.sha256(path) for name, path in legacy.APK.items()}


def verify_build():
    """Check the local artifacts without installing packages or writing outside T-021."""
    legacy = t020_helpers()
    hashes = _hash_build()
    check_dex(legacy.APK)
    legacy.require(_hash_build() == hashes, "APK changed during DEX validation")
    build = legacy.PROJECT / "app/build"
    jvm = [ET.parse(path).getroot() for path in (build / "test-results/testDebugUnitTest").glob("TEST-*.xml")]
    jvm_counts = {key: sum(int(suite.get(key, 0)) for suite in jvm)
                  for key in ("tests", "failures", "errors", "skipped")}
    lint = ET.parse(build / "reports/lint-results-debug.xml").getroot()
    errors = [issue.get("id") for issue in lint.findall("issue") if issue.get("severity") in ("Error", "Fatal")]
    legacy.require(jvm_counts["tests"] and not any(jvm_counts[key] for key in ("failures", "errors", "skipped"))
                   and not errors, "JVM or lint verification did not pass")
    result = dict(status="passed", apk=hashes, jvm=jvm_counts, lintErrors=errors, releaseDiagnosticMarkers=[],
                  traceConfigSha256=legacy.sha256(HISTORICAL / "trace.pbtxt"))
    with _capture_owner(LOCAL):
        _require_same_build(load_attempts(LOCAL), hashes)
        BUILD_RECEIPT.parent.mkdir(parents=True, exist_ok=True)
        legacy.save(BUILD_RECEIPT, result)
    return result


def _verified_build():
    legacy = t020_helpers()
    receipt = legacy.read(BUILD_RECEIPT)
    hashes = _hash_build()
    legacy.require(receipt.get("status") == "passed" and receipt.get("apk") == hashes,
                   "Local APK hashes differ from the verified build")
    config = HISTORICAL / "trace.pbtxt"
    legacy.require(legacy.sha256(config) == receipt.get("traceConfigSha256"),
                   "Trace configuration changed after build verification")
    return hashes, config.read_text(encoding="utf-8")


@contextmanager
def _capture_owner(local):
    """An OS lock survives concurrent starts and is released if its process exits."""
    local.mkdir(parents=True, exist_ok=True)
    with (local / "capture.lock").open("a+b") as lock:
        lock.seek(0)
        try:
            if os.name == "nt":
                import msvcrt
                msvcrt.locking(lock.fileno(), msvcrt.LK_NBLCK, 1)
            else:
                import fcntl
                fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except OSError as error:
            raise ValueError("Another T-021 capture owner holds the lock") from error
        yield


def _valid_slot_set(results):
    slots = {(row.get("profile"), row.get("repeat")) for row in results}
    runs = {row.get("runId") for row in results}
    return len(results) == len(slots) == len(runs) and slots <= SLOTS and all(
        isinstance(run, str) and RUN_ID.fullmatch(run) for run in runs
    )


def _valid_hashes(hashes):
    return isinstance(hashes, dict) and hashes.keys() == VARIANTS and all(
        isinstance(digest, str) and APK_HASH.fullmatch(digest) for digest in hashes.values()
    )


def load_attempts(local: Path = LOCAL) -> dict:
    """Read the sole ledger offline, keyed by (profile, repeat)."""
    legacy = t020_helpers()
    path = local / LEDGER
    run_entries = {entry.name for entry in local.glob("T021-*")}
    if not path.is_file():
        legacy.require(not run_entries, "Run evidence exists without its shared ledger")
        return {}
    attempts = legacy.read(path)
    legacy.require(isinstance(attempts, list) and all(isinstance(row, dict) for row in attempts)
                   and _valid_slot_set(attempts), "Invalid or duplicated T-021 ledger slots")
    legacy.require(run_entries <= {row["runId"] for row in attempts},
                   "Run evidence is missing from the shared ledger")
    for row in attempts:
        legacy.require(row.get("status") in ATTEMPT_STATES and _valid_hashes(row.get("apk"))
                       and isinstance(row.get("reservedAt"), (int, float)) and math.isfinite(row["reservedAt"])
                       and row.get("placement") == PLACEMENT and row.get("mode") == MODE
                       and isinstance(row.get("hardware"), dict), "Invalid T-021 ledger attempt")
    return {(row["profile"], row["repeat"]): row for row in attempts}


def _require_reported_slots(attempts):
    path = BUILD_RECEIPT.parent / "summary.json"
    if not path.is_file():
        return
    legacy = t020_helpers()
    summary = legacy.read(path)
    runs = summary.get("runs") if isinstance(summary, dict) else None
    legacy.require(isinstance(runs, list) and all(isinstance(row, dict) for row in runs),
                   "Invalid published T-021 summary")
    consumed = [row for row in runs if row.get("runId") is not None]
    legacy.require(_valid_slot_set(consumed) and summary.get("consumedSlots", len(consumed)) == len(consumed),
                   "Invalid published T-021 slots")
    local_slots = {slot: row["runId"] for slot, row in attempts.items()}
    legacy.require(all(local_slots.get((row["profile"], row["repeat"])) == row["runId"] for row in consumed),
                   "The local attempt ledger is missing or disagrees with previously reported slots")


def complete_series(results):
    """Check capture identity and completeness before a report can qualify the series."""
    return (len(results) == len(SLOTS) and _valid_slot_set(results)
            and all(row.get("status") == "captured" and _valid_hashes(row.get("apk"))
                    and row["apk"] == results[0]["apk"] for row in results))


def _save_ledger(local, attempts):
    path = local / LEDGER
    temp = path.with_suffix(".tmp")
    with temp.open("w", encoding="utf-8") as stream:
        json.dump(list(attempts.values()), stream, indent=2)
        stream.write("\n")
        stream.flush()
        os.fsync(stream.fileno())
    temp.replace(path)


def _require_same_build(attempts, hashes):
    t020_helpers().require(all(row["apk"] == hashes for row in attempts.values()),
                          "All T-021 attempts must use the same APK pair and release build")


def _terminal_receipt(folder, reserved):
    """Reconcile a receipt committed immediately before the interrupted ledger update."""
    legacy = t020_helpers()
    try:
        result = legacy.read(folder / "attempt.json")
        if not isinstance(result, dict) or result.get("status") not in ATTEMPT_STATES - {"started"}:
            return None
        if any(result.get(key) != value for key, value in reserved.items() if key != "status"):
            return None
        for name, field in (("replay.pftrace", "traceSha256"), ("fixture.json", "fixtureSha256")):
            path = folder / name
            digest = result.get(field)
            if digest is None and not path.exists() and result["status"] != "captured":
                continue
            if digest != legacy.sha256(path):
                return None
    except (OSError, ValueError):
        return None
    return result


def _recover_interrupted(attempts):
    legacy = t020_helpers()
    for slot, row in attempts.items():
        if row["status"] != "started":
            continue
        folder = LOCAL / row["runId"]
        terminal = _terminal_receipt(folder, row)
        if terminal is not None:
            attempts[slot] = terminal
            _save_ledger(LOCAL, attempts)
            continue
        legacy.require(wall_time() - row["reservedAt"] >= ATTEMPT_LIMIT,
                       "An interrupted owner may still have a recorder inside its remaining capture window")
        row["status"] = "interrupted"
        folder.mkdir(exist_ok=True)
        trace = folder / "replay.pftrace"
        if trace.is_file():
            row["traceSha256"] = legacy.sha256(trace)
        fixture = folder / "fixture.json"
        if fixture.is_file():
            row["fixtureSha256"] = legacy.sha256(fixture)
        legacy.save(folder / "attempt.json", row)
        _save_ledger(LOCAL, attempts)


def _bind_device(profile, studio_visible, hashes):
    legacy = t020_helpers()
    adb, hardware = legacy.bind(profile, studio_visible)
    targets = [line.split()[0] for line in legacy.command([adb[0], "devices"]).stdout.splitlines()[1:]
               if line.strip()]
    legacy.require(targets == [adb[-1]], "Selected emulator must be the sole connected ADB target")
    backend = hardware["backend"].lower()
    legacy.require(not any(word in backend for word in ("swiftshader", "llvmpipe", "softpipe", "software")),
                   "SurfaceFlinger reports a software graphics backend")
    legacy.require(hardware["osBuild"], "Missing emulator OS build identity")
    shell = adb + ["shell"]
    for variant, suffix in (("debug", ""), ("companion", ".test")):
        installed = legacy.command(shell + ["pm", "path", legacy.PACKAGE + suffix]).stdout.strip().splitlines()
        legacy.require(len(installed) == 1 and installed[0].startswith("package:/"),
                       f"Expected one installed {variant} APK")
        installed_path = installed[0].removeprefix("package:")
        digest = legacy.command(shell + ["sha256sum", installed_path]).stdout.split()
        legacy.require(digest and digest[0] == hashes[variant], f"Installed {variant} APK differs from verified build")
    return adb, hardware


def _record_attempt(adb, folder, attempt, config, started):
    legacy = t020_helpers()
    run = attempt["runId"]
    shell = adb + ["shell"]
    remote = f"/data/misc/perfetto-traces/{run}.pftrace"
    package = legacy.PACKAGE
    errors = []
    interrupted = False
    recorder_requested = False

    def command(args, *, limit=15, deadline=ATTEMPT_LIMIT, **kwargs):
        timeout = min(limit, deadline - (monotonic() - started))
        if timeout <= 0:
            raise subprocess.TimeoutExpired(args, deadline)
        return legacy.command(args, timeout=timeout, **kwargs)

    try:
        command(shell + ["am", "force-stop", package], limit=5, deadline=RECORDER_START_LIMIT)
        recorder_requested = True
        # The preserved trace config auto-stops after 225 seconds, even if this host goes away.
        command(shell + ["perfetto", "-c", "-", "--txt", f"--detach={run}", "-o", remote],
                input=config, limit=5, deadline=RECORDER_START_LIMIT)
        command(shell + ["perfetto", f"--is_detached={run}"], deadline=REPLAY_LIMIT)
        runner = f"{package}.test/androidx.test.runner.AndroidJUnitRunner"
        test = f"{package}.feature.classic.ClassicMeshReplayTest#twoMeasuredLaps"
        instrument = ["am", "instrument", "-w", "-r", "-e", "class", test,
                      "-e", "smRendererMode", MODE, "-e", "smRunId", run,
                      "-e", "smMeshPlacement", PLACEMENT, "-e", "smMeshProfile", attempt["profile"], runner]
        result = command(shell + instrument, limit=REPLAY_LIMIT, deadline=REPLAY_LIMIT, check=False)
        (folder / "instrumentation.log").write_text(result.stdout + result.stderr, encoding="utf-8")
        legacy.require(result.returncode == 0 and "OK (1 test)" in result.stdout, "Replay instrumentation failed")
    except KeyboardInterrupt:
        interrupted = True
        errors.append("Capture interrupted")
    except (OSError, ValueError, subprocess.SubprocessError) as error:
        errors.append(str(error))

    if recorder_requested:
        try:
            result = command(shell + ["perfetto", f"--attach={run}", "--stop"], limit=5, check=False)
            legacy.require(result.returncode == 0, "Owned recorder stop failed")
        except (OSError, ValueError, subprocess.SubprocessError) as error:
            errors.append(str(error))
            attempt["cleanupUnconfirmed"] = True
        try:
            result = command(shell + ["run-as", package, "cat", f"files/t021/{run}.json"], limit=3)
            fixture_path = folder / "fixture.json"
            fixture_path.write_text(result.stdout, encoding="utf-8")
            attempt["fixtureSha256"] = legacy.sha256(fixture_path)
            fixture = legacy.read(fixture_path)
            keys = ("runId", "profile", "mode", "placement")
            legacy.require(all(fixture.get(key) == attempt[key] for key in keys)
                           and fixture.get("status") == "passed"
                           and fixture.get("columns") == attempt["hardware"]["columns"] and fixture.get("rows") == 16,
                           "Replay fixture failed or its identity changed")
        except (OSError, ValueError, subprocess.SubprocessError) as error:
            errors.append(str(error))
        path = folder / "replay.pftrace"
        try:
            # Protect the remote cleanup budget even when the trace is slow to transfer.
            command(adb + ["pull", remote, path], limit=ATTEMPT_LIMIT, deadline=ATTEMPT_LIMIT - REMOTE_REMOVE_LIMIT)
            legacy.require(path.stat().st_size > 0, "Empty replay trace")
            if not attempt.get("cleanupUnconfirmed"):
                command(shell + ["rm", remote], limit=REMOTE_REMOVE_LIMIT)
        except (OSError, ValueError, subprocess.SubprocessError) as error:
            errors.append(str(error))

    # Device recording, transfer and cleanup are complete. Hash the local copy
    # under the owner lock without taking time away from the device deadline.
    elapsed = monotonic() - started
    if elapsed >= ATTEMPT_LIMIT:
        errors.append("Capture exceeded the time limit")
    if recorder_requested and path.is_file():
        try:
            attempt["traceSha256"] = legacy.sha256(path)
        except OSError as error:
            errors.append(str(error))
    attempt["elapsedSeconds"] = round(elapsed, 3)
    attempt["status"] = "interrupted" if interrupted else ("failed" if errors else "captured")
    if errors:
        attempt["errorCount"] = len(errors)
        (folder / "error.log").write_text("\n".join(errors) + "\n", encoding="utf-8")
    return interrupted


def capture(profile: str, studio_visible: bool) -> None:
    """Capture each unused slot for the selected Studio-visible emulator once."""
    legacy = t020_helpers()
    legacy.require(profile in PROFILES, "Unknown capture profile")
    with _capture_owner(LOCAL):
        attempts = load_attempts(LOCAL)
        receipts = BUILD_RECEIPT.parent
        legacy.require(not (receipts / "moves.csv").exists() or (receipts / "summary.json").is_file(),
                       "Published moves exist without their summary")
        _require_reported_slots(attempts)
        _recover_interrupted(attempts)
        for repeat in (1, 2):
            slot = (profile, repeat)
            if slot in attempts:
                continue
            for previous in attempts.values():
                if previous.get("cleanupUnconfirmed"):
                    legacy.require(wall_time() - previous["reservedAt"] >= ATTEMPT_LIMIT,
                                   "An owned recorder may still be inside its remaining capture window")
            checked_processor()
            hashes, config = _verified_build()
            _require_same_build(attempts, hashes)
            adb, hardware = _bind_device(profile, studio_visible, hashes)
            identity = dict(serial=adb[-1], **hardware)
            identity["size"] = list(identity["size"])
            legacy.require(all(row["hardware"] == identity for row in attempts.values()
                               if row["profile"] == profile), "Selected emulator or display changed between repeats")
            run = "T021-" + uuid.uuid4().hex[:16]
            legacy.require(not any(run == row["runId"] for row in attempts.values()), "Duplicate capture run identity")
            started = monotonic()
            attempt = dict(runId=run, profile=profile, repeat=repeat, placement=PLACEMENT, mode=MODE,
                           hardware=identity, apk=hashes, status="started", reservedAt=wall_time())
            attempts[slot] = attempt
            _save_ledger(LOCAL, attempts)
            folder = LOCAL / run
            folder.mkdir()
            legacy.save(folder / "attempt.json", attempt)
            interrupted = _record_attempt(adb, folder, attempt, config, started)
            legacy.save(folder / "attempt.json", attempt)
            _save_ledger(LOCAL, attempts)
            print(f"{profile} repeat {repeat}: {attempt['status']}", flush=True)
            if interrupted:
                raise KeyboardInterrupt


REPORT_METRICS = ("incomingStart", "due", "publication", "previousCommitFacts", "commitFacts", "plan", "handoff",
                  "presentation", "total", "commitToDisplay", "incomingCommitInterval", "planToMotion")
MOVE_FIELDS = ("runId", "upid", "session", "head", "x", "y", "direction", "wrapX", "wrapY", "tailX", "tailY",
               "appToken", "displayToken", "phase", "slowByCommitInterval", "slowByPlanToMotion", "slow",
               "slowFlagAmbiguous", "exclusionReasons")
BOUNDS_FIELDS = tuple(f"{metric}BoundsNs" for metric in (*REPORT_METRICS, *STAGES))
REPORT_MARKERS = ("SM.t021.clock-start", "SM.t021.start", "SM.t021.end", "SM.t021.clock-end",
                  "SM.move.facts", "SM.plan.facts", "SM.classic.pause", "SM.swipe", "SM.swipe.out")


def _report_build():
    legacy = t020_helpers()
    build = legacy.read(BUILD_RECEIPT)
    digest = legacy.sha256(HISTORICAL / "trace.pbtxt")
    legacy.require(build.get("status") == "passed" and _valid_hashes(build.get("apk"))
                   and build.get("traceConfigSha256") == digest, "Report build or trace configuration is unverified")
    return dict(apk=build["apk"], traceConfigSha256=digest, processorSha256=legacy.PINNED_PROCESSOR)


def _connected_receipt(profile, hashes):
    legacy = t020_helpers()
    _, api, size, _ = legacy.PROFILES[profile]
    name = f"{profile}-connected.json"
    receipt = legacy.read(BUILD_RECEIPT.parent / name)
    pair = {key: hashes[key] for key in ("debug", "companion")}
    legacy.require(receipt.get("apk") == pair and receipt.get("profile") == profile and receipt.get("api") == api
                   and receipt.get("nativeResolution") == "x".join(map(str, size))
                   and receipt.get("soleTarget") is True and receipt.get("studioVisible") is True,
                   f"Unbound {profile} connected receipt")
    return dict(receipt=name, tests=receipt["tests"], passed=receipt["passed"], errors=receipt["errors"],
                failures=len(receipt["failures"]), optInSkipped=len(receipt["optInSkipped"]),
                gradleExit=receipt["gradleExit"])


def _report_device(attempt):
    legacy = t020_helpers()
    profile, hardware = attempt["profile"], attempt["hardware"]
    avd, api, size, columns = legacy.PROFILES[profile]
    identity = (hardware.get("avd"), hardware.get("api"), hardware.get("size"), hardware.get("columns"))
    serial, os_build, backend = (hardware.get(field) for field in ("serial", "osBuild", "backend"))
    rate, period = hardware.get("refresh"), hardware.get("refreshNs")
    legacy.require(identity == (avd, api, list(size), columns) and hardware.get("studioVisible") is True
                   and isinstance(serial, str) and re.fullmatch(r"emulator-\d+", serial)
                   and isinstance(os_build, str) and bool(os_build)
                   and isinstance(backend, str) and backend.startswith("GLES:")
                   and not any(word in backend.lower() for word in ("swiftshader", "llvmpipe", "softpipe", "software"))
                   and type(rate) in (int, float) and abs(rate - 60) < .1
                   and type(period) is int and abs(period - 1e9 / rate) <= 100_000,
                   f"Unverified report device or refresh for {profile} repeat {attempt['repeat']}")
    return dict(avd=avd, api=api, nativeResolution=list(size), columns=columns, rows=16,
                refreshHz=rate, refreshNs=period, studioVisible=True,
                graphics="Android Emulator OpenGL ES Translator" if "OpenGL ES Translator" in backend
                else "GLES without a known software backend")


def _report_input(attempt):
    legacy = t020_helpers()
    folder = LOCAL / attempt["runId"]
    legacy.require(legacy.read(folder / "attempt.json") == attempt, "Run receipt differs from the attempt ledger")
    for file, key in (("replay.pftrace", "traceSha256"), ("fixture.json", "fixtureSha256")):
        digest, path = attempt.get(key), folder / file
        if digest is None and not path.exists() and attempt["status"] != "captured":
            continue
        legacy.require(isinstance(digest, str) and APK_HASH.fullmatch(digest) and path.is_file()
                       and legacy.sha256(path) == digest, f"{attempt['runId']}: {file} hash missing or changed")
    if attempt["status"] != "captured":
        return None
    fixture = legacy.read(folder / "fixture.json")
    legacy.require(all(fixture.get(key) == attempt[key] for key in ("runId", "profile", "mode", "placement"))
                   and fixture.get("status") == "passed" and 0 < attempt["elapsedSeconds"] < ATTEMPT_LIMIT,
                   "Unbound or invalid captured replay receipt")
    return folder, fixture


def _bounds_summary(values):
    limits = [sorted(value[endpoint] for value in values) for endpoint in (0, 1)]

    def nearest_rank(part):
        return [ordered[math.ceil(part * len(values)) - 1] for ordered in limits] if values else None

    return dict(count=len(values), exact=sum(lower == upper for lower, upper in values),
                medianBoundsNs=nearest_rank(.5), p95BoundsNs=nearest_rank(.95), worstBoundsNs=nearest_rank(1))


def _public_pose(pose):
    if pose is None:
        return None
    fields = _fields(pose)
    return {key: _integer(fields, key) for key in ("s", "h", "n", "t", "e", "c")} | {
        "d": fields["d"] if fields.get("d") in ("UP", "DOWN", "LEFT", "RIGHT") else None,
    }


def _report_run(profile, repeat, attempt, source, processor):
    result = dict(profile=profile, repeat=repeat, status=attempt["status"] if attempt else "unreserved")
    if attempt:
        result.update({field: attempt[field] for field in ("runId", "elapsedSeconds", "fixtureSha256", "traceSha256")
                       if field in attempt})

    if source is None:
        reason = "no reserved capture" if attempt is None else f"capture ended with status {attempt['status']}"
        result.update(coverageErrors=[reason], markerCounts={})
        observations = [dict(runId=result.get("runId"), complete=False, slow=None, slowFlagAmbiguous=True, dominant=None,
                             exclusionReasons=["no usable replay observation"]) for _ in range(MEASURED_MOVES)]
        result["classification"] = classify_repeat(observations)
    else:
        folder, fixture = source
        trace = folder / "replay.pftrace"
        events = query(processor, trace, "events.sql", folder / "events.csv")
        frames = query(processor, trace, "frames.sql", folder / "frames.csv")
        analyzed = analyze_evidence(attempt, fixture, events, frames)
        observations = analyzed.pop("rows")
        result.update(analyzed)
        by_event = Counter(row["name"].split()[0] for row in events)
        result["markerCounts"] = {name: by_event[name] for name in REPORT_MARKERS}
        for name, column in (("SM.board.pose", "pose_id"), ("SM.renderer.identity", "identity_id"),
                             ("SM.mesh", "work_id")):
            result["markerCounts"][name] = len({row[column] for row in frames if row.get(column) is not None})
        refresh = result["refreshNs"]
        result.update(slowCommitIntervalAboveNs=TICK_NS + refresh + ROUNDING_NS,
                      slowPlanToMotionAboveNs=2 * refresh + ROUNDING_NS)

    rows = []
    for transition, observed in enumerate(observations, 1):
        eligible = observed["complete"] and not result["coverageErrors"]
        stages = dict(zip(STAGES, observed.get("stageBoundsNs", ())))
        rows.append(dict(profile=profile, repeat=repeat, courseTransition=transition,
                         **{key: observed.get(key) for key in MOVE_FIELDS},
                         boardPose=_public_pose(observed.get("pose")),
                         **{f"{metric}BoundsNs": observed.get(f"{metric}BoundsNs") for metric in REPORT_METRICS},
                         **{f"{stage}BoundsNs": stages.get(stage) for stage in STAGES},
                         timingComplete=observed["complete"], attributionEligible=eligible,
                         observedDominantStage=observed["dominant"], attributionWinner=observed["dominant"] if eligible else None,
                         coverageErrors=result["coverageErrors"]))
    result["measuredRows"] = sum(row["timingComplete"] for row in rows)
    result["attributionEligibleRows"] = sum(row["attributionEligible"] for row in rows)
    result["stageBounds"] = {metric: _bounds_summary(
        [row[f"{metric}BoundsNs"] for row in rows if row[f"{metric}BoundsNs"] is not None]
    ) for metric in (*STAGES, "total", "commitToDisplay")}
    result["definitelySlowTransitions"] = [row["courseTransition"] for row in rows if row["slow"] is True]
    result["indeterminateSlowTransitions"] = [row["courseTransition"] for row in rows if row["slow"] is None]
    return result, rows


def _publish_report(summary, rows):
    folder = BUILD_RECEIPT.parent
    with TemporaryDirectory(dir=folder) as temp:
        staged = Path(temp)
        t020_helpers().save(staged / "summary.json", summary)
        with (staged / "moves.csv").open("w", newline="", encoding="utf-8") as stream:
            writer = csv.DictWriter(stream, fieldnames=list(rows[0]), lineterminator="\n")
            writer.writeheader()
            writer.writerows({key: json.dumps(value, separators=(",", ":")) if isinstance(value, (list, dict))
                              else value for key, value in row.items()} for row in rows)
        moves = folder / "moves.csv"
        previous_moves = staged / "previous-moves.csv"
        had_moves = moves.exists()
        if had_moves:
            copyfile(moves, previous_moves)
        (staged / moves.name).replace(moves)
        try:
            (staged / "summary.json").replace(folder / "summary.json")
        except OSError as publish_error:
            try:
                if had_moves:
                    previous_moves.replace(moves)
                else:
                    moves.unlink(missing_ok=True)
            except OSError as rollback_error:
                publish_error.add_note(f"Could not roll back {moves.name}: {rollback_error}")
            raise


def report():
    """Regenerate public receipts from private captures, with no device access."""
    legacy = t020_helpers()
    legacy.require((LOCAL / LEDGER).is_file(), "Missing local attempt ledger")
    with _capture_owner(LOCAL):
        attempts = load_attempts(LOCAL)
        legacy.require(attempts and not any(row["status"] == "started" for row in attempts.values()),
                       "The local attempt ledger is empty or contains an unfinished capture")
        _require_reported_slots(attempts)
        build = _report_build()
        _require_same_build(attempts, build["apk"])
        profiles = {}
        for profile in PROFILES:
            selected = [row for row in attempts.values() if row["profile"] == profile]
            profiles[profile] = dict(connected=_connected_receipt(profile, build["apk"]))
            if selected:
                legacy.require(all(row["hardware"] == selected[0]["hardware"] for row in selected),
                               f"Mismatched private device identity across {profile} repeats")
                profiles[profile]["device"] = _report_device(selected[0])
        inputs = {slot: _report_input(attempt) for slot, attempt in attempts.items()}
        processor = checked_processor()
        results, rows = [], []
        for profile, repeat in sorted(SLOTS):
            result, moves = _report_run(profile, repeat, attempts.get((profile, repeat)), inputs.get((profile, repeat)),
                                        processor)
            results.append(result)
            rows.extend(moves)
        for profile in PROFILES:
            profiles[profile]["conclusion"] = classify_profile(
                [result["classification"] for result in results if result["profile"] == profile]
            )
        common = classify_profiles({profile: data["conclusion"] for profile, data in profiles.items()})
        summary = dict(**build, mode=MODE, placement=PLACEMENT, expectedRows=len(SLOTS) * MEASURED_MOVES,
                       attributionEligibleRows=sum(row["attributionEligible"] for row in rows),
                       consumedSlots=len(attempts), slotLimit=len(SLOTS),
                       completeCaptureSeries=complete_series(list(attempts.values())),
                       runs=results, profiles=profiles, commonConclusion=common)
        _publish_report(summary, rows)
    print(f"{summary['attributionEligibleRows']}/{len(rows)} transitions eligible for attribution. "
          f"Common conclusion: {common['status']}.")
    return summary


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    action = parser.add_mutually_exclusive_group(required=True)
    action.add_argument("--preflight", action="store_true")
    action.add_argument("--verify-build", action="store_true")
    action.add_argument("--capture", action="store_true")
    action.add_argument("--report", action="store_true")
    parser.add_argument("--profile", choices=PROFILES)
    parser.add_argument("--studio-visible", action="store_true")
    args = parser.parse_args()
    if args.capture:
        if args.profile is None:
            parser.error("--capture requires --profile")
        capture(args.profile, args.studio_visible)
    elif args.verify_build:
        print(json.dumps(verify_build(), indent=2))
    elif args.report:
        report()
    else:
        receipt = preflight()
        for profile, result in receipt["profiles"].items():
            print(f"{profile}: {result['boundedHandoffs']}/{result['matchedPositiveFrames']} "
                  f"matched positive-progress frames have a bounded post")


if __name__ == "__main__":
    main()
