from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

from verify_run import check_replay
from analyze import check_coverage, decode_events, frame_gaps, identify_move, operation_totals, phases, query, verify_capture
from inspect_release import sha, write


class ReplayReceiptTest(unittest.TestCase):
    def fixture(self, route="wrap_xy"):
        offset_x, offset_y = {"inside": (0, 0), "wrap_x": (6, 0), "wrap_y": (0, 8),
                              "wrap_xy": (6, 8)}[route]
        first_body = ([(2, 7), (2, 8), (2, 9), (2, 10), (2, 11), (2, 12), (2, 13)] +
                      [(3, y) for y in range(13, 7, -1)] +
                      [(4, y) for y in range(8, 14)] +
                      [(5, y) for y in range(13, 7, -1)] +
                      [(6, y) for y in range(8, 14)] + [(7, 13)])
        start = [f"{(x + offset_x) % 12},{(y + offset_y) % 16}" for x, y in first_body]
        x = [55, 103, 151, 199, 247] if offset_x else []
        y = [79, 127, 175, 223] if offset_y else []
        attempt = dict(runId="fresh", mode="reference", replayRoute=route, seconds=80)
        receipt = dict(attempt, status="passed", tickMillis=240, length=32, commits=224,
                       initialHead=31, session=1, start=start, startDirection="UP",
                       startStatus="READY", startScore=0, apple=f"{offset_x},{offset_y}",
                       activeMillis=80006, headCrossings=sorted(x + y),
                       horizontalWraps=x, verticalWraps=y, turns=66)
        return attempt, receipt

    def test_all_placements_include_the_partial_lap(self):
        for route in ("inside", "wrap_x", "wrap_y", "wrap_xy"):
            with self.subTest(route=route):
                check_replay(*self.fixture(route))

    def test_missing_extra_and_wrong_axis_crossings_fail(self):
        for field, change in [
            ("horizontalWraps", lambda values: values[:-1]),
            ("verticalWraps", lambda values: values + [250]),
            ("headCrossings", lambda values: []),
            ("headCrossings", lambda values: list(reversed(values))),
        ]:
            with self.subTest(field=field, change=change):
                attempt, receipt = self.fixture()
                receipt[field] = change(receipt[field])
                with self.assertRaises(ValueError):
                    check_replay(attempt, receipt)

    def test_interior_requires_all_crossing_lists_to_be_present_and_empty(self):
        attempt, receipt = self.fixture("inside")
        with self.assertRaises(ValueError):
            check_replay(attempt, dict(receipt, horizontalWraps=[55]))
        del receipt["headCrossings"]
        with self.assertRaises(ValueError):
            check_replay(attempt, receipt)

    def test_legacy_routes_retain_their_crossing_requirements(self):
        for route, length in (("straight_down", 11), ("two_axis_wrap", 32)):
            with self.subTest(route=route):
                attempt = dict(runId="legacy", mode="reference", replayRoute=route, seconds=80)
                receipt = dict(attempt, status="passed", tickMillis=240, length=length,
                               commits=50, turns=4, headCrossings=[40, 41, 50, 51],
                               horizontalWraps=[40, 50], verticalWraps=[41, 51])
                check_replay(attempt, receipt)
                with self.assertRaises(ValueError):
                    check_replay(attempt, dict(receipt, headCrossings=[]))
                if route == "two_axis_wrap":
                    with self.assertRaises(ValueError):
                        check_replay(attempt, dict(receipt, verticalWraps=[41]))


class ExposureTest(unittest.TestCase):
    def test_probe_can_audit_one_joined_presentation_without_requiring_a_gap(self):
        fixture = dict(initialHead=31, commits=96, session=1)
        attempt = dict(runId="probe", mode="reference", replayRoute="inside")
        frame = dict(upid="1", draw_id="10", run_id="probe", mode="reference", ts="100", eligible="1",
                     copies="1", head="63", session="1", length="32", direction="DOWN", turn="0",
                     frame_token="11", app_token="11", display_token="12", presented="120", trace_end="180")
        import inspect
        self.assertIn("presentation_audit", inspect.signature(frame_gaps).parameters)
        for changes, errors, expected in (
            ({}, "0", [dict(chunk=1, position=33, appToken=11, displayToken=12, presentedNs=120)]),
            ({}, "1", []),
            ({"depth_errors": "1", "depth_limit_ts": "120"}, "0", []),
            ({"present_type": "Dropped Frame"}, "0", []),
        ):
            with self.subTest(changes=changes, errors=errors):
                audit = []
                _, gaps = frame_gaps([frame | changes], [], {"parse_errors": errors}, attempt, fixture, 1,
                                     presentation_audit=audit)
                self.assertEqual(gaps, [])
                self.assertEqual(audit, expected)

    def test_probe_capture_rejects_mislabeled_device_role_route_and_apks(self):
        pair = {"debug": {"sha256": "app-original"}, "companion": {"sha256": "test-original"}}
        profile = dict(serial="VIVO_Y04_SERIAL", visit=1, role="import-probe", capturePass=1, slot=1,
                       runId="T019-4a21b3cd005e-1", mode="reference", scenario="replay",
                       seconds=40, chunkSeconds=7, replayRoute="inside")
        with tempfile.TemporaryDirectory() as temporary:
            folder = Path(temporary) / profile["runId"]
            chunk = folder / "chunk-01"
            chunk.mkdir(parents=True)
            trace = chunk / "capture.pftrace"
            trace.write_bytes(b"test trace")
            (folder / "instrument.log").write_text(
                "test=productionRendererTraceFixture\nINSTRUMENTATION_STATUS_CODE: 1\n"
                "test=productionRendererTraceFixture\nINSTRUMENTATION_STATUS_CODE: 0\n"
                "OK (1 test)\nINSTRUMENTATION_CODE: -1", encoding="utf-8",
            )
            manifest = folder / "manifest.json"
            attempt = folder / "attempt.json"
            context = folder / "device-context.json"

            def record(expected, model="V2430", power="mWakefulness=Awake"):
                for path in (manifest, attempt, context):
                    path.unlink(missing_ok=True)
                write(manifest, dict(expected, appSha256="app-original", companionSha256="test-original"))
                write(attempt, dict(expected, status="captured", manifestSha256=sha(manifest),
                                    installed=dict(app="app-original", companion="test-original"),
                                    elapsedSeconds=42, gateSeconds=1, chunks=[
                                        dict(directory="chunk-01", durationSeconds=7, requestedSeconds=1,
                                             acknowledgedSeconds=2, closedSeconds=8, bytes=10, sha256=sha(trace))]))
                write(context, dict(model=model, battery="ok", power=power, thermal="ok",
                                    modes=["vsyncRate=60.0,"]))

            record(profile)
            self.assertEqual(verify_capture(folder, pair, profile)["role"], "import-probe")
            for changes, device in (({"role": "diagnosis"}, {}), ({"replayRoute": "wrap_xy"}, {}),
                                    ({"serial": "SAMSUNG_SERIAL"}, {}), ({}, {"model": "wrong"}),
                                    ({}, {"power": "mWakefulness=Asleep"})):
                with self.subTest(changes=changes, device=device), self.assertRaises(ValueError):
                    expected = profile | changes
                    record(expected, **device)
                    verify_capture(folder, pair, expected)
            record(profile)
            with self.assertRaises(ValueError):
                verify_capture(folder, pair | {"debug": {"sha256": "changed"}}, profile)

    def test_parentless_pose_cannot_be_attributed_to_any_draw(self):
        pose = dict(upid="1", id="10", draw_id="[NULL]", run_id="[NULL]", mode="[NULL]",
                    ts="30", app_token="[NULL]", display_token="[NULL]", presented="[NULL]")
        audit = []
        self.assertEqual(
            frame_gaps([pose], [], {}, dict(runId="r", mode="reference", replayRoute="inside"), {}, 1, audit),
            ([], []),
        )
        self.assertEqual(audit[0]["name"], "SM.board.pose")
        with self.assertRaises(ValueError):
            frame_gaps([dict(pose, app_token="99")], [], {},
                       dict(runId="r", mode="reference", replayRoute="inside"), {}, 1)

    def test_orphaned_marker_is_audited_without_supplying_missing_draw_counts(self):
        event = dict(upid="1", ts="40", parent_id="[NULL]", name="SM.wrap.work i=30 s=45 d=45")
        markers, counts, _, unlinked = decode_events([event], {}, "inside", 1)
        self.assertEqual(markers, {})
        self.assertEqual(counts, {})
        self.assertEqual(unlinked, [dict(id=30, name="SM.wrap.work", ts=40, values={"s": "45", "d": "45"})])

    def test_a_claimed_but_unpresented_token_still_blocks_duplicate_pairing(self):
        frame = dict(upid="1", draw_id="10", run_id="r", mode="reference", frame_token="11",
                     app_token="11", display_token="[NULL]", presented="[NULL]", eligible="0",
                     ts="30", copies="1")
        other = dict(frame, draw_id="12", ts="32")
        with self.assertRaisesRegex(ValueError, "Duplicate presentation token"):
            frame_gaps([frame, other], [], {}, dict(runId="r", mode="reference", replayRoute="inside"), {}, 1)

    def test_query_passes_open_csv_and_error_streams(self):
        def trace_query(args, *, stdout, stderr, check, timeout):
            self.assertEqual(args[1:4], ["query", "--full-sort", "--format"])
            self.assertTrue(check)
            self.assertFalse(stderr.closed)
            stdout.write("value\n32\n")

        with tempfile.TemporaryDirectory() as folder, patch("analyze.subprocess.run", trace_query):
            self.assertEqual(query("processor", "trace", "query", Path(folder) / "data.csv"), [{"value": "32"}])

    def test_phase_windows_use_the_original_lap_and_keep_both_axes(self):
        self.assertEqual(phases("wrap_xy", 23), {"x": ("RIGHT", "approach"), "y": ("UP", "body")})
        self.assertEqual(phases("wrap_xy", 24), {"x": ("RIGHT", "crossing"), "y": ("UP", "body")})
        self.assertEqual(phases("wrap_xy", 31), {"x": ("RIGHT", "body"), "y": ("UP", "tail_exit")})
        self.assertEqual(phases("wrap_xy", 32), {"x": ("RIGHT", "body"), "y": ("UP", "recovery")})
        self.assertEqual(phases("inside", 24), {})

    def test_tail_exit_must_match_the_previous_body_link(self):
        fixture = dict(initialHead=31, session=8, commits=224)
        event = dict(upid="1", name="SM.move.facts s=8 h=85 r=86 n=32 d=UP t=1 w=0 tw=1 x=2 y=12")
        decode_events([event], fixture, "wrap_x", 1)
        wrong_exit = dict(event, name=event["name"].replace("tw=1", "tw=0"))
        with self.assertRaisesRegex(ValueError, "Tail crossing"):
            decode_events([wrong_exit], fixture, "wrap_x", 1)

    def test_observed_facts_are_checked_before_assigning_a_position(self):
        facts = dict(head=150, session=8, length=32, direction="RIGHT", turn=True,
                     crossing=True, destination=(0, 7))
        self.assertEqual(identify_move("wrap_x", 31, 8, facts), 24)
        for field, value in (("direction", "LEFT"), ("session", 9), ("crossing", False),
                             ("length", 31), ("turn", False), ("destination", (1, 7))):
            with self.subTest(field=field), self.assertRaises(ValueError):
                identify_move("wrap_x", 31, 8, dict(facts, **{field: value}))
        self.assertIsNone(identify_move("wrap_x", 31, 8, dict(facts, head=None)))

    def test_requires_complete_selected_exposure(self):
        positions = set(range(1, 97))
        self.assertEqual(check_coverage(224, 45_000_000_000, positions), [])
        for commits, ns, moves in ((223, 45_000_000_000, positions),
                                   (224, 44_999_000_000, positions),
                                   (224, 45_000_000_000, positions - {55})):
            with self.subTest(commits=commits, ns=ns):
                self.assertTrue(check_coverage(commits, ns, moves))

    def test_only_proven_unpresented_boundary_cut_allows_missing_work(self):
        cut = dict(draw=1, end=110, traceEnd=100, confirmedPresentation=False, work=None)
        self.assertEqual(operation_totals([cut])["excluded"], [1])
        for row in (dict(cut, end=None), dict(cut, end=90),
                    dict(cut, confirmedPresentation=True), dict(cut, end=100)):
            with self.subTest(row=row):
                self.assertEqual(operation_totals([row])["missing"], [1])
        observed = dict(cut, end=90, work={"s": 3})
        self.assertEqual(operation_totals([observed])["unfiltered"], {"s": 3})

    def test_independent_completion_proves_cut_only_on_the_verified_clock(self):
        cut = dict(draw=1, end=None, traceEnd=100, confirmedPresentation=False, work=None,
                   completion=110, clockVerified=True)
        self.assertEqual(operation_totals([cut])["excluded"], [1])
        for row in (dict(cut, clockVerified=False), dict(cut, completion=None),
                    dict(cut, completion=100), dict(cut, confirmedPresentation=True)):
            with self.subTest(row=row):
                self.assertEqual(operation_totals([row])["missing"], [1])
