import json
import os
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import capture
import report


MS = 1_000_000


def objects(scene, course):
    count = {"D": 14, "E": 28}.get(scene, 0)
    occupied = {(m["x"], m["y"]) for m in course.values()} | {(6, 8)}
    def free(x, y):
        return all(((x + dx) % 12, (y + dy) % 16) not in occupied
                   for dx in (-1, 0, 1) for dy in (-1, 0, 1))
    cells = [(x, y) for y in range(16) for x in range(12) if free(x, y)]
    cells.sort(key=lambda pair: ((pair[0] + pair[1]*12) * 73 + 19) % 192)
    for i, (x, y) in enumerate(cells[:count]):
        cricket, sway = i % 14 >= 12, 8 <= i % 14 < 12
        yield dict(x=x, y=y, kind="CRICKET" if cricket else "SWAY" if sway else "STATIC",
                   phaseDegrees=i*137 % 360, periodNs=920_000_000 if cricket else 1_680_000_000,
                   width=.62, height=.42 if cricket else .56, leftMin=.1 if sway else .19,
                   leftMax=.28 if sway else .19, topMin=.065 if cricket else .24,
                   topMax=.355 if cricket else .24, shadowTop=.746, shadowHeight=.104)


def sample(scene="E", kind="qualify"):
    first, close = (35, 43) if kind == "qualify" else (127, 319)
    run = "T022-1234567890abcdef"
    mode = "reference" if scene == "A" else "canvas_mesh"
    attempt = dict(runId=run, profile="phone", scene=scene, kind=kind, status="captured",
                   repeat=int(kind == "timed"), hardware=dict(refreshNs=16_666_667),
                   apk=dict(pacing="a"*64, pacingAndroidTest="b"*64))
    course = capture.timing._approved_course(12, 31)
    course[320] = course[32]
    events, frames, moves = [], [], []

    def emit(ms, name):
        events.append(dict(ts=ms*MS, name="SM."+name, upid=1))

    def mark(ms, key, head):
        emit(ms, f"t022.{key} run={run} s=1 h={head} scene={scene} profile=phone kind={kind}")
        return dict(beforeMs=ms, afterMs=ms, beforeNs=ms*MS, afterNs=ms*MS)

    start = mark(999, "clock-start", 31)
    swipe = 0
    for head in range(31, close + 1):
        now = 1000 + 240*(head-31)
        move = course[head+1]
        turn = int(head > 31 and course[head]["direction"] != move["direction"])
        direction = move["direction"]
        fields = f"n=32 d={direction} t={turn} w={int(move['wrapX'] or move['wrapY'])}"
        at = f"x={move['x']} y={move['y']}"
        emit(now+1, f"plan.facts s=1 h={head} {fields} {at}")
        if head == first:
            mark(now+2, "start", head)
        for delta, phase in [(20, 20000), (70, 200000)]:
            token = len(frames) + 1
            ts = (now+delta)*MS
            work = "p=350 m=0 t=0" if scene == "A" else "p=0 m=1 t=100"
            n = {"D": 14, "E": 28}.get(scene, 0)
            count = int(scene != "A")
            frames.append(dict(
                upid=1, pose_id=token, scope_id=token, app_id=token, identity_id=token, work_id=token,
                scene_id=token, display_id=token, app_token=token, display_token=token, display_upid=2,
                layer_name="TX - com.acp.snakemath.pacing/com.acp.snakemath.app.MainActivity#1",
                app_status="Late Present", display_status="On-time Present", presented=ts,
                app_start=ts-15*MS, scope_start=ts-14*MS, draw_ts=ts-7*MS, app_end=ts-2*MS,
                board_ns=5*MS, deadline=ts-3*MS,
                identity=f"SM.renderer.identity run={run} mode={mode}",
                pose=f"SM.board.pose s=1 h={head} n=32 d={direction} t={turn} e=1 c=1",
                work=f"SM.mesh req={mode} eff={mode} f={phase} c=1 {work} h=1 s=32",
                scene=f"SM.t022.scene req={scene} eff={scene} n={n} moving={n*3//7} ns={ts if n else 0} "
                      f"shadows={count} bases={count} spots={32*count} heads={count}",
                loss=0, import_errors=0, import_notices=4, depth_errors=0, boottime_verified=1))
        if head == close:
            break
        receipt = dict(head=head+1, **move, incomingStartMs=now, outgoingStartMs=now+240)
        moves.append(receipt)
        following = course[head+2]["direction"]
        if direction != following:
            swipe += 1
            receipt["acceptedTurn"] = following
            emit(now+3, f"swipe i={swipe} s=1 d={following} run={run}")
            emit(now+4, f"swipe.out i={swipe} s=1 h={head} d={following} n=32 q=0 o=queued p={head+1}")
        emit(now+240, f"move.facts s=1 h={head} r={head+1} {fields} tw={int(move['tailX'] or move['tailY'])} {at}")
    mark(now+2, "end", close)
    end = mark(now+3, "clock-end", close)
    emit(now+100, "classic.pause s=1")
    fixture = dict(runId=run, mode=mode, scene=scene, profile="phone", kind=kind, placement="wrap_xy",
                   session=1, columns=12, rows=16, firstHead=first, closingHead=close, initialHead=31,
                   clockStart=start, clockEnd=end, pauseHead=close, moves=moves, status="passed",
                   objects=list(objects(scene, course)))
    return attempt, fixture, events, frames


class EvidenceTest(unittest.TestCase):
    def check(self, *data):
        return report.analyze_evidence(*data)

    def test_complete_scenes(self):
        for scene in "ABCDE":
            with self.subTest(scene=scene):
                result = self.check(*sample(scene, "timed"))
                self.assertEqual([], result["coverageErrors"])
                self.assertEqual(192, len(result["moves"]))
                self.assertEqual(46080*MS, result["activeNs"])
                self.assertEqual(5, result["stats"]["boardDraw"]["p95Ms"])
                self.assertEqual(-1, result["stats"]["deadlineMargin"]["p95Ms"])
                self.assertEqual(237, result["stats"]["swipeToPlan"]["p50Ms"])
                self.assertFalse(result["absoluteTargets"]["displayGaps"])
                self.assertTrue(result["absoluteTargets"]["firstMotion"])

    def test_mixed_missing_or_lost_evidence(self):
        data = sample()
        row = data[-1][10]
        for change in [dict(loss=1), dict(scene=None), dict(upid=2), dict(display_id=None),
                       dict(pose_id=None, pose=None), dict(presented=None), dict(app_token=10),
                       dict(scene=row["scene"].replace("eff=E", "eff=B")),
                       dict(identity=row["identity"].replace("T022", "T021")),
                       dict(work=row["work"].replace("eff=canvas_mesh", "eff=reference"))]:
            with self.subTest(change=change):
                frames = data[-1].copy()
                frames[10] = row | change
                self.assertTrue(self.check(*data[:-1], frames)["coverageErrors"])
        self.assertTrue(self.check(*data[:-1], data[-1] + [row | dict(scene_id=999)])["coverageErrors"])

    def test_wrong_course_pause_turn_and_boundaries(self):
        attempt, fixture, events, frames = sample()
        for bad in ["SM.swipe.out", "SM.t022.clock-start", "SM.classic.pause", "SM.move.facts"]:
            with self.subTest(bad=bad):
                reduced = [ev for ev in events if not ev["name"].startswith(bad)]
                self.assertTrue(self.check(attempt, fixture, reduced, frames)["coverageErrors"])
        events[-1]["ts"] = events[-2]["ts"]-1
        self.assertTrue(self.check(attempt, fixture, events, frames)["coverageErrors"])
        data = sample()
        data[1]["moves"][2]["y"] += 1
        self.assertTrue(self.check(*data)["coverageErrors"])
        for sliced in [frames[8:], frames[:-2]]:
            self.assertTrue(self.check(*sample()[:-1], sliced)["coverageErrors"])

    def test_animated_time_does_not_disguise_frozen_snake(self):
        data = sample()
        data[-1][9]["work"] = data[-1][8]["work"]
        result = self.check(*data)
        self.assertEqual([], result["coverageErrors"])
        self.assertEqual(1, result["frameCounts"]["repeats"])
        self.assertEqual(240, result["stats"]["poseGaps"]["maxMs"])

    def test_mutated_populated_objects(self):
        for change in [dict(x=8, y=15), dict(phaseDegrees=0), dict(periodNs=123),
                       dict(width=1), dict(shadowHeight=0), dict(kind="STATIC")]:
            with self.subTest(change=change):
                data = sample()
                data[1]["objects"][-1].update(change)
                self.assertTrue(self.check(*data)["coverageErrors"])

    def test_pose_gap_starts_before_repeated_startup_frame(self):
        data = sample()
        frames = data[-1]
        frames[7]["work"] = frames[6]["work"]
        result = self.check(*data)
        self.assertEqual([], result["coverageErrors"])
        self.assertEqual(0, result["frameCounts"]["repeats"])
        self.assertEqual(240, result["stats"]["poseGaps"]["maxMs"])

    def test_paused_draw_with_scope_already_started_does_not_contaminate_measurement(self):
        data = sample()
        paused = data[-1][-1]
        pause = data[2][-1]["ts"]
        paused.update(draw_ts=pause+MS, app_end=pause+2*MS, presented=pause+3*MS,
                      pose=paused["pose"].replace("e=1", "e=0"))
        self.assertEqual([], self.check(*data)["coverageErrors"])

    def test_unproven_miss_at_closing_edge_stays_open(self):
        data = sample()
        frames = data[-1][:-2]
        frames[-2]["work"] = frames[-2]["work"].replace("f=20000", "f=0")
        frames[-1]["work"] = frames[-2]["work"]
        frames[-1]["presented"] = data[2][-2]["ts"] + MS
        result = self.check(*data[:-1], frames)
        self.assertTrue(result["coverageErrors"])
        self.assertFalse(result["moves"])

    def test_positive_pose_repeating_across_end_needs_a_later_changed_pose(self):
        data = sample()
        frames = data[-1]
        frames[-3]["work"] = frames[-4]["work"]
        frames[-3]["presented"] = data[2][-2]["ts"] + MS
        unknown = self.check(*data[:-1], frames[:-2])
        self.assertTrue(unknown["coverageErrors"])
        self.assertFalse(unknown["moves"])
        complete = self.check(*data)
        self.assertEqual([], complete["coverageErrors"])
        self.assertEqual(240, complete["stats"]["poseGaps"]["maxMs"])
        self.assertEqual([], complete["missedHeads"])

    def test_missing_token_and_duplicate_dropped_token(self):
        for patch_row in [dict(display_token=None), dict(app_token=None),
                          dict(display_status="Unspecified Present")]:
            with self.subTest(patch_row=patch_row):
                data = sample()
                data[-1][8].update(patch_row)
                self.assertTrue(self.check(*data)["coverageErrors"])
        data = sample()
        row = data[-1][9]
        row["app_status"] = "Dropped Frame"
        data[-1].append(row | dict(app_id=200))
        self.assertTrue(self.check(*data)["coverageErrors"])

    def test_dropped_frames_prove_miss_but_unresolved_frames_do_not(self):
        data = sample()
        for frame in data[-1][8:10]:
            frame.update(app_status="Dropped Frame", display_id=None, presented=None)
        result = self.check(*data)
        self.assertEqual([], result["coverageErrors"])
        self.assertEqual(2, result["frameCounts"]["dropped"])
        self.assertIsNone(result["moves"][0]["motionNs"])
        self.assertEqual([35], result["missedHeads"])
        data[-1][9]["app_status"] = "On-time Present"
        self.assertTrue(self.check(*data)["coverageErrors"])

    def test_dropped_draws_prove_animation_but_do_not_count_as_presented_changes(self):
        for scene in "DE":
            with self.subTest(scene=scene):
                data = sample(scene, "timed")
                measured = data[-1][192:-2]  # heads 127 through 318, two drawings each
                for frame in [measured[0], *measured[1::2]]:
                    frame.update(app_status="Dropped Frame", display_id=None, presented=None)
                result = self.check(*data)
                self.assertEqual([], result["coverageErrors"])
                self.assertEqual(193, result["frameCounts"]["dropped"])
                self.assertEqual(0, result["frameCounts"]["intraTickAnimationChanges"])
                self.assertEqual(192, result["frameCounts"]["intraTickDrawAnimationChanges"])
                self.assertEqual([127], result["missedHeads"])
                self.assertIsNone(result["moves"][0]["motionNs"])
                self.assertFalse(result["absoluteTargets"]["firstMotion"])

    def test_dropped_draw_cannot_hide_backward_animation_time(self):
        data = sample()
        dropped = data[-1][9]
        dropped.update(app_status="Dropped Frame", display_id=None, presented=None,
                       scene=dropped["scene"].replace(f"ns={dropped['presented']}", "ns=1"))
        self.assertTrue(self.check(*data)["coverageErrors"])

    def test_in_flight_last_move_after_end_is_progress(self):
        data = sample()
        frames = data[-1]
        frames[-4]["presented"] = frames[-2]["presented"]-2*MS
        frames[-3]["presented"] = frames[-2]["presented"]-MS
        result = self.check(*data)
        self.assertEqual([], result["coverageErrors"])
        self.assertEqual(257*MS, result["moves"][-1]["motionNs"])


class PublishTest(unittest.TestCase):
    def test_partial_sanitized_repeat_report(self):
        runs = []
        for i, scene in enumerate("ABCDE"):
            data = sample(scene, "timed")
            run = data[0] | report.analyze_evidence(*data)
            run.update(runId=f"T022-{i:016x}", device="private", hardware=run["hardware"] | dict(serial="private"))
            runs.append(run)
        with tempfile.TemporaryDirectory() as root:
            out = Path(root)
            report.publish(runs, out)
            raw = (out/"receipts/summary.json").read_bytes()
            self.assertNotIn(b"private", raw)
            summary = json.loads(raw)
            self.assertFalse(summary["complete"])
            self.assertFalse(summary["pairs"][0]["ratio"])
            self.assertEqual(6, len(summary["pairs"][0]["changes"]))
            self.assertEqual(961, len((out/"receipts/moves.csv").read_text().splitlines()))
            report.publish(runs, out)
            self.assertEqual(raw, (out/"receipts/summary.json").read_bytes())

    def test_empty_and_rollback(self):
        with tempfile.TemporaryDirectory() as root:
            out = Path(root)
            files = [out/"receipts/moves.csv", out/"receipts/summary.json", out/"findings.md"]
            replace = os.replace
            def blocked(src, dest):
                if Path(dest) == files[-1]:
                    raise PermissionError("locked")
                return replace(src, dest)
            for previous in (False, True):
                if previous:
                    report.publish([], out)
                    self.assertFalse(json.loads(files[1].read_bytes())["complete"])
                    for f in files:
                        f.write_bytes(b"saved")
                with patch("os.replace", blocked), self.assertRaises(PermissionError):
                    report.publish([], out)
                for f in files:
                    self.assertEqual(f.read_bytes() if f.exists() else None, b"saved" if previous else None)
