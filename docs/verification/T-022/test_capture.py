import base64
import hashlib
import unittest
from unittest.mock import Mock, patch
from xml.etree import ElementTree as ET

import capture


class BuildTest(unittest.TestCase):
    def test_target(self):
        for package, debug, profile, valid in [
            ("com.acp.snakemath.pacing", "false", "true", True),
            ("com.acp.snakemath.pacing", "true", "true", False),
            ("com.acp.snakemath", "false", "true", False),
            ("com.acp.snakemath.pacing", "false", "false", False),
            ("com.acp.snakemath.pacing", "false", None, False),
        ]:
            with self.subTest(package=package, debug=debug, profile=profile):
                flags = f'<profileable android:shell="{profile}"/>' if profile else ''
                manifest = ET.fromstring(f'<manifest xmlns:android="http://schemas.android.com/apk/res/android" '
                                         f'package="{package}"><application android:debuggable="{debug}">'
                                         f'{flags}</application></manifest>')
                if valid:
                    capture.check_manifest("pacing", manifest)
                else:
                    with self.assertRaises(ValueError):
                        capture.check_manifest("pacing", manifest)

    def test_signers(self):
        capture.check_pair("a" * 64, "a" * 64)
        for app, test in [("a"*64, "b"*64), ("", "")]:
            with self.assertRaises(ValueError):
                capture.check_pair(app, test)

    def test_markers(self):
        capture.check_dex("release", [b"game"])
        for marker in [b"smPacingScene", b"PacingSprites", b"SM.t022.", b"PacingReplayTest",
                       b"ClassicMeshDrawing", b"SM.board.pose ", b"canvas_mesh", b"SM.renderer.identity ",
                       b"SM.plan.facts ", b"SM.classic.commit", b"SM.swipe ", b"SM.board.draw",
                       b"ClassicMeshRoute;", b"ClassicMeshBuffer;", b"ClassicMeshChunk;", b"smMeshPlacement",
                       b"SM.classic.plan", b"SM.swipe.out", b"SM.board.static", b"SM.wrap.work"]:
            with self.subTest(marker=marker), self.assertRaises(ValueError):
                capture.check_dex("release", [b"game", marker])
        with self.assertRaises(ValueError):
            capture.check_dex("pacing", [b"smRendererMode smRunId"])


class TransportTest(unittest.TestCase):
    def test_only_ordered_fresh_chunks(self):
        run = "T022-0123456789abcdef"
        payload = b'{"runId":"T022-0123456789abcdef","scene":"A"}'
        digest = hashlib.sha256(payload).hexdigest()
        first, second = [
            f"INSTRUMENTATION_STATUS: smPacingChunk={run}:{index}:2:{digest}:{base64.b64encode(part).decode()}"
            for index, part in enumerate([payload[:6], payload[6:]])
        ]
        self.assertEqual(capture.reassemble(first + "\n" + second, run), payload)
        for lines in [[second, first], [first], [second], [], [first, first, second],
                      [first, second[:-2] + "aa"], [first, second.replace(run, "T022-1111111111111111")],
                      [first, second.replace(digest, "0"*64)], [first, second.replace(":2:", ":3:")]]:
            with self.subTest(lines=lines), self.assertRaises(ValueError):
                capture.reassemble("\n".join(lines), run)


class ReplayTest(unittest.TestCase):
    def test_stale_wrong_scene_or_wrong_course(self):
        attempt = dict(runId="T022-1234567890abcdef", profile="phone", scene="A", kind="smoke")
        moves = [dict(head=head, **move, incomingStartMs=1000 + (head-32)*240,
                      outgoingStartMs=1240 + (head-32)*240)
                 for head, move in capture.timing._approved_course(12, 31).items()]
        moves[4]["acceptedTurn"] = "RIGHT"
        moves[5]["acceptedTurn"] = "DOWN"
        fixture = dict(**attempt, mode="reference", session=1, placement="wrap_xy", initialHead=31,
                       firstHead=31, closingHead=39, pauseHead=39, objects=[],
                       clockStart=dict(beforeMs=999, afterMs=1000, beforeNs=999000000, afterNs=1000000000),
                       clockEnd=dict(beforeMs=2920, afterMs=2921, beforeNs=2920000000, afterNs=2921000000),
                       columns=12, rows=16, moves=moves[:capture.MOVE_COUNTS["smoke"]], status="passed")
        capture.check_fixture(attempt, fixture)
        for patch in (dict(runId="T022-0000000000000000"), dict(profile="tablet"), dict(scene="C"),
                      dict(kind="timed"), dict(mode="canvas_mesh"), dict(columns=20), dict(session=None),
                      dict(status="failed"), dict(moves=[]), dict(moves=[moves[0] | {"x": 0}] + fixture["moves"][1:]),
                      dict(firstHead=127), dict(closingHead=319), dict(pauseHead=38), dict(objects=[{}]),
                      dict(clockStart=None), dict(clockEnd={}), dict(clockEnd=fixture["clockStart"]),
                      dict(clockStart=fixture["clockEnd"]), dict(clockEnd=fixture["clockEnd"] | {"afterNs": 0}),
                      dict(moves=[moves[0] | {"acceptedTurn": "LEFT"}] + fixture["moves"][1:])):
            with self.subTest(patch=patch), self.assertRaises(ValueError):
                capture.check_fixture(attempt, fixture | patch)
        for scene in "DE":
            with self.subTest(scene=scene), self.assertRaises(ValueError):
                capture.check_fixture(attempt | dict(scene=scene), fixture | dict(scene=scene, mode="canvas_mesh"))

    def test_stale_companion(self):
        hashes = {"pacing": "a"*64, "pacingAndroidTest": "b"*64}
        for installed in [dict(hashes, pacing="1"*64), dict(hashes, pacingAndroidTest="0"*64), {}]:
            with self.subTest(installed=installed), self.assertRaises(ValueError):
                capture.check_installed(hashes, installed)

    def test_binary_manifest_conflicts(self):
        for variant, text in [("debug", 'A: package="com.acp.snakemath.pacing"'),
                              ("pacing", 'A: package="com.acp.snakemath.pacing"\nA: android:debuggable(0x01)=true'),
                              ("pacing", 'A: package="com.acp.snakemath.pacing"'),
                              ("pacingAndroidTest", 'A: package="com.acp.snakemath.pacing.test"')]:
            with self.subTest(variant=variant), self.assertRaises(ValueError):
                capture.check_binary(variant, text)


class BudgetTest(unittest.TestCase):
    def setUp(self):
        import tempfile
        from pathlib import Path
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name) / "local"
        self.root.mkdir()
        self.build = dict.fromkeys(capture.APKS, "a" * 64)
        self.inputs = dict.fromkeys(("trace.pbtxt", "qualify.pbtxt", "frames.sql", "events.sql", "processor"), "b"*64)

    def reserve(self, profile, kind="qualify"):
        return capture.reserve(self.root, profile, kind, self.build, self.inputs)

    def finish(self, profile, kind="qualify", **updates):
        row = self.reserve(profile, kind)
        row.update(status="captured", qualified=True, elapsedSeconds=8)
        row.update(updates)
        capture.finish(self.root, row)
        return row

    def test_exclusive(self):
        with capture.owner(self.root):
            with self.assertRaises(ValueError):
                with capture.owner(self.root):
                    self.fail("concurrent owner")
        with capture.owner(self.root):
            self.assertEqual([], capture.ledger(self.root))

    def test_interruption_is_spent(self):
        row = self.reserve("tablet")
        self.assertEqual("started", capture.ledger(self.root)[0]["status"])
        with self.assertRaises(ValueError):
            self.reserve("tablet")
        self.assertEqual(row["runId"], capture.ledger(self.root)[0]["runId"])
        self.assertEqual("interrupted", capture.ledger(self.root)[0]["status"])

    def test_two_qualifications_then_twenty_slots(self):
        self.finish("tablet")
        with self.assertRaises(ValueError):
            self.reserve("phone", "timed")
        with self.assertRaises(ValueError):
            self.reserve("tablet")
        self.finish("phone")
        with self.assertRaises(ValueError):
            self.reserve("tablet", "timed")
        for profile in ("phone", "tablet"):
            for i, scene in enumerate("ABCDEEDCBA"):
                row = self.finish(profile, "timed")
                self.assertEqual((1 + i // 5, scene), (row["repeat"], row["scene"]))
            with self.assertRaises(ValueError):
                self.reserve(profile, "timed")
        rows = capture.ledger(self.root)
        self.assertEqual(22, len({r["runId"] for r in rows}))
        for invalid in [rows + [rows[-1]], rows[:3] + rows[4:],
                        rows[:2] + [rows[3], rows[2]], [rows[0], rows[1] | dict(runId=rows[0]["runId"])]]:
            with self.assertRaises(ValueError):
                capture.validate(invalid)

    def test_failed_qualification_stops(self):
        self.finish("phone", qualified=False)
        with self.assertRaises(ValueError):
            self.reserve("tablet")

    def test_missing_ledger_cannot_replace_published_failure(self):
        local = self.root
        receipts = local.parent / "receipts"
        receipts.mkdir()
        run = "T022-0123456789abcdef"
        qualification = dict(slot=0, runId=run, qualified=False)
        summary = dict(qualifications=[dict(runId=run, kind="qualify", profile="tablet", repeat=0,
                                            scene="E", status="captured", coverageErrors=["missing marker"])],
                       runs=[])
        with (patch.object(capture, "LOCAL", local), patch.object(capture, "HERE", local.parent),
              patch.object(capture, "RECEIPTS", receipts), patch.object(capture, "inputs", return_value=self.inputs)):
            for name, receipt in [("qualification.json", qualification), ("summary.json", summary)]:
                path = receipts / name
                capture.legacy.save(path, receipt)
                original = path.read_bytes()
                with self.subTest(name=name, action="reserve"), self.assertRaises(ValueError):
                    capture.next_slot(local, "tablet", "qualify", self.build, self.inputs)
                with self.subTest(name=name, action="report"), self.assertRaises(ValueError):
                    capture.publish()
                self.assertEqual(original, path.read_bytes())
                path.unlink()

    def test_published_prefix_allows_new_attempts_but_cannot_be_shortened_or_changed(self):
        receipts = self.root.parent / "receipts"
        receipts.mkdir()
        first = self.finish("tablet")
        second = self.finish("phone")
        timed = self.finish("phone", "timed", traceSha256="c"*64, fixtureSha256="d"*64)
        saved = [row | dict(coverageErrors=[]) for row in (first, second, timed)]
        capture.legacy.save(receipts / "summary.json", dict(qualifications=saved[:2], runs=saved[2:]))
        self.finish("phone", "timed")
        self.assertEqual(4, len(capture.ledger(self.root)))
        for last in [[], [timed | dict(runId="T022-0000000000000000")],
                     [timed | dict(traceSha256="0"*64)]]:
            capture.legacy.save(self.root / "attempts.json", [first, second] + last)
            with self.subTest(last=last), self.assertRaises(ValueError):
                capture.ledger(self.root)

    def test_ledger_must_match_both_sibling_receipts(self):
        receipts = self.root.parent / "receipts"
        receipts.mkdir()
        row = self.finish("tablet", qualified=False)
        capture.legacy.save(receipts / "summary.json",
                            dict(qualifications=[row | dict(coverageErrors=["missing marker"])], runs=[]))
        capture.legacy.save(receipts / "qualification.json",
                            dict(slot=0, runId="T022-0000000000000000", qualified=False))
        with self.assertRaises(ValueError):
            capture.ledger(self.root)

    def test_repeated_exclusion_cannot_replace_qualified_report_or_ledger(self):
        self.finish("tablet")
        output = self.root.parent
        receipts = output / "receipts"
        paths = (self.root / "attempts.json", receipts / "summary.json",
                 receipts / "moves.csv", output / "findings.md")
        with (patch.object(capture, "LOCAL", self.root), patch.object(capture, "HERE", output),
              patch.object(capture, "RECEIPTS", receipts), patch.object(capture, "inputs", return_value=self.inputs),
              patch.object(capture, "analyze", return_value=dict(coverageErrors=[], moves=[])) as analyze):
            capture.publish()
            prior = [path.read_bytes() for path in paths]
            analyze.return_value = dict(coverageErrors=["missing marker"], moves=[])
            for attempt in range(2):
                with self.subTest(attempt=attempt):
                    with self.assertRaisesRegex(ValueError, "Reanalysis eligibility"):
                        capture.publish()
                    self.assertEqual(prior, [path.read_bytes() for path in paths])

    def test_published_failure_cannot_be_promoted_by_ledger_or_reanalysis(self):
        receipts = self.root.parent / "receipts"
        receipts.mkdir()
        row = self.finish("tablet", qualified=False)
        with (patch.object(capture, "LOCAL", self.root), patch.object(capture, "HERE", self.root.parent),
              patch.object(capture, "RECEIPTS", receipts), patch.object(capture, "inputs", return_value=self.inputs),
              patch.object(capture, "analyze", return_value=dict(coverageErrors=[], moves=[]))):
            for name, receipt in [
                    ("qualification.json", dict(slot=0, runId=row["runId"], qualified=False)),
                    ("summary.json", dict(qualifications=[row | dict(coverageErrors=["missing marker"])], runs=[]))]:
                path = receipts / name
                capture.legacy.save(path, receipt)
                self.assertEqual([row], capture.ledger(self.root))
                with self.subTest(name=name, action="report"), self.assertRaises(ValueError):
                    capture.publish()
                capture.legacy.save(self.root / "attempts.json", [row | dict(qualified=True)])
                with self.subTest(name=name, action="reserve"), self.assertRaises(ValueError):
                    self.reserve("phone")
                capture.legacy.save(self.root / "attempts.json", [row])
                path.unlink()

    def test_changed_inputs_or_unsafe_cleanup_stop(self):
        self.finish("phone")
        self.build["pacing"] = "c"*64
        with self.assertRaises(ValueError):
            self.reserve("tablet")
        self.build["pacing"] = "a"*64
        self.inputs["events.sql"] = "d"*64
        with self.assertRaises(ValueError):
            self.reserve("tablet")
        self.inputs["events.sql"] = "b"*64
        self.finish("tablet", status="failed", cleanupUnconfirmed=True)
        with self.assertRaises(ValueError):
            self.reserve("phone", "timed")

    def test_one_deadline_includes_cleanup(self):
        self.assertEqual(1.5, capture.remaining(100, 10, now=338.5))
        with self.assertRaises(TimeoutError):
            capture.remaining(100, 10, now=340)
        with self.assertRaises(TimeoutError):
            capture.remaining(100, 10, now=338, reserve=2)

    def test_crash_recovered_before_install(self):
        self.reserve("tablet")
        capture.legacy.save(self.root / "preflight.json", dict(inputs=self.inputs))
        with (patch.object(capture, "LOCAL", self.root), patch.object(capture, "RECEIPTS", self.root),
              patch.object(capture, "verified_build", return_value=self.build),
              patch.object(capture, "inputs", return_value=self.inputs),
              patch.object(capture, "verify_visuals"), patch.object(capture, "install_pair") as install):
            with self.assertRaises(ValueError):
                capture.capture("tablet", "qualify")
            install.assert_not_called()
        self.assertEqual("interrupted", capture.ledger(self.root)[0]["status"])

    def test_swapped_visual_evidence(self):
        (self.root / "board.log").write_bytes(b"test log")
        (self.root / "submissions.csv").write_bytes(b"tablet")
        receipt = capture.visual_identity(self.root, "tablet", "run", self.build)
        self.assertNotEqual(receipt, capture.visual_identity(self.root, "phone", "run", self.build))
        self.assertNotEqual(receipt, capture.visual_identity(self.root, "tablet", "other", self.build))
        for name in ("board.log", "submissions.csv", "head50-A.png"):
            path = self.root / name
            previous = path.read_bytes() if path.exists() else b""
            path.write_bytes(b"changed")
            self.assertNotEqual(receipt, capture.visual_identity(self.root, "tablet", "run", self.build))
            path.write_bytes(previous)

    def test_stop_timeout_keeps_remote_and_blocks_admission(self):
        row = self.reserve("tablet")
        folder = self.root / row["runId"]
        folder.mkdir()
        calls = []
        def command(args, **kwargs):
            calls.append(args)
            if "--stop" in args:
                raise TimeoutError("stop timed out")
            if "pull" in args:
                args[-1].write_bytes(b"partial")
        process = Mock(returncode=0)
        with (patch.object(capture.legacy, "command", side_effect=command),
              patch.object(capture.subprocess, "Popen", return_value=process),
              patch.object(capture, "ready", return_value=True),
              patch.object(capture, "monotonic", return_value=2)):
            with self.assertRaisesRegex(TimeoutError, "stop timed out"):
                capture.record(["adb"], row, folder, "", 1)
        self.assertTrue(row["cleanupUnconfirmed"])
        self.assertFalse(any("rm" in args for args in calls))
        row.update(status="failed", qualified=False)
        capture.finish(self.root, row)
        with self.assertRaises(ValueError):
            self.reserve("phone")
        self.assertEqual(1, len(capture.ledger(self.root)))

    def test_ready_gate_is_bound_to_the_run(self):
        run = "T022-1234567890abcdef"
        line = f"INSTRUMENTATION_STATUS: smPacingReady={run}\n"
        self.assertTrue(capture.ready(line, run))
        for bad in ["", line + line, line.replace(run, "T022-1111111111111111"), line[:-3]]:
            self.assertFalse(capture.ready(bad, run))

    def test_bad_historical_phone_must_remain_excluded(self):
        self.assertFalse(capture.historical_eligible({"health": {"loss": 1}, "coverageErrors": []}))
        self.assertTrue(capture.historical_eligible({"health": {"loss": 0}, "coverageErrors": []}))


    def test_capture_evidence_is_bound(self):
        row = self.finish("tablet")
        folder = self.root / row["runId"]
        folder.mkdir()
        for name,key in [("replay.pftrace","traceSha256"), ("fixture.json","fixtureSha256")]:
            (folder / name).write_bytes(b"source")
            row[key] = hashlib.sha256(b"source").hexdigest()
        row["installed"] = {key: self.build[key] for key in ("pacing", "pacingAndroidTest")}
        capture.legacy.save(folder / "attempt.json", row)
        for bad in [row | dict(installed={}), row | dict(traceSha256="0"*64),
                    row | dict(fixtureSha256="0"*64), row | dict(elapsedSeconds=241)]:
            capture.legacy.save(folder / "attempt.json", bad)
            with self.assertRaises(ValueError):
                capture.bind_evidence(bad, folder)
        capture.legacy.save(folder / "attempt.json", row)
        capture.bind_evidence(row, folder)
        with self.assertRaises(ValueError):
            capture.bind_evidence(row | dict(profile="phone"), folder)

    def test_attempts_cannot_disappear_with_ledger(self):
        (self.root / "T022-0123456789abcdef").mkdir()
        with self.assertRaises(ValueError):
            capture.ledger(self.root)

    def test_qualification_limit(self):
        for config in ["duration_ms: 15001", "duration_ms: 0", "duration_ms: 15000\nduration_ms: 20000"]:
            with self.assertRaises(ValueError):
                capture.check_config(config, "qualify")

    def test_device_dimensions_round_trip_through_attempt_json(self):
        row = self.finish("tablet")
        folder = self.root / row["runId"]
        folder.mkdir()
        data = b"source"
        for name in ("replay.pftrace", "fixture.json"):
            (folder / name).write_bytes(data)
        digest = hashlib.sha256(data).hexdigest()
        row.update(hardware=dict(size=(2560, 1600)), installed=self.build,
                   traceSha256=digest, fixtureSha256=digest)
        capture.legacy.save(folder / "attempt.json", row)
        capture.bind_evidence(row, folder)
