"""T-010: single-host, append-only diagnostic collection using only the stdlib.

No automatic case retries, emulator/server restarts, or historical fixture edits.
Missing evidence is unknown, independently of other evidence in the same attempt.
"""
import argparse
from collections import defaultdict
from concurrent.futures import ThreadPoolExecutor
from dataclasses import asdict, dataclass
from datetime import datetime, timezone
import hashlib
import json
import os
from pathlib import Path
import re
import struct
import subprocess
import tempfile
import time
import uuid
import xml.etree.ElementTree as ET
import zlib

APP = 'com.acp.snakemath'
RUNNER = APP + '.test/androidx.test.runner.AndroidJUnitRunner'
CASES = tuple(f'{host}_{work}' for host in ('phone', 'tablet')
              for work in ('short', 'long', 'journey', 'focus'))
PHASES = ('before', 'after', 'diagnostic')
ROOT = Path(__file__).resolve().parents[3]


def utc():
    return datetime.now(timezone.utc).isoformat()


def save(path, value):
    """Replace only after a complete sibling write; retain the last valid ledger."""
    temporary = None
    try:
        with tempfile.NamedTemporaryFile(mode='w', encoding='utf-8', newline='\n',
                                         dir=path.parent, prefix=f'.{path.name}.',
                                         suffix='.tmp', delete=False) as stream:
            temporary = Path(stream.name)
            stream.write(json.dumps(value, indent=2, default=str))
        os.replace(temporary, path)
    finally:
        if temporary is not None:
            temporary.unlink(missing_ok=True)


def is_complete_png(data: bytes) -> bool:
    """Validate complete chunk framing/CRCs, IHDR dimensions, IDAT and final IEND."""
    if not data.startswith(b'\x89PNG\r\n\x1a\n'):
        return False
    offset, header, pixels = 8, False, False
    while offset + 12 <= len(data):
        size = struct.unpack_from('>I', data, offset)[0]
        end = offset + 12 + size
        if end > len(data):
            return False
        kind = data[offset+4:offset+8]
        payload = data[offset+8:offset+8+size]
        crc = struct.unpack_from('>I', data, offset+8+size)[0]
        if zlib.crc32(kind+payload) != crc:
            return False
        if not header:
            if kind != b'IHDR' or size != 13 or min(struct.unpack_from('>II', payload)) <= 0:
                return False
            header = True
        elif kind == b'IHDR':
            return False
        if kind == b'IDAT' and size:
            pixels = True
        if kind == b'IEND':
            return size == 0 and header and pixels and end == len(data)
        offset = end
    return False


def counter_status(text: str, expected_pid=None) -> dict:
    headers = list(re.finditer(r'^.*Graphics info for pid (\d+) \[([^\]]+)\].*$', text, re.M))
    sections = [(header, text[header.end():headers[index + 1].start()
                              if index + 1 < len(headers) else len(text)])
                for index, header in enumerate(headers)
                if header[2] == APP and (expected_pid is None or int(header[1]) == expected_pid)]
    # Never borrow counters from a different app/PID or silently choose an ambiguous section.
    pid, text = (int(sections[0][0][1]), sections[0][1]) if len(sections) == 1 else (None, '')
    total = re.search(r'^Total frames rendered:\s*(\d+)\s*$', text, re.M)
    jank = re.search(r'^Janky frames:\s*(\d+)\s*\(', text, re.M)
    p50 = re.search(r'^50th percentile:\s*(\d+)ms\s*$', text, re.M)
    p95 = re.search(r'^95th percentile:\s*(\d+)ms\s*$', text, re.M)
    histogram = re.search(r'^HISTOGRAM:[ \t]+((?:\d+ms=\d+[ \t]*)+)$', text, re.M)
    buckets = re.findall(r'(\d+)ms=(\d+)', histogram[1]) if histogram else []
    histogram_complete = (bool(buckets) and total is not None
                          and len({int(bucket) for bucket, _ in buckets}) == len(buckets)
                          and sum(int(count) for _, count in buckets) == int(total[1]))
    fields = dict(app_pid=pid is not None, positive_frames=bool(total and int(total[1]) > 0),
                  jank=bool(jank and total and int(jank[1]) <= int(total[1])),
                  p50=p50 is not None, p95=p95 is not None, histogram=histogram_complete,
                  matching_pid=pid is not None and (expected_pid is None or pid == expected_pid))
    return dict(valid=all(fields.values()), available_fields=fields, app_pid=pid,
                expected_pid=expected_pid, total_frames=int(total[1]) if total else None)


@dataclass(frozen=True)
class CommandResult:
    exit_code: int | None
    timed_out: bool
    duration_seconds: float
    stdout_path: Path
    stderr_path: Path

    @property
    def ok(self):
        return not self.timed_out and self.exit_code == 0


def run_bounded(argv: list[str], timeout_seconds: float, output_dir: Path) -> CommandResult:
    """Write directly to files so killing a hung client retains already emitted bytes."""
    output_dir.mkdir(parents=True, exist_ok=True)
    stdout, stderr = output_dir / 'stdout', output_dir / 'stderr'
    start = time.monotonic()
    code, timed_out = None, False
    with stdout.open('xb') as out, stderr.open('xb') as err:
        try:
            process = subprocess.Popen(argv, stdin=subprocess.DEVNULL, stdout=out,
                                       stderr=err, shell=False)
            try:
                code = process.wait(timeout=max(0.001, timeout_seconds))
            except subprocess.TimeoutExpired:
                timed_out = True
                process.kill()  # This client only; never adb kill-server or emulator.
                process.wait(timeout=2)
        except OSError as error:
            err.write(str(error).encode('utf-8'))
            code = -1
    result = CommandResult(code, timed_out, time.monotonic() - start, stdout, stderr)
    save(output_dir / 'command.json', dict(argv=argv, utc=utc(), **asdict(result)))
    return result


class AttemptLimit(RuntimeError):
    pass


def begin_attempt(ledger: dict, case_id: str, phase: str) -> int:
    if case_id not in CASES or phase not in PHASES:
        raise ValueError('Case/phase outside approved matrix')
    existing = ledger.get('cases', {}).get(case_id, [])
    if len(existing) >= 3:
        raise AttemptLimit(f'{case_id} exhausted its three attempts')
    number = len(existing) + 1
    directory = f'{case_id}/{number:02d}-{phase}-{uuid.uuid4().hex[:12]}'
    ledger.setdefault('cases', {}).setdefault(case_id, []).append(
        dict(attempt=number, phase=phase, directory=directory, started_utc=utc(),
             outcome='started'))
    return number


def playback_profile(case_id):
    if case_id not in CASES or not case_id.endswith(('_short', '_long')):
        return None
    phone = case_id.startswith('phone_')
    length = (96 if phone else 160) if case_id.endswith('_long') else 6
    return dict(columns=12 if phone else 20, rows=16, tickMillis=240, initialLength=length)


def classify_sample(receipt: dict) -> dict:
    result = dict.fromkeys(('health', 'instrumentation', 'readiness', 'movement',
                            'counters', 'trace', 'screenshot'), 'unknown')
    before, after = receipt.get('health_before'), receipt.get('health_after')
    if before is False or after is False:
        result['health'] = 'failed'
    elif before is True and after is True:
        result['health'] = 'valid'
    instrument = receipt.get('instrumentation', {})
    if instrument:
        result['instrumentation'] = ('passed' if instrument.get('passed') is True
                                     and instrument.get('exit_code') == 0
                                     and not instrument.get('timed_out') else 'failed')
    case = str(receipt.get('case', ''))
    profile = playback_profile(case)
    readiness = receipt.get('readiness', {})
    if readiness.get('failed'):
        result['readiness'] = 'failed'
    elif readiness.get('running') is True and readiness.get('foreground') is True and profile:
        if readiness.get('initial_length') is not None:
            result['readiness'] = ('valid' if readiness['initial_length'] == profile['initialLength']
                                   else 'failed')
    freshness, fixture = receipt.get('freshness', {}), receipt.get('fixture', {})
    fresh_start = (freshness.get('absence_confirmed') is True
                  and freshness.get('one_writer') is True
                  and bool(receipt.get('run_id'))
                  and freshness.get('start_run_id') == receipt.get('run_id'))
    associated = fresh_start and freshness.get('final_present') is True
    if associated and profile and isinstance(fixture.get('committedMoves'), int):
        profile_matches = all(fixture.get(key) == value for key, value in profile.items())
        result['movement'] = 'valid' if profile_matches and fixture['committedMoves'] > 30 else 'invalid'
    for key in ('counters', 'screenshot'):
        value = receipt.get(key, {}).get('valid')
        result[key] = 'valid' if value is True else 'failed' if value is False else 'unknown'
    if case.endswith(('_short', '_long')) and not fresh_start:
        result['screenshot'] = 'unknown'
    elif case.endswith(('_journey', '_focus')):
        labels = ('ready', 'running', 'paused', 'home') if case.endswith('_journey') else ('focus-exit',)
        captures = {capture.get('label'): capture.get('valid') for capture in receipt.get('captures', [])}
        if any(captures.get(label) is False for label in labels):
            result['screenshot'] = 'failed'
        elif all(captures.get(label) is True for label in labels):
            result['screenshot'] = 'valid'
    result['home_arrival'] = ('valid' if case.endswith('_journey')
                              and receipt.get('home_arrival', {}).get('confirmed') is True else 'unknown')
    trace = receipt.get('trace', {})
    result['trace_loss'] = trace.get('loss') if trace.get('loss') in ('none', 'lost') else 'unknown'
    coverage = trace.get('coverage', {})
    result['trace_coverage'] = ('valid' if trace.get('missing_categories') == []
                                and all(coverage.get(channel) == 'observed'
                                        for channel in ('scheduler', 'graphics')) else 'unknown')
    if trace.get('captured'):
        result['trace'] = ('captured_with_loss' if result['trace_loss'] == 'lost' else
                           'captured_loss_unknown' if result['trace_loss'] == 'unknown' else
                           'valid' if result['trace_coverage'] == 'valid' else 'captured_coverage_unknown')
    elif trace.get('failed'):
        result['trace'] = 'failed'
    result['outcome'] = 'partial'
    result['stop_reason'] = None
    if receipt.get('initial_host_usable') is False and str(receipt.get('case', '')).startswith('phone_'):
        result.update(outcome='blocked', stop_reason='initial_required_host_unusable')
    elif receipt.get('initial_host_usable') is True and (before is False or after is False):
        result.update(outcome='inconclusive', stop_reason='required_host_became_unhealthy'
                      if str(receipt.get('case', '')).startswith('phone_') else 'optional_host_unhealthy')
    elif all(result[key] in ('valid', 'passed') for key in
             ('health', 'instrumentation', 'readiness', 'movement', 'counters', 'trace', 'screenshot')):
        result['outcome'] = 'complete'
    return result


def analyze_trace(trace: dict) -> dict:
    """Summarize *retained* traceconv scheduler/atrace events, never a CPU profile.

    Open intervals and mismatched switch pairs are excluded. Inclusive nested
    slices overlap and must not be added. Loss/errors remain explicit in output.
    """
    metadata = trace.get('metadata', {}).get('trace_processor_stats', {})
    buffers = metadata.get('traced_buf', [])
    def loss_key(key):
        return (key.startswith('data_loss_') or key in (
            'bytes_overwritten', 'chunks_overwritten', 'chunks_discarded',
            'trace_writer_packet_loss', 'sequence_packet_loss', 'incremental_sequences_dropped'))
    def numeric_counter(value):
        return type(value) is int and value >= 0

    def counters_observed(value):
        return (bool(value) and all(numeric_counter(v) for v in value)
                if isinstance(value, list) else numeric_counter(value))

    def known_loss(value):
        return (any(known_loss(v) for v in value) if isinstance(value, list)
                else numeric_counter(value) and value > 0)

    central_values = [[value for key, value in buffer.items() if loss_key(key)] for buffer in buffers]
    lost = any(known_loss(value) for values in central_values for value in values)
    ftrace_loss = {key: value for key, value in metadata.items()
                   if any(token in key for token in ('overrun', 'dropped_events', 'lost_events'))}
    delta_keys = ('ftrace_cpu_overrun_delta', 'ftrace_cpu_commit_overrun_delta',
                  'ftrace_cpu_dropped_events_delta')
    lost = lost or any(known_loss(metadata.get(key)) for key in delta_keys)
    central_observed = bool(central_values) and all(bool(values) and all(numeric_counter(value)
                                                  for value in values) for values in central_values)
    kernel_observed = all(counters_observed(metadata.get(key)) for key in delta_keys)
    processes, threads, owners = {}, {}, {}
    for event in trace.get('traceEvents', []):
        if event.get('ph') != 'M':
            continue
        if event.get('name') == 'process_name':
            processes[event['pid']] = event.get('args', {}).get('name', '')
        if event.get('name') == 'thread_name':
            threads[event['tid']] = event.get('args', {}).get('name', '')
            owners[event['tid']] = event['pid']
    active, runnable = {}, {}
    cpu, waits, slices, stacks = defaultdict(list), defaultdict(list), defaultdict(list), defaultdict(list)
    timestamps = []
    pattern = re.compile(r'-(\d+)\s+\(\s*[-\d]+\)\s+\[(\d+)\]\s+\S+\s+(\d+\.\d+): (\w+): (.*)')
    for line in trace.get('systemTraceEvents', '').splitlines():
        match = pattern.search(line)
        if not match:
            continue
        tid, core, stamp, kind, payload = match.groups()
        tid, core, stamp = int(tid), int(core), float(stamp)
        if stamp <= 0:
            continue
        timestamps.append(stamp)
        if kind == 'sched_switch':
            fields = re.search(r'prev_pid=(\d+).*prev_state=(\S+).*next_pid=(\d+)', payload)
            if not fields:
                continue
            previous, state, next_thread = fields.groups()
            previous, next_thread = int(previous), int(next_thread)
            scheduled = active.get(core)
            if scheduled and scheduled[0] == previous and stamp >= scheduled[1]:
                cpu[previous].append((stamp-scheduled[1])*1000)
            if state.startswith('R') and previous:
                runnable.setdefault(previous, stamp)
            else:
                runnable.pop(previous, None)
            wake = runnable.pop(next_thread, None)
            if wake is not None and stamp >= wake:
                waits[next_thread].append((stamp-wake)*1000)
            active[core] = next_thread, stamp
        elif kind in ('sched_waking', 'sched_wakeup_new'):
            wake = re.search(r'\bpid=(\d+)', payload)
            if wake:
                runnable.setdefault(int(wake[1]), stamp)
        elif kind == 'tracing_mark_write':
            parts = payload.split('|', 2)
            if parts[0] == 'B' and len(parts) == 3:
                stacks[tid].append((parts[2], stamp))
            elif parts[0] == 'E' and stacks[tid]:
                name, start = stacks[tid].pop()
                if stamp >= start:
                    slices[(tid, name)].append((stamp-start)*1000)
    def percent(values, fraction):
        ordered = sorted(values)
        return round(ordered[min(len(ordered)-1, round((len(ordered)-1)*fraction))], 3)
    app_pids = {pid for pid, name in processes.items() if name == APP}
    app_threads = []
    for tid, pid in owners.items():
        if pid not in app_pids:
            continue
        rows = [dict(name=name, count=len(values), inclusive_ms=round(sum(values), 3),
                     p50_ms=percent(values, .5), p95_ms=percent(values, .95))
                for (owner_tid, name), values in slices.items() if owner_tid == tid]
        app_threads.append(dict(tid=tid, pid=pid, name=threads.get(tid),
                                running_ms=round(sum(cpu[tid]), 3),
                                runnable_wait_ms=round(sum(waits[tid]), 3),
                                max_runnable_wait_ms=round(max(waits[tid], default=0), 3),
                                slices=sorted(rows, key=lambda row: row['inclusive_ms'], reverse=True)[:16]))
    coverage = dict(scheduler='observed' if any(row['running_ms'] > 0 for row in app_threads) else 'unknown',
                    graphics='observed' if any(name in ('postAndWait', 'Record View#draw()', 'flush commands')
                                              and owners.get(tid) in app_pids and values
                                              for (tid, name), values in slices.items()) else 'unknown')
    return dict(loss='lost' if lost else 'no_recorded_loss' if central_observed and kernel_observed else 'unknown',
                loss_channels=dict(central_observed=central_observed, kernel_deltas_observed=kernel_observed),
                coverage=coverage,
                buffers=buffers, ftrace_loss=ftrace_loss,
                setup_errors=metadata.get('ftrace_setup_errors', 'unknown'),
                observed_start_seconds=min(timestamps) if timestamps else None,
                observed_end_seconds=max(timestamps) if timestamps else None,
                app_threads=sorted(app_threads, key=lambda row: row['running_ms'], reverse=True),
                limitation='Retained complete switch pairs / synchronous atrace slices only. '
                'Not allocation, method-call, GPU, or host scheduling attribution. '
                'Nested slice durations are inclusive and overlap; missing boundaries excluded.')


class CollectionStop(RuntimeError):
    pass


class Collector:
    def __init__(self, adb, serial, case, phase, output):
        self.adb, self.serial, self.case, self.phase = adb, serial, case, phase
        self.output = Path(output)
        self.receipt = dict(serial=serial, case=case, phase=phase, run_id=uuid.uuid4().hex,
                            commands=[], started_utc=utc())
        self.sequence = 0
        self.deadline = None
        self.trace_end = None
        self.instrument_future = None

    def command(self, name, args, timeout=10, adb=True):
        remaining = self.deadline - time.monotonic()
        if remaining <= 0:
            raise CollectionStop('300s attempt deadline')
        self.sequence += 1
        target = self.directory / f'{self.sequence:03d}-{name}'
        argv = [self.adb, '-s', self.serial, *args] if adb else args
        result = run_bounded(argv, min(timeout, remaining), target)
        self.receipt['commands'].append(dict(name=name, **asdict(result)))
        if result.timed_out:
            self.receipt.setdefault('timeouts', []).append(name)
        return result

    @staticmethod
    def text(result):
        return result.stdout_path.read_text(encoding='utf-8', errors='replace')

    def required(self, name, args, timeout=10):
        result = self.command(name, args, timeout)
        if not result.ok:
            raise CollectionStop(f'{name}: timeout or nonzero command')
        return result

    def sleep(self, seconds):
        if time.monotonic() + seconds >= self.deadline:
            raise CollectionStop('300s attempt deadline before observation wait')
        time.sleep(seconds)  # Specified warm-up/observation windows only.

    def health(self, stage):
        for name, args, expected in (
            ('state', ['get-state'], 'device'),
            ('echo', ['shell', 'echo', 't010-health'], 't010-health'),
            ('boot', ['shell', 'getprop', 'sys.boot_completed'], '1'),
            ('api', ['shell', 'getprop', 'ro.build.version.sdk'],
             '34' if self.case.startswith('phone_') else '36')):
            result = self.command(stage + '-' + name, args)
            if not result.ok or self.text(result).strip() != expected:
                return False
        return True

    def context(self, stage):
        for name, args, timeout in (
            ('window', ['shell', 'dumpsys', 'window'], 30),
            ('activity', ['shell', 'dumpsys', 'activity', 'activities'], 30),
            ('pids', ['shell', 'ps', '-A', '-T'], 10),
            ('load', ['shell', 'cat', '/proc/loadavg'], 10)):
            self.command(stage + '-' + name, args, timeout)

    def provenance(self):
        for name, args in (
            ('head', ['git', 'rev-parse', 'HEAD']),
            ('status', ['git', 'status', '--short']),
            ('dirty-patch', ['git', 'diff', '--binary', 'HEAD']),
            ('runtime-source', ['git', 'diff', '0a76380c163e7728d072afd37f9198e6a9443928', '--', 'app', 'gradle', 'build.gradle.kts', 'settings.gradle.kts'])):
            result = self.command(name, args, adb=False)
            if name == 'head':
                self.receipt['source_commit'] = self.text(result).strip()
        self.receipt['apk_sha256'] = {}
        for name, path in (
            ('app', ROOT / 'app/build/outputs/apk/debug/app-debug.apk'),
            ('test', ROOT / 'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk')):
            self.receipt['apk_sha256'][name] = hashlib.sha256(path.read_bytes()).hexdigest() if path.exists() else None
        for name, args, timeout in (
            ('package', ['shell', 'dumpsys', 'package', APP], 30),
            ('display', ['shell', 'dumpsys', 'display'], 30),
            ('size', ['shell', 'wm', 'size'], 10),
            ('density', ['shell', 'wm', 'density'], 10),
            ('font-scale', ['shell', 'settings', 'get', 'system', 'font_scale'], 10),
            ('avd', ['emu', 'avd', 'name'], 10)):
            self.command(name, args, timeout)

    def start_instrumentation(self, args):
        self.pool = ThreadPoolExecutor(max_workers=1)
        # Reserve command index/path synchronously; only this worker writes instrument output.
        self.sequence += 1
        path = self.directory / f'{self.sequence:03d}-instrumentation'
        argv = [self.adb, '-s', self.serial, 'shell', 'am', 'instrument', '-w', '-r', *args, RUNNER]
        self.instrument_future = self.pool.submit(run_bounded, argv,
                                                   min(120, self.deadline-time.monotonic()), path)

    def finish_instrumentation(self):
        if self.instrument_future is None:
            return
        result = self.instrument_future.result(timeout=max(1, self.deadline-time.monotonic()) + 2)
        self.pool.shutdown(wait=True)
        self.instrument_future = None
        text = self.text(result)
        self.receipt['commands'].append(dict(name='instrumentation', **asdict(result)))
        self.receipt['instrumentation'] = dict(
            **asdict(result), passed=result.ok and bool(re.search(r'OK \(1 test\)', text))
            and 'FAILURES!!!' not in text and 'INSTRUMENTATION_FAILED' not in text)

    def archive_fixture(self):
        active = self.required('active-instrumentation', ['shell', 'dumpsys', 'activity'], 30)
        # AOSP API34 prints Active instrumentation only when nonempty; there is
        # no unconditional INSTRUMENTATION header. Require a real full dump.
        if 'ACTIVITY MANAGER RUNNING PROCESSES' not in self.text(active):
            raise CollectionStop('Cannot establish active instrumentation writers')
        if 'Active instrumentation' in self.text(active):
            raise CollectionStop('Another instrumentation writer is active')
        self.receipt['freshness'] = dict(one_writer=True)
        self.required('fixture-folder', ['shell', 'run-as', APP, 'mkdir', '-p', 'files/t009'])
        files = ('measurement-start.json', 'measurement.json', 'measurement.png')
        listing = self.required('existing-fixture-files', ['shell', 'run-as', APP, 'ls', 'files/t009'])
        existing = set(self.text(listing).split()) & set(files)
        self.receipt['freshness']['archived_files'] = sorted(existing)
        for name in files:
            if name not in existing:
                continue
            size = self.required('archive-size-' + name, ['shell', 'run-as', APP, 'stat', '-c', '%s', 'files/t009/' + name])
            archived = self.command('archive-' + name, ['exec-out', 'run-as', APP, 'cat', 'files/t009/' + name])
            try:
                complete = archived.ok and archived.stdout_path.stat().st_size == int(self.text(size).strip())
            except ValueError:
                complete = False
            if not complete:
                raise CollectionStop('Original fixture preserved: archive incomplete for ' + name)
        self.required('clear-generated-fixture-only', ['shell', 'run-as', APP, 'rm', '-f',
                      *['files/t009/' + name for name in files]])
        listing = self.required('fixture-absence', ['shell', 'run-as', APP, 'ls', 'files/t009'])
        absent = not (set(self.text(listing).split()) & set(files))
        self.receipt['freshness']['absence_confirmed'] = absent
        if not absent:
            raise CollectionStop('Generated fixture metadata did not clear')

    def trace_start(self, duration):
        categories = self.command('trace-categories', ['shell', 'atrace', '--list_categories'])
        available = self.text(categories)
        wanted = ('gfx', 'view', 'wm', 'am', 'input', 'binder_driver')
        selected = [c for c in wanted if re.search(r'^\s*' + c + r'\s+-', available, re.M)]
        config = (Path(__file__).with_name('trace.pbtx').read_text()
                  .replace('duration_ms: 30000', f'duration_ms: {duration * 1000}'))
        for category in wanted:
            if category not in selected:
                config = config.replace(f'    atrace_categories: "{category}"\n', '')
        path = self.directory / 'trace.pbtx'
        path.write_text(config, encoding='utf-8')
        self.trace_remote = '/data/misc/perfetto-traces/t010-' + self.receipt['run_id'] + '.pftrace'
        remote_config = '/data/misc/perfetto-configs/t010-' + self.receipt['run_id'] + '.pbtx'
        push = self.command('trace-config-push', ['push', str(path), remote_config], 30)
        start = self.command('trace-start', ['shell', 'perfetto', '--background-wait', '--txt',
                             '-c', remote_config, '-o', self.trace_remote]) if push.ok else None
        self.receipt['trace'] = dict(categories=selected,
                                     missing_categories=[c for c in wanted if c not in selected],
                                     duration_seconds=duration, loss='unknown',
                                     failed=not start or not start.ok)
        if start and start.ok:
            self.trace_end = time.monotonic() + duration

    def trace_finish(self):
        if self.trace_end is None:
            return
        self.sleep(max(0, self.trace_end - time.monotonic()) + 1)
        path = self.directory / 'trace.pftrace'
        result = self.command('trace-pull', ['pull', self.trace_remote, str(path)], 30)
        self.receipt['trace'].update(path=str(path), captured=result.ok and path.exists()
                                     and path.stat().st_size > 0)
        self.trace_end = None  # Failed pull is retained; no automatic hidden retry.

    def playback(self):
        self.archive_fixture()
        length = 'long' if self.case.endswith('_long') else 'short'
        initial_length = playback_profile(self.case)['initialLength']
        self.start_instrumentation(['-e', 'class', APP + '.feature.classic.ClassicPlaybackMeasurementTest',
                                   '-e', 'measure', 'true', '-e', 'length', length,
                                   '-e', 'runId', self.receipt['run_id']])
        ready_deadline = min(self.deadline, time.monotonic() + 30)
        while time.monotonic() < ready_deadline:
            result = self.command('ready-marker', ['exec-out', 'run-as', APP, 'cat',
                                                  'files/t009/measurement-start.json'],
                                  min(10, max(0.001, ready_deadline-time.monotonic())))
            try:
                marker = json.loads(self.text(result)) if result.ok else {}
            except ValueError:
                marker = {}
            if marker.get('runId') == self.receipt['run_id']:
                self.receipt['start_metadata'] = marker
                self.receipt['freshness']['start_run_id'] = marker['runId']
                remaining_ready = ready_deadline-time.monotonic()
                if remaining_ready <= 0:
                    raise CollectionStop('30s readiness deadline before focus confirmation')
                focus = self.command('ready-focus', ['shell', 'dumpsys', 'window'], min(30, remaining_ready))
                foreground = focus.ok and bool(re.search(r'mCurrentFocus=.*' + re.escape(APP), self.text(focus)))
                self.receipt['readiness'] = dict(running=True, foreground=foreground,
                                                 initial_length=marker.get('initialLength'))
                if marker.get('initialLength') != initial_length or not foreground:
                    self.receipt['readiness']['failed'] = True
                    raise CollectionStop('Current playback length/foreground not confirmed')
                break
            if result.timed_out or self.instrument_future.done():
                raise CollectionStop('Fixture failed before current readiness')
            self.sleep(0.5)
        else:
            self.receipt['readiness'] = dict(failed=True)
            raise CollectionStop('30s actual readiness deadline')
        self.sleep(3)
        reset = self.required('gfx-reset', ['shell', 'dumpsys', 'gfxinfo', APP, 'reset'], 30)
        reset_pid = re.search(r'Graphics info for pid (\d+) \[' + re.escape(APP) + r'\]', self.text(reset))
        if not reset_pid:
            raise CollectionStop('Cannot establish application PID at gfx reset')
        started = time.monotonic()
        self.trace_start(30)
        self.sleep(max(0, 30-(time.monotonic()-started)))
        counters = self.command('gfx-framestats', ['shell', 'dumpsys', 'gfxinfo', APP, 'framestats'], 30)
        status = counter_status(self.text(counters), expected_pid=int(reset_pid[1]))
        status['valid'] = status['valid'] and counters.ok
        self.receipt['counters'] = dict(**status,
                                        path=str(counters.stdout_path),
                                        host_window_seconds=time.monotonic()-started)
        self.trace_finish()

    def pull_final_fixture(self):
        final = self.command('final-fixture-metadata', ['exec-out', 'run-as', APP, 'cat',
                                                     'files/t009/measurement.json'])
        try:
            fixture = json.loads(self.text(final)) if final.ok else {}
        except ValueError:
            fixture = {}
        self.receipt.setdefault('freshness', {})['final_present'] = bool(fixture)
        self.receipt['fixture'] = fixture
        image = self.command('final-fixture-screenshot', ['exec-out', 'run-as', APP, 'cat',
                                                        'files/t009/measurement.png'])
        self.receipt['screenshot'] = dict(valid=image.ok and is_complete_png(image.stdout_path.read_bytes()),
                                          path=str(image.stdout_path), kind='fixture-after-pause')

    def screen(self, label):
        result = self.command(label + '-screenshot', ['exec-out', 'screencap', '-p'])
        valid = result.ok and is_complete_png(result.stdout_path.read_bytes())
        self.receipt.setdefault('captures', []).append(dict(label=label, valid=valid,
                                                           path=str(result.stdout_path), utc=utc()))
        if valid:
            (self.directory / (label + '.png')).write_bytes(result.stdout_path.read_bytes())
        return result

    def ui_nodes(self, deadline=None):
        deadline = self.deadline if deadline is None else min(self.deadline, deadline)
        dump_path = '/sdcard/t010-ui-' + uuid.uuid4().hex + '.xml'
        result = None
        for name, args in (
            ('ui-dump', ['shell', 'uiautomator', 'dump', dump_path]),
            ('ui-read', ['exec-out', 'cat', dump_path])):
            remaining = deadline - time.monotonic()
            if remaining <= 0:
                raise CollectionStop('UI observation deadline')
            result = self.required(name, args, min(10, remaining))
            if name == 'ui-dump' and 'dumped to: ' + dump_path not in self.text(result):
                raise CollectionStop('Fresh UI hierarchy dump was not acknowledged')
        return list(ET.fromstring(self.text(result)).iter('node'))

    def tap_label(self, label):
        # Locate actual production controls; never silently replay/relaunch a journey.
        deadline = min(self.deadline, time.monotonic() + 30)
        while time.monotonic() < deadline:
            for node in self.ui_nodes(deadline):
                if node.get('text', '').upper() == label.upper() or node.get('content-desc', '').upper() == label.upper():
                    bounds = list(map(int, re.findall(r'\d+', node.get('bounds', ''))))
                    if len(bounds) == 4:
                        self.required('tap-' + label, ['shell', 'input', 'tap',
                                      str((bounds[0]+bounds[2])//2), str((bounds[1]+bounds[3])//2)])
                        return
            self.sleep(0.5)
        raise CollectionStop('Production control not found: ' + label)

    def confirm_home(self):
        deadline = min(self.deadline, time.monotonic() + 30)
        self.receipt['home_arrival'] = dict(confirmed=False, reason='Home controls not observed')
        while time.monotonic() < deadline:
            try:
                nodes = self.ui_nodes(deadline)
            except (CollectionStop, ET.ParseError) as error:
                self.receipt['home_arrival']['reason'] = str(error)
                return False
            labels = {node.get(key, '').upper() for node in nodes for key in ('text', 'content-desc')}
            if {'PLAY', 'SETTINGS'} <= labels:
                self.receipt['home_arrival'] = dict(confirmed=True, utc=utc(),
                                                    evidence='fresh UI dump contains PLAY and Settings')
                return True
            remaining = deadline - time.monotonic()
            if remaining <= 0:
                break
            self.sleep(min(0.5, remaining))
        return False

    def journey(self):
        self.trace_start(45)
        self.context('journey-before-launch')
        self.required('launch-home', ['shell', 'am', 'start', '-S', '-W', '-n', APP + '/.app.MainActivity'], 30)
        self.tap_label('PLAY')
        self.tap_label('CLASSIC')
        self.screen('ready')
        size = self.required('journey-size', ['shell', 'wm', 'size'])
        match = re.search(r'(\d+)x(\d+)', self.text(size))
        if not match:
            raise CollectionStop('Unknown screen bounds for density-correct swipe')
        width, height = map(int, match.groups())
        self.required('start-swipe', ['shell', 'input', 'swipe', str(width//3), str(height*2//3),
                                    str(width*2//3), str(height*2//3), '160'])
        self.receipt['journey_transitions'] = [dict(action='start-swipe', utc=utc())]
        self.sleep(5)
        self.screen('running')
        self.tap_label('Pause')
        self.screen('paused')
        self.sleep(2)
        self.tap_label('RESUME')
        self.receipt['journey_transitions'].append(dict(action='resume', utc=utc()))
        self.sleep(5)
        self.tap_label('Pause')
        self.tap_label('HOME')
        self.receipt['journey_transitions'].append(dict(action='home-tap', utc=utc()))
        arrived = self.confirm_home()
        self.screen('home')
        if arrived:
            self.receipt['journey_transitions'].append(dict(action='home', utc=utc()))
        self.context('journey-after-home' if arrived else 'journey-after-home-tap')
        counters = self.command('journey-gfx-framestats', ['shell', 'dumpsys', 'gfxinfo', APP, 'framestats'], 30)
        status = counter_status(self.text(counters))
        status['valid'] = status['valid'] and counters.ok
        self.receipt['counters'] = dict(**status,
                                        path=str(counters.stdout_path), window='since fresh launch; includes navigation')
        self.trace_finish()
        if not arrived:
            raise CollectionStop('Home destination not confirmed within observation deadline')

    def focus(self):
        self.trace_start(45)
        self.context('instrumentation-entry')
        self.start_instrumentation(['-e', 'class', APP + '.feature.classic.ClassicGameLifecycleTest'
                                   '#actualBackgroundFreezesNonzeroPhaseUntilExplicitResume'])
        self.finish_instrumentation()
        self.context('instrumentation-exit')
        self.screen('focus-exit')
        self.command('focus-exit-gfx-framestats', ['shell', 'dumpsys', 'gfxinfo', APP, 'framestats'], 30)
        self.trace_finish()

    def run(self):
        self.output.mkdir(parents=True, exist_ok=True)
        # Exclusive output-level lock prevents overlapping writers and ledger races.
        lock = self.output / '.collector-lock'
        with lock.open('x') as handle:
            handle.write(json.dumps(dict(serial=self.serial, case=self.case, utc=utc())))
        try:
            ledger_path = self.output / 'attempts.json'
            ledger = json.loads(ledger_path.read_text()) if ledger_path.exists() else {}
            if str(ledger.get('matrix_status', '')).startswith('closed'):
                raise CollectionStop('Approved matrix is closed; further collection needs review')
            number = begin_attempt(ledger, self.case, self.phase)
            entry = ledger['cases'][self.case][-1]
            self.directory = self.output / entry['directory']
            self.directory.mkdir(parents=True, exist_ok=False)
            save(ledger_path, ledger)  # Before ANY precheck or external command.
            self.receipt['attempt'] = number
            self.deadline = time.monotonic() + 300
            self.receipt['initial_host_usable'] = ledger.get('initial_host_usable', False)
            try:
                healthy = self.health('before')
                self.receipt['health_before'] = healthy
                if healthy and self.case.startswith('phone_'):
                    ledger['initial_host_usable'] = True
                    self.receipt['initial_host_usable'] = True
                    save(ledger_path, ledger)
                if not healthy:
                    self.receipt['failure'] = 'failed_precheck'
                    raise CollectionStop('failed_precheck')
                self.provenance()
                self.context('before')
                if self.case.endswith(('_short', '_long')):
                    self.playback()
                elif self.case.endswith('_journey'):
                    self.journey()
                else:
                    self.focus()
            except Exception as error:
                self.receipt['failure'] = str(error)
            finally:
                # Preserve metadata/counters even when instrumentation/capture failed.
                for label, action in (
                    ('instrumentation-completion', self.finish_instrumentation),
                    ('final-metadata', self.pull_final_fixture if self.case.endswith(('_short', '_long'))
                     and self.receipt.get('health_before') else lambda: None),
                    ('trace-finalize', self.trace_finish if self.trace_end and not self.receipt.get('trace', {}).get('captured')
                     else lambda: None),
                    ('after-health', lambda: self.receipt.update(health_after=self.health('after'))),
                    ('after-context', lambda: self.context('after') if self.receipt.get('health_after') else None),
                    ('logs', lambda: self.command('recent-logcat', ['logcat', '-d', '-t', '2500', '-v', 'threadtime'], 30)
                     if self.receipt.get('health_after') else None),
                    ('last-anr', lambda: self.command('last-anr', ['shell', 'dumpsys', 'activity', 'lastanr'], 30)
                     if self.receipt.get('health_after') else None)):
                    try:
                        action()
                    except Exception as error:
                        self.receipt.setdefault('partial_failures', []).append(dict(stage=label, error=str(error)))
                self.receipt['classification'] = classify_sample(self.receipt)
                self.receipt.update(finished_utc=utc(), duration_seconds=300-(self.deadline-time.monotonic()))
                save(self.directory / 'receipt.json', self.receipt)
                entry.update(outcome=self.receipt['classification']['outcome'],
                             receipt=str(self.directory / 'receipt.json'))
                save(ledger_path, ledger)
            return self.receipt
        finally:
            lock.unlink()  # Only the lock created by this invocation.


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--adb', required=True)
    parser.add_argument('--serial', required=True)
    parser.add_argument('--case', choices=CASES, required=True)
    parser.add_argument('--phase', choices=PHASES, required=True)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    result = Collector(args.adb, args.serial, args.case, args.phase, args.output).run()
    print(json.dumps(dict(case=result['case'], attempt=result['attempt'],
                          failure=result.get('failure'), classification=result['classification']), indent=2))


if __name__ == '__main__':
    main()
