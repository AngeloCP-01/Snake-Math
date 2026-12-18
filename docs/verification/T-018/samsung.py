"""Own the selected phone's diagnosis budget, package replacement, and restoration."""

import argparse
from contextlib import contextmanager
import math
import os
from pathlib import Path
import re
import subprocess
import time
from uuid import uuid4

from analyze import read
from capture import PROBE_ROUTES, capture, import_probe_row, save, sixty_hz
from inspect_release import HERE, PROJECT, checked_identity, sha, visit_folder, write
from verify_run import PLACEMENTS, SAMSUNG, TARGETS, VIVO, require

PACKAGES = {"debug": "com.acp.snakemath", "companion": "com.acp.snakemath.test"}
# T-017 spent at most 32 seconds above a 215-second run. Allow 26 seconds of
# setup, transfers, and retry margin for each shorter 80-second slot.
DIAGNOSIS_SLOT_SECONDS = 106
PROBE_SLOT_SECONDS = 66
PROBE_LIMIT_SECONDS = 360


def phase_timeout(seconds_left, slots, slot_seconds=DIAGNOSIS_SLOT_SECONDS):
    slack = seconds_left - slots * slot_seconds
    require(slack > 1, "The phase check and remaining runs cannot fit")
    return slack - 1


class VisitBudget:
    def __init__(self, visit, elapsed=0, reserve=180, limit=None):
        require(visit in (1, 2) and elapsed >= 0 and reserve >= 180, "Invalid visit budget")
        self.visit, self.elapsed, self.reserve = visit, elapsed, reserve
        maximum = {1: 1200, 2: 2400}[visit]
        self.total = maximum if limit is None else limit
        require(0 < self.total <= maximum, "Visit limit exceeds the approved cap")

    @property
    def capture_cutoff(self):
        return self.total - self.reserve

    @property
    def preplay_cutoff(self):
        return self.capture_cutoff - 720 if self.visit == 2 else None

    def left(self, delta, stage):
        limit = {"capture": self.capture_cutoff, "restore": self.total, "preplay": self.preplay_cutoff}[stage]
        return max(0, limit - self.elapsed - delta)


def charged_elapsed(previous, wall_now):
    recorded = previous.get("activeSeconds", 0)
    segment_start = previous.get("segmentStarted")
    if segment_start is None:
        return recorded
    return max(recorded, previous["segmentBase"] + max(0, wall_now - segment_start))


def entry_stage(previous):
    if not previous:
        return "new"
    if previous.get("restorationPending"):
        return "restore"
    require(not previous.get("armedRuns") and previous.get("status") != "captured",
            "The diagnosis visit already used its capture slots")
    if previous.get("original"):
        events = previous.get("events") or []
        require(events and events[-1].get("restorationVerified") is True,
                "Verify restoration before retrying setup")
    return "retry setup"


def diagnostic_rows(prefix, target=SAMSUNG):
    require(re.fullmatch(r"[A-Za-z0-9_-]{1,27}", prefix), "Invalid run prefix")
    routes = list(PLACEMENTS)
    return [
        dict(serial=target.alias, visit=1, role="diagnosis", capturePass=index // 4 + 1, slot=index + 1,
             runId=f"{prefix}-{index+1}", mode="reference", scenario="replay", seconds=80,
             chunkSeconds=7, replayRoute=route)
        for index, route in enumerate(routes + routes[::-1])
    ]


def probe_rows(prefix):
    return [import_probe_row(f"{prefix}-{slot}", slot) for slot in range(1, len(PROBE_ROUTES) + 1)]


@contextmanager
def single_writer(path):
    with path.open("a+b") as file:
        if file.tell() == 0:
            file.write(b"0")
            file.flush()
        file.seek(0)
        if os.name == "nt":
            import msvcrt
            msvcrt.locking(file.fileno(), msvcrt.LK_NBLCK, 1)
            try:
                yield
            finally:
                file.seek(0)
                msvcrt.locking(file.fileno(), msvcrt.LK_UNLCK, 1)
        else:
            import fcntl
            fcntl.flock(file.fileno(), fcntl.LOCK_EX | fcntl.LOCK_NB)
            try:
                yield
            finally:
                fcntl.flock(file.fileno(), fcntl.LOCK_UN)


class Phone:
    def __init__(self, serial, time_left, event, target=SAMSUNG):
        require(re.fullmatch(r"[A-Za-z0-9._:-]+", serial) and not serial.startswith("emulator-")
                and serial not in {item.alias for item in TARGETS.values()}, "Set the private phone transport binding")
        self.serial, self.time_left, self.event = serial, time_left, event
        self.target = target

    def adb(self, *args, timeout=8, log=None):
        self.event("adb", command=list(args[:3]))
        left = self.time_left()
        if left <= 1:
            raise TimeoutError("Phone command would exceed the current cutoff")
        try:
            result = subprocess.run(["adb", "-s", self.serial, *args], capture_output=True, text=True,
                                    timeout=min(timeout, left - 1))
        except subprocess.TimeoutExpired as error:
            if log is not None:
                partial = b"".join(part or b"" for part in (error.stdout, error.stderr)).decode("utf-8", "replace")
                log.write_text(partial.replace(self.serial, self.target.alias) + "\nADB timeout\n", encoding="utf-8")
            raise TimeoutError(f"{self.target.model} command timed out: {' '.join(args[:3])}") from None
        output = (result.stdout + result.stderr).replace(self.serial, self.target.alias).strip()
        if log is not None:
            log.write_text(output + "\n", encoding="utf-8")
        if result.returncode:
            raise RuntimeError(f"ADB command failed: {output[:300]}")
        return output

    def identify(self):
        require(self.adb("get-serialno") == self.target.alias and
                self.adb("shell", "getprop", "ro.product.model") == self.target.model, "Phone identity mismatch")

    def installed_package(self, package):
        value = self.adb("shell", "pm", "path", package)
        require(re.fullmatch(r"package:/data/app/[^\s]+/base\.apk", value),
                f"Cannot restore {package} from a unique installed base APK")
        path = value.removeprefix("package:")
        digest_line = self.adb("shell", "sha256sum", path).split()
        require(digest_line and re.fullmatch("[a-f0-9]{64}", digest_line[0]), "Invalid installed digest")
        return dict(path=path, sha256=digest_line[0])

    def installed(self):
        return {name: self.installed_package(package) for name, package in PACKAGES.items()}

    def setting(self, key):
        value = self.adb("shell", "settings", "get", "system", key)
        require(re.fullmatch(r"null|\d+(?:\.\d+)?", value), f"Unreadable starting {key}")
        return value

    def set_setting(self, key, value):
        if value == "null":
            self.adb("shell", "settings", "delete", "system", key)
        else:
            self.adb("shell", "settings", "put", "system", key, value)
        require(self.setting(key) == value, f"Setting did not read back: {key}")

    def backup(self, destination):
        installed = self.installed()
        backups = {}
        for kind, item in installed.items():
            path = destination / f"{kind}.apk"
            require(not path.exists(), f"Backup already exists for {kind}")
            self.adb("pull", item["path"], str(path), timeout=30)
            require(sha(path) == item["sha256"], f"Backup digest differs for {kind}")
            backups[kind] = dict(path=path.relative_to(PROJECT).as_posix(), sha256=item["sha256"])
        return backups

    def switch(self, target, on_install=lambda _: None):
        require(set(PACKAGES) <= target.keys(), "Both restorable APKs are required")
        for kind in PACKAGES:
            require(sha(PROJECT / target[kind]["path"]) == target[kind]["sha256"], f"Invalid {kind} backup or archive")
        before = self.installed()
        for kind in PACKAGES:
            if before[kind]["sha256"] != target[kind]["sha256"]:
                start = time.monotonic()
                output = self.adb("install", "-r", str(PROJECT / target[kind]["path"]), timeout=55)
                require("Success" in output.splitlines(), f"Failed install of {kind}")
                on_install(time.monotonic() - start)
        actual = self.installed()
        require(all(actual[k]["sha256"] == target[k]["sha256"] for k in PACKAGES), "Installed digests do not match")
        return {kind: apk["sha256"] for kind, apk in actual.items()}

    def restore_package(self, kind, item):
        require(sha(PROJECT / item["path"]) == item["sha256"], f"Invalid {kind} backup")
        package = PACKAGES[kind]
        if self.installed_package(package)["sha256"] != item["sha256"]:
            result = self.adb("install", "-r", str(PROJECT / item["path"]), timeout=55)
            require("Success" in result.splitlines(), f"Failed restoration install of {kind}")
        actual = self.installed_package(package)["sha256"]
        require(actual == item["sha256"], f"Restored APK does not match: {kind}")
        return actual

    def device_context(self):
        display = self.adb("shell", "dumpsys", "display")
        modes = [line.strip() for line in display.splitlines() if "mActiveSfDisplayMode=" in line]
        battery = self.adb("shell", "dumpsys", "battery")
        thermal = self.adb("shell", "dumpsys", "thermalservice")
        power = self.adb("shell", "dumpsys", "power")
        require(battery and thermal and power, "Missing phone device context")
        return dict(modes=modes, battery=battery, thermal=thermal, power=power)


def qualified(visit):
    folder = visit_folder(visit)
    identity = checked_identity(visit)
    qualification = read(folder / "qualification.json")
    ordinary = read(folder / "ordinary-input.json")
    require(qualification["status"] == "passed" and qualification["api"] == 34
            and qualification["studioVisibleConfirmedBy"] == "Dev" and qualification["visit"] == visit
            and qualification["identitySha256"] == sha(folder / "apk-identities.json")
            and qualification["isolationSha256"] == sha(folder / "release-isolation.json")
            and qualification["apks"] == identity["variants"] and ordinary["status"] == "passed"
            and ordinary["apks"] == identity["variants"] and ordinary["queued"] > 0 and ordinary["rejected"] > 0,
            "The exact pair must pass Studio API 34, including ordinary input")
    return identity["variants"]


def restore_state(phone, backups, settings):
    phone.identify()
    errors = []
    installed = {}
    actual = {}
    try:
        phone.adb("shell", "am", "force-stop", PACKAGES["debug"])
    except (OSError, ValueError, RuntimeError, subprocess.SubprocessError) as error:
        errors.append(error)
    for kind in PACKAGES:
        try:
            installed[kind] = phone.restore_package(kind, backups[kind])
        except (OSError, ValueError, RuntimeError, subprocess.SubprocessError) as error:
            errors.append(error)
    for key, value in settings.items():
        try:
            if phone.setting(key) != value:
                phone.set_setting(key, value)
            actual[key] = phone.setting(key)
            require(actual[key] == value, f"Restored setting did not read back: {key}")
        except (OSError, ValueError, RuntimeError, subprocess.SubprocessError) as error:
            errors.append(error)
    if errors:
        raise errors[0]
    return installed, actual


def wait_for_recorders(phone, run_ids):
    recorders = set()
    launch_pending = False
    for run_id in run_ids:
        path = HERE / "local" / run_id / "attempt.json"
        if path.is_file():
            attempt = read(path)
            recorders.update(str(chunk["recorderPid"]) for chunk in attempt["chunks"])
            launch_pending |= attempt.get("recorderLaunchPending", False)
    if not recorders and not launch_pending:
        return
    deadline = time.monotonic() + min(8, phone.time_left())
    quiet = False
    while time.monotonic() < deadline:
        rows = phone.adb("shell", "ps", "-A", "-o", "PID,NAME").splitlines()
        require(rows and rows[0].split() == ["PID", "NAME"], "Cannot verify recorder shutdown")
        processes = [row.split(maxsplit=1) for row in rows[1:]]
        idle = not any(len(fields) == 2 and (launch_pending or fields[0] in recorders)
                       and fields[1].rsplit("/", 1)[-1] == "perfetto" for fields in processes)
        if idle and (quiet or not launch_pending):
            return
        quiet = idle
        time.sleep(min(.25, max(0, deadline - time.monotonic())))
    raise TimeoutError("Phone recorder shutdown is unverified")


def run_diagnosis(serial, *, extend_timeout=False, target=SAMSUNG, limit=None, retry=False, vivo_import_probe=False):
    if vivo_import_probe:
        require(target == VIVO and not retry and limit is None,
                "The Vivo import probe requires the Vivo with its fixed allowance and its own series")
    folder = target.evidence_folder(visit_folder(1), retry)
    local = HERE / "local"
    ledger_path = local / target.ledger_name(retry)
    report_path = HERE / "receipts" / ledger_path.name
    registered = folder / "series.json"
    slot_seconds = DIAGNOSIS_SLOT_SECONDS
    if vivo_import_probe:
        folder = local / "t019"
        ledger_path = folder / "vivo-probe-ledger.json"
        registered = folder / "probe-series.json"
        slot_seconds = PROBE_SLOT_SECONDS
    binding = local / f"{target.key}-binding.json"
    identity = {"alias": target.alias, "model": target.model, "serial": serial}
    require(binding.is_file() and read(binding) == identity, "A verified private phone binding is required")
    folder.mkdir(exist_ok=True)
    with single_writer(local / f"{target.key}-ledger.lock"):
        if target == VIVO and not vivo_import_probe:
            probe_ledger = local / "t019/vivo-probe-ledger.json"
            require(not probe_ledger.is_file() or not read(probe_ledger)["visits"]["1"].get("restorationPending"),
                    "The T-019 Vivo probe still needs recovery")
        if retry:
            previous = read(local / target.ledger_name())["visits"]["1"]
            require(previous["segmentStarted"] is None and previous["events"][-1].get("restorationVerified")
                    and not previous.get("restorationPending"), "Earlier Vivo visit still needs recovery")
        ledger = read(ledger_path) if ledger_path.exists() else {"visits": {}}
        current = ledger["visits"].get("1")
        prior = dict(current or {})
        entry = entry_stage(prior)
        recovery = entry == "restore"
        if vivo_import_probe:
            require(entry in ("new", "restore"), "The T-019 allowance permits one probe visit")
        pair = None if recovery else qualified(1)
        if entry == "new":
            series = dict(visit=1, model=target.model, appSha256=pair["debug"]["sha256"],
                          companionSha256=pair["companion"]["sha256"])
            if vivo_import_probe:
                from trace_import import require_archive_pass
                for prior_retry in (False, True):
                    previous = read(local / target.ledger_name(retry=prior_retry))["visits"]["1"]
                    require(previous["segmentStarted"] is None and not previous.get("restorationPending")
                            and previous["events"][-1].get("restorationVerified") is True,
                            "The preceding Vivo diagnosis still needs recovery")
                series["archiveSha256"] = require_archive_pass(pair)
                rows = probe_rows(f"T019-{uuid4().hex[:12]}")
            else:
                rows = diagnostic_rows(f"T018-{uuid4().hex[:12]}", target)
            write(registered, dict(series, runs=rows))
        elif entry == "retry setup":
            series = read(registered)
            rows = series["runs"]
            require(series["visit"] == 1 and series["model"] == target.model
                    and series["appSha256"] == pair["debug"]["sha256"]
                    and series["companionSha256"] == pair["companion"]["sha256"]
                    and len(rows) == 8 and rows == diagnostic_rows(rows[0]["runId"].rsplit("-", 1)[0], target)
                    and all(not (local / row["runId"]).exists() for row in rows),
                    "Restart requires the same unused series and APKs")
        else:
            rows = []
            if vivo_import_probe:
                require(prior["totalLimitSeconds"] == PROBE_LIMIT_SECONDS
                        and prior["bindingSha256"] == sha(binding)
                        and prior["slotSeconds"] == PROBE_SLOT_SECONDS,
                        "Recovery requires the original Vivo binding, allowance and ledger")
        started = time.monotonic()
        wall_started = time.time()
        elapsed = charged_elapsed(prior, wall_started)
        requested_limit = limit if limit is not None and not recovery else prior.get("totalLimitSeconds")
        if vivo_import_probe:
            requested_limit = PROBE_LIMIT_SECONDS
        budget = VisitBudget(1, elapsed, prior.get("reserveSeconds", 180), requested_limit)
        stage = "restore" if recovery else "capture"
        status = prior["status"] if recovery else "active"
        current = dict(prior, segmentStarted=wall_started, segmentBase=elapsed, status=status,
                       totalLimitSeconds=budget.total)
        if vivo_import_probe and not recovery:
            current.update(bindingSha256=sha(binding), seriesSha256=sha(registered), slotSeconds=slot_seconds,
                           slots=rows, archiveSha256=series["archiveSha256"])
        ledger["visits"]["1"] = current
        def event(action, *details, **fields):
            current["activeSeconds"] = budget.elapsed + time.monotonic() - started
            current["reserveSeconds"] = budget.reserve
            current.setdefault("events", []).append(dict(action=action, details=details,
                                                         at=current["activeSeconds"], **fields))
            save(ledger_path, ledger)
            if not vivo_import_probe:
                raw = ledger_path.read_text(encoding="utf-8").replace(serial, target.alias)
                temp = report_path.with_suffix(".tmp")
                temp.write_text(raw, encoding="utf-8")
                temp.replace(report_path)

        event("begin", entry=entry)
        phone = Phone(serial, lambda: budget.left(time.monotonic() - started, stage), event, target)
        def raise_reserve(seconds):
            budget.reserve = max(budget.reserve, math.ceil(4 * seconds + 50))
            event("restoration reserve updated")

        try:
            if not recovery:
                require(phone.time_left() >= len(rows) * slot_seconds,
                        "The registered runs and transfers cannot fit before another setup")
            phone.identify()
            if not recovery:
                before = phone.device_context()
                if target.key == "vivo":
                    require(target.is_awake(before["power"]), "The Vivo screen must be awake for setup")
                if not target.cap_refresh:
                    require(sixty_hz(before["modes"]), f"{target.model} is not running at the required 60 Hz")
                settings = {key: phone.setting(key) for key in ("peak_refresh_rate", "screen_off_timeout")}
                backups = prior.get("original")
                if backups is None:
                    backup_dir = local / "visit-1" / f"{target.key}-backups-{uuid4().hex[:10]}"
                    backup_dir.mkdir()
                    backups = phone.backup(backup_dir)
                else:
                    installed = phone.installed()
                    require(settings == prior["settings"] and all(
                        installed[kind]["sha256"] == item["sha256"] == sha(PROJECT / item["path"])
                        for kind, item in backups.items()
                    ), "Restored packages or settings changed since the previous setup")
                current.update(original=backups, settings=settings, restorationPending=True)
                event("restoration path verified", context=before)
                if not sixty_hz(before["modes"]):
                    phone.set_setting("peak_refresh_rate", "60.0")
                if extend_timeout and settings["screen_off_timeout"] != "1800000":
                    phone.set_setting("screen_off_timeout", "1800000")
                phone.switch(pair, raise_reserve)
                after = phone.device_context()
                require(sixty_hz(after["modes"]), "The active phone display mode is not 60 Hz")
                if target.key == "vivo":
                    require(target.is_awake(after["power"]), "The Vivo went to sleep before the board check")
                event("setup verified", context=after)
                # Device-specific equivalence runs must pass before timing can be armed.
                from qualify import qualify_phone_board
                qualify_phone_board(phone, folder, timeout=phase_timeout(phone.time_left(), len(rows), slot_seconds))
                event("board phase check passed")
                for index, row in enumerate(rows):
                    if vivo_import_probe:
                        require(sha(registered) == current["seriesSha256"] and sha(binding) == current["bindingSha256"],
                                "Vivo probe register or binding changed before capture")
                        installed = phone.installed()
                        require(qualified(1) == pair and all(installed[kind]["sha256"] == pair[kind]["sha256"]
                                                           for kind in PACKAGES),
                                "Qualified or installed APK changed before capture")
                    left = phone.time_left()
                    require(left >= (len(rows) - index) * slot_seconds,
                            "Remaining runs and transfers cannot fit")
                    current.setdefault("armedRuns", []).append(row["runId"])
                    event("capture", slot=row["slot"], runId=row["runId"])
                    ok = capture(serial, row["runId"], row["mode"], row["scenario"], row["seconds"],
                                 replay_route=row["replayRoute"], role=row["role"],
                                 capture_pass=row["capturePass"], slot=row["slot"],
                                 cutoff=started + budget.capture_cutoff - elapsed, event=event, target=target)
                    event("capture result", slot=row["slot"], runId=row["runId"], passed=ok)
                    require(ok, "Capture failed; registered slot retained")
                current["status"] = "captured"
        except BaseException as error:
            current["status"] = "partial"
            event("visit stopped", error=str(error).replace(serial, target.alias))
            raise
        finally:
            stage = "restore"
            try:
                if current.get("restorationPending"):
                    while True:
                        try:
                            phone.identify()
                            wait_for_recorders(phone, current.get("armedRuns", []))
                            installed, actual = restore_state(phone, current["original"], current["settings"])
                            current["restorationPending"] = False
                            event("restored", installed=installed, settings=actual)
                            break
                        except (OSError, ValueError, RuntimeError, subprocess.SubprocessError) as error:
                            event("restoration interrupted", error=str(error).replace(serial, target.alias))
                            if phone.time_left() < 10:
                                raise
                            time.sleep(min(2, phone.time_left() - 1))
            finally:
                current["segmentStarted"] = None
                event("exit", restorationVerified=not current.get("restorationPending", False))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--visit", type=int, choices=(1, 2), required=True)
    parser.add_argument("--device", choices=TARGETS, default=SAMSUNG.key)
    parser.add_argument("--extend-timeout", action="store_true")
    parser.add_argument("--retry-series", action="store_true")
    parser.add_argument("--vivo-import-probe", action="store_true")
    parser.add_argument("--limit", type=float)
    args = parser.parse_args()
    if args.visit == 2:
        parser.error("Visit two requires a supported diagnosis and a separately qualified candidate pair")
    if args.vivo_import_probe and (args.device != VIVO.key or args.retry_series or args.limit is not None):
        parser.error("The Vivo import probe requires --visit 1 --device vivo and a fixed allowance")
    target = TARGETS[args.device]
    serial = read(HERE / "local" / f"{target.key}-binding.json")["serial"]
    run_diagnosis(serial, extend_timeout=args.extend_timeout, target=target, limit=args.limit, retry=args.retry_series,
                  vivo_import_probe=args.vivo_import_probe)
