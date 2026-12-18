from contextlib import ExitStack
import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import Mock, patch

from capture import sixty_hz
import samsung
from samsung import Phone, VisitBudget, charged_elapsed, diagnostic_rows, entry_stage, restore_state, single_writer, wait_for_recorders
from verify_run import SAMSUNG, VIVO
from trace_import import restored_probe_issues


class SamsungSafetyTest(unittest.TestCase):
    def test_pending_launch_checks_for_an_unrecorded_perfetto_pid_before_restoration(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            folder = root / "local" / "probe"
            folder.mkdir(parents=True)
            (folder / "attempt.json").write_text('{"chunks":[],"recorderLaunchPending":true}', encoding="utf-8")
            phone = Mock()
            phone.time_left.return_value = 15
            phone.adb.side_effect = ["PID NAME\n42 perfetto\n43 some other process",
                                     "PID NAME\n43 some other process",
                                     "PID NAME\n43 some other process"]
            with patch("samsung.HERE", root), patch("samsung.time.sleep"):
                wait_for_recorders(phone, ["probe"])
            self.assertEqual(phone.adb.call_count, 3)

    def test_recorder_check_accepts_other_process_names_with_spaces(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            folder = root / "local" / "run"
            folder.mkdir(parents=True)
            (folder / "attempt.json").write_text('{"chunks":[{"recorderPid":42}]}', encoding="utf-8")
            phone = Mock()
            phone.time_left.return_value = 15
            phone.adb.side_effect = ["PID NAME\n42 perfetto\n9 some other process",
                                     "PID NAME\n42 some other process\n9 another process"]
            with patch("samsung.HERE", root), patch("samsung.time.sleep"):
                wait_for_recorders(phone, ["run"])
            self.assertEqual(phone.adb.call_count, 2)

    def test_wrong_transport_or_model_fails_before_mutation(self):
        phone = Phone("private-test", lambda: 20, Mock())
        for replies in (["wrong-serial"], ["SAMSUNG_SERIAL", "wrong-model"]):
            with self.subTest(replies=replies), patch.object(phone, "adb", side_effect=replies) as adb:
                with self.assertRaises(ValueError):
                    phone.identify()
                self.assertFalse(any("install" in call.args for call in adb.call_args_list))

    def test_no_install_without_both_valid_backups(self):
        phone = Phone("private-test", lambda: 20, Mock())
        with patch.object(phone, "adb") as adb:
            with self.assertRaises(ValueError):
                phone.switch({"debug": {}})
            adb.assert_not_called()

    def test_phone_command_timeout_never_consumes_restoration_reserve(self):
        phone = Phone("private-test", lambda: 3, Mock())
        result = Mock(returncode=0, stdout="done", stderr="")
        with patch("samsung.subprocess.run", return_value=result) as run:
            self.assertEqual(phone.adb("get-state", timeout=55), "done")
            self.assertEqual(run.call_args.kwargs["timeout"], 2)
            phone.time_left = lambda: 1
            with self.assertRaises(TimeoutError):
                phone.adb("get-state")
            self.assertEqual(run.call_count, 1)

    def test_refresh_needs_one_observed_60_hz_mode(self):
        self.assertTrue(sixty_hz(["mActiveSfDisplayMode={vsyncRate=60.0,}"]))
        for modes in ([], ["mActiveSfDisplayMode={vsyncRate=120.0,}"],
                      ["vsyncRate=60.0,", "vsyncRate=120.0,"]):
            self.assertFalse(sixty_hz(modes))

    def test_failed_install_still_restores_both_settings(self):
        class Phone:
            settings = {"peak_refresh_rate": "60.0", "screen_off_timeout": "1800000"}

            def identify(self):
                pass

            def adb(self, *args):
                pass

            def restore_package(self, kind, item):
                if kind == "debug":
                    raise ValueError("Install failed")
                self.companion_restored = True
                return "original"

            def setting(self, key):
                return self.settings[key]

            def set_setting(self, key, value):
                self.settings[key] = value

        phone = Phone()
        starting = {"peak_refresh_rate": "null", "screen_off_timeout": "60000"}
        with self.assertRaisesRegex(ValueError, "Install failed"):
            restore_state(phone, {"debug": {}, "companion": {}}, starting)
        self.assertEqual(phone.settings, starting)
        self.assertTrue(phone.companion_restored)

    def test_single_writer_rejects_reentry(self):
        with tempfile.TemporaryDirectory() as directory:
            lock = Path(directory) / "ledger.lock"
            with single_writer(lock):
                with self.assertRaises(OSError), single_writer(lock):
                    self.fail("Two writers entered the ledger")
            with single_writer(lock):
                self.assertTrue(lock.exists())

    def test_distinct_deadlines_no_budget_transfer(self):
        first, second = VisitBudget(1), VisitBudget(2)
        self.assertEqual((first.total, first.capture_cutoff, first.preplay_cutoff), (1200, 1020, None))
        self.assertEqual((second.total, second.capture_cutoff, second.preplay_cutoff), (2400, 2220, 1500))
        second.reserve = 240
        self.assertEqual((second.capture_cutoff, second.preplay_cutoff), (2160, 1440))

    def test_active_restart_accounting_and_command_cutoffs(self):
        budget = VisitBudget(1, elapsed=700)
        self.assertEqual(budget.left(200, "capture"), 120)
        self.assertEqual(budget.left(200, "restore"), 300)
        self.assertEqual(budget.left(340, "capture"), 0)
        self.assertEqual(budget.left(500, "restore"), 0)

    def test_interrupted_segment_charges_wall_time_and_retains_last_checkpoint(self):
        active = dict(segmentBase=700, segmentStarted=1000, activeSeconds=800)
        self.assertEqual(charged_elapsed(active, 1150), 850)
        self.assertEqual(charged_elapsed(active, 900), 800)
        self.assertEqual(charged_elapsed(dict(active, segmentStarted=None), 1500), 800)

    def test_restart_prioritizes_recovery_and_allows_read_only_retry(self):
        self.assertEqual(entry_stage({}), "new")
        self.assertEqual(entry_stage({"status": "partial", "activeSeconds": 14}), "retry setup")
        self.assertEqual(entry_stage({"restorationPending": True, "original": {"debug": "saved"}}), "restore")
        for prior in ({"status": "captured"}, {"original": {"debug": "saved"}}, {"armedRuns": ["r"]}):
            with self.subTest(prior=prior), self.assertRaises(ValueError):
                entry_stage(prior)

    def test_registered_pass_order_and_fresh_ids(self):
        rows = diagnostic_rows("T018Visit001")
        self.assertEqual([row["replayRoute"] for row in rows],
                         ["inside", "wrap_x", "wrap_y", "wrap_xy", "wrap_xy", "wrap_y", "wrap_x", "inside"])
        self.assertEqual([row["capturePass"] for row in rows], [1] * 4 + [2] * 4)
        self.assertEqual(len({row["runId"] for row in rows}), 8)
        self.assertTrue(all(row["serial"] == "SAMSUNG_SERIAL" and row["seconds"] == 80 for row in rows))


class VivoProbeWriterTest(unittest.TestCase):
    original = {"debug": {"sha256": "debug-original"}, "companion": {"sha256": "companion-original"}}
    settings = {"peak_refresh_rate": "90.0", "screen_off_timeout": "300000"}

    def setUp(self):
        import inspect
        self.assertIn("vivo_import_probe", inspect.signature(samsung.run_diagnosis).parameters)
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.here = Path(temporary.name)
        self.local = self.here / "local"
        (self.local / "visit-1").mkdir(parents=True)
        (self.here / "receipts").mkdir()
        self.series_path = self.local / "t019/probe-series.json"
        self.ledger_path = self.local / "t019/vivo-probe-ledger.json"
        self.serial = "bound-private-vivo"
        binding = dict(alias=VIVO.alias, model=VIVO.model, serial=self.serial)
        (self.local / "vivo-binding.json").write_text(json.dumps(binding), encoding="utf-8")
        restored = dict(segmentStarted=None, restorationPending=False, events=[dict(restorationVerified=True)])
        for retry in (False, True):
            path = self.local / VIVO.ledger_name(retry)
            path.write_text(json.dumps(dict(visits={"1": restored})), encoding="utf-8")
        self.seconds = 0
        self.pair = {"debug": {"sha256": "debug-qualified"}, "companion": {"sha256": "test-qualified"}}
        self.phone = Mock()
        self.phone.device_context.side_effect = [
            dict(modes=["vsyncRate=60.0,"], power="mWakefulness=Awake"),
            dict(modes=["vsyncRate=60.0,"], power="mWakefulness=Awake"),
        ]
        self.phone.setting.side_effect = self.settings.__getitem__
        self.phone.backup.return_value = self.original
        self.phone.installed.return_value = self.pair
        stack = ExitStack()
        self.addCleanup(stack.close)
        stack.enter_context(patch.object(samsung, "HERE", self.here))
        stack.enter_context(patch("samsung.time.monotonic", lambda: self.seconds))
        stack.enter_context(patch("samsung.time.time", lambda: 10_000 + self.seconds))
        self.qualification = stack.enter_context(patch.object(samsung, "qualified", return_value=self.pair))
        self.archive = stack.enter_context(patch("trace_import.require_archive_pass", return_value="archive-hash"))
        self.capture = stack.enter_context(patch.object(samsung, "capture", side_effect=self.capture_success))
        self.restore = stack.enter_context(patch.object(
            samsung, "restore_state", return_value=({k: v["sha256"] for k, v in self.original.items()}, self.settings)))
        stack.enter_context(patch.object(samsung, "wait_for_recorders"))
        stack.enter_context(patch("qualify.qualify_phone_board", side_effect=self.phase_success))
        self.phone_factory = stack.enter_context(patch.object(samsung, "Phone", side_effect=self.make_phone))

    def make_phone(self, serial, time_left, event, target):
        self.phone.time_left = time_left
        return self.phone

    def phase_success(self, phone, folder, timeout):
        self.assertEqual(timeout, 47)
        self.seconds += 44.63

    def capture_success(self, *args, **kwargs):
        self.seconds += 53
        return True

    def run_probe(self, **kwargs):
        samsung.run_diagnosis(self.serial, **(dict(target=VIVO, vivo_import_probe=True) | kwargs))

    def ledger(self):
        return json.loads(self.ledger_path.read_bytes())["visits"]["1"]

    def test_fixed_cap_slots_and_separate_ledger_verify_original_state(self):
        self.run_probe()
        runs = json.loads(self.series_path.read_bytes())["runs"]
        self.assertEqual(self.ledger()["armedRuns"], [row["runId"] for row in runs])
        self.assertEqual([call.args[4] for call in self.capture.call_args_list], [40, 40])
        self.assertEqual([call.kwargs["replay_route"] for call in self.capture.call_args_list], ["inside", "wrap_xy"])
        self.assertEqual([call.kwargs["cutoff"] for call in self.capture.call_args_list], [180, 180])
        self.assertEqual((self.ledger()["totalLimitSeconds"], self.ledger()["reserveSeconds"]), (360, 180))
        self.assertTrue(self.ledger()["events"][-1]["restorationVerified"])
        self.restore.assert_called_once_with(self.phone, self.original, self.settings)
        self.assertTrue((self.local / "vivo-ledger.lock").is_file())
        self.assertFalse((self.local / "t019/vivo-ledger.lock").exists())

    def test_probe_summary_checks_ledger_arm_margin_and_finish_cutoff(self):
        self.run_probe()
        ledger = self.ledger()
        self.assertEqual(restored_probe_issues(ledger), [])
        second_arm = next(event for event in ledger["events"] if event["action"] == "capture" and event["slot"] == 2)
        second_result = next(event for event in ledger["events"]
                             if event["action"] == "capture result" and event["slot"] == 2)
        checkpoint = second_arm["at"]
        second_arm["at"] = 120  # The second slot needs 66 seconds before the 180-second cutoff.
        self.assertTrue(any("admission" in issue for issue in restored_probe_issues(ledger)))
        second_arm["at"] = checkpoint
        second_result["at"] = 181
        self.assertTrue(any("cutoff" in issue for issue in restored_probe_issues(ledger)))

    def test_late_first_capture_does_not_arm_second_slot_and_restores(self):
        def slow_capture(*args, **kwargs):
            self.seconds += 70
            return True

        self.capture.side_effect = slow_capture
        with self.assertRaisesRegex(ValueError, "cannot fit"):
            self.run_probe()
        self.capture.assert_called_once()
        self.assertEqual(len(self.ledger()["armedRuns"]), 1)
        self.assertTrue(self.ledger()["events"][-1]["restorationVerified"])

    def test_register_changed_during_first_slot_blocks_second_slot_and_allows_restoration(self):
        def altered_register(*args, **kwargs):
            self.series_path.write_text("{}", encoding="utf-8")
            return self.capture_success(*args, **kwargs)

        self.capture.side_effect = altered_register
        with self.assertRaisesRegex(ValueError, "register"):
            self.run_probe()
        self.capture.assert_called_once()
        self.assertEqual(len(self.ledger()["armedRuns"]), 1)
        self.assertTrue(self.ledger()["events"][-1]["restorationVerified"])

    def test_changed_installed_apk_blocks_arming_and_restores(self):
        self.phone.installed.return_value = self.original
        with self.assertRaisesRegex(ValueError, "installed APK"):
            self.run_probe()
        self.capture.assert_not_called()
        self.assertFalse(self.ledger().get("armedRuns"))
        self.assertTrue(self.ledger()["events"][-1]["restorationVerified"])

    def test_interrupted_capture_recovers_same_ledger_without_arming_another_slot(self):
        self.capture.side_effect = KeyboardInterrupt
        self.restore.side_effect = OSError("phone disconnected")
        with patch("samsung.time.sleep", side_effect=lambda seconds: setattr(self, "seconds", self.seconds + 1)):
            with self.assertRaises(OSError):
                self.run_probe()
        pending = self.ledger()
        self.assertTrue(pending["restorationPending"])
        self.assertEqual(len(pending["armedRuns"]), 1)
        # A recovered connection still uses the original ledger and state.
        self.series_path.write_text("{}", encoding="utf-8")
        self.restore.side_effect = None
        self.seconds += 3
        self.run_probe()
        self.assertEqual(self.ledger()["armedRuns"], pending["armedRuns"])
        self.assertEqual(self.ledger()["original"], self.original)
        self.assertGreaterEqual(self.ledger()["activeSeconds"], pending["activeSeconds"])
        self.assertTrue(self.ledger()["events"][-1]["restorationVerified"])
        self.capture.assert_called_once()

    def test_missing_offline_pass_or_changed_apks_never_open_the_phone(self):
        for gate, reason in ((self.archive, "archive pass missing"), (self.qualification, "archived APK hash changed")):
            with self.subTest(gate=reason), patch.object(gate, "side_effect", ValueError(reason)):
                with self.assertRaisesRegex(ValueError, reason):
                    self.run_probe()
        self.phone_factory.assert_not_called()
        self.assertFalse(self.series_path.exists())
        self.assertFalse(self.ledger_path.exists())

    def test_probe_rejects_wrong_target_and_diagnosis_flags(self):
        for flags in (dict(target=SAMSUNG), dict(retry=True), dict(limit=360)):
            with self.subTest(flags=flags), self.assertRaises(ValueError):
                self.run_probe(**flags)
        self.phone_factory.assert_not_called()
