import unittest
from pathlib import Path
from unittest.mock import patch

import capture
import samsung
from samsung import Phone, VisitBudget, diagnostic_rows, entry_stage, phase_timeout
from verify_run import SAMSUNG, VIVO


class TargetTest(unittest.TestCase):
    def test_probe_profile_uses_two_distinct_vivo_ids_and_fixed_routes(self):
        self.assertTrue(hasattr(samsung, "probe_rows"), "The two-slot import probe profile is missing")
        rows = samsung.probe_rows("T019-4a21b3cd005e")
        expected = [
            ("T019-4a21b3cd005e-1", "inside", 1),
            ("T019-4a21b3cd005e-2", "wrap_xy", 2),
        ]
        self.assertEqual([(row["runId"], row["replayRoute"], row["slot"]) for row in rows], expected)
        self.assertTrue(all(row["serial"] == "VIVO_Y04_SERIAL" and row["role"] == "import-probe"
                            and row["seconds"] == 40 and row["chunkSeconds"] == 7 and row["capturePass"] == 1
                            and row["mode"] == "reference" and row["scenario"] == "replay" for row in rows))
        self.assertNotIn(rows[0]["runId"], [row["runId"] for row in diagnostic_rows("T018-4a21b3cd005e", VIVO)])

    def test_capture_admits_only_the_exact_vivo_probe_role_and_slot(self):
        profile = dict(role="import-probe", replay_route="inside", capture_pass=1, slot=1, target=VIVO, cutoff=9)
        with patch.object(capture, "checked_identity", side_effect=RuntimeError("preflight reached")):
            with self.assertRaisesRegex(RuntimeError, "preflight reached"):
                capture.capture("vivo-test", "T019-4a21b3cd005e-1", "reference", "replay", 40, **profile)
            for altered in (dict(target=SAMSUNG), dict(role="diagnosis"), dict(replay_route="wrap_xy"),
                            dict(capture_pass=2), dict(slot=2), dict(cutoff=None)):
                with self.subTest(altered=altered), self.assertRaises(ValueError):
                    capture.capture("vivo-test", "T019-4a21b3cd005e-1", "reference", "replay", 40,
                                    **(profile | altered))
            with self.assertRaises(ValueError):
                capture.capture("emulator-5554", "T019-4a21b3cd005e-1", "reference", "replay", 40, **profile)

    def test_fresh_vivo_series_keeps_earlier_evidence_separate(self):
        folder = Path("visit-1")
        self.assertEqual(VIVO.evidence_folder(folder, retry=True), folder / "vivo-retry")
        self.assertEqual(VIVO.ledger_name(retry=True), "vivo-retry-ledger.json")
        with self.assertRaises(ValueError):
            SAMSUNG.ledger_name(retry=True)

    def test_phase_window_uses_actual_slack_after_protecting_all_runs(self):
        self.assertEqual(phase_timeout(1000, 8), 151)
        with self.assertRaises(ValueError):
            phase_timeout(849, 8)

    def test_vivo_preflight_requires_awake_state(self):
        self.assertTrue(VIVO.is_awake("  mWakefulness=Awake\n  mStayOn=false\n"))
        self.assertFalse(VIVO.is_awake("  mWakefulness=Asleep\n"))
        self.assertFalse(VIVO.is_awake("  mStayOn=true\n"))
    def test_shared_time_can_reduce_the_vivo_cap_without_reducing_restoration_reserve(self):
        limit = 1200 - .203
        budget = VisitBudget(1, limit=limit)
        self.assertEqual(budget.total, limit)
        self.assertEqual(budget.capture_cutoff, limit - 180)
        with self.assertRaises(ValueError):
            VisitBudget(1, limit=1201)

    def test_vivo_has_distinct_binding_ledger_and_run_identity(self):
        self.assertNotEqual(VIVO.key, SAMSUNG.key)
        self.assertEqual(VIVO.alias, "VIVO_Y04_SERIAL")
        self.assertEqual(VIVO.model, "V2430")
        rows = diagnostic_rows("vivo-test", VIVO)
        self.assertEqual(len(rows), 8)
        self.assertTrue(all(row["serial"] == VIVO.alias for row in rows))
        self.assertEqual([row["replayRoute"] for row in rows], [
            "inside", "wrap_x", "wrap_y", "wrap_xy", "wrap_xy", "wrap_y", "wrap_x", "inside",
        ])

    def test_vivo_identity_rejects_a_samsung_model_on_the_same_transport(self):
        phone = Phone("private-test", lambda: 20, lambda *args, **fields: None, VIVO)
        phone.adb = lambda *args: VIVO.alias if args == ("get-serialno",) else SAMSUNG.model
        with self.assertRaises(ValueError):
            phone.identify()
        phone.adb = lambda *args: VIVO.alias if args == ("get-serialno",) else VIVO.model
        phone.identify()

    def test_verified_restoration_allows_setup_retry_only_before_any_slot_was_armed(self):
        restored = dict(status="partial", original={"debug": {}, "companion": {}}, restorationPending=False,
                        events=[dict(action="restored"), dict(action="exit", restorationVerified=True)])
        self.assertEqual(entry_stage(restored), "retry setup")
        for invalid in (dict(restored, armedRuns=["used"]), dict(restored, events=[]),
                        dict(restored, events=[dict(action="exit", restorationVerified=False)])):
            with self.subTest(invalid=invalid), self.assertRaises(ValueError):
                entry_stage(invalid)
