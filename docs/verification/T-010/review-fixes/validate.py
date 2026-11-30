"""Offline review-fix validation. Never starts ADB or reopens the case matrix."""
import copy
from datetime import datetime, timezone
import gzip
import hashlib
import json
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))
import collect


def main():
    manifest = json.loads((ROOT / 'review-fixes/original-hashes.json').read_text())
    for relative, expected in manifest.items():
        actual = hashlib.sha256((ROOT / relative).read_bytes()).hexdigest()
        assert actual == expected, f'Original artifact changed: {relative}'

    ledger = json.loads((ROOT / 'attempts.json').read_text())
    assert str(ledger['matrix_status']).startswith('closed')
    rows, run_ids = [], set()
    for case, attempts in ledger['cases'].items():
        assert len(attempts) <= 3
        for entry in attempts:
            directory = ROOT / entry['directory']
            original = json.loads((directory / 'receipt.json').read_text())
            receipt = copy.deepcopy(original)
            assert receipt['case'] == case and receipt['attempt'] == entry['attempt']
            assert receipt['run_id'] not in run_ids
            run_ids.add(receipt['run_id'])
            assert receipt['duration_seconds'] <= 300

            # Early receipts predate the captures array; use their raw command records.
            if case.endswith(('_journey', '_focus')):
                receipt['captures'] = [
                    dict(label=command['name'].removesuffix('-screenshot'),
                         valid=command['exit_code'] == 0 and not command['timed_out'],
                         path=command['stdout_path'])
                    for command in receipt['commands'] if command['name'].endswith('-screenshot')]
            for capture in receipt.get('captures', []):
                capture['valid'] = (capture.get('valid') is True
                                    and collect.is_complete_png(Path(capture['path']).read_bytes()))
            screenshot = receipt.get('screenshot', {})
            if screenshot.get('path'):
                screenshot['valid'] = (screenshot.get('valid') is True
                                        and collect.is_complete_png(Path(screenshot['path']).read_bytes()))

            counters = receipt.get('counters', {})
            if counters.get('path'):
                expected_pid = counters.get('expected_pid')
                resets = [command for command in receipt['commands'] if command['name'] == 'gfx-reset']
                if resets:
                    reset = Path(resets[0]['stdout_path']).read_text(encoding='utf-8')
                    expected_pid = int(re.search(r'Graphics info for pid (\d+) \['
                                                + re.escape(collect.APP) + r'\]', reset)[1])
                status = collect.counter_status(Path(counters['path']).read_text(encoding='utf-8'), expected_pid)
                command = next(command for command in receipt['commands']
                               if command['stdout_path'] == counters['path'])
                status['valid'] &= command['exit_code'] == 0 and not command['timed_out']
                counters.update(status)

            analysis_path = directory / 'trace-analysis.json'
            analysis = None
            if analysis_path.exists():
                with gzip.open(directory / 'trace.json.gz', 'rt', encoding='utf-8') as stream:
                    analysis = collect.analyze_trace(json.load(stream))
                previous = json.loads(analysis_path.read_text())
                assert all(analysis[key] == value for key, value in previous.items()), str(analysis_path)
                receipt['trace'].update(loss='none' if analysis['loss'] == 'no_recorded_loss'
                                        else analysis['loss'], coverage=analysis['coverage'])

            if case.endswith('_journey'):
                receipt['home_arrival'] = dict(confirmed=False,
                    reason='Home tap recorded; retained Home PNG shows PAUSED. No destination confirmation.')
            classification = collect.classify_sample(receipt)
            if case in ('phone_short', 'phone_long') and entry['attempt'] == 2:
                assert classification['outcome'] == 'complete', classification
            if case.endswith('_journey'):
                assert classification['home_arrival'] == 'unknown'
                assert classification['screenshot'] == 'valid'
            rows.append(dict(case=case, attempt=entry['attempt'],
                             original_receipt=str((directory / 'receipt.json').relative_to(ROOT)),
                             classification=classification, counters=counters or None,
                             home_arrival=receipt.get('home_arrival'),
                             trace_analysis=(dict(loss=analysis['loss'], coverage=analysis['coverage'],
                                                 loss_channels=analysis['loss_channels'],
                                                 previous_thread_metrics_unchanged=True)
                                             if analysis else None)))
    assert len(rows) == 8
    result = dict(validated_utc=datetime.now(timezone.utc).isoformat(),
                  original_artifacts_verified=len(manifest), attempts_verified=len(rows),
                  traces_reanalyzed=sum(row['trace_analysis'] is not None for row in rows),
                  real_device_attempts_added=0, matrix_closed=True,
                  source_sha256={name: hashlib.sha256((ROOT / name).read_bytes()).hexdigest()
                                 for name in ('collect.py', 'test_collect.py')}, attempts=rows)
    collect.save(ROOT / 'review-fixes/validation.json', result)
    print(f"PASS: {len(manifest)} original artifacts unchanged; 8 attempts, "
          f"{result['traces_reanalyzed']} traces; both playback windows valid; both Home arrivals unknown")


if __name__ == '__main__':
    main()
