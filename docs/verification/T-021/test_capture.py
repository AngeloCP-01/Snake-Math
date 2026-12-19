"""Exercise the shared capture budget without an emulator."""

from concurrent.futures import ThreadPoolExecutor
from contextlib import redirect_stdout
import csv
import hashlib
import io
import json
from pathlib import Path
import subprocess
import tempfile
import threading
from types import SimpleNamespace
import unittest
from unittest.mock import patch
import zipfile

import capture
from test_timing import complete_evidence


class FakeAdb:
    def __init__(self):
        self.profile = "phone"
        self.backend = "GLES: Google (ATI Technologies Inc.), Android Emulator OpenGL ES Translator"
        self.extra_target = ""
        self.launches = []
        self.stops = []
        self.removed = []
        self.fail_launches = set()
        self.instrument = None
        self.hashes = {}
        self.ticks = 1000.0

    def command(self, args, *, timeout=15, check=True, input=None):
        args = list(map(str, args))
        if args[1:] == ["devices"]:
            return SimpleNamespace(stdout="List of devices attached\nemulator-5554\tdevice\n" + self.extra_target)
        if args[1:4] == ["-s", "emulator-5554", "pull"]:
            Path(args[-1]).write_bytes(args[-2].encode())
            return SimpleNamespace(stdout="", stderr="", returncode=0)
        assert args[1:4] == ["-s", "emulator-5554", "shell"], args
        command = tuple(args[4:])
        phone = self.profile == "phone"
        replies = {
            ("getprop", "ro.boot.qemu.avd_name"): "Pixel_6_Pro_API_34" if phone else "Pixel_Tablet",
            ("getprop", "ro.build.version.sdk"): "34" if phone else "36",
            ("getprop", "ro.build.fingerprint"): f"fingerprint-{self.profile}",
            ("wm", "size"): "Physical size: " + ("1440x3120" if phone else "2560x1600"),
            ("dumpsys", "display"): "mActiveSfDisplayMode=DisplayMode{vsyncRate=60.000004}",
            ("dumpsys", "SurfaceFlinger", "--latency"): "16666666\n",
            ("dumpsys", "SurfaceFlinger"): self.backend,
            ("pm", "path", "com.acp.snakemath"): "package:/installed/debug.apk",
            ("pm", "path", "com.acp.snakemath.test"): "package:/installed/companion.apk",
        }
        status = 0
        if command in replies:
            output = replies[command]
        elif command[0] == "sha256sum":
            output = self.hashes[Path(command[1]).stem] + "  " + command[1]
        elif command[:2] == ("am", "instrument"):
            run = command[command.index("smRunId") + 1]
            assert command[command.index("smRendererMode") + 1] == "canvas_mesh"
            assert command[command.index("smMeshPlacement") + 1] == "wrap_xy"
            assert command[command.index("smMeshProfile") + 1] == self.profile
            self.launches.append(run)
            if self.instrument:
                self.instrument(timeout)
            status = int(len(self.launches) in self.fail_launches)
            output = "FAILURES!!!" if status else "OK (1 test)"
        elif command[:3] == ("run-as", "com.acp.snakemath", "cat"):
            assert command[3] == f"files/t021/{self.launches[-1]}.json"
            output = json.dumps(dict(runId=self.launches[-1], profile=self.profile, mode="canvas_mesh",
                                     placement="wrap_xy", status=("failed" if len(self.launches)
                                     in self.fail_launches else "passed"), columns=12 if phone else 20, rows=16))
        elif "--stop" in command:
            self.stops.append(command[-2].removeprefix("--attach="))
            output = ""
        elif command[0] == "rm":
            self.removed.append(command[-1])
            output = ""
        elif command[0] == "perfetto" or command[:2] == ("am", "force-stop"):
            output = ""
        else:
            raise AssertionError(f"Unexpected command: {command!r}")
        return SimpleNamespace(stdout=output, stderr="", returncode=status)


class CaptureTestCase(unittest.TestCase):
    def setUp(self):
        stdout = redirect_stdout(io.StringIO())
        stdout.__enter__()
        self.addCleanup(stdout.__exit__, None, None, None)
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        historical = self.root / "T-020"
        historical.mkdir()
        self.sentinel = historical / "receipt.json"
        self.sentinel.write_bytes(b"historical")
        self.config = historical / "trace.pbtxt"
        self.config.write_text("duration_ms: 225000")
        self.local = self.root / "T-021" / "local"
        self.receipt = self.root / "T-021" / "receipts" / "build.json"
        self.receipt.parent.mkdir(parents=True)
        self.apks = {name: self.root / (name + ".apk") for name in ("debug", "companion", "release")}
        for name, apk in self.apks.items():
            apk.write_bytes(name.encode())
        self.adb = FakeAdb()
        self.build = {name: hashlib.sha256(path.read_bytes()).hexdigest() for name, path in self.apks.items()}
        self.adb.hashes = self.build.copy()
        self.legacy = capture.t020_helpers()
        self.write_build_receipt()
        self.patch(capture, "LOCAL", self.local)
        self.patch(capture, "BUILD_RECEIPT", self.receipt)
        self.patch(capture, "HISTORICAL", historical)
        self.patch(capture, "checked_processor", lambda: None)
        self.patch(capture, "wall_time", lambda: self.adb.ticks)
        self.patch(capture, "monotonic", lambda: self.adb.ticks)
        self.patch(self.legacy, "APK", self.apks)
        self.patch(self.legacy, "command", self.adb.command)
        self.patch(self.legacy, "adb_path", lambda: Path("adb"))

    def patch(self, obj, key, value):
        change = patch.object(obj, key, value, create=True)
        change.start()
        self.addCleanup(change.stop)

    def write_build_receipt(self):
        self.receipt.write_text(json.dumps(dict(apk=self.build, status="passed",
                                                traceConfigSha256=hashlib.sha256(self.config.read_bytes()).hexdigest())))

    def capture_phone(self):
        return capture.capture("phone", True)

    def attempts(self):
        return capture.load_attempts(self.local)


class CaptureTest(CaptureTestCase):
    def publish_consumed_slots(self, overrides=None):
        slots = {("phone", 1): "T021-0000000000000001", ("phone", 2): "T021-0000000000000002",
                 ("tablet", 1): "T021-0000000000000003", ("tablet", 2): "T021-0000000000000004"}
        slots.update(overrides or {})
        runs = [dict(profile=profile, repeat=repeat, runId=run, status="captured")
                for (profile, repeat), run in slots.items()]
        (self.receipt.parent / "summary.json").write_text(json.dumps(dict(consumedSlots=4, runs=runs)))

    def test_published_slots_prevent_capture_on_a_fresh_checkout(self):
        self.publish_consumed_slots()
        self.assertFalse(self.local.exists())
        with self.assertRaisesRegex(ValueError, "previously reported"):
            self.capture_phone()
        self.assertEqual(self.adb.launches, [])
        self.assertFalse((self.local / "attempts.json").exists())

    def test_published_slots_prevent_capture_with_a_stale_ledger_subset(self):
        self.capture_phone()
        self.publish_consumed_slots({slot: row["runId"] for slot, row in self.attempts().items()})
        self.adb.profile = "tablet"
        with self.assertRaisesRegex(ValueError, "previously reported"):
            capture.capture("tablet", True)
        self.assertEqual(len(self.adb.launches), 2)

    def test_published_slot_binding_is_checked_even_when_run_ids_match(self):
        self.capture_phone()
        self.adb.profile = "tablet"
        capture.capture("tablet", True)
        slots = {slot: row["runId"] for slot, row in self.attempts().items()}
        slots["phone", 1], slots["phone", 2] = slots["phone", 2], slots["phone", 1]
        self.publish_consumed_slots(slots)
        with self.assertRaisesRegex(ValueError, "previously reported"):
            capture.capture("tablet", True)
        self.assertEqual(len(self.adb.launches), 4)

    def test_remaining_public_moves_prevent_capture_without_summary_or_ledger(self):
        (self.receipt.parent / "moves.csv").write_text("profile,repeat,runId\nphone,1,T021-0000000000000001\n")
        with self.assertRaisesRegex(ValueError, "moves.*summary"):
            self.capture_phone()
        self.assertEqual(self.adb.launches, [])

    def test_wrong_profile_fails_before_consuming_a_slot(self):
        with self.assertRaisesRegex(ValueError, "Wrong emulator AVD"):
            capture.capture("tablet", True)
        self.assertEqual(self.attempts(), {})
        self.assertEqual(self.adb.launches, [])

    def test_studio_visibility_confirmation_is_required(self):
        with self.assertRaisesRegex(ValueError, "Studio Running Devices"):
            capture.capture("phone", False)

    def test_software_graphics_fallback_fails_before_consuming_a_slot(self):
        self.adb.backend = "GLES: Google, SwiftShader Device (Subzero)"
        with self.assertRaisesRegex(ValueError, "software graphics"):
            self.capture_phone()
        self.assertEqual(self.attempts(), {})
        self.assertEqual(self.adb.launches, [])

    def test_additional_physical_target_is_rejected(self):
        self.adb.extra_target = "physical-phone\tdevice\n"
        with self.assertRaisesRegex(ValueError, "sole connected"):
            self.capture_phone()
        self.assertEqual(self.adb.launches, [])

    def test_installed_stale_companion_is_rejected(self):
        self.adb.hashes["companion"] = "0" * 64
        with self.assertRaisesRegex(ValueError, "Installed companion"):
            self.capture_phone()
        self.assertEqual(self.attempts(), {})
        self.assertEqual(self.adb.launches, [])

    def test_changed_local_build_is_rejected(self):
        self.apks["release"].write_bytes(b"changed release")
        with self.assertRaisesRegex(ValueError, "verified build"):
            self.capture_phone()
        self.assertEqual(self.adb.launches, [])

    def test_four_slots_survive_reruns_and_retain_failed_attempt(self):
        self.adb.fail_launches = {1}
        self.capture_phone()
        self.adb.profile = "tablet"
        capture.capture("tablet", True)
        results = self.attempts()
        self.assertEqual(set(results), {("phone", 1), ("phone", 2), ("tablet", 1), ("tablet", 2)})
        self.assertEqual(len(self.adb.launches), 4)
        self.assertEqual(len(set(self.adb.launches)), 4)
        self.assertEqual(self.adb.stops, self.adb.launches)
        failed = results["phone", 1]
        self.assertEqual(failed["status"], "failed")
        self.assertIn("traceSha256", failed)
        self.assertTrue((self.local / failed["runId"] / "fixture.json").is_file())
        # Neither consumed profile is probed again, even while the other AVD is running.
        self.publish_consumed_slots({slot: row["runId"] for slot, row in results.items()})
        self.capture_phone()
        capture.capture("tablet", True)
        self.assertEqual(results, self.attempts())
        self.assertEqual(len(self.adb.launches), 4)
        self.assertEqual(self.sentinel.read_bytes(), b"historical")

    def test_same_build_required_across_profiles(self):
        self.capture_phone()
        self.adb.profile = "tablet"
        self.apks["debug"].write_bytes(b"debug replacement")
        self.build["debug"] = hashlib.sha256(b"debug replacement").hexdigest()
        self.write_build_receipt()
        self.adb.hashes = self.build.copy()
        with self.assertRaisesRegex(ValueError, "same APK pair"):
            capture.capture("tablet", True)
        self.assertEqual(len(self.adb.launches), 2)

    def test_existing_runs_without_ledger_prevent_capture(self):
        self.capture_phone()
        (self.local / "attempts.json").unlink()
        with self.assertRaisesRegex(ValueError, "without its shared ledger"):
            self.capture_phone()
        self.assertEqual(len(self.adb.launches), 2)

    def test_stale_existing_ledger_cannot_reopen_a_consumed_slot(self):
        self.capture_phone()
        path = self.local / "attempts.json"
        rows = json.loads(path.read_bytes())
        path.write_text(json.dumps(rows[1:]))
        with self.assertRaisesRegex(ValueError, "Run evidence is missing from the shared ledger"):
            self.capture_phone()
        self.assertEqual(len(self.adb.launches), 2)

    def test_reservation_without_a_run_folder_remains_consumed(self):
        attempts = self.capture_interrupted_before_run_folder()
        self.adb.ticks += 240
        self.capture_phone()
        recovered = self.attempts()["phone", 1]
        self.assertEqual(recovered["runId"], attempts["phone", 1]["runId"])
        self.assertEqual(recovered["status"], "interrupted")
        self.assertEqual(len(self.adb.launches), 1)

    def capture_interrupted_before_run_folder(self):
        original = capture._save_ledger

        def reserve_and_exit(local, attempts):
            original(local, attempts)
            raise InterruptedError("Lost owner after syncing the reservation")

        with patch.object(capture, "_save_ledger", reserve_and_exit):
            with self.assertRaises(InterruptedError):
                self.capture_phone()
        attempts = self.attempts()
        self.assertFalse((self.local / attempts["phone", 1]["runId"]).exists())
        return attempts

    def test_duplicate_slot_in_ledger_prevents_capture(self):
        self.capture_phone()
        path = self.local / "attempts.json"
        rows = json.loads(path.read_bytes())
        path.write_text(json.dumps([*rows, {**rows[0], "runId": "T021-5555555555555555"}]))
        with self.assertRaisesRegex(ValueError, "duplicated T-021 ledger slots"):
            self.capture_phone()
        self.assertEqual(len(self.adb.launches), 2)

    def test_live_owner_excludes_a_second_launch(self):
        started, release = threading.Event(), threading.Event()

        def block_instrumentation(_):
            started.set()
            self.assertTrue(release.wait(5))

        self.adb.instrument = block_instrumentation
        with ThreadPoolExecutor(max_workers=1) as pool:
            first = pool.submit(self.capture_phone)
            try:
                self.assertTrue(started.wait(2), "First owner never launched")
                with self.assertRaisesRegex(ValueError, "capture owner"):
                    self.capture_phone()
                self.assertEqual(len(self.adb.launches), 1)
            finally:
                release.set()
            first.result()
        self.assertEqual(len(self.adb.launches), 2)

    def test_interrupted_slot_remains_consumed_after_restart(self):
        class ProcessLost(BaseException):
            pass

        def abort(_):
            raise ProcessLost()

        self.adb.instrument = abort
        with self.assertRaises(ProcessLost):
            self.capture_phone()
        first = self.attempts()["phone", 1]
        self.assertEqual(first["status"], "started")
        with self.assertRaisesRegex(ValueError, "remaining capture window"):
            self.capture_phone()
        self.assertEqual(len(self.adb.launches), 1)
        self.adb.ticks += 240
        self.adb.instrument = None
        self.capture_phone()
        self.assertEqual(self.attempts()["phone", 1]["status"], "interrupted")
        self.assertEqual(self.attempts()["phone", 2]["status"], "captured")
        self.assertEqual(len(self.adb.launches), 2)

    def test_unconfirmed_recorder_stop_preserves_remote_trace(self):
        original = self.adb.command

        def command(args, **kwargs):
            result = original(args, **kwargs)
            if "--stop" in args:
                result.returncode = 1
            return result

        self.patch(self.legacy, "command", command)
        with self.assertRaisesRegex(ValueError, "remaining capture window"):
            self.capture_phone()
        row = self.attempts()["phone", 1]
        self.assertEqual(row["status"], "failed")
        self.assertIn("traceSha256", row)
        self.assertEqual(self.adb.removed, [])
        self.assertEqual(len(self.adb.launches), 1)

    def test_restart_reconciles_terminal_receipt_written_before_ledger(self):
        self.interrupt_final_ledger_write()
        self.capture_phone()
        self.assertEqual(self.attempts()["phone", 1]["status"], "captured")
        self.assertEqual(len(self.adb.launches), 2)

    def test_restart_rejects_terminal_receipt_with_changed_trace(self):
        row = self.interrupt_final_ledger_write()
        trace = self.local / row["runId"] / "replay.pftrace"
        trace.write_bytes(b"changed trace")
        self.adb.ticks += 240
        self.capture_phone()
        self.assertEqual(self.attempts()["phone", 1]["status"], "interrupted")
        self.assertEqual(len(self.adb.launches), 2)

    def interrupt_final_ledger_write(self):
        original = capture._save_ledger

        def lose_owner_after_receipt(local, attempts):
            if attempts["phone", 1]["status"] == "captured":
                raise InterruptedError("Lost owner after saving terminal receipt")
            original(local, attempts)

        with patch.object(capture, "_save_ledger", lose_owner_after_receipt):
            with self.assertRaises(InterruptedError):
                self.capture_phone()
        row = self.attempts()["phone", 1]
        self.assertEqual(row["status"], "started")
        self.assertEqual(len(self.adb.launches), 1)
        return row

    def test_cleanup_gets_only_time_left_in_attempt(self):
        def time_out(timeout):
            self.assertLessEqual(timeout, 222)
            self.adb.ticks += 221
            raise subprocess.TimeoutExpired("instrumentation", timeout)

        original = self.adb.command

        def command(args, **kwargs):
            if "--stop" in args:
                self.adb.ticks += 5
            if "pull" in args:
                self.assertEqual(kwargs["timeout"], 12)
            return original(args, **kwargs)

        self.adb.instrument = time_out
        self.patch(self.legacy, "command", command)
        self.capture_phone()
        self.assertEqual(self.adb.stops, self.adb.launches)
        self.assertTrue(all(row["status"] == "failed" for row in self.attempts().values()))

    def test_trace_hashing_follows_device_cleanup(self):
        original = self.legacy.sha256

        def slow_trace_hash(path):
            if path.name == "replay.pftrace":
                run = path.parent.name
                self.assertIn(f"/data/misc/perfetto-traces/{run}.pftrace", self.adb.removed)
                self.adb.ticks += 241
            return original(path)

        self.patch(self.legacy, "sha256", slow_trace_hash)
        self.capture_phone()
        self.assertTrue(all(row["status"] == "captured" for row in self.attempts().values()))
        self.assertTrue(all(row["elapsedSeconds"] < 240 for row in self.attempts().values()))

    def test_recorder_start_fits_natural_stop_within_the_attempt(self):
        original = self.adb.command

        def command(args, **kwargs):
            if "force-stop" in args or any(str(arg).startswith("--detach=") for arg in args):
                self.assertLessEqual(kwargs["timeout"], 5)
            return original(args, **kwargs)

        self.patch(self.legacy, "command", command)
        self.capture_phone()
        self.assertEqual(len(self.adb.launches), 2)

    def test_fixture_bytes_are_bound_to_the_attempt(self):
        self.capture_phone()
        row = self.attempts()["phone", 1]
        fixture = self.local / row["runId"] / "fixture.json"
        self.assertEqual(row.get("fixtureSha256"), hashlib.sha256(fixture.read_bytes()).hexdigest())

    def test_missing_or_duplicated_result_does_not_complete_the_series(self):
        results = [dict(profile=profile, repeat=repeat, runId=f"T021-{i:016x}", status="captured", apk=self.build)
                   for i, (profile, repeat) in enumerate((("phone", 1), ("phone", 2), ("tablet", 1), ("tablet", 2)))]
        complete = capture.complete_series
        self.assertFalse(complete(results[:3]))
        self.assertFalse(complete(results[:3] + [results[2]]))
        self.assertFalse(complete(results + [results[0]]))
        self.assertTrue(complete(results))

    def test_verify_build_rejects_replay_and_timing_markers_in_release(self):
        marker_sets = {
            "debug": (b"canvas_mesh", b"smMeshWork", b"SM.mesh req=", b"ClassicMeshDrawing",
                      b"ClassicMeshRoute;", b"ClassicMeshBuffer;", b"ClassicMeshChunk;",
                      b"smRendererMode", b"smRunId", b"SM.move.facts ", b"SM.board.pose "),
            "companion": (b"ClassicMeshReplayTest", b"twoMeasuredLaps", b"T021-", b"clock-start", b"clock-end",
                          b"incomingStartMs", b"outgoingStartMs", b"smMeshPlacement", b"smMeshProfile"),
        }
        for name, apk in self.apks.items():
            with zipfile.ZipFile(apk, "w") as archive:
                archive.writestr("classes.dex", b"\0".join(marker_sets.get(name, (b"unrelated",))))
        capture.check_dex(self.apks)
        for marker in (b"ClassicMeshReplayTest", b"clock-start", b"clock-end", b"SM.t021."):
            with self.subTest(marker=marker):
                with zipfile.ZipFile(self.apks["release"], "w") as archive:
                    archive.writestr("classes.dex", marker)
                with self.assertRaisesRegex(ValueError, "release DEX"):
                    capture.check_dex(self.apks)


class ReportTest(CaptureTestCase):
    # Exercise the saved-evidence boundary with synthetic candidate tables in
    # place of a large binary Perfetto trace.
    def report_fixture(self):
        self.capture_phone()
        attempts = self.attempts()
        _, fixture, events, frames = complete_evidence()
        for repeat in (1, 2):
            row = attempts["phone", repeat]
            row["elapsedSeconds"] = 90
            folder = self.local / row["runId"]
            (folder / "fixture.json").write_text(json.dumps(fixture | {"runId": row["runId"]}))
            row["fixtureSha256"] = hashlib.sha256((folder / "fixture.json").read_bytes()).hexdigest()
            (folder / "attempt.json").write_text(json.dumps(row))
        capture._save_ledger(self.local, attempts)
        for profile, api, size in (("phone", 34, "1440x3120"), ("tablet", 36, "2560x1600")):
            (self.receipt.parent / f"{profile}-connected.json").write_text(json.dumps(dict(
                profile=profile, api=api, nativeResolution=size, studioVisible=True, soleTarget=True,
                gradleExit=0, apk={key: self.build[key] for key in ("debug", "companion")},
                tests=1, passed=1, errors=0, failures=[], optInSkipped=[],
            )))

        def saved_trace_tables(_, trace, sql, output):
            run = trace.parent.name
            table = [
                {key: value.replace(fixture["runId"], run) if isinstance(value, str) else value
                 for key, value in entry.items()}
                for entry in (events if sql == "events.sql" else frames)
            ]
            if sql == "frames.sql" and run == attempts["phone", 1]["runId"]:
                table[0]["loss"] = 1
            return table

        self.patch(capture, "query", saved_trace_tables)
        return attempts

    def publish(self):
        capture.report()
        summary = json.loads((self.receipt.parent / "summary.json").read_bytes())
        with (self.receipt.parent / "moves.csv").open(newline="", encoding="utf-8") as stream:
            rows = list(csv.DictReader(stream))
        return summary, rows

    def test_report_with_missing_ledger_preserves_published_receipts(self):
        if not callable(getattr(capture, "report", None)):
            self.fail("The report entry point does not exist")
        published = self.receipt.parent / "summary.json"
        published.write_bytes(b"published")
        with self.assertRaisesRegex(ValueError, "local attempt ledger"):
            capture.report()
        self.assertEqual(published.read_bytes(), b"published")

    def test_report_preserves_observed_rows_even_when_trace_loss_disqualifies_repeat(self):
        self.report_fixture()
        summary, rows = self.publish()
        self.assertEqual(len(rows), 768)
        self.assertEqual(summary["attributionEligibleRows"], 192)
        self.assertEqual(summary["commonConclusion"]["status"], "incomplete")
        self.assertEqual(summary["runs"][0]["measuredRows"], 192)
        self.assertEqual(summary["runs"][0]["markerCounts"]["SM.move.facts"], 288)
        self.assertEqual(summary["runs"][0]["stageBounds"]["handoff_to_presentation"]["p95BoundsNs"],
                         [2_000_000, 3_000_000])
        self.assertEqual(summary["runs"][1]["classification"]["dominant"], "deadline_to_publication")
        self.assertEqual((rows[0]["head"], rows[191]["head"]), ("97", "288"))
        self.assertEqual(rows[0]["timingComplete"], "True")
        self.assertEqual(rows[0]["attributionEligible"], "False")
        self.assertIn("trace loss", rows[0]["coverageErrors"])
        self.assertEqual(rows[192]["attributionEligible"], "True")
        self.assertEqual(rows[384]["courseTransition"], "1")
        self.assertEqual(rows[384]["timingComplete"], "False")
        self.assertEqual(rows[384]["slowFlagAmbiguous"], "True")
        self.assertIn("no reserved capture", rows[384]["coverageErrors"])
        self.assertNotIn("fingerprint-phone", json.dumps(summary))
        self.assertNotIn("emulator-5554", json.dumps(summary))

    def test_report_rejects_changed_fixture_before_touching_published_output(self):
        attempts = self.report_fixture()
        first = self.local / attempts["phone", 1]["runId"] / "fixture.json"
        first.write_bytes(first.read_bytes() + b"\n")
        published = self.receipt.parent / "summary.json"
        previous = b'{"runs": []}'
        published.write_bytes(previous)
        invoke = getattr(capture, "report", None)
        self.assertTrue(callable(invoke), "The report entry point does not exist")
        with self.assertRaisesRegex(ValueError, "fixture.json hash"):
            invoke()
        self.assertEqual(published.read_bytes(), previous)

    def test_report_rejects_unbound_connected_suite(self):
        self.report_fixture()
        path = self.receipt.parent / "phone-connected.json"
        connected = json.loads(path.read_bytes())
        connected["apk"]["companion"] = "0" * 64
        path.write_text(json.dumps(connected))
        invoke = getattr(capture, "report", None)
        self.assertTrue(callable(invoke), "The report entry point does not exist")
        with self.assertRaisesRegex(ValueError, "connected receipt"):
            invoke()
        self.assertFalse((self.receipt.parent / "moves.csv").exists())

    def fail_summary_publication(self):
        summary = self.receipt.parent / "summary.json"
        refused = PermissionError("Summary destination is locked")
        replace = Path.replace

        def locked_summary(path, target):
            if target == summary:
                raise refused
            return replace(path, target)

        with patch.object(Path, "replace", locked_summary):
            with self.assertRaises(PermissionError) as failure:
                capture._publish_report({"runs": [{"runId": "new"}]}, [{"runId": "new"}])
        self.assertIs(failure.exception, refused)

    def test_failed_summary_replacement_restores_published_pair(self):
        moves = self.receipt.parent / "moves.csv"
        summary = self.receipt.parent / "summary.json"
        moves.write_bytes(b"runId\r\nold\r\n")
        summary.write_bytes(b'{"runs": [{"runId": "old"}]}\r\n')

        self.fail_summary_publication()

        self.assertEqual(moves.read_bytes(), b"runId\r\nold\r\n")
        self.assertEqual(summary.read_bytes(), b'{"runs": [{"runId": "old"}]}\r\n')

    def test_failed_initial_summary_publication_leaves_no_receipts(self):
        self.fail_summary_publication()

        self.assertFalse((self.receipt.parent / "moves.csv").exists())
        self.assertFalse((self.receipt.parent / "summary.json").exists())


if __name__ == "__main__":
    unittest.main()
