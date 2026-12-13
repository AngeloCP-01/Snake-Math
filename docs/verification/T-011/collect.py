"""T-011 bounded collection; historical T-010 helpers are read-only imports."""
import importlib.util
import argparse
from dataclasses import asdict
from contextlib import contextmanager, ExitStack
import errno
import json
import math
import os
import re
import statistics
import sys
import time
import uuid
from pathlib import Path

_spec = importlib.util.spec_from_file_location('t010_readonly', Path(__file__).parents[1] / 'T-010' / 'collect.py')
sys.dont_write_bytecode = True
historical = importlib.util.module_from_spec(_spec)
sys.modules[_spec.name] = historical
_spec.loader.exec_module(historical)
CASES = ('short_frames', 'long_frames', 'long_cpu', 'long_allocations')
PHASES = ('before', 'after', 'diagnostic')


@contextmanager
def process_lock(path, wait_seconds=1):
    """Keep the inode; OS ownership is released even after process termination."""
    with path.open('a+b') as stream:
        if os.name == 'nt':
            import msvcrt
            def acquire():
                stream.seek(0)
                msvcrt.locking(stream.fileno(), msvcrt.LK_NBLCK, 1)
            def release():
                stream.seek(0)
                msvcrt.locking(stream.fileno(), msvcrt.LK_UNLCK, 1)
        else:
            import fcntl
            def acquire():
                fcntl.flock(stream, fcntl.LOCK_EX | fcntl.LOCK_NB)
            def release():
                fcntl.flock(stream, fcntl.LOCK_UN)
        deadline = time.monotonic()+wait_seconds
        while True:
            try:
                acquire()
                break
            except OSError as error:
                if error.errno not in (errno.EACCES, errno.EAGAIN, errno.EDEADLK):
                    raise
                if time.monotonic() >= deadline:
                    raise FileExistsError(f'Live lock owner: {path}') from error
                time.sleep(.01)
        try:
            yield
        finally:
            release()


def ledger_lock(ledger_path):
    return process_lock(ledger_path.with_suffix('.lock'))


def remaining_effort(output):
    try:
        effort = json.loads((Path(output)/'effort.json').read_text())
        started = historical.datetime.fromisoformat(effort['started_utc'].replace('Z', '+00:00'))
        now = historical.datetime.now(historical.timezone.utc)
        if started.tzinfo is None or started > now:
            raise ValueError('Start must be timezone-aware and not in the future')
    except (OSError, ValueError, TypeError, KeyError, AttributeError) as error:
        raise RuntimeError('Valid effort provenance is required') from error
    remaining = 120*60-(now-started).total_seconds()
    if remaining <= 0:
        raise historical.CollectionStop('120-minute active cap (conservative wall charge)')
    return remaining


def require_open_investigation(output, ledger):
    if ledger.get('closed'):
        raise historical.CollectionStop('Investigation closed')
    # A host-loss receipt is durable before finalization takes the ledger lock.
    # It remains a stop fence even if a contending ledger owner delays closure.
    for entries in ledger['cases'].values():
        for entry in entries:
            path = Path(output)/entry['directory']/'receipt.json'
            try:
                result = json.loads(path.read_text())
            except FileNotFoundError:
                continue
            if result.get('health_before') is False or result.get('health_after') is False:
                raise historical.CollectionStop('Required host loss recorded in durable receipt')


def reserve_attempt(case_id: str, phase: str, ledger_path: Path) -> dict:
    if case_id not in CASES or phase not in PHASES:
        raise ValueError('Outside approved matrix')
    ledger_path.parent.mkdir(parents=True, exist_ok=True)
    with ledger_lock(ledger_path):
        if not ledger_path.exists() and any((ledger_path.parent / case).exists() for case in CASES):
            raise RuntimeError('Missing ledger with existing attempts; refuse reset')
        ledger = json.loads(ledger_path.read_text()) if ledger_path.exists() else {'cases': {}}
        require_open_investigation(ledger_path.parent, ledger)
        remaining_effort(ledger_path.parent)
        entries = ledger['cases'].setdefault(case_id, [])
        if len(entries) >= 3:
            raise RuntimeError(f'{case_id} exhausted')
        entry = dict(attempt=len(entries)+1, phase=phase, case=case_id,
                     directory=f'{case_id}/{len(entries)+1:02d}-{phase}-{uuid.uuid4().hex[:12]}',
                     started_utc=historical.utc(), outcome='reserved')
        entries.append(entry)
        historical.save(ledger_path, ledger)
        return entry


def run_bounded(argv: list[str], timeout_seconds: float, output_dir: Path) -> dict:
    return asdict(historical.run_bounded(argv, timeout_seconds, output_dir))


def validate_playback(receipt: dict, artifacts: dict) -> dict:
    fixture = receipt.get('fixture')
    integers = ('initialLength', 'finalLength', 'columns', 'rows', 'tickMillis', 'committedMoves', 'elapsedMillis')
    if not isinstance(fixture, dict) or any(type(fixture.get(key)) is not int for key in integers):
        return dict(window_valid=False, fixture_passed=False, metadata_sane=False,
                    reason='Final metadata must be an object with integer profile/movement fields')
    mapped = dict(receipt, case='phone_short' if receipt['case'] == 'short_frames' else 'phone_long')
    classified = historical.classify_sample(mapped)
    fixture = receipt.get('fixture', {})
    initial, final = fixture.get('initialLength', 0), fixture.get('finalLength', 0)
    commits = fixture.get('committedMoves', 0)
    sane = (isinstance(commits, int) and 30 < commits <= 1000 and
            isinstance(final, int) and initial <= final <= min(191, initial+commits) and
            60000 <= fixture.get('elapsedMillis', 0) <= 120000 and
            fixture.get('runId', receipt.get('run_id')) == receipt.get('run_id'))
    reset = receipt.get('counter_reset', {})
    if not isinstance(reset, dict):
        reset = {}
    counters = receipt.get('counters', {})
    reset_values = (reset.get('before_epoch_ns'), reset.get('after_epoch_ns'),
                    reset.get('app_pid'), counters.get('app_pid'), counters.get('reset_epoch_ns'))
    reset_valid = (all(type(value) is int and value > 0 for value in reset_values) and
                   reset_values[0] < reset_values[1] == reset_values[4] and
                   reset_values[2] == reset_values[3])
    valid = sane and reset_valid and all(classified[key] == 'valid' for key in
                                         ('health', 'readiness', 'movement', 'counters'))
    return dict(window_valid=valid,
                fixture_passed=valid and classified['instrumentation'] == 'passed' and
                classified['screenshot'] == 'valid', fields=classified,
                metadata_sane=sane, reset_associated=reset_valid)


def counter_epoch(text, expected_pid=None):
    headers = list(re.finditer(r'^.*Graphics info for pid (\d+) \[([^\]]+)\].*$', text, re.M))
    matches = [(int(header[1]), text[header.end():headers[i+1].start() if i+1 < len(headers) else len(text)])
               for i, header in enumerate(headers) if header[2] == historical.APP and
               (expected_pid is None or int(header[1]) == expected_pid)]
    if len(matches) != 1:
        return None, None
    pid, section = matches[0]
    epoch = re.search(r'^Stats since:\s*(\d+)ns\s*$', section, re.M)
    return pid, int(epoch[1]) if epoch else None


def compare_windows(before: dict, after: dict) -> dict:
    reasons = []
    if before.get('case') != after.get('case') or before.get('case') not in CASES[:2]:
        reasons.append('case')
    if before.get('controls') != after.get('controls'):
        reasons.append('unequal controls')
    observed = before.get('observed_controls', {})
    if (not isinstance(observed, dict) or not all(observed.get(key) is not None for key in
            ('dimensions', 'refresh', 'density', 'font_scale')) or
            observed != after.get('observed_controls')):
        reasons.append('missing or unequal observed host settings')
    growth = before.get('window_growth', {})
    if (not isinstance(growth, dict) or not all(type(growth.get(key)) is int for key in
            ('start_length', 'end_length', 'start_commits', 'end_commits')) or
            growth != after.get('window_growth')):
        reasons.append('measured-window growth/commits unverified or unequal')
    expected = 6 if before.get('case') == 'short_frames' else 96
    for sample in (before, after):
        if sample.get('controls', {}).get('initialLength') != expected:
            reasons.append('wrong fixture length')
        if not sample.get('window_valid') or sample.get('frames', {}).get('valid_count', 0) < 30:
            reasons.append('invalid/insufficient frames')
    if before.get('fixture') != after.get('fixture'):
        # Wall duration may vary; actual growth and commits may not be silently ignored.
        for key in ('initialLength', 'finalLength', 'committedMoves', 'columns', 'rows', 'tickMillis'):
            if before.get('fixture', {}).get(key) != after.get('fixture', {}).get(key):
                reasons.append('unequal growth/route')
                break
    base = before.get('frames', {}).get('p50_ms')
    current = after.get('frames', {}).get('p50_ms')
    ratio = current/base if base and current is not None else None
    limit = 1.10 if expected == 6 else .90
    if ratio is None or not math.isfinite(ratio) or ratio > limit:
        reasons.append('10 percent criterion')
    return dict(accepted=not reasons, reasons=reasons, ratio=ratio,
                attribution_required=True)


def summarize_frames(text, expected_pid):
    values = []
    headers = list(re.finditer(r'^.*Graphics info for pid (\d+) \[([^\]]+)\].*$', text, re.M))
    matching = [text[header.end():headers[i+1].start() if i+1 < len(headers) else len(text)]
                for i, header in enumerate(headers)
                if int(header[1]) == expected_pid and header[2] == historical.APP]
    frame_text = matching[0] if len(matching) == 1 else ''
    reset = re.search(r'Stats since:\s*(\d+)ns', frame_text)
    reset_ns = int(reset[1]) if reset else None
    sections = re.split(r'---PROFILEDATA---', frame_text)
    # Recent buffer is a separate measurement from full-window counters/histogram.
    for section in sections[1::2]:
        lines = [line.strip().strip(',') for line in section.strip().splitlines()]
        if not lines or not lines[0].startswith('Flags,'):
            continue
        headers = lines[0].split(',')
        for line in lines[1:]:
            try:
                row = dict(zip(headers, map(int, line.split(','))))
                start, end = row['IntendedVsync'], row['FrameCompleted']
                if (reset_ns is not None and row['Flags'] == 0 and
                        reset_ns <= start < end < 9223372036854775807):
                    values.append((end-start)/1e6)
            except (ValueError, KeyError):
                continue
    values.sort()
    valid = historical.counter_status(text, expected_pid)['valid']
    return dict(valid_count=len(values) if valid else 0,
                p50_ms=statistics.median(values) if values and valid else None,
                p95_ms=values[max(0, math.ceil(.95*len(values))-1)] if values and valid else None)


class Collector(historical.Collector):
    """Reuse command, health, freshness, fixture and provenance operations unchanged."""
    def __init__(self, adb, serial, case, phase, output, entry):
        super().__init__(adb, serial, 'phone_short' if case == 'short_frames' else 'phone_long', phase, output)
        self.case_id = case
        self.receipt.update(case=case, attempt=entry['attempt'], initial_host_usable=True)
        self.directory = Path(output) / entry['directory']
        self.directory.mkdir(parents=True)
        self.deadline = time.monotonic()+min(300, remaining_effort(output))

    def start_instrumentation(self, args):
        if time.monotonic() >= self.deadline:
            raise historical.CollectionStop('Attempt deadline before instrumentation scheduling')
        self.pool = historical.ThreadPoolExecutor(max_workers=1)
        self.sequence += 1
        path = self.directory / f'{self.sequence:03d}-instrumentation'
        argv = [self.adb, '-s', self.serial, 'shell', 'am', 'instrument', '-w', '-r',
                *args, historical.RUNNER]
        def dispatch():
            remaining = self.deadline-time.monotonic()
            if remaining <= 0:
                raise historical.CollectionStop('Attempt deadline before instrumentation dispatch')
            return historical.run_bounded(argv, min(120, remaining), path)
        self.instrument_future = self.pool.submit(dispatch)

    def command(self, name, args, timeout=10, adb=True):
        if name != 'gfx-reset':
            return super().command(name, args, timeout, adb)
        probe = ['shell', 'dumpsys', 'gfxinfo', historical.APP, 'framestats']
        before = super().command('gfx-reset-before', probe, 30)
        result = super().command(name, args, timeout, adb)
        after = super().command('gfx-reset-after', probe, 30)
        pid, before_epoch = counter_epoch(self.text(before))
        after_pid, after_epoch = counter_epoch(self.text(after), pid)
        if (not all(item.ok for item in (before, result, after)) or pid is None or
                after_pid != pid or before_epoch is None or after_epoch is None or
                not 0 < before_epoch < after_epoch):
            raise historical.CollectionStop('Fresh gfx reset epoch not established')
        self.receipt['counter_reset'] = dict(app_pid=pid, before_epoch_ns=before_epoch,
                                             after_epoch_ns=after_epoch)
        return result

    def trace_start(self, duration):
        # Studio UI is unavailable to this execution environment. Preserve that
        # attribution gap in a reserved CPU attempt; no invented method profile.
        if self.case_id in ('long_cpu', 'long_allocations'):
            self.receipt['profiler'] = dict(available=False,
                requested='Studio sampled callstack, 10s' if self.case_id == 'long_cpu' else 'Studio sampled allocations, 5s',
                reason='No desktop/Studio control tool exposed; native/method/allocation capture unavailable',
                exported=False, interval='unknown', overhead='not enabled')
        if self.case_id == 'long_cpu':
            help_result = self.command('cpu-profile-help', ['shell', 'am', 'help'])
            help_text = self.text(help_result)
            if 'profile start' not in help_text or '--sampling' not in help_text:
                return
            profiler = self.receipt['profiler']
            remote = '/data/local/tmp/t011-' + self.receipt['run_id'] + '.trace'
            started = self.command('cpu-profile-start', ['shell','am','profile','start',
                                   '--sampling','1000',historical.APP,remote])
            profiler.update(tool='API34 am profile (ART sampled Java/Kotlin fallback)',
                            interval_us=1000, target_seconds=10, native_frames='unavailable',
                            overhead='diagnostic sampled run; excluded from unprobed comparisons',
                            available=started.ok and 'Error' not in self.text(started))
            if profiler['available']:
                try:
                    self.sleep(10)
                finally:
                    stopped = self.command('cpu-profile-stop', ['shell','am','profile','stop',historical.APP])
                    target = self.directory / 'sampled-methods.trace'
                    pulled = self.command('cpu-profile-pull', ['pull',remote,str(target)],30)
                    profiler.update(exported=stopped.ok and pulled.ok and target.exists() and target.stat().st_size > 0,
                                    path=str(target))

    def provenance(self):
        super().provenance()
        observed = {}
        for key, name in (('dimensions','size'), ('density','density'), ('font_scale','font-scale'), ('refresh','display')):
            command = next((item for item in self.receipt['commands'] if item['name'] == name), {})
            value = None
            if command.get('exit_code') == 0 and not command.get('timed_out'):
                raw = Path(command['stdout_path']).read_text(encoding='utf-8', errors='replace').strip()
                if key == 'refresh':
                    match = re.search(r'mActiveSfDisplayMode=DisplayMode\{[^\n]*refreshRate=([\d.]+)', raw)
                    value = float(match[1]) if match else None
                else:
                    value = raw or None
            observed[key] = value
        self.receipt['observed_controls'] = observed
        self.receipt['controls'] = dict(serial=self.serial, api=34,
            **observed, build='debug', seed=9, route='classicCycle',
            warmup_seconds=3, window_seconds=30, probes='gfxinfo-only',
            initialLength=6 if self.case_id == 'short_frames' else 96)
        if self.case_id == 'long_cpu':
            self.receipt['controls']['probes'] = 'gfxinfo+ART-sampling1000us (diagnostic only)'

    def collect(self):
        try:
            self.receipt['health_before'] = self.health('before')
            if not self.receipt['health_before']:
                raise historical.CollectionStop('Required host lost')
            self.provenance()
            self.playback()
        except Exception as error:
            self.receipt['error'] = f'{type(error).__name__}: {error}'
        finally:
            # Final metadata precedes screenshot in the fixture; always recover
            # it independently of the fixture exit/capture result.
            for operation in (self.finish_instrumentation, self.pull_final_fixture):
                try:
                    operation()
                except Exception as error:
                    self.receipt.setdefault('finalization_errors', []).append(str(error))
            try:
                self.receipt['health_after'] = self.health('after')
            except Exception:
                self.receipt['health_after'] = False
            counters = self.receipt.get('counters', {})
            try:
                if counters.get('path'):
                    raw_counters = Path(counters['path']).read_text(encoding='utf-8')
                    _, counters['reset_epoch_ns'] = counter_epoch(raw_counters, counters['app_pid'])
                    self.receipt['frames'] = summarize_frames(raw_counters, counters['app_pid'])
                self.receipt.update(validate_playback(self.receipt, {}))
            except Exception as error:
                self.receipt.setdefault('finalization_errors', []).append(f'Artifact validation: {error}')
                self.receipt.update(window_valid=False, fixture_passed=False)
            self.receipt['ended_utc'] = historical.utc()
            historical.save(self.directory / 'receipt.json', self.receipt)
        return self.receipt


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--adb', required=True)
    parser.add_argument('--serial', required=True)
    parser.add_argument('--case', required=True, choices=CASES)
    parser.add_argument('--phase', required=True, choices=PHASES)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    if not Path(args.adb).is_absolute():
        parser.error('--adb must be absolute')
    if args.output.resolve() != Path(__file__).resolve().parent:
        parser.error('--output must be this T-011 evidence directory')
    setup = json.loads((args.output / 'setup.json').read_text())
    if setup.get('initial_host_usable') is not True or args.serial != setup.get('serial'):
        parser.error('Requires recorded initially usable API34 phone')
    ledger = args.output / 'attempts.json'
    entry = reserve_attempt(args.case, args.phase, ledger)
    directory = args.output / entry['directory']
    active_lock = args.output / 'active-writer.lock'
    with ExitStack() as ownership:
        result = dict(case=args.case, attempt=entry['attempt'], window_valid=False, fixture_passed=False)
        try:
            ownership.enter_context(process_lock(active_lock, wait_seconds=0))
        except FileExistsError:
            result['error'] = 'Another collector writer is active'
        else:
            try:
                with ledger_lock(ledger):
                    require_open_investigation(args.output, json.loads(ledger.read_text()))
                    remaining_effort(args.output)
                collector = Collector(args.adb, args.serial, args.case, args.phase, args.output, entry)
                result = collector.collect()
            except Exception as error:
                result['error'] = f'{type(error).__name__}: {error}'
        directory.mkdir(parents=True, exist_ok=True)
        historical.save(directory / 'receipt.json', result)
        with ledger_lock(ledger):
            value = json.loads(ledger.read_text())
            value['cases'][args.case][entry['attempt']-1].update(outcome='ended', receipt=entry['directory']+'/receipt.json')
            if result.get('health_before') is False or result.get('health_after') is False:
                value.update(closed=True, stop_reason='Required previously usable host lost')
            historical.save(ledger, value)
    print(json.dumps({key:result.get(key) for key in ('case', 'attempt', 'window_valid', 'fixture_passed', 'error', 'frames')}))


if __name__ == '__main__':
    main()
