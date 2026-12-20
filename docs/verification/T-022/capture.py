"""T-022 isolated build checks and emulator replay controller."""
import argparse
import base64
import csv
from contextlib import contextmanager
import hashlib
import importlib.util
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
from time import monotonic, sleep
import uuid
import xml.etree.ElementTree as ET
import zipfile

HERE = Path(__file__).resolve().parent
LOCAL = HERE / "local"
RECEIPTS = HERE / "receipts"
BUILD = HERE.parents[2] / "app/build"
BUILD_RECEIPT = RECEIPTS / "build.json"
PACKAGE = "com.acp.snakemath.pacing"
RUN_ID = re.compile(r"T022-[a-f0-9]{16}")
DIGEST = re.compile(r"[a-f0-9]{64}")
ANDROID = "{http://schemas.android.com/apk/res/android}"
APKS = {
    "pacing": "pacing/app-pacing.apk",
    "pacingAndroidTest": "androidTest/pacing/app-pacing-androidTest.apk",
    "debug": "debug/app-debug.apk",
    "debugAndroidTest": "androidTest/debug/app-debug-androidTest.apk",
    "release": "release/app-release-unsigned.apk",
}
MESH = (b"canvas_mesh", b"ClassicMeshDrawing", b"smMeshWork", b"SM.mesh req=", b"SM.board.pose ",
        b"smRendererMode", b"smRunId", b"SM.move.facts ")
EXPERIMENT = (b"smPacing", b"PacingSprites", b"PacingScene", b"PacingReplayTest", b"T022-", b"SM.t022.")


def historical_timing():
    spec = importlib.util.spec_from_file_location("classic_timing", HERE.parent / "T-021/timing.py")
    timing = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(timing)
    return timing


timing = historical_timing()
legacy = timing.t020_helpers()
require = legacy.require
sha256 = legacy.sha256


def check_manifest(variant, manifest):
    test = variant.endswith("AndroidTest")
    package = PACKAGE if variant.startswith("pacing") else legacy.PACKAGE
    require(manifest.get("package") == package + (".test" if test else ""), "Unexpected package")
    if test:
        runners = manifest.findall("instrumentation")
        require(len(runners) == 1 and runners[0].get(ANDROID + "targetPackage") == package
                and runners[0].get(ANDROID + "name") == "androidx.test.runner.AndroidJUnitRunner",
                "Wrong instrumentation target or runner")
        return
    app = manifest.find("application")
    require(app is not None, "Application missing")
    debug = app.get(ANDROID + "debuggable", "false")
    require(debug == ("true" if variant == "debug" else "false"), "Unexpected debuggable attribute")
    flags = [item.get(ANDROID + "shell") for item in app.findall("profileable")]
    require(flags == (["true"] if variant == "pacing" else []), "Unexpected profiling flags")
    if variant != "debug":
        require(all("RendererInspection" not in item.get(ANDROID + "name", "")
                    for item in app.findall("activity")), "Debug launcher in isolated build")


def check_pair(app, test):
    require(DIGEST.fullmatch(app) and app == test, "Signing identities differ or missing")


def check_dex(variant, dex):
    require(dex, f"No DEX for {variant}")
    required, forbidden = (), ()
    if variant == "release":
        forbidden = EXPERIMENT + MESH + (
            b"SM.", b"ClassicMeshReplayTest", b"ClassicMeshRoute;", b"ClassicMeshBuffer;",
            b"ClassicMeshChunk;", b"smMeshPlacement", b"smMeshProfile", b"smWrapWork",
        )
    elif variant in ("pacing", "debug"):
        required = MESH
        forbidden = EXPERIMENT if variant == "debug" else (b"RendererInspectionActivity",)
    elif variant == "pacingAndroidTest":
        required = (b"PacingReplayTest", b"smPacingChunk", b"T022-", b"SM.t022.")
        forbidden = (b"RendererInspectionTest",)
    elif variant == "debugAndroidTest":
        required = (b"RendererInspectionTest", b"ClassicMeshReplayTest")
        forbidden = EXPERIMENT
    for marker in required:
        require(any(marker in block for block in dex), f"{variant} missing {marker!r}")
    for marker in forbidden:
        require(all(marker not in block for block in dex), f"{variant} leaked {marker!r}")


def inspect_build():
    sdk = legacy.adb_path().parents[1] / "build-tools/36.0.0"
    hashes, manifests, signers = {}, {}, {}
    for variant, relative in APKS.items():
        apk = BUILD / "outputs/apk" / relative
        manifest, = (BUILD / "intermediates/packaged_manifests" / variant).glob("*/AndroidManifest.xml")
        check_manifest(variant, ET.parse(manifest).getroot())
        binary = legacy.command([sdk / "aapt2.exe", "dump", "xmltree", apk, "--file", "AndroidManifest.xml"])
        check_binary(variant, binary.stdout)
        with zipfile.ZipFile(apk) as archive:
            check_dex(variant, [archive.read(name) for name in archive.namelist()
                                if re.fullmatch(r"classes\d*\.dex", name)])
        hashes[variant] = sha256(apk)
        manifests[variant] = sha256(manifest)
        if variant != "release":
            result = legacy.command([sdk / "apksigner.bat", "verify", "--print-certs", apk], timeout=45)
            signer, = re.findall(r"Signer #\d+ certificate SHA-256 digest: (\w+)", result.stdout)
            signers[variant] = signer
    for variant in ("pacing", "debug"):
        check_pair(signers[variant], signers[variant + "AndroidTest"])
    return dict(apk=hashes, manifests=manifests, matchingSignatures=True, isolation="passed")


def verify_build():
    build = inspect_build()
    RECEIPTS.mkdir(exist_ok=True)
    legacy.save(BUILD_RECEIPT, build)
    print(json.dumps(build, indent=2))


def reassemble(output, run):
    require(RUN_ID.fullmatch(run), "Invalid run ID")
    prefix = "INSTRUMENTATION_STATUS: smPacingChunk="
    data = bytearray()
    expected = None
    chunks = [line.removeprefix(prefix) for line in output.splitlines() if line.startswith(prefix)]
    require(0 < len(chunks) <= 256, "Missing or excessive status chunks")
    for index, line in enumerate(chunks):
        identity, position, count, digest, encoded = line.split(":")
        require((identity, position, count) == (run, str(index), str(len(chunks))),
                "Reordered, missing, duplicate or stale chunk")
        require(DIGEST.fullmatch(digest) and (expected is None or digest == expected), "Changed digest")
        expected = digest
        part = base64.b64decode(encoded, validate=True)
        require(0 < len(part) <= 4096, "Invalid chunk size")
        data.extend(part)
    require(hashlib.sha256(data).hexdigest() == expected, "Corrupt fixture")
    return bytes(data)


MOVE_COUNTS = {"smoke": 8, "qualify": 12, "timed": 288}
FIRST_HEAD = {"smoke": 31, "qualify": 35, "timed": 127}


def check_installed(hashes, installed):
    for key in ("pacing", "pacingAndroidTest"):
        require(installed.get(key) == hashes[key], f"Installed {key} differs from verified APK")


def check_objects(scene, columns, course, objects):
    occupied = {(m["x"], m["y"]) for m in course.values()} | {(columns - 6, 8)}
    mask = {((x + dx) % columns, (y + dy) % 16) for x, y in occupied
            for dx in (-1, 0, 1) for dy in (-1, 0, 1)}
    free = [(x, y) for y in range(16) for x in range(columns) if (x, y) not in mask]
    free.sort(key=lambda cell: ((cell[1] * columns + cell[0]) * 73 + 19) % (columns * 16))
    count = {"D": 14, "E": 28}.get(scene, 0)
    require(isinstance(objects, list) and len(objects) == count, "Wrong object count")
    for i, item in enumerate(objects):
        kind = ("STATIC",) * 8 + ("SWAY",) * 4 + ("CRICKET",) * 2
        cricket, sway = i % 14 >= 12, 8 <= i % 14 < 12
        require((item["x"], item["y"]) == free[i] and item["kind"] == kind[i % 14]
                and item["phaseDegrees"] == i * 137 % 360
                and item["periodNs"] == (920_000_000 if cricket else 1_680_000_000),
                "Unexpected object identity, position or animation")
        bounds = dict(width=.62, height=.42 if cricket else .56, leftMin=.10 if sway else .19,
                      leftMax=.28 if sway else .19, topMin=.065 if cricket else .24,
                      topMax=.355 if cricket else .24, shadowTop=.746, shadowHeight=.104)
        require(all(abs(item[key] - value) < 1e-6 for key, value in bounds.items()), "Changed sprite bounds")


def check_fixture(attempt, fixture):
    for key in ("runId", "profile", "kind", "scene"):
        require(attempt[key] == fixture.get(key), f"Stale fixture {key}")
    columns = legacy.PROFILES[attempt["profile"]][3]
    require(fixture.get("status") == "passed" and fixture.get("placement") == "wrap_xy"
            and fixture.get("mode") == ("reference" if attempt["scene"] == "A" else "canvas_mesh")
            and (fixture.get("columns"), fixture.get("rows"), fixture.get("initialHead")) == (columns, 16, 31)
            and type(fixture.get("session")) is int and fixture["session"] > 0, "Wrong replay identity")
    moves = fixture["moves"]
    course = timing._approved_course(columns, 31)
    check_objects(attempt["scene"], columns, course, fixture.get("objects"))
    require(len(moves) == MOVE_COUNTS[attempt["kind"]], "Wrong replay duration")
    require(fixture.get("firstHead") == FIRST_HEAD[attempt["kind"]]
            and fixture.get("closingHead") == 31 + len(moves)
            and type(fixture.get("pauseHead")) is int and fixture["pauseHead"] >= fixture["closingHead"],
            "Wrong replay boundaries")
    prior = None
    for head, move in enumerate(moves, 32):
        require(move.get("head") == head and all(type(move.get(key)) is type(value) and move[key] == value
                for key, value in course[head].items()), f"Wrong replay course at {head}")
        following = course[head + 1 if head < 319 else 32]["direction"]
        require(move.get("acceptedTurn") == (following if following != move["direction"] else None),
                f"Unexpected queued turn at {head}")
        before, after = move.get("incomingStartMs"), move.get("outgoingStartMs")
        require(type(before) is int and type(after) is int and after > before
                and (prior is None or before == prior), "Broken owner clock history")
        prior = after
    start, end = fixture.get("clockStart"), fixture.get("clockEnd")
    for anchor in (start, end):
        require(isinstance(anchor, dict) and all(type(anchor.get(key)) is int
                for key in ("beforeMs", "afterMs", "beforeNs", "afterNs")), "Missing owner clock anchor")
        require(0 <= anchor["beforeMs"] * 1_000_000 <= anchor["beforeNs"] <= anchor["afterNs"]
                < (anchor["afterMs"] + 1) * 1_000_000, "Inconsistent elapsed realtime readings")
    require(start["afterMs"] <= moves[0]["incomingStartMs"] < prior <= end["beforeMs"],
            "Owner clock anchors do not bracket replay")


def check_binary(variant, text):
    package = PACKAGE if variant.startswith("pacing") else legacy.PACKAGE
    test = variant.endswith("AndroidTest")
    require(re.findall(r'A: package="([^"]+)"', text) == [package + (".test" if test else "")],
            "Wrong APK package")
    if test:
        require(re.findall(r':targetPackage\([^)]+\)="([^"]+)"', text) == [package]
                and "androidx.test.runner.AndroidJUnitRunner" in text, "Wrong APK target")
    else:
        debug = bool(re.search(r":debuggable\([^)]+\)=true", text))
        profile = "E: profileable " in text and bool(re.search(r":shell\([^)]+\)=true", text))
        require(debug == (variant == "debug") and profile == (variant == "pacing"), "Wrong APK flags")



def verified_build():
    build = legacy.read(BUILD_RECEIPT)
    require(build == inspect_build(), "Stale build receipt. Repeat --verify-build")
    return build["apk"]


def installed_pair(adb, hashes):
    installed = {}
    for key, suffix in (("pacing", ""), ("pacingAndroidTest", ".test")):
        paths = legacy.command(adb + ["shell", "pm", "path", PACKAGE + suffix]).stdout.splitlines()
        require(len(paths) == 1 and paths[0].startswith("package:/"), f"Missing or split {key} package")
        installed[key] = legacy.command(adb + ["shell", "sha256sum", paths[0][8:]]).stdout.split()[0]
    check_installed(hashes, installed)
    return installed


def install_pair(profile, visible, hashes):
    adb, hardware = legacy.bind(profile, visible)
    targets = [line.split()[0] for line in legacy.command([adb[0], "devices"]).stdout.splitlines()[1:]
               if line.strip()]
    require(targets == [adb[-1]], "Select only the requested Studio emulator")
    for key in ("pacing", "pacingAndroidTest"):
        legacy.command(adb + ["install", "-r", "-t", BUILD / "outputs/apk" / APKS[key]], timeout=75)
    installed_pair(adb, hashes)
    return adb, hardware


def instrument(attempt):
    return ["shell", "am", "instrument", "-w", "-r", "-e", "class",
            legacy.PACKAGE + ".feature.classic.PacingReplayTest#replay",
            "-e", "smRunId", attempt["runId"], "-e", "smPacingKind", attempt["kind"],
            "-e", "smPacingScene", attempt["scene"], "-e", "smPacingProfile", attempt["profile"],
            PACKAGE + ".test/androidx.test.runner.AndroidJUnitRunner"]


def save_fixture(result, attempt, folder):
    (folder / "instrumentation.log").write_text(result.stdout + result.stderr, encoding="utf-8")
    require(result.returncode == 0 and "OK (1 test)" in result.stdout, "Replay instrumentation failed")
    payload = reassemble(result.stdout, attempt["runId"])
    fixture = json.loads(payload)
    check_fixture(attempt, fixture)
    path = folder / "fixture.json"
    path.write_bytes(payload)
    attempt["fixtureSha256"] = sha256(path)


def smoke(profile, visible):
    hashes = verified_build()
    adb, hardware = install_pair(profile, visible, hashes)
    run = "T022-" + uuid.uuid4().hex[:16]
    folder = LOCAL / "smoke" / run
    folder.mkdir(parents=True)
    attempt = dict(runId=run, kind="smoke", scene="A", profile=profile, apk=hashes)
    result = legacy.command(adb + instrument(attempt), check=False, timeout=60)
    save_fixture(result, attempt, folder)
    legacy.save(folder / "smoke.json", attempt | dict(hardware=hardware))
    legacy.save(RECEIPTS / f"{profile}-smoke.json", attempt)
    print(f"{profile} smoke fixture verified")
    # The Gradle class filter can omit the second class. Run both on the installed pair
    # and retain the native files before a later connected task uninstalls the target.
    folder = folder / "visual"
    folder.mkdir()
    tests = (legacy.PACKAGE + ".core.ui.drawing.PacingBoardTest," +
             legacy.PACKAGE + ".feature.classic.PacingReplayTest")
    result = legacy.command(adb + ["shell", "am", "instrument", "-w", "-r", "-e", "class", tests,
                                    PACKAGE + ".test/androidx.test.runner.AndroidJUnitRunner"],
                            check=False, timeout=240)
    (folder / "board.log").write_text(result.stdout + result.stderr, encoding="utf-8")
    require(result.returncode == 0 and "OK (" in result.stdout and "FAILURES!!!" not in result.stdout,
            "Board tests failed")
    legacy.command(adb + ["pull", f"/sdcard/Android/data/{PACKAGE}/files/t022/visual/.", folder], timeout=60)
    legacy.save(folder / "build.json", visual_identity(folder, profile, run, hashes))
    verify_visuals(profile, hashes)
    print(f"{profile} board tests and visual evidence verified")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    action = parser.add_mutually_exclusive_group(required=True)
    action.add_argument("--verify-build", action="store_true")
    action.add_argument("--preflight", action="store_true")
    action.add_argument("--smoke", action="store_true")
    action.add_argument("--qualify", action="store_true")
    action.add_argument("--series", action="store_true")
    action.add_argument("--report", action="store_true")
    parser.add_argument("--profile", choices=legacy.PROFILES)
    parser.add_argument("--studio-visible", action="store_true")
    args = parser.parse_args()
    with owner(LOCAL):
        if args.preflight:
            preflight()
        elif args.verify_build:
            verify_build()
        elif args.report:
            publish()
        elif not args.profile or not args.studio_visible:
            parser.error("Select a profile and confirm Studio visibility")
        elif args.smoke:
            smoke(args.profile, args.studio_visible)
        else:
            capture(args.profile, "qualify" if args.qualify else "timed")


@contextmanager
def owner(root):
    root.mkdir(exist_ok=True, parents=True)
    with (root / "capture.lock").open("a+b") as lock:
        lock.seek(0)
        try:
            if os.name == "nt":
                import msvcrt
                msvcrt.locking(lock.fileno(), msvcrt.LK_NBLCK, 1)
            else:
                import fcntl
                fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except OSError as exc:
            raise ValueError("Another T-022 controller holds the lock") from exc
        yield

def remaining(start, limit, now=None, reserve=0):
    available = 240 - ((monotonic() if now is None else now) - start) - reserve
    if available <= 0:
        raise TimeoutError("Attempt deadline reached")
    return min(limit, available)


def ready(output, run):
    prefix = "INSTRUMENTATION_STATUS: smPacingReady="
    return [line for line in output.splitlines() if line.startswith(prefix)] == [prefix + run]


def historical_eligible(result):
    return result["health"]["loss"] == 0 and result["coverageErrors"] == []


ORDER = [(profile, i // 5 + 1, scene) for profile in ("phone", "tablet")
         for i, scene in enumerate("ABCDEEDCBA")]


def validate(rows):
    require(isinstance(rows, list) and len(rows) <= 22, "Bad attempt list")
    seen = set()
    for index, row in enumerate(rows):
        run = row["runId"]
        require(RUN_ID.fullmatch(run) and run not in seen, "Invalid or reused run")
        seen.add(run)
        require(row["slot"] == index and row["status"] in ("started", "captured", "failed", "interrupted"),
                "Reordered or unknown attempt")
        if index:
            previous = rows[index - 1]
            require(previous.get("qualified") is True and previous["status"] == "captured"
                    and not previous.get("cleanupUnconfirmed"), "Invalid prerequisite")
            require(row["apk"] == previous["apk"] and row["inputs"] == previous["inputs"], "Mixed inputs")
        if index < 2:
            require(row["kind"] == "qualify" and row["profile"] in legacy.PROFILES
                    and row["scene"] == "E" and row["repeat"] == 0
                    and (not index or rows[0]["profile"] != row["profile"]), "Invalid qualification slot")
        else:
            require(row["kind"] == "timed" and (row["profile"], row["repeat"], row["scene"]) == ORDER[index-2],
                    "Wrong timed slot")


def check_published(rows, receipts):
    """Public receipts survive loss of local/. They attest a prefix, never grant new slots."""
    summary = receipts / "summary.json"
    if summary.exists():
        saved = legacy.read(summary)
        prefix = saved["qualifications"] + saved["runs"]
        require(len(rows) >= len(prefix), "Local ledger missing published attempts")
        for row, known in zip(rows, prefix):
            require(all(row[key] == known[key] for key in ("runId", "profile", "kind", "scene", "repeat")),
                    "Published attempt identity changed")
            require(row["status"] == known["status"] or
                    (known["status"] == "started" and row["status"] == "interrupted"),
                    "Published attempt status changed")
            for key in ("traceSha256", "fixtureSha256"):
                require(key not in known or row.get(key) == known[key], "Published capture changed")
            for key in ("apk", "inputs"):
                require(known.get(key, {}).items() <= row[key].items(), "Published inputs changed")
            if known["coverageErrors"] != []:
                require(row.get("qualified") is not True, "Published failure cannot qualify")

    qualification = receipts / "qualification.json"
    if qualification.exists():
        known = legacy.read(qualification)
        slot = known["slot"]
        require(type(slot) is int and 0 <= slot < min(2, len(rows)), "Missing published qualification")
        row = rows[slot]
        require(row["runId"] == known["runId"] and row.get("qualified") is known["qualified"]
                and known.get("installed", {}).items() <= row.get("installed", {}).items(),
                "Published qualification changed")


def ledger(root):
    path = root / "attempts.json"
    rows = legacy.read(path) if path.exists() else []
    validate(rows)
    check_published(rows, RECEIPTS if root == LOCAL else root.parent / "receipts")
    known = {row["runId"] for row in rows}
    for folder in root.glob("T022-*"):
        if folder.is_dir() and not (folder / "smoke.json").exists():
            require(folder.name in known, "Unledgered attempt directory. Review saved evidence")
    return rows


def persist(root, rows):
    validate(rows)
    temporary = root / "attempts.json.tmp"
    with temporary.open("w", encoding="utf-8") as stream:
        json.dump(rows, stream, indent=2)
        stream.flush()
        os.fsync(stream.fileno())
    temporary.replace(root / "attempts.json")


def next_slot(root, profile, kind, apk, inputs):
    rows = ledger(root)
    if rows and rows[-1]["status"] == "started":
        rows[-1].update(status="interrupted", cleanupUnconfirmed=True, qualified=False)
        persist(root, rows)
    index = len(rows)
    require(index < 22, "Attempt allowance spent")
    _, repeat, scene = (profile, 0, "E") if index < 2 else ORDER[index-2]
    row = dict(slot=index, runId="T022-" + uuid.uuid4().hex[:16], kind=kind, profile=profile,
               scene=scene, repeat=repeat, apk=apk, inputs=inputs, status="started")
    validate(rows + [row])
    return rows, row


def reserve(root, profile, kind, apk, inputs):
    rows, row = next_slot(root, profile, kind, apk, inputs)
    persist(root, rows + [row])
    return row


def finish(root, row):
    rows = ledger(root)
    require(rows and rows[-1]["status"] == "started" and row["status"] != "started"
            and all(row[key] == value for key, value in rows[-1].items() if key != "status"),
            "Attempt identity changed or already closed")
    persist(root, rows[:-1] + [row])



def inputs():
    return {name: sha256(HERE / name) for name in ("trace.pbtxt", "qualify.pbtxt", "events.sql", "frames.sql")} | {
        "processor": sha256(timing.checked_processor())
    }


def preflight():
    processor = timing.checked_processor()
    summary = timing.HERE / "local/submitted/summary.json"
    require(sha256(summary) == "e8eeb77a91d095cb88a2f78c461eaa2a8561fac69bd3d057a047b424a0d1946d",
            "Historical summary changed")
    output = LOCAL / "controls"
    output.mkdir(parents=True, exist_ok=True)
    checks = []
    for record in legacy.read(summary)["runs"]:
        run = record["runId"]
        folder = timing.HERE / "local" / run
        trace = folder / "replay.pftrace"
        require(sha256(trace) == record["traceSha256"] and sha256(folder / "fixture.json") == record["fixtureSha256"],
                "Historical input changed")
        events = timing.query(processor, trace, "events.sql", output / f"{run}-events.csv")
        frames = timing.query(processor, trace, "frames.sql", output / f"{run}-frames.csv")
        result = timing.analyze_evidence(legacy.read(folder / "attempt.json"), legacy.read(folder / "fixture.json"),
                                         events, frames)
        excluded = run == "T021-7de76c447e774068"
        require(len(result["rows"]) == 192 and historical_eligible(result) != excluded
                and (not excluded or result["health"]["loss"] == 1), "Unexpected T-021 eligibility")
        checks.append(dict(runId=run, traceSha256=record["traceSha256"], loss=result["health"]["loss"],
                           eligible=not excluded))
    # Exercise the current SQL on a real trace without treating that package as a pacing run.
    for name in ("events", "frames"):
        timing.query(processor, trace, HERE / f"{name}.sql", output / f"pacing-{name}.csv")
    receipt = dict(inputs=inputs(), historical=checks)
    legacy.save(RECEIPTS / "preflight.json", receipt)
    print(json.dumps(receipt, indent=2))


def check_config(config, kind):
    expected = "15000" if kind == "qualify" else "210000"
    require(re.findall(r"\bduration_ms\s*:\s*(\d+)", config) == [expected], "Unexpected trace duration")


def bind_evidence(row, folder):
    require(legacy.read(folder / "attempt.json") == json.loads(json.dumps(row)),
            "Ledger and terminal receipt disagree")
    require(row["status"] == "captured" and not row.get("cleanupUnconfirmed")
            and 0 < row["elapsedSeconds"] < 240, "Unconfirmed cleanup or expired capture")
    check_installed(row["apk"], row["installed"])
    require(sha256(folder / "replay.pftrace") == row["traceSha256"]
            and sha256(folder / "fixture.json") == row["fixtureSha256"], "Changed local capture bytes")


def analyze(row, folder):
    import report
    bind_evidence(row, folder)
    check_fixture(row, legacy.read(folder / "fixture.json"))
    result = report.analyze(row, folder, timing.checked_processor())
    require(isinstance(result.get("coverageErrors"), list), "Unknown trace coverage")
    return result


def publish():
    import report
    results = []
    rows = ledger(LOCAL)
    fingerprint = inputs()
    for row in rows:
        observation = dict(coverageErrors=["Attempt incomplete or failed"], moves=[])
        if row["status"] == "captured":
            require(row["inputs"] == fingerprint, "Processor or trace inputs changed")
            observation = analyze(row, LOCAL / row["runId"])
            eligible = not observation["coverageErrors"]
            require(row.get("qualified") is eligible,
                    f"Reanalysis eligibility differs from the recorded verdict for {row['runId']}")
        results.append(row | observation)
    report.publish(results, output=HERE)
    print(f"Published observations for {len(results)} reserved slots")


def visual_identity(folder, profile, run, hashes):
    return dict(profile=profile, runId=run, apk=hashes,
                files={p.name: sha256(p) for p in sorted(folder.iterdir()) if p.suffix in (".log", ".csv", ".png")})


def verify_visuals(profile, hashes):
    smoke_receipt = legacy.read(RECEIPTS / f"{profile}-smoke.json")
    require(smoke_receipt["apk"] == hashes and smoke_receipt["profile"] == profile, "Smoke build mismatch")
    fixture = LOCAL / "smoke" / smoke_receipt["runId"] / "fixture.json"
    folder = fixture.parent / "visual"
    require(legacy.read(folder / "build.json") == visual_identity(folder, profile, smoke_receipt["runId"], hashes),
            "Visual profile, run, build or file mismatch")
    require(sha256(fixture) == smoke_receipt["fixtureSha256"], "Smoke payload changed")
    check_fixture(smoke_receipt, legacy.read(fixture))
    log = (folder / "board.log").read_text(encoding="utf-8")
    for test in ("boundedCopiesMatchMesh", "skipsInvisibleSubmissions", "loadsAnimateOnceBehindStationarySnake",
                 "foregroundLossFreezesLoadedBoardUntilResume", "rejectsInvalidSceneOrRun"):
        require(f"test={test}\nINSTRUMENTATION_STATUS_CODE: 0" in log, f"Missing pass for {test}")
    for pose in ("head50", "wrap_xy"):
        require(sha256(folder / f"{pose}-B.png") == sha256(folder / f"{pose}-C.png"), "Pixel difference")
    with (folder / "submissions.csv").open() as stream:
        pair = [r for r in csv.DictReader(stream) if r["pose"] == "head50"]
    require(all((int(r["width"]) > int(r["height"])) == (profile == "tablet") for r in pair),
            "Board dimensions disagree with profile")
    require([r["scene"] for r in pair] == ["B", "C"] and all(r["copies"] == "4" for r in pair)
            and int(pair[0]["spots"]) > int(pair[1]["spots"]), "No proven reduction")


def prepare_device(profile, adb, hardware, hashes, previous):
    selected, current = legacy.bind(profile, True)
    require(selected == adb and current == hardware, "Device conditions changed")
    require(current["osBuild"] and not any(word in current["backend"].lower() for word in
            ("swiftshader", "software", "llvmpipe", "softpipe")), "Hardware graphics required")
    for row in previous:
        if row["profile"] == profile:
            require(row["hardware"] == json.loads(json.dumps(hardware)), "Changed profile conditions")
    installed = installed_pair(adb, hashes)
    disk = shutil.disk_usage(LOCAL).free
    device_kb = int(legacy.command(adb + ["shell", "df", "-k", "/data"]).stdout.splitlines()[-1].split()[3])
    require(min(disk, device_kb * 1024) >= 1024 ** 3, "Insufficient recording space")
    return dict(hardware=hardware, installed=installed, host=dict(cpuCount=os.cpu_count(), freeBytes=disk,
                deviceFreeKiB=device_kb, platform=os.name))


def record(adb, row, folder, config, start):
    run = row["runId"]
    remote = f"/data/misc/perfetto-traces/{run}.pftrace"
    trace = folder / "replay.pftrace"
    log = folder / "instrumentation.log"
    requested = False
    failures = []

    def shell(*args, limit=8, reserve=0, **kwargs):
        return legacy.command(adb + ["shell", *args], timeout=remaining(start, limit, reserve=reserve), **kwargs)

    try:
        shell("am", "force-stop", PACKAGE)
        with log.open("wb") as stream:
            process = subprocess.Popen(adb + instrument(row), stdout=stream, stderr=subprocess.STDOUT)
            try:
                while not ready(log.read_text(encoding="utf-8", errors="replace"), run):
                    require(process.poll() is None and monotonic() - start < 40, "Replay never reached READY")
                    sleep(.05)
                requested = True
                recording = monotonic()
                shell("perfetto", "-c", "-", "--txt", f"--detach={run}", "-o", remote, input=config)
                shell("perfetto", f"--is_detached={run}")
                timeout = remaining(start, 210, reserve=18)
                if row["kind"] == "qualify":
                    timeout = min(timeout, max(0, 14.5 - (monotonic() - recording)))
                process.wait(timeout=timeout)
            finally:
                if process.poll() is None:
                    process.kill()
                    process.wait(timeout=remaining(start, 2))
        require(process.returncode == 0, "Instrumentation command failed")
    except (Exception, KeyboardInterrupt) as exc:
        failures.append(exc)
    finally:
        if requested:
            try:
                shell("perfetto", f"--attach={run}", "--stop", limit=5)
            except (Exception, KeyboardInterrupt) as exc:
                row["cleanupUnconfirmed"] = True
                failures.append(exc)
        try:
            shell("am", "force-stop", PACKAGE, limit=4)
            if requested:
                legacy.command(adb + ["pull", remote, trace], timeout=remaining(start, 60, reserve=3))
                require(trace.stat().st_size, "Empty trace")
                if not row.get("cleanupUnconfirmed"):
                    shell("rm", remote, limit=3)
        except (Exception, KeyboardInterrupt) as exc:
            row["cleanupUnconfirmed"] = True
            failures.append(exc)
    row["elapsedSeconds"] = monotonic() - start
    if trace.is_file():
        row["traceSha256"] = sha256(trace)
    if failures:
        (folder / "error.log").write_text("\n".join(map(repr, failures)), encoding="utf-8")
        raise failures[0]
    require(row["elapsedSeconds"] < 240, "Cleanup deadline exceeded")
    save_fixture(subprocess.CompletedProcess(process.args, process.returncode, log.read_text(encoding="utf-8"), ""),
                 row, folder)


def capture(profile, kind):
    hashes = verified_build()
    fingerprint = inputs()
    previous, _ = next_slot(LOCAL, profile, kind, hashes, fingerprint)
    require(legacy.read(RECEIPTS / "preflight.json")["inputs"] == fingerprint, "Stale preflight")
    config = (HERE / ("qualify.pbtxt" if kind == "qualify" else "trace.pbtxt")).read_text(encoding="utf-8")
    check_config(config, kind)
    for target in (legacy.PROFILES if kind == "timed" else [profile]):
        verify_visuals(target, hashes)
    if kind == "timed":
        require(len(previous) >= 2, "Both qualifications required")
        for item in previous[:2]:
            require(not analyze(item, LOCAL / item["runId"])["coverageErrors"], "Qualification failed")
    adb, hardware = install_pair(profile, True, hashes)
    while True:
        previous = ledger(LOCAL)
        facts = prepare_device(profile, adb, hardware, hashes, previous)
        require(inputs() == fingerprint, "Analysis or configuration changed")
        row = reserve(LOCAL, profile, kind, hashes, fingerprint)
        start = monotonic()
        folder = LOCAL / row["runId"]
        row.update(facts, qualified=False)
        try:
            folder.mkdir()
            print("Reserved", row["slot"], profile, kind, row["scene"], flush=True)
            record(adb, row, folder, config, start)
            row["status"] = "captured"
            legacy.save(folder / "attempt.json", row)
            result = analyze(row, folder)
            row["qualified"] = not result["coverageErrors"]
            legacy.save(folder / "analysis.json", result)
        except (Exception, KeyboardInterrupt) as exc:
            row["status"] = "interrupted" if isinstance(exc, KeyboardInterrupt) else "failed"
            if folder.exists():
                (folder / "failure.log").write_text(repr(exc), encoding="utf-8")
            raise
        finally:
            if folder.exists():
                legacy.save(folder / "attempt.json", row)
            finish(LOCAL, row)
        require(row["qualified"], "Incomplete evidence. Review this slot before proceeding")
        if kind == "qualify" or row["slot"] in (11, 21):
            return


if __name__ == "__main__":
    main()
