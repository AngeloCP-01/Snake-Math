"""Offline regressions for the authorized post-implementation review fixes."""
import contextlib
import importlib.util
import io
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from datetime import datetime, timedelta, timezone
from types import SimpleNamespace
from unittest.mock import patch

spec = importlib.util.spec_from_file_location('t011_review_existing_tests', Path(__file__).with_name('test_collect.py'))
existing = importlib.util.module_from_spec(spec)
spec.loader.exec_module(existing)
c = existing.c


class ReviewFixTest(unittest.TestCase):
    def test_saved_host_loss_stops_admission_if_ledger_finalization_times_out(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            existing.write_effort(root)
            (root/'setup.json').write_text(json.dumps({'initial_host_usable': True, 'serial': 'fake'}))
            original_lock = c.ledger_lock
            lock_calls = []
            def contended_lock(path):
                lock_calls.append(path)
                if len(lock_calls) == 3:
                    raise FileExistsError('Paused competing ledger owner during finalization')
                return original_lock(path)
            def fake_collector(*args):
                target = root/args[-1]['directory']
                target.mkdir(parents=True, exist_ok=True)
                return SimpleNamespace(directory=target, receipt={}, collect=lambda: {
                    'health_before': False, 'health_after': False})
            argv = ['collect.py', '--adb', str(root/'unused.exe'), '--serial', 'fake',
                    '--case', 'short_frames', '--phase', 'before', '--output', str(root)]
            with patch.object(c, '__file__', str(root/'collect.py')), \
                    patch.object(sys, 'argv', argv), patch.object(c, 'Collector', side_effect=fake_collector), \
                    patch.object(c, 'ledger_lock', side_effect=contended_lock), contextlib.redirect_stdout(io.StringIO()):
                with self.assertRaises(FileExistsError):
                    c.main()
            self.assertFalse(json.loads((root/'attempts.json').read_text()).get('closed', False))
            with self.assertRaises(RuntimeError, msg='Persisted host loss must fence future attempts'):
                c.reserve_attempt('long_frames', 'before', root/'attempts.json')

    def test_delayed_instrumentation_worker_checks_deadline_before_dispatch(self):
        pending = []
        executor = SimpleNamespace(submit=lambda fn, *args: pending.append((fn, args)))
        with tempfile.TemporaryDirectory() as temporary:
            instance = object.__new__(c.Collector)
            instance.directory = Path(temporary)
            instance.sequence = 0
            instance.adb = 'never-run'
            instance.serial = 'fake'
            instance.deadline = 100
            with patch.object(c.historical, 'ThreadPoolExecutor', return_value=executor), \
                    patch.object(c.time, 'monotonic', return_value=99), \
                    patch.object(c.historical, 'run_bounded') as run:
                instance.start_instrumentation([])
                self.assertEqual(1, len(pending))
                fn, args = pending.pop()
                with patch.object(c.time, 'monotonic', return_value=101):
                    with self.assertRaises(c.historical.CollectionStop):
                        fn(*args)
                run.assert_not_called()

    def test_missing_invalid_or_future_effort_cannot_reserve(self):
        future = (datetime.now(timezone.utc) + timedelta(days=1)).isoformat()
        for effort in (None, {}, {'started_utc': 'not a date'}, {'started_utc': future}):
            with self.subTest(effort=effort), tempfile.TemporaryDirectory() as temporary:
                root = Path(temporary)
                if effort is not None:
                    (root/'effort.json').write_text(json.dumps(effort))
                try:
                    c.reserve_attempt('short_frames', 'before', root/'attempts.json')
                except (RuntimeError, ValueError, KeyError):
                    refused = True
                else:
                    refused = False
                self.assertTrue(refused, 'No attempt may bypass missing/invalid effort provenance')
                self.assertFalse((root/'attempts.json').exists())

    def test_attempt_deadline_is_clamped_and_no_command_runs_after_expiry(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            started = datetime.now(timezone.utc) - timedelta(seconds=7199)
            (root/'effort.json').write_text(json.dumps({'started_utc': started.isoformat()}))
            entry = c.reserve_attempt('long_frames', 'before', root/'attempts.json')
            instance = c.Collector('unused-adb', 'fake', 'long_frames', 'before', root, entry)
            self.assertGreater(instance.deadline-c.time.monotonic(), 0)
            self.assertLessEqual(instance.deadline-c.time.monotonic(), 1)
            with patch.object(c.time, 'monotonic', return_value=instance.deadline+.1), \
                    patch.object(c.historical, 'run_bounded') as run:
                with self.assertRaises(c.historical.CollectionStop):
                    instance.command('probe', ['shell', 'unused'])
                run.assert_not_called()

    def test_host_loss_is_published_while_writer_still_owned(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            existing.write_effort(root)
            (root/'setup.json').write_text(json.dumps({'initial_host_usable': True, 'serial': 'fake'}))
            original_save = c.historical.save
            observed = []

            def save(path, value):
                if path.name == 'attempts.json' and value.get('closed'):
                    try:
                        with c.ledger_lock(root/'active-writer.lock'):
                            observed.append(False)
                    except FileExistsError:
                        observed.append(True)
                original_save(path, value)

            def fake_collector(*args):
                target = root/args[-1]['directory']
                target.mkdir(parents=True, exist_ok=True)
                return SimpleNamespace(directory=target, receipt={}, collect=lambda: {
                    'health_before': False, 'health_after': False})

            argv = ['collect.py', '--adb', str(root/'unused.exe'), '--serial', 'fake',
                    '--case', 'short_frames', '--phase', 'before', '--output', str(root)]
            with patch.object(c, '__file__', str(root/'collect.py')), \
                    patch.object(sys, 'argv', argv), patch.object(c, 'Collector', side_effect=fake_collector), \
                    patch.object(c.historical, 'save', side_effect=save), contextlib.redirect_stdout(io.StringIO()):
                c.main()
            self.assertEqual([True], observed, 'Closure must be saved before another writer can acquire')
            with self.assertRaises(RuntimeError):
                c.reserve_attempt('long_frames', 'before', root/'attempts.json')

    def test_orphan_file_does_not_block_but_live_owner_does(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            existing.write_effort(root)
            ledger = root/'attempts.json'
            (root/'attempts.lock').write_bytes(b'old marker')
            try:
                first = c.reserve_attempt('short_frames', 'before', ledger)
            except FileExistsError:
                first = None
            self.assertIsNotNone(first, 'An unowned file is not a live operating-system lock')
            with c.ledger_lock(ledger):
                with self.assertRaises(FileExistsError):
                    c.reserve_attempt('long_frames', 'before', ledger)
            self.assertEqual(1, c.reserve_attempt('long_frames', 'before', ledger)['attempt'])

    def test_process_exit_releases_lock_without_removing_marker(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            existing.write_effort(root)
            ledger = root/'attempts.json'
            code = (
                "import importlib.util,pathlib,sys,time; "
                "s=importlib.util.spec_from_file_location('child',sys.argv[1]); "
                "m=importlib.util.module_from_spec(s); s.loader.exec_module(m); "
                "lock=m.ledger_lock(pathlib.Path(sys.argv[2])); lock.__enter__(); "
                "print('owned',flush=True); time.sleep(30)"
            )
            process = subprocess.Popen([sys.executable, '-B', '-u', '-c', code, c.__file__, str(ledger)],
                                       stdout=subprocess.PIPE, stderr=subprocess.PIPE)
            try:
                self.assertEqual(b'owned', process.stdout.readline().strip())
            finally:
                process.kill()
                process.communicate(timeout=5)
            self.assertTrue((root/'attempts.lock').exists())
            try:
                entry = c.reserve_attempt('short_frames', 'before', ledger)
            except FileExistsError:
                entry = None
            self.assertIsNotNone(entry, 'Dead process must not strand lock ownership')

    def test_same_pid_stale_reset_epoch_cannot_validate_window(self):
        for stale in (True, False):
            receipt = existing.sample()
            receipt['counters']['reset_epoch_ns'] = 1000 if stale else 2000
            result = c.validate_playback(receipt, {})
            self.assertEqual(not stale, result['window_valid'])
        receipt = existing.sample()
        receipt.pop('counter_reset')
        self.assertFalse(c.validate_playback(receipt, {})['window_valid'])

    def test_malformed_reset_provenance_fails_closed_without_throwing(self):
        for reset in (None, [], 'invalid', {'before_epoch_ns': '1000'}):
            receipt = existing.sample()
            receipt['counter_reset'] = reset
            try:
                result = c.validate_playback(receipt, {})
            except (TypeError, AttributeError):
                result = {}
            self.assertIn('window_valid', result)
            self.assertFalse(result['window_valid'])

    def test_reset_observation_brackets_real_reset_before_frame_window(self):
        def dump(epoch):
            return f'** Graphics info for pid 123 [com.acp.snakemath] **\nStats since: {epoch}ns\n'
        for after_epoch in (1000, 2000):
            with self.subTest(after=after_epoch), tempfile.TemporaryDirectory() as temporary:
                root = Path(temporary)
                calls = []
                def command(instance, name, args, timeout=10, adb=True):
                    calls.append(name)
                    target = root/name
                    target.write_text(dump(after_epoch if name == 'gfx-reset-after' else 1000))
                    return SimpleNamespace(ok=True, stdout_path=target)
                instance = object.__new__(c.Collector)
                instance.receipt = {}
                try:
                    with patch.object(c.historical.Collector, 'command', command):
                        instance.command('gfx-reset', ['shell', 'unused'], 30)
                except c.historical.CollectionStop:
                    refused = True
                else:
                    refused = False
                self.assertEqual(after_epoch == 1000, refused)
                self.assertEqual(['gfx-reset-before', 'gfx-reset', 'gfx-reset-after'], calls)


if __name__ == '__main__':
    unittest.main()
