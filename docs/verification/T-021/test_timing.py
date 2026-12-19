import unittest

from timing import (analyze_evidence, classify_profile, classify_profiles, classify_repeat, clock_offset_bounds,
                    measure_move, resolve_frames)


MOVE = {
    "runId": "T021-0000000000000001",
    "upid": 27,
    "session": 3,
    "head": 97,
    "incomingStartNs": 1_000_000_000,
    "previousCommitFactsNs": 1_000_000_000,
    "commitFactsNs": 1_261_000_000,
    "publicationNs": 1_260_000_000,
    "planNs": 1_262_000_000,
}


def frame(phase, presentation, *, app_token=10, display_token=20, handoff=None, **overrides):
    return {
        "runId": MOVE["runId"],
        "upid": MOVE["upid"],
        "session": MOVE["session"],
        "head": MOVE["head"],
        "phase": phase,
        "appToken": app_token,
        "displayToken": display_token,
        "handoffNs": handoff,
        "presentationNs": presentation,
        **overrides,
    }


class MeasureMoveTest(unittest.TestCase):
    def test_other_runs_processes_and_sessions_cannot_supply_first_motion(self):
        candidates = [frame(.2, 1_280_000_000, **identity) for identity in (
            {"runId": "T021-2222222222222222"}, {"upid": 22}, {"session": 2}, {"head": 98},
        )]
        row = measure_move(MOVE, candidates + [frame(.5, 1_320_000_000)], 16_666_666)
        self.assertEqual(row["presentationNs"], 1_320_000_000)

    def test_repeated_pose_with_distinct_presentations_keeps_first_motion(self):
        row = measure_move(MOVE, [frame(.5, 1_330_000_000, app_token=11, display_token=21),
                                  frame(.5, 1_320_000_000)], 16_666_666)
        self.assertEqual(row["presentationNs"], 1_320_000_000)

    def test_first_progress_cannot_be_drawn_before_plan_facts(self):
        row = measure_move(MOVE, [frame(.5, 1_320_000_000, drawNs=1_261_500_000)], 16_666_666)
        self.assertIsNone(row["presentationNs"])
        self.assertEqual(row["incomingCommitIntervalNs"], 261_000_000)
        self.assertEqual(row["stageMs"], [20, None, None])

    def test_inverted_move_and_plan_facts_disable_attribution(self):
        row = measure_move(MOVE | {"planNs": 1_260_900_000}, [frame(.5, 1_320_000_000)], 16_666_666)
        self.assertIn("inverted_publication_facts", row["exclusionReasons"])
        self.assertFalse(row["complete"])

    def test_earlier_unmarked_presentation_keeps_first_progress_unknown(self):
        row = measure_move(MOVE | {"progressGapsNs": [1_310_000_000]}, [frame(.5, 1_320_000_000)], 16_666_666)
        self.assertIsNone(row["presentationNs"])
        self.assertEqual(row["stageMs"], [20, None, None])

    def test_incoming_deadline_and_first_progress(self):
        row = measure_move(MOVE, [
            frame(0, 1_270_000_000),
            frame(0.1, None, app_token=11, display_token=None, dropped=True),
            frame(0.7, 1_330_000_000, app_token=13, display_token=23, handoff=1_310_000_000),
            frame(0.5, 1_320_000_000, app_token=12, display_token=22, handoff=1_300_000_000),
        ], 16_666_666)

        self.assertEqual(row["dueMs"], 1240)
        self.assertEqual(row["stageMs"], [20, 40, 20])
        self.assertEqual(row["totalMs"], 80)
        self.assertIsNone(row["dominant"])
        self.assertEqual(row["planToMotionNs"], 58_000_000)
        self.assertEqual(row["incomingCommitIntervalNs"], 261_000_000)
        self.assertEqual((row["appToken"], row["displayToken"], row["phase"]), (12, 22, 0.5))

    def test_uncertain_times_have_bounds_and_no_point_estimates(self):
        move = MOVE | {
            "incomingStartNs": [999_000_000, 1_000_000_000],
            "publicationNs": [1_260_000_000, 1_261_000_000],
        }
        row = measure_move(move, [
            frame(0.5, 1_320_000_000, handoff=[1_298_000_000, 1_302_000_000]),
        ], 16_666_666)

        self.assertTrue(row["complete"])
        self.assertEqual(row["dueBoundsNs"], [1_239_000_000, 1_240_000_000])
        self.assertEqual(row["stageBoundsNs"], [
            [20_000_000, 22_000_000], [37_000_000, 42_000_000], [18_000_000, 22_000_000],
        ])
        self.assertEqual(row["totalBoundsNs"], [80_000_000, 81_000_000])
        self.assertIsNone(row["dueMs"])
        self.assertEqual(row["stageMs"], [None, None, None])
        self.assertIsNone(row["totalMs"])
        self.assertIsNone(row["dominant"])

    def test_uncertain_deadline_can_still_prove_dominance(self):
        move = MOVE | {
            "incomingStartNs": [1_000_000_000, 1_010_000_000],
            "publicationNs": 1_290_000_000,
            "commitFactsNs": 1_295_000_000,
            "planNs": 1_296_000_000,
        }
        row = measure_move(move, [frame(0.5, 1_325_000_000, handoff=1_305_000_000)], 16_666_666)

        self.assertEqual(row["stageBoundsNs"][0], [40_000_000, 50_000_000])
        self.assertEqual(row["totalBoundsNs"], [75_000_000, 85_000_000])
        self.assertEqual(row["dominant"], "deadline_to_publication")
        self.assertEqual(classify_repeat([row] * 10)["dominant"], "deadline_to_publication")

    def test_uncertain_presentation_can_still_prove_dominance(self):
        row = measure_move(MOVE, [
            frame(0.5, [1_321_000_000, 1_331_000_000], handoff=1_280_000_000),
        ], 16_666_666)

        self.assertEqual(row["stageBoundsNs"][2], [41_000_000, 51_000_000])
        self.assertEqual(row["totalBoundsNs"], [81_000_000, 91_000_000])
        self.assertEqual(row["dominant"], "handoff_to_presentation")
        self.assertEqual(classify_repeat([row] * 10)["dominant"], "handoff_to_presentation")

    def test_unobserved_handoff_keeps_commit_to_display(self):
        row = measure_move(MOVE, [frame(0.5, 1_320_000_000)], 16_666_666)

        self.assertFalse(row["complete"])
        self.assertIn("missing_handoff", row["exclusionReasons"])
        self.assertEqual(row["stageMs"], [20, None, None])
        self.assertEqual(row["commitToDisplayNs"], 60_000_000)
        self.assertEqual(row["totalMs"], 80)

    def test_slow_thresholds_have_strict_nanosecond_boundaries(self):
        for commit, shown, slow_commit, slow_motion in [
            (1_261_766_666, 1_295_433_332, False, False),
            (1_261_766_667, 1_295_433_332, True, False),
            (1_261_766_666, 1_295_433_333, False, True),
            (1_261_766_667, 1_295_433_333, True, True),
        ]:
            with self.subTest(commit=commit, presentation=shown):
                move = MOVE | {"previousCommitFactsNs": 1_005_000_000, "commitFactsNs": commit}
                row = measure_move(move, [frame(0.5, shown, handoff=1_280_000_000)], 16_666_666)
                self.assertEqual(row["slowByCommitInterval"], slow_commit)
                self.assertEqual(row["slowByPlanToMotion"], slow_motion)
                self.assertEqual(row["slow"], slow_commit or slow_motion)

    def test_threshold_ambiguity_is_retained(self):
        move = MOVE | {"previousCommitFactsNs": 1_005_000_000, "commitFactsNs": 1_261_766_666}
        row = measure_move(move, [
            frame(0.5, [1_295_433_332, 1_295_433_333], handoff=1_280_000_000),
        ], 16_666_666)

        self.assertFalse(row["slowByCommitInterval"])
        self.assertIsNone(row["slowByPlanToMotion"])
        self.assertIsNone(row["slow"])
        self.assertTrue(row["slowFlagAmbiguous"])


class TraceJoinTest(unittest.TestCase):
    def test_receipt_and_trace_agreeing_on_an_impossible_destination_do_not_qualify(self):
        attempt, fixture, events, frames = complete_evidence()
        move = next(move for move in fixture["moves"] if move["head"] == 97)
        correct_x = move["x"]
        move["x"] = (correct_x + 1) % fixture["columns"]
        for event in events:
            if (event["name"].startswith("SM.move.facts ") and " r=97 " in event["name"]
                    or event["name"].startswith("SM.plan.facts ") and " h=96 " in event["name"]):
                event["name"] = event["name"].replace(f" x={correct_x} ", f" x={move['x']} ")
        result = analyze_evidence(attempt, fixture, events, frames)
        self.assertIn("fixture contradicts the approved wrap_xy course", result["coverageErrors"])
        self.assertEqual(result["classification"]["status"], "incomplete")

    def test_missing_or_inverted_outgoing_start_preserves_incoming_deadline(self):
        for invalid in (None, 25_710):
            with self.subTest(outgoing_start=invalid):
                attempt, fixture, events, frames = complete_evidence()
                move = next(move for move in fixture["moves"] if move["head"] == 97)
                move["outgoingStartMs"] = invalid
                first = analyze_evidence(attempt, fixture, events, frames)["rows"][0]
                self.assertEqual(first["dueBoundsNs"], [25_939_900_000, 25_941_099_999])
                self.assertEqual(first["totalBoundsNs"], [28_900_001, 30_100_000])
                self.assertIsNone(first["publicationBoundsNs"])
                self.assertIsNone(first["stageBoundsNs"][0])
                self.assertFalse(first["complete"])

    def test_draw_after_app_frame_end_cannot_supply_first_progress(self):
        attempt, fixture, events, frames = complete_evidence()
        frames[0]["app_end"] = frames[0]["draw_ts"] - 1
        result = analyze_evidence(attempt, fixture, events, frames)
        self.assertIsNone(result["rows"][0]["presentationNs"])
        self.assertIsNone(result["rows"][0]["commitToDisplayBoundsNs"])
        self.assertEqual(result["classification"]["status"], "incomplete")

    def test_gpu_completion_after_display_does_not_invalidate_matching_draw(self):
        _, _, _, frames = complete_evidence()
        candidate = frames[0]
        row = next(resolve_frames([candidate | {"app_end": candidate["presented"] + 2_000_000}]))
        self.assertTrue(row["unique"])
        self.assertEqual(row["handoff"], [25_967_000_000, 25_968_000_000])

    def test_app_frame_end_can_bound_a_post_inside_a_longer_queue_slice(self):
        _, _, _, frames = complete_evidence()
        candidate = frames[0]
        rows = list(resolve_frames([candidate | {"post_end": candidate["app_end"] + 2_000_000}]))
        self.assertEqual(rows[0]["handoff"], [25_967_000_000, 25_970_000_000])

    def test_token_resync_keeps_distinct_scope_candidates(self):
        _, _, _, frames = complete_evidence()
        candidate = frames[0]
        self.assertTrue(next(resolve_frames([candidate]))["unique"])
        rows = list(resolve_frames([candidate, candidate | {"scope_id": 900}]))
        self.assertFalse(rows[0]["unique"])

    def test_second_surfaceflinger_row_for_same_token_is_ambiguous(self):
        _, _, _, frames = complete_evidence()
        candidate = frames[0]
        self.assertTrue(next(resolve_frames([candidate]))["unique"])
        rows = list(resolve_frames([candidate, candidate | {"display_id": 900}]))
        self.assertFalse(rows[0]["unique"])

    def test_clock_drift_invalidates_clock_mapping(self):
        anchors = [dict(beforeMs=1000, beforeNs=1_000_100_000, afterNs=1_000_200_000, afterMs=1000),
                   dict(beforeMs=47000, beforeNs=47_000_100_000, afterNs=47_000_200_000, afterMs=47000)]
        self.assertEqual(clock_offset_bounds(anchors, [1_000_150_000, 47_000_150_000]), [-50_000, 50_000])
        self.assertIsNone(clock_offset_bounds(anchors, [1_000_150_000, 47_001_150_000]))

    def test_first_and_last_ordinals_exclude_closing_commit(self):
        result = analyze_evidence(*complete_evidence())
        self.assertEqual(result["coverageErrors"], [])
        self.assertEqual([row["head"] for row in result["rows"]], list(range(97, 289)))
        self.assertEqual(result["tickIntervals"]["count"], 192)
        self.assertEqual(result["planToMotion"]["count"], 192)
        self.assertEqual(result["displayGaps"]["count"], 191)
        first, last = result["rows"][0], result["rows"][-1]
        self.assertEqual(first["previousCommitFactsNs"], 25_700_500_000)
        self.assertEqual(first["dueBoundsNs"], [25_939_900_000, 25_941_099_999])
        self.assertEqual(last["commitFactsNs"], 75_620_500_000)

    def test_unmarked_earlier_presentation_preserves_gaps_but_invalidates_first_motion(self):
        attempt, fixture, events, frames = complete_evidence()
        rows = frames + [frames[0] | dict(app_id=900, app_token=990, display_id=991, display_token=992,
                                       presented=25_969_000_000, pose_id=None, pose=None, work=None, draw_ts=None)]
        result = analyze_evidence(attempt, fixture, events, rows)
        self.assertEqual(result["frameCounts"]["unmarked"], 1)
        self.assertEqual(result["displayGaps"]["count"], 192)
        self.assertIsNone(result["rows"][0]["presentationNs"])
        self.assertIsNotNone(result["rows"][0]["stageBoundsNs"][0])
        self.assertEqual(result["classification"]["status"], "incomplete")

    def test_a_missing_final_transition_stays_in_coverage(self):
        attempt, fixture, events, frames = complete_evidence()
        result = analyze_evidence(attempt, fixture, events, frames[:-1])
        self.assertEqual(len(result["rows"]), 192)
        self.assertEqual(result["rows"][-1]["head"], 288)
        self.assertFalse(result["rows"][-1]["complete"])
        self.assertEqual(result["classification"]["status"], "incomplete")

    def test_legacy_motion_uses_first_progress_after_start_barrier(self):
        attempt, fixture, events, frames = complete_evidence()
        start = next(event for event in events if event["name"].startswith("SM.t021.start "))
        start["ts"] = 25_972_000_000
        first = frames[0]
        later = first | {key: first[key] + 10_000_000 for key in (
            "scope_start", "draw_ts", "app_start", "app_end", "post_start", "post_end", "presented",
        )}
        later.update(app_id=900, app_token=991, display_id=992, display_token=993, pose_id=994)
        result = analyze_evidence(attempt, fixture, events, frames + [later])
        self.assertEqual(result["rows"][0]["presentationNs"], 25_970_000_000)
        self.assertEqual(result["planToMotion"]["count"], 192)
        self.assertEqual(result["planToMotion"]["maxMs"], 19.1)

    def test_frame_drawn_inside_but_definitely_displayed_after_the_window_is_not_missing(self):
        attempt, fixture, events, frames = complete_evidence()
        later = frames[-1] | dict(app_id=900, app_token=991, display_id=992, display_token=993, pose_id=994,
                                  presented=75_886_000_000)
        result = analyze_evidence(attempt, fixture, events, frames + [later])
        self.assertEqual(result["coverageErrors"], [])
        self.assertEqual(result["displayGaps"]["count"], 191)

    def test_mixed_owner_and_trace_loss_cannot_qualify_repeat(self):
        attempt, fixture, events, frames = complete_evidence()
        events.append(dict(name="SM.classic.pause s=4", ts=26_000_000_000, upid=41))
        frames[0]["loss"] = 1
        result = analyze_evidence(attempt, fixture, events, frames)
        self.assertIn("mixed owner event process or session", result["coverageErrors"])
        self.assertIn("trace loss, import or depth error", result["coverageErrors"])
        self.assertEqual(result["classification"]["status"], "incomplete")

    def test_presented_renderer_fallback_disqualifies_repeat(self):
        attempt, fixture, events, frames = complete_evidence()
        frames[0]["work"] = frames[0]["work"].replace("eff=canvas_mesh", "eff=reference")
        result = analyze_evidence(attempt, fixture, events, frames)
        self.assertIn("renderer fallback", result["coverageErrors"])
        self.assertIsNone(result["rows"][0]["presentationNs"])
        self.assertEqual(result["classification"]["status"], "incomplete")

    def test_dropped_renderer_fallback_disqualifies_repeat(self):
        attempt, fixture, events, frames = complete_evidence()
        dropped = frames[0] | dict(app_id=900, app_token=901, display_id=None, display_token=902,
                                   pose_id=903, work_id=904, app_status="Dropped Frame", presented=None)
        clean = analyze_evidence(attempt, fixture, events, frames + [dropped])
        self.assertEqual(clean["frameCounts"]["dropped"], 1)
        self.assertEqual(clean["coverageErrors"], [])

        dropped["work"] = dropped["work"].replace("eff=canvas_mesh", "eff=reference")
        result = analyze_evidence(attempt, fixture, events, frames + [dropped])
        self.assertIn("renderer fallback", result["coverageErrors"])
        self.assertEqual(result["frameCounts"]["dropped"], 1)
        self.assertEqual(result["rows"][0]["presentationNs"], 25_970_000_000)
        self.assertEqual(result["classification"]["status"], "incomplete")

    def test_early_pause_from_same_session_disqualifies_repeat(self):
        attempt, fixture, events, frames = complete_evidence()
        events.append(dict(name=f"SM.classic.pause s={fixture['session']}", ts=26_000_000_000, upid=frames[0]["upid"]))
        result = analyze_evidence(attempt, fixture, events, frames)
        self.assertEqual(result["coverageErrors"], ["unexpected or missing replay pause"])
        self.assertEqual(result["classification"]["status"], "incomplete")


def complete_evidence():
    run, upid, session = MOVE["runId"], MOVE["upid"], MOVE["session"]
    attempt = dict(runId=run, mode="canvas_mesh", profile="phone", placement="wrap_xy", repeat=1,
                   hardware=dict(refreshNs=16_666_666))
    fixture = {key: attempt[key] for key in ("runId", "profile", "mode", "placement")}
    fixture.update(status="passed", session=session, initialHead=1, columns=12, rows=16, moves=[])
    events, frames = [], []

    def event(name, ts):
        events.append(dict(name=name, ts=ts, upid=upid))

    def barrier(name, head, ts):
        event(f"SM.t021.{name} run={run} s={session} h={head}", ts)

    def anchor(name, head, ms):
        ns = ms * 1_000_000
        fixture[name] = dict(beforeMs=ms, afterMs=ms, beforeNs=ns, afterNs=ns + 200_000)
        barrier("clock-start" if name == "clockStart" else "clock-end", head, ns + 100_000)

    # One phone lap, using fixed course directions and observed crossing ordinals.
    headings = ("UUUUURDDDDDRUUUUURDDDDDRUUUUURDDDDDRUUUUURDDDDDD"
                "DDDDDLUUUUULDDDDDLUUUUULDDDDDLUUUUULDDDDDLUUUUUU")
    names = {"U": "UP", "D": "DOWN", "L": "LEFT", "R": "RIGHT"}
    x_steps, y_steps = {"L": -1, "R": 1}, {"U": -1, "D": 1}
    x, y = 8, 15
    anchor("clockStart", 1, 900)
    event(f"SM.plan.facts s={session} h=1 n=32 d=UP t=0 w=0 x=8 y=14", 1_000_100_000)
    for head in range(2, 290):
        incoming_ms = 1_000 + (head - 2) * 260
        outgoing_ms = incoming_ms + 260
        step = (head - 2) % 96
        heading, next_heading = headings[step], headings[(step + 1) % 96]
        x, y = (x + x_steps.get(heading, 0)) % 12, (y + y_steps.get(heading, 0)) % 16
        target_x, target_y = (x + x_steps.get(next_heading, 0)) % 12, (y + y_steps.get(next_heading, 0)) % 16
        wrap_x, wrap_y = step + 1 in (24, 72), step + 1 in (48, 96)
        tail_x, tail_y = (step - 31) % 96 + 1 in (24, 72), (step - 31) % 96 + 1 in (48, 96)
        fixture["moves"].append(dict(head=head, x=x, y=y, direction=names[heading], wrapX=wrap_x, wrapY=wrap_y,
                                     tailX=tail_x, tailY=tail_y, incomingStartMs=incoming_ms, outgoingStartMs=outgoing_ms))
        ns = outgoing_ms * 1_000_000
        turn = int(heading != next_heading)
        next_wrap = int((step + 1) % 96 + 1 in (24, 48, 72, 96))
        event(f"SM.move.facts s={session} h={head - 1} r={head} n=32 d={names[heading]} "
              f"w={int(wrap_x or wrap_y)} tw={int(tail_x or tail_y)} x={x} y={y}", ns + 500_000)
        event(f"SM.plan.facts s={session} h={head} n=32 d={names[next_heading]} t={turn} "
              f"w={next_wrap} x={target_x} y={target_y}", ns + 900_000)
        if 97 <= head < 289:
            frames.append(dict(upid=upid, pose_id=head, work_id=head, identity_id=head, scope_id=head,
                               app_id=head, display_id=head, app_token=head, display_token=head,
                               pose=f"SM.board.pose s={session} h={head} n=32 d={names[next_heading]} t={turn} e=1 c=1",
                               work="SM.mesh req=canvas_mesh eff=canvas_mesh f=200000 c=1 p=0 m=1 t=32 h=1 s=9",
                               identity=f"SM.renderer.identity run={run} mode=canvas_mesh", scope_start=ns + 1_000_000,
                               draw_ts=ns + 2_000_000, app_start=ns + 1_000_000, app_end=ns + 10_000_000,
                               post_id=head, post_start=ns + 7_000_000, post_end=ns + 8_000_000,
                               presented=ns + 10_000_000, boottime_verified=1))
    barrier("start", 97, 25_960_950_000)
    barrier("end", 289, 75_880_950_000)
    event(f"SM.classic.pause s={session}", 75_881_000_000)
    anchor("clockEnd", 289, 75_882)
    return attempt, fixture, events, frames


def slow_rows():
    deadline_wins = measure_move(MOVE | {
        "publicationNs": 1_290_000_000,
        "commitFactsNs": 1_295_000_000,
        "planNs": 1_296_000_000,
    }, [frame(0.5, 1_320_000_000, handoff=1_305_000_000)], 16_666_666)
    handoff_wins = measure_move(MOVE, [
        frame(0.5, 1_320_000_000, handoff=1_310_000_000),
    ], 16_666_666)
    half = measure_move(MOVE, [frame(0.5, 1_320_000_000, handoff=1_300_000_000)], 16_666_666)
    spans_half = measure_move(MOVE, [
        frame(0.5, 1_320_000_000, handoff=[1_299_000_000, 1_301_000_000]),
    ], 16_666_666)
    return deadline_wins, handoff_wins, half, spans_half


class ClassifyRepeatTest(unittest.TestCase):
    def test_repeat_decision(self):
        deadline, _, half, spans_half = slow_rows()
        for rows, status, winner in [
            ([deadline] * 6 + [half] * 2 + [spans_half] * 2, "dominant", "deadline_to_publication"),
            ([deadline] * 5 + [half] * 3 + [spans_half] * 2, "mixed", None),
            ([deadline] * 9, "insufficient_slow_moves", None),
        ]:
            with self.subTest(flagged=len(rows), status=status):
                result = classify_repeat(rows)
                self.assertTrue(result["complete"])
                self.assertEqual(result["definitelyFlagged"], len(rows))
                self.assertEqual(result["status"], status)
                self.assertEqual(result["dominant"], winner)

    def test_uncertain_slow_rows_preserve_only_guaranteed_majorities(self):
        _, handoff_wins, half, _ = slow_rows()
        move = MOVE | {"previousCommitFactsNs": 1_005_000_000, "commitFactsNs": 1_261_766_666}
        maybe_shown = [1_295_433_332, 1_295_433_333]
        maybe_neutral = measure_move(move, [frame(0.5, maybe_shown, handoff=1_280_000_000)], 16_666_666)
        maybe_wins = measure_move(move, [frame(0.5, maybe_shown, handoff=1_290_000_000)], 16_666_666)
        base_rows = [handoff_wins] * 6 + [half] * 4

        robust = classify_repeat(base_rows + [maybe_neutral, maybe_wins])
        self.assertEqual(robust["dominant"], "publication_to_handoff")
        self.assertEqual(robust["definitelyFlagged"], 10)
        self.assertEqual(robust["possiblyFlagged"], 12)
        self.assertIsNone(classify_repeat(base_rows + [maybe_neutral] * 2)["dominant"])
        self.assertEqual(classify_repeat([handoff_wins] * 9 + [maybe_wins])["status"],
                         "insufficient_slow_moves")

    def test_quiet_and_incomplete_repeats_have_distinct_status(self):
        quiet_move = MOVE | {"previousCommitFactsNs": 1_005_000_000}
        quiet_frame = frame(0.5, 1_290_000_000, handoff=1_280_000_000)
        quiet = measure_move(quiet_move, [quiet_frame], 16_666_666)
        incomplete = measure_move(quiet_move, [], 16_666_666)
        deadline, _, _, _ = slow_rows()

        quiet_repeat = classify_repeat([quiet] * 10)
        self.assertEqual(quiet_repeat["status"], "insufficient_slow_moves")
        self.assertEqual(quiet_repeat["possiblyFlagged"], 0)
        self.assertIsNone(quiet_repeat["dominant"])
        partial_repeat = classify_repeat([deadline] * 10 + [incomplete])
        self.assertEqual(partial_repeat["status"], "incomplete")
        self.assertIsNone(partial_repeat["dominant"])

    def test_profiles_require_agreement_between_complete_repeats(self):
        deadline, handoff, _, _ = slow_rows()
        deadline_repeat = classify_repeat([deadline] * 10)
        handoff_repeat = classify_repeat([handoff] * 10)
        self.assertEqual(classify_profile([deadline_repeat, deadline_repeat])["dominant"],
                         "deadline_to_publication")
        self.assertEqual(classify_profile([deadline_repeat, handoff_repeat])["status"], "mixed")
        self.assertEqual(classify_profile([deadline_repeat])["status"], "incomplete")
        self.assertEqual(classify_profile([deadline_repeat, classify_repeat([])])["status"],
                         "incomplete")

    def test_common_recommendation_requires_agreement_across_profiles(self):
        deadline, handoff, _, _ = slow_rows()
        phone = classify_profile([classify_repeat([deadline] * 10)] * 2)
        tablet = classify_profile([classify_repeat([handoff] * 10)] * 2)
        self.assertEqual(classify_profiles({"phone": phone, "tablet": phone})["dominant"],
                         "deadline_to_publication")
        self.assertEqual(classify_profiles({"phone": phone, "tablet": tablet})["status"], "mixed")
        self.assertEqual(classify_profiles({"phone": phone})["status"], "incomplete")
