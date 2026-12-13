"""Read-only review reproductions. No ADB, original ledger, or app changes."""
import contextlib
import importlib.util
import io
import json
import pathlib
import sys
import tempfile
from datetime import datetime, timedelta, timezone
from unittest.mock import patch

sys.dont_write_bytecode = True
source = pathlib.Path(__file__).resolve().parents[1] / 'collect.py'
spec = importlib.util.spec_from_file_location('t011_review_collect', source)
collector = importlib.util.module_from_spec(spec)
spec.loader.exec_module(collector)


def cap_reproduction():
    with tempfile.TemporaryDirectory(prefix='t011-review-cap-') as temporary:
        root = pathlib.Path(temporary)
        now = datetime.now(timezone.utc)
        (root / 'effort.json').write_text(json.dumps({
            'started_utc': (now - timedelta(seconds=7199)).isoformat()
        }))
        entry = collector.reserve_attempt('short_frames', 'before', root / 'attempts.json')
        instance = collector.Collector('unused-adb', 'unused-serial', 'short_frames',
                                       'before', root, entry)
        remaining = instance.deadline - collector.time.monotonic()
        return {'reserved_with_about_one_second_left': True,
                'new_attempt_deadline_seconds': round(remaining, 3),
                'deadline_exceeds_global_remaining': remaining > 1}


def missing_effort_reproduction():
    with tempfile.TemporaryDirectory(prefix='t011-review-missing-effort-') as temporary:
        root = pathlib.Path(temporary)
        entry = collector.reserve_attempt('short_frames', 'before', root / 'attempts.json')
        return {'missing_effort_accepted': entry['attempt'] == 1}


def host_loss_reproduction():
    with tempfile.TemporaryDirectory(prefix='t011-review-host-loss-') as temporary:
        root = pathlib.Path(temporary)
        (root / 'setup.json').write_text(json.dumps({
            'initial_host_usable': True, 'serial': 'review-only'
        }))
        observed = []
        argv = ['collect.py', '--adb', str(root / 'unused-adb.exe'),
                '--serial', 'review-only', '--phase', 'diagnostic',
                '--output', str(root)]

        class FakeCollector:
            def __init__(self, adb, serial, case, phase, output, entry):
                self.case = case
                self.receipt = {'case': case, 'attempt': entry['attempt']}
                self.directory = root / entry['directory']
                self.directory.mkdir(parents=True)

            def collect(self):
                ledger = json.loads((root / 'attempts.json').read_text())
                observed.append({'case': self.case, 'closed_at_collect': ledger.get('closed', False)})
                return dict(self.receipt, health_before=self.case != 'short_frames',
                            health_after=self.case != 'short_frames')

        original_unlink = pathlib.Path.unlink
        interleaved = False

        def unlink_then_interleave(path, *args, **kwargs):
            nonlocal interleaved
            result = original_unlink(path, *args, **kwargs)
            if path == root / 'active-writer.lock' and not interleaved:
                interleaved = True
                # A detected host loss. B starts after writer release but before
                # A's ledger finalization; all collection here is a Python fake.
                with patch.object(sys, 'argv', argv + ['--case', 'long_frames']):
                    collector.main()
            return result

        with patch.object(collector, '__file__', str(root / 'collect.py')), \
                patch.object(collector, 'Collector', FakeCollector), \
                patch.object(pathlib.Path, 'unlink', unlink_then_interleave), \
                patch.object(sys, 'argv', argv + ['--case', 'short_frames']), \
                contextlib.redirect_stdout(io.StringIO()):
            collector.main()
        final = json.loads((root / 'attempts.json').read_text())
        return {'collection_order': observed, 'final_ledger_closed': final['closed'],
                'second_collection_after_first_host_loss': len(observed) == 2}


if __name__ == '__main__':
    report = {'global_cap': cap_reproduction(),
              'missing_effort': missing_effort_reproduction(),
              'host_loss': host_loss_reproduction()}
    assert report['global_cap']['deadline_exceeds_global_remaining']
    assert report['missing_effort']['missing_effort_accepted']
    assert report['host_loss']['second_collection_after_first_host_loss']
    assert report['host_loss']['final_ledger_closed']
    print(json.dumps(report, indent=2))
