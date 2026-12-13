"""Capture a single T-014 replay or ordinary run using Android's Perfetto service."""

import argparse
from datetime import datetime, timezone
import hashlib
import json
from pathlib import Path
import re
import subprocess
import time


HERE = Path(__file__).resolve().parent
PACKAGE = "com.acp.snakemath"
RUNNER = f"{PACKAGE}.test/androidx.test.runner.AndroidJUnitRunner"
FIXTURE = f"{PACKAGE}.feature.classic.ClassicRendererTraceTest#productionRendererTraceFixture"
MODES = ("reference", "flat_clipped", "flat_unclipped", "shaded_unclipped",
         "flat_unclipped_no_head", "retained_board")
RUN_ID = re.compile(r"[A-Za-z0-9_-]{1,32}")
CHUNK_SECONDS = 60
REPLAY_LENGTHS = {"straight_down": 11, "two_axis_wrap": 32}


def save(path, payload):
    temp = path.with_suffix(".tmp")
    temp.write_text(json.dumps(payload, indent=2) + "\n", encoding="utf-8")
    temp.replace(path)


def sha256(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def check_identity(receipt, run_id, mode):
    if (receipt.get("runId"), receipt.get("mode")) != (run_id, mode):
        raise ValueError("Fixture receipt has the wrong run or mode")


def capture(serial, run_id, mode, scenario, seconds, chunk_seconds=CHUNK_SECONDS, replay_route="straight_down"):
    output = HERE / "local" / run_id
    output.mkdir(parents=True, exist_ok=False)
    started = time.monotonic()
    deadline = started + seconds + 150
    adb = ["adb", "-s", serial]
    serial_key = hashlib.sha256(serial.encode()).hexdigest()[:16]
    lock = HERE / "local" / f"writer-{serial_key}.lock"
    fixture_path = f"files/t014/{run_id}"
    attempt = dict(serial=serial, runId=run_id, mode=mode, scenario=scenario, seconds=seconds,
                   chunkSeconds=chunk_seconds,
                   startedUtc=datetime.now(timezone.utc).isoformat(), status="setup", chunks=[])
    if scenario == "replay":
        attempt["replayRoute"] = replay_route
    fixture = None
    locked = False
    recorder = None

    def command(*args, limit=12, check=True, stdin=None):
        timeout = min(limit, max(.1, deadline - time.monotonic()))
        return subprocess.run(adb + list(args), input=stdin, capture_output=True, text=True,
                              timeout=timeout, check=check)

    def receipt(kind):
        result = command("shell", "run-as", PACKAGE, "cat", f"{fixture_path}.{kind}.json", check=False)
        if result.returncode:
            return None
        data = json.loads(result.stdout)
        save(output / f"{kind}.json", data)
        return data

    def start_chunk(duration):
        index = len(attempt["chunks"]) + 1
        remote = f"/data/misc/perfetto-traces/snakemath-t014-{run_id}-{index:02}.pftrace"
        if command("shell", "test", "-e", remote, check=False).returncode == 0:
            raise RuntimeError(f"Existing trace path: {remote}")
        folder = output / f"chunk-{index:02}"
        folder.mkdir()
        config = (HERE / "vivo-trace.pbtxt").read_text(encoding="utf-8")
        config = re.sub(r"(?m)^duration_ms: \d+$", f"duration_ms: {duration * 1000}", config)
        (folder / "config.pbtxt").write_text(config, encoding="utf-8")
        requested = time.monotonic() - started
        result = command("shell", "perfetto", "--background-wait", "--txt", "-c", "-", "-o", remote,
                         stdin=config, limit=35, check=False)
        (folder / "perfetto.log").write_text(result.stdout + result.stderr, encoding="utf-8")
        result.check_returncode()
        pid = result.stdout.strip()
        if not pid.isdecimal():
            raise RuntimeError("Perfetto did not return a recorder PID")
        chunk = dict(directory=folder.name, remote=remote, recorderPid=int(pid), durationSeconds=duration,
                     requestedSeconds=round(requested, 3),
                     acknowledgedSeconds=round(time.monotonic() - started, 3))
        attempt["chunks"].append(chunk)
        save(output / "attempt.json", attempt)
        return chunk

    def trace_duration(remaining):
        if remaining > chunk_seconds:
            return chunk_seconds
        padding = 4
        # The default allows the qualification trace to settle past the active window.
        # A shorter limit selected for device health also applies to the final file.
        return min(remaining + padding, chunk_seconds + (padding if chunk_seconds == CHUNK_SECONDS else 0))

    def close_chunk(chunk):
        # The recorder owns the configured duration. Wait for it to exit before starting another.
        expected_end = started + chunk["requestedSeconds"] + chunk["durationSeconds"]
        end_by = started + chunk["acknowledgedSeconds"] + chunk["durationSeconds"] + 8
        time.sleep(max(0, expected_end - .5 - time.monotonic()))
        while time.monotonic() < end_by:
            # Shell can list the Perfetto process on Android even when SELinux denies signaling it.
            processes = command("shell", "ps", "-A", "-o", "PID,NAME").stdout.splitlines()
            if not processes or processes[0].split() != ["PID", "NAME"]:
                raise RuntimeError("Cannot verify the Perfetto recorder from the device process table")
            if [str(chunk["recorderPid"]), "perfetto"] not in [line.split() for line in processes[1:]]:
                chunk["closedSeconds"] = round(time.monotonic() - started, 3)
                if chunk["closedSeconds"] < chunk["requestedSeconds"] + chunk["durationSeconds"] - 2:
                    raise RuntimeError("Perfetto recorder closed before the intended trace duration")
                return
            time.sleep(.25)
        raise RuntimeError("Perfetto recorder did not close within its configured duration")

    save(output / "attempt.json", attempt)
    try:
        lock.mkdir()
        locked = True
        state = command("get-state").stdout.strip()
        if state != "device":
            raise RuntimeError(f"ADB state is {state}")
        if scenario == "replay":
            existing = command("shell", "run-as", PACKAGE, "test", "-e", f"{fixture_path}.claim", check=False)
            if existing.returncode == 0:
                raise RuntimeError("Fixture run ID was already claimed on the device")
            route_args = ["-e", "smReplayRoute", replay_route] if replay_route != "straight_down" else []
            with (output / "instrument.log").open("w", encoding="utf-8") as log:
                fixture = subprocess.Popen(adb + ["shell", "am", "instrument", "-w", "-r", "-e", "class",
                    FIXTURE, "-e", "smRendererMode", mode, "-e", "smRunId", run_id,
                    "-e", "smRunSeconds", str(seconds), *route_args, RUNNER], stdout=log, stderr=subprocess.STDOUT)
            ready_by = time.monotonic() + 25
            while time.monotonic() < ready_by and fixture.poll() is None:
                ready = receipt("ready")
                if ready:
                    check_identity(ready, run_id, mode)
                    if ready.get("replayRoute", "straight_down") != replay_route:
                        raise ValueError("Fixture readiness has the wrong replay route")
                    break
                time.sleep(.25)
            else:
                raise RuntimeError("Fixture did not report readiness")
        else:
            command("shell", "am", "force-stop", PACKAGE)
        remaining = seconds
        recorder = start_chunk(trace_duration(remaining))
        if scenario == "replay":
            command("shell", "run-as", PACKAGE, "touch", f"{fixture_path}.start")
        else:
            launch = command("shell", "am", "start", "-W", "-n", f"{PACKAGE}/.app.MainActivity",
                             "--es", "smRendererMode", mode, "--es", "smRunId", run_id)
            (output / "launch.log").write_text(launch.stdout + launch.stderr, encoding="utf-8")
            if "Status: ok" not in launch.stdout:
                raise RuntimeError("Cold launch did not report readiness")
        play_start = time.monotonic()
        attempt["gateSeconds"] = round(play_start - started, 3)
        while True:
            close_chunk(recorder)
            recorder = None
            remaining = int(seconds + 1 - (time.monotonic() - play_start))
            if remaining <= 0 or (fixture is not None and fixture.poll() is not None):
                break
            recorder = start_chunk(trace_duration(remaining))
        if fixture is not None:
            fixture.wait(timeout=max(1, min(25, deadline - time.monotonic())))
            result = receipt("result")
            if result is None:
                raise RuntimeError("Missing final fixture receipt")
            check_identity(result, run_id, mode)
            if result.get("replayRoute", "straight_down") != replay_route:
                raise ValueError("Fixture result has the wrong replay route")
            if fixture.returncode or result.get("status") != "passed":
                raise RuntimeError("Fixture reported failure")
        attempt["status"] = "captured"
    except (OSError, ValueError, RuntimeError, subprocess.SubprocessError) as error:
        attempt.update(status="failed", error=str(error))
    except KeyboardInterrupt:
        attempt.update(status="interrupted", error="Capture interrupted on the host")
    finally:
        if recorder is not None and "closedSeconds" not in recorder:
            try:
                close_chunk(recorder)
            except (OSError, RuntimeError, subprocess.SubprocessError) as error:
                attempt.update(status="failed", recorderCloseError=str(error))
        if fixture is not None:
            try:
                if fixture.poll() is None:
                    fixture.wait(timeout=max(1, min(48, deadline - time.monotonic())))
                if not (output / "result.json").exists() and receipt("result") is None:
                    attempt["resultReceiptError"] = "Missing final fixture receipt"
            except (OSError, ValueError, subprocess.SubprocessError) as error:
                attempt["resultReceiptError"] = str(error)
                if fixture.poll() is None:
                    try:
                        fixture.kill()
                        fixture.wait(timeout=5)
                    except (OSError, subprocess.SubprocessError) as close_error:
                        attempt["fixtureCloseError"] = str(close_error)
        for chunk in attempt["chunks"]:
            folder = output / chunk["directory"]
            trace = folder / "capture.pftrace"
            try:
                if "closedSeconds" not in chunk:
                    raise RuntimeError("Trace file may still be open")
                pull = command("pull", chunk["remote"], str(trace), limit=45, check=False)
                (folder / "pull.log").write_text(pull.stdout + pull.stderr, encoding="utf-8")
                pull.check_returncode()
                chunk.update(bytes=trace.stat().st_size, sha256=sha256(trace))
                if not chunk["bytes"]:
                    raise RuntimeError("Recorder produced an empty trace")
            except (OSError, RuntimeError, subprocess.SubprocessError) as error:
                chunk["pullError"] = str(error)
                attempt["status"] = "failed"
        if locked:
            try:
                lock.rmdir()
            except OSError as error:
                attempt.update(status="failed", lockCloseError=str(error))
        attempt["elapsedSeconds"] = round(time.monotonic() - started, 3)
        save(output / "attempt.json", attempt)
    print(json.dumps(attempt, indent=2))
    return attempt["status"] == "captured"


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("serial")
    parser.add_argument("run_id")
    parser.add_argument("mode", choices=MODES)
    parser.add_argument("scenario", choices=("replay", "ordinary"))
    parser.add_argument("seconds", type=int)
    parser.add_argument("--chunk-seconds", type=int, default=CHUNK_SECONDS)
    parser.add_argument("--replay-route", choices=REPLAY_LENGTHS, default="straight_down")
    args = parser.parse_args()
    if not RUN_ID.fullmatch(args.run_id) or not re.fullmatch(r"[\w.:-]+", args.serial):
        parser.error("Invalid run ID or serial")
    if not 8 <= args.seconds <= 600:
        parser.error("Use 8 to 600 seconds")
    if not 5 <= args.chunk_seconds <= 60:
        parser.error("Use 5 to 60 seconds per chunk")
    if args.scenario == "ordinary" and args.replay_route != "straight_down":
        parser.error("The replay route is available only for fixture runs")
    raise SystemExit(0 if capture(**vars(args)) else 1)
