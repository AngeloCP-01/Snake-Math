from collections import Counter
from hashlib import sha256
import importlib.util
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

from analyze import frame_gaps
from inspect_release import write


DAEMON = b"level 1 medium pressure event triggered\n"
MARKER = b"B|344|SM.valid marker\n"


def capture(*events):
    # One ftrace packet with CPU metadata, unmodified packet metadata and a
    # second opaque packet. All test event lengths fit in one varint byte.
    bundle = bytes.fromhex("0800") + b"".join(events) + bytes.fromhex("1800")
    packet = bytes((10, len(bundle))) + bundle + bytes.fromhex("5001")
    return bytes((10, len(packet))) + packet + bytes.fromhex("0a02402a")


def event(timestamp, tid, message):
    # Timestamp and TID are single-byte fixture values.
    return bytes((18, len(message) + 8, 8, timestamp, 16, tid, 26, len(message) + 2,
                  18, len(message))) + message


def print_row(ts, tid, message, process="/system/bin/lmkd", reused=False):
    return dict(ts=str(ts), tid=str(tid), message_hex=message.hex(), process=process,
                pid=str(tid), thread_name="lmkd", thread_birth="[NULL]", thread_end="[NULL]",
                process_birth="[NULL]", process_end="[NULL]", cpu="0", reused=str(int(reused)))


class ImportTest(unittest.TestCase):
    def setUp(self):
        if importlib.util.find_spec("trace_import") is None:
            self.fail("The audited trace importer is missing")
        import trace_import
        self.module = trace_import
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        directory = Path(temporary.name)
        self.source = directory / "raw.pftrace"
        self.output = directory / "proof"
        self.processor = directory / "pinned-processor"
        self.processor.write_bytes(b"pinned")
        patcher = patch.object(self.module, "PROCESSOR_HASH", sha256(b"pinned").hexdigest())
        patcher.start()
        self.addCleanup(patcher.stop)

    def qualify(self, binary, before, after=None):
        self.source.write_bytes(binary)
        self.original_hash = sha256(binary).hexdigest()
        summaries = [before] if after is None else [before, after]
        with patch.object(self.module, "snapshot", side_effect=summaries):
            return self.module.qualify_chunk(self.processor, self.source, self.original_hash, self.output)

    def evidence(self, errors, rows, *, presented="120", wait="5", loss="0", depth="0"):
        stats = Counter({("systrace_parse_failure", "[NULL]", "error", "trace", "0", "0", str(errors)): 1}) if errors else Counter()
        if loss != "0":
            stats[("ftrace_cpu_overrun_end", "0", "data_loss", "trace", "0", "0", loss)] = 1
        return self.module.Snapshot(
            health=dict(section="android-trace-health", parse_errors=str(errors), lmkd_prints="0", companion_process_prints="0",
                        prints_during_play="0", companion_prints_during_play="0", reported_loss_stats=loss),
            prints=rows, stats=stats, facts={"frames": Counter({(presented, wait, depth): 1})},
        )

    def verify_rejected(self, pattern, binary, before, after=None):
        with self.assertRaisesRegex(ValueError, pattern):
            self.qualify(binary, before, after)
        self.assertEqual(sha256(self.source.read_bytes()).hexdigest(), self.original_hash)
        self.assertFalse(list(self.output.rglob("*.pftrace")))

    def test_removes_only_attributed_diagnostic_and_preserves_marker_from_same_daemon(self):
        binary = capture(event(10, 45, DAEMON), event(11, 45, MARKER))
        marker = print_row(11, 45, MARKER)
        result = self.qualify(binary, self.evidence(1, [print_row(10, 45, DAEMON), marker]),
                              self.evidence(0, [marker]))
        self.assertEqual(result.read_bytes(), capture(event(11, 45, MARKER)))
        self.assertEqual(self.source.read_bytes(), binary)
        self.assertNotEqual(result, self.source)

    def test_same_text_from_another_process_cannot_be_omitted(self):
        self.verify_rejected("attributed", capture(event(10, 45, DAEMON)),
                             self.evidence(1, [print_row(10, 45, DAEMON, "/system/bin/other")]))

    def test_unknown_daemon_format_is_rejected(self):
        message = b"unknown daemon message\n"
        self.verify_rejected("Unknown", capture(event(10, 45, message)),
                             self.evidence(1, [print_row(10, 45, message)]))

    def test_duplicate_timestamp_and_reused_emitter_are_rejected(self):
        row = print_row(10, 45, DAEMON)
        self.verify_rejected("Ambiguous", capture(event(10, 45, DAEMON), event(10, 45, DAEMON)),
                             self.evidence(1, [row]))
        self.verify_rejected("Ambiguous", capture(event(10, 45, DAEMON)),
                             self.evidence(1, [dict(row, reused="1")]))

    def test_clean_chunk_uses_original_bytes(self):
        binary = capture(event(11, 45, MARKER))
        result = self.qualify(binary, self.evidence(0, [print_row(11, 45, MARKER)]))
        self.assertEqual(result, self.source)
        self.assertEqual(result.read_bytes(), binary)

    def test_truncated_packet_fails_even_if_processor_reported_clean(self):
        self.verify_rejected("Truncated", capture(event(11, 45, MARKER))[:-1], self.evidence(0, []))

    def test_error_count_or_message_byte_mismatch_cannot_qualify(self):
        binary = capture(event(10, 45, DAEMON))
        self.verify_rejected("attributed", binary, self.evidence(2, [print_row(10, 45, DAEMON)]))
        self.verify_rejected("match", binary, self.evidence(1, [print_row(10, 45, DAEMON.rstrip())]))

    def test_moved_presentation_changed_wait_loss_or_depth_blocks_publication(self):
        binary = capture(event(10, 45, DAEMON))
        before = self.evidence(1, [print_row(10, 45, DAEMON)])
        for change in ({"presented": "121"}, {"wait": "6"}, {"loss": "1"}, {"depth": "1"}):
            with self.subTest(change=change):
                self.verify_rejected("changed", binary, before, self.evidence(0, [], **change))

    def test_archived_chunk_hashes_are_tied_to_the_original_attempt_receipt(self):
        from samsung import diagnostic_rows
        from verify_run import VIVO

        root = self.source.parent
        series = root / "series.json"
        rows = diagnostic_rows("T018-archived", VIVO)
        write(series, dict(visit=1, model=VIVO.model, appSha256="app", companionSha256="test", runs=rows))
        run_id = rows[0]["runId"]
        archived = root / "receipts" / run_id
        local = root / "local" / run_id
        for folder, digest in ((archived, "original-chunk"), (local, "changed-chunk")):
            folder.mkdir(parents=True)
            write(folder / "attempt.json", dict(chunks=[dict(directory="chunk-01", sha256=digest)]))
        pair = {"debug": {"sha256": "app"}, "companion": {"sha256": "test"}}
        with (patch.object(self.module, "HERE", root), patch.object(self.module, "ARCHIVE_SERIES", series),
              patch.object(self.module, "verify_capture", return_value={"chunks": []})):
            with self.assertRaisesRegex(ValueError, "Archived receipt changed"):
                self.module.archive_inputs(pair)


class ExistingHealthGatesTest(unittest.TestCase):
    def test_only_parse_clean_draws_before_a_known_boundary_are_eligible(self):
        row = dict(upid="1", draw_id="10", run_id="r", mode="reference", ts="100", eligible="1",
                   copies="1", head="63", session="1", length="32", direction="DOWN", turn="0",
                   app_token="[NULL]", presented="[NULL]", trace_end="180")
        attempt = dict(runId="r", mode="reference", replayRoute="inside")
        fixture = dict(initialHead=31, commits=96, session=1)
        for changes, errors, expected in (
            ({}, "1", 0), ({"health_loss": "1"}, "0", 0), ({"depth_errors": "1"}, "0", 0),
            ({"depth_errors": "1", "depth_limit_ts": "100"}, "0", 0),
            ({"depth_errors": "1", "depth_limit_ts": "101"}, "0", 1),
        ):
            with self.subTest(changes=changes, errors=errors):
                draws, _ = frame_gaps([dict(row, **changes)], [], {"parse_errors": errors}, attempt, fixture, 1)
                self.assertEqual(len(draws), expected)
