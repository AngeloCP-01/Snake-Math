"""Collect one T-012 replay attempt from a prepared, unlocked phone."""

import argparse
from datetime import datetime, timezone
import json
from pathlib import Path
import re
import subprocess
import time


PACKAGE = "com.acp.snakemath"
RUNNER = PACKAGE + ".test/androidx.test.runner.AndroidJUnitRunner"
FIXTURE = PACKAGE + ".feature.classic.ClassicEdgeTraceTest#productionEdgeTraceFixture"
CASES = ("interior_straight", "interior_turn", "straight_wrap", "turn_at_wrap")
HERE = Path(__file__).resolve().parent


def capture(serial, case, run_id):
    output = HERE / "local" / run_id
    output.mkdir(parents=True, exist_ok=False)
    started = time.monotonic()
    deadline = started + 180
    adb = ["adb", "-s", serial]
    trace_path = f"/data/misc/perfetto-traces/snakemath-t012-{run_id}.pftrace"
    fixture_path = f"files/t012/{run_id}"
    attempt = {
        "serial": serial,
        "case": case,
        "runId": run_id,
        "startedUtc": datetime.now(timezone.utc).isoformat(),
        "status": "setup",
    }
    attempt_path = output / "attempt.json"

    def remaining(limit):
        return max(0.01, min(limit, deadline - time.monotonic()))

    def command(*args, limit=10, check=True, input_text=None):
        return subprocess.run(adb + list(args), input=input_text, text=True, capture_output=True,
                              timeout=remaining(limit), check=check)

    def read_app(suffix):
        result = command("shell", "run-as", PACKAGE, "cat", f"{fixture_path}.{suffix}.json", check=False)
        if result.returncode == 0:
            (output / f"{suffix}.json").write_text(result.stdout, encoding="utf-8")
        return result

    def fixture_timeout():
        return remaining(120 - (time.monotonic() - started))

    def save_attempt():
        attempt["elapsedSeconds"] = round(time.monotonic() - started, 2)
        attempt_path.write_text(json.dumps(attempt, indent=2) + "\n", encoding="utf-8")

    save_attempt()
    recorder_started = None
    fixture = None
    try:
        installed = command("shell", "pm", "list", "instrumentation").stdout
        if f"instrumentation:{RUNNER} (target={PACKAGE})" not in installed:
            raise RuntimeError("The expected companion runner is missing")
        with (output / "instrument.log").open("w", encoding="utf-8") as log:
            fixture = subprocess.Popen(
                adb + ["shell", "am", "instrument", "-w", "-r", "-e", "class", FIXTURE,
                       "-e", "smEdgeCase", case, "-e", "smRunId", run_id, RUNNER],
                stdout=log, stderr=subprocess.STDOUT,
            )
        attempt["status"] = "instrument_started"
        save_attempt()
        ready_deadline = time.monotonic() + 30
        while time.monotonic() < ready_deadline and fixture.poll() is None:
            ready = read_app("ready")
            if ready.returncode == 0:
                identity = json.loads(ready.stdout)
                if (identity["runId"], identity["case"]) != (run_id, case):
                    raise RuntimeError("Fixture readiness belongs to another attempt")
                break
            time.sleep(0.3)
        else:
            raise RuntimeError("Fixture did not report foreground readiness")

        config = (HERE / "vivo-trace.pbtxt").read_text(encoding="utf-8")
        record = command("shell", "perfetto", "-D", "--txt", "-c", "-", "-o", trace_path,
                         input_text=config)
        recorder_started = time.monotonic()
        (output / "perfetto.log").write_text(record.stdout + record.stderr, encoding="utf-8")
        command("shell", "run-as", PACKAGE, "touch", f"{fixture_path}.start")
        fixture.wait(timeout=fixture_timeout())
        final = read_app("result")
        if final.returncode != 0:
            raise RuntimeError("No final fixture receipt")
        result = json.loads(final.stdout)
        if (fixture.returncode or (result["runId"], result["case"]) != (run_id, case)
                or result["status"] != "passed"):
            raise RuntimeError("Fixture did not finish the named case successfully")
        attempt["status"] = "fixture_passed"
    except (OSError, ValueError, RuntimeError, subprocess.SubprocessError) as failure:
        attempt["status"] = "failed"
        attempt["error"] = str(failure)
    finally:
        try:
            if fixture is not None and fixture.poll() is None:
                # A failed gate may leave the device test closing itself and writing a failure receipt.
                try:
                    fixture.wait(timeout=fixture_timeout())
                except subprocess.TimeoutExpired:
                    fixture.kill()
                    fixture.wait(timeout=remaining(5))
        except (OSError, subprocess.SubprocessError) as failure:
            attempt["fixtureCloseError"] = str(failure)
        if fixture is not None:
            for suffix in ("ready", "result"):
                if (output / f"{suffix}.json").exists():
                    continue
                try:
                    retained = read_app(suffix)
                    if retained.returncode:
                        attempt[f"{suffix}ReceiptError"] = retained.stderr.strip()
                except (OSError, subprocess.SubprocessError) as failure:
                    attempt[f"{suffix}ReceiptError"] = str(failure)
        try:
            if recorder_started is not None:
                time.sleep(min(max(0, recorder_started + 18 - time.monotonic()), remaining(18)))
                pull = command("pull", trace_path, str(output / "capture.pftrace"), limit=30, check=False)
                (output / "pull.log").write_text(pull.stdout + pull.stderr, encoding="utf-8")
                if pull.returncode:
                    attempt["pullError"] = pull.stderr.strip()
                elif attempt["status"] == "fixture_passed":
                    attempt["status"] = "captured"
        except (OSError, subprocess.SubprocessError) as failure:
            attempt["retentionError"] = str(failure)
        finally:
            save_attempt()
    print(json.dumps(attempt, indent=2))
    return attempt["status"] == "captured"


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("serial")
    parser.add_argument("case", choices=CASES)
    parser.add_argument("run_id")
    args = parser.parse_args()
    if not re.fullmatch(r"[A-Za-z0-9_-]{1,32}", args.run_id):
        parser.error("Invalid run ID")
    raise SystemExit(0 if capture(args.serial, args.case, args.run_id) else 1)
