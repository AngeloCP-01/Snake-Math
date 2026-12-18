"""Qualify the exact archived pair on the Studio-visible API 34 emulator."""

import argparse
from concurrent.futures import ThreadPoolExecutor
import os
from pathlib import Path
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from uuid import uuid4

from analyze import PROCESSOR_HASH, analyze_run, event_facts, query, read
from capture import PACKAGE, RUNNER, capture
from inspect_release import HERE, PROJECT, checked_identity, sha, visit_folder, write
from verify_run import PLACEMENTS, require

CLASSES = [
    f"{PACKAGE}.feature.classic.ClassicRendererReplayCourseTest",
    f"{PACKAGE}.core.ui.drawing.GameBoardTest",
    f"{PACKAGE}.feature.classic.ClassicRendererExperimentTest",
    f"{PACKAGE}.feature.classic.ClassicGestureTest",
    f"{PACKAGE}.feature.classic.ShadingParityEvidenceTest",
    f"{PACKAGE}.feature.classic.ClassicRendererTraceTest",
    f"{PACKAGE}.feature.classic.ClassicWrapPhaseTest",
]
SKIPS = {"diagnoseVisibleShadingParity", "verifyCorrectedShadingParity", "productionRendererTraceFixture"}
PHASE_TEST = CLASSES[-1]
LEGACY_SEAM = (f"{PACKAGE}.feature.classic.ClassicRendererExperimentTest",
               "visibleShadingMatchesReferenceAcrossSeams")
PHONE_PHASE = (PHASE_TEST, "matchedPhasesUseTheActualReferenceCopies")


def progress(event, *fields):
    if event in ("started", "finished"):
        print(event, *fields, flush=True)


def suite_result(log, classes, fallback=None):
    actual = {}
    for block in re.split(r"INSTRUMENTATION_STATUS: class=", log)[1:]:
        class_name = block.splitlines()[0]
        method, code = re.findall(r"test=(\w+)\nINSTRUMENTATION_STATUS_CODE: (-?\d+)", block)[0]
        actual.setdefault((class_name, method), []).append(int(code))
    expected = {}
    for class_name in classes:
        file = PROJECT / "app/src/androidTest/java" / (class_name.replace(".", "/") + ".kt")
        for method in re.findall(r"@Test\s+fun (\w+)\(", file.read_text(encoding="utf-8")):
            expected[class_name, method] = [1, -4 if method in SKIPS else 0]
    if fallback is None:
        summary = f"OK ({len(expected)} tests)"
    else:
        require(fallback in expected and expected[fallback] == [1, 0], "Unexpected fallback method")
        expected[fallback] = [1, -2]
        summary = f"Tests run: {len(expected)},  Failures: 1"
    require(actual == expected and log.strip().endswith("INSTRUMENTATION_CODE: -1")
            and summary in log, "Unexpected native methods or outcomes")
    skipped = sorted(method for (_, method), codes in expected.items() if codes[-1] == -4)
    return dict(active=len(expected) - len(skipped), skipped=skipped)


def qualify_phone_board(phone, folder, timeout):
    class_name, method = PHONE_PHASE
    receipt = folder / f"{phone.target.key}-{method}.log"
    if receipt.exists():
        receipt = receipt.with_stem(f"{receipt.stem}-{uuid4().hex[:8]}")
    log = phone.adb("shell", "am", "instrument", "-w", "-r", "-e", "class",
                    f"{class_name}#{method}", RUNNER, timeout=timeout, log=receipt)
    statuses = re.findall(r"test=(\w+)\nINSTRUMENTATION_STATUS_CODE: (-?\d+)", log)
    require(statuses == [(method, "1"), (method, "0")] and "OK (1 test)" in log
            and log.strip().endswith("INSTRUMENTATION_CODE: -1"), f"Phone phase method failed: {method}")


def ordinary_input(visit, serial, run):
    require(visit == 1 and re.fullmatch(r"emulator-\d+", serial), "Generated input requires the API 34 emulator")
    output = HERE / "local" / run
    variants = checked_identity(visit)["variants"]

    def adb(*args):
        return subprocess.check_output(["adb", "-s", serial, *args], text=True, timeout=20).strip()

    require(adb("shell", "getprop", "ro.build.version.sdk") == "34", "Expected API 34")

    def prepare_board():
        def bounds(label):
            deadline = time.monotonic() + 35
            while time.monotonic() < deadline:
                try:
                    dump = adb("exec-out", "uiautomator", "dump", "/dev/tty")
                except (subprocess.TimeoutExpired, subprocess.CalledProcessError):
                    continue
                start, end = dump.find("<?xml"), dump.find("</hierarchy>")
                if 0 <= start < end:
                    for node in ET.fromstring(dump[start:end+len("</hierarchy>")]).iter("node"):
                        if label in (node.get("text"), node.get("content-desc")):
                            return [int(value) for value in re.findall(r"\d+", node.get("bounds"))]
                time.sleep(.2)
            raise ValueError(f"Missing ordinary UI node {label}")

        for label in ("PLAY", "CLASSIC"):
            l, t, r, b = bounds(label)
            adb("shell", "input", "tap", str((l+r)//2), str((t+b)//2))
        l, t, r, b = bounds("Snake game board")
        return (l+r)//2, (t+b)//2, min(r-l, b-t)//5

    def send_input(x, y, step):
        for dx, dy in [(0, 1), (0, -1), (1, 0), (0, -1), (-1, 0), (0, 1)] * 3:
            adb("shell", "input", "swipe", str(x), str(y), str(x+dx*step), str(y+dy*step), "90")
            time.sleep(.42)

    board = None
    input_job = None

    def prepare():
        nonlocal board
        board = prepare_board()

    with ThreadPoolExecutor(max_workers=1) as pool:
        def event(kind, *fields):
            nonlocal input_job
            progress(kind, *fields)
            if kind == "started":
                require(board is not None, "Ordinary Classic board is unavailable")
                input_job = pool.submit(send_input, *board)

        captured = capture(serial, run, "reference", "ordinary", 55, event=event, prepare_ordinary=prepare)
        if input_job is not None:
            input_job.result()
    require(captured, "Ordinary input trace was not captured")
    processor = Path(os.getenv("SM_TRACE_PROCESSOR", HERE.parent / "T-014/local/trace_processor_shell.exe"))
    require(sha(processor) == PROCESSOR_HASH, "Trace processor identity changed")
    statuses = {}
    swipe_orders = set()
    for trace in sorted(output.glob("chunk-*/capture.pftrace")):
        events = query(processor, trace, HERE / "events.sql", trace.parent / "ordinary-events.csv")
        for kind, fields in map(event_facts, events):
            if kind == "SM.swipe":
                require(fields["run"] == run, "Wrong ordinary input run")
                swipe_orders.add(fields["i"])
            elif kind == "SM.swipe.out":
                require(fields["i"] not in statuses, "Duplicate ordinary input outcome")
                statuses[fields["i"]] = fields["o"]
    observed = [statuses[order] for order in swipe_orders if order in statuses]
    require("queued" in observed and "rejected" in observed, "Missing recognized queued or rejected ordinary swipes")
    write(visit_folder(visit) / "ordinary-input.json", dict(
        status="passed", runId=run, serial=serial, queued=observed.count("queued"), rejected=observed.count("rejected"),
        apks=variants,
    ))


def qualify(visit, serial, run, prior_native=None, resume=False):
    require(visit == 1 and re.fullmatch(r"emulator-\d+", serial)
            and re.fullmatch("[A-Za-z0-9_-]{1,22}", run), "Expected visit one, an API 34 emulator and a fresh ID")
    folder = visit_folder(visit)
    identity = checked_identity(visit)
    isolation = read(folder / "release-isolation.json")
    require(isolation["status"] == "passed" and all(
        isolation["variants"][key]["sha256"] == item["sha256"] for key, item in identity["variants"].items()
    ), "The archived pair lacks release isolation")
    report = folder / run
    report.mkdir(exist_ok=resume)

    def adb(*args, timeout=15):
        return subprocess.check_output(["adb", "-s", serial, *args], text=True, timeout=timeout).strip()

    require(adb("shell", "getprop", "ro.build.version.sdk") == "34", "Expected API 34")
    installed = {}
    for label, package in (("debug", PACKAGE), ("companion", PACKAGE + ".test")):
        item = identity["variants"][label]
        require(adb("install", "-r", str(PROJECT / item["path"]), timeout=90).endswith("Success"), "Install failed")
        path = adb("shell", "pm", "path", package)
        require(re.fullmatch(r"package:/data/app/[^\s]+/base\.apk", path), "Missing unique installed base APK")
        installed[label] = adb("shell", "sha256sum", path.removeprefix("package:")).split()[0]
        require(installed[label] == item["sha256"], "Installed APK did not match the archive")
    if resume:
        require(read(report / "installed.json") == installed and (report / "native.json").is_file(),
                "Resume requires matching APK identities and completed native checks")
    else:
        write(report / "installed.json", installed)
    display = {setting: adb("shell", "wm", setting) for setting in ("size", "density")}
    require(display == {"size": "Physical size: 1440x3120", "density": "Physical density: 560"},
            "Expected the original Studio API 34 display profile")
    if resume:
        native = read(report / "native.json")
        require(native["active"] == 26 and native["skipped"] == sorted(SKIPS),
                "Previous native checks are incomplete")
    elif prior_native is None:
        log = adb("shell", "am", "instrument", "-w", "-r", "-e", "class", ",".join(CLASSES), RUNNER, timeout=720)
        (report / "native.log").write_text(log + "\n", encoding="utf-8")
        write(report / "native.json", suite_result(log, CLASSES))
    else:
        require(re.fullmatch("[A-Za-z0-9_-]{1,22}", prior_native), "Invalid previous suite ID")
        previous = folder / prior_native
        require(read(previous / "installed.json") == installed, "Previous suite used a different APK pair")
        class_name, method = LEGACY_SEAM
        prior_result = suite_result((previous / "native.log").read_text(encoding="utf-8"), CLASSES,
                                    fallback=(class_name, method))
        log = adb("shell", "am", "instrument", "-w", "-r", "-e", "class", f"{class_name}#{method}", RUNNER, timeout=420)
        (report / "native-resolution-seam.log").write_text(log + "\n", encoding="utf-8")
        statuses = re.findall(r"test=(\w+)\nINSTRUMENTATION_STATUS_CODE: (-?\d+)", log)
        require(statuses == [(method, "1"), (method, "0")] and "OK (1 test)" in log
                and log.strip().endswith("INSTRUMENTATION_CODE: -1"), "Native-resolution seam method failed")
        write(report / "native.json", dict(prior_result, reducedSuite=prior_native, nativeResolutionMethod=method))
    print("Native suite passed; starting API 34 route traces.", flush=True)
    qualification = {}
    try:
        adb("shell", "wm", "size", "720x1560")
        adb("shell", "wm", "density", "280")
        for index, route in enumerate(PLACEMENTS, 1):
            run_id = f"{run}-{index}"
            folder_for_run = HERE / "local" / run_id
            expected = dict(
                visit=visit, runId=run_id, serial=serial, role="qualification", mode="reference",
                scenario="replay", seconds=110, replayRoute=route,
            )
            metrics_path = report / f"{route}.json"
            if resume and metrics_path.is_file():
                metrics = read(metrics_path)
                require(all(metrics.get(key) == value for key, value in expected.items())
                        and metrics["installed"] == {"app": installed["debug"], "companion": installed["companion"]},
                        "Previous route used another run or build")
            else:
                if not resume or not folder_for_run.exists():
                    okay = capture(serial, run_id, "reference", "replay", 110, replay_route=route, event=progress)
                    require(okay, f"Fixture failed for {route}; see {run_id}")
                metrics = analyze_run(folder_for_run, identity["variants"], expected)
                write(metrics_path, metrics)
            require(metrics["selectedNs"] > 0 and not metrics["operations"]["missing"]
                    and metrics["copyCounts"] and (route == "inside" or max(map(int, metrics["copyCounts"])) > 1),
                    f"Incomplete trace or copy verification for {route}")
            qualification[route] = dict(runId=run_id, selectedNs=metrics["selectedNs"], copies=metrics["copyCounts"])
            print(f"{route} qualified on API 34", flush=True)
    finally:
        adb("shell", "wm", "size", "reset")
        adb("shell", "wm", "density", "reset")
        restored = {setting: adb("shell", "wm", setting) for setting in display}
        restore_name = f"display-resumed-{uuid4().hex[:8]}.json" if resume else "display.json"
        write(report / restore_name, dict(original=display, restored=restored))
        require(display == restored, "Emulator display settings failed to restore")

    write(folder / "qualification.json", dict(
        status="passed", visit=visit, api=34, studioVisibleConfirmedBy="Dev", apks=identity["variants"],
        identitySha256=sha(folder / "apk-identities.json"), isolationSha256=sha(folder / "release-isolation.json"),
        run=run, routes=qualification,
    ))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--visit", type=int, choices=(1, 2), required=True)
    parser.add_argument("--serial", required=True)
    parser.add_argument("--run-id", required=True)
    parser.add_argument("--prior-native")
    parser.add_argument("--resume", action="store_true")
    parser.add_argument("--ordinary-input", action="store_true")
    args = parser.parse_args()
    if args.ordinary_input:
        ordinary_input(args.visit, args.serial, args.run_id)
    else:
        qualify(args.visit, args.serial, args.run_id, args.prior_native, args.resume)
