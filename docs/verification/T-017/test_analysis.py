"""T-017 trace qualification, retaining the original join regression cases."""

import unittest

from analyze import analyze_chunks, response_metrics, validate_attempt


ATTEMPT = dict(runId="test-run", mode="reference", scenario="replay", status="captured", seconds=17)
RESULT = dict(runId="test-run", mode="reference", status="passed", session=1, seconds=17,
              activeMillis=17000, tickMillis=240, length=11, commits=68, headCrossings=[15, 31])


def draw(draw_id, time_ms, **changes):
    return dict(dict(draw_id=str(draw_id), frame_token=str(draw_id), app_token=str(draw_id),
                     display_token=str(draw_id + 100), presented=str(time_ms * 1_000_000),
                     ts=str((time_ms - 5) * 1_000_000), run_id="test-run", mode="reference",
                     session="1", head="16", length="11", direction="DOWN", copies="1",
                     eligible="1", turn="0", crossing="0", present_type="On-time", record_ns="4000000",
                     trace_start="0", trace_end="17500000000", active_start="1000000",
                     active_end="17001000000", health_loss="0", static_records="5"), **changes)


class AnalysisTest(unittest.TestCase):
    def test_real_inputs_match_the_affected_plan_and_display_pose_in_the_same_epoch(self):
        first = [
            (10, "SM.swipe i=1 s=1 d=RIGHT run=test-run"),
            (11, "SM.swipe.out i=1 s=1 h=40 d=RIGHT n=32 q=0 o=queued p=41"),
            (12, "SM.swipe i=2 s=1 d=DOWN run=test-run"),
            (13, "SM.swipe.out i=2 s=1 h=40 d=DOWN n=32 q=1 o=queued p=42"),
            (14, "SM.swipe i=3 s=1 d=UP run=test-run"),
            (15, "SM.swipe.out i=3 s=1 h=40 d=UP n=32 q=2 o=rejected p=-"),
            (100, "SM.plan.facts s=1 h=41 n=32 d=RIGHT t=1 w=0 x=1 y=2"),
            (200, "SM.move.facts s=1 h=41 r=42 n=32 d=RIGHT t=1 w=0 tw=0 x=1 y=2"),
            (201, "SM.plan.facts s=1 h=42 n=32 d=DOWN t=1 w=0 x=1 y=3"),
            (250, "SM.classic.pause s=1"),
            (500, "SM.move.facts s=1 h=42 r=43 n=32 d=DOWN t=1 w=0 tw=0 x=1 y=3"),
        ]
        events = [dict(chunk=1, upid="1", ts=str(ms * 1_000_000), name=name) for ms, name in first]
        poses = [
            draw(10, 66, head="40", direction="RIGHT", turn="1"),
            draw(11, 150, head="41", direction="RIGHT", turn="1"),
            draw(12, 220, head="42", direction="DOWN", turn="1"),
        ]
        rows = [dict(pose, chunk=1, upid="1", length="32", qualifyingPresentation=1,
                     disposition="presented", epoch="0") for pose in poses]
        result = response_metrics("test-run", events, rows)
        self.assertEqual(3, result["recognized"])
        self.assertEqual(1, result["matchedQueued"])
        self.assertEqual(1, result["rejected"])
        self.assertEqual(1, result["unmatchedAccepted"])
        self.assertEqual(140, result["queuedTiming"]["recognitionToDisplay"]["p50Ms"])
        self.assertEqual(90, result["queuedTiming"].get("recognitionToPlan", {}).get("p50Ms"))

    def test_ambiguous_first_display_makes_swipe_latency_unmatched(self):
        facts = [
            (10, "SM.swipe i=4 s=1 d=RIGHT run=test-run"),
            (11, "SM.swipe.out i=4 s=1 h=40 d=RIGHT n=32 q=0 o=queued p=41"),
            (100, "SM.plan.facts s=1 h=41 n=32 d=RIGHT t=1 w=0 x=1 y=2"),
            (200, "SM.move.facts s=1 h=41 r=42 n=32 d=RIGHT t=1 w=0 tw=0 x=1 y=2"),
        ]
        events = [dict(chunk=1, upid="1", ts=str(ms * 1_000_000), name=name) for ms, name in facts]
        pose = dict(chunk=1, upid="1", head="41", length="32", direction="RIGHT", turn="1", epoch="0",
                    qualifyingDraw=1)
        rejected = draw(1, 130, **pose, disposition="ambiguous", qualifyingPresentation=0)
        later = draw(2, 170, **pose, disposition="presented", qualifyingPresentation=1)
        metrics = response_metrics("test-run", events, [rejected, later])
        self.assertEqual(0, metrics["matchedQueued"])
        self.assertEqual(1, metrics["unmatchedAccepted"])
        missing = dict(rejected, disposition="missing_identity", qualifyingDraw=0)
        uncertain = response_metrics("test-run", events, [missing, later])
        self.assertEqual(0, uncertain["matchedQueued"])
        self.assertEqual(1, uncertain["ambiguousFirstDisplay"])

    def test_unpaired_inputs_are_not_assigned_to_dense_play(self):
        events = [dict(chunk=1, upid="1", ts="10", name="SM.swipe i=1 s=1 d=RIGHT run=test-run"),
                  dict(chunk=2, upid="1", ts="12", name="SM.swipe.out i=2 s=1 h=40 d=UP n=30 q=0 o=rejected p=-")]
        metrics = response_metrics("test-run", events, [], min_length=19)
        self.assertEqual(0, metrics["unmatchedRecognition"])
        self.assertEqual(1, metrics["unknownLengthRecognitions"])
        self.assertEqual(1, metrics["orphanOutcomes"])

    def test_installed_pair_and_attempt_identity_must_match_manifest(self):
        manifest = dict(runId="test-run", mode="reference", role="qualification",
                        pair="t017", scenario="replay", serial="emulator-5554",
                        replayRoute="straight_down", seconds=17, chunkSeconds=7,
                        appSha256="a" * 64, companionSha256="b" * 64)
        attempt = dict(ATTEMPT, serial=manifest["serial"], chunkSeconds=7, replayRoute="straight_down",
                       installed=dict(app=manifest["appSha256"], companion=manifest["companionSha256"]))
        validate_attempt(manifest, attempt, "test-run")
        for changed in (dict(installed=dict(app="a" * 64, companion="c" * 64)),
                        dict(runId="stale"), dict(replayRoute="two_axis_wrap")):
            with self.subTest(changed=changed), self.assertRaises(ValueError):
                validate_attempt(manifest, dict(attempt, **changed), "test-run")

    def test_identical_duplicate_associations_are_ambiguous(self):
        rows = [draw(1, 100), draw(1, 100), draw(2, 116), draw(3, 132)]
        metrics, audit = analyze_chunks(ATTEMPT, RESULT, [rows])
        self.assertEqual(1, metrics["gaps"]["count"])
        self.assertEqual("ambiguous", audit[0]["disposition"])

    def test_distinct_draws_cannot_claim_the_same_app_token(self):
        rows = [draw(1, 100), draw(2, 116, app_token="1"), draw(3, 132), draw(4, 148)]
        metrics, audit = analyze_chunks(ATTEMPT, RESULT, [rows])
        self.assertEqual(1, metrics["gaps"]["count"])
        self.assertEqual("duplicate_token", audit[0]["disposition"])
        self.assertEqual(0, audit[0]["qualifyingPresentation"])

    def test_ambiguous_draw_cannot_hide_a_token_claim_from_another_draw(self):
        rows = [draw(1, 100), draw(2, 116, app_token="1"),
                draw(2, 117, app_token="1", display_token="202"), draw(3, 132), draw(4, 148)]
        metrics, audit = analyze_chunks(ATTEMPT, RESULT, [rows])
        self.assertEqual(1, metrics["gaps"]["count"])
        self.assertEqual("duplicate_token", audit[0]["disposition"])
        self.assertEqual("ambiguous", audit[1]["disposition"])

    def test_pause_boundary_cuts_an_otherwise_presentable_gap(self):
        rows = [draw(1, 100, epoch="0"), draw(2, 950, epoch="1"), draw(3, 966, epoch="1")]
        metrics, _ = analyze_chunks(ATTEMPT, RESULT, [rows])
        self.assertEqual(16, metrics["gaps"]["maxMs"])

    def test_ordinary_default_includes_all_lengths_and_dense_filter(self):
        rows = [draw(1, 100, length="3"), draw(2, 116, length="3"),
                draw(3, 132, length="19"), draw(4, 148, length="19")]
        attempt = dict(ATTEMPT, scenario="ordinary")
        metrics, _ = analyze_chunks(attempt, None, [rows])
        self.assertEqual(3, metrics["gaps"]["count"])
        dense, _ = analyze_chunks(attempt, None, [rows], all_ordinary_lengths=False)
        self.assertEqual(1, dense["gaps"]["count"])

    def test_distinct_chunks_never_create_artificial_gap(self):
        first = [draw(1, 100), draw(2, 116)]
        second = [draw(1, 10000), draw(2, 10017)]
        metrics, _ = analyze_chunks(ATTEMPT, RESULT, [first, second])
        self.assertEqual(2, metrics["gaps"]["count"])
        self.assertEqual(17, metrics["gaps"]["maxMs"])

    def test_dropped_missing_ambiguous_and_following_pose_remain_visible(self):
        rows = [
            draw(1, 100),
            draw(2, 116, presented="", present_type="Dropped Frame"),
            draw(3, 132, presented="", app_token=""),
            draw(4, 148), draw(4, 149, display_token="200"),
            draw(5, 164, head="17", copies="2"),
        ]
        metrics, audit = analyze_chunks(ATTEMPT, RESULT, [rows])
        self.assertEqual(1, metrics["dispositions"]["dropped"])
        self.assertEqual(1, metrics["dispositions"]["missing_app_token"])
        self.assertEqual(1, metrics["dispositions"]["ambiguous"])
        self.assertEqual("17", audit[-1]["head"])
        self.assertEqual("2", audit[-1]["copies"])

    def test_wrong_run_or_mode_rejects_trace(self):
        for fields in (dict(run_id="stale"), dict(mode="flat_clipped")):
            with self.subTest(fields=fields), self.assertRaisesRegex(ValueError, "wrong run or mode"):
                analyze_chunks(ATTEMPT, RESULT, [[draw(1, 100, **fields), draw(2, 116)]])

    def test_zero_eligible_exposure_fails_even_with_presented_frames(self):
        with self.assertRaisesRegex(ValueError, "zero eligible exposure"):
            analyze_chunks(ATTEMPT, RESULT, [[draw(1, 100, eligible="0"), draw(2, 116, eligible="0")]])

    def test_absent_final_receipt_fails_even_with_good_frames(self):
        with self.assertRaisesRegex(ValueError, "missing final fixture receipt"):
            analyze_chunks(ATTEMPT, None, [[draw(1, 100), draw(2, 116)]])

    def test_upload_requires_linkage_and_majority_of_a_long_gap(self):
        rows = [
            draw(1, 100),
            draw(2, 700, upload_ts="200000000", upload_ns="400000000", render_associations="1"),
            draw(3, 1300, upload_ts="900000000", upload_ns="400000000", render_associations="2"),
        ]
        metrics, _ = analyze_chunks(ATTEMPT, RESULT, [rows])
        self.assertEqual(2, metrics["gaps"]["over500"])
        self.assertEqual(1, metrics["uploadSignatureCount"])
        self.assertEqual(1, metrics["unattributedOver500"])

    def test_associated_upload_is_selected_by_overlap_with_gap(self):
        columns = {
            "upload_ts": "0", "upload_ns": "550000000", "render_associations": "1",
            "upload_candidates_hex": b'[{"ts":0,"duration":550000000},{"ts":560000000,"duration":400000000}]'.hex(),
        }
        metrics, _ = analyze_chunks(ATTEMPT, RESULT, [[draw(1, 400), draw(2, 1000, **columns)]])
        self.assertEqual(1, metrics["uploadSignatureCount"])
        self.assertEqual(400000000, metrics["longGaps"][0]["uploadOverlapNs"])

    def test_intermediate_unmatched_presentation_cannot_create_a_stall(self):
        rows = [draw(1, 100), draw(2, 700, prior_app_presentation="684000000")]
        metrics, _ = analyze_chunks(ATTEMPT, RESULT, [rows])
        self.assertEqual(16, metrics["gaps"]["maxMs"])
        self.assertEqual(0, metrics["gaps"]["over500"])
        self.assertEqual(1, metrics["unmatchedPreviousPresentations"])

    def test_failure_receipt_never_qualifies(self):
        with self.assertRaisesRegex(ValueError, "did not verify"):
            analyze_chunks(ATTEMPT, dict(RESULT, status="failed"), [[draw(1, 100), draw(2, 116)]])

    def test_trace_can_match_original_token_when_resynced_candidate_is_unpresented(self):
        rows = [
            draw(1, 100, frame_token="91", app_token="", display_token="", presented=""),
            draw(1, 100),
            draw(2, 116),
        ]
        metrics, audit = analyze_chunks(ATTEMPT, RESULT, [rows])
        self.assertEqual(16, metrics["gaps"]["maxMs"])
        self.assertEqual([0, 1, 1], [row["selectedPresentation"] for row in audit])

    def test_queued_presentation_after_fixture_end_is_kept_out_of_active_gaps(self):
        rows = [
            draw(1, 100, active_end="200000000"), draw(2, 116, active_end="200000000"),
            draw(3, 820, active_end="200000000", ts="180000000"),
        ]
        metrics, audit = analyze_chunks(ATTEMPT, RESULT, [rows])
        self.assertEqual(16, metrics["gaps"]["maxMs"])
        self.assertEqual(1, metrics["presentationsAfterReplayEnd"])
        self.assertEqual(0, audit[-1]["qualifyingPresentation"])

    def test_ordinary_reset_in_same_process_stays_warm_across_chunks(self):
        attempt = dict(ATTEMPT, scenario="ordinary")
        chunks = [
            [draw(1, 100, pid="731"), draw(2, 116, pid="731")],
            [draw(1, 3400, pid="731", session="2"), draw(2, 3416, pid="731", session="2")],
        ]
        metrics, audit = analyze_chunks(attempt, None, chunks)
        self.assertEqual(["cold", "cold", "warm", "warm"], [row["exposure"] for row in audit])
        self.assertEqual("1", metrics["firstBoardPresentation"]["session"])

    def test_trace_depth_limit_excludes_presentations_after_last_reliable_span(self):
        scope = dict(depth_limit_ts="120000000", depth_errors="8")
        rows = [draw(1, 100, **scope), draw(2, 116, **scope), draw(3, 820, **scope)]
        metrics, audit = analyze_chunks(ATTEMPT, RESULT, [rows])
        self.assertEqual(16, metrics["gaps"]["maxMs"])
        self.assertEqual(120000000, metrics["chunks"][0]["depthLimitNs"])
        self.assertEqual(0, audit[-1]["qualifyingPresentation"])

    def test_missing_identity_stays_in_the_audit_without_qualifying(self):
        rows = [draw(1, 100), draw(2, 116), draw(3, 132, run_id="[NULL]", mode="[NULL]")]
        metrics, audit = analyze_chunks(ATTEMPT, RESULT, [rows])
        self.assertEqual(16, metrics["gaps"]["maxMs"])
        self.assertEqual(1, metrics["missingIdentityDraws"])
        self.assertEqual("missing_identity", audit[-1]["disposition"])

    def test_dense_two_axis_replay_keeps_turns_and_checks_fixture_route(self):
        attempt = dict(ATTEMPT, replayRoute="two_axis_wrap")
        result = dict(RESULT, replayRoute="two_axis_wrap", length=32, turns=4,
                      horizontalWraps=[15, 40], verticalWraps=[29, 53])
        rows = [draw(1, 100, length="32", direction="RIGHT", turn="1", copies="4"),
                draw(2, 116, length="32", direction="DOWN", copies="4")]
        metrics, _ = analyze_chunks(attempt, result, [rows])
        self.assertEqual(16, metrics["gaps"]["maxMs"])
        self.assertIn("RIGHT:turn:4_copy", metrics["exposureByStratumSeconds"])
        with self.assertRaisesRegex(ValueError, "did not verify"):
            analyze_chunks(attempt, dict(result, replayRoute="straight_down"), [rows])

    def test_missing_plan_marker_does_not_count_as_a_known_non_crossing(self):
        metrics, _ = analyze_chunks(ATTEMPT, RESULT, [[
            draw(1, 100, crossing="[NULL]"), draw(2, 116),
        ]])
        self.assertEqual({"unknown_crossing": .016}, metrics["exposureByStratumSeconds"])

    def test_parse_clean_summary_excludes_a_chunk_with_unlocalized_errors(self):
        partial = [draw(1, 100, systrace_parse_errors="1"),
                   draw(2, 116, systrace_parse_errors="1")]
        clean = [draw(1, 300), draw(2, 333)]
        metrics, _ = analyze_chunks(ATTEMPT, RESULT, [partial, clean], parse_clean_only=True)
        self.assertEqual(33, metrics["gaps"]["maxMs"])
        self.assertEqual(1, metrics["gaps"]["count"])
        self.assertEqual(1, metrics["chunks"][0]["systraceParseErrors"])


if __name__ == "__main__":
    unittest.main()
