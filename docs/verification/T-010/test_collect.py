"""Collection contracts; no Android device required."""
import copy
import io
import json
import os
from pathlib import Path
import sys
import struct
import tempfile
import time
import unittest
from unittest.mock import patch
import xml.etree.ElementTree as ET
import zlib

import collect


def fresh_receipt():
    return dict(
        case='phone_short', attempt=1, serial='fake', phase='before', run_id='new',
        initial_host_usable=True, health_before=True, health_after=True,
        instrumentation=dict(exit_code=0, timed_out=False, passed=True),
        freshness=dict(absence_confirmed=True, one_writer=True,
                       start_run_id='new', final_present=True),
        readiness=dict(running=True, foreground=True, initial_length=6),
        fixture=dict(initialLength=6, finalLength=6, columns=12, rows=16,
                     tickMillis=240, committedMoves=50),
        counters=dict(valid=True), trace=dict(captured=True, loss='unknown'),
        screenshot=dict(valid=True),
    )


class LedgerSaveTest(unittest.TestCase):
    def test_partial_write_preserves_previous_ledger_and_allows_later_update(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / 'attempts.json'
            collect.save(path, {'attempts': [1]})
            original = path.read_bytes()
            real_open = io.open

            class InterruptedWriter:
                def __init__(self, stream):
                    self.stream = stream

                def __getattr__(self, name):
                    return getattr(self.stream, name)

                def __enter__(self):
                    return self

                def __exit__(self, *args):
                    self.stream.close()

                def write(self, data):
                    self.stream.write(data[:1])
                    raise OSError('interrupted disk write')

            def failing_open(file, mode='r', *args, **kwargs):
                stream = real_open(file, mode, *args, **kwargs)
                return InterruptedWriter(stream) if 'w' in mode else stream

            with patch('io.open', side_effect=failing_open):
                with self.assertRaises(OSError):
                    collect.save(path, {'attempts': [1, 2]})
            self.assertEqual(original, path.read_bytes())
            self.assertEqual([path], list(Path(directory).iterdir()))
            collect.save(path, {'attempts': [1, 2]})
            self.assertEqual({'attempts': [1, 2]}, json.loads(path.read_text()))

    def test_failed_replacement_preserves_previous_ledger(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / 'attempts.json'
            collect.save(path, {'attempts': [1]})
            original = path.read_bytes()
            with patch('os.replace', side_effect=PermissionError('replacement denied')):
                with self.assertRaises(PermissionError):
                    collect.save(path, {'attempts': [1, 2]})
            self.assertEqual(original, path.read_bytes())
            self.assertEqual([path], list(Path(directory).iterdir()))

    def test_failed_finalization_keeps_reserved_attempt(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            ledger_path = root / 'attempts.json'
            real_replace = os.replace
            ledger_writes = 0

            def fail_final_update(source, destination):
                nonlocal ledger_writes
                if Path(destination) == ledger_path:
                    ledger_writes += 1
                    if ledger_writes == 2:
                        raise OSError('interrupted final ledger update')
                real_replace(source, destination)

            collector = collect.Collector('fake', 'fake', 'phone_short', 'before', root)
            with patch.object(collector, 'health', return_value=False), \
                 patch('os.replace', side_effect=fail_final_update):
                with self.assertRaises(OSError):
                    collector.run()
            attempts = json.loads(ledger_path.read_text())['cases']['phone_short']
            self.assertEqual(1, len(attempts))
            self.assertEqual(1, attempts[0]['attempt'])
            self.assertEqual('started', attempts[0]['outcome'])
            self.assertTrue((root / attempts[0]['directory'] / 'receipt.json').exists())


class BoundedCommandTest(unittest.TestCase):
    def test_timeout_preserves_both_partial_streams(self):
        with tempfile.TemporaryDirectory() as directory:
            result = collect.run_bounded(
                [sys.executable, '-u', '-c',
                 "import time,sys; print('emitted',flush=True); "
                 "print('diagnostic',file=sys.stderr,flush=True); time.sleep(30)"],
                0.5, Path(directory))
            self.assertTrue(result.timed_out)
            self.assertIn(b'emitted', result.stdout_path.read_bytes())
            self.assertIn(b'diagnostic', result.stderr_path.read_bytes())
            self.assertLess(result.duration_seconds, 4)

    def test_nonzero_exit_is_preserved(self):
        with tempfile.TemporaryDirectory() as directory:
            result = collect.run_bounded([sys.executable, '-c', 'raise SystemExit(7)'],
                                         2, Path(directory))
            self.assertEqual(7, result.exit_code)


class ClassificationTest(unittest.TestCase):
    def test_screenshot_and_instrumentation_failure_keep_independent_counters(self):
        receipt = fresh_receipt()
        receipt['instrumentation'].update(exit_code=1, passed=False)
        receipt['screenshot']['valid'] = False
        result = collect.classify_sample(receipt)
        self.assertEqual('failed', result['instrumentation'])
        self.assertEqual('failed', result['screenshot'])
        self.assertEqual('valid', result['counters'])
        self.assertEqual('valid', result['movement'])
        self.assertEqual('partial', result['outcome'])

    def test_stale_or_missing_final_metadata_cannot_validate_movement(self):
        for mutation in ('absent', 'stale', 'not_cleared', 'two_writers'):
            with self.subTest(mutation=mutation):
                receipt = fresh_receipt()
                if mutation == 'absent':
                    receipt['freshness']['final_present'] = False
                elif mutation == 'stale':
                    receipt['freshness']['start_run_id'] = 'old'
                elif mutation == 'not_cleared':
                    receipt['freshness']['absence_confirmed'] = False
                else:
                    receipt['freshness']['one_writer'] = False
                result = collect.classify_sample(receipt)
                self.assertEqual('unknown', result['movement'])
                self.assertNotEqual('complete', result['outcome'])

    def test_missing_data_never_defaults_to_pass(self):
        result = collect.classify_sample({})
        self.assertEqual('unknown', result['health'])
        self.assertEqual('unknown', result['readiness'])
        self.assertEqual('unknown', result['counters'])
        self.assertNotEqual('complete', result['outcome'])

    def test_fixture_screenshot_needs_fresh_start_even_without_final_json(self):
        receipt = fresh_receipt()
        receipt['freshness']['start_run_id'] = 'old'
        self.assertEqual('unknown', collect.classify_sample(receipt)['screenshot'])
        receipt['freshness']['start_run_id'] = 'new'
        receipt['freshness']['final_present'] = False
        self.assertEqual('valid', collect.classify_sample(receipt)['screenshot'])

    def test_transition_screenshots_are_classified_independently_of_fixture_metadata(self):
        for case, labels in [('phone_journey', ['ready', 'running', 'paused', 'home']),
                             ('phone_focus', ['focus-exit'])]:
            receipt = dict(case=case, captures=[dict(label=label, valid=True) for label in labels])
            self.assertEqual('valid', collect.classify_sample(receipt)['screenshot'])
            receipt['captures'][-1]['valid'] = False
            self.assertEqual('failed', collect.classify_sample(receipt)['screenshot'])

    def test_home_tap_and_valid_capture_do_not_confirm_destination(self):
        receipt = dict(case='phone_journey', journey_transitions=[dict(action='home')],
                       captures=[dict(label=label, valid=True)
                                 for label in ('ready', 'running', 'paused', 'home')])
        actual = collect.classify_sample(receipt)
        self.assertEqual('valid', actual['screenshot'])
        self.assertEqual('unknown', actual.get('home_arrival'))
        receipt['home_arrival'] = dict(confirmed=True)
        self.assertEqual('valid', collect.classify_sample(receipt).get('home_arrival'))

    def test_wrong_profile_length_or_interval_cannot_validate_movement(self):
        for field, value in [('columns', 20), ('rows', 12), ('initialLength', 96), ('tickMillis', 960)]:
            with self.subTest(field=field):
                receipt = fresh_receipt()
                receipt['fixture'][field] = value
                self.assertEqual('invalid', collect.classify_sample(receipt)['movement'])

    def test_readiness_rejects_wrong_length_and_keeps_missing_length_unknown(self):
        for case, correct, wrong in [('phone_short', 6, 96), ('phone_long', 96, 6),
                                     ('tablet_short', 6, 160), ('tablet_long', 160, 96)]:
            with self.subTest(case=case):
                receipt = fresh_receipt()
                receipt['case'] = case
                receipt['readiness']['initial_length'] = wrong
                self.assertEqual('failed', collect.classify_sample(receipt)['readiness'])
                receipt['readiness']['initial_length'] = correct
                self.assertEqual('valid', collect.classify_sample(receipt)['readiness'])
                del receipt['readiness']['initial_length']
                self.assertEqual('unknown', collect.classify_sample(receipt)['readiness'])

    def test_explicit_readiness_failure_cannot_be_overridden_by_other_fields(self):
        receipt = fresh_receipt()
        receipt['readiness']['failed'] = True
        self.assertEqual('failed', collect.classify_sample(receipt)['readiness'])

    def test_later_unhealthy_host_stops_but_initially_unusable_is_blocked(self):
        receipt = fresh_receipt()
        receipt['health_after'] = False
        result = collect.classify_sample(receipt)
        self.assertEqual('required_host_became_unhealthy', result['stop_reason'])
        self.assertEqual('inconclusive', result['outcome'])
        receipt['initial_host_usable'] = False
        result = collect.classify_sample(receipt)
        self.assertEqual('initial_required_host_unusable', result['stop_reason'])
        self.assertEqual('blocked', result['outcome'])

    def test_recorded_trace_loss_is_explicit_and_cannot_pass(self):
        receipt = fresh_receipt()
        receipt['trace']['loss'] = 'lost'
        result = collect.classify_sample(receipt)
        self.assertEqual('captured_with_loss', result['trace'])
        self.assertNotEqual('complete', result['outcome'])

    def test_missing_trace_channels_or_event_coverage_never_passes(self):
        receipt = fresh_receipt()
        receipt['trace'].update(loss='none', missing_categories=[],
                                coverage=dict(scheduler='observed', graphics='observed'))
        self.assertEqual('valid', collect.classify_sample(receipt)['trace'])
        for missing in ('gfx', 'scheduler_events', 'graphics_events'):
            with self.subTest(missing=missing):
                altered = copy.deepcopy(receipt)
                if missing == 'gfx':
                    altered['trace']['missing_categories'] = ['gfx']
                else:
                    altered['trace']['coverage'][missing.split('_')[0]] = 'unknown'
                result = collect.classify_sample(altered)
                self.assertNotEqual('valid', result['trace'])
                self.assertEqual('none', result.get('trace_loss'))
                self.assertEqual('unknown', result.get('trace_coverage'))
        del receipt['trace']['coverage']
        self.assertNotEqual('valid', collect.classify_sample(receipt)['trace'])


class AttemptTest(unittest.TestCase):
    def test_failed_prechecks_consume_attempts_and_other_cases_remain_available(self):
        ledger = {}
        for number in (1, 2, 3):
            self.assertEqual(number, collect.begin_attempt(ledger, 'phone_short', 'before'))
            ledger['cases']['phone_short'][-1]['outcome'] = 'failed_precheck'
        snapshot = copy.deepcopy(ledger)
        with self.assertRaises(collect.AttemptLimit):
            collect.begin_attempt(ledger, 'phone_short', 'after')
        self.assertEqual(snapshot, ledger)
        self.assertEqual(1, collect.begin_attempt(ledger, 'phone_long', 'diagnostic'))
        directories = [r['directory'] for rows in ledger['cases'].values() for r in rows]
        self.assertEqual(len(directories), len(set(directories)))

    def test_unknown_case_and_phase_are_rejected_before_mutation(self):
        for case, phase in [('phone_extra', 'before'), ('phone_short', 'retry')]:
            ledger = {}
            with self.assertRaises(ValueError):
                collect.begin_attempt(ledger, case, phase)
            self.assertEqual({}, ledger)

    def test_failed_precheck_is_saved_without_starting_instrumentation(self):
        with tempfile.TemporaryDirectory() as directory:
            collector = collect.Collector('fake-adb', 'fake', 'phone_short', 'before',
                                          Path(directory))
            with patch.object(collector, 'health', return_value=False), \
                 patch.object(collector, 'playback') as playback:
                collector.run()
            playback.assert_not_called()
            ledger = json.loads((Path(directory) / 'attempts.json').read_text())
            self.assertEqual(1, len(ledger['cases']['phone_short']))
            receipt = json.loads(next(Path(directory).glob('phone_short/*/receipt.json')).read_text())
            self.assertEqual('failed_precheck', receipt['failure'])
            self.assertEqual('blocked', receipt['classification']['outcome'])

    def test_closed_matrix_refuses_collection_without_spending_an_attempt(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            ledger = dict(matrix_status='closed; informative phone cases', cases={})
            (root / 'attempts.json').write_text(json.dumps(ledger))
            collector = collect.Collector('fake', 'fake', 'phone_short', 'before', root)
            with patch.object(collector, 'health', return_value=False):
                with self.assertRaises(collect.CollectionStop):
                    collector.run()
            self.assertEqual(ledger, json.loads((root / 'attempts.json').read_text()))


class WriterPrecheckTest(unittest.TestCase):
    def test_unsupported_activity_dump_cannot_establish_single_writer(self):
        with tempfile.TemporaryDirectory() as directory:
            collector = collect.Collector('fake', 'fake', 'phone_short', 'before', Path(directory))
            path = Path(directory) / 'dump'
            path.write_text('Unknown command: instrumentation')
            result = collect.CommandResult(0, False, 0.01, path, path)
            with patch.object(collector, 'required', return_value=result), \
                 patch.object(collector, 'command', return_value=result):
                with self.assertRaises(collect.CollectionStop):
                    collector.archive_fixture()

    def test_archive_failure_preserves_original_before_any_removal(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            original = root / 'measurement.json'
            original.write_bytes(b'original evidence')
            valid = root / 'valid'
            valid.write_text('ACTIVITY MANAGER RUNNING PROCESSES\nmeasurement.json')
            partial = root / 'partial'
            partial.write_bytes(b'orig')
            ok = collect.CommandResult(0, False, .01, valid, valid)
            timed_out = collect.CommandResult(None, True, 10, partial, partial)
            collector = collect.Collector('fake', 'fake', 'phone_short', 'before', root)
            def required(name, args, timeout=10):
                if name == 'clear-generated-fixture-only':
                    original.unlink()
                return ok
            with patch.object(collector, 'required', side_effect=required), \
                 patch.object(collector, 'command', return_value=timed_out):
                with self.assertRaises(collect.CollectionStop):
                    collector.archive_fixture()
            self.assertEqual(b'original evidence', original.read_bytes())

    def test_timed_out_focus_with_partial_matching_text_cannot_signal_readiness(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            marker, focus = root / 'marker', root / 'focus'
            marker.write_text(json.dumps(dict(runId='new', initialLength=6)))
            focus.write_text('mCurrentFocus=Window{com.acp.snakemath/.app.MainActivity}')
            collector = collect.Collector('fake', 'fake', 'phone_short', 'before', root)
            collector.receipt.update(run_id='new', freshness={})
            collector.deadline = time.monotonic() + 300
            focus_limits = []
            def command(name, args, timeout=10, adb=True):
                if name == 'ready-focus':
                    focus_limits.append(timeout)
                    return collect.CommandResult(None, True, timeout, focus, focus)
                return collect.CommandResult(0, False, .01, marker, marker)
            with patch.object(collector, 'archive_fixture'), \
                 patch.object(collector, 'start_instrumentation'), \
                 patch.object(collector, 'sleep'), patch.object(collector, 'trace_start'), \
                 patch.object(collector, 'trace_finish'), patch.object(collector, 'command', side_effect=command), \
                 patch('collect.time.monotonic', side_effect=[100.0, 101.0, 105.0, 105.0]):
                with self.assertRaises(collect.CollectionStop):
                    collector.playback()
            self.assertEqual(25, focus_limits[0])
            self.assertNotEqual(True, collector.receipt.get('readiness', {}).get('foreground'))


class HomeArrivalTest(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        root = Path(directory.name)
        self.collector = collect.Collector('fake', 'fake', 'phone_journey', 'before', root)
        self.collector.deadline = time.monotonic() + 300
        output = root / 'output'
        output.write_text('Physical size: 1440x3120')
        result = collect.CommandResult(0, False, 0.01, output, output)
        # Device I/O is external; keep the real journey and destination checks.
        for name in ('trace_start', 'trace_finish', 'context', 'tap_label', 'sleep', 'screen'):
            mock = patch.object(self.collector, name)
            mock.start()
            self.addCleanup(mock.stop)
        for name in ('required', 'command'):
            mock = patch.object(self.collector, name, return_value=result)
            mock.start()
            self.addCleanup(mock.stop)

    def test_journey_confirms_home_only_after_home_controls_are_observed(self):
        paused = list(ET.fromstring('<hierarchy><node text="RESUME"/><node text="HOME"/></hierarchy>').iter('node'))
        home = list(ET.fromstring('<hierarchy><node text="PLAY"/><node text="Settings"/></hierarchy>').iter('node'))
        with patch.object(self.collector, 'ui_nodes', side_effect=[paused, home]):
            self.collector.journey()
        self.assertTrue(self.collector.receipt.get('home_arrival', {}).get('confirmed'))
        self.assertEqual('home', self.collector.receipt['journey_transitions'][-1]['action'])

    def test_paused_overlay_after_home_tap_stays_unknown_at_deadline(self):
        paused = list(ET.fromstring('<hierarchy><node text="RESUME"/><node text="HOME"/></hierarchy>').iter('node'))
        with patch.object(self.collector, 'ui_nodes', return_value=paused), \
             patch('collect.time.monotonic', side_effect=[100, 101, 131]):
            with self.assertRaises(collect.CollectionStop):
                self.collector.journey()
        self.assertFalse(self.collector.receipt.get('home_arrival', {}).get('confirmed'))
        self.assertNotIn('home', [row['action'] for row in self.collector.receipt['journey_transitions']])

    def test_unknown_home_keeps_independent_frame_counters(self):
        paused = list(ET.fromstring('<hierarchy><node text="RESUME"/></hierarchy>').iter('node'))
        frames = self.collector.output / 'frames'
        frames.write_text('Graphics info for pid 42 [com.acp.snakemath]\n'
                          'Total frames rendered: 10\nJanky frames: 2 (20%)\n'
                          '50th percentile: 20ms\n95th percentile: 30ms\n'
                          'HISTOGRAM: 20ms=8 30ms=2\n')
        result = collect.CommandResult(0, False, 0.01, frames, frames)
        with patch.object(self.collector, 'ui_nodes', return_value=paused), \
             patch.object(self.collector, 'command', return_value=result), \
             patch('collect.time.monotonic', side_effect=[100, 101, 131]):
            with self.assertRaises(collect.CollectionStop):
                self.collector.journey()
        self.assertFalse(self.collector.receipt['home_arrival']['confirmed'])
        self.assertTrue(self.collector.receipt.get('counters', {}).get('valid'))
        self.assertEqual(10, self.collector.receipt['counters']['total_frames'])
        self.assertEqual(str(frames), self.collector.receipt['counters']['path'])
        self.assertNotIn('home', [row['action'] for row in self.collector.receipt['journey_transitions']])

    def test_zero_status_without_fresh_dump_cannot_confirm_home_from_old_xml(self):
        stale = self.collector.output / 'stale-home.xml'
        stale.write_text('<hierarchy><node text="PLAY"/><node text="Settings"/></hierarchy>')
        empty = self.collector.output / 'empty-dump-output'
        empty.write_text('')
        def command(name, args, timeout=10):
            output = empty if name == 'ui-dump' else stale
            return collect.CommandResult(0, False, 0.01, output, output)
        with patch.object(self.collector, 'required', side_effect=command):
            self.assertFalse(self.collector.confirm_home())
        self.assertFalse(self.collector.receipt['home_arrival']['confirmed'])

    def test_each_ui_probe_uses_a_new_acknowledged_dump_path(self):
        output = self.collector.output / 'dump-output'
        hierarchy = self.collector.output / 'fresh-home.xml'
        hierarchy.write_text('<hierarchy><node text="PLAY"/><node text="Settings"/></hierarchy>')
        paths = []
        def command(name, args, timeout=10):
            if name == 'ui-dump':
                paths.append(args[-1])
                output.write_text('UI hierchary dumped to: ' + args[-1])
            path = output if name == 'ui-dump' else hierarchy
            return collect.CommandResult(0, False, 0.01, path, path)
        with patch.object(self.collector, 'required', side_effect=command):
            for _ in range(2):
                nodes = self.collector.ui_nodes()
                self.assertEqual({'PLAY', 'Settings'}, {node.get('text') for node in nodes})
        self.assertEqual(2, len(set(paths)))


class ArtifactValidationTest(unittest.TestCase):
    def test_png_requires_complete_crc_checked_chunks(self):
        def chunk(kind, payload):
            return struct.pack('>I', len(payload)) + kind + payload + struct.pack('>I', zlib.crc32(kind+payload))
        png = b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', 1, 1, 8, 6, 0, 0, 0))
        png += chunk(b'IDAT', zlib.compress(b'\0\0\0\0\xff')) + chunk(b'IEND', b'')
        self.assertTrue(collect.is_complete_png(png))
        for bad in (png[:8], png[:-1], png[:-14] + b'broken crcxxxxxx'):
            self.assertFalse(collect.is_complete_png(bad))

    def test_counter_pass_requires_positive_complete_values_and_same_pid(self):
        raw = ('** Graphics info for pid 42 [com.acp.snakemath] **\n'
               'Total frames rendered: 10\nJanky frames: 2 (20%)\n'
               '50th percentile: 20ms\n95th percentile: 30ms\nHISTOGRAM: 20ms=8 30ms=2\n')
        self.assertTrue(collect.counter_status(raw, expected_pid=42)['valid'])
        for bad in (raw.replace('rendered: 10', 'rendered: 0'),
                    raw.replace('rendered: 10', 'rendered: '),
                    raw.replace('HISTOGRAM:', 'TRUNCATED:'),
                    raw.replace('pid 42', 'pid 43')):
            self.assertFalse(collect.counter_status(bad, expected_pid=42)['valid'])

    def test_counter_histogram_must_reconcile_without_duplicate_buckets(self):
        raw = ('Graphics info for pid 42 [com.acp.snakemath]\n'
               'Total frames rendered: 10\nJanky frames: 2 (20%)\n'
               '50th percentile: 20ms\n95th percentile: 30ms\nHISTOGRAM: 20ms=8 30ms=2\n')
        for histogram in ('20ms=1', '20ms=8 30ms=3', '20ms=8 20ms=2'):
            with self.subTest(histogram=histogram):
                bad = raw.replace('20ms=8 30ms=2', histogram)
                self.assertFalse(collect.counter_status(bad, expected_pid=42)['valid'])

    def test_counter_fields_cannot_be_borrowed_from_another_process_section(self):
        metrics = ('Total frames rendered: 10\nJanky frames: 2 (20%)\n'
                   '50th percentile: 20ms\n95th percentile: 30ms\nHISTOGRAM: 20ms=8 30ms=2\n')
        app = 'Graphics info for pid 42 [com.acp.snakemath]\n'
        for other in ('Graphics info for pid 99 [other.app]\n',
                      'Graphics info for pid 43 [com.acp.snakemath]\n'):
            with self.subTest(other=other):
                self.assertFalse(collect.counter_status(app + other + metrics, expected_pid=42)['valid'])
        valid = collect.counter_status('Graphics info for pid 99 [other.app]\n'
                                       + metrics.replace('rendered: 10', 'rendered: 100')
                                       + app + metrics, expected_pid=42)
        self.assertTrue(valid['valid'])
        self.assertEqual(10, valid['total_frames'])


class TraceAnalysisTest(unittest.TestCase):
    def test_retained_scheduler_runtime_runnable_wait_and_nested_slice(self):
        trace = dict(traceEvents=[
            dict(ph='M', name='process_name', pid=42, tid=0, args=dict(name='com.acp.snakemath')),
            dict(ph='M', name='thread_name', pid=42, tid=42, args=dict(name='main')),
        ], metadata=dict(trace_processor_stats=dict(traced_buf=[dict(bytes_overwritten=10)])),
            systemTraceEvents='\n'.join([
                'idle-0 (-----) [000] .... 1.000000: sched_switch: prev_comm=idle prev_pid=0 prev_prio=0 prev_state=R ==> next_comm=main next_pid=42 next_prio=120',
                'main-42 (42) [000] .... 1.001000: tracing_mark_write: B|42|draw',
                'main-42 (42) [000] .... 1.002000: sched_switch: prev_comm=main prev_pid=42 prev_prio=120 prev_state=R ==> next_comm=other next_pid=99 next_prio=120',
                'other-99 (99) [000] .... 1.010000: sched_switch: prev_comm=other prev_pid=99 prev_prio=120 prev_state=S ==> next_comm=main next_pid=42 next_prio=120',
                'main-42 (42) [000] .... 1.012000: tracing_mark_write: E|42',
                'main-42 (42) [000] .... 1.013000: sched_switch: prev_comm=main prev_pid=42 prev_prio=120 prev_state=S ==> next_comm=idle next_pid=0 next_prio=0',
            ]))
        result = collect.analyze_trace(trace)
        self.assertEqual('lost', result['loss'])
        main = result['app_threads'][0]
        self.assertAlmostEqual(5, main['running_ms'])
        self.assertAlmostEqual(8, main['runnable_wait_ms'])
        self.assertAlmostEqual(11, main['slices'][0]['p50_ms'])

    def test_missing_trace_stats_do_not_imply_loss_free(self):
        self.assertEqual('unknown', collect.analyze_trace({})['loss'])

    def test_null_nonnumeric_or_partial_loss_values_remain_unknown(self):
        base = dict(traced_buf=[dict(bytes_overwritten=0)], ftrace_cpu_overrun_delta=[0],
                    ftrace_cpu_commit_overrun_delta=[0], ftrace_cpu_dropped_events_delta=[0])
        for bad in (None, '0', False, [], [None]):
            for channel in ('central', 'kernel'):
                with self.subTest(bad=bad, channel=channel):
                    stats = copy.deepcopy(base)
                    if channel == 'central':
                        stats['traced_buf'][0]['bytes_overwritten'] = bad
                    else:
                        stats['ftrace_cpu_overrun_delta'] = bad
                    actual = collect.analyze_trace(dict(metadata=dict(trace_processor_stats=stats)))
                    self.assertEqual('unknown', actual['loss'])
        partial = copy.deepcopy(base)
        partial['traced_buf'][0]['chunks_overwritten'] = None
        self.assertEqual('unknown', collect.analyze_trace(dict(metadata=dict(trace_processor_stats=partial)))['loss'])

    def test_trace_coverage_needs_app_scheduler_and_graphics_events(self):
        trace = dict(traceEvents=[
            dict(ph='M', name='process_name', pid=42, args=dict(name='com.acp.snakemath')),
            dict(ph='M', name='thread_name', pid=42, tid=42, args=dict(name='main')),
        ], systemTraceEvents='\n'.join([
            'idle-0 (-----) [000] .... 1.000000: sched_switch: prev_pid=0 prev_state=R ==> next_pid=42',
            'main-42 (42) [000] .... 1.001000: tracing_mark_write: B|42|Record View#draw()',
            'main-42 (42) [000] .... 1.002000: tracing_mark_write: E|42',
            'main-42 (42) [000] .... 1.003000: sched_switch: prev_pid=42 prev_state=S ==> next_pid=0',
        ]))
        self.assertEqual(dict(scheduler='observed', graphics='observed'),
                         collect.analyze_trace(trace).get('coverage'))
        del trace['systemTraceEvents']
        self.assertEqual(dict(scheduler='unknown', graphics='unknown'),
                         collect.analyze_trace(trace).get('coverage'))

    def test_trace_loss_channels_and_kernel_deltas_are_required(self):
        base = dict(traced_buf=[dict(bytes_overwritten=0)],
                    ftrace_cpu_overrun_delta=[0], ftrace_cpu_commit_overrun_delta=[0],
                    ftrace_cpu_dropped_events_delta=[0], ftrace_cpu_overrun_begin=[12],
                    ftrace_cpu_overrun_end=[12])
        def loss(stats):
            return collect.analyze_trace(dict(metadata=dict(trace_processor_stats=stats)))['loss']
        self.assertEqual('no_recorded_loss', loss(base))
        self.assertEqual('unknown', loss(dict(traced_buf=[{}])))
        empty = copy.deepcopy(base)
        empty['ftrace_cpu_overrun_delta'] = []
        self.assertEqual('unknown', loss(empty))
        for key in ('chunks_overwritten', 'incremental_sequences_dropped',
                    'data_loss_chunk_corrupted', 'data_loss_reassembly_gap', 'data_loss_writer_abort'):
            altered = copy.deepcopy(base)
            altered['traced_buf'][0][key] = 1
            self.assertEqual('lost', loss(altered))


if __name__ == '__main__':
    unittest.main()
