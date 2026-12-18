"""Capture a registered T-018 replay or ordinary run using Android's Perfetto service."""

from datetime import datetime, timezone
import hashlib
import json
from pathlib import Path
import re
import subprocess
import time

from inspect_release import checked_identity
from verify_run import PLACEMENTS, SAMSUNG, TARGETS, VIVO, check_replay, require


HERE = Path(__file__).resolve().parent
PACKAGE = "com.acp.snakemath"
RUNNER = f"{PACKAGE}.test/androidx.test.runner.AndroidJUnitRunner"
FIXTURE = f"{PACKAGE}.feature.classic.ClassicRendererTraceTest#productionRendererTraceFixture"
RUN_ID = re.compile(r"[A-Za-z0-9_-]{1,32}")
CHUNK_SECONDS = 7
PROBE_ROUTES = ("inside", "wrap_xy")
PROBE_SECONDS = 40
PROBE_ROLE = "import-probe"


def import_probe_row(run_id, slot):
    require(type(slot) is int and 1 <= slot <= len(PROBE_ROUTES)
            and re.fullmatch(rf"T019-[a-f0-9]{{12}}-{slot}", run_id), "Invalid Vivo import-probe run ID or slot")
    return dict(serial=VIVO.alias, visit=1, role=PROBE_ROLE, capturePass=1, slot=slot, runId=run_id,
                mode="reference", scenario="replay", seconds=PROBE_SECONDS, chunkSeconds=CHUNK_SECONDS,
                replayRoute=PROBE_ROUTES[slot - 1])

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


def fixture_passed(log):
    statuses = re.findall(r"test=(\w+)\nINSTRUMENTATION_STATUS_CODE: (-?\d+)", log)
    return (statuses == [("productionRendererTraceFixture", "1"), ("productionRendererTraceFixture", "0")]
            and "OK (1 test)" in log and log.strip().endswith("INSTRUMENTATION_CODE: -1"))


def sixty_hz(modes):
    rates = [float(rate) for line in modes for rate in re.findall(r'vsyncRate=(\d+(?:\.\d+)?),', line)]
    return len(rates) == 1 and abs(rates[0] - 60) < 0.001


def capture(serial, run_id, mode, scenario, seconds, *, replay_route="inside", visit=1,
            role="qualification", capture_pass=None, slot=None, cutoff=None, event=print,
            prepare_ordinary=None, target=SAMSUNG):
    chunk_seconds = CHUNK_SECONDS
    emulator = re.fullmatch(r"emulator-\d+", serial)
    if not RUN_ID.fullmatch(run_id) or mode != "reference" or visit != 1:
        raise ValueError("Invalid reference capture")
    if scenario == "replay" and replay_route not in PLACEMENTS:
        raise ValueError("Invalid matched placement")
    if role == PROBE_ROLE or run_id.startswith("T019-"):
        expected = import_probe_row(run_id, slot)
        observed = dict(serial=target.alias, visit=visit, role=role, capturePass=capture_pass, slot=slot,
                        runId=run_id, mode=mode, scenario=scenario, seconds=seconds,
                        chunkSeconds=chunk_seconds, replayRoute=replay_route)
        require(target == VIVO and not emulator and cutoff is not None and expected == observed,
                "Physical import probe requires the registered Vivo role and slot")
    elif role == "qualification":
        if not emulator or scenario not in ("replay", "ordinary"):
            raise ValueError("Qualification uses the emulator")
    elif (role != "diagnosis" or emulator or scenario != "replay" or seconds != 80
          or capture_pass not in (1, 2) or type(slot) is not int or cutoff is None
          or target not in TARGETS.values()):
        raise ValueError("Physical capture requires the registered budgeted writer")
    if prepare_ordinary is not None and (not emulator or scenario != "ordinary"):
        raise ValueError("Prepared ordinary input requires the emulator")
    pair = checked_identity(visit)["variants"]
    app_hash = pair["debug"]["sha256"]
    companion_hash = pair["companion"]["sha256"]
    output = HERE / "local" / run_id
    output.mkdir(parents=True, exist_ok=False)
    started = time.monotonic()
    deadline = started + seconds + 150
    if cutoff is not None:
        deadline = min(deadline, cutoff)
    adb = ["adb", "-s", serial]
    serial_key = hashlib.sha256(serial.encode()).hexdigest()[:16]
    lock = HERE / "local" / f"writer-{serial_key}.lock"
    fixture_path = f"files/t014/{run_id}"
    attempt = dict(serial=serial if emulator else target.alias,
                   visit=visit, role=role, capturePass=capture_pass, slot=slot, runId=run_id, mode=mode, scenario=scenario, seconds=seconds,
                   chunkSeconds=chunk_seconds,
                   startedUtc=datetime.now(timezone.utc).isoformat(), status="setup", chunks=[])
    if scenario == "replay":
        attempt["replayRoute"] = replay_route
    fixture = None
    locked = False
    recorder = None

    def command(*args, limit=12, check=True, stdin=None):
        event("adb", *args[:3])
        remaining = deadline - time.monotonic() - 1
        if remaining <= 0:
            raise TimeoutError("Command would exceed capture deadline")
        timeout = min(limit, remaining)
        return subprocess.run(adb + list(args), input=stdin, capture_output=True, text=True,
                              timeout=timeout, check=check)

    def receipt(kind):
        result = command("shell", "run-as", PACKAGE, "cat", f"{fixture_path}.{kind}.json", check=False)
        if result.returncode:
            return None
        data = json.loads(result.stdout)
        save(output / f"{kind}.json", data)
        return data

    def installed_hash(package):
        paths = command("shell", "pm", "path", package).stdout.splitlines()
        bases = [line.removeprefix("package:") for line in paths if line.endswith("/base.apk")]
        if len(bases) != 1 or len(paths) != 1:
            raise ValueError(f"Expected one installed base APK for {package}")
        digest = command("shell", "sha256sum", bases[0]).stdout.split()[0]
        if not re.fullmatch(r"[a-f0-9]{64}", digest):
            raise ValueError(f"Invalid installed hash for {package}")
        return digest

    def start_chunk(duration):
        index = len(attempt["chunks"]) + 1
        transfer_reserve = max(6, 2 + index * 1.4)
        if time.monotonic() + duration + transfer_reserve > deadline:
            raise RuntimeError("Insufficient capture time left before the deadline")
        remote = f"/data/misc/perfetto-traces/snakemath-t018-{run_id}-{index:02}.pftrace"
        if command("shell", "test", "-e", remote, check=False).returncode == 0:
            raise RuntimeError(f"Existing trace path: {remote}")
        folder = output / f"chunk-{index:02}"
        folder.mkdir()
        config = (HERE.parent / "T-015/vivo-trace.pbtxt").read_text(encoding="utf-8")
        config = re.sub(r"(?m)^duration_ms: \d+$", f"duration_ms: {duration * 1000}", config)
        (folder / "config.pbtxt").write_text(config, encoding="utf-8")
        requested = time.monotonic() - started
        if role == PROBE_ROLE:
            attempt["recorderLaunchPending"] = True
            save(output / "attempt.json", attempt)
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
        attempt.pop("recorderLaunchPending", None)
        save(output / "attempt.json", attempt)
        return chunk

    def trace_duration(remaining):
        if remaining > chunk_seconds:
            return chunk_seconds
        padding = 4
        # The default allows the qualification trace to settle past the active window.
        # A shorter limit selected for device health also applies to the final file.
        return min(remaining + padding, chunk_seconds)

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
        manifest = {key: value for key, value in attempt.items()
                    if key not in ("status", "chunks")}
        manifest.update(appSha256=app_hash, companionSha256=companion_hash)
        manifest_path = output / "manifest.json"
        with manifest_path.open("x", encoding="utf-8") as stream:
            json.dump(manifest, stream, indent=2)
        attempt["manifestSha256"] = sha256(manifest_path)
        save(output / "attempt.json", attempt)
        lock.mkdir()
        locked = True
        state = command("get-state").stdout.strip()
        if state != "device":
            raise RuntimeError(f"ADB state is {state}")
        attempt["installed"] = dict(app=installed_hash(PACKAGE), companion=installed_hash(f"{PACKAGE}.test"))
        if attempt["installed"] != dict(app=manifest["appSha256"], companion=manifest["companionSha256"]):
            raise ValueError("Installed APKs differ from the registered pair")
        display = command("shell", "dumpsys", "display").stdout
        modes = [line.strip() for line in display.splitlines() if "mActiveSfDisplayMode=" in line]
        context = dict(model=command("shell", "getprop", "ro.product.model").stdout.strip(),
                       api=command("shell", "getprop", "ro.build.version.sdk").stdout.strip(),
                       modes=modes, battery=command("shell", "dumpsys", "battery").stdout,
                       power=command("shell", "dumpsys", "power").stdout,
                       thermal=command("shell", "dumpsys", "thermalservice").stdout)
        save(output / "device-context.json", context)
        if role != "qualification" and (context["model"] != target.model or not sixty_hz(modes)):
            raise ValueError("Physical capture has the wrong model or active refresh rate")
        if role == PROBE_ROLE:
            require(VIVO.is_awake(context["power"]), "The Vivo must be awake before capture")
        save(output / "attempt.json", attempt)
        if scenario == "replay":
            existing = command("shell", "run-as", PACKAGE, "test", "-e", f"{fixture_path}.claim", check=False)
            if existing.returncode == 0:
                raise RuntimeError("Fixture run ID was already claimed on the device")
            route_args = ["-e", "smReplayRoute", replay_route] if replay_route != "straight_down" else []
            if time.monotonic() + seconds + 20 >= deadline:
                raise TimeoutError("Fixture would exceed deadline")
            with (output / "instrument.log").open("w", encoding="utf-8") as log:
                fixture = subprocess.Popen(adb + ["shell", "am", "instrument", "-w", "-r", "-e", "class",
                    FIXTURE, "-e", "smRendererMode", mode, "-e", "smRunId", run_id,
                    "-e", "smRunSeconds", str(seconds), *route_args, RUNNER], stdout=log, stderr=subprocess.STDOUT)
            # Slow emulator cold starts can exceed 25 s before the timed fixture is armed.
            ready_by = time.monotonic() + (50 if serial.startswith("emulator-") else 25)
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
            launch = command("shell", "am", "start", "-n", f"{PACKAGE}/.app.MainActivity",
                             "--es", "smRendererMode", mode, "--es", "smRunId", run_id, limit=40)
            (output / "launch.log").write_text(launch.stdout + launch.stderr, encoding="utf-8")
            if not launch.stdout.startswith("Starting: Intent") or "Error" in launch.stdout + launch.stderr:
                raise RuntimeError("Android rejected the ordinary launch request")
            if prepare_ordinary is not None:
                prepare_ordinary()
        remaining = seconds
        recorder = start_chunk(trace_duration(remaining))
        if scenario == "replay":
            command("shell", "run-as", PACKAGE, "touch", f"{fixture_path}.start")
        play_start = time.monotonic()
        event("started", run_id)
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
            log_text = (output / "instrument.log").read_text(encoding="utf8")
            if (fixture.returncode or result.get("status") != "passed" or
                    not fixture_passed(log_text)):
                raise RuntimeError("Fixture reported failure")
            check_replay(attempt, result)
        attempt["status"] = "captured"
    except (OSError, ValueError, RuntimeError, subprocess.SubprocessError) as error:
        attempt.update(status="failed", error=str(error))
        if isinstance(error, subprocess.CalledProcessError) and error.stderr:
            attempt["commandStderr"] = error.stderr.strip()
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
                    command("shell", "am", "force-stop", PACKAGE, check=False)
                    fixture.wait(timeout=max(0, min(8, deadline - time.monotonic())))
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
                pull = command("pull", chunk["remote"], str(trace), limit=12, check=False)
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
        receipts = HERE / "receipts" / run_id
        receipts.mkdir(parents=True, exist_ok=False)
        for name in ("manifest.json", "attempt.json", "ready.json", "result.json", "device-context.json",
                     "instrument.log", "launch.log"):
            path = output / name
            if path.is_file():
                data = path.read_bytes()
                if not emulator:
                    data = data.replace(serial.encode(), target.alias.encode())
                (receipts / name).write_bytes(data)
    event("finished", run_id, attempt["status"])
    return attempt["status"] == "captured"
